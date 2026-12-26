import { useCallback, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import type {
  LogEntry,
  MetricSample,
  Plan,
  PlanStep,
  Run,
  RunDetail,
  Thought,
  TraceSpan,
} from './types'
import { fetchLogs, fetchRunDetail, fetchRuns } from './api'
import './styles.css'

type Tab = 'overview' | 'thoughts' | 'plan' | 'spans' | 'metrics' | 'logs'

const TABS: { key: Tab; label: string }[] = [
  { key: 'overview', label: '概览' },
  { key: 'thoughts', label: '思考' },
  { key: 'plan', label: '计划' },
  { key: 'spans', label: '调用' },
  { key: 'metrics', label: '指标' },
  { key: 'logs', label: '日志' },
]

// ---------- 工具函数 ----------

const p2 = (n: number) => String(n).padStart(2, '0')

function fmtTime(iso: string | null): string {
  if (!iso) return '—'
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return iso
  return `${p2(d.getMonth() + 1)}-${p2(d.getDate())} ${p2(d.getHours())}:${p2(d.getMinutes())}:${p2(d.getSeconds())}`
}

function fmtDur(ms: number | null): string {
  if (ms == null) return '—'
  if (ms < 1000) return `${ms}ms`
  return `${(ms / 1000).toFixed(2)}s`
}

function fmtBytes(b: number | null): string {
  if (b == null) return '—'
  if (b < 1024) return `${b}B`
  if (b < 1024 * 1024) return `${(b / 1024).toFixed(1)}KB`
  if (b < 1024 * 1024 * 1024) return `${(b / 1024 / 1024).toFixed(1)}MB`
  return `${(b / 1024 / 1024 / 1024).toFixed(2)}GB`
}

function tryParseJson(s: string | null): unknown {
  if (!s) return null
  try {
    return JSON.parse(s)
  } catch {
    return s
  }
}

function prettyJson(s: string | null): string {
  if (!s) return '—'
  try {
    return JSON.stringify(JSON.parse(s), null, 2)
  } catch {
    return s
  }
}

function statusClass(status: string | null): string {
  const s = (status ?? '').toLowerCase()
  if (['done', 'ok', 'success', 'hit'].includes(s)) return 'ok'
  if (['error', 'failed', 'miss'].includes(s)) return 'err'
  if (['running', 'in_progress'].includes(s)) return 'run'
  return 'muted'
}

function statusLabel(status: string | null): string {
  return status || '—'
}

// ---------- 小组件 ----------

function StatusBadge({ status }: { status: string | null }) {
  return <span className={`badge ${statusClass(status)}`}>{statusLabel(status)}</span>
}

function Sparkline({
  points,
  color,
  height = 56,
}: {
  points: number[]
  color: string
  height?: number
}) {
  const width = 100
  if (points.length < 2) return <div className="muted">数据不足</div>
  const min = Math.min(...points)
  const max = Math.max(...points)
  const range = max - min || 1
  const step = width / (points.length - 1)
  const pts = points
    .map((v, i) => `${(i * step).toFixed(1)},${(height - 3 - ((v - min) / range) * (height - 6)).toFixed(1)}`)
    .join(' ')
  return (
    <svg viewBox={`0 0 ${width} ${height}`} className="spark" preserveAspectRatio="none">
      <polyline points={pts} fill="none" stroke={color} strokeWidth="1.5" vectorEffect="non-scaling-stroke" />
    </svg>
  )
}

// ---------- 主组件 ----------

export default function App() {
  const [runs, setRuns] = useState<Run[]>([])
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [detail, setDetail] = useState<RunDetail | null>(null)
  const [logs, setLogs] = useState<LogEntry[]>([])
  const [tab, setTab] = useState<Tab>('overview')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadRuns = useCallback(async () => {
    try {
      setRuns(await fetchRuns())
      setError(null)
    } catch (e) {
      setError(String(e))
    }
  }, [])

  useEffect(() => {
    void loadRuns()
  }, [loadRuns])

  useEffect(() => {
    if (!selectedId) return
    setLoading(true)
    setError(null)
    Promise.all([fetchRunDetail(selectedId), fetchLogs(selectedId)])
      .then(([d, l]) => {
        setDetail(d)
        setLogs(l)
      })
      .catch((e) => setError(String(e)))
      .finally(() => setLoading(false))
  }, [selectedId])

  // 每 5 秒自动刷新
  useEffect(() => {
    const t = setInterval(() => {
      void loadRuns()
      if (selectedId) {
        fetchRunDetail(selectedId).then(setDetail).catch(() => {})
        fetchLogs(selectedId).then(setLogs).catch(() => {})
      }
    }, 5000)
    return () => clearInterval(t)
  }, [selectedId, loadRuns])

  const selectRun = (id: string) => {
    setSelectedId(id)
    setTab('overview')
  }

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">
          <span className="dot" />
          DeepSearch Vision
        </div>
        <div className="topbar-right">
          {error && <span className="err-text" title={error}>{error}</span>}
          <button className="btn" onClick={() => void loadRuns()}>刷新</button>
        </div>
      </header>

      <div className="layout">
        <aside className="run-list">
          {runs.length === 0 && <div className="empty">暂无 run</div>}
          {runs.map((run) => (
            <button
              key={run.runId}
              className={`run-item ${run.runId === selectedId ? 'active' : ''}`}
              onClick={() => selectRun(run.runId)}
            >
              <div className="run-item-top">
                <span className="run-query">{run.query || '(无标题)'}</span>
              </div>
              <div className="run-item-meta">
                <StatusBadge status={run.status} />
                <span className="muted">{run.model || '—'}</span>
                <span className="muted">{fmtTime(run.startedAt)}</span>
              </div>
            </button>
          ))}
        </aside>

        <main className="detail">
          {error && !detail && <div className="empty err-text">{error}</div>}
          {!error && !selectedId && <div className="empty">← 选择一个 run 查看详情</div>}
          {selectedId && loading && !detail && <div className="empty">加载中…</div>}
          {detail && (
            <>
              <RunHeader run={detail.run} />
              <nav className="tabs">
                {TABS.map((t) => (
                  <button
                    key={t.key}
                    className={`tab ${tab === t.key ? 'active' : ''}`}
                    onClick={() => setTab(t.key)}
                  >
                    {t.label}
                  </button>
                ))}
              </nav>
              <div className="tab-body">
                {tab === 'overview' && <Overview detail={detail} />}
                {tab === 'thoughts' && <Thoughts thoughts={detail.thoughts} />}
                {tab === 'plan' && <PlanView plan={detail.plan} steps={detail.planSteps} />}
                {tab === 'spans' && <Spans spans={detail.spans} />}
                {tab === 'metrics' && <Metrics samples={detail.metrics} />}
                {tab === 'logs' && <Logs logs={logs} />}
              </div>
            </>
          )}
        </main>
      </div>
    </div>
  )
}

// ---------- 详情区块 ----------

function RunHeader({ run }: { run: Run }) {
  const dur = run.startedAt && run.endedAt ? new Date(run.endedAt).getTime() - new Date(run.startedAt).getTime() : null
  return (
    <div className="run-header">
      <h2>{run.query || '(无标题)'}</h2>
      <div className="kv-grid">
        <KV k="状态"><StatusBadge status={run.status} /></KV>
        <KV k="模型">{run.model || '—'}</KV>
        <KV k="实例">{run.instance || '—'}</KV>
        <KV k="会话ID">{run.threadId || '—'}</KV>
        <KV k="开始">{fmtTime(run.startedAt)}</KV>
        <KV k="结束">{fmtTime(run.endedAt)}</KV>
        <KV k="耗时">{fmtDur(dur)}</KV>
        <KV k="token">输入 {run.inputTokens} / 输出 {run.outputTokens}</KV>
      </div>
      {run.resultPreview && (
        <div className="block">
          <div className="block-title">结果预览</div>
          <pre className="pre">{run.resultPreview}</pre>
        </div>
      )}
      {run.error && (
        <div className="block">
          <div className="block-title err-text">错误</div>
          <pre className="pre err-text">{run.error}</pre>
        </div>
      )}
    </div>
  )
}

function KV({ k, children }: { k: string; children: ReactNode }) {
  return (
    <div className="kv">
      <span className="kv-key">{k}</span>
      <span className="kv-val">{children}</span>
    </div>
  )
}

function Overview({ detail }: { detail: RunDetail }) {
  return (
    <div>
      {detail.analyses.length > 0 ? (
        <div className="block">
          <div className="block-title">分析</div>
          {detail.analyses.map((a) => (
            <div key={a.id} className="analysis">
              <div className="analysis-head">
                <span className="muted">{a.analyzer || '—'}</span>
                <StatusBadge status={a.status} />
              </div>
              {a.summary && <div className="analysis-summary">{a.summary}</div>}
              {a.findings && <pre className="pre">{prettyJson(a.findings)}</pre>}
            </div>
          ))}
        </div>
      ) : (
        <div className="empty">暂无分析结果</div>
      )}
    </div>
  )
}

function Thoughts({ thoughts }: { thoughts: Thought[] }) {
  if (thoughts.length === 0) return <div className="empty">暂无思考记录</div>
  return (
    <div className="thought-list">
      {thoughts.map((t) => (
        <ThoughtItem key={t.id} t={t} />
      ))}
    </div>
  )
}

function ThoughtItem({ t }: { t: Thought }) {
  // 有文字就显示文字，否则显示它调用了什么工具，最后才兜底推理内容
  const content = t.outputText || (t.toolCalls ? prettyJson(t.toolCalls) : t.reasoningText)
  const label = t.outputText ? '输出' : t.toolCalls ? '输出（工具调用）' : '思考过程'
  return (
    <div className="thought">
      <div className="thought-head">
        <span className="phase">{t.phase || '—'}</span>
        <span className="muted">{t.service || '—'}</span>
        <span className="muted">{t.model || '—'}</span>
        <StatusBadge status={t.status} />
        <span className="muted">{fmtTime(t.startedAt)}</span>
      </div>
      <div className="thought-stats muted">
        首字延迟 {fmtDur(t.ttftMs)} · 本次调用总时长 {fmtDur(t.durationMs)} · 输入 token {t.inputTokens ?? '—'} · 输出 token {t.outputTokens ?? '—'}
      </div>
      {content && (
        <details className="fold">
          <summary>{label}</summary>
          <pre className="pre">{content}</pre>
        </details>
      )}
    </div>
  )
}

function PlanView({ plan, steps }: { plan: Plan | null; steps: PlanStep[] }) {
  const planSteps = plan ? (tryParseJson(plan.steps) as unknown[] | null) : null
  return (
    <div>
      {plan && (
        <div className="block">
          <div className="block-title">目标（v{plan.version}）</div>
          <div>{plan.goal || '—'}</div>
        </div>
      )}
      {steps.length === 0 && (!planSteps || planSteps.length === 0) && <div className="empty">暂无计划</div>}
      {steps.length > 0 && (
        <table className="table">
          <thead>
            <tr>
              <th>步骤</th><th>工具</th><th>描述</th><th>状态</th><th>结果</th><th>耗时</th>
            </tr>
          </thead>
          <tbody>
            {steps.map((s) => {
              const dur = s.startedAt && s.endedAt ? new Date(s.endedAt).getTime() - new Date(s.startedAt).getTime() : null
              return (
                <tr key={s.stepId}>
                  <td className="mono">{s.stepId}</td>
                  <td className="mono">{s.tool || '—'}</td>
                  <td>{s.description || '—'}</td>
                  <td><StatusBadge status={s.status} /></td>
                  <td className="mono">{s.resultCode || '—'}</td>
                  <td>{fmtDur(dur)}</td>
                </tr>
              )
            })}
          </tbody>
        </table>
      )}
      {steps.length === 0 && planSteps && planSteps.length > 0 && (
        <table className="table">
          <thead><tr><th>步骤</th><th>工具</th><th>描述</th></tr></thead>
          <tbody>
            {(planSteps as { id?: string; tool?: string; description?: string }[]).map((s, i) => (
              <tr key={s.id || i}>
                <td className="mono">{s.id || i}</td>
                <td className="mono">{s.tool || '—'}</td>
                <td>{s.description || '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  )
}

function Spans({ spans }: { spans: TraceSpan[] }) {
  if (spans.length === 0) return <div className="empty">暂无 span</div>
  return (
    <table className="table">
      <thead>
        <tr><th>名称</th><th>类型</th><th>服务</th><th>阶段</th><th>状态</th><th>耗时</th></tr>
      </thead>
      <tbody>
        {spans.map((s) => (
          <tr key={s.id}>
            <td className="mono">{s.name || '—'}</td>
            <td className="mono">{s.kind || '—'}</td>
            <td>{s.service || '—'}</td>
            <td>{s.phase || '—'}</td>
            <td><StatusBadge status={s.status} /></td>
            <td>{fmtDur(s.durationMs)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}

function Metrics({ samples }: { samples: MetricSample[] }) {
  const { cpuSeries, memSeries, byService } = useMemo(() => {
    // 按时间聚合所有服务
    const byTs = new Map<string, { cpu: number; mem: number }>()
    const byService = new Map<string, { cpu: number | null; mem: number | null }>()
    for (const s of samples) {
      const cur = byTs.get(s.ts) || { cpu: 0, mem: 0 }
      cur.cpu += s.cpuCores ?? 0
      cur.mem += s.memBytes ?? 0
      byTs.set(s.ts, cur)
      const svc = byService.get(s.service) || { cpu: null, mem: null }
      if (s.cpuCores != null) svc.cpu = s.cpuCores
      if (s.memBytes != null) svc.mem = s.memBytes
      byService.set(s.service, svc)
    }
    const tsSorted = [...byTs.keys()].sort()
    return {
      cpuSeries: tsSorted.map((t) => byTs.get(t)!.cpu),
      memSeries: tsSorted.map((t) => byTs.get(t)!.mem),
      byService: [...byService.entries()],
    }
  }, [samples])

  if (samples.length === 0) return <div className="empty">暂无指标（需集群内 Prometheus 抓取 kubelet cAdvisor）</div>

  const latestCpu = cpuSeries[cpuSeries.length - 1] ?? 0
  const latestMem = memSeries[memSeries.length - 1] ?? 0

  return (
    <div>
      <div className="metric-cards">
        <div className="metric-card">
          <div className="block-title">CPU（核，各服务合计）</div>
          <div className="metric-value">{latestCpu.toFixed(3)}</div>
          <Sparkline points={cpuSeries} color="#58a6ff" />
        </div>
        <div className="metric-card">
          <div className="block-title">内存（各服务合计）</div>
          <div className="metric-value">{fmtBytes(latestMem)}</div>
          <Sparkline points={memSeries} color="#3fb950" />
        </div>
      </div>
      <table className="table">
        <thead><tr><th>服务</th><th>最新 CPU</th><th>最新内存</th></tr></thead>
        <tbody>
          {byService.map(([svc, v]) => (
            <tr key={svc}>
              <td className="mono">{svc}</td>
              <td>{v.cpu != null ? `${v.cpu.toFixed(3)} 核` : '—'}</td>
              <td>{fmtBytes(v.mem)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function Logs({ logs }: { logs: LogEntry[] }) {
  if (logs.length === 0) return <div className="empty">暂无日志</div>
  return (
    <div className="log-list">
      {logs.map((l) => (
        <div key={l.id} className="log-row">
          <span className="mono log-time">{fmtTime(l.ts)}</span>
          <span className={`log-level level-${(l.level || 'info').toLowerCase()}`}>{l.level || 'INFO'}</span>
          <span className="muted log-logger">{l.logger || l.service || '—'}</span>
          <span className="log-msg">{l.message}</span>
        </div>
      ))}
    </div>
  )
}
