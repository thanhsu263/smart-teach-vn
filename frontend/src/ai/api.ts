import { api, getAccessToken, refreshSession } from '../lib/api'
import { fileForm } from '../lib/files'
import type { AiQuota, Generation, QuestionKind } from '../lib/types'

export const MIN_TEXT = 100
export const MAX_TEXT = 30000
export const MAX_COUNT = 20

export const aiKeys = {
  quota: ['ai', 'quota'] as const,
  generation: (id: number) => ['ai', 'generation', id] as const,
}

export const isFinished = (job?: Generation) => job?.status === 'done' || job?.status === 'failed'

export const aiApi = {
  quota: async () => (await api.get<AiQuota>('/api/ai/quota')).data,
  fromText: async (text: string, count: number, kinds: QuestionKind[]) =>
    (await api.post<Generation>('/api/ai/generations', { text, count, kinds })).data,
  fromPdf: async (file: File, count: number, kinds: QuestionKind[]) => {
    const form = fileForm(file, { count: String(count) })
    for (const kind of kinds) form.append('kinds', kind)
    return (await api.post<Generation>('/api/ai/generations', form)).data
  },
  get: async (id: number) => (await api.get<Generation>(`/api/ai/generations/${id}`)).data,
}

/**
 * Reads the job's server-sent events. EventSource cannot send the Authorization header, so this
 * uses fetch and splits the stream into events itself. Resolves when the server ends the stream.
 */
export async function watchGeneration(id: number, onJob: (job: Generation) => void, signal: AbortSignal) {
  const open = () =>
    fetch(`${api.defaults.baseURL ?? ''}/api/ai/generations/${id}/events`, {
      headers: { Accept: 'text/event-stream', Authorization: `Bearer ${getAccessToken()}` },
      credentials: 'include',
      signal,
    })
  let response = await open()
  if (response.status === 401) {
    await refreshSession()
    response = await open()
  }
  if (!response.ok || !response.body) throw new Error(`Event stream failed: ${response.status}`)

  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
  let buffer = ''
  for (;;) {
    const { value, done } = await reader.read()
    if (done) return
    buffer += value.replaceAll('\r\n', '\n')
    let end
    while ((end = buffer.indexOf('\n\n')) >= 0) {
      const data = buffer
        .slice(0, end)
        .split('\n')
        .filter((line) => line.startsWith('data:'))
        .map((line) => line.slice(5))
        .join('\n')
      buffer = buffer.slice(end + 2)
      if (data) onJob(JSON.parse(data) as Generation)
    }
  }
}
