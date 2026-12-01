import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useEffect, useId, useRef, useState } from 'react'
import { Icon } from '../components/Icon'
import { Pagination } from '../components/page'
import { EmptyState, ErrorState, SkeletonList } from '../components/states'
import { badge, button, input, muted, select } from '../components/ui'
import type { BankQuestion, Question, QuestionKind } from '../lib/types'
import { type BankFilter, bankKeys, questionBankApi } from './api'
import { KIND_LABELS } from './schemas'

const SEARCH_DELAY_MS = 300

interface Props {
  open: boolean
  /** How many more questions the quiz can take. */
  room: number
  onAdd: (question: Question) => void
  onClose: () => void
}

/**
 * Finds questions in the teacher's other quizzes. "Thêm" copies the question into the quiz being
 * edited; it is saved with this quiz, so editing it here never changes the quiz it came from.
 */
export function QuestionBankDialog({ open, room, onAdd, onClose }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const titleId = useId()

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog) return
    if (open && !dialog.open) {
      dialog.showModal()
      // showModal() focuses the first button (Đóng), but the teacher opened this to type a search.
      dialog.querySelector<HTMLInputElement>('input[type="search"]')?.focus()
    }
    if (!open && dialog.open) dialog.close()
  }, [open])

  return (
    <dialog
      ref={dialogRef}
      aria-labelledby={titleId}
      onClose={onClose}
      className="m-auto max-h-[calc(100dvh-2rem)] w-[calc(100%-2rem)] max-w-2xl rounded-lg bg-surface p-0 text-ink shadow-raised"
    >
      {/* Mounted only while open, so the search starts empty each time and nothing loads in the background. */}
      {open && <BankSearch titleId={titleId} room={room} onAdd={onAdd} onClose={onClose} />}
    </dialog>
  )
}

function BankSearch({ titleId, room, onAdd, onClose }: Omit<Props, 'open'> & { titleId: string }) {
  const [text, setText] = useState('')
  const [filter, setFilter] = useState<BankFilter>({ q: '', kind: '', tag: '', page: 0 })
  const [added, setAdded] = useState<Set<number>>(new Set())

  // Search once the teacher stops typing, not on every key.
  useEffect(() => {
    const timer = setTimeout(() => {
      const q = text.trim()
      setFilter((f) => (f.q === q ? f : { ...f, q, page: 0 }))
    }, SEARCH_DELAY_MS)
    return () => clearTimeout(timer)
  }, [text])

  const results = useQuery({
    queryKey: bankKeys.search(filter),
    queryFn: () => questionBankApi.search(filter),
    placeholderData: keepPreviousData,
  })
  const tags = useQuery({ queryKey: bankKeys.tags, queryFn: questionBankApi.tags })

  const add = (item: BankQuestion) => {
    onAdd(item.question)
    setAdded((ids) => new Set(ids).add(item.id))
  }

  return (
    <div className="flex max-h-[calc(100dvh-2rem)] flex-col">
      <div className="space-y-3 border-b border-border p-5">
        <div className="flex items-center justify-between gap-3">
          <h2 id={titleId} className="text-heading">
            Thêm từ ngân hàng câu hỏi
          </h2>
          <button type="button" className={button('ghost', 'sm')} aria-label="Đóng" onClick={onClose}>
            <Icon name="close" className="size-4" />
          </button>
        </div>
        <div className="flex flex-wrap gap-2">
          <label className="relative min-w-48 flex-1">
            <span className="sr-only">Tìm câu hỏi</span>
            <Icon name="search" className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-ink-muted" />
            <input
              type="search"
              maxLength={100}
              placeholder="Tìm, gõ không dấu cũng được: phuong trinh"
              className={`${input} pl-9`}
              value={text}
              onChange={(event) => setText(event.target.value)}
            />
          </label>
          <select
            aria-label="Loại câu"
            className={select}
            value={filter.kind}
            onChange={(event) => setFilter((f) => ({ ...f, kind: event.target.value as QuestionKind | '', page: 0 }))}
          >
            <option value="">Mọi loại câu</option>
            {Object.entries(KIND_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </div>
        {tags.data && tags.data.length > 0 && (
          <div className="flex flex-wrap gap-1.5" role="group" aria-label="Lọc theo tag">
            {tags.data.map(({ tag, questionCount }) => {
              const active = filter.tag === tag
              return (
                <button
                  key={tag}
                  type="button"
                  aria-pressed={active}
                  className={`${badge(active ? 'info' : 'neutral')} cursor-pointer`}
                  onClick={() => setFilter((f) => ({ ...f, tag: active ? '' : tag, page: 0 }))}
                >
                  #{tag} · {questionCount}
                </button>
              )
            })}
          </div>
        )}
      </div>

      <div className="min-h-48 flex-1 space-y-3 overflow-y-auto p-5" aria-busy={results.isFetching}>
        {results.isPending ? (
          <SkeletonList />
        ) : results.isError ? (
          <ErrorState message="Không tải được ngân hàng câu hỏi." onRetry={() => void results.refetch()} />
        ) : results.data.content.length === 0 ? (
          <EmptyState
            icon="search"
            title={filter.q || filter.kind || filter.tag ? 'Không có câu nào khớp' : 'Ngân hàng đang trống'}
            description={
              filter.q || filter.kind || filter.tag
                ? 'Thử từ khoá ngắn hơn hoặc bỏ bớt bộ lọc.'
                : 'Câu hỏi trong các quiz đã lưu của bạn sẽ hiện ở đây.'
            }
          />
        ) : (
          <>
            <p className={muted} aria-live="polite">
              {results.data.totalElements} câu · còn thêm được {room} câu vào quiz này
            </p>
            <ul className="space-y-2">
              {results.data.content.map((item) => (
                <BankItem
                  key={item.id}
                  item={item}
                  added={added.has(item.id)}
                  disabled={room <= 0}
                  onAdd={() => add(item)}
                />
              ))}
            </ul>
            <Pagination
              page={results.data.page}
              totalPages={results.data.totalPages}
              onChange={(page) => setFilter((f) => ({ ...f, page }))}
            />
          </>
        )}
      </div>
    </div>
  )
}

function BankItem({ item, added, disabled, onAdd }: { item: BankQuestion; added: boolean; disabled: boolean; onAdd: () => void }) {
  const { question } = item
  return (
    <li className="flex items-start gap-3 rounded-md border border-border p-3">
      <div className="min-w-0 flex-1 space-y-1.5">
        <p className="break-words text-ink">{question.prompt}</p>
        <div className="flex flex-wrap items-center gap-1.5">
          <span className={badge('info')}>{KIND_LABELS[question.kind]}</span>
          {question.tags.map((tag) => (
            <span key={tag} className={badge()}>
              #{tag}
            </span>
          ))}
          <span className="text-xs text-ink-muted">từ “{item.quizTitle}”</span>
        </div>
      </div>
      <button
        type="button"
        className={button(added ? 'ghost' : 'secondary', 'sm')}
        disabled={disabled}
        aria-label={`Thêm câu “${question.prompt}” vào quiz`}
        onClick={onAdd}
      >
        {added ? <Icon name="check" className="size-4" /> : <Icon name="plus" className="size-4" />}
        {added ? 'Thêm lần nữa' : 'Thêm'}
      </button>
    </li>
  )
}
