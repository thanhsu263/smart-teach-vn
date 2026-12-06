import { api } from '../lib/api'

export type PlanId = 'pro_month' | 'pro_year'
export type OrderStatus = 'pending' | 'paid' | 'cancelled'

export interface Plan {
  plan: PlanId
  days: number
  priceVnd: number
}

export interface Plans {
  plans: Plan[]
  /** False when no payment gateway is on (production for now): Pro comes from the admin. */
  checkoutEnabled: boolean
}

export interface Order {
  code: string
  /** Null for days given by the admin. */
  plan: PlanId | null
  days: number
  amountVnd: number
  provider: 'fake' | 'admin'
  status: OrderStatus
  createdAt: string
  paidAt: string | null
  expiresAt: string
  checkoutUrl: string | null
}

export const billingKeys = {
  plans: ['billing', 'plans'] as const,
  orders: ['billing', 'orders'] as const,
  order: (code: string) => ['billing', 'orders', code] as const,
}

export const billingApi = {
  plans: async () => (await api.get<Plans>('/api/public/billing/plans')).data,
  orders: async () => (await api.get<Order[]>('/api/billing/orders')).data,
  order: async (code: string) => (await api.get<Order>(`/api/billing/orders/${code}`)).data,
  create: async (plan: PlanId) => (await api.post<Order>('/api/billing/orders', { plan })).data,
  fakePay: async (code: string) => (await api.post<Order>(`/api/billing/orders/${code}/fake-pay`)).data,
  cancel: async (code: string) => (await api.post<Order>(`/api/billing/orders/${code}/cancel`)).data,
}

export const planNames: Record<PlanId, string> = {
  pro_month: 'Pro 1 tháng',
  pro_year: 'Pro 1 năm',
}

// Shown on the pricing page and on the landing page.
export const freeFeatures = ['Lớp học, quiz, bài tập, live quiz', 'Tiện ích lớp học, lưu trên máy này']

export const proFeatures = [
  'Mọi thứ của gói miễn phí',
  'Lưu danh sách và cài đặt tiện ích vào tài khoản, mở trên máy nào cũng được',
  'Lấy danh sách học sinh từ lớp vào vòng quay, chia nhóm, sơ đồ chỗ ngồi',
  'Dùng các tiện ích gói Pro',
]

export const statusLabels: Record<OrderStatus, string> = {
  pending: 'Chờ thanh toán',
  paid: 'Đã thanh toán',
  cancelled: 'Đã huỷ',
}

export const vnd = (amount: number) => `${amount.toLocaleString('vi-VN')}đ`

export const formatDate = (iso: string) => new Date(iso).toLocaleDateString('vi-VN')
