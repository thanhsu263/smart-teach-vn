import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Navigate } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { DashboardCard } from '../components/DashboardCard'
import { FormError, Switch } from '../components/form'
import { PageHeader } from '../components/page'
import { QueryState, Skeleton } from '../components/states'
import { badge, card, muted } from '../components/ui'
import { adminApi, adminKeys } from './api'
import { ProUsersCard } from './ProUsersCard'
import { ToolsCard, UserToolsCard } from './ToolsAdmin'

export function AdminPage() {
  const { user } = useAuth()
  // The backend checks the role too; this only keeps teachers off a page full of 403s.
  if (user?.role !== 'ADMIN') return <Navigate to="/classes" replace />
  return (
    <div className="space-y-6">
      <PageHeader title="Quản trị" description="Cài đặt chung của server, gói Pro của người dùng và các tiện ích lớp học." />
      {/* The two server switches side by side; the long lists below get the full width. */}
      <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-2">
        <KeepAliveCard />
        <UserToolsCard />
      </div>
      <ProUsersCard />
      <ToolsCard />
    </div>
  )
}

function KeepAliveCard() {
  const queryClient = useQueryClient()
  const status = useQuery({ queryKey: adminKeys.keepAlive, queryFn: adminApi.keepAlive })
  const toggle = useMutation({
    mutationFn: adminApi.setKeepAlive,
    onSuccess: (data) => queryClient.setQueryData(adminKeys.keepAlive, data),
  })

  return (
    <QueryState
      query={status}
      error="Không tải được trạng thái."
      loading={
        <div role="status" aria-label="Đang tải" className={`${card} space-y-3`}>
          <Skeleton className="h-5 w-1/2" />
          <Skeleton className="h-4 w-full" />
          <Skeleton className="h-4 w-4/5" />
        </div>
      }
    >
      {(data) => (
        <DashboardCard
          title="Giữ server luôn thức"
          description="Gói miễn phí tắt server sau 15 phút không có truy cập."
          actions={
            <Switch
              checked={data.enabled}
              label="Giữ server luôn thức"
              disabled={toggle.isPending}
              onChange={(enabled) => toggle.mutate(enabled)}
            />
          }
        >
          <div className="space-y-4">
            <p className={muted}>
              Lần mở sau phải chờ 2–3 phút. Khi bật, server tự gọi chính nó mỗi {data.intervalMinutes} phút để không bị
              tắt.
            </p>
            {toggle.isError && <FormError message="Không đổi được trạng thái. Thử lại." />}

            <dl className="grid gap-x-4 gap-y-1 text-sm sm:grid-cols-[auto_1fr] sm:gap-y-2">
              <dt className="text-ink-muted">Trạng thái</dt>
              <dd className="mb-2 sm:mb-0">
                <span className={badge(data.enabled ? 'success' : 'neutral')}>{data.enabled ? 'Đang bật' : 'Đang tắt'}</span>
              </dd>
              <dt className="text-ink-muted">Địa chỉ ping</dt>
              <dd className="mb-2 text-ink wrap-anywhere sm:mb-0">
                {data.targetUrl ?? 'Chưa cấu hình (chạy local), bật cũng không ping'}
              </dd>
              <dt className="text-ink-muted">Lần ping gần nhất</dt>
              <dd className="text-ink">
                {data.lastPingAt ? (
                  <>
                    {new Date(data.lastPingAt).toLocaleString('vi-VN')} ·{' '}
                    <span className={`font-semibold ${data.lastPingOk ? 'text-success' : 'text-danger'}`}>
                      {data.lastPingOk ? 'thành công' : 'thất bại'}
                    </span>
                  </>
                ) : (
                  'Chưa có (từ lúc server khởi động)'
                )}
              </dd>
            </dl>
          </div>
        </DashboardCard>
      )}
    </QueryState>
  )
}
