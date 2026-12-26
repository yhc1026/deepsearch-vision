package com.deepsearch.vision.dao;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.deepsearch.vision.model.Analysis;
import com.deepsearch.vision.model.LogEntry;
import com.deepsearch.vision.model.MetricSample;
import com.deepsearch.vision.model.Plan;
import com.deepsearch.vision.model.PlanStep;
import com.deepsearch.vision.model.Run;
import com.deepsearch.vision.model.Thought;
import com.deepsearch.vision.model.TraceSpan;

@Repository
public class JdbcVisionDao implements VisionDao {

    private static final RowMapper<Run> RUN = (rs, i) -> new Run(
            rs.getObject("run_id", UUID.class),
            rs.getString("instance"),
            rs.getString("thread_id"),
            rs.getString("user_id"),
            rs.getString("query"),
            rs.getString("model"),
            rs.getString("status"),
            rs.getObject("started_at", OffsetDateTime.class),
            rs.getObject("ended_at", OffsetDateTime.class),
            rs.getLong("input_tokens"),
            rs.getLong("output_tokens"),
            rs.getString("result_preview"),
            rs.getString("error"));

    private static final RowMapper<Thought> THOUGHT = (rs, i) -> new Thought(
            rs.getLong("id"),
            rs.getObject("run_id", UUID.class),
            rs.getString("span_id"),
            rs.getString("parent_span_id"),
            rs.getString("phase"),
            rs.getString("step_id"),
            rs.getString("service"),
            rs.getString("instance"),
            rs.getString("node"),
            rs.getString("model"),
            rs.getString("input_messages"),
            rs.getString("output_text"),
            rs.getString("reasoning_text"),
            rs.getString("tool_calls"),
            rs.getObject("input_tokens", Integer.class),
            rs.getObject("output_tokens", Integer.class),
            rs.getObject("ttft_ms", Integer.class),
            rs.getObject("duration_ms", Integer.class),
            rs.getString("status"),
            rs.getString("error"),
            rs.getObject("started_at", OffsetDateTime.class));

    private static final RowMapper<Plan> PLAN = (rs, i) -> new Plan(
            rs.getLong("id"),
            rs.getObject("run_id", UUID.class),
            rs.getInt("version"),
            rs.getString("goal"),
            rs.getString("steps"),
            rs.getString("source_span_id"),
            rs.getObject("created_at", OffsetDateTime.class));

    private static final RowMapper<PlanStep> PLAN_STEP = (rs, i) -> new PlanStep(
            rs.getObject("run_id", UUID.class),
            rs.getString("step_id"),
            rs.getObject("batch_index", Integer.class),
            rs.getString("tool"),
            rs.getString("description"),
            rs.getString("status"),
            rs.getString("result_code"),
            rs.getString("error"),
            rs.getObject("started_at", OffsetDateTime.class),
            rs.getObject("ended_at", OffsetDateTime.class));

    private static final RowMapper<TraceSpan> SPAN = (rs, i) -> new TraceSpan(
            rs.getLong("id"),
            rs.getObject("run_id", UUID.class),
            rs.getString("span_id"),
            rs.getString("parent_span_id"),
            rs.getString("service"),
            rs.getString("instance"),
            rs.getString("name"),
            rs.getString("kind"),
            rs.getString("step_id"),
            rs.getString("phase"),
            rs.getObject("started_at", OffsetDateTime.class),
            rs.getObject("ended_at", OffsetDateTime.class),
            rs.getObject("duration_ms", Integer.class),
            rs.getString("status"),
            rs.getString("attributes"));

    private static final RowMapper<LogEntry> LOG = (rs, i) -> new LogEntry(
            rs.getLong("id"),
            rs.getObject("run_id", UUID.class),
            rs.getString("span_id"),
            rs.getObject("ts", OffsetDateTime.class),
            rs.getString("service"),
            rs.getString("instance"),
            rs.getString("level"),
            rs.getString("logger"),
            rs.getString("message"),
            rs.getString("attributes"));

    private static final RowMapper<MetricSample> METRIC = (rs, i) -> new MetricSample(
            rs.getObject("ts", OffsetDateTime.class),
            rs.getString("service"),
            rs.getObject("cpu_cores", Double.class),
            rs.getObject("mem_bytes", Long.class),
            rs.getBoolean("shared"));

    private static final RowMapper<Analysis> ANALYSIS = (rs, i) -> new Analysis(
            rs.getLong("id"),
            rs.getObject("run_id", UUID.class),
            rs.getString("analyzer"),
            rs.getString("status"),
            rs.getString("summary"),
            rs.getString("findings"),
            rs.getString("model"),
            rs.getObject("tokens", Integer.class),
            rs.getObject("created_at", OffsetDateTime.class));

    private final JdbcClient jdbc;

    public JdbcVisionDao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------- runs ----------------

    @Override
    public void upsertRun(Run run) {
        jdbc.sql("""
                INSERT INTO runs (run_id, instance, thread_id, user_id, query, model, status, started_at,
                                  ended_at, input_tokens, output_tokens, result_preview, error)
                VALUES (:runId, :instance, :threadId, :userId, :query, :model, :status, :startedAt,
                        :endedAt, :inputTokens, :outputTokens, :resultPreview, :error)
                ON CONFLICT (run_id) DO UPDATE SET
                    instance = EXCLUDED.instance,
                    thread_id = EXCLUDED.thread_id,
                    user_id = EXCLUDED.user_id,
                    query = EXCLUDED.query,
                    model = EXCLUDED.model,
                    status = EXCLUDED.status,
                    started_at = EXCLUDED.started_at,
                    ended_at = EXCLUDED.ended_at,
                    input_tokens = EXCLUDED.input_tokens,
                    output_tokens = EXCLUDED.output_tokens,
                    result_preview = EXCLUDED.result_preview,
                    error = EXCLUDED.error
                """)
                .param("runId", run.runId())
                .param("instance", run.instance())
                .param("threadId", run.threadId())
                .param("userId", run.userId())
                .param("query", run.query())
                .param("model", run.model())
                .param("status", run.status())
                .param("startedAt", run.startedAt())
                .param("endedAt", run.endedAt())
                .param("inputTokens", run.inputTokens())
                .param("outputTokens", run.outputTokens())
                .param("resultPreview", run.resultPreview())
                .param("error", run.error())
                .update();
    }

    @Override
    public Optional<Run> getRun(UUID runId) {
        return jdbc.sql("SELECT * FROM runs WHERE run_id = :runId")
                .param("runId", runId)
                .query(RUN)
                .optional();
    }

    @Override
    public List<Run> listRuns(int limit) {
        return jdbc.sql("SELECT * FROM runs ORDER BY started_at DESC LIMIT :limit")
                .param("limit", limit)
                .query(RUN)
                .list();
    }

    @Override
    public List<Run> listRunsPendingMetricSample(int limit) {
        return jdbc.sql("""
                SELECT * FROM runs
                WHERE metrics_sampled = FALSE AND ended_at IS NOT NULL
                ORDER BY ended_at LIMIT :limit
                """)
                .param("limit", limit)
                .query(RUN)
                .list();
    }

    @Override
    public void markMetricsSampled(UUID runId) {
        jdbc.sql("UPDATE runs SET metrics_sampled = TRUE WHERE run_id = :runId")
                .param("runId", runId)
                .update();
    }

    // ---------------- thoughts ----------------

    @Override
    public void insertThought(Thought t) {
        jdbc.sql("""
                INSERT INTO thoughts (run_id, span_id, parent_span_id, phase, step_id, service, instance, node, model,
                                      input_messages, output_text, reasoning_text, tool_calls, input_tokens,
                                      output_tokens, ttft_ms, duration_ms, status, error, started_at)
                VALUES (:runId, :spanId, :parentSpanId, :phase, :stepId, :service, :instance, :node, :model,
                        CAST(:inputMessages AS jsonb), :outputText, :reasoningText, CAST(:toolCalls AS jsonb),
                        :inputTokens, :outputTokens, :ttftMs, :durationMs, :status, :error, :startedAt)
                ON CONFLICT (run_id, span_id) DO NOTHING
                """)
                .param("runId", t.runId())
                .param("spanId", t.spanId())
                .param("parentSpanId", t.parentSpanId())
                .param("phase", t.phase())
                .param("stepId", t.stepId())
                .param("service", t.service())
                .param("instance", t.instance())
                .param("node", t.node())
                .param("model", t.model())
                .param("inputMessages", t.inputMessages())
                .param("outputText", t.outputText())
                .param("reasoningText", t.reasoningText())
                .param("toolCalls", t.toolCalls())
                .param("inputTokens", t.inputTokens())
                .param("outputTokens", t.outputTokens())
                .param("ttftMs", t.ttftMs())
                .param("durationMs", t.durationMs())
                .param("status", t.status())
                .param("error", t.error())
                .param("startedAt", t.startedAt())
                .update();
    }

    @Override
    public List<Thought> listThoughts(UUID runId) {
        return jdbc.sql("SELECT * FROM thoughts WHERE run_id = :runId ORDER BY started_at, id")
                .param("runId", runId)
                .query(THOUGHT)
                .list();
    }

    // ---------------- plans ----------------

    @Override
    public long insertPlan(UUID runId, int version, String goal, String stepsJson, String sourceSpanId) {
        return jdbc.sql("""
                INSERT INTO plans (run_id, version, goal, steps, source_span_id)
                VALUES (:runId, :version, :goal, CAST(:steps AS jsonb), :sourceSpanId)
                ON CONFLICT (run_id, version) DO UPDATE SET
                    goal = EXCLUDED.goal,
                    steps = EXCLUDED.steps,
                    source_span_id = EXCLUDED.source_span_id
                RETURNING id
                """)
                .param("runId", runId)
                .param("version", version)
                .param("goal", goal)
                .param("steps", stepsJson)
                .param("sourceSpanId", sourceSpanId)
                .query(Long.class)
                .single();
    }

    @Override
    public Optional<Plan> getLatestPlan(UUID runId) {
        return jdbc.sql("SELECT * FROM plans WHERE run_id = :runId ORDER BY version DESC LIMIT 1")
                .param("runId", runId)
                .query(PLAN)
                .optional();
    }

    @Override
    public void upsertPlanStep(UUID runId, String stepId, Integer batchIndex, String tool, String description,
                               String status, String resultCode, String error,
                               OffsetDateTime startedAt, OffsetDateTime endedAt) {
        jdbc.sql("""
                INSERT INTO plan_steps (run_id, step_id, batch_index, tool, description, status,
                                        result_code, error, started_at, ended_at)
                VALUES (:runId, :stepId, :batchIndex, :tool, :description, :status,
                        :resultCode, :error, :startedAt, :endedAt)
                ON CONFLICT (run_id, step_id) DO UPDATE SET
                    batch_index = EXCLUDED.batch_index,
                    tool = EXCLUDED.tool,
                    description = EXCLUDED.description,
                    status = EXCLUDED.status,
                    result_code = EXCLUDED.result_code,
                    error = EXCLUDED.error,
                    started_at = COALESCE(plan_steps.started_at, EXCLUDED.started_at),
                    ended_at = EXCLUDED.ended_at
                """)
                .param("runId", runId)
                .param("stepId", stepId)
                .param("batchIndex", batchIndex)
                .param("tool", tool)
                .param("description", description)
                .param("status", status)
                .param("resultCode", resultCode)
                .param("error", error)
                .param("startedAt", startedAt)
                .param("endedAt", endedAt)
                .update();
    }

    @Override
    public List<PlanStep> listPlanSteps(UUID runId) {
        return jdbc.sql("""
                SELECT * FROM plan_steps WHERE run_id = :runId
                ORDER BY batch_index NULLS LAST, step_id
                """)
                .param("runId", runId)
                .query(PLAN_STEP)
                .list();
    }

    // ---------------- spans ----------------

    @Override
    public void insertSpan(TraceSpan s) {
        jdbc.sql("""
                INSERT INTO spans (run_id, span_id, parent_span_id, service, instance, name, kind, step_id, phase,
                                   started_at, ended_at, duration_ms, status, attributes)
                VALUES (:runId, :spanId, :parentSpanId, :service, :instance, :name, :kind, :stepId, :phase,
                        :startedAt, :endedAt, :durationMs, :status, CAST(:attributes AS jsonb))
                ON CONFLICT (run_id, span_id) DO NOTHING
                """)
                .param("runId", s.runId())
                .param("spanId", s.spanId())
                .param("parentSpanId", s.parentSpanId())
                .param("service", s.service())
                .param("instance", s.instance())
                .param("name", s.name())
                .param("kind", s.kind())
                .param("stepId", s.stepId())
                .param("phase", s.phase())
                .param("startedAt", s.startedAt())
                .param("endedAt", s.endedAt())
                .param("durationMs", s.durationMs())
                .param("status", s.status())
                .param("attributes", s.attributes())
                .update();
    }

    @Override
    public List<TraceSpan> listSpans(UUID runId) {
        return jdbc.sql("SELECT * FROM spans WHERE run_id = :runId ORDER BY started_at, id")
                .param("runId", runId)
                .query(SPAN)
                .list();
    }

    // ---------------- logs ----------------

    @Override
    public void insertLogs(List<LogEntry> logs) {
        for (LogEntry l : logs) {
            jdbc.sql("""
                    INSERT INTO logs (run_id, span_id, ts, service, instance, level, logger, message, attributes)
                    VALUES (:runId, :spanId, :ts, :service, :instance, :level, :logger, :message, CAST(:attributes AS jsonb))
                    """)
                    .param("runId", l.runId())
                    .param("spanId", l.spanId())
                    .param("ts", l.ts())
                    .param("service", l.service())
                    .param("instance", l.instance())
                    .param("level", l.level())
                    .param("logger", l.logger())
                    .param("message", l.message())
                    .param("attributes", l.attributes())
                    .update();
        }
    }

    @Override
    public List<LogEntry> listLogs(UUID runId, int limit) {
        return jdbc.sql("""
                SELECT * FROM (
                    SELECT * FROM logs WHERE run_id = :runId ORDER BY ts DESC, id DESC LIMIT :limit
                ) t ORDER BY ts, id
                """)
                .param("runId", runId)
                .param("limit", limit)
                .query(LOG)
                .list();
    }

    // ---------------- metric_samples ----------------

    @Override
    public void saveMetricSamples(UUID runId, List<MetricSample> samples) {
        for (MetricSample s : samples) {
            jdbc.sql("""
                    INSERT INTO metric_samples (run_id, ts, service, cpu_cores, mem_bytes, shared)
                    VALUES (:runId, :ts, :service, :cpuCores, :memBytes, :shared)
                    ON CONFLICT (run_id, service, ts) DO UPDATE SET
                        cpu_cores = EXCLUDED.cpu_cores,
                        mem_bytes = EXCLUDED.mem_bytes,
                        shared = EXCLUDED.shared
                    """)
                    .param("runId", runId)
                    .param("ts", s.ts())
                    .param("service", s.service())
                    .param("cpuCores", s.cpuCores())
                    .param("memBytes", s.memBytes())
                    .param("shared", s.shared() != null ? s.shared() : true)
                    .update();
        }
    }

    @Override
    public List<MetricSample> listMetricSamples(UUID runId) {
        return jdbc.sql("SELECT * FROM metric_samples WHERE run_id = :runId ORDER BY ts, service")
                .param("runId", runId)
                .query(METRIC)
                .list();
    }

    // ---------------- analyses ----------------

    @Override
    public long insertAnalysis(UUID runId, String analyzer, String status, String summary,
                               String findingsJson, String model, Integer tokens) {
        return jdbc.sql("""
                INSERT INTO analyses (run_id, analyzer, status, summary, findings, model, tokens)
                VALUES (:runId, :analyzer, :status, :summary, CAST(:findings AS jsonb), :model, :tokens)
                RETURNING id
                """)
                .param("runId", runId)
                .param("analyzer", analyzer)
                .param("status", status)
                .param("summary", summary)
                .param("findings", findingsJson)
                .param("model", model)
                .param("tokens", tokens)
                .query(Long.class)
                .single();
    }

    @Override
    public List<Analysis> listAnalyses(UUID runId) {
        return jdbc.sql("SELECT * FROM analyses WHERE run_id = :runId ORDER BY id")
                .param("runId", runId)
                .query(ANALYSIS)
                .list();
    }
}
