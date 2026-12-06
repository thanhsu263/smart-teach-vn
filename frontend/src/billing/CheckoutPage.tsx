import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { DashboardCard } from '../components/DashboardCard'
import { FormError } from '../components/form'
import { Icon } from '../components/Icon'
import { PageHeader } from '../components/page'
import { QueryState } from '../components/states'
import { badge, button, muted } from '../components/ui'
import { api, problemOf } from '../lib/api'
import type { User } from '../lib/types'
import { billingApi, billingKeys, formatDate, planNames, statusLabels, vnd, type Order } from './api'

/**
 * Stands in for a payment provider's page. A real gateway would show its own page and then call the
 * backend; here the "Pay" button does that call, so the whole flow can be tried without money.
 */
export function CheckoutPage() {
  const { code = '' } = useParams()
  const order = useQuery({ queryKey: billingKeys.order(code), queryFn: () => billingApi.order(code) })

  return (
    <div className="space-y-6">
      <PageHeader title="Thanh toán" back={{ to: '/pricing', label: 'Gói Pro' }} />
      <QueryState query={order} error="Không tìm thấy đơn hàng.">
        {(data) => <OrderBox order={data} />}
      </QueryState>
    </div>
  )
}

function OrderBox({ order }: { order: Order }) {
  const queryClient = useQueryClient()
  const { updateUser } = useAuth()
  const onDone = async (updated: Order) => {
    queryClient.setQueryData(billingKeys.order(updated.code), updated)
    void queryClient.invalidateQueries({ queryKey: billingKeys.orders })
    if (updated.status === 'paid') {
      // The plan end lives on the user; fetch it again so the whole app sees Pro right away.
      updateUser((await api.get<User>('/api/me')).data)
    }
  }
  const pay = useMutation({ mutationFn: () => billingApi.fakePay(order.code), onSuccess: onDone })
  const cancel = useMutation({ mutationFn: () => billingApi.cancel(order.code), onSuccess: onDone })
  const error = pay.error ?? cancel.error

  return (
    <DashboardCard title="Chi tiết đơn hàng" className="max-w-lg">
      <div className="space-y-5">
        <p className="flex items-start gap-2 rounded-sm bg-warning/10 p-3 text-sm text-ink">
          <Icon name="alert" className="size-5 shrink-0 text-warning" />
          Cổng thanh toán giả lập để thử: không có tiền thật nào được trừ.
        </p>

        <dl className="grid grid-cols-[auto_1fr] gap-x-4 gap-y-2.5 text-sm">
          <dt className="text-ink-muted">Mã đơn</dt>
          <dd className="font-mono text-ink">{order.code}</dd>
          <dt className="text-ink-muted">Gói</dt>
          <dd className="text-ink">{order.plan ? planNames[order.plan] : `${order.days} ngày Pro`}</dd>
          <dt className="text-ink-muted">Số tiền</dt>
          <dd className="text-lg font-bold text-ink">{vnd(order.amountVnd)}</dd>
          <dt className="text-ink-muted">Trạng thái</dt>
          <dd>
            <span className={badge(order.status === 'paid' ? 'success' : order.status === 'pending' ? 'warning' : 'neutral')}>
              {statusLabels[order.status]}
            </span>
          </dd>
          {order.status === 'pending' && (
            <>
              <dt className="text-ink-muted">Hạn thanh toán</dt>
              <dd className="text-ink">{new Date(order.expiresAt).toLocaleString('vi-VN')}</dd>
            </>
          )}
        </dl>

        {order.status === 'pending' && (
          <div className="flex flex-wrap gap-2">
            <button
              type="button"
              className={button()}
              disabled={pay.isPending || cancel.isPending}
              onClick={() => pay.mutate()}
            >
              {pay.isPending ? 'Đang thanh toán…' : `Thanh toán ${vnd(order.amountVnd)}`}
            </button>
            <button
              type="button"
              className={button('ghost')}
              disabled={pay.isPending || cancel.isPending}
              onClick={() => cancel.mutate()}
            >
              Huỷ đơn
            </button>
          </div>
        )}

        {order.status === 'paid' && order.paidAt && (
          <div className="space-y-3">
            <p className="font-semibold text-success">Thanh toán thành công ngày {formatDate(order.paidAt)}. Pro đã được kích hoạt.</p>
            <Link to="/tools" className={button()}>
              Mở tiện ích lớp học
            </Link>
          </div>
        )}

        {order.status === 'cancelled' && (
          <p className={muted}>
            Đơn đã huỷ.{' '}
            <Link to="/pricing" className="font-semibold text-primary hover:underline">
              Chọn lại gói
            </Link>
          </p>
        )}

        {error && (
          <FormError
            message={
              problemOf(error)?.status === 409
                ? 'Đơn này đã quá hạn hoặc không còn chờ thanh toán. Tạo đơn mới ở trang Gói Pro.'
                : 'Không thực hiện được. Thử lại.'
            }
          />
        )}
      </div>
    </DashboardCard>
  )
}
