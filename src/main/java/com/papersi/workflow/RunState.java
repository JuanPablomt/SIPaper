package com.papersi.workflow;

import com.papersi.workflow.model.Alert;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Per-run accumulator threaded through {@link WorkflowEngine}: the field
 * values a workflow has collected so far, plus where each one came from
 * (provenance) and any non-fatal alerts raised along the way.
 *
 * <p>Public (not package-private) because a run paused at an {@code
 * approval} step needs its state held outside this package — see {@link
 * com.papersi.notification.RunRecord} — until a reviewer resumes it via
 * {@link WorkflowEngine#resume}.
 */
public class RunState {

	public String workflowId;
	/**
	 * A workflow's own {@code notifyEmail} — the per-workflow default an
	 * {@code email} step falls back to when its own {@code to} doesn't resolve
	 * to anything (e.g. a per-run recipient field was left blank). Set once
	 * per run/resume in {@link WorkflowEngine}; not itself template-resolved
	 * since it's already a plain address, not a field reference.
	 */
	public String notifyEmailFallback;
	public final Map<String, Object> context;
	public final Map<String, String> sources = new LinkedHashMap<>();
	public final List<Alert> alerts = new ArrayList<>();

	public RunState(Map<String, Object> input) {
		this.context = new LinkedHashMap<>(input);
	}

	/** For Jackson, reconstructing a paused run's state from {@code RunStore}'s persisted JSON. */
	RunState() {
		this.context = new LinkedHashMap<>();
	}

	void putField(String field, Object value, String source) {
		context.put(field, value);
		sources.put(field, source);
	}

	void alert(String severity, String field, String message) {
		alerts.add(new Alert(severity, field, message));
	}
}
