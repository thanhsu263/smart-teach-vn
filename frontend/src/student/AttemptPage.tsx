import { useQuery, useQueryClient } from '@tanstack/react-query'
import { type ReactNode, useEffect, useRef, useState } from 'react'
import { Link, Navigate, useParams } from 'react-router'
import { useConfirm } from '../components/confirm-context'
import { FormError, Logo } from '../components/form'
import { Icon } from '../components/Icon'
import { EmptyState, ErrorState, Skeleton } from '../components/states'
import { badge, button, input, muted, panel, textarea } from '../components/ui'
import { problemOf } from '../lib/api'
import type { AnswerValue, AttemptFile, AttemptResult, AttemptView } from '../lib/types'
import { getToken, studentApi, studentKeys } from './api'

const MAX_TEXT_ANSWER = 200
// Same limits as the backend (Grading, AttemptFileService), checked here to fail fast.
const MAX_ESSAY_ANSWER = 5000
const MAX_FILES_PER_QUESTION = 3
const MAX_FILE_BYTES = 10 * 1024 * 1024
const FILE_TYPES = ['image/jpeg', 'image/png', 'image/webp', 'application/pdf']
const TEXT_SAVE_DELAY_MS = 800
const dateFormat = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

type Answers = Record<number, AnswerValue | null>
type SaveStatus = 'saving' | 'saved' | 'error'

export function AttemptPage() {
  const id = Number(useParams().id)
  // Without a token every call would be a 404; send the student back to enter the codes.
  if (!getToken(id)) return <Navigate to="/s" replace />
  return (
    <StudentShell>
      <Attempt id={id} />
    </StudentShell>
  )
}

export function StudentShell({ children }: { children: ReactNode }) {
  return (
    <main className="min-h-screen">
      <div className="mx-auto max-w-2xl space-y-5 px-4 py-5 sm:space-y-6 sm:px-6 sm:py-8">
        <Logo />
        {children}
      </div>
    </main>
  )
}

function Attempt({ id }: { id: number }) {
  const view = useQuery({ queryKey: studentKeys.attempt(id), queryFn: () => studentApi.view(id) })
  const [result, setResult] = useState<AttemptResult | null>(null)

  if (view.isPending) return <SheetSkeleton />
  if (view.isError) {
    if (problemOf(view.error)?.status === 404) {
      return (
        <EmptyState
          icon="assignment"
          title="Phiên làm bài không còn hiệu lực"
          description="Có thể thầy cô đã cấp mã mới cho em. Hãy nhập lại mã bài và mã học sinh."
          action={
            <Link to="/s" className={button('primary', 'sm')}>
              Nhập lại mã
            </Link>
          }
        />
      )
    }
    return <ErrorState message="Không tải được bài, hãy thử lại." onRetry={() => void view.refetch()} />
  }
  if (result || view.data.status !== 'in_progress') return <ResultView id={id} initial={result} />
  return <AnswerSheet view={view.data} onSubmitted={setResult} />
}

function SheetSkeleton() {
  return (
    <div role="status" aria-label="Đang tải" className="space-y-4">
      <div className={`${panel} p-4 sm:p-5 space-y-3`}>
        <Skeleton className="h-7 w-3/4" />
        <Skeleton className="h-4 w-1/2" />
      </div>
      {[0, 1].map((i) => (
        <div key={i} className={`${panel} p-4 sm:p-5 space-y-3`}>
          <Skeleton className="h-5 w-2/3" />
          <Skeleton className="h-12" />
          <Skeleton className="h-12" />
        </div>
      ))}
    </div>
  )
}

/** Milliseconds left, counted on the server clock: the device clock may be wrong or changed on purpose. */
function useTimeLeft(view: AttemptView): number | null {
  const [offset] = useState(() => Date.parse(view.serverTime) - Date.now())
  const timeUpAt = view.timeUpAt ? Date.parse(view.timeUpAt) : null
  const [now, setNow] = useState(() => Date.now() + offset)
  useEffect(() => {
    if (timeUpAt === null) return
    const timer = window.setInterval(() => setNow(Date.now() + offset), 1000)
    return () => clearInterval(timer)
  }, [timeUpAt, offset])
  return timeUpAt === null ? null : Math.max(0, timeUpAt - now)
}

function formatTimeLeft(ms: number): string {
  const seconds = Math.ceil(ms / 1000)
  const minutes = Math.floor(seconds / 60)
  return `${minutes}:${String(seconds % 60).padStart(2, '0')}`
}

const LOCK_MESSAGES = {
  closed: 'Bài tập chưa mở hoặc đã đóng nên không lưu được câu trả lời.',
  time: 'Đã hết giờ làm bài. Bài của em được nộp với các câu đã lưu.',
} as const

function AnswerSheet({ view, onSubmitted }: { view: AttemptView; onSubmitted: (result: AttemptResult) => void }) {
  const queryClient = useQueryClient()
  const confirm = useConfirm()
  const [answers, setAnswers] = useState<Answers>(() => view.answers as Answers)
  const [files, setFiles] = useState<AttemptFile[]>(view.files)
  const [status, setStatus] = useState<Record<number, SaveStatus>>({})
  const [lockReason, setLockReason] = useState<keyof typeof LOCK_MESSAGES | null>(view.open ? null : 'closed')
  const locked = lockReason !== null
  const [submitting, setSubmitting] = useState(false)
  const [submitError, setSubmitError] = useState<string>()
  const timeLeft = useTimeLeft(view)
  const timeUp = timeLeft === 0
  const timeUpRef = useRef(timeUp)

  // Saves of one question run one after another, so an older answer never overwrites a newer one.
  const queues = useRef(new Map<number, Promise<void>>())
  const latestSave = useRef(new Map<number, number>())
  const textTimers = useRef(new Map<number, { timer: number; value: AnswerValue | null }>())

  useEffect(() => {
    const timers = textTimers.current
    return () => timers.forEach(({ timer }) => clearTimeout(timer))
  }, [])

  const persist = (position: number, value: AnswerValue | null) => {
    const saveId = (latestSave.current.get(position) ?? 0) + 1
    latestSave.current.set(position, saveId)
    const isLatest = () => latestSave.current.get(position) === saveId
    setStatus((s) => ({ ...s, [position]: 'saving' }))

    const previous = queues.current.get(position) ?? Promise.resolve()
    const next = previous
      .then(() => studentApi.save(view.attemptId, position, value))
      .then(
        () => {
          if (isLatest()) setStatus((s) => ({ ...s, [position]: 'saved' }))
        },
        (error: unknown) => {
          if (isLatest()) setStatus((s) => ({ ...s, [position]: 'error' }))
          // Closed, past the due date or past the time limit.
          if (problemOf(error)?.status === 409) setLockReason(timeUpRef.current ? 'time' : 'closed')
        },
      )
    queues.current.set(position, next)
  }

  const change = (position: number, value: AnswerValue | null, delay = 0) => {
    setAnswers((a) => ({ ...a, [position]: value }))
    const waiting = textTimers.current.get(position)
    if (waiting) clearTimeout(waiting.timer)
    if (delay === 0) {
      textTimers.current.delete(position)
      persist(position, value)
      return
    }
    const timer = window.setTimeout(() => {
      textTimers.current.delete(position)
      persist(position, value)
    }, delay)
    textTimers.current.set(position, { timer, value })
  }

  // An essay handed in as photos only, without text, is answered too.
  const isAnswered = (position: number) => answers[position] != null || files.some((f) => f.position === position)

  const submit = async () => {
    const unanswered = view.questions.filter((q) => !isAnswered(q.position)).length
    const ok = await confirm({
      title: unanswered > 0 ? `Còn ${unanswered} câu chưa trả lời. Vẫn nộp bài?` : 'Nộp bài?',
      message: 'Sau khi nộp, em không sửa được câu trả lời nữa.',
      confirmLabel: 'Nộp bài',
    })
    if (ok) await sendSubmit()
  }

  const sendSubmit = async () => {
    setSubmitting(true)
    setSubmitError(undefined)
    // Send text answers that are still waiting for the autosave delay, then wait for every save.
    textTimers.current.forEach(({ timer, value }, position) => {
      clearTimeout(timer)
      persist(position, value)
    })
    textTimers.current.clear()
    await Promise.all(queues.current.values())
    try {
      onSubmitted(await studentApi.submit(view.attemptId))
      await queryClient.invalidateQueries({ queryKey: studentKeys.attempt(view.attemptId) })
    } catch (error) {
      const problem = problemOf(error)
      setSubmitError(problem?.status === 409 ? 'Bài tập đã đóng, không nộp được nữa.' : 'Không nộp được, hãy thử lại.')
      if (problem?.status === 409) setLockReason('closed')
    } finally {
      setSubmitting(false)
    }
  }

  // When the countdown reaches 0: stop editing and submit what was saved, without asking. The
  // server refuses later answers anyway; this only spares the student a confusing error.
  const autoSubmitted = useRef(false)
  useEffect(() => {
    timeUpRef.current = timeUp
    if (!timeUp || autoSubmitted.current) return
    autoSubmitted.current = true
    setLockReason('time')
    void sendSubmit()
    // Runs once when time is up; sendSubmit is a new function every render but only reads refs.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [timeUp])

  // Leaving the tab is reported for the teacher to see; it never changes the score.
  useEffect(() => {
    if (locked) return
    const onChange = () => {
      if (document.visibilityState === 'hidden') studentApi.tabLeave(view.attemptId).catch(() => {})
    }
    document.addEventListener('visibilitychange', onChange)
    return () => document.removeEventListener('visibilitychange', onChange)
  }, [locked, view.attemptId])

  const answeredCount = view.questions.filter((q) => isAnswered(q.position)).length

  return (
    <>
      <header className={`${panel} p-4 sm:p-5 space-y-1`}>
        <h1 className="text-2xl font-bold text-ink">{view.assignmentTitle}</h1>
        <p className={muted}>
          {view.studentName}
          {view.dueAt && ` · Hạn nộp ${dateFormat.format(new Date(view.dueAt))}`}
        </p>
        {view.description && <p className="pt-2 whitespace-pre-line text-ink">{view.description}</p>}
        <p className="pt-2 text-sm text-ink-muted">
          {view.timeLimitMinutes && `Thời gian làm bài: ${view.timeLimitMinutes} phút. `}
          Thầy cô sẽ thấy số lần em rời khỏi trang làm bài.
        </p>
      </header>

      {lockReason && <FormError message={LOCK_MESSAGES[lockReason]} />}

      <ol className="space-y-4">
        {/* Questions come in this attempt's own order; the number is the place shown, not the quiz position. */}
        {view.questions.map((q, index) => (
          <li key={q.position} className={`${panel} p-4 sm:p-5 space-y-4`}>
            <div className="flex items-start justify-between gap-3">
              <h2 className="font-semibold text-ink">
                <span className="text-primary">Câu {index + 1}.</span> {q.prompt}
              </h2>
              <SaveBadge status={status[q.position]} />
            </div>
            <QuestionInput
              question={q}
              number={index + 1}
              value={answers[q.position] ?? null}
              disabled={locked}
              onChange={(value, delay) => change(q.position, value, delay)}
            />
            {q.kind === 'essay' && view.fileUploadEnabled && (
              <EssayFiles
                attemptId={view.attemptId}
                position={q.position}
                files={files.filter((f) => f.position === q.position)}
                disabled={locked}
                onAdded={(file) => setFiles((all) => [...all, file])}
                onRemoved={(fileId) => setFiles((all) => all.filter((f) => f.id !== fileId))}
                onLocked={() => setLockReason(timeUpRef.current ? 'time' : 'closed')}
              />
            )}
          </li>
        ))}
      </ol>

      <FormError message={submitError} />
      {/* Stays at the bottom of the screen, so progress and "Nộp bài" are in reach from any question. */}
      <div className="sticky bottom-3 z-[5] flex flex-wrap items-center justify-between gap-3 rounded-md border border-border bg-surface p-4 shadow-raised">
        <p className="text-sm text-ink">
          <strong>
            {answeredCount} / {view.questions.length}
          </strong>{' '}
          câu đã trả lời
          <span className="block text-ink-muted">Câu trả lời được lưu tự động.</span>
        </p>
        {timeLeft !== null && (
          <p
            role="timer"
            aria-label="Thời gian còn lại"
            className={`text-lg font-bold tabular-nums ${timeLeft < 60_000 ? 'text-danger' : 'text-ink'}`}
          >
            Còn {formatTimeLeft(timeLeft)}
          </p>
        )}
        {/* After time-up the button stays usable, so a failed automatic submit can be retried. */}
        <button
          type="button"
          className={button('primary')}
          disabled={lockReason === 'closed' || submitting}
          onClick={() => void (lockReason === 'time' ? sendSubmit() : submit())}
        >
          {submitting ? 'Đang nộp…' : 'Nộp bài'}
        </button>
      </div>
    </>
  )
}

function QuestionInput({
  question: q,
  number,
  value,
  disabled,
  onChange,
}: {
  question: AttemptView['questions'][number]
  number: number
  value: AnswerValue | null
  disabled: boolean
  onChange: (value: AnswerValue | null, delay?: number) => void
}) {
  if (q.kind === 'essay') {
    return (
      <div className="space-y-1">
        <textarea
          aria-label={`Bài làm câu ${number}`}
          placeholder="Viết bài làm của em ở đây"
          rows={8}
          className={textarea}
          maxLength={MAX_ESSAY_ANSWER}
          disabled={disabled}
          value={typeof value === 'string' ? value : ''}
          onChange={(e) => onChange(e.target.value.trim() ? e.target.value : null, TEXT_SAVE_DELAY_MS)}
        />
        <p className="text-right text-xs text-ink-muted">
          {typeof value === 'string' ? value.length : 0} / {MAX_ESSAY_ANSWER} ký tự
        </p>
      </div>
    )
  }

  if (q.kind === 'short_text') {
    return (
      <input
        aria-label={`Trả lời câu ${number}`}
        className={input}
        maxLength={MAX_TEXT_ANSWER}
        disabled={disabled}
        value={typeof value === 'string' ? value : ''}
        // An empty box clears the saved answer (null) instead of saving a blank text.
        onChange={(e) => onChange(e.target.value.trim() ? e.target.value : null, TEXT_SAVE_DELAY_MS)}
      />
    )
  }

  const multi = q.kind === 'multi'
  const chosen = Array.isArray(value) ? value : []
  // Answers hold option ids (the quiz order), not the shuffled place on screen.
  const toggle = (id: number) => {
    const next = chosen.includes(id) ? chosen.filter((i) => i !== id) : [...chosen, id].sort((a, b) => a - b)
    onChange(next.length > 0 ? next : null)
  }

  return (
    <div className="space-y-2">
      {multi && <p className={muted}>Chọn tất cả đáp án đúng.</p>}
      {q.options.map(({ id, label }) => (
        <label
          key={id}
          className="flex min-h-12 cursor-pointer items-center gap-3 rounded-sm border border-border px-4 py-2.5 transition-colors hover:bg-page has-checked:border-primary has-checked:bg-primary-tint has-disabled:cursor-not-allowed has-disabled:opacity-60"
        >
          <input
            type={multi ? 'checkbox' : 'radio'}
            name={`q-${q.position}`}
            className="size-5 shrink-0 accent-primary"
            disabled={disabled}
            checked={multi ? chosen.includes(id) : value === id}
            onChange={() => (multi ? toggle(id) : onChange(id))}
          />
          <span className="text-ink">{label}</span>
        </label>
      ))}
    </div>
  )
}

function EssayFiles({
  attemptId,
  position,
  files,
  disabled,
  onAdded,
  onRemoved,
  onLocked,
}: {
  attemptId: number
  position: number
  files: AttemptFile[]
  disabled: boolean
  onAdded: (file: AttemptFile) => void
  onRemoved: (fileId: number) => void
  onLocked: () => void
}) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string>()
  const inputRef = useRef<HTMLInputElement>(null)

  const failed = (cause: unknown, message: string) => {
    const problem = problemOf(cause)
    if (problem?.status === 409 && problem.detail?.includes('files per question')) {
      setError(`Mỗi câu tối đa ${MAX_FILES_PER_QUESTION} file.`)
    } else if (problem?.status === 409) {
      setError('Bài tập đã đóng hoặc hết giờ, không thay đổi được file nữa.')
      onLocked()
    } else if (problem?.status === 400) {
      setError('File không phải ảnh JPG, PNG, WEBP hoặc PDF thật.')
    } else {
      setError(message)
    }
  }

  const upload = async (file: File) => {
    setError(undefined)
    if (!FILE_TYPES.includes(file.type)) return setError('Chỉ nhận ảnh JPG, PNG, WEBP hoặc file PDF.')
    if (file.size > MAX_FILE_BYTES) return setError('Mỗi file tối đa 10 MB.')
    setBusy(true)
    try {
      onAdded(await studentApi.upload(attemptId, position, file))
    } catch (cause) {
      failed(cause, 'Không tải lên được, hãy thử lại.')
    } finally {
      setBusy(false)
      if (inputRef.current) inputRef.current.value = ''
    }
  }

  const remove = async (fileId: number) => {
    setError(undefined)
    setBusy(true)
    try {
      await studentApi.deleteFile(attemptId, fileId)
      onRemoved(fileId)
    } catch (cause) {
      failed(cause, 'Không xoá được file, hãy thử lại.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="space-y-2">
      {files.length > 0 && (
        <ul className="space-y-1.5">
          {files.map((f) => (
            <li key={f.id} className="flex items-center gap-2 rounded-sm border border-border px-3 py-2 text-sm">
              <Icon name="check" className="size-4 shrink-0 text-success" />
              <span className="min-w-0 flex-1 truncate text-ink">{f.fileName}</span>
              <span className="shrink-0 text-ink-muted">{formatSize(f.sizeBytes)}</span>
              <button
                type="button"
                className={button('ghostDanger', 'sm')}
                aria-label={`Xoá file ${f.fileName}`}
                disabled={disabled || busy}
                onClick={() => void remove(f.id)}
              >
                <Icon name="close" className="size-4" />
              </button>
            </li>
          ))}
        </ul>
      )}
      {files.length < MAX_FILES_PER_QUESTION && (
        <label
          className={`${button('secondary', 'sm')} ${disabled || busy ? 'pointer-events-none opacity-60' : 'cursor-pointer'}`}
        >
          <Icon name="upload" className="size-4" />
          {busy ? 'Đang tải lên…' : 'Đính kèm ảnh / PDF'}
          <input
            ref={inputRef}
            type="file"
            accept={FILE_TYPES.join(',')}
            className="sr-only"
            disabled={disabled || busy}
            onChange={(e) => {
              const file = e.target.files?.[0]
              if (file) void upload(file)
            }}
          />
        </label>
      )}
      <p className="text-xs text-ink-muted">
        Ảnh chụp bài viết tay hoặc file PDF, tối đa {MAX_FILES_PER_QUESTION} file, mỗi file 10 MB.
      </p>
      <FormError message={error} />
    </div>
  )
}

function formatSize(bytes: number) {
  return bytes < 1024 * 1024 ? `${Math.max(1, Math.round(bytes / 1024))} KB` : `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

function SaveBadge({ status }: { status?: SaveStatus }) {
  if (!status) return null
  if (status === 'error') return <span className={badge('danger')}>Chưa lưu được</span>
  return (
    <span className="inline-flex shrink-0 items-center gap-1 text-xs text-ink-muted">
      {status === 'saved' && <Icon name="check" className="size-3.5 text-success" />}
      {status === 'saving' ? 'Đang lưu…' : 'Đã lưu'}
    </span>
  )
}

function ResultView({ id, initial }: { id: number; initial: AttemptResult | null }) {
  const result = useQuery({
    queryKey: studentKeys.result(id),
    queryFn: () => studentApi.result(id),
    initialData: initial ?? undefined,
  })

  if (result.isPending) return <SheetSkeleton />
  if (result.isError) return <ErrorState message="Không tải được kết quả." onRetry={() => void result.refetch()} />
  const r = result.data

  return (
    <>
      <header className={`${panel} p-4 sm:p-5 space-y-1`}>
        <h1 className="text-2xl font-bold text-ink">{r.assignmentTitle}</h1>
        <p className={muted}>
          {r.studentName}
          {r.submittedAt && ` · Đã nộp lúc ${dateFormat.format(new Date(r.submittedAt))}`}
        </p>
        {r.status === 'invalidated' && <p className="text-sm font-semibold text-danger">Bài làm này đã bị huỷ.</p>}
      </header>

      {!r.revealed ? (
        <EmptyState
          icon="check"
          title="Em đã nộp bài"
          description={
            r.status === 'pending_review'
              ? 'Thầy cô đang chấm phần tự luận. Điểm sẽ hiện khi chấm xong, hãy mở lại link này sau.'
              : 'Điểm và đáp án sẽ hiện khi bài tập kết thúc. Hãy mở lại link này sau.'
          }
        />
      ) : (
        <>
          <div className={`${panel} p-4 sm:p-5 text-center`}>
            <p className={muted}>Điểm</p>
            <p className="text-display text-primary">{r.score}</p>
            <p className={muted}>
              Đúng {r.correctCount} / {r.questionTotal} câu
            </p>
          </div>
          <ol className="space-y-3">
            {r.questions.map((q, index) => (
              <li
                key={q.position}
                className={`flex gap-3 rounded-md border bg-surface p-4 text-sm shadow-card ${
                  q.correct ? 'border-success/30' : 'border-danger/30'
                }`}
              >
                <span
                  className={`grid size-7 shrink-0 place-items-center rounded-full ${
                    q.correct ? 'bg-success/10 text-success' : 'bg-danger/10 text-danger'
                  }`}
                >
                  <Icon name={q.correct ? 'check' : 'close'} className="size-4" />
                  <span className="sr-only">{q.correct ? 'Đúng' : 'Sai'}</span>
                </span>
                <div className="min-w-0 space-y-1">
                  <p className="font-semibold text-ink">
                    Câu {index + 1}. {q.prompt}
                  </p>
                  <p className={`whitespace-pre-line ${q.correct ? 'text-success' : 'text-danger'}`}>
                    Em trả lời: {formatAnswer(q)}
                  </p>
                  {!q.correct && q.kind !== 'essay' && <p className="text-ink">Đáp án: {correctAnswer(q)}</p>}
                  {q.feedback && (
                    <p className="whitespace-pre-line text-ink">
                      <span className="font-semibold">Nhận xét:</span> {q.feedback}
                    </p>
                  )}
                </div>
              </li>
            ))}
          </ol>
        </>
      )}
    </>
  )
}

type ResultQuestion = AttemptResult['questions'][number]

function formatAnswer(q: ResultQuestion): string {
  const answer = q.answer
  if (answer === null) return '(bỏ trống)'
  if (typeof answer === 'string') return answer
  const indexes = Array.isArray(answer) ? answer : [answer]
  return indexes.map((i) => q.options[i]?.label).join(', ')
}

function correctAnswer(q: ResultQuestion): string {
  return q.kind === 'short_text'
    ? q.acceptedAnswers.join(' / ')
    : q.options
        .filter((o) => o.correct)
        .map((o) => o.label)
        .join(', ')
}
