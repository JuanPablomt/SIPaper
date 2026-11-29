package com.papersi.workflow;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papersi.workflow.model.WorkflowDefinition;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Per-owner store for workflows created through the UI builder
 * ({@code /workflows/new}), backed by Postgres ({@link WorkflowEntity}/
 * {@link WorkflowRepository}) so a saved workflow survives a restart and
 * isn't visible to any account other than the one that saved it. Kept
 * separate from the classpath-backed fixtures in
 * {@code src/main/resources/workflows}, which have no owner and are shared
 * by every account — see {@link WorkflowLoader}.
 */
@Component
public class CustomWorkflowStore {

	private final WorkflowRepository workflowRepository;
	private final ObjectMapper objectMapper;

	public CustomWorkflowStore(WorkflowRepository workflowRepository, ObjectMapper objectMapper) {
		this.workflowRepository = workflowRepository;
		this.objectMapper = objectMapper;
	}

	public void save(WorkflowDefinition definition, String owner) {
		String json = writeJson(definition);
		WorkflowEntity entity = workflowRepository.findByOwnerAndWorkflowId(owner, definition.getWorkflowId())
				.orElseGet(() -> new WorkflowEntity(definition.getWorkflowId(), owner, json));
		entity.setDefinitionJson(json);
		workflowRepository.save(entity);
	}

	public WorkflowDefinition find(String workflowId, String owner) {
		return workflowRepository.findByOwnerAndWorkflowId(owner, workflowId)
				.map(this::readJson)
				.orElse(null);
	}

	public List<WorkflowDefinition> listAll(String owner) {
		return workflowRepository.findByOwner(owner).stream().map(this::readJson).toList();
	}

	private String writeJson(WorkflowDefinition definition) {
		try {
			return objectMapper.writeValueAsString(definition);
		} catch (JsonProcessingException e) {
			throw new WorkflowRunException("WORKFLOW_SAVE_FAILED", "Failed to serialize workflow: " + e.getMessage());
		}
	}

	private WorkflowDefinition readJson(WorkflowEntity entity) {
		try {
			return objectMapper.readValue(entity.getDefinitionJson(), WorkflowDefinition.class);
		} catch (JsonProcessingException e) {
			throw new WorkflowRunException("WORKFLOW_LOAD_FAILED", "Failed to deserialize workflow: " + e.getMessage());
		}
	}
}
