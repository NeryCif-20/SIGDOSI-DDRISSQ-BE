package com.ddrissq.sigdosi.infrastructure.request.comment.dto;

import java.util.UUID;

public record RequestCommentAuthorResponse(
        UUID id,
        String firstName,
        String lastName,
        String avatar
) {
}
