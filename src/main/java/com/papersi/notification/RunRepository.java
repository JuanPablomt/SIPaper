package com.papersi.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RunRepository extends JpaRepository<RunEntity, String> {

	Optional<RunEntity> findByIdAndOwner(String id, String owner);

	List<RunEntity> findByWorkflowIdAndOwner(String workflowId, String owner);

	List<RunEntity> findByOwnerOrderByStartedAtAsc(String owner);
}
