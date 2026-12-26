-- deepsearch-vision 初始表结构（基于 OpenTelemetry OTLP 接入）

-- 一次端到端执行（run_id = OTel trace_id）
CREATE TABLE runs (
    run_id          UUID PRIMARY KEY,
    instance        TEXT,
    thread_id       TEXT,
    user_id         TEXT,
    query           TEXT,
    model           TEXT,
    status          TEXT NOT NULL DEFAULT 'running',
    started_at      TIMESTAMPTZ NOT NULL,
    ended_at        TIMESTAMPTZ,
    input_tokens    BIGINT NOT NULL DEFAULT 0,
    output_tokens   BIGINT NOT NULL DEFAULT 0,
    result_preview  TEXT,
    error           TEXT,
    metrics_sampled BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_runs_started_at ON runs (started_at DESC);

-- 单次思考 = 一次 LLM 调用（来自 OTel llm span）
CREATE TABLE thoughts (
    id             BIGSERIAL PRIMARY KEY,
    run_id         UUID NOT NULL,
    span_id        TEXT NOT NULL,
    parent_span_id TEXT,
    phase          TEXT,
    step_id        TEXT,
    service        TEXT,
    instance       TEXT,
    node           TEXT,
    model          TEXT,
    input_messages JSONB,
    output_text    TEXT,
    reasoning_text TEXT,
    tool_calls     JSONB,
    input_tokens   INT,
    output_tokens  INT,
    ttft_ms        INT,
    duration_ms    INT,
    status         TEXT,
    error          TEXT,
    started_at     TIMESTAMPTZ NOT NULL,
    UNIQUE (run_id, span_id)
);

CREATE INDEX idx_thoughts_run ON thoughts (run_id, started_at);

-- Planner 产出的 DAG 计划（steps 为 PlanStep 数组 JSON，来自 plan span）
CREATE TABLE plans (
    id             BIGSERIAL PRIMARY KEY,
    run_id         UUID NOT NULL,
    version        INT NOT NULL DEFAULT 1,
    goal           TEXT,
    steps          JSONB NOT NULL,
    source_span_id TEXT,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (run_id, version)
);

-- 计划步骤执行情况（来自 step span）
CREATE TABLE plan_steps (
    run_id      UUID NOT NULL,
    step_id     TEXT NOT NULL,
    batch_index INT,
    tool        TEXT,
    description TEXT,
    status      TEXT,
    result_code TEXT,
    error       TEXT,
    started_at  TIMESTAMPTZ,
    ended_at    TIMESTAMPTZ,
    PRIMARY KEY (run_id, step_id)
);

-- 工具调用等其它 span
CREATE TABLE spans (
    id             BIGSERIAL PRIMARY KEY,
    run_id         UUID NOT NULL,
    span_id        TEXT NOT NULL,
    parent_span_id TEXT,
    service        TEXT,
    instance       TEXT,
    name           TEXT,
    kind           TEXT,
    step_id        TEXT,
    phase          TEXT,
    started_at     TIMESTAMPTZ,
    ended_at       TIMESTAMPTZ,
    duration_ms    INT,
    status         TEXT,
    attributes     JSONB,
    UNIQUE (run_id, span_id)
);

CREATE INDEX idx_spans_run ON spans (run_id, started_at);

-- 日志（来自 OTel log record，run_id 由 trace_id 映射）
CREATE TABLE logs (
    id         BIGSERIAL PRIMARY KEY,
    run_id     UUID,
    span_id    TEXT,
    ts         TIMESTAMPTZ NOT NULL,
    service    TEXT,
    instance   TEXT,
    level      TEXT,
    logger     TEXT,
    message    TEXT,
    attributes JSONB
);

CREATE INDEX idx_logs_run ON logs (run_id, ts);

-- 容器 CPU / 内存采样（按时间窗归属到 run）
CREATE TABLE metric_samples (
    run_id    UUID NOT NULL REFERENCES runs (run_id) ON DELETE CASCADE,
    ts        TIMESTAMPTZ NOT NULL,
    service   TEXT NOT NULL,
    cpu_cores DOUBLE PRECISION,
    mem_bytes BIGINT,
    shared    BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (run_id, service, ts)
);

-- 规则或 LLM 分析结果
CREATE TABLE analyses (
    id         BIGSERIAL PRIMARY KEY,
    run_id     UUID NOT NULL REFERENCES runs (run_id) ON DELETE CASCADE,
    analyzer   TEXT NOT NULL,
    status     TEXT,
    summary    TEXT,
    findings   JSONB,
    model      TEXT,
    tokens     INT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_analyses_run ON analyses (run_id);
