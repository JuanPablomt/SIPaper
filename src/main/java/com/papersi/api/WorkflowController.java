package com.papersi.api;

import com.papersi.legal.LegalOpinionDocxRenderer;
import com.papersi.legal.LegalOpinionForm;
import com.papersi.workflow.WorkflowEngine;
import com.papersi.workflow.WorkflowLoader;
import com.papersi.workflow.WorkflowRunException;
import com.papersi.workflow.model.WorkflowDefinition;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/workflows")
public class WorkflowController {

	private static final MediaType DOCX_MEDIA_TYPE = MediaType.parseMediaType(
			"application/vnd.openxmlformats-officedocument.wordprocessingml.document");

	private final WorkflowLoader workflowLoader;
	private final WorkflowEngine workflowEngine;
	private final LegalOpinionDocxRenderer legalOpinionDocxRenderer;

	public WorkflowController(WorkflowLoader workflowLoader, WorkflowEngine workflowEngine,
			LegalOpinionDocxRenderer legalOpinionDocxRenderer) {
		this.workflowLoader = workflowLoader;
		this.workflowEngine = workflowEngine;
		this.legalOpinionDocxRenderer = legalOpinionDocxRenderer;
	}

	@GetMapping
	public List<WorkflowDefinition> listAll() {
		return workflowLoader.listAll();
	}

	@GetMapping("/{workflowId}")
	public WorkflowDefinition get(@PathVariable String workflowId) {
		return workflowLoader.load(workflowId);
	}

	@PostMapping("/{workflowId}/run")
	public Object run(@PathVariable String workflowId, @RequestBody Map<String, Object> input) {
		WorkflowDefinition workflow = workflowLoader.load(workflowId);
		return workflowEngine.run(workflow, input);
	}

	/**
	 * Runs the workflow and returns its result as a downloadable .docx instead
	 * of JSON — the "Dictamen automatizado... archivo Word editable" entregable
	 * from the Legal 360 brief. Only workflows that fill a {@link
	 * LegalOpinionForm} support this today; anything else is a 400.
	 */
	@PostMapping("/{workflowId}/run/docx")
	public ResponseEntity<byte[]> runDocx(@PathVariable String workflowId, @RequestBody Map<String, Object> input) {
		WorkflowDefinition workflow = workflowLoader.load(workflowId);
		Object result = workflowEngine.run(workflow, input);
		if (!(result instanceof LegalOpinionForm form)) {
			throw new WorkflowRunException("DOCX_NOT_SUPPORTED",
					"Workflow '" + workflowId + "' does not produce a document that can be exported to Word");
		}

		byte[] docx = legalOpinionDocxRenderer.render(form);
		String filename = "dictamen-legal-" + sanitizeFilename(form.getRazonSocial()) + ".docx";

		return ResponseEntity.ok()
				.contentType(DOCX_MEDIA_TYPE)
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
				.body(docx);
	}

	private static String sanitizeFilename(String razonSocial) {
		String base = razonSocial == null || razonSocial.isBlank() ? "sin-nombre" : razonSocial;
		return base.trim().replaceAll("[^a-zA-Z0-9-]+", "-").toLowerCase();
	}

	@ExceptionHandler(WorkflowRunException.class)
	public ResponseEntity<Map<String, String>> handle(WorkflowRunException e) {
		HttpStatus status = "WORKFLOW_NOT_FOUND".equals(e.getErrorCode())
				? HttpStatus.NOT_FOUND
				: HttpStatus.BAD_REQUEST;
		return ResponseEntity.status(status)
				.body(Map.of("errorCode", e.getErrorCode(), "message", e.getMessage()));
	}
}
