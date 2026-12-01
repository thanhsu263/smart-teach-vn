import { api } from '../lib/api'
import { fileForm } from '../lib/files'
import type { BankQuestion, Page, QuestionKind, Quiz, QuizImport, QuizPayload, QuizSummary, TagCount } from '../lib/types'

export const PAGE_SIZE = 12

export const quizKeys = {
  all: ['quizzes'] as const,
  lists: ['quizzes', 'list'] as const,
  list: (page: number) => ['quizzes', 'list', page] as const,
  detail: (id: number) => ['quizzes', 'detail', id] as const,
}

export interface BankFilter {
  q: string
  kind: QuestionKind | ''
  tag: string
  page: number
}

export const BANK_PAGE_SIZE = 8

export const bankKeys = {
  all: ['quizzes', 'bank'] as const,
  search: (filter: BankFilter) => ['quizzes', 'bank', filter] as const,
  tags: ['quizzes', 'bank', 'tags'] as const,
}

export const questionBankApi = {
  /** Empty filters are left out of the URL. */
  search: async ({ q, kind, tag, page }: BankFilter) =>
    (
      await api.get<Page<BankQuestion>>('/api/question-bank', {
        params: { q: q || undefined, kind: kind || undefined, tag: tag || undefined, page, size: BANK_PAGE_SIZE },
      })
    ).data,
  tags: async () => (await api.get<TagCount[]>('/api/question-bank/tags')).data,
}

export const quizApi = {
  list: async (page: number) =>
    (await api.get<Page<QuizSummary>>('/api/quizzes', { params: { page, size: PAGE_SIZE } })).data,
  get: async (id: number) => (await api.get<Quiz>(`/api/quizzes/${id}`)).data,
  create: async (payload: QuizPayload) => (await api.post<Quiz>('/api/quizzes', payload)).data,
  update: async (id: number, payload: QuizPayload, version: number) =>
    (await api.put<Quiz>(`/api/quizzes/${id}`, { ...payload, version })).data,
  remove: async (id: number) => {
    await api.delete(`/api/quizzes/${id}`)
  },
  /** The title defaults to the file name on the server. */
  importFile: async (file: File, dryRun: boolean) =>
    (await api.post<QuizImport>('/api/quizzes/import', fileForm(file), { params: { dryRun } })).data,
  duplicate: async (id: number) => (await api.post<Quiz>(`/api/quizzes/${id}/duplicate`)).data,
}
