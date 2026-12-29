package com.ddrissq.sigdosi.infrastructure.request.comment.dto;

import java.time.Instant;
import java.util.UUID;

public record RequestCommentResponse(
        UUID id,
        UUID parentId,
        RequestCommentAuthorResponse user,
        String content,
        Boolean deleted,
        Instant createdAt,
        Instant updatedAt
) {
}
