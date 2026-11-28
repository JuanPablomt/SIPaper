package com.papersi.workflow;

import com.papersi.workflow.model.Alert;

import java.util.List;
import java.util.Map;

/**
 * Result of previewing a run's documents up to (but not including) the fill
 * step: what was read from the uploaded documents, where each value came
 * from, and any alerts — meant to be shown to a human for a sanity check
 * before they commit to running the full workflow.
 */
public record PreviewResult(Map<String, Object> fields, Map<String, String> sources, List<Alert> alerts) {
}
