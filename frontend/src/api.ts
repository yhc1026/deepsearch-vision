import type { LogEntry, Run, RunDetail } from './types'

async function get<T>(url: string): Promise<T> {
  const res = await fetch(url)
  if (!res.ok) {
    throw new Error(`HTTP ${res.status} ${res.statusText} — ${url}`)
  }
  return res.json() as Promise<T>
}

export function fetchRuns(limit = 100): Promise<Run[]> {
  return get<Run[]>(`/api/runs?limit=${limit}`)
}

export function fetchRunDetail(runId: string): Promise<RunDetail> {
  return get<RunDetail>(`/api/runs/${runId}`)
}

export function fetchLogs(runId: string, limit = 500): Promise<LogEntry[]> {
  return get<LogEntry[]>(`/api/runs/${runId}/logs?limit=${limit}`)
}
