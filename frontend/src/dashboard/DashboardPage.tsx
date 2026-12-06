import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { AssignmentTable } from '../assignments/AssignmentTable'
import { useAuth } from '../auth/auth-context'
import { DashboardCard } from '../components/DashboardCard'
import { Icon, type IconName } from '../components/Icon'
import { PageHeader } from '../components/page'
import { EmptyState, ErrorState, QueryState, Skeleton, SkeletonList } from '../components/states'
import { button, panel } from '../components/ui'
import { dashboardApi, dashboardKeys, type DashboardSummary } from './api'

const stats: { key: keyof DashboardSummary; label: string; icon: IconName; to: string; tone: string }[] = [
  { key: 'classCount', label: 'Lớp học', icon: 'classes', to: '/classes', tone: 'bg-primary-tint text-primary' },
  { key: 'studentCount', label: 'Học sinh', icon: 'users', to: '/classes', tone: 'bg-accent-tint text-brand' },
  {
    key: 'openAssignmentCount',
    label: 'Bài đang mở',
    icon: 'assignment',
    to: '/assignments',
    tone: 'bg-success/10 text-success',
  },
  { key: 'pendingReviewCount', label: 'Bài chờ chấm', icon: 'check', to: '/assignments', tone: 'bg-warning/10 text-warning' },
]

const shortcuts: { to: string; label: string; hint: string; icon: IconName }[] = [
  { to: '/quizzes/new', label: 'Tạo quiz', hint: 'Soạn câu hỏi mới', icon: 'quiz' },
  { to: '/assignments/new', label: 'Giao bài', hint: 'Giao quiz cho một lớp', icon: 'assignment' },
  { to: '/quizzes', label: 'Mở phòng live', hint: 'Phòng chơi có mã PIN', icon: 'play' },
]

/** The teacher's home after signing in: four counts, the latest assignments and the common next steps. */
export function DashboardPage() {
  const { user } = useAuth()
  const summary = useQuery({ queryKey: dashboardKeys.summary, queryFn: dashboardApi.summary })
  const recent = useQuery({ queryKey: dashboardKeys.recent, queryFn: dashboardApi.recent })
  const givenName = user?.fullName.trim().split(/\s+/).pop()

  return (
    <div className="space-y-6">
      <PageHeader
        title="Tổng quan"
        description={givenName ? `Chào ${givenName}, đây là tình hình các lớp của bạn hôm nay.` : undefined}
      />

      {summary.isError ? (
        <ErrorState message="Không tải được số liệu tổng quan." onRetry={() => void summary.refetch()} />
      ) : (
        <ul className="grid grid-cols-2 gap-3 md:gap-4 lg:grid-cols-4" aria-busy={summary.isPending}>
          {stats.map((s) => (
            <li key={s.key}>
              <Link
                to={s.to}
                className={`${panel} flex h-full flex-col gap-3 p-4 transition-[box-shadow,border-color] duration-200 hover:border-primary/40 hover:shadow-raised md:flex-row md:items-center md:p-5`}
              >
                <span className={`grid size-11 shrink-0 place-items-center rounded-md ${s.tone}`}>
                  <Icon name={s.icon} />
                </span>
                <span className="min-w-0">
                  {summary.data ? (
                    <span className="block text-2xl leading-tight font-bold text-ink tabular-nums">
                      {summary.data[s.key].toLocaleString('vi-VN')}
                    </span>
                  ) : (
                    <Skeleton className="my-1.5 h-6 w-10" />
                  )}
                  <span className="block text-sm text-ink-muted">{s.label}</span>
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-[minmax(0,1fr)_18rem]">
        <DashboardCard
          title="Bài tập gần đây"
          description="5 bài mới tạo nhất"
          flush
          actions={
            <Link to="/assignments" className={button('ghost', 'sm')}>
              Xem tất cả
              <Icon name="next" className="size-4" />
            </Link>
          }
        >
          <QueryState
            query={recent}
            error="Không tải được bài tập gần đây."
            loading={
              <div className="px-5 pb-5">
                <SkeletonList rows={3} />
              </div>
            }
            isEmpty={(data) => data.totalElements === 0}
            empty={
              <div className="px-5 pb-5">
                <EmptyState
                  icon="assignment"
                  title="Chưa có bài tập nào"
                  description="Giao một quiz cho lớp để học sinh làm bằng mã riêng."
                  action={
                    <Link to="/assignments/new" className={button('primary', 'sm')}>
                      <Icon name="plus" />
                      Giao bài
                    </Link>
                  }
                />
              </div>
            }
          >
            {(data) => <AssignmentTable items={data.content} />}
          </QueryState>
        </DashboardCard>

        <DashboardCard title="Lối tắt" className="self-start">
          <ul className="space-y-2">
            {shortcuts.map((s) => (
              <li key={s.label}>
                <Link
                  to={s.to}
                  className="group flex items-center gap-3 rounded-sm border border-border p-3 transition-colors duration-150 hover:border-primary hover:bg-primary-tint"
                >
                  <span className="grid size-10 shrink-0 place-items-center rounded-sm bg-primary text-white">
                    <Icon name={s.icon} className="size-5" />
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block font-semibold text-ink group-hover:text-primary">{s.label}</span>
                    <span className="block truncate text-sm text-ink-muted">{s.hint}</span>
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </DashboardCard>
      </div>
    </div>
  )
}
