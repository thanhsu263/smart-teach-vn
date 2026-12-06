import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { FormError } from '../components/form'
import { Icon, type IconName } from '../components/Icon'
import { PageHeader } from '../components/page'
import { EmptyState, QueryState, Skeleton } from '../components/states'
import { badge, button, link, muted, panel, textarea } from '../components/ui'
import { problemOf } from '../lib/api'
import type { AttemptReview } from '../lib/types'
import { assignmentApi, assignmentKeys } from './api'

const MAX_FEEDBACK = 1000
const dateFormat = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

type ReviewQuestion = AttemptReview['questions'][number]

/** One handed-in attempt: the teacher reads every answer and marks the essays. */
export function AttemptReviewPage() {
  const params = useParams()
  const id = Number(params.id)
  const attemptId = Number(params.attemptId)
  const review = useQuery({
    queryKey: assignmentKeys.review(id, attemptId),
    queryFn: () => assignmentApi.review(id, attemptId),
  })

  if (review.isError && problemOf(review.error)?.status === 404) {
    return (
      <EmptyState
        icon="assignment"
        title="Không tìm thấy bài làm này"
        description="Bài làm có thể đã bị xoá, hoặc học sinh chưa nộp."
        action={
          <Link to={`/assignments/${id}`} className={button('secondary', 'sm')}>
            Về bài tập
          </Link>
        }
      />
    )
  }

  return (
    <QueryState
      query={review}
      error="Không tải được bài làm."
      loading={
        <div role="status" aria-label="Đang tải" className="space-y-4">
          <Skeleton className="h-9 w-64" />
          <Skeleton className="h-40" />
          <Skeleton className="h-40" />
        </div>
      }
    >
      {(data) => <Review data={data} assignmentId={id} />}
    </QueryState>
  )
}

function Review({ data, assignmentId }: { data: AttemptReview; assignmentId: number }) {
  const essays = data.questions.filter((q) => q.kind === 'essay')
  const ungraded = essays.filter((q) => q.correct === null).length

  return (
    <div className="space-y-6">
      <PageHeader
        back={{ to: `/assignments/${assignmentId}`, label: 'Bài tập' }}
        title={data.studentName}
        description={
          <span className="flex flex-wrap items-center gap-x-2 gap-y-1">
            {data.status === 'pending_review' ? (
              <span className={badge('warning')}>Chờ chấm · còn {ungraded} câu tự luận</span>
            ) : (
              <span className={badge('success')}>Đã chấm</span>
            )}
            {data.submittedAt && <span>Nộp lúc {dateFormat.format(new Date(data.submittedAt))}</span>}
            {data.tabLeaves > 0 && <span>· Rời tab {data.tabLeaves} lần</span>}
          </span>
        }
        actions={
          data.score !== null && (
            <p className="text-right">
              <span className="text-display text-primary">{data.score}</span>
              <span className={`${muted} block`}>
                Đúng {data.correctCount} / {data.questionTotal} câu
              </span>
            </p>
          )
        }
      />

      <ol className={`${panel} divide-y divide-border`}>
        {data.questions.map((q, index) => (
          <li key={q.position} className="flex gap-4 p-4 md:p-5">
            <StatusTile correct={q.correct} />
            <div className="min-w-0 flex-1 space-y-3">
              <h2 className="font-semibold text-ink">
                <span className="text-primary">Câu {index + 1}.</span> {q.prompt}
              </h2>
              {q.kind === 'essay' ? (
                <EssayReview question={q} assignmentId={assignmentId} attemptId={data.attemptId} />
              ) : (
                <AutoGraded question={q} />
              )}
            </div>
          </li>
        ))}
      </ol>
    </div>
  )
}

const statusTiles: Record<'true' | 'false' | 'null', { icon: IconName; tone: string }> = {
  true: { icon: 'check', tone: 'bg-success/10 text-success' },
  false: { icon: 'close', tone: 'bg-danger/10 text-danger' },
  null: { icon: 'timer', tone: 'bg-warning/10 text-warning' },
}

/** Lets the teacher scan the column for wrong and ungraded answers; the text below says the same in words. */
function StatusTile({ correct }: { correct: boolean | null }) {
  const tile = statusTiles[String(correct) as 'true' | 'false' | 'null']
  return (
    <span aria-hidden="true" className={`grid size-9 shrink-0 place-items-center rounded-md ${tile.tone}`}>
      <Icon name={tile.icon} className="size-5" />
    </span>
  )
}

function AutoGraded({ question: q }: { question: ReviewQuestion }) {
  return (
    <div className="space-y-1 text-sm">
      <p className={q.correct ? 'text-success' : 'text-danger'}>
        <Icon name={q.correct ? 'check' : 'close'} className="mr-1 inline size-4" />
        Học sinh trả lời: {formatAnswer(q)}
      </p>
      {!q.correct && <p className="text-ink">Đáp án: {correctAnswer(q)}</p>}
    </div>
  )
}

function EssayReview({
  question: q,
  assignmentId,
  attemptId,
}: {
  question: ReviewQuestion
  assignmentId: number
  attemptId: number
}) {
  const queryClient = useQueryClient()
  const [feedback, setFeedback] = useState(q.feedback ?? '')
  const answered = q.answer !== null
  const text = typeof q.answer === 'string' ? q.answer : ''

  const grade = useMutation({
    mutationFn: (correct: boolean) => assignmentApi.grade(assignmentId, attemptId, q.position, correct, feedback),
    onSuccess: (updated) => {
      queryClient.setQueryData(assignmentKeys.review(assignmentId, attemptId), updated)
      // The score and the "chờ chấm" count on the assignment page change with every mark.
      void queryClient.invalidateQueries({ queryKey: assignmentKeys.analytics(assignmentId) })
      void queryClient.invalidateQueries({ queryKey: assignmentKeys.questionStats(assignmentId) })
    },
  })

  if (!answered) {
    return <p className={muted}>Học sinh bỏ trống câu này (tính là sai).</p>
  }

  return (
    <div className="space-y-3">
      {text ? (
        <p className="rounded-sm border border-border bg-page p-3 whitespace-pre-line text-ink">{text}</p>
      ) : (
        <p className={muted}>Không có phần viết, chỉ có file đính kèm.</p>
      )}

      {q.files.length > 0 && (
        <ul className="space-y-1.5">
          {q.files.map((f) => (
            <li key={f.id} className="flex items-center gap-2 text-sm">
              <Icon name="download" className="size-4 shrink-0 text-ink-muted" />
              {/* Signed links expire after 15 minutes; reloading the page signs new ones. */}
              {f.downloadUrl ? (
                <a href={f.downloadUrl} target="_blank" rel="noreferrer" className={link}>
                  {f.fileName}
                </a>
              ) : (
                <span className="text-ink">{f.fileName}</span>
              )}
              <span className="text-ink-muted">· {Math.max(1, Math.round(f.sizeBytes / 1024))} KB</span>
            </li>
          ))}
        </ul>
      )}

      <textarea
        aria-label="Nhận xét"
        placeholder="Nhận xét cho học sinh (không bắt buộc)"
        rows={2}
        maxLength={MAX_FEEDBACK}
        className={textarea}
        value={feedback}
        onChange={(e) => setFeedback(e.target.value)}
      />
      <div className="flex flex-wrap items-center gap-2">
        <button
          type="button"
          className={button(q.correct === true ? 'primary' : 'secondary', 'sm')}
          aria-pressed={q.correct === true}
          disabled={grade.isPending}
          onClick={() => grade.mutate(true)}
        >
          <Icon name="check" className="size-4" />
          Đạt
        </button>
        <button
          type="button"
          className={button(q.correct === false ? 'danger' : 'secondary', 'sm')}
          aria-pressed={q.correct === false}
          disabled={grade.isPending}
          onClick={() => grade.mutate(false)}
        >
          <Icon name="close" className="size-4" />
          Không đạt
        </button>
        <span className={muted}>
          {q.correct === null ? 'Chưa chấm' : 'Bấm lại để đổi kết quả hoặc lưu nhận xét mới.'}
        </span>
      </div>
      <FormError message={grade.isError ? 'Không lưu được, hãy thử lại.' : undefined} />
    </div>
  )
}

function formatAnswer(q: ReviewQuestion): string {
  const answer = q.answer
  if (answer === null) return '(bỏ trống)'
  if (typeof answer === 'string') return answer
  const indexes = Array.isArray(answer) ? answer : [answer]
  return indexes.map((i) => q.options[i]?.label).join(', ')
}

function correctAnswer(q: ReviewQuestion): string {
  return q.kind === 'short_text'
    ? q.acceptedAnswers.join(' / ')
    : q.options
        .filter((o) => o.correct)
        .map((o) => o.label)
        .join(', ')
}
