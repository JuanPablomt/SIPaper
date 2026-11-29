package com.papersi.workflow;

import com.papersi.extraction.ExtractionException;
import com.papersi.extraction.GeminiExtractionClient;
import com.papersi.legal.LegalOpinionForm;
import com.papersi.notification.NotificationService;
import com.papersi.person.JobApplicationForm;
import com.papersi.person.PersonForm;
import com.papersi.source.SourceConnector;
import com.papersi.source.SourceDataException;
import com.papersi.workflow.model.Alert;
import com.papersi.workflow.model.WorkflowDefinition;
import com.papersi.workflow.model.WorkflowStep;
import org.springframework.stereotype.Component;

import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
 * <p>Only truly unrecoverable problems (an unknown workflow, an unconfigured
 * source/extraction client, a malformed workflow definition) abort the run
 * with a {@link WorkflowRunException}. A field that is missing, doesn't
 * match across sources, or comes from a document that looks like the wrong
 * kind becomes a non-fatal {@link Alert} on the result instead — the run
 * still produces a filled form, flagged for a human to review.
 *
 * <p>This is a POC-scope engine, not the full run/step/attempt-persisted
 * engine described in si-design-notes.md section 6 (no retries, no DB-backed
 * queue, no run recovery). It exists to prove the workflow-JSON-to-filled-form
 * path end to end.
 */
@Component
public class WorkflowEngine {

	private static final Pattern TEMPLATE_VAR = Pattern.compile("\\{\\{(.+?)\\}\\}");
	private static final Pattern DATE_PATTERN = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
	private static final String DOCUMENT_MATCH_FIELD = "_looksLikeExpectedDocument";
	private static final String RENDERED_DOC_KEY = "__renderedDocument__";

	private final Map<String, SourceConnector> connectorsBySourceId;
	private final GeminiExtractionClient geminiExtractionClient;
	private final GenericDocxRenderer genericDocxRenderer;
	private final NotificationService notificationService;

	public WorkflowEngine(List<SourceConnector> connectors, GeminiExtractionClient geminiExtractionClient,
			GenericDocxRenderer genericDocxRenderer, NotificationService notificationService) {
		this.connectorsBySourceId = new HashMap<>();
		for (SourceConnector connector : connectors) {
			connectorsBySourceId.put(connector.sourceId(), connector);
		}
		this.geminiExtractionClient = geminiExtractionClient;
		this.genericDocxRenderer = genericDocxRenderer;
		this.notificationService = notificationService;
	}

	public Object run(WorkflowDefinition workflow, Map<String, Object> input) {
		RunState state = new RunState(input);
		state.workflowId = workflow.getWorkflowId();
		return runFrom(workflow, workflow.firstStep(), state);
	}

	/**
	 * Continues a run a human paused at an {@code approval} step — see
	 * {@link AwaitingApprovalException}. {@code fromStepId} is that
	 * exception's {@code resumeFromStepId}; {@code state} is the same
	 * {@link RunState} the paused run was carrying, unchanged since the
	 * pause. Hitting another {@code approval} step along the way throws the
	 * same exception again — a workflow may have several, each paused and
	 * resumed independently.
	 */
	public Object resume(WorkflowDefinition workflow, RunState state, String fromStepId) {
		if (fromStepId == null) {
			throw new WorkflowRunException("NO_FILL_STEP",
					"Workflow '" + workflow.getWorkflowId() + "' has nothing after its approval step");
		}
		return runFrom(workflow, workflow.stepById(fromStepId), state);
	}

	private Object runFrom(WorkflowDefinition workflow, WorkflowStep step, RunState state) {
		state.notifyEmailFallback = workflow.getNotifyEmail();
		int guard = 0;
		int maxSteps = Math.max(1, workflow.getMaxIterations()) * (workflow.getSteps().size() + 1);

		while (step != null) {
			if (++guard > maxSteps) {
				throw new WorkflowRunException("MAX_ITERATIONS_EXCEEDED",
						"Workflow '" + workflow.getWorkflowId() + "' exceeded its iteration limit");
			}

			switch (step.getType()) {
				case "input" -> runInput(step, state);
				case "source" -> runSource(step, state);
				case "extract" -> runExtract(step, state);
				case "render" -> runRender(step, state);
				case "email" -> runEmail(step, state);
				case "approval" -> throw new AwaitingApprovalException(state, step.getId(), step.getNext());
				case "fill" -> {
					return buildForm(step.getForm(), state);
				}
				default -> throw new WorkflowRunException("UNSUPPORTED_STEP_TYPE",
						"Step '" + step.getId() + "' has unsupported type '" + step.getType() + "'");
			}

			step = step.getNext() == null ? null : workflow.stepById(step.getNext());
		}

		throw new WorkflowRunException("NO_FILL_STEP",
				"Workflow '" + workflow.getWorkflowId() + "' finished without reaching a fill step");
	}

	/** Dumps every field resolved so far into a generic .docx so a later {@code email} step has something to attach. */
	private void runRender(WorkflowStep step, RunState state) {
		Map<String, Object> fields = new LinkedHashMap<>();
		for (String field : state.sources.keySet()) {
			fields.put(field, state.context.get(field));
		}
		byte[] docx = genericDocxRenderer.render(state.workflowId, fields, state.sources, state.alerts);
		state.context.put(RENDERED_DOC_KEY, Map.of("filename", state.workflowId + ".docx", "bytes", docx));
	}

	/**
	 * Emails whatever the run has collected so far to this step's own
	 * recipient — distinct from the workflow-level {@code notifyEmail} /
	 * global {@code NOTIFY_TO}, which cover PaperSI's own run-finished/
	 * run-failed/awaiting-approval notifications. Attaches the most
	 * recently {@code render}ed document unless {@code attachRendered} is
	 * set to false on the step.
	 */
	@SuppressWarnings("unchecked")
	private void runEmail(WorkflowStep step, RunState state) {
		// Resolves per-run first (e.g. "{{notificationEmail}}" from an input
		// field the reviewer filled in for this run), then falls back to the
		// workflow's own notifyEmail default — so the recipient is configurable
		// both per workflow (edit the JSON) and per run (fill in the field),
		// without hardcoding an address into the step itself.
		String to = resolveTemplate(step.getTo() == null ? "" : step.getTo(), state.context);
		if (to.isBlank() && state.notifyEmailFallback != null) {
			to = state.notifyEmailFallback.trim();
		}
		if (to.isBlank()) {
			state.alert(Alert.WARNING, step.getId(),
					"Email step '" + step.getId() + "' has no recipient configured — nothing sent.");
			return;
		}
		String subject = step.getSubject() != null && !step.getSubject().isBlank()
				? resolveTemplate(step.getSubject(), state.context)
				: "PaperSI: '" + state.workflowId + "' update";

		String attachmentFilename = null;
		byte[] attachmentBytes = null;
		if (step.isAttachRendered() && state.context.get(RENDERED_DOC_KEY) instanceof Map<?, ?> rendered) {
			attachmentFilename = (String) rendered.get("filename");
			attachmentBytes = (byte[]) rendered.get("bytes");
		}

		notificationService.sendStepEmail(to, subject, summarizeFields(state), attachmentFilename, attachmentBytes);
	}

	private static String summarizeFields(RunState state) {
		StringBuilder sb = new StringBuilder("Information collected so far:<br><table border=\"1\" cellpadding=\"4\">");
		sb.append("<tr><th>Field</th><th>Value</th><th>Source</th></tr>");
		for (String field : state.sources.keySet()) {
			sb.append("<tr><td>").append(field).append("</td><td>")
					.append(state.context.get(field) == null ? "" : state.context.get(field))
					.append("</td><td>").append(state.sources.get(field)).append("</td></tr>");
		}
		sb.append("</table>");
		return sb.toString();
	}

	/**
	 * Runs only the {@code input} and {@code extract} steps (skipping
	 * {@code source} lookups and stopping before {@code fill}) so the
	 * documents a user just uploaded can be shown back to them — with their
	 * alerts — before they commit to running the full workflow.
	 */
	public PreviewResult previewDocuments(WorkflowDefinition workflow, Map<String, Object> input) {
		RunState state = new RunState(input);

		WorkflowStep step = workflow.firstStep();
		int guard = 0;
		int maxSteps = Math.max(1, workflow.getMaxIterations()) * (workflow.getSteps().size() + 1);

		while (step != null) {
			if (++guard > maxSteps) {
				throw new WorkflowRunException("MAX_ITERATIONS_EXCEEDED",
						"Workflow '" + workflow.getWorkflowId() + "' exceeded its iteration limit");
			}

			switch (step.getType()) {
				case "input" -> runInput(step, state);
				case "extract" -> runExtract(step, state);
				case "source", "render", "email", "approval" -> { /* skipped during preview */ }
				case "fill" -> { return toPreviewResult(state); }
				default -> throw new WorkflowRunException("UNSUPPORTED_STEP_TYPE",
						"Step '" + step.getId() + "' has unsupported type '" + step.getType() + "'");
			}

			step = step.getNext() == null ? null : workflow.stepById(step.getNext());
		}

		return toPreviewResult(state);
	}

	private PreviewResult toPreviewResult(RunState state) {
		// Only surface fields the run actually resolved a source for — not the
		// raw "documents"/"extractedDocuments" plumbing the caller passed in.
		Map<String, Object> fields = new java.util.LinkedHashMap<>();
		for (String field : state.sources.keySet()) {
			fields.put(field, state.context.get(field));
		}
		return new PreviewResult(fields, state.sources, state.alerts);
	}

	private void runInput(WorkflowStep step, RunState state) {
		if (step.getFields() != null) {
			for (String field : step.getFields()) {
				if (!state.context.containsKey(field) || state.context.get(field) == null) {
					state.alert(Alert.ERROR, field,
							"Required field '" + field + "' was not provided.");
				} else {
					state.sources.putIfAbsent(field, "Manual input");
				}
			}
		}
		if (step.getOptionalFields() != null) {
			for (String field : step.getOptionalFields()) {
				if (state.context.get(field) != null) {
					state.sources.putIfAbsent(field, "Manual input");
				}
			}
		}
	}

	private void runSource(WorkflowStep step, RunState state) {
		SourceConnector connector = connectorsBySourceId.get(step.getSource());
		if (connector == null) {
			throw new WorkflowRunException("SOURCE_NOT_CONFIGURED",
					"Step '" + step.getId() + "' references unknown source '" + step.getSource() + "'");
		}

		Map<String, Object> resolvedQuery = new HashMap<>();
		if (step.getQuery() != null) {
			for (var entry : step.getQuery().entrySet()) {
				resolvedQuery.put(entry.getKey(), resolveTemplate(entry.getValue(), state.context));
			}
		}

		String sourceLabel = "Source lookup (" + step.getSource() + ")";
		try {
			Map<String, Object> result = connector.query(resolvedQuery);
			for (var entry : result.entrySet()) {
				Object previous = state.context.get(entry.getKey());
				if (previous != null && !previous.equals(entry.getValue())) {
					state.alert(Alert.WARNING, entry.getKey(),
							"'" + entry.getKey() + "' from " + sourceLabel + " (" + entry.getValue()
									+ ") does not match the value already on file (" + previous + ").");
				}
				state.putField(entry.getKey(), entry.getValue(), sourceLabel);
			}
			state.context.put("curpLookupStatus", "found");
		} catch (SourceDataException e) {
			String status = "MATCH_AMBIGUOUS".equals(e.getErrorCode()) ? "ambiguous" : "not_found";
			state.context.put("curpLookupStatus", status);
			state.context.put("curpLookupMessage", e.getMessage());
			state.alert(Alert.ERROR, step.getSource(),
					"Lookup against " + sourceLabel + " did not return a clean match: " + e.getMessage());
		}
	}

	@SuppressWarnings("unchecked")
	private void runExtract(WorkflowStep step, RunState state) {
		// "extractedDocuments" lets a caller supply already-extracted fields
		// directly (fixtures, tests, manual correction) and skips Gemini.
		// Otherwise, a raw uploaded image under "documents" is sent to Gemini.
		Map<String, Object> documentFields = manualOverride(step, state.context);
		boolean usedOverride = !documentFields.isEmpty();
		if (!usedOverride) {
			documentFields = extractWithGemini(step, state);
		}

		if (!usedOverride) {
			Object matchFlag = documentFields.get(DOCUMENT_MATCH_FIELD);
			if (matchFlag instanceof Boolean looksRight && !looksRight) {
				state.alert(Alert.ERROR, step.getDocType(),
						"The uploaded document for '" + step.getDocType()
								+ "' does not look like a legible " + step.resolvedDocLabel()
								+ " — please check it is the right document and re-upload.");
			}
		}

		String sourceLabel = "Uploaded document (" + step.getDocType() + ")";
		if (step.getExtractFields() != null) {
			for (WorkflowStep.ExtractField field : step.getExtractFields()) {
				Object value = documentFields.get(field.getName());
				if ("list".equals(field.getType())) {
					extractListField(field, value, sourceLabel, state);
					continue;
				}
				if (value == null) {
					if (field.isRequired()) {
						state.alert(Alert.ERROR, field.getName(),
								"Could not read required field '" + field.getName() + "' from "
										+ sourceLabel + ".");
					}
					continue;
				}
				if ("date".equals(field.getType()) && !DATE_PATTERN.matcher(String.valueOf(value)).matches()) {
					state.alert(Alert.WARNING, field.getName(),
							"'" + field.getName() + "' read from " + sourceLabel + " ('" + value
									+ "') is not in the expected YYYY-MM-DD format — please verify it was read correctly.");
				}
				state.putField(field.getName(), value, sourceLabel);
			}
		}
	}

	/**
	 * Handles a {@code type: "list"} extract field — a repeating section of
	 * the document (e.g. "accionistas", "reformas") rather than a single
	 * scalar value. The whole list is stored under the field's name as-is
	 * (a {@code List<Map<String,Object>>}); each row is checked against its
	 * {@code itemFields} so a missing required cell on one row becomes a
	 * targeted alert instead of silently dropping that row.
	 */
	@SuppressWarnings("unchecked")
	private void extractListField(WorkflowStep.ExtractField field, Object value, String sourceLabel, RunState state) {
		List<Map<String, Object>> items = value instanceof List<?> list ? (List<Map<String, Object>>) list : null;
		if (items == null || items.isEmpty()) {
			if (field.isRequired()) {
				state.alert(Alert.ERROR, field.getName(),
						"Could not read required list '" + field.getName() + "' from " + sourceLabel + ".");
			}
			return;
		}
		if (field.getItemFields() != null) {
			for (int i = 0; i < items.size(); i++) {
				Map<String, Object> item = items.get(i);
				for (WorkflowStep.ExtractField itemField : field.getItemFields()) {
					if (itemField.isRequired() && item.get(itemField.getName()) == null) {
						state.alert(Alert.WARNING, field.getName() + "[" + i + "]." + itemField.getName(),
								"Could not read '" + itemField.getName() + "' for row " + (i + 1) + " of '"
										+ field.getName() + "' from " + sourceLabel + ".");
					}
				}
			}
		}
		state.putField(field.getName(), items, sourceLabel);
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

	private Map<String, Object> extractWithGemini(WorkflowStep step, RunState state) {
		Object documentsObj = state.context.get("documents");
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
			return geminiExtractionClient.extract(bytes, mimeType, step.resolvedDocLabel(), step.getExtractFields());
		} catch (ExtractionException e) {
			state.alert(Alert.ERROR, step.getDocType(),
					"Could not read the uploaded document for '" + step.getDocType() + "': [" + e.getErrorCode() + "]");
			return Map.of();
		} catch (IllegalArgumentException e) {
			state.alert(Alert.ERROR, step.getDocType(),
					"The uploaded document for '" + step.getDocType() + "' is not valid image data: "
							+ e.getMessage());
			return Map.of();
		}
	}

	private Object buildForm(String formName, RunState state) {
		return switch (formName == null ? "" : formName) {
			case "job-application-form" -> buildJobApplicationForm(state);
			case "dictamen-legal-persona-moral" -> buildLegalOpinionForm(state);
			default -> buildPersonForm(state);
		};
	}

	private PersonForm buildPersonForm(RunState state) {
		Map<String, Object> context = state.context;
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
		form.setSources(state.sources);
		form.setAlerts(state.alerts);
		return form;
	}

	private JobApplicationForm buildJobApplicationForm(RunState state) {
		Map<String, Object> context = state.context;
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
		form.setSources(state.sources);
		form.setAlerts(state.alerts);
		return form;
	}

	private LegalOpinionForm buildLegalOpinionForm(RunState state) {
		Map<String, Object> context = state.context;
		LegalOpinionForm form = new LegalOpinionForm();
		form.setRazonSocial(asString(context.get("razonSocial")));
		form.setProductoSolicitado(asString(context.get("productoSolicitado")));
		form.setCaracter(asString(context.get("caracter")));
		form.setDictamenesRelacionados(asString(context.get("dictamenesRelacionados")));
		form.setDomicilioOperativo(asString(context.get("domicilioOperativo")));
		form.setDomicilioFiscal(asString(context.get("domicilioFiscal")));
		form.setRfc(asString(context.get("rfc")));
		form.setFielPersonaMoral(asString(context.get("fielPersonaMoral")));
		form.setRepresentanteLegal(asString(context.get("representanteLegal")));
		form.setDuracion(asString(context.get("duracion")));
		form.setDomicilioSocial(asString(context.get("domicilioSocial")));
		form.setObjetoSocialPrincipal(asString(context.get("objetoSocialPrincipal")));
		form.setObjetoSocialRelevante(asString(context.get("objetoSocialRelevante")));
		form.setOtorgarGarantiasRespuesta(asString(context.get("otorgarGarantiasRespuesta")));
		form.setOtorgarGarantiasEspecificaciones(asString(context.get("otorgarGarantiasEspecificaciones")));
		form.setObligarseSolidariamenteRespuesta(asString(context.get("obligarseSolidariamenteRespuesta")));
		form.setObligarseSolidariamenteEspecificaciones(asString(context.get("obligarseSolidariamenteEspecificaciones")));
		form.setAvalarRespuesta(asString(context.get("avalarRespuesta")));
		form.setAvalarEspecificaciones(asString(context.get("avalarEspecificaciones")));
		form.setConstitucionDenominacion(asString(context.get("constitucionDenominacion")));
		form.setConstitucionNumeroInstrumento(asString(context.get("constitucionNumeroInstrumento")));
		form.setConstitucionFechaInstrumento(asString(context.get("constitucionFechaInstrumento")));
		form.setConstitucionNotario(asString(context.get("constitucionNotario")));
		form.setConstitucionNotaria(asString(context.get("constitucionNotaria")));
		form.setConstitucionRegistroPublico(asString(context.get("constitucionRegistroPublico")));
		form.setAdministracion(asListOfMaps(context.get("administracion")));
		form.setApoderados(asListOfMaps(context.get("apoderados")));
		form.setAccionistas(asListOfMaps(context.get("accionistas")));
		form.setReformas(asListOfMaps(context.get("reformas")));
		form.setPropietarioRealFechaNacimiento(asString(context.get("propietarioRealFechaNacimiento")));
		form.setPropietarioRealRfc(asString(context.get("propietarioRealRfc")));
		form.setCurp(asString(context.get("curp")));
		form.setPropietarioRealEntidadFederativa(asString(context.get("propietarioRealEntidadFederativa")));
		form.setPropietarioRealPais(asString(context.get("propietarioRealPais")));
		form.setPropietarioRealNacionalidad(asString(context.get("propietarioRealNacionalidad")));
		form.setPropietarioRealFiel(asString(context.get("propietarioRealFiel")));
		form.setPropietarioRealOcupacion(asString(context.get("propietarioRealOcupacion")));
		form.setPropietarioRealTelefono(asString(context.get("propietarioRealTelefono")));
		form.setPropietarioRealCorreo(asString(context.get("propietarioRealCorreo")));
		form.setPropietarioRealDomicilioCalle(asString(context.get("propietarioRealDomicilioCalle")));
		form.setPropietarioRealDomicilioNumExt(asString(context.get("propietarioRealDomicilioNumExt")));
		form.setPropietarioRealDomicilioNumInt(asString(context.get("propietarioRealDomicilioNumInt")));
		form.setPropietarioRealDomicilioColonia(asString(context.get("propietarioRealDomicilioColonia")));
		form.setPropietarioRealDomicilioCp(asString(context.get("propietarioRealDomicilioCp")));
		form.setPropietarioRealDomicilioCiudad(asString(context.get("propietarioRealDomicilioCiudad")));
		form.setPropietarioRealDomicilioEntidad(asString(context.get("propietarioRealDomicilioEntidad")));
		form.setCurpLookupStatus(asString(context.get("curpLookupStatus")));
		form.setCurpLookupMessage(asString(context.get("curpLookupMessage")));
		form.setSources(state.sources);
		form.setAlerts(state.alerts);
		return form;
	}

	private static String asString(Object value) {
		return value == null ? null : String.valueOf(value);
	}

	@SuppressWarnings("unchecked")
	private static List<Map<String, Object>> asListOfMaps(Object value) {
		return value instanceof List<?> list ? (List<Map<String, Object>>) list : null;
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
