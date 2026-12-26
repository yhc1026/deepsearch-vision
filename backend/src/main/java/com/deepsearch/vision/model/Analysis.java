package com.deepsearch.vision.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Analysis(
        Long id,
        UUID runId,
        String analyzer,
        String status,
        String summary,
        String findings,
        String model,
        Integer tokens,
        OffsetDateTime createdAt
) {
}
