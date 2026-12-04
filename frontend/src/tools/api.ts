import { api } from '../lib/api'
import type { ClassItem, Page, Student } from '../lib/types'

export type ToolKind = 'built_in' | 'link' | 'embed'
export type ToolAccess = 'public' | 'account' | 'pro'

export interface Tool {
  slug: string
  kind: ToolKind
  name: string
  description: string
  icon: string
  access: ToolAccess
  /** Null for built-in tools and for locked ones. */
  url: string | null
  locked: boolean
}

export interface ToolCatalog {
  tools: Tool[]
  userToolsEnabled: boolean
}

/** What a Pro teacher saved for one tool; every field is null before the first save. */
export interface ToolData {
  data: Record<string, unknown> | null
  version: number | null
  updatedAt: string | null
}

export const toolKeys = {
  // The user is part of the key: signing in or out changes which tools are locked.
  catalog: (userId: number | undefined) => ['tools', userId ?? 'guest'] as const,
  classes: ['tools', 'classes'] as const,
}

export const toolsApi = {
  catalog: async () => (await api.get<ToolCatalog>('/api/public/tools')).data,
  loadData: async (slug: string) => (await api.get<ToolData>(`/api/tools/${slug}/data`)).data,
  saveData: async ({ slug, data, version }: { slug: string; data: Record<string, unknown>; version: number | null }) =>
    (await api.put<ToolData>(`/api/tools/${slug}/data`, { data, version })).data,
  // One page of 100 (the server's limit) covers any teacher's classes.
  classes: async () =>
    (await api.get<Page<ClassItem>>('/api/classes', { params: { page: 0, size: 100 } })).data.content,
  students: async (classId: number) => (await api.get<Student[]>(`/api/classes/${classId}/students`)).data,
}

export const accessLabels: Record<ToolAccess, string> = {
  public: 'Ai cũng dùng được',
  account: 'Cần đăng nhập',
  pro: 'Gói Pro',
}

/**
 * The built-in tools as seeded in V11__tools.sql. The page shows these right away, so the tools work
 * while a sleeping free-plan backend starts; the list from the server then replaces it.
 */
export const builtInFallback: Tool[] = [
  ['spinner', 'Vòng quay học sinh', 'Quay ngẫu nhiên để gọi một học sinh lên bảng.', 'wheel'],
  ['groups', 'Chia nhóm', 'Chia lớp thành nhóm ngẫu nhiên theo số nhóm hoặc số người mỗi nhóm.', 'users'],
  ['timer', 'Bấm giờ', 'Đếm ngược cho hoạt động trên lớp, hoặc bấm giờ.', 'timer'],
  ['noise', 'Đo độ ồn', 'Đo tiếng ồn trong lớp bằng micro và báo khi quá ngưỡng.', 'volume'],
  ['seating', 'Sơ đồ chỗ ngồi', 'Xếp học sinh vào bàn, đổi chỗ ngẫu nhiên và in ra.', 'seat'],
  ['random', 'Xúc xắc, đồng xu, bốc thăm', 'Tung xúc xắc, tung đồng xu, bốc số không lặp.', 'dice'],
  ['qr', 'Tạo mã QR', 'Biến một đường link thành mã QR lớn để học sinh quét.', 'qr'],
].map(([slug, name, description, icon]): Tool => ({
  slug,
  kind: 'built_in',
  name,
  description,
  icon,
  access: 'public',
  url: null,
  locked: false,
}))
