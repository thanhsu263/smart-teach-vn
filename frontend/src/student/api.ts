import axios from 'axios'
import type { AnswerValue, AttemptFile, AttemptResult, AttemptView, UploadTicket } from '../lib/types'

/**
 * Separate client without the teacher interceptors: student calls must never carry a teacher's
 * Bearer token or trigger a session refresh when a teacher is logged in on the same browser.
 */
export const publicApi = axios.create({ baseURL: import.meta.env.VITE_API_URL ?? '' })

// sessionStorage: on a shared school computer the token disappears with the tab. The student
// can always continue by entering the codes again (the backend reuses the attempt).
const tokenKey = (attemptId: number) => `attempt-token:${attemptId}`
export const getToken = (attemptId: number) => sessionStorage.getItem(tokenKey(attemptId))

const headers = (attemptId: number) => ({ 'X-Attempt-Token': getToken(attemptId) ?? '' })

export const studentKeys = {
  attempt: (id: number) => ['attempt', id] as const,
  result: (id: number) => ['attempt', id, 'result'] as const,
}

export const studentApi = {
  start: async (publicCode: string, accessCode: string) => {
    const { data } = await publicApi.post<{ token: string; attempt: AttemptView }>(
      `/api/public/assignments/${encodeURIComponent(publicCode)}/start`,
      { accessCode },
    )
    sessionStorage.setItem(tokenKey(data.attempt.attemptId), data.token)
    return data.attempt
  },
  view: async (id: number) =>
    (await publicApi.get<AttemptView>(`/api/public/attempts/${id}`, { headers: headers(id) })).data,
  save: async (id: number, position: number, answer: AnswerValue | null) => {
    await publicApi.put(`/api/public/attempts/${id}/answers/${position}`, { answer }, { headers: headers(id) })
  },
  /** Fire and forget: a lost report only means one leave fewer in the teacher's count. */
  tabLeave: async (id: number) => {
    await publicApi.post(`/api/public/attempts/${id}/tab-leaves`, null, { headers: headers(id) })
  },
  submit: async (id: number) =>
    (await publicApi.post<AttemptResult>(`/api/public/attempts/${id}/submit`, null, { headers: headers(id) })).data,
  /**
   * Essay file in three steps: the server records it and signs a URL, the browser PUTs the bytes
   * straight to the bucket (they never pass through the backend), then the server checks them.
   */
  upload: async (id: number, position: number, file: File) => {
    const { data: ticket } = await publicApi.post<UploadTicket>(
      `/api/public/attempts/${id}/answers/${position}/files`,
      { fileName: file.name, contentType: file.type, size: file.size },
      { headers: headers(id) },
    )
    // fetch, not publicApi: the bucket is another origin and must not get the attempt token.
    const put = await fetch(ticket.uploadUrl, { method: 'PUT', headers: { 'Content-Type': file.type }, body: file })
    if (!put.ok) {
      // Frees the slot; the row would otherwise count towards the 3 files until the cleanup job.
      await studentApi.deleteFile(id, ticket.fileId).catch(() => {})
      throw new Error(`Upload failed with status ${put.status}`)
    }
    return (
      await publicApi.post<AttemptFile>(`/api/public/attempts/${id}/files/${ticket.fileId}/complete`, null, {
        headers: headers(id),
      })
    ).data
  },
  deleteFile: async (id: number, fileId: number) => {
    await publicApi.delete(`/api/public/attempts/${id}/files/${fileId}`, { headers: headers(id) })
  },
  result: async (id: number) =>
    (await publicApi.get<AttemptResult>(`/api/public/attempts/${id}/result`, { headers: headers(id) })).data,
}
