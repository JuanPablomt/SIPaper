package com.papersi.source;

/**
 * A DATA-class failure (spec section 2.11): the source responded but the
 * record was not found, or the match was ambiguous. Not retried automatically.
 */
public class SourceDataException extends Exception {

	private final String errorCode;

	public SourceDataException(String errorCode, String message) {
		super(message);
		this.errorCode = errorCode;
	}

	public String getErrorCode() {
		return errorCode;
	}
}
