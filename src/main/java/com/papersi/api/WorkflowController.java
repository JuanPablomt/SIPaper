package com.papersi.api;

import com.papersi.workflow.WorkflowEngine;
import com.papersi.workflow.WorkflowLoader;
import com.papersi.workflow.WorkflowRunException;
import com.papersi.workflow.model.WorkflowDefinition;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/workflows")
public class WorkflowController {

	private final WorkflowLoader workflowLoader;
	private final WorkflowEngine workflowEngine;

	public WorkflowController(WorkflowLoader workflowLoader, WorkflowEngine workflowEngine) {
		this.workflowLoader = workflowLoader;
		this.workflowEngine = workflowEngine;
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

	@ExceptionHandler(WorkflowRunException.class)
	public ResponseEntity<Map<String, String>> handle(WorkflowRunException e) {
		HttpStatus status = "WORKFLOW_NOT_FOUND".equals(e.getErrorCode())
				? HttpStatus.NOT_FOUND
				: HttpStatus.BAD_REQUEST;
		return ResponseEntity.status(status)
				.body(Map.of("errorCode", e.getErrorCode(), "message", e.getMessage()));
	}
}
