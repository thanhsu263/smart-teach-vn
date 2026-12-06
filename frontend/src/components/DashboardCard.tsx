import { useId, type ReactNode } from 'react'
import { muted, panel } from './ui'

/**
 * A titled white box: heading, optional short description, actions on the right, then the content.
 * `flush` drops the content padding, for tables and lists that run edge to edge.
 */
export function DashboardCard({
  title,
  description,
  actions,
  flush = false,
  className = '',
  children,
}: {
  title: ReactNode
  description?: ReactNode
  actions?: ReactNode
  flush?: boolean
  className?: string
  children: ReactNode
}) {
  const id = useId()
  return (
    <section aria-labelledby={id} className={`${panel} flex flex-col ${className}`}>
      <header className="flex flex-wrap items-start justify-between gap-3 px-5 pt-5">
        <div className="min-w-0">
          <h2 id={id} className="text-heading text-ink">
            {title}
          </h2>
          {description && <p className={`${muted} mt-0.5`}>{description}</p>}
        </div>
        {actions && <div className="flex flex-wrap gap-2">{actions}</div>}
      </header>
      <div className={flush ? 'mt-4 flex-1' : 'flex-1 p-5'}>{children}</div>
    </section>
  )
}
