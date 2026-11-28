package com.papersi.workflow;

import com.papersi.extraction.ExtractionException;
import com.papersi.extraction.GeminiExtractionClient;
import com.papersi.person.JobApplicationForm;
import com.papersi.person.PersonForm;
import com.papersi.source.SourceConnector;
import com.papersi.source.SourceDataException;
import com.papersi.workflow.model.WorkflowDefinition;
import com.papersi.workflow.model.WorkflowStep;
import org.springframework.stereotype.Component;

import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal sequential runner for the step types this POC supports: input,
 * source, extract, fill. Review/approve/notify (spec section 2.2) are not
 * implemented yet — the engine stops and returns the filled {@link
 * PersonForm} once it reaches a {@code fill} step.
 *
 * <p>This is a POC-scope engine, not the full run/step/attempt-persisted
 * engine described in si-design-notes.md section 6 (no retries, no DB-backed
 * queue, no run recovery). It exists to prove the workflow-JSON-to-filled-form
 * path end to end.
 */
@Component
public class WorkflowEngine {

	private static final Pattern TEMPLATE_VAR = Pattern.compile("\\{\\{(.+?)\\}\\}");

	private final Map<String, SourceConnector> connectorsBySourceId;
	private final GeminiExtractionClient geminiExtractionClient;

	public WorkflowEngine(List<SourceConnector> connectors, GeminiExtractionClient geminiExtractionClient) {
		this.connectorsBySourceId = new HashMap<>();
		for (SourceConnector connector : connectors) {
			connectorsBySourceId.put(connector.sourceId(), connector);
		}
		this.geminiExtractionClient = geminiExtractionClient;
	}

	public Object run(WorkflowDefinition workflow, Map<String, Object> input) {
		Map<String, Object> context = new HashMap<>(input);

		WorkflowStep step = workflow.firstStep();
		int guard = 0;
		int maxSteps = Math.max(1, workflow.getMaxIterations()) * (workflow.getSteps().size() + 1);

		while (step != null) {
			if (++guard > maxSteps) {
				throw new WorkflowRunException("MAX_ITERATIONS_EXCEEDED",
						"Workflow '" + workflow.getWorkflowId() + "' exceeded its iteration limit");
			}

			switch (step.getType()) {
				case "input" -> runInput(step, context);
				case "source" -> runSource(step, context);
				case "extract" -> runExtract(step, context);
				case "fill" -> {
					return buildForm(step.getForm(), context);
				}
				default -> throw new WorkflowRunException("UNSUPPORTED_STEP_TYPE",
						"Step '" + step.getId() + "' has unsupported type '" + step.getType() + "'");
			}

			step = step.getNext() == null ? null : workflow.stepById(step.getNext());
		}

		throw new WorkflowRunException("NO_FILL_STEP",
				"Workflow '" + workflow.getWorkflowId() + "' finished without reaching a fill step");
	}

	private void runInput(WorkflowStep step, Map<String, Object> context) {
		if (step.getFields() == null) {
			return;
		}
		for (String field : step.getFields()) {
			if (!context.containsKey(field)) {
				throw new WorkflowRunException("MISSING_INPUT_FIELD",
						"Step '" + step.getId() + "' requires input field '" + field + "'");
			}
		}
	}

	private void runSource(WorkflowStep step, Map<String, Object> context) {
		SourceConnector connector = connectorsBySourceId.get(step.getSource());
		if (connector == null) {
			throw new WorkflowRunException("SOURCE_NOT_CONFIGURED",
					"Step '" + step.getId() + "' references unknown source '" + step.getSource() + "'");
		}

		Map<String, Object> resolvedQuery = new HashMap<>();
		if (step.getQuery() != null) {
			for (var entry : step.getQuery().entrySet()) {
				resolvedQuery.put(entry.getKey(), resolveTemplate(entry.getValue(), context));
			}
		}

		try {
			Map<String, Object> result = connector.query(resolvedQuery);
			context.putAll(result);
			context.put("curpLookupStatus", "found");
		} catch (SourceDataException e) {
			context.put("curpLookupStatus",
					"MATCH_AMBIGUOUS".equals(e.getErrorCode()) ? "ambiguous" : "not_found");
			context.put("curpLookupMessage", e.getMessage());
		}
	}

	@SuppressWarnings("unchecked")
	private void runExtract(WorkflowStep step, Map<String, Object> context) {
		// "extractedDocuments" lets a caller supply already-extracted fields
		// directly (fixtures, tests, manual correction) and skips Gemini.
		// Otherwise, a raw uploaded image under "documents" is sent to Gemini.
		Map<String, Object> documentFields = manualOverride(step, context);
		if (documentFields.isEmpty()) {
			documentFields = extractWithGemini(step, context);
		}

		if (step.getExtractFields() != null) {
			for (WorkflowStep.ExtractField field : step.getExtractFields()) {
				Object value = documentFields.get(field.getName());
				if (value != null) {
					context.put(field.getName(), value);
				} else if (field.isRequired()) {
					throw new WorkflowRunException("FIELD_NOT_FOUND",
							"Step '" + step.getId() + "' could not extract required field '"
									+ field.getName() + "' from docType '" + step.getDocType() + "'");
				}
			}
		}
	}

	@SuppressWarnings("unchecked")
	private Map<String, Object> manualOverride(WorkflowStep step, Map<String, Object> context) {
		Object documentsObj = context.get("extractedDocuments");
		if (documentsObj instanceof Map<?, ?> documents) {
			Object forDocType = documents.get(step.getDocType());
			if (forDocType instanceof Map<?, ?> fields) {
				return (Map<String, Object>) fields;
			}
		}
		return Map.of();
	}

	private Map<String, Object> extractWithGemini(WorkflowStep step, Map<String, Object> context) {
		Object documentsObj = context.get("documents");
		if (!(documentsObj instanceof Map<?, ?> documents)) {
			return Map.of();
		}
		Object entry = documents.get(step.getDocType());
		if (!(entry instanceof Map<?, ?> docMap)) {
			return Map.of();
		}

		Object data = docMap.get("data");
		if (!(data instanceof String base64)) {
			return Map.of();
		}
		String mimeType = docMap.get("mimeType") instanceof String m ? m : "image/jpeg";

		try {
			byte[] bytes = Base64.getDecoder().decode(base64);
			return geminiExtractionClient.extract(bytes, mimeType, step.getDocType(), step.getExtractFields());
		} catch (ExtractionException e) {
			throw new WorkflowRunException(e.getErrorCode(), e.getMessage());
		} catch (IllegalArgumentException e) {
			throw new WorkflowRunException("INVALID_DOCUMENT_DATA",
					"Step '" + step.getId() + "' got invalid base64 document data: " + e.getMessage());
		}
	}

	private Object buildForm(String formName, Map<String, Object> context) {
		return switch (formName == null ? "" : formName) {
			case "job-application-form" -> buildJobApplicationForm(context);
			default -> buildPersonForm(context);
		};
	}

	private PersonForm buildPersonForm(Map<String, Object> context) {
		PersonForm form = new PersonForm();
		form.setFullName(asString(context.get("fullName")));
		form.setCurp(asString(context.get("curp")));
		form.setBirthDate(asString(context.get("birthDate")));
		form.setGender(asString(context.get("gender")));
		form.setStateOfBirth(asString(context.get("stateOfBirth")));
		form.setIdNumber(asString(context.get("idNumber")));
		form.setIdExpiryDate(asString(context.get("expiryDate")));
		form.setAddress(asString(context.get("address")));
		form.setCurpLookupStatus(asString(context.get("curpLookupStatus")));
		form.setCurpLookupMessage(asString(context.get("curpLookupMessage")));
		return form;
	}

	private JobApplicationForm buildJobApplicationForm(Map<String, Object> context) {
		JobApplicationForm form = new JobApplicationForm();
		form.setFullName(asString(context.get("fullName")));
		form.setCurp(asString(context.get("curp")));
		form.setBirthDate(asString(context.get("birthDate")));
		form.setAddress(asString(context.get("address")));
		form.setIdNumber(asString(context.get("idNumber")));
		form.setIdExpiryDate(asString(context.get("expiryDate")));
		form.setDesiredPosition(asString(context.get("desiredPosition")));
		form.setEmployerName(asString(context.get("employerName")));
		form.setCurpLookupStatus(asString(context.get("curpLookupStatus")));
		form.setCurpLookupMessage(asString(context.get("curpLookupMessage")));
		return form;
	}

	private static String asString(Object value) {
		return value == null ? null : String.valueOf(value);
	}

	private static String resolveTemplate(String template, Map<String, Object> context) {
		Matcher matcher = TEMPLATE_VAR.matcher(template);
		StringBuilder result = new StringBuilder();
		while (matcher.find()) {
			Object value = context.get(matcher.group(1).trim());
			matcher.appendReplacement(result, value == null ? "" : Matcher.quoteReplacement(String.valueOf(value)));
		}
		matcher.appendTail(result);
		return result.toString();
	}
}
