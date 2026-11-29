package com.papersi.notification;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Postgres-backed row for {@link RunRecord}, scoped to the account that
 * started the run (see {@link RunStore}) — the JSON-shaped fields
 * ({@code resultJson}/{@code pausedStateJson}) are serialized the same way
 * {@code WorkflowEntity} stores a workflow definition, to avoid modeling
 * {@link com.papersi.workflow.RunState}'s nested maps relationally.
 */
@Entity
@Table(name = "run_record")
public class RunEntity {

	@Id
	private String id;

	@Column(name = "workflow_id", nullable = false)
	private String workflowId;

	@Column(nullable = false)
	private String owner;

	@Column(name = "started_at", nullable = false)
	private Instant startedAt;

	@Column(nullable = false)
	private String status;

	@Lob
	@Column(name = "result_json")
	private String resultJson;

	@Column(name = "error_message")
	private String errorMessage;

	@Column(nullable = false)
	private boolean approved;

	@Lob
	@Column(name = "paused_state_json")
	private String pausedStateJson;

	@Column(name = "approval_step_id")
	private String approvalStepId;

	@Column(name = "resume_from_step_id")
	private String resumeFromStepId;

	protected RunEntity() {
		// JPA
	}

	public RunEntity(String id, String workflowId, String owner, Instant startedAt) {
		this.id = id;
		this.workflowId = workflowId;
		this.owner = owner;
		this.startedAt = startedAt;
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

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getResultJson() {
		return resultJson;
	}

	public void setResultJson(String resultJson) {
		this.resultJson = resultJson;
	}

	public String getErrorMessage() {
		return errorMessage;
	}

	public void setErrorMessage(String errorMessage) {
		this.errorMessage = errorMessage;
	}

	public boolean isApproved() {
		return approved;
	}

	public void setApproved(boolean approved) {
		this.approved = approved;
	}

	public String getPausedStateJson() {
		return pausedStateJson;
	}

	public void setPausedStateJson(String pausedStateJson) {
		this.pausedStateJson = pausedStateJson;
	}

	public String getApprovalStepId() {
		return approvalStepId;
	}

	public void setApprovalStepId(String approvalStepId) {
		this.approvalStepId = approvalStepId;
	}

	public String getResumeFromStepId() {
		return resumeFromStepId;
	}

	public void setResumeFromStepId(String resumeFromStepId) {
		this.resumeFromStepId = resumeFromStepId;
	}
}
