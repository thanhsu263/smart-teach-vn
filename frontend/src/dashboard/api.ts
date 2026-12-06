import { api } from '../lib/api'
import type { AssignmentSummary, Page } from '../lib/types'

export interface DashboardSummary {
  classCount: number
  studentCount: number
  openAssignmentCount: number
  pendingReviewCount: number
}

export const RECENT_SIZE = 5

export const dashboardApi = {
  summary: async () => (await api.get<DashboardSummary>('/api/dashboard/summary')).data,
  /** Newest first, like the assignments page. */
  recent: async () =>
    (await api.get<Page<AssignmentSummary>>('/api/assignments', { params: { page: 0, size: RECENT_SIZE } })).data,
}

// Under "assignments" too, so whatever refreshes the assignment lists refreshes these numbers.
export const dashboardKeys = {
  summary: ['assignments', 'dashboard', 'summary'] as const,
  recent: ['assignments', 'dashboard', 'recent'] as const,
}
