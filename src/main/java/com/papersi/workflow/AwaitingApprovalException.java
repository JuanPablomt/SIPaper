package com.papersi.workflow;

/**
 * Thrown by {@link WorkflowEngine} when a run reaches an {@code approval}
 * step — not an error, a pause signal. The caller (a web controller) is
 * expected to persist {@link #getState()} and resume later via {@link
 * WorkflowEngine#resume} with {@link #getResumeFromStepId()} once a human
 * approves. A workflow can have several {@code approval} steps; each one
 * pauses the same way, independently.
 */
public class AwaitingApprovalException extends RuntimeException {

	private final RunState state;
	private final String approvalStepId;
	private final String resumeFromStepId;

	public AwaitingApprovalException(RunState state, String approvalStepId, String resumeFromStepId) {
		super("Workflow paused at approval step '" + approvalStepId + "'");
		this.state = state;
		this.approvalStepId = approvalStepId;
		this.resumeFromStepId = resumeFromStepId;
	}

	public RunState getState() {
		return state;
	}

	public String getApprovalStepId() {
		return approvalStepId;
	}

	/** Null when the approval step was the last step in the workflow (nothing left to resume). */
	public String getResumeFromStepId() {
		return resumeFromStepId;
	}
}
