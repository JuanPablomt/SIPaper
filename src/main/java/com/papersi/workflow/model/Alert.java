package com.papersi.workflow.model;

/**
 * A non-fatal finding attached to a run's result: a missing field, a source
 * conflict, an unreadable or wrong document, etc. Alerts never abort a run —
 * they ride along on the filled form for the reviewing human to see.
 */
public class Alert {

	public static final String ERROR = "error";
	public static final String WARNING = "warning";

	private String severity;
	private String field;
	private String message;

	public Alert() {
	}

	public Alert(String severity, String field, String message) {
		this.severity = severity;
		this.field = field;
		this.message = message;
	}

	public String getSeverity() {
		return severity;
	}

	public void setSeverity(String severity) {
		this.severity = severity;
	}

	public String getField() {
		return field;
	}

	public void setField(String field) {
		this.field = field;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}
}
