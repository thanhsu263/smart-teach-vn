import { badge } from '../components/ui'
import type { AssignmentStatus } from '../lib/types'
import { statusLabel, statusTone } from './api'

/** Status chip: Nháp / Đã giao / Đã đóng. The dot repeats the colour, the text carries the meaning. */
export function StatusBadge({ status }: { status: AssignmentStatus }) {
  return (
    <span className={`${badge(statusTone[status])} gap-1.5 before:size-1.5 before:rounded-full before:bg-current`}>
      {statusLabel[status]}
    </span>
  )
}
