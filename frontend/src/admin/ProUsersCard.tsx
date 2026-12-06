import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useId, useState, type FormEvent } from 'react'
import { useConfirm } from '../components/confirm-context'
import { DashboardCard } from '../components/DashboardCard'
import { FormError } from '../components/form'
import { Icon } from '../components/Icon'
import { Pagination } from '../components/page'
import { QueryState, SkeletonList } from '../components/states'
import { badge, button, input, muted, select } from '../components/ui'
import { initials } from '../lib/names'
import { adminApi, type AdminUser } from './api'

const grantOptions = [
  { days: 30, label: '30 ngày' },
  { days: 365, label: '1 năm' },
  { days: 7, label: '7 ngày (dùng thử)' },
]

/** Find a teacher and give or remove Pro by hand, e.g. after a bank transfer. */
export function ProUsersCard() {
  const searchId = useId()
  const [text, setText] = useState('')
  const [q, setQ] = useState('')
  const [page, setPage] = useState(0)
  const users = useQuery({
    queryKey: ['admin', 'users', q, page],
    queryFn: () => adminApi.users(q, page),
    placeholderData: keepPreviousData,
  })

  const search = (e: FormEvent) => {
    e.preventDefault()
    setQ(text.trim())
    setPage(0)
  }

  return (
    <DashboardCard
      title="Người dùng & gói Pro"
      description="Tìm theo email hoặc tên, cộng thêm ngày Pro (ví dụ sau khi giáo viên chuyển khoản) hoặc kết thúc Pro ngay."
      flush
    >
      <form onSubmit={search} role="search" className="flex gap-2 px-5 pb-4">
        <label htmlFor={searchId} className="sr-only">
          Tìm người dùng
        </label>
        <input
          id={searchId}
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder="Email hoặc tên"
          className={input}
        />
        <button type="submit" className={button('secondary')}>
          <Icon name="search" />
          Tìm
        </button>
      </form>

      <QueryState
        query={users}
        error="Không tải được danh sách người dùng."
        loading={
          <div className="px-5 pb-5">
            <SkeletonList rows={3} />
          </div>
        }
        isEmpty={(data) => data.content.length === 0}
        empty={<p className={`${muted} px-5 pb-5`}>Không có người dùng nào khớp.</p>}
      >
        {(data) => (
          <>
            <ul className="divide-y divide-border border-t border-border">
              {data.content.map((user) => (
                <UserRow key={user.id} user={user} />
              ))}
            </ul>
            {data.totalPages > 1 && (
              <div className="border-t border-border px-5 py-4">
                <Pagination page={page} totalPages={data.totalPages} onChange={setPage} />
              </div>
            )}
          </>
        )}
      </QueryState>
    </DashboardCard>
  )
}

function UserRow({ user }: { user: AdminUser }) {
  const queryClient = useQueryClient()
  const confirm = useConfirm()
  const selectId = useId()
  const [days, setDays] = useState(grantOptions[0].days)
  const done = () => void queryClient.invalidateQueries({ queryKey: ['admin', 'users'] })
  const grant = useMutation({ mutationFn: adminApi.grantPro, onSuccess: done })
  const revoke = useMutation({ mutationFn: adminApi.revokePro, onSuccess: done })
  const busy = grant.isPending || revoke.isPending
  const admin = user.role === 'ADMIN'

  const onRevoke = async () => {
    const ok = await confirm({
      title: `Kết thúc Pro của ${user.fullName}?`,
      message: 'Các tiện ích đã lưu vẫn còn, nhưng phải có Pro mới mở lại được.',
      confirmLabel: 'Kết thúc Pro',
      danger: true,
    })
    if (ok) revoke.mutate(user.id)
  }

  return (
    <li className="flex flex-wrap items-center gap-3 px-5 py-3 transition-colors duration-150 hover:bg-page">
      <span
        aria-hidden="true"
        className="grid size-9 shrink-0 place-items-center rounded-full bg-primary-tint text-sm font-bold text-primary"
      >
        {initials(user.fullName)}
      </span>
      <div className="min-w-0 flex-1">
        <p className="font-semibold break-words text-ink">{user.fullName}</p>
        <p className="text-sm break-all text-ink-muted">{user.email}</p>
      </div>
      <div className="text-sm">
        {admin ? (
          <span className={badge('info')}>Quản trị viên</span>
        ) : user.pro && user.proUntil ? (
          <span className={badge('success')}>Pro đến {new Date(user.proUntil).toLocaleDateString('vi-VN')}</span>
        ) : (
          <span className={badge()}>Miễn phí</span>
        )}
      </div>
      {!admin && (
        <div className="flex flex-wrap items-center gap-2">
          <label htmlFor={selectId} className="sr-only">
            Số ngày Pro cho {user.fullName}
          </label>
          <select id={selectId} value={days} onChange={(e) => setDays(Number(e.target.value))} className={select}>
            {grantOptions.map((o) => (
              <option key={o.days} value={o.days}>
                {o.label}
              </option>
            ))}
          </select>
          <button
            type="button"
            className={button('secondary', 'sm')}
            disabled={busy}
            onClick={() => grant.mutate({ id: user.id, days })}
          >
            Cộng ngày
          </button>
          {user.pro && (
            <button type="button" className={button('ghostDanger', 'sm')} disabled={busy} onClick={() => void onRevoke()}>
              Kết thúc
            </button>
          )}
        </div>
      )}
      {(grant.isError || revoke.isError) && (
        <div className="basis-full">
          <FormError message="Không lưu được, hãy thử lại." />
        </div>
      )}
    </li>
  )
}
