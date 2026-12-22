package com.ddrissq.sigdosi.infrastructure.request.comment.repository;

import com.ddrissq.sigdosi.infrastructure.request.comment.model.RequestComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface RequestCommentRepository extends JpaRepository<RequestComment, UUID> {

    Collection<RequestComment> findByParentIsNullAndRequestIdOrderByCreatedAtAsc(UUID requestId);

    Collection<RequestComment> findByParentIdAndRequestIdOrderByCreatedAtAsc(UUID requestId, UUID parentId);

    Optional<RequestComment> findByIdAndRequestId(UUID id, UUID requestId);

}
