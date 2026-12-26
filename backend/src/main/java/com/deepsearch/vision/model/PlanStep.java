package com.deepsearch.vision.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record PlanStep(
        UUID runId,
        String stepId,
        Integer batchIndex,
        String tool,
        String description,
        String status,
        String resultCode,
        String error,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt
) {
}
