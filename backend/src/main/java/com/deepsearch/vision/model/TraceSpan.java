package com.deepsearch.vision.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record TraceSpan(
        Long id,
        UUID runId,
        String spanId,
        String parentSpanId,
        String service,
        String instance,
        String name,
        String kind,
        String stepId,
        String phase,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt,
        Integer durationMs,
        String status,
        String attributes
) {
}
