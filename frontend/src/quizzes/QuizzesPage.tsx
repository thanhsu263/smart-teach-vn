import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { useConfirm } from '../components/confirm-context'
import { FormError } from '../components/form'
import { usePaperPlane } from '../components/paper-plane'
import { Icon } from '../components/Icon'
import { ImportPanel } from '../components/ImportPanel'
import { PageHeader, Pagination } from '../components/page'
import { EmptyState, QueryState } from '../components/states'
import { button, muted, panel } from '../components/ui'
import { problemOf } from '../lib/api'
import type { QuizSummary } from '../lib/types'
import { hostApi } from '../live/api'
import { quizApi, quizKeys } from './api'
import { KIND_LABELS, MAX_QUIZZES } from './schemas'

const dateFormat = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

export function QuizzesPage() {
  const [page, setPage] = useState(0)
  const quizzes = useQuery({
    queryKey: quizKeys.list(page),
    queryFn: () => quizApi.list(page),
    placeholderData: keepPreviousData,
  })

  const [importing, setImporting] = useState(false)
  const newQuiz = (
    <Link to="/quizzes/new" className={button('primary')}>
      <Icon name="plus" />
      Tạo quiz
    </Link>
  )
  const aiLink = (
    <Link to="/quizzes/ai" className={button('secondary')}>
      Tạo bằng AI
    </Link>
  )
  const importButton = (
    <button type="button" className={button('secondary')} onClick={() => setImporting(true)}>
      <Icon name="upload" />
      Nhập từ Excel
    </button>
  )

  return (
    <div className="space-y-6">
      <PageHeader
        title="Quiz"
        description={`Tối đa ${MAX_QUIZZES} quiz, mỗi quiz tối đa 50 câu hỏi.`}
        actions={
          <>
            {aiLink}
            {importButton}
            {newQuiz}
          </>
        }
      />

      {importing && <ImportQuiz onCancel={() => setImporting(false)} />}

      <QueryState
        query={quizzes}
        error="Không tải được danh sách quiz."
        isEmpty={(data) => data.totalElements === 0}
        empty={
          <EmptyState
            icon="quiz"
            title="Chưa có quiz nào"
            description="Soạn bộ câu hỏi một lần, rồi giao làm bài tập cho lớp hoặc chơi trực tiếp bằng mã PIN."
            action={
              <div className="flex flex-wrap justify-center gap-2">
                {aiLink}
                {importButton}
                {newQuiz}
              </div>
            }
          />
        }
      >
        {(data) => (
          <>
            <ul className={`${panel} divide-y divide-border overflow-hidden`}>
              {data.content.map((quiz) => (
                <QuizRow key={quiz.id} quiz={quiz} onCopied={() => setPage(0)} />
              ))}
            </ul>
            <Pagination page={page} totalPages={data.totalPages} onChange={setPage} />
          </>
        )}
      </QueryState>
    </div>
  )
}

function QuizRow({ quiz, onCopied }: { quiz: QuizSummary; onCopied: () => void }) {
  const queryClient = useQueryClient()
  const confirm = useConfirm()
  const refresh = () => queryClient.invalidateQueries({ queryKey: quizKeys.all })

  const duplicate = useMutation({
    mutationFn: () => quizApi.duplicate(quiz.id),
    onSuccess: () => {
      onCopied()
      return refresh()
    },
  })
  const remove = useMutation({ mutationFn: () => quizApi.remove(quiz.id), onSuccess: refresh })
  const navigate = useNavigate()
  const play = useMutation({
    mutationFn: () => hostApi.create(quiz.id),
    onSuccess: (room) => navigate(`/live/${room.pin}`),
  })
  usePaperPlane(play.isPending, 'Đang mở phòng thi…')

  const confirmRemove = async () => {
    const ok = await confirm({
      title: `Xoá quiz "${quiz.title}"?`,
      message: 'Bài tập đã giao vẫn giữ nguyên câu hỏi.',
      confirmLabel: 'Xoá quiz',
      danger: true,
    })
    if (ok) remove.mutate()
  }

  const error = duplicate.error
    ? problemOf(duplicate.error)?.status === 409
      ? `Bạn đã có ${MAX_QUIZZES} quiz, hãy xoá bớt quiz cũ.`
      : 'Không nhân bản được quiz.'
    : remove.error
      ? 'Không xoá được quiz.'
      : play.error
        ? problemOf(play.error)?.detail?.includes('Essay')
          ? 'Quiz có câu tự luận nên không chơi live được, hãy giao thành bài tập.'
          : 'Không mở được phòng chơi, hãy thử lại.'
        : undefined

  return (
    <li className="space-y-3 px-4 py-4 transition-colors duration-150 hover:bg-page md:px-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Link to={`/quizzes/${quiz.id}`} className="group flex min-w-0 flex-1 items-center gap-4 rounded-sm">
          <span className="grid size-11 shrink-0 place-items-center rounded-md bg-primary-tint text-primary">
            <Icon name="quiz" />
          </span>
          <span className="min-w-0">
            <span className="block truncate text-heading text-ink group-hover:text-primary">{quiz.title}</span>
            <span className={`${muted} block`}>
              {quiz.questionCount} câu hỏi · Sửa lần cuối {dateFormat.format(new Date(quiz.updatedAt))}
            </span>
          </span>
        </Link>
        {/* On a phone: "Chơi trực tiếp" on its own row, the other three evenly below it. */}
        <div className="grid w-full grid-cols-3 gap-1 sm:flex sm:w-auto sm:flex-wrap">
          <button
            type="button"
            className={`${button('primary', 'sm')} col-span-3`}
            disabled={play.isPending || quiz.questionCount === 0}
            title="Mở phòng có mã PIN, học sinh vào chơi trên điện thoại"
            onClick={() => play.mutate()}
          >
            <Icon name="play" className="size-4" />
            Chơi trực tiếp
          </button>
          <Link to={`/quizzes/${quiz.id}`} className={button('ghost', 'sm')}>
            Sửa
          </Link>
          <button
            type="button"
            className={button('ghost', 'sm')}
            disabled={duplicate.isPending}
            onClick={() => duplicate.mutate()}
          >
            Nhân bản
          </button>
          <button
            type="button"
            className={button('ghostDanger', 'sm')}
            disabled={remove.isPending}
            onClick={() => void confirmRemove()}
          >
            Xoá
          </button>
        </div>
      </div>
      {error && <FormError message={error} />}
    </li>
  )
}

function ImportQuiz({ onCancel }: { onCancel: () => void }) {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  return (
    <ImportPanel
      title="Nhập quiz từ Excel"
      hint="Dùng đúng file mẫu (.xlsx, tối đa 2 MB, 50 câu). Tên quiz lấy theo tên file, sửa được sau khi nhập."
      accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
      templates={[{ file: 'quiz-template.xlsx', label: 'File mẫu quiz' }]}
      preview={(file) => quizApi.importFile(file, true)}
      renderPreview={(data) => (
        <div>
          <p className="text-sm font-semibold text-ink">
            “{data.title}” · {data.questions.length} câu hỏi
          </p>
          <ol className="mt-1 max-h-60 list-inside list-decimal space-y-0.5 overflow-y-auto text-sm text-ink">
            {data.questions.map((q, i) => (
              <li key={i}>
                <span className="text-ink-muted">[{KIND_LABELS[q.kind]}]</span> {q.prompt}
              </li>
            ))}
          </ol>
        </div>
      )}
      saveLabel={(data) => `Tạo quiz ${data.questions.length} câu`}
      save={(file) => quizApi.importFile(file, false)}
      onSaved={(result) => {
        void queryClient.invalidateQueries({ queryKey: quizKeys.all })
        navigate(`/quizzes/${result.quizId}`)
      }}
      onCancel={onCancel}
    />
  )
}
