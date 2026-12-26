package com.deepsearch.vision.model;

import java.time.OffsetDateTime;

public record MetricSample(
        OffsetDateTime ts,
        String service,
        Double cpuCores,
        Long memBytes,
        Boolean shared
) {
}
