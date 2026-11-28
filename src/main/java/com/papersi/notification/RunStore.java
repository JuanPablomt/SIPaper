package com.papersi.notification;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory run history — see {@link RunRecord} for why it isn't persisted. */
@Component
public class RunStore {

	private final Map<String, RunRecord> runs = new ConcurrentHashMap<>();

	public void save(RunRecord record) {
		runs.put(record.getId(), record);
	}

	public RunRecord find(String id) {
		return runs.get(id);
	}

	/** Every run for a workflow, most recent first — backs the run-list page. */
	public List<RunRecord> listByWorkflow(String workflowId) {
		List<RunRecord> matches = new ArrayList<>();
		for (RunRecord record : runs.values()) {
			if (record.getWorkflowId().equals(workflowId)) {
				matches.add(record);
			}
		}
		matches.sort(Comparator.comparing(RunRecord::getStartedAt).reversed());
		return matches;
	}
}
