package com.papersi.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papersi.workflow.WorkflowLoader;
import com.papersi.workflow.WorkflowRunException;
import com.papersi.workflow.model.WorkflowDefinition;
import com.papersi.workflow.model.WorkflowStep;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lets a user build a new workflow definition from the UI instead of hand-
 * writing JSON under {@code src/main/resources/workflows}. Created
 * workflows are held by {@link WorkflowLoader#register} (backed by
 * {@link com.papersi.workflow.CustomWorkflowStore}) — in-memory only, since
 * this POC has no database (see papersi-stack's "Database — not set up
 * yet" note); they do not survive an app restart.
 */
@Controller
public class WorkflowBuilderController {

	private static final Pattern WORKFLOW_ID_PATTERN = Pattern.compile("[A-Za-z0-9-]+");
	private static final Set<String> VALID_STEP_TYPES =
			Set.of("input", "source", "extract", "fill", "approval", "render", "email");
	private static final Pattern STEP_INDEX_PATTERN = Pattern.compile("step_(\\d+)_type");

	private final WorkflowLoader workflowLoader;
	private final ObjectMapper objectMapper;

	public WorkflowBuilderController(WorkflowLoader workflowLoader, ObjectMapper objectMapper) {
		this.workflowLoader = workflowLoader;
		this.objectMapper = objectMapper;
	}

	@GetMapping("/workflows/new")
	public String newWorkflowForm(Model model) {
		model.addAttribute("error", null);
		model.addAttribute("editing", false);
		model.addAttribute("workflow", null);
		model.addAttribute("stepRows", toFormRows(List.of(blankStep())));
		return "workflow-new";
	}

	@GetMapping("/workflows/{workflowId}/edit")
	public String editWorkflowForm(@PathVariable String workflowId, Model model) {
		model.addAttribute("error", null);
		model.addAttribute("editing", true);
		try {
			WorkflowDefinition workflow = workflowLoader.load(workflowId);
			model.addAttribute("workflow", workflow);
			model.addAttribute("stepRows", toFormRows(workflow.getSteps()));
		} catch (WorkflowRunException e) {
			model.addAttribute("error", "[" + e.getErrorCode() + "] " + e.getMessage());
			model.addAttribute("workflow", null);
			model.addAttribute("stepRows", List.of());
		}
		return "workflow-new";
	}

	private static WorkflowStep blankStep() {
		WorkflowStep step = new WorkflowStep();
		step.setType("input");
		return step;
	}

	/** View-model row for one step in the builder form — precomputed so the template needs no parsing logic. */
	public record StepFormRow(int index, String id, String type, String fieldsCsv, String optionalFieldsCsv,
			String source, String queryLines, String docType, String extractFieldLines, String form,
			String serviceUrl, String credentialEnvVar, String to, String subject, boolean attachRendered) {
	}

	private static List<StepFormRow> toFormRows(List<WorkflowStep> steps) {
		List<StepFormRow> rows = new ArrayList<>();
		for (int i = 0; i < steps.size(); i++) {
			WorkflowStep s = steps.get(i);
			rows.add(new StepFormRow(
					i,
					nullToEmpty(s.getId()),
					nullToEmpty(s.getType()),
					joinCsv(s.getFields()),
					joinCsv(s.getOptionalFields()),
					nullToEmpty(s.getSource()),
					joinQueryLines(s.getQuery()),
					nullToEmpty(s.getDocType()),
					joinExtractFieldLines(s.getExtractFields()),
					nullToEmpty(s.getForm()),
					nullToEmpty(s.getServiceUrl()),
					nullToEmpty(s.getCredentialEnvVar()),
					nullToEmpty(s.getTo()),
					nullToEmpty(s.getSubject()),
					s.isAttachRendered()));
		}
		return rows;
	}

	private static String joinCsv(List<String> values) {
		return values == null ? "" : String.join(", ", values);
	}

	private static String joinQueryLines(java.util.Map<String, String> query) {
		if (query == null) {
			return "";
		}
		StringBuilder sb = new StringBuilder();
		for (var entry : query.entrySet()) {
			sb.append(entry.getKey()).append('=').append(entry.getValue()).append('\n');
		}
		return sb.toString().strip();
	}

	private static String joinExtractFieldLines(List<WorkflowStep.ExtractField> fields) {
		if (fields == null) {
			return "";
		}
		StringBuilder sb = new StringBuilder();
		for (WorkflowStep.ExtractField f : fields) {
			sb.append(f.getName()).append(':').append(f.getType()).append(':').append(f.isRequired()).append('\n');
		}
		return sb.toString().strip();
	}

	private static String nullToEmpty(String value) {
		return value == null ? "" : value;
	}

	/**
	 * Loads a pasted/uploaded workflow JSON document into the builder for
	 * review — it is not saved until the user clicks "Create workflow".
	 * Any parse or validation failure is shown as an error and the builder
	 * falls back to a blank step so the form still renders.
	 */
	@PostMapping("/workflows/import")
	public String importJson(@RequestParam(name = "workflowJson", required = false) String workflowJson, Model model) {
		model.addAttribute("editing", false);
		try {
			if (workflowJson == null || workflowJson.isBlank()) {
				throw new WorkflowRunException("INVALID_WORKFLOW_JSON", "Paste or choose a workflow JSON file first.");
			}
			WorkflowDefinition definition = objectMapper.readValue(workflowJson, WorkflowDefinition.class);
			validate(definition);
			model.addAttribute("error", null);
			model.addAttribute("workflow", definition);
			model.addAttribute("stepRows", toFormRows(definition.getSteps()));
		} catch (WorkflowRunException e) {
			model.addAttribute("error", "[" + e.getErrorCode() + "] " + e.getMessage());
			model.addAttribute("workflow", null);
			model.addAttribute("stepRows", toFormRows(List.of(blankStep())));
		} catch (Exception e) {
			model.addAttribute("error", "[INVALID_WORKFLOW_JSON] Not valid workflow JSON: " + e.getMessage());
			model.addAttribute("workflow", null);
			model.addAttribute("stepRows", toFormRows(List.of(blankStep())));
		}
		return "workflow-new";
	}

	/** Same checks {@link #parse} applies to a form-built definition, run here against an imported one. */
	private void validate(WorkflowDefinition definition) {
		String workflowId = definition.getWorkflowId();
		if (workflowId == null || workflowId.isEmpty() || !WORKFLOW_ID_PATTERN.matcher(workflowId).matches()) {
			throw new WorkflowRunException("INVALID_WORKFLOW_DEFINITION",
					"Workflow id must be non-empty and contain only letters, digits and hyphens.");
		}
		List<WorkflowStep> steps = definition.getSteps();
		if (steps == null || steps.isEmpty()) {
			throw new WorkflowRunException("INVALID_WORKFLOW_DEFINITION", "A workflow needs at least one step.");
		}
		for (WorkflowStep step : steps) {
			if (step.getId() == null || step.getId().isEmpty()) {
				throw new WorkflowRunException("INVALID_WORKFLOW_DEFINITION", "Every step needs an id.");
			}
			if (!VALID_STEP_TYPES.contains(step.getType())) {
				throw new WorkflowRunException("INVALID_WORKFLOW_DEFINITION",
						"Step '" + step.getId() + "' has an unknown type '" + step.getType() + "'.");
			}
		}
	}

	@PostMapping("/workflows")
	public String create(HttpServletRequest request, Model model) {
		try {
			WorkflowDefinition definition = parse(request, null);
			workflowLoader.register(definition);
			return "redirect:/workflows/" + definition.getWorkflowId();
		} catch (WorkflowRunException e) {
			model.addAttribute("error", "[" + e.getErrorCode() + "] " + e.getMessage());
			model.addAttribute("editing", false);
			model.addAttribute("workflow", null);
			model.addAttribute("stepRows", toFormRows(List.of(blankStep())));
			return "workflow-new";
		}
	}

	/**
	 * Updates a workflow that already exists (classpath fixture or a
	 * previously-saved custom one) — saving under its existing id always
	 * shadows the classpath version from then on, same as a brand new save;
	 * see {@link WorkflowLoader#listAll}.
	 */
	@PostMapping("/workflows/{workflowId}")
	public String update(@PathVariable String workflowId, HttpServletRequest request, Model model) {
		try {
			WorkflowDefinition definition = parse(request, workflowId);
			workflowLoader.register(definition);
			return "redirect:/workflows/" + definition.getWorkflowId();
		} catch (WorkflowRunException e) {
			model.addAttribute("error", "[" + e.getErrorCode() + "] " + e.getMessage());
			model.addAttribute("editing", true);
			model.addAttribute("workflow", null);
			model.addAttribute("stepRows", toFormRows(List.of(blankStep())));
			return "workflow-new";
		}
	}

	/**
	 * @param forcedWorkflowId on an update, the id from the URL path — the
	 *                         form's own workflowId field is ignored so an
	 *                         edit can never silently rename a workflow.
	 *                         Null on a create, where the form field is used.
	 */
	private WorkflowDefinition parse(HttpServletRequest request, String forcedWorkflowId) {
		String workflowId = forcedWorkflowId != null ? forcedWorkflowId : trimmed(request.getParameter("workflowId"));
		if (workflowId.isEmpty() || !WORKFLOW_ID_PATTERN.matcher(workflowId).matches()) {
			throw new WorkflowRunException("INVALID_WORKFLOW_DEFINITION",
					"Workflow id must be non-empty and contain only letters, digits and hyphens.");
		}

		List<WorkflowStep> steps = parseSteps(request);
		if (steps.isEmpty()) {
			throw new WorkflowRunException("INVALID_WORKFLOW_DEFINITION", "A workflow needs at least one step.");
		}
		for (int i = 0; i < steps.size(); i++) {
			WorkflowStep step = steps.get(i);
			step.setNext(i + 1 < steps.size() ? steps.get(i + 1).getId() : null);
		}

		WorkflowDefinition definition = new WorkflowDefinition();
		definition.setWorkflowId(workflowId);
		definition.setVersion(parseIntOrDefault(request.getParameter("version"), 1));
		definition.setMaxIterations(parseIntOrDefault(request.getParameter("maxIterations"), 1));
		definition.setSteps(steps);
		String notifyEmail = trimmed(request.getParameter("notifyEmail"));
		definition.setNotifyEmail(notifyEmail.isEmpty() ? null : notifyEmail);
		return definition;
	}

	private List<WorkflowStep> parseSteps(HttpServletRequest request) {
		Set<Integer> indices = new TreeSet<>();
		for (Object key : request.getParameterMap().keySet()) {
			Matcher matcher = STEP_INDEX_PATTERN.matcher((String) key);
			if (matcher.matches()) {
				indices.add(Integer.parseInt(matcher.group(1)));
			}
		}

		List<WorkflowStep> steps = new ArrayList<>();
		for (int index : indices) {
			String prefix = "step_" + index + "_";
			String type = trimmed(request.getParameter(prefix + "type"));
			String id = trimmed(request.getParameter(prefix + "id"));
			if (type.isEmpty() && id.isEmpty()) {
				continue; // row was added in the UI then left empty
			}
			if (id.isEmpty()) {
				throw new WorkflowRunException("INVALID_WORKFLOW_DEFINITION", "Every step needs an id.");
			}
			if (!VALID_STEP_TYPES.contains(type)) {
				throw new WorkflowRunException("INVALID_WORKFLOW_DEFINITION",
						"Step '" + id + "' has an unknown type '" + type + "'.");
			}

			WorkflowStep step = new WorkflowStep();
			step.setId(id);
			step.setType(type);

			switch (type) {
				case "input" -> {
					step.setFields(splitCsv(request.getParameter(prefix + "fields")));
					step.setOptionalFields(splitCsv(request.getParameter(prefix + "optionalFields")));
				}
				case "source" -> {
					step.setSource(trimmed(request.getParameter(prefix + "source")));
					step.setQuery(parseKeyValueLines(request.getParameter(prefix + "query")));
					String serviceUrl = trimmed(request.getParameter(prefix + "serviceUrl"));
					step.setServiceUrl(serviceUrl.isEmpty() ? null : serviceUrl);
					String credentialEnvVar = trimmed(request.getParameter(prefix + "credentialEnvVar"));
					step.setCredentialEnvVar(credentialEnvVar.isEmpty() ? null : credentialEnvVar);
				}
				case "extract" -> {
					step.setDocType(trimmed(request.getParameter(prefix + "docType")));
					step.setExtractFields(parseExtractFieldLines(request.getParameter(prefix + "extractFields")));
				}
				case "fill" -> {
					String form = trimmed(request.getParameter(prefix + "form"));
					step.setForm(form.isEmpty() ? "person-form" : form);
				}
				case "email" -> {
					step.setTo(trimmed(request.getParameter(prefix + "to")));
					String subject = trimmed(request.getParameter(prefix + "subject"));
					step.setSubject(subject.isEmpty() ? null : subject);
					// Unchecked checkboxes submit no parameter at all — presence is "checked".
					step.setAttachRendered(request.getParameter(prefix + "attachRendered") != null);
				}
				case "render", "approval" -> { /* no extra fields — id/type/next is enough */ }
				default -> throw new IllegalStateException("unreachable: validated above");
			}
			steps.add(step);
		}
		return steps;
	}

	private static List<String> splitCsv(String raw) {
		if (raw == null || raw.isBlank()) {
			return List.of();
		}
		LinkedHashSet<String> values = new LinkedHashSet<>();
		for (String part : raw.split(",")) {
			String trimmed = part.trim();
			if (!trimmed.isEmpty()) {
				values.add(trimmed);
			}
		}
		return new ArrayList<>(values);
	}

	private static java.util.Map<String, String> parseKeyValueLines(String raw) {
		java.util.Map<String, String> result = new java.util.LinkedHashMap<>();
		for (String line : lines(raw)) {
			int eq = line.indexOf('=');
			if (eq <= 0) {
				throw new WorkflowRunException("INVALID_WORKFLOW_DEFINITION",
						"Query line '" + line + "' must look like key={{template}}.");
			}
			result.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
		}
		return result;
	}

	private static List<WorkflowStep.ExtractField> parseExtractFieldLines(String raw) {
		List<WorkflowStep.ExtractField> fields = new ArrayList<>();
		for (String line : lines(raw)) {
			String[] parts = line.split(":", -1);
			WorkflowStep.ExtractField field = new WorkflowStep.ExtractField();
			field.setName(parts[0].trim());
			field.setType(parts.length > 1 && !parts[1].isBlank() ? parts[1].trim() : "string");
			field.setRequired(parts.length > 2 && "true".equalsIgnoreCase(parts[2].trim()));
			if (field.getName().isEmpty()) {
				throw new WorkflowRunException("INVALID_WORKFLOW_DEFINITION",
						"Extract field line '" + line + "' needs a field name.");
			}
			fields.add(field);
		}
		return fields;
	}

	private static List<String> lines(String raw) {
		if (raw == null || raw.isBlank()) {
			return List.of();
		}
		List<String> result = new ArrayList<>();
		for (String line : raw.split("\\r?\\n")) {
			String trimmed = line.trim();
			if (!trimmed.isEmpty()) {
				result.add(trimmed);
			}
		}
		return result;
	}

	private static String trimmed(String value) {
		return value == null ? "" : value.trim();
	}

	private static int parseIntOrDefault(String value, int defaultValue) {
		if (value == null || value.isBlank()) {
			return defaultValue;
		}
		try {
			return Integer.parseInt(value.trim());
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}
}
