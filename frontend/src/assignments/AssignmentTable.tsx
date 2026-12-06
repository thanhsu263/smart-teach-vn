import { Link } from 'react-router'
import { Icon } from '../components/Icon'
import { muted } from '../components/ui'
import type { AssignmentSummary } from '../lib/types'
import { StatusBadge } from './StatusBadge'

const dateFormat = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

function due(a: AssignmentSummary) {
  return a.dueAt ? dateFormat.format(new Date(a.dueAt)) : 'Không hạn'
}

/**
 * Assignments as a table when the box it sits in is at least 36rem wide, and as a list of cards when
 * narrower. A container query, not the viewport: the same table sits in a full-width panel on the
 * assignments page and in a narrower card on the dashboard. The whole row is one link
 * (the title's link is stretched over it), so it highlights and opens as a unit. `topBorder` draws a line
 * above, for when the table follows a card heading.
 */
export function AssignmentTable({ items, topBorder = true }: { items: AssignmentSummary[]; topBorder?: boolean }) {
  const top = topBorder ? 'border-t' : ''
  return (
    <div className="@container">
      <table className="hidden w-full text-left text-sm @xl:table">
        <thead className={`${top} border-b border-border bg-page/60 text-xs font-semibold tracking-wide text-ink-muted uppercase`}>
          <tr>
            <th scope="col" className="py-3 pr-4 pl-5 font-semibold">
              Bài tập
            </th>
            <th scope="col" className="px-4 py-3 font-semibold">
              Hạn nộp
            </th>
            <th scope="col" className="px-4 py-3 font-semibold">
              Mã bài
            </th>
            <th scope="col" className="py-3 pr-5 pl-4 font-semibold">
              Trạng thái
            </th>
          </tr>
        </thead>
        <tbody className="divide-y divide-border">
          {items.map((a) => (
            <tr key={a.id} className="group relative transition-colors duration-150 hover:bg-primary-tint">
              <td className="py-3.5 pr-4 pl-5">
                <Link
                  to={`/assignments/${a.id}`}
                  className="block max-w-[28rem] truncate font-semibold text-ink after:absolute after:inset-0 group-hover:text-primary focus-visible:outline-none focus-visible:after:outline-3 focus-visible:after:-outline-offset-3 focus-visible:after:outline-primary"
                >
                  {a.title}
                </Link>
                <span className="text-ink-muted">{a.className}</span>
              </td>
              <td className="px-4 py-3.5 whitespace-nowrap text-ink">{due(a)}</td>
              <td className="px-4 py-3.5 font-mono text-ink-muted">{a.status === 'draft' ? '—' : a.publicCode}</td>
              <td className="py-3.5 pr-5 pl-4">
                <StatusBadge status={a.status} />
              </td>
            </tr>
          ))}
        </tbody>
      </table>

      <ul className={`${top} divide-y divide-border border-border @xl:hidden`}>
        {items.map((a) => (
          <li key={a.id}>
            <Link
              to={`/assignments/${a.id}`}
              className="flex items-center gap-3 px-5 py-3.5 transition-colors duration-150 hover:bg-primary-tint"
            >
              <div className="min-w-0 flex-1">
                <p className="truncate font-semibold text-ink">{a.title}</p>
                <p className={`${muted} truncate`}>
                  {a.className} · {due(a)}
                </p>
                <div className="mt-1.5 flex items-center gap-2">
                  <StatusBadge status={a.status} />
                  {a.status !== 'draft' && <span className="font-mono text-xs text-ink-muted">{a.publicCode}</span>}
                </div>
              </div>
              <Icon name="next" className="size-5 shrink-0 text-ink-muted" />
            </Link>
          </li>
        ))}
      </ul>
    </div>
  )
}
