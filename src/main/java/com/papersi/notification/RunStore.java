package com.papersi.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.papersi.workflow.RunState;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Per-owner run history, backed by Postgres ({@link RunEntity}/
 * {@link RunRepository}) so it survives a restart and one account can never
 * see another's runs — {@link #find} and {@link #listByWorkflow} always
 * filter by the owner the caller passes in.
 */
@Component
public class RunStore {

	/** Oldest runs beyond this many are dropped per account, so a free-tier DB can't be filled by one account's history. */
	private static final int MAX_RUNS_PER_OWNER = 10;

	private final RunRepository runRepository;
	private final ObjectMapper objectMapper;

	public RunStore(RunRepository runRepository, ObjectMapper objectMapper) {
		this.runRepository = runRepository;
		this.objectMapper = objectMapper;
	}

	public void save(RunRecord record) {
		boolean isNew = !runRepository.existsById(record.getId());
		RunEntity entity = runRepository.findById(record.getId())
				.orElseGet(() -> new RunEntity(record.getId(), record.getWorkflowId(), record.getOwner(), record.getStartedAt()));
		entity.setStatus(record.getStatus().name());
		entity.setResultJson(writeJson(record.getResult()));
		entity.setErrorMessage(record.getErrorMessage());
		entity.setApproved(record.isApproved());
		entity.setPausedStateJson(writeJson(record.getPausedState()));
		entity.setApprovalStepId(record.getApprovalStepId());
		entity.setResumeFromStepId(record.getResumeFromStepId());
		runRepository.save(entity);
		if (isNew) {
			evictOldestBeyondLimit(record.getOwner());
		}
	}

	private void evictOldestBeyondLimit(String owner) {
		List<RunEntity> ownedOldestFirst = runRepository.findByOwnerOrderByStartedAtAsc(owner);
		int excess = ownedOldestFirst.size() - MAX_RUNS_PER_OWNER;
		if (excess > 0) {
			runRepository.deleteAll(ownedOldestFirst.subList(0, excess));
		}
	}

	public RunRecord find(String id, String owner) {
		return runRepository.findByIdAndOwner(id, owner).map(this::toRecord).orElse(null);
	}

	/** Every run for a workflow owned by {@code owner}, most recent first — backs the run-list page. */
	public List<RunRecord> listByWorkflow(String workflowId, String owner) {
		List<RunRecord> matches = runRepository.findByWorkflowIdAndOwner(workflowId, owner).stream()
				.map(this::toRecord)
				.collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
		matches.sort(Comparator.comparing(RunRecord::getStartedAt).reversed());
		return matches;
	}

	private RunRecord toRecord(RunEntity entity) {
		return new RunRecord(
				entity.getId(),
				entity.getWorkflowId(),
				entity.getOwner(),
				entity.getStartedAt(),
				RunRecord.Status.valueOf(entity.getStatus()),
				readJson(entity.getResultJson(), Map.class),
				entity.getErrorMessage(),
				entity.isApproved(),
				readJson(entity.getPausedStateJson(), RunState.class),
				entity.getApprovalStepId(),
				entity.getResumeFromStepId());
	}

	private String writeJson(Object value) {
		if (value == null) {
			return null;
		}
		try {
			return objectMapper.writeValueAsString(value);
		} catch (JsonProcessingException e) {
			throw new IllegalStateException("Failed to serialize run state: " + e.getMessage(), e);
		}
	}

	private <T> T readJson(String json, Class<T> type) {
		if (json == null) {
			return null;
		}
		try {
			return objectMapper.readValue(json, type);
		} catch (JsonProcessingException e) {
			throw new IllegalStateException("Failed to deserialize run state: " + e.getMessage(), e);
		}
	}
}
