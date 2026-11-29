package com.papersi.workflow.model;

import java.util.List;
import java.util.Map;

/**
 * One step of a workflow. Only the fields a given {@code type} uses are
 * populated; the rest are left null. Mirrors the step shapes in
 * si-expediente-poc-spec.md section 2.2, trimmed to what this POC engine runs:
 * input, source, extract, fill.
 */
public class WorkflowStep {

	private String id;
	private String type;
	private String next;

	// type=input
	private List<String> fields;
	private List<String> optionalFields;

	// type=source
	private String source;
	private Map<String, String> query;
	private List<String> returns;
	// Generic HTTP service call config for a source step (POC placeholder —
	// MockCurpSourceConnector doesn't read these yet). credentialEnvVar
	// names an environment variable holding the API key/secret — never the
	// secret itself, per this project's "never commit credentials" rule;
	// the value is resolved from the environment at call time, same as
	// GEMINI_API_KEY/ADMIN_PASSWORD.
	private String serviceUrl;
	private String credentialEnvVar;

	// type=extract
	private String docType;
	// Human-readable description of what the document should be, used in the
	// SI legibility/match prompt and in alert messages instead of the raw
	// docType key — a key like "identificacion-propietario-real" names a role
	// in the workflow, not a literal document type, and asking Gemini "is
	// this a legible identificacion-propietario-real" makes it reject a
	// perfectly readable ID because nothing is literally labeled that.
	// Falls back to a humanized docType (hyphens as spaces) when unset.
	private String docLabel;
	private List<ExtractField> extractFields;

	// type=fill
	private String form;

	// type=email
	private String to;
	private String subject;
	private boolean attachRendered = true;

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getType() {
		return type;
	}

	public void setType(String type) {
		this.type = type;
	}

	public String getNext() {
		return next;
	}

	public void setNext(String next) {
		this.next = next;
	}

	public List<String> getFields() {
		return fields;
	}

	public void setFields(List<String> fields) {
		this.fields = fields;
	}

	public List<String> getOptionalFields() {
		return optionalFields;
	}

	public void setOptionalFields(List<String> optionalFields) {
		this.optionalFields = optionalFields;
	}

	public String getSource() {
		return source;
	}

	public void setSource(String source) {
		this.source = source;
	}

	public Map<String, String> getQuery() {
		return query;
	}

	public void setQuery(Map<String, String> query) {
		this.query = query;
	}

	public List<String> getReturns() {
		return returns;
	}

	public void setReturns(List<String> returns) {
		this.returns = returns;
	}

	public String getServiceUrl() {
		return serviceUrl;
	}

	public void setServiceUrl(String serviceUrl) {
		this.serviceUrl = serviceUrl;
	}

	public String getCredentialEnvVar() {
		return credentialEnvVar;
	}

	public void setCredentialEnvVar(String credentialEnvVar) {
		this.credentialEnvVar = credentialEnvVar;
	}

	public String getDocType() {
		return docType;
	}

	public void setDocType(String docType) {
		this.docType = docType;
	}

	public String getDocLabel() {
		return docLabel;
	}

	public void setDocLabel(String docLabel) {
		this.docLabel = docLabel;
	}

	/** {@link #getDocLabel()} if set, otherwise {@link #getDocType()} with hyphens as spaces. */
	public String resolvedDocLabel() {
		if (docLabel != null && !docLabel.isBlank()) {
			return docLabel;
		}
		return docType == null ? null : docType.replace('-', ' ');
	}

	public List<ExtractField> getExtractFields() {
		return extractFields;
	}

	public void setExtractFields(List<ExtractField> extractFields) {
		this.extractFields = extractFields;
	}

	public String getForm() {
		return form;
	}

	public void setForm(String form) {
		this.form = form;
	}

	public String getTo() {
		return to;
	}

	public void setTo(String to) {
		this.to = to;
	}

	public String getSubject() {
		return subject;
	}

	public void setSubject(String subject) {
		this.subject = subject;
	}

	public boolean isAttachRendered() {
		return attachRendered;
	}

	public void setAttachRendered(boolean attachRendered) {
		this.attachRendered = attachRendered;
	}

	public static class ExtractField {
		private String name;
		private String type;
		private boolean required;
		// type=list: the shape of each item in the list (e.g. one row of
		// "accionistas" or "reformas"). Null/empty for a plain scalar field.
		private List<ExtractField> itemFields;

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}

		public boolean isRequired() {
			return required;
		}

		public void setRequired(boolean required) {
			this.required = required;
		}

		public List<ExtractField> getItemFields() {
			return itemFields;
		}

		public void setItemFields(List<ExtractField> itemFields) {
			this.itemFields = itemFields;
		}
	}
}
