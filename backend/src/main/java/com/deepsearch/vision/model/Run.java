package com.deepsearch.vision.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Run(
        UUID runId,
        String instance,
        String threadId,
        String userId,
        String query,
        String model,
        String status,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt,
        long inputTokens,
        long outputTokens,
        String resultPreview,
        String error
) {
}
