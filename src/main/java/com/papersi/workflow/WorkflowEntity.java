package com.papersi.workflow;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * A workflow saved through the {@code /workflows/new} builder, persisted
 * per owner (see {@link CustomWorkflowStore}). The definition is stored as
 * its JSON serialization rather than modeled relationally — it's already
 * JSON-shaped ({@code WorkflowDefinition}) and this avoids reworking the
 * engine's object model for a POC.
 */
@Entity
@Table(name = "custom_workflow", uniqueConstraints = @UniqueConstraint(columnNames = {"owner", "workflow_id"}))
public class WorkflowEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "workflow_id", nullable = false)
	private String workflowId;

	@Column(nullable = false)
	private String owner;

	@Lob
	@Column(name = "definition_json", nullable = false)
	private String definitionJson;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	protected WorkflowEntity() {
		// JPA
	}

	public WorkflowEntity(String workflowId, String owner, String definitionJson) {
		this.workflowId = workflowId;
		this.owner = owner;
		this.definitionJson = definitionJson;
	}

	public Long getId() {
		return id;
	}

	public String getWorkflowId() {
		return workflowId;
	}

	public String getOwner() {
		return owner;
	}

	public String getDefinitionJson() {
		return definitionJson;
	}

	public void setDefinitionJson(String definitionJson) {
		this.definitionJson = definitionJson;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
