package com.deepsearch.vision.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record LogEntry(
        Long id,
        UUID runId,
        String spanId,
        OffsetDateTime ts,
        String service,
        String instance,
        String level,
        String logger,
        String message,
        String attributes
) {
}
