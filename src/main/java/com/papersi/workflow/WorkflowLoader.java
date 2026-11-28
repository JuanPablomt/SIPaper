package com.papersi.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papersi.security.CurrentUser;
import com.papersi.workflow.model.WorkflowDefinition;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Loads workflow JSON from the classpath, plus whatever workflows were
 * created at runtime through the {@code /workflows/new} builder (held in
 * {@link CustomWorkflowStore}). Per the spec (section 2.10) the database is
 * the real source of truth for published workflow versions; loading from
 * {@code src/main/resources/workflows} plus an in-memory store is a POC
 * stand-in for that.
 */
@Component
public class WorkflowLoader {

	private final ObjectMapper objectMapper;
	private final CustomWorkflowStore customWorkflowStore;

	public WorkflowLoader(ObjectMapper objectMapper, CustomWorkflowStore customWorkflowStore) {
		this.objectMapper = objectMapper;
		this.customWorkflowStore = customWorkflowStore;
	}

	public WorkflowDefinition load(String workflowId) {
		String owner = CurrentUser.usernameOrNull();
		if (owner != null) {
			WorkflowDefinition custom = customWorkflowStore.find(workflowId, owner);
			if (custom != null) {
				return custom;
			}
		}

		String path = "workflows/" + workflowId + ".json";
		try {
			var resource = new ClassPathResource(path);
			if (!resource.exists()) {
				throw new WorkflowRunException("WORKFLOW_NOT_FOUND", "No workflow found at " + path);
			}
			return objectMapper.readValue(resource.getInputStream(), WorkflowDefinition.class);
		} catch (IOException e) {
			throw new WorkflowRunException("WORKFLOW_LOAD_FAILED", "Failed to load " + path + ": " + e.getMessage());
		}
	}

	/**
	 * Lists every workflow on the classpath (shared by every account) plus
	 * every one the current account created at runtime. A classpath workflow
	 * whose id was also saved by the current account through the builder is
	 * shadowed by that account's saved one; other accounts still see the
	 * classpath version.
	 */
	public List<WorkflowDefinition> listAll() {
		String owner = CurrentUser.usernameOrNull();
		try {
			Resource[] resources = new PathMatchingResourcePatternResolver()
					.getResources("classpath*:workflows/*.json");
			List<WorkflowDefinition> workflows = new ArrayList<>();
			for (Resource resource : resources) {
				WorkflowDefinition definition = objectMapper.readValue(resource.getInputStream(), WorkflowDefinition.class);
				if (owner == null || customWorkflowStore.find(definition.getWorkflowId(), owner) == null) {
					workflows.add(definition);
				}
			}
			if (owner != null) {
				workflows.addAll(customWorkflowStore.listAll(owner));
			}
			workflows.sort(Comparator.comparing(WorkflowDefinition::getWorkflowId));
			return workflows;
		} catch (IOException e) {
			throw new WorkflowRunException("WORKFLOW_LOAD_FAILED", "Failed to list workflows: " + e.getMessage());
		}
	}

	/** Registers a workflow built through the UI, owned by the current account (see {@link CustomWorkflowStore}). */
	public void register(WorkflowDefinition definition) {
		customWorkflowStore.save(definition, CurrentUser.requireUsername());
	}
}
