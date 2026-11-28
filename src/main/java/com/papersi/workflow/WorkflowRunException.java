package com.papersi.workflow;

public class WorkflowRunException extends RuntimeException {

	private final String errorCode;

	public WorkflowRunException(String errorCode, String message) {
		super(message);
		this.errorCode = errorCode;
	}

	public String getErrorCode() {
		return errorCode;
	}
}
