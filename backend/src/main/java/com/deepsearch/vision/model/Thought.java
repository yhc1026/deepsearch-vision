package com.deepsearch.vision.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record Thought(
        Long id,
        UUID runId,
        String spanId,
        String parentSpanId,
        String phase,
        String stepId,
        String service,
        String instance,
        String node,
        String model,
        String inputMessages,
        String outputText,
        String reasoningText,
        String toolCalls,
        Integer inputTokens,
        Integer outputTokens,
        Integer ttftMs,
        Integer durationMs,
        String status,
        String error,
        OffsetDateTime startedAt
) {
}
