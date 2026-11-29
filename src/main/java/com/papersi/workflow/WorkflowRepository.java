package com.papersi.workflow;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkflowRepository extends JpaRepository<WorkflowEntity, Long> {

	Optional<WorkflowEntity> findByOwnerAndWorkflowId(String owner, String workflowId);

	List<WorkflowEntity> findByOwner(String owner);
}
