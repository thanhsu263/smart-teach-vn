import { useMutation } from '@tanstack/react-query'
import { Link } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { DashboardCard } from '../components/DashboardCard'
import { FormError, Switch } from '../components/form'
import { PageHeader } from '../components/page'
import { badge, button, muted, panel } from '../components/ui'
import { api } from '../lib/api'
import { initials } from '../lib/names'
import type { User } from '../lib/types'

export function AccountPage() {
  const { user, updateUser } = useAuth()
  const save = useMutation({
    mutationFn: async (emailNotifications: boolean) =>
      (await api.put<User>('/api/me/settings', { emailNotifications })).data,
    onSuccess: updateUser,
  })

  // RequireAuth renders this page only with a user.
  if (!user) return null
  const enabled = save.isPending ? save.variables : user.emailNotifications
  const admin = user.role === 'ADMIN'

  return (
    <div className="space-y-6">
      <PageHeader title="Tài khoản" />

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-[20rem_minmax(0,1fr)]">
        <section aria-label="Thông tin" className={`${panel} p-6 text-center lg:self-start`}>
          <span
            aria-hidden="true"
            className="mx-auto grid size-20 place-items-center rounded-full bg-primary-tint text-2xl font-bold text-primary-deep"
          >
            {initials(user.fullName)}
          </span>
          <h2 className="mt-4 text-heading text-ink">{user.fullName}</h2>
          <p className="mt-1 text-sm break-all text-ink-muted">{user.email}</p>
          <p className="mt-3 flex flex-wrap justify-center gap-2">
            <span className={badge('neutral')}>{admin ? 'Quản trị viên' : 'Giáo viên'}</span>
            {(admin || user.pro) && <span className={badge('success')}>Pro</span>}
          </p>
          {!admin && (
            <Link to="/pricing" className={`${button('secondary', 'sm')} mt-5 w-full`}>
              {user.pro ? 'Gia hạn gói Pro' : 'Xem gói Pro'}
            </Link>
          )}
        </section>

        <DashboardCard title="Thông báo" className="self-start">
          <div className="space-y-4">
            <div className="flex items-start justify-between gap-4">
              <div>
                <h3 className="font-semibold text-ink">Email về bài tập</h3>
                <p className={`mt-1 ${muted}`}>
                  Nhắc bạn 24 giờ trước hạn nộp nếu còn học sinh chưa nộp, và gửi kết quả (số bài đã nộp, điểm trung
                  bình, câu sai nhiều nhất) khi bài tập kết thúc. Email đặt lại mật khẩu vẫn luôn được gửi.
                </p>
              </div>
              <Switch
                checked={enabled}
                label="Nhận email về bài tập"
                disabled={save.isPending}
                onChange={(checked) => save.mutate(checked)}
              />
            </div>
            {save.isError && <FormError message="Không lưu được cài đặt. Thử lại." />}
            <p role="status" className={muted}>
              {save.isSuccess && (enabled ? 'Đã bật email.' : 'Đã tắt email.')}
            </p>
          </div>
        </DashboardCard>
      </div>
    </div>
  )
}
