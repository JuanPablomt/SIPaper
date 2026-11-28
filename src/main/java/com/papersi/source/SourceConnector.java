package com.papersi.source;

import java.util.Map;

/**
 * Pluggable data source, per si-expediente-poc-spec.md section 2.7. A real
 * connector (official API, client-granted access) and a mock connector must
 * implement the same interface so a workflow can switch between them as a
 * configuration change.
 */
public interface SourceConnector {

	/**
	 * The source id a workflow step's {@code "source"} field refers to.
	 */
	String sourceId();

	/**
	 * Resolves a query against this source.
	 *
	 * @param query resolved query parameters (template variables already substituted)
	 * @return the fields the source returned
	 * @throws SourceDataException on a DATA-class failure (not found, ambiguous match)
	 */
	Map<String, Object> query(Map<String, Object> query) throws SourceDataException;
}
