package com.papersi.notification;

import com.papersi.workflow.RunState;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * A persisted record of one workflow run, so an emailed notification link
 * (e.g. {@code /runs/{id}}) has something to point at and a reviewer has
 * something to approve. In-memory only — see {@link RunStore} — this POC
 * has no database (papersi-stack's "Database — not set up yet" note).
 *
 * <p>A run that reaches an {@code approval} step is {@code
 * AWAITING_APPROVAL}: {@link #getPausedState()}/{@link #getResumeFromStepId()}
 * hold what {@link com.papersi.workflow.WorkflowEngine#resume} needs to
 * continue once a reviewer approves — a workflow with several {@code
 * approval} steps just cycles back through this same state each time.
 */
public class RunRecord {

	public enum Status { IN_PROGRESS, COMPLETED, FAILED, AWAITING_APPROVAL }

	private final String id;
	private final String workflowId;
	private final String owner;
	private final Instant startedAt;
	private volatile Status status;
	private volatile Map<String, Object> result;
	private volatile String errorMessage;
	private volatile boolean approved;

	private volatile RunState pausedState;
	private volatile String approvalStepId;
	private volatile String resumeFromStepId;

	private RunRecord(String workflowId, String owner, Status status, Map<String, Object> result, String errorMessage) {
		this.id = UUID.randomUUID().toString();
		this.workflowId = workflowId;
		this.owner = owner;
		this.startedAt = Instant.now();
		this.status = status;
		this.result = result;
		this.errorMessage = errorMessage;
	}

	/** Reconstructs a record read back from {@code RunRepository} — see {@link RunStore}. */
	RunRecord(String id, String workflowId, String owner, Instant startedAt, Status status, Map<String, Object> result,
			String errorMessage, boolean approved, RunState pausedState, String approvalStepId, String resumeFromStepId) {
		this.id = id;
		this.workflowId = workflowId;
		this.owner = owner;
		this.startedAt = startedAt;
		this.status = status;
		this.result = result;
		this.errorMessage = errorMessage;
		this.approved = approved;
		this.pausedState = pausedState;
		this.approvalStepId = approvalStepId;
		this.resumeFromStepId = resumeFromStepId;
	}

	public static RunRecord completed(String workflowId, String owner, Map<String, Object> result) {
		return new RunRecord(workflowId, owner, Status.COMPLETED, result, null);
	}

	/**
	 * Saved to {@link RunStore} before the engine actually runs, so a run that
	 * takes a few seconds (document extraction over several uploads) shows up
	 * as IN_PROGRESS in the run history for the duration of the request instead
	 * of only appearing once it's already done. {@link #complete}/{@link #fail}
	 * transition this same record in place once the run finishes.
	 */
	public static RunRecord starting(String workflowId, String owner) {
		return new RunRecord(workflowId, owner, Status.IN_PROGRESS, null, null);
	}

	public static RunRecord failed(String workflowId, String owner, String errorMessage) {
		return new RunRecord(workflowId, owner, Status.FAILED, null, errorMessage);
	}

	public static RunRecord awaitingApproval(String workflowId, String owner, RunState pausedState, String approvalStepId,
			String resumeFromStepId) {
		RunRecord record = new RunRecord(workflowId, owner, Status.AWAITING_APPROVAL, null, null);
		record.pausedState = pausedState;
		record.approvalStepId = approvalStepId;
		record.resumeFromStepId = resumeFromStepId;
		return record;
	}

	public String getId() {
		return id;
	}

	public String getWorkflowId() {
		return workflowId;
	}

	public String getOwner() {
		return owner;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Status getStatus() {
		return status;
	}

	public Map<String, Object> getResult() {
		return result;
	}

	public String getErrorMessage() {
		return errorMessage;
	}

	public boolean isApproved() {
		return approved;
	}

	/** Marks this run approved without resuming anything — used once a COMPLETED run's result is accepted as-is. */
	public void approve() {
		this.approved = true;
	}

	public RunState getPausedState() {
		return pausedState;
	}

	public String getApprovalStepId() {
		return approvalStepId;
	}

	public String getResumeFromStepId() {
		return resumeFromStepId;
	}

	/** Moves an IN_PROGRESS record to COMPLETED once the first (non-resumed) run finishes. */
	public void complete(Map<String, Object> result) {
		this.status = Status.COMPLETED;
		this.result = result;
	}

	/** Moves an IN_PROGRESS record to FAILED. */
	public void fail(String errorMessage) {
		this.status = Status.FAILED;
		this.errorMessage = errorMessage;
	}

	/** Moves a paused run forward to COMPLETED once {@link com.papersi.workflow.WorkflowEngine#resume} reaches fill. */
	public void completeAfterResume(Map<String, Object> result) {
		this.status = Status.COMPLETED;
		this.result = result;
		this.pausedState = null;
		this.approvalStepId = null;
		this.resumeFromStepId = null;
	}

	/** Moves a paused run back to AWAITING_APPROVAL at the next approval gate (multiple approval steps). */
	public void pauseAgain(RunState pausedState, String approvalStepId, String resumeFromStepId) {
		this.status = Status.AWAITING_APPROVAL;
		this.pausedState = pausedState;
		this.approvalStepId = approvalStepId;
		this.resumeFromStepId = resumeFromStepId;
	}

	/** Moves a paused run to FAILED when resuming hits a hard error. */
	public void failAfterResume(String errorMessage) {
		this.status = Status.FAILED;
		this.errorMessage = errorMessage;
		this.pausedState = null;
		this.approvalStepId = null;
		this.resumeFromStepId = null;
	}
}
