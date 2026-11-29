package com.papersi.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papersi.security.CurrentUser;
import com.papersi.notification.NotificationService;
import com.papersi.notification.RunRecord;
import com.papersi.notification.RunStore;
import com.papersi.workflow.AwaitingApprovalException;
import com.papersi.workflow.PreviewResult;
import com.papersi.workflow.WorkflowEngine;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Server-rendered (Thymeleaf) views on top of the same WorkflowLoader/
 * WorkflowEngine the JSON API ({@link com.papersi.api.WorkflowController})
 * uses. Each page render reads live state; nothing here is a static file.
 *
 * <p>The run form is generated from the workflow definition itself: one text
 * input per field an {@code input} step declares, one file upload per
 * {@code docType} an {@code extract} step declares — so a reviewer fills in
 * a normal form and attaches documents, rather than hand-writing the JSON
 * body the underlying engine actually takes.
 */
@Controller
public class WorkflowViewController {

	private static final String FIELD_PREFIX = "field__";
	private static final String FILE_PREFIX = "file__";
	private static final String FILEDATA_PREFIX = "filedata__";

	private final WorkflowLoader workflowLoader;
	private final WorkflowEngine workflowEngine;
	private final ObjectMapper objectMapper;
	private final RunStore runStore;
	private final NotificationService notificationService;

	public WorkflowViewController(WorkflowLoader workflowLoader, WorkflowEngine workflowEngine,
			ObjectMapper objectMapper, RunStore runStore, NotificationService notificationService) {
		this.workflowLoader = workflowLoader;
		this.workflowEngine = workflowEngine;
		this.objectMapper = objectMapper;
		this.runStore = runStore;
		this.notificationService = notificationService;
	}

	@GetMapping("/")
	public String index(Model model) {
		model.addAttribute("workflows", workflowLoader.listAll());
		return "index";
	}

	@GetMapping("/help")
	public String help() {
		return "help";
	}

	@GetMapping("/workflows/{workflowId}")
	public String show(@PathVariable String workflowId, Model model) {
		addRunFormAttributes(workflowLoader.load(workflowId), model);
		return "workflow";
	}

	@PostMapping("/workflows/{workflowId}/preview")
	public String preview(@PathVariable String workflowId, HttpServletRequest request, Model model) {
		WorkflowDefinition workflow = workflowLoader.load(workflowId);
		addRunFormAttributes(workflow, model);

		try {
			Map<String, Object> input = buildInputFromForm(request, workflow);
			model.addAttribute("submittedFields", input);
			model.addAttribute("uploadedDocuments", input.get("documents"));
			PreviewResult preview = workflowEngine.previewDocuments(workflow, input);
			model.addAttribute("preview", preview);
		} catch (WorkflowRunException e) {
			model.addAttribute("error", "[" + e.getErrorCode() + "] " + e.getMessage());
		} catch (IOException e) {
			model.addAttribute("error", "Could not read an uploaded file: " + e.getMessage());
		}
		return "workflow";
	}

	@PostMapping("/workflows/{workflowId}/run")
	public String run(@PathVariable String workflowId, HttpServletRequest request, Model model) {
		WorkflowDefinition workflow = workflowLoader.load(workflowId);
		addRunFormAttributes(workflow, model);

		// Saved as IN_PROGRESS before the engine runs (document extraction over
		// several uploads can take a few seconds) so another request to the run
		// history page during that window sees it, instead of the run only
		// appearing once it's already finished.
		RunRecord record = RunRecord.starting(workflowId, CurrentUser.requireUsername());
		runStore.save(record);
		model.addAttribute("runId", record.getId());

		try {
			Map<String, Object> input = buildInputFromForm(request, workflow);
			model.addAttribute("submittedFields", input);
			model.addAttribute("uploadedDocuments", input.get("documents"));
			Object result = workflowEngine.run(workflow, input);
			Map<String, Object> resultMap = objectMapper.convertValue(result, LinkedHashMap.class);
			model.addAttribute("result", resultMap);

			record.complete(resultMap);
			runStore.save(record);
			notificationService.notifyRunCompleted(record, workflow.getNotifyEmail());
		} catch (AwaitingApprovalException e) {
			record.pauseAgain(e.getState(), e.getApprovalStepId(), e.getResumeFromStepId());
			runStore.save(record);
			model.addAttribute("awaitingApproval", true);
			notificationService.notifyAwaitingApproval(record, e.getApprovalStepId(), workflow.getNotifyEmail());
		} catch (WorkflowRunException e) {
			String message = "[" + e.getErrorCode() + "] " + e.getMessage();
			model.addAttribute("error", message);

			record.fail(message);
			runStore.save(record);
			notificationService.notifyRunFailed(workflowId, record.getId(), message, workflow.getNotifyEmail());
		} catch (IOException e) {
			String message = "Could not read an uploaded file: " + e.getMessage();
			model.addAttribute("error", message);

			record.fail(message);
			runStore.save(record);
			notificationService.notifyRunFailed(workflowId, record.getId(), message, workflow.getNotifyEmail());
		}
		return "workflow";
	}

	private void addRunFormAttributes(WorkflowDefinition workflow, Model model) {
		model.addAttribute("workflow", workflow);
		model.addAttribute("inputFields", collectInputFields(workflow));
		model.addAttribute("extractSteps", collectExtractSteps(workflow));
	}

	private static List<String> collectInputFields(WorkflowDefinition workflow) {
		LinkedHashSet<String> fields = new LinkedHashSet<>();
		for (WorkflowStep step : workflow.getSteps()) {
			if ("input".equals(step.getType())) {
				if (step.getFields() != null) {
					fields.addAll(step.getFields());
				}
				if (step.getOptionalFields() != null) {
					fields.addAll(step.getOptionalFields());
				}
			}
		}
		return new ArrayList<>(fields);
	}

	/**
	 * One entry per distinct {@code docType}, not one per extract step — several
	 * extract steps (e.g. constitutiva/administración/capital social) can share
	 * a single uploaded document. Rendering a file input per step instead of per
	 * docType would produce duplicate {@code file__<docType>} inputs with the
	 * same name, and {@link MultipartHttpServletRequest#getFileMap()} only keeps
	 * one file per name — silently dropping whichever of the duplicates the
	 * reviewer didn't fill in first.
	 */
	private static List<WorkflowStep> collectExtractSteps(WorkflowDefinition workflow) {
		Map<String, WorkflowStep> stepsByDocType = new LinkedHashMap<>();
		for (WorkflowStep step : workflow.getSteps()) {
			if ("extract".equals(step.getType())) {
				stepsByDocType.putIfAbsent(step.getDocType(), step);
			}
		}
		return new ArrayList<>(stepsByDocType.values());
	}

	/**
	 * Reshapes the submitted form (named {@code field__<name>} text inputs and
	 * {@code file__<docType>} file inputs) into the {@code Map<String,Object>}
	 * shape {@link WorkflowEngine} expects: plain fields at the top level, a
	 * {@code documents} map of {@code docType -> {mimeType, data}} for
	 * whatever was uploaded, and — for a {@code field__<name>} whose name
	 * belongs to an {@code extract} step (i.e. the user edited a value the
	 * preview read from a document) — an {@code extractedDocuments} override
	 * so the engine uses the edited value instead of re-running SI extraction
	 * on that document.
	 */
	private static Map<String, Object> buildInputFromForm(HttpServletRequest request, WorkflowDefinition workflow)
			throws IOException {
		Map<String, String> submittedFields = new LinkedHashMap<>();
		for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
			if (entry.getKey().startsWith(FIELD_PREFIX) && entry.getValue().length > 0) {
				String value = entry.getValue()[0];
				if (value != null && !value.isBlank()) {
					submittedFields.put(entry.getKey().substring(FIELD_PREFIX.length()), value.trim());
				}
			}
		}

		Map<String, Object> extractedDocuments = new LinkedHashMap<>();
		for (WorkflowStep step : workflow.getSteps()) {
			if (!"extract".equals(step.getType()) || step.getExtractFields() == null) {
				continue;
			}
			Map<String, Object> overrides = new LinkedHashMap<>();
			for (WorkflowStep.ExtractField field : step.getExtractFields()) {
				String value = submittedFields.remove(field.getName());
				if (value != null) {
					overrides.put(field.getName(), value);
				}
			}
			if (!overrides.isEmpty()) {
				extractedDocuments.put(step.getDocType(), overrides);
			}
		}

		Map<String, Object> input = new LinkedHashMap<>(submittedFields);
		if (!extractedDocuments.isEmpty()) {
			input.put("extractedDocuments", extractedDocuments);
		}

		if (request instanceof MultipartHttpServletRequest multipart) {
			Map<String, Object> documents = new LinkedHashMap<>();
			for (Map.Entry<String, MultipartFile> entry : multipart.getFileMap().entrySet()) {
				MultipartFile file = entry.getValue();
				if (entry.getKey().startsWith(FILE_PREFIX) && !file.isEmpty()) {
					String docType = entry.getKey().substring(FILE_PREFIX.length());
					String mimeType = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
					documents.put(docType, Map.of(
							"mimeType", mimeType,
							"data", Base64.getEncoder().encodeToString(file.getBytes())));
				}
			}
			// A document's file input never gets refilled by the browser after a
			// page reload (e.g. after "Preview documents"), so without this, a
			// Preview -> "Run workflow" click would silently drop every document
			// that wasn't freshly re-selected. The preview/run pages re-emit each
			// uploaded document's bytes as a filedata__<docType> hidden field, and
			// this fills in from there for any docType with no fresh upload.
			for (Map.Entry<String, String[]> entry : request.getParameterMap().entrySet()) {
				if (!entry.getKey().startsWith(FILEDATA_PREFIX) || entry.getValue().length == 0) {
					continue;
				}
				String docType = entry.getKey().substring(FILEDATA_PREFIX.length());
				if (documents.containsKey(docType)) {
					continue;
				}
				String raw = entry.getValue()[0];
				int sep = raw == null ? -1 : raw.indexOf(':');
				if (sep <= 0) {
					continue;
				}
				documents.put(docType, Map.of(
						"mimeType", raw.substring(0, sep),
						"data", raw.substring(sep + 1)));
			}
			if (!documents.isEmpty()) {
				input.put("documents", documents);
			}
		}

		return input;
	}
}
