package com.papersi.web;

import com.papersi.notification.NotificationService;
import com.papersi.notification.RunRecord;
import com.papersi.notification.RunStore;
import com.papersi.security.CurrentUser;
import com.papersi.workflow.AwaitingApprovalException;
import com.papersi.workflow.WorkflowEngine;
import com.papersi.workflow.WorkflowLoader;
import com.papersi.workflow.WorkflowRunException;
import com.papersi.workflow.model.WorkflowDefinition;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The page a run-finished/run-failed/awaiting-approval email links to:
 * shows the persisted {@link RunRecord} and, for one paused at an {@code
 * approval} step, lets a reviewer approve it — which actually resumes the
 * engine from where it paused (see {@link WorkflowEngine#resume}), not just
 * a cosmetic flag. A workflow with several {@code approval} steps cycles
 * back through {@code AWAITING_APPROVAL} each time one is reached.
 */
@Controller
public class RunViewController {

	private final RunStore runStore;
	private final WorkflowLoader workflowLoader;
	private final WorkflowEngine workflowEngine;
	private final NotificationService notificationService;
	private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;

	public RunViewController(RunStore runStore, WorkflowLoader workflowLoader, WorkflowEngine workflowEngine,
			NotificationService notificationService, com.fasterxml.jackson.databind.ObjectMapper objectMapper) {
		this.runStore = runStore;
		this.workflowLoader = workflowLoader;
		this.workflowEngine = workflowEngine;
		this.notificationService = notificationService;
		this.objectMapper = objectMapper;
	}

	@GetMapping("/workflows/{workflowId}/runs")
	public String listForWorkflow(@PathVariable String workflowId, Model model) {
		model.addAttribute("workflowId", workflowId);
		model.addAttribute("runs", runStore.listByWorkflow(workflowId, CurrentUser.requireUsername()));
		return "run-list";
	}

	@GetMapping("/runs/{runId}")
	public String show(@PathVariable String runId, Model model) {
		model.addAttribute("run", findOrNotFound(runId));
		return "run";
	}

	@PostMapping("/runs/{runId}/approve")
	public String approve(@PathVariable String runId, Model model) {
		RunRecord record = findOrNotFound(runId);

		if (record.getStatus() != RunRecord.Status.AWAITING_APPROVAL) {
			// A COMPLETED run with no approval step in its workflow: approval
			// here is just the reviewer's sign-off, nothing left to resume.
			record.approve();
			runStore.save(record);
			model.addAttribute("run", record);
			return "run";
		}

		WorkflowDefinition workflow = workflowLoader.load(record.getWorkflowId());
		try {
			Object result = workflowEngine.resume(workflow, record.getPausedState(), record.getResumeFromStepId());
			Map<String, Object> resultMap = objectMapper.convertValue(result, LinkedHashMap.class);
			record.completeAfterResume(resultMap);
			runStore.save(record);
			notificationService.notifyRunCompleted(record, workflow.getNotifyEmail());
		} catch (AwaitingApprovalException e) {
			record.pauseAgain(e.getState(), e.getApprovalStepId(), e.getResumeFromStepId());
			runStore.save(record);
			notificationService.notifyAwaitingApproval(record, e.getApprovalStepId(), workflow.getNotifyEmail());
		} catch (WorkflowRunException e) {
			record.failAfterResume("[" + e.getErrorCode() + "] " + e.getMessage());
			runStore.save(record);
			notificationService.notifyRunFailed(record.getWorkflowId(), record.getId(), record.getErrorMessage(),
					workflow.getNotifyEmail());
		}

		model.addAttribute("run", record);
		return "run";
	}

	private RunRecord findOrNotFound(String runId) {
		RunRecord record = runStore.find(runId, CurrentUser.requireUsername());
		if (record == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No run found with id " + runId);
		}
		return record;
	}
}
