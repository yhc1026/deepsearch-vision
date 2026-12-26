package com.deepsearch.vision.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Plan(
        Long id,
        UUID runId,
        int version,
        String goal,
        String steps,
        String sourceSpanId,
        OffsetDateTime createdAt
) {
}
