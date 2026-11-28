package com.papersi.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.papersi.workflow.model.WorkflowDefinition;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Loads workflow JSON from the classpath. Per the spec (section 2.10) the
 * database is the real source of truth for published workflow versions;
 * loading from {@code src/main/resources/workflows} is a POC stand-in for
 * that store.
 */
@Component
public class WorkflowLoader {

	private final ObjectMapper objectMapper;

	public WorkflowLoader(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	public WorkflowDefinition load(String workflowId) {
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
}
