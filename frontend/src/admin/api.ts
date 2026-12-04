import { api } from '../lib/api'
import type { KeepAliveStatus, Page, Role } from '../lib/types'
import type { ToolAccess, ToolKind } from '../tools/api'

export interface AdminTool {
  id: number
  slug: string
  kind: ToolKind
  name: string
  description: string | null
  icon: string
  url: string | null
  access: ToolAccess
  enabled: boolean
  position: number
  version: number
}

export interface CreateToolInput {
  slug: string
  kind: Exclude<ToolKind, 'built_in'>
  name: string
  description: string
  icon: string
  url: string
  access: ToolAccess
}

export interface UpdateToolInput {
  name: string
  description: string | null
  icon: string
  url: string | null
  access: ToolAccess
  enabled: boolean
  version: number
}

export interface AppSettings {
  userToolsEnabled: boolean
}

export interface AdminUser {
  id: number
  email: string
  fullName: string
  role: Role
  createdAt: string
  proUntil: string | null
  pro: boolean
}

export const adminKeys = {
  users: (q: string, page: number) => ['admin', 'users', q, page] as const,
  keepAlive: ['admin', 'keep-alive'] as const,
  tools: ['admin', 'tools'] as const,
  settings: ['admin', 'settings'] as const,
}

export const adminApi = {
  keepAlive: async () => (await api.get<KeepAliveStatus>('/api/admin/keep-alive')).data,
  setKeepAlive: async (enabled: boolean) =>
    (await api.put<KeepAliveStatus>('/api/admin/keep-alive', { enabled })).data,

  tools: async () => (await api.get<AdminTool[]>('/api/admin/tools')).data,
  createTool: async (input: CreateToolInput) => (await api.post<AdminTool>('/api/admin/tools', input)).data,
  updateTool: async ({ id, ...input }: UpdateToolInput & { id: number }) =>
    (await api.put<AdminTool>(`/api/admin/tools/${id}`, input)).data,
  deleteTool: async (id: number) => {
    await api.delete(`/api/admin/tools/${id}`)
  },
  reorderTools: async (ids: number[]) => (await api.put<AdminTool[]>('/api/admin/tools/order', { ids })).data,

  settings: async () => (await api.get<AppSettings>('/api/admin/settings')).data,
  setSettings: async (settings: AppSettings) => (await api.put<AppSettings>('/api/admin/settings', settings)).data,

  users: async (q: string, page: number) =>
    (await api.get<Page<AdminUser>>('/api/admin/users', { params: { q, page, size: 10 } })).data,
  grantPro: async ({ id, days }: { id: number; days: number }) =>
    (await api.post<AdminUser>(`/api/admin/users/${id}/pro`, { days })).data,
  revokePro: async (id: number) => (await api.delete<AdminUser>(`/api/admin/users/${id}/pro`)).data,
}
