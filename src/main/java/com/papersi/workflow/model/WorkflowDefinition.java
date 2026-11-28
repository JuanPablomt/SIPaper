package com.papersi.workflow.model;

import java.util.List;

public class WorkflowDefinition {

	private String workflowId;
	private int version;
	private List<WorkflowStep> steps;
	private int maxIterations = 1;

	public String getWorkflowId() {
		return workflowId;
	}

	public void setWorkflowId(String workflowId) {
		this.workflowId = workflowId;
	}

	public int getVersion() {
		return version;
	}

	public void setVersion(int version) {
		this.version = version;
	}

	public List<WorkflowStep> getSteps() {
		return steps;
	}

	public void setSteps(List<WorkflowStep> steps) {
		this.steps = steps;
	}

	public int getMaxIterations() {
		return maxIterations;
	}

	public void setMaxIterations(int maxIterations) {
		this.maxIterations = maxIterations;
	}

	public WorkflowStep firstStep() {
		if (steps == null || steps.isEmpty()) {
			throw new IllegalStateException("Workflow '" + workflowId + "' has no steps");
		}
		return steps.get(0);
	}

	public WorkflowStep stepById(String id) {
		return steps.stream()
				.filter(s -> s.getId().equals(id))
				.findFirst()
				.orElseThrow(() -> new IllegalStateException(
						"Workflow '" + workflowId + "' has no step '" + id + "'"));
	}
}
