package com.papersi.extraction;

/**
 * Wraps a Gemini call failure with the error class/code shape used across
 * the app (spec section 2.11 / design-notes section 7).
 */
public class ExtractionException extends Exception {

	private final String errorCode;

	public ExtractionException(String errorCode, String message) {
		super(message);
		this.errorCode = errorCode;
	}

	public ExtractionException(String errorCode, String message, Throwable cause) {
		super(message, cause);
		this.errorCode = errorCode;
	}

	public String getErrorCode() {
		return errorCode;
	}
}
