// 与 backend 的 model record 一一对应（Spring Boot 默认按 camelCase 序列化）

export interface Run {
  runId: string
  instance: string | null
  threadId: string | null
  userId: string | null
  query: string | null
  model: string | null
  status: string | null
  startedAt: string | null
  endedAt: string | null
  inputTokens: number
  outputTokens: number
  resultPreview: string | null
  error: string | null
}

export interface Thought {
  id: number
  runId: string
  spanId: string
  parentSpanId: string | null
  phase: string | null
  stepId: string | null
  service: string | null
  instance: string | null
  node: string | null
  model: string | null
  inputMessages: string | null
  outputText: string | null
  reasoningText: string | null
  toolCalls: string | null
  inputTokens: number | null
  outputTokens: number | null
  ttftMs: number | null
  durationMs: number | null
  status: string | null
  error: string | null
  startedAt: string | null
}

export interface Plan {
  id: number
  runId: string
  version: number
  goal: string | null
  steps: string | null
  sourceSpanId: string | null
  createdAt: string | null
}

export interface PlanStep {
  runId: string
  stepId: string
  batchIndex: number | null
  tool: string | null
  description: string | null
  status: string | null
  resultCode: string | null
  error: string | null
  startedAt: string | null
  endedAt: string | null
}

export interface TraceSpan {
  id: number
  runId: string
  spanId: string
  parentSpanId: string | null
  service: string | null
  instance: string | null
  name: string | null
  kind: string | null
  stepId: string | null
  phase: string | null
  startedAt: string | null
  endedAt: string | null
  durationMs: number | null
  status: string | null
  attributes: string | null
}

export interface LogEntry {
  id: number
  runId: string | null
  spanId: string | null
  ts: string | null
  service: string | null
  instance: string | null
  level: string | null
  logger: string | null
  message: string | null
  attributes: string | null
}

export interface MetricSample {
  ts: string
  service: string
  cpuCores: number | null
  memBytes: number | null
  shared: boolean
}

export interface Analysis {
  id: number
  runId: string
  analyzer: string | null
  status: string | null
  summary: string | null
  findings: string | null
  model: string | null
  tokens: number | null
  createdAt: string | null
}

export interface RunDetail {
  run: Run
  thoughts: Thought[]
  plan: Plan | null
  planSteps: PlanStep[]
  spans: TraceSpan[]
  metrics: MetricSample[]
  analyses: Analysis[]
}
