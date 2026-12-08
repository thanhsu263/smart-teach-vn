import { useMutation, useQuery } from '@tanstack/react-query'
import { Link, useNavigate } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { DashboardCard } from '../components/DashboardCard'
import { usePaperPlane } from '../components/paper-plane'
import { FormError } from '../components/form'
import { Icon } from '../components/Icon'
import { PageHeader } from '../components/page'
import { QueryState, Skeleton } from '../components/states'
import { badge, button, card, muted } from '../components/ui'
import { problemOf } from '../lib/api'
import {
  billingApi,
  billingKeys,
  formatDate,
  freeFeatures,
  planNames,
  proFeatures,
  statusLabels,
  vnd,
  type Order,
  type Plan,
} from './api'

export function PricingPage() {
  const { user } = useAuth()
  const plans = useQuery({ queryKey: billingKeys.plans, queryFn: billingApi.plans })
  const orders = useQuery({ queryKey: billingKeys.orders, queryFn: billingApi.orders })
  usePaperPlane(plans.isPending, 'Đang tải bảng giá…')

  return (
    <div className="space-y-6">
      <PageHeader title="Gói Pro" description="Gói miễn phí đủ để dạy. Pro giúp mang tiện ích theo tài khoản." />

      <section className={`${card} flex items-center gap-4`}>
        <span className="grid size-11 shrink-0 place-items-center rounded-md bg-accent-tint text-brand">
          <Icon name="star" />
        </span>
        {user?.role === 'ADMIN' ? (
          <p className="text-ink">Tài khoản quản trị dùng được mọi tính năng Pro.</p>
        ) : user?.pro && user.proUntil ? (
          <p className="text-ink">
            Bạn đang dùng <span className={badge('success')}>Pro</span> đến hết ngày{' '}
            <strong>{formatDate(user.proUntil)}</strong>. Mua thêm sẽ cộng tiếp vào ngày này.
          </p>
        ) : (
          <p className="text-ink">
            Bạn đang dùng <span className={badge()}>Miễn phí</span>
            {user?.proUntil && <> (gói Pro đã hết hạn ngày {formatDate(user.proUntil)})</>}.
          </p>
        )}
      </section>

      <QueryState
        query={plans}
        error="Không tải được bảng giá."
        loading={
          <div role="status" aria-label="Đang tải" className="grid gap-4 md:grid-cols-3">
            <Skeleton className="h-64" />
            <Skeleton className="h-64" />
            <Skeleton className="h-64" />
          </div>
        }
      >
        {(data) => (
          <>
            <div className="grid gap-4 md:grid-cols-3">
              <section className={`${card} flex flex-col gap-4`}>
                <h2 className="text-heading text-ink">Miễn phí</h2>
                <p className="text-2xl font-bold text-ink">0đ</p>
                <Features items={freeFeatures} />
              </section>
              {data.plans.map((plan) => (
                <PlanCard key={plan.plan} plan={plan} checkoutEnabled={data.checkoutEnabled} />
              ))}
            </div>
            {!data.checkoutEnabled && (
              <p className={muted}>
                Thanh toán trực tuyến chưa mở. Liên hệ quản trị viên để được kích hoạt Pro.
              </p>
            )}
          </>
        )}
      </QueryState>

      <DashboardCard title="Lịch sử đơn hàng" flush>
        <QueryState
          query={orders}
          error="Không tải được lịch sử đơn hàng."
          loading={
            <div role="status" aria-label="Đang tải" className="px-5 pb-5">
              <Skeleton className="h-10" />
            </div>
          }
          isEmpty={(list) => list.length === 0}
          empty={<p className={`${muted} px-5 pb-5`}>Chưa có đơn nào.</p>}
        >
          {(list) => <OrderTable orders={list} />}
        </QueryState>
      </DashboardCard>
    </div>
  )
}

function PlanCard({ plan, checkoutEnabled }: { plan: Plan; checkoutEnabled: boolean }) {
  const navigate = useNavigate()
  const buy = useMutation({
    mutationFn: () => billingApi.create(plan.plan),
    onSuccess: (order) => {
      if (order.checkoutUrl) void navigate(order.checkoutUrl)
    },
  })
  const yearly = plan.plan === 'pro_year'

  return (
    <section className={`${card} flex flex-col gap-4 ${yearly ? 'ring-2 ring-primary' : ''}`}>
      <div className="flex items-center justify-between gap-2">
        <h2 className="text-heading text-ink">{planNames[plan.plan]}</h2>
        {yearly && <span className={badge('info')}>Tiết kiệm 2 tháng</span>}
      </div>
      <p className="text-2xl font-bold text-ink">
        {vnd(plan.priceVnd)} <span className="text-base font-normal text-ink-muted">/ {plan.days} ngày</span>
      </p>
      <Features items={proFeatures} />
      {/* mt-auto keeps the buy buttons on one line when the cards differ in height. */}
      <button
        type="button"
        className={`${button(yearly ? 'primary' : 'secondary')} mt-auto w-full`}
        disabled={!checkoutEnabled || buy.isPending}
        onClick={() => buy.mutate()}
      >
        {buy.isPending ? 'Đang tạo đơn…' : `Mua ${planNames[plan.plan]}`}
      </button>
      {buy.isError && (
        <FormError
          message={
            problemOf(buy.error)?.status === 503
              ? 'Thanh toán trực tuyến chưa mở. Liên hệ quản trị viên.'
              : 'Không tạo được đơn. Thử lại.'
          }
        />
      )}
    </section>
  )
}

function Features({ items }: { items: string[] }) {
  return (
    <ul className="space-y-2 text-sm text-ink">
      {items.map((item) => (
        <li key={item} className="flex gap-2">
          <Icon name="check" className="size-5 shrink-0 text-success" />
          {item}
        </li>
      ))}
    </ul>
  )
}

function OrderTable({ orders }: { orders: Order[] }) {
  return (
    <div className="overflow-x-auto">
      <table className="w-full min-w-[36rem] text-left text-sm">
        <thead className="bg-page/60 text-xs tracking-wide text-ink-muted uppercase">
          <tr>
            <th className="px-5 py-2.5 font-semibold">Mã đơn</th>
            <th className="px-4 py-2.5 font-semibold">Gói</th>
            <th className="px-4 py-2.5 font-semibold">Số tiền</th>
            <th className="px-4 py-2.5 font-semibold">Ngày tạo</th>
            <th className="px-5 py-2.5 font-semibold">Trạng thái</th>
          </tr>
        </thead>
        <tbody>
          {orders.map((order) => (
            <tr key={order.code} className="border-t border-border transition-colors duration-150 hover:bg-page">
              <td className="px-5 py-3 font-mono text-ink">{order.code}</td>
              <td className="px-4 py-3 text-ink">
                {order.plan ? planNames[order.plan] : `Quản trị viên tặng ${order.days} ngày`}
              </td>
              <td className="px-4 py-3 text-ink">{vnd(order.amountVnd)}</td>
              <td className="px-4 py-3 text-ink">{formatDate(order.createdAt)}</td>
              <td className="px-5 py-3 whitespace-nowrap">
                <span className={badge(order.status === 'paid' ? 'success' : order.status === 'pending' ? 'warning' : 'neutral')}>
                  {statusLabels[order.status]}
                </span>
                {order.checkoutUrl && (
                  <Link to={order.checkoutUrl} className="ml-2 font-semibold text-primary hover:underline">
                    Thanh toán
                  </Link>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
