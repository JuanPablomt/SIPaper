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

	// type=source
	private String source;
	private Map<String, String> query;
	private List<String> returns;

	// type=extract
	private String docType;
	private List<ExtractField> extractFields;

	// type=fill
	private String form;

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

	public String getDocType() {
		return docType;
	}

	public void setDocType(String docType) {
		this.docType = docType;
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

	public static class ExtractField {
		private String name;
		private String type;
		private boolean required;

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
	}
}
