import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { billingApi, billingKeys, freeFeatures, planNames, proFeatures, vnd } from '../billing/api'
import { Icon } from '../components/Icon'
import { badge, button } from '../components/ui'
import { SectionScene } from './Journey'
import { SectionHeading } from './ProductSections'

function Features({ items }: { items: string[] }) {
  return (
    <ul className="space-y-2.5">
      {items.map((item) => (
        <li key={item} className="flex gap-2.5 text-ink">
          <Icon name="check" className="mt-0.5 size-5 shrink-0 text-success" />
          {item}
        </li>
      ))}
    </ul>
  )
}

// Same look as the in-app pricing page: white cards, the yearly plan outlined in the primary colour.
const cardClass = (highlight: boolean) =>
  `lp-reveal flex flex-col rounded-lg bg-surface p-6 shadow-card md:p-8 ${
    highlight ? 'border-2 border-primary' : 'border border-border'
  }`

// Prices come from the same public endpoint the in-app pricing page uses, so the landing never shows a
// price the server does not charge.
export function PricingSection() {
  const plans = useQuery({ queryKey: billingKeys.plans, queryFn: billingApi.plans, staleTime: 5 * 60_000 })

  return (
    <section id="pricing" className="relative scroll-mt-20 py-20 md:py-28" aria-labelledby="pricing-title">
      <SectionScene name="pricing" />
      <div className="lp-cv mx-auto max-w-6xl px-4 md:px-6">
        <SectionHeading
          eyebrow="Bảng giá"
          title={<span id="pricing-title">Gói miễn phí đủ để dạy.</span>}
          lead="Pro dành cho thầy cô muốn mang tiện ích lớp học theo tài khoản, mở trên máy nào cũng được."
          center
        />
        <div className="mt-12 grid gap-5 lg:grid-cols-3">
          <article className={cardClass(false)}>
            <h3 className="text-heading text-ink">Miễn phí</h3>
            <p className="mt-3 text-3xl font-extrabold text-ink">0đ</p>
            <div className="mt-6 flex-1">
              <Features items={freeFeatures} />
            </div>
            <Link to="/register" className={`${button('secondary')} lp-press mt-8 w-full`}>
              Bắt đầu miễn phí
            </Link>
          </article>

          {plans.isPending &&
            [0, 1].map((i) => (
              <div key={i} role="status" aria-label="Đang tải bảng giá" className="h-96 animate-pulse rounded-lg bg-surface" />
            ))}

          {plans.isError && (
            <p className="rounded-lg border border-border bg-surface p-6 text-ink-muted lg:col-span-2">
              Chưa tải được giá gói Pro. Máy chủ có thể đang khởi động, thầy cô thử tải lại trang sau ít phút.
            </p>
          )}

          {plans.data?.plans.map((plan) => {
            const yearly = plan.plan === 'pro_year'
            return (
              <article key={plan.plan} className={cardClass(yearly)}>
                <div className="flex items-center justify-between gap-2">
                  <h3 className="text-heading text-ink">{planNames[plan.plan]}</h3>
                  {yearly && <span className={badge('info')}>Tiết kiệm 2 tháng</span>}
                </div>
                <p className="mt-3 text-3xl font-extrabold text-ink">
                  {vnd(plan.priceVnd)}{' '}
                  <span className="text-base font-normal whitespace-nowrap text-ink-muted">/ {plan.days} ngày</span>
                </p>
                <div className="mt-6 flex-1">
                  <Features items={proFeatures} />
                </div>
                {/* Buying needs an account: log in, then land on the in-app pricing page. */}
                <Link
                  to="/login"
                  state={{ from: '/pricing' }}
                  className={`${button(yearly ? 'primary' : 'secondary')} lp-press mt-8 w-full`}
                >
                  Mua {planNames[plan.plan]}
                </Link>
              </article>
            )
          })}
        </div>
        {plans.data && !plans.data.checkoutEnabled && (
          <p className="mt-6 text-center text-sm text-ink-muted">
            Thanh toán trực tuyến chưa mở. Thầy cô cần Pro có thể liên hệ quản trị viên để được kích hoạt.
          </p>
        )}
      </div>
    </section>
  )
}
