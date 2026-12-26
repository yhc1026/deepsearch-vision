package com.deepsearch.vision.model;

import java.util.List;

public record RunDetail(
        Run run,
        List<Thought> thoughts,
        Plan plan,
        List<PlanStep> planSteps,
        List<TraceSpan> spans,
        List<MetricSample> metrics,
        List<Analysis> analyses
) {
}
