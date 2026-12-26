package com.deepsearch.vision.dao;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.deepsearch.vision.model.Analysis;
import com.deepsearch.vision.model.LogEntry;
import com.deepsearch.vision.model.MetricSample;
import com.deepsearch.vision.model.Plan;
import com.deepsearch.vision.model.PlanStep;
import com.deepsearch.vision.model.Run;
import com.deepsearch.vision.model.Thought;
import com.deepsearch.vision.model.TraceSpan;

public interface VisionDao {

    void upsertRun(Run run);

    Optional<Run> getRun(UUID runId);

    List<Run> listRuns(int limit);

    List<Run> listRunsPendingMetricSample(int limit);

    void markMetricsSampled(UUID runId);

    void insertThought(Thought thought);

    List<Thought> listThoughts(UUID runId);

    long insertPlan(UUID runId, int version, String goal, String stepsJson, String sourceSpanId);

    Optional<Plan> getLatestPlan(UUID runId);

    void upsertPlanStep(UUID runId, String stepId, Integer batchIndex, String tool, String description,
                        String status, String resultCode, String error,
                        OffsetDateTime startedAt, OffsetDateTime endedAt);

    List<PlanStep> listPlanSteps(UUID runId);

    void insertSpan(TraceSpan span);

    List<TraceSpan> listSpans(UUID runId);

    void insertLogs(List<LogEntry> logs);

    List<LogEntry> listLogs(UUID runId, int limit);

    void saveMetricSamples(UUID runId, List<MetricSample> samples);

    List<MetricSample> listMetricSamples(UUID runId);

    long insertAnalysis(UUID runId, String analyzer, String status, String summary,
                        String findingsJson, String model, Integer tokens);

    List<Analysis> listAnalyses(UUID runId);
}
