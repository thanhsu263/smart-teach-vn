import { api } from '../lib/api'
import type { KeepAliveStatus } from '../lib/types'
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

export const adminKeys = {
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
}
