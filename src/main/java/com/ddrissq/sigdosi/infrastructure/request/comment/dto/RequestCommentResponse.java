package com.ddrissq.sigdosi.infrastructure.request.comment.dto;

import com.ddrissq.sigdosi.iam.user.dto.UserResponse;

import java.time.Instant;
import java.util.UUID;

public record RequestCommentResponse(
        UUID id,
        UUID parentId,
        UserResponse user,
        String content,
        Boolean deleted,
        Instant createdAt,
        Instant updatedAt
) {
}
