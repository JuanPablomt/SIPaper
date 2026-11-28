package com.papersi.workflow;

import com.papersi.workflow.model.WorkflowDefinition;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory store for workflows created through the UI builder
 * ({@code /workflows/new}), since this POC has no database (see
 * papersi-stack's "Database — not set up yet" note). A definition saved here
 * lives only as long as the JVM process — it does not survive a restart, and
 * is not shared across instances. Kept separate from the classpath-backed
 * fixtures in {@code src/main/resources/workflows} so built-in demo
 * workflows are never overwritten by a save with a colliding id.
 */
@Component
public class CustomWorkflowStore {

	private final Map<String, WorkflowDefinition> workflows = new ConcurrentHashMap<>();

	public void save(WorkflowDefinition definition) {
		workflows.put(definition.getWorkflowId(), definition);
	}

	public WorkflowDefinition find(String workflowId) {
		return workflows.get(workflowId);
	}

	public List<WorkflowDefinition> listAll() {
		return new ArrayList<>(workflows.values());
	}
}
