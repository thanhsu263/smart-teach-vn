import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { z } from 'zod'
import { DashboardCard } from '../components/DashboardCard'
import { Field, FormError, SubmitButton } from '../components/form'
import { Icon } from '../components/Icon'
import { usePaperPlane } from '../components/paper-plane'
import { PageHeader } from '../components/page'
import { EmptyState, ErrorState, Skeleton, Spinner } from '../components/states'
import { badge, button, card, label, link, muted, panel, textarea } from '../components/ui'
import { problemOf, tooManyRequestsMessage } from '../lib/api'
import { MAX_FILE_BYTES } from '../lib/files'
import type { Generation, QuestionKind, QuizPayload } from '../lib/types'
import { KIND_LABELS } from '../quizzes/schemas'
import { aiApi, aiKeys, isFinished, MAX_COUNT, MAX_TEXT, MIN_TEXT, watchGeneration } from './api'

const KINDS: QuestionKind[] = ['single', 'multi', 'true_false', 'short_text', 'essay']

const schema = z
  .object({
    source: z.enum(['text', 'pdf']),
    text: z.string(),
    count: z.number({ error: 'Nhập số câu' }).int().min(1, 'Ít nhất 1 câu').max(MAX_COUNT, `Tối đa ${MAX_COUNT} câu`),
    kinds: z.array(z.enum(['single', 'multi', 'true_false', 'short_text', 'essay'])).min(1, 'Chọn ít nhất một loại câu'),
  })
  .superRefine((values, ctx) => {
    if (values.source !== 'text') return
    const length = values.text.trim().length
    if (length < MIN_TEXT) ctx.addIssue({ code: 'custom', path: ['text'], message: `Dán ít nhất ${MIN_TEXT} ký tự` })
    if (length > MAX_TEXT) ctx.addIssue({ code: 'custom', path: ['text'], message: `Tối đa ${MAX_TEXT} ký tự` })
  })

type GenerateForm = z.infer<typeof schema>

/** Backend messages a teacher may see on a failed job, in Vietnamese. */
const AI_WRITING = 'AI đang viết câu hỏi…'
const AI_HINT = 'Thường mất dưới một phút. Bạn có thể giữ trang này mở.'

const JOB_ERRORS: Record<string, string> = {
  'None of the AI\'s questions passed the checks': 'Không câu nào AI viết đạt yêu cầu. Thử lại với tài liệu rõ ràng hơn.',
  'The AI service did not answer, please try again later': 'Dịch vụ AI chưa phản hồi, vui lòng thử lại sau.',
  'Interrupted by a server restart, please try again': 'Máy chủ vừa khởi động lại giữa chừng, vui lòng thử lại.',
  'The AI declined to write questions for this material': 'AI từ chối tạo câu hỏi từ tài liệu này.',
  'The answer was too long, ask for fewer questions': 'Câu trả lời của AI quá dài, hãy giảm số câu.',
}

export function AiGeneratePage() {
  const [params] = useSearchParams()
  const jobId = Number(params.get('job')) || undefined
  const quota = useQuery({ queryKey: aiKeys.quota, queryFn: aiApi.quota })

  return (
    <div className="space-y-6">
      <PageHeader
        back={{ to: '/quizzes', label: 'Quiz' }}
        title="Tạo câu hỏi bằng AI"
        description="AI chỉ viết nháp. Bạn xem lại, sửa trong trình soạn quiz rồi mới lưu."
      />
      {quota.isPending ? (
        <Skeleton className="h-64 w-full" />
      ) : quota.isError ? (
        <ErrorState message="Không tải được hạn mức AI." onRetry={() => void quota.refetch()} />
      ) : !quota.data.enabled ? (
        <EmptyState
          icon="alert"
          title="Máy chủ chưa bật tính năng AI"
          description="Quản trị viên cần đặt biến môi trường AI_PROVIDER để dùng tính năng này."
        />
      ) : jobId ? (
        <JobView key={jobId} jobId={jobId} />
      ) : (
        <GenerateFormCard used={quota.data.used} limit={quota.data.limit} />
      )}
    </div>
  )
}

function GenerateFormCard({ used, limit }: { used: number; limit: number }) {
  const [, setParams] = useSearchParams()
  const queryClient = useQueryClient()
  const [file, setFile] = useState<File | null>(null)
  const [fileError, setFileError] = useState<string>()
  const { control, register, handleSubmit, formState } = useForm<GenerateForm>({
    resolver: zodResolver(schema),
    defaultValues: { source: 'text', text: '', count: 10, kinds: ['single', 'multi', 'true_false', 'short_text'] },
  })
  const source = useWatch({ control, name: 'source' })
  const textLength = useWatch({ control, name: 'text' }).trim().length
  const left = Math.max(0, limit - used)

  const start = useMutation({
    mutationFn: (values: GenerateForm) =>
      values.source === 'pdf'
        ? aiApi.fromPdf(file!, values.count, values.kinds)
        : aiApi.fromText(values.text.trim(), values.count, values.kinds),
    onSuccess: (job) => {
      void queryClient.invalidateQueries({ queryKey: aiKeys.quota })
      queryClient.setQueryData(aiKeys.generation(job.id), job)
      setParams({ job: String(job.id) })
    },
  })
  usePaperPlane(start.isPending, AI_WRITING, AI_HINT)

  const submit = handleSubmit((values) => {
    if (values.source === 'pdf') {
      if (!file) return setFileError('Chọn một file PDF')
      if (file.size > MAX_FILE_BYTES) return setFileError('File tối đa 2 MB')
    }
    start.mutate(values)
  })

  const error = (() => {
    if (!start.error) return undefined
    const problem = problemOf(start.error)
    if (problem?.status === 429) {
      return problem.detail?.startsWith('Daily limit')
        ? `Bạn đã dùng hết ${limit} lượt hôm nay, hãy quay lại vào ngày mai.`
        : tooManyRequestsMessage(start.error)
    }
    if (problem?.status === 503) return 'Máy chủ chưa bật tính năng AI.'
    if (problem?.detail === 'The file is not a PDF') return 'File này không phải PDF.'
    return 'Không gửi được yêu cầu, vui lòng thử lại.'
  })()

  return (
    <div className="grid grid-cols-1 gap-6 lg:grid-cols-[minmax(0,1fr)_18rem]">
      <DashboardCard
        title="Yêu cầu tạo câu hỏi"
        actions={<span className={badge(left > 0 ? 'info' : 'warning')}>Còn {left} / {limit} lượt hôm nay</span>}
      >
        <form className="space-y-5" noValidate onSubmit={submit}>
          <fieldset className="space-y-2">
            <legend className={label}>Tài liệu</legend>
            <div className="flex flex-wrap gap-4">
              <label className="flex items-center gap-2">
                <input type="radio" value="text" {...register('source')} /> Dán văn bản
              </label>
              <label className="flex items-center gap-2">
                <input type="radio" value="pdf" {...register('source')} /> Tải file PDF
              </label>
            </div>
          </fieldset>

          {source === 'text' ? (
            <div className="space-y-1.5">
              <label htmlFor="ai-text" className={label}>
                Nội dung bài học
              </label>
              <textarea
                id="ai-text"
                rows={10}
                className={textarea}
                placeholder="Dán nội dung bài học, đề cương hoặc ghi chú…"
                aria-invalid={formState.errors.text ? true : undefined}
                aria-describedby="ai-text-hint"
                {...register('text')}
              />
              <p id="ai-text-hint" className={formState.errors.text ? 'text-sm text-danger' : muted}>
                {formState.errors.text?.message ?? `${textLength.toLocaleString('vi-VN')} / ${MAX_TEXT.toLocaleString('vi-VN')} ký tự`}
              </p>
            </div>
          ) : (
            <div className="space-y-1.5">
              <label htmlFor="ai-file" className={label}>
                File PDF (tối đa 2 MB)
              </label>
              <input
                id="ai-file"
                type="file"
                accept="application/pdf,.pdf"
                className="block text-sm"
                onChange={(event) => {
                  setFile(event.target.files?.[0] ?? null)
                  setFileError(undefined)
                }}
              />
              {fileError && <p className="text-sm text-danger">{fileError}</p>}
            </div>
          )}

          <div className="max-w-40">
            <Field
              id="ai-count"
              label="Số câu"
              type="number"
              min={1}
              max={MAX_COUNT}
              error={formState.errors.count?.message}
              {...register('count', { valueAsNumber: true })}
            />
          </div>

          <fieldset className="space-y-2">
            <legend className={label}>Loại câu</legend>
            <div className="flex flex-wrap gap-x-5 gap-y-2">
              {KINDS.map((kind) => (
                <label key={kind} className="flex items-center gap-2">
                  <input type="checkbox" value={kind} {...register('kinds')} /> {KIND_LABELS[kind]}
                </label>
              ))}
            </div>
            {formState.errors.kinds && <p className="text-sm text-danger">{formState.errors.kinds.message}</p>}
          </fieldset>

          <FormError message={error} />
          <SubmitButton pending={start.isPending}>Tạo nháp câu hỏi</SubmitButton>
        </form>
      </DashboardCard>
      <HowItWorks />
    </div>
  )
}

const STEPS = [
  { title: 'Đưa tài liệu', text: 'Dán nội dung bài học hoặc tải một file PDF.' },
  { title: 'AI viết nháp', text: 'Câu nào sai quy tắc của quiz bị loại ra, kèm lý do.' },
  { title: 'Bạn duyệt', text: 'Chọn câu muốn giữ, sửa trong trình soạn rồi mới lưu.' },
]

function HowItWorks() {
  return (
    <DashboardCard title="Cách hoạt động" className="self-start">
      <ol className="space-y-4">
        {STEPS.map((step, index) => (
          <li key={step.title} className="flex gap-3">
            <span className="grid size-7 shrink-0 place-items-center rounded-full bg-primary-tint text-sm font-semibold text-primary">
              {index + 1}
            </span>
            <span className="min-w-0">
              <span className="block font-semibold text-ink">{step.title}</span>
              <span className={`${muted} block`}>{step.text}</span>
            </span>
          </li>
        ))}
      </ol>
    </DashboardCard>
  )
}

/** Follows the job over SSE; if the stream cannot be opened, polls instead. */
function JobView({ jobId }: { jobId: number }) {
  const queryClient = useQueryClient()
  const [streamFailed, setStreamFailed] = useState(false)
  const job = useQuery({
    queryKey: aiKeys.generation(jobId),
    queryFn: () => aiApi.get(jobId),
    refetchInterval: (query) => (streamFailed && !isFinished(query.state.data) ? 2000 : false),
  })
  const finished = isFinished(job.data)
  const queued = job.data?.status === 'queued'
  usePaperPlane(job.isSuccess && !finished, queued ? 'Đang xếp hàng…' : AI_WRITING, AI_HINT)

  useEffect(() => {
    if (finished || !job.isSuccess) return
    const controller = new AbortController()
    watchGeneration(jobId, (next) => queryClient.setQueryData(aiKeys.generation(jobId), next), controller.signal)
      // The stream can end early (timeout, proxy); one fresh read decides whether to keep polling.
      .then(() => queryClient.invalidateQueries({ queryKey: aiKeys.generation(jobId) }))
      .catch(() => {
        if (!controller.signal.aborted) setStreamFailed(true)
      })
    return () => controller.abort()
  }, [jobId, finished, job.isSuccess, queryClient])

  if (job.isPending) return <Skeleton className="h-64 w-full" />
  if (job.isError) {
    return problemOf(job.error)?.status === 404 ? (
      <EmptyState icon="alert" title="Không tìm thấy lượt tạo này" action={<NewRequestLink />} />
    ) : (
      <ErrorState message="Không tải được kết quả." onRetry={() => void job.refetch()} />
    )
  }

  const data = job.data
  if (data.status === 'failed') {
    return (
      <div className={`${card} max-w-3xl space-y-4`}>
        <FormError message={JOB_ERRORS[data.error ?? ''] ?? 'AI không tạo được câu hỏi, vui lòng thử lại.'} />
        <NewRequestLink />
      </div>
    )
  }
  if (data.status !== 'done') {
    return (
      <div className={`${card} flex max-w-3xl items-center gap-4`}>
        <Spinner />
        <div>
          <p className="font-semibold text-ink">{queued ? 'Đang xếp hàng…' : AI_WRITING}</p>
          <p className={muted}>{AI_HINT}</p>
        </div>
      </div>
    )
  }
  return <DraftReview job={data} />
}

function NewRequestLink() {
  return (
    <Link to="/quizzes/ai" className={button('secondary', 'sm')}>
      Tạo lượt mới
    </Link>
  )
}

function DraftReview({ job }: { job: Generation }) {
  const navigate = useNavigate()
  const [title, setTitle] = useState('')
  const [chosen, setChosen] = useState(() => job.questions.map(() => true))
  const selected = job.questions.filter((_, index) => chosen[index])
  const titleError = title.trim().length > 100 ? 'Tối đa 100 ký tự' : undefined

  const open = () => {
    const draft: QuizPayload = { title: title.trim(), questions: selected }
    navigate('/quizzes/new', { state: { draft } })
  }

  return (
    <div className="max-w-3xl space-y-5">
      <DashboardCard
        title="Lưu thành quiz"
        description="Chưa có gì được lưu. Quiz chỉ được tạo khi bạn bấm Lưu trong trình soạn."
      >
        <div className="space-y-4">
          <Field
            id="ai-title"
            label="Tên quiz"
            placeholder="Ví dụ: Quang hợp – Sinh 11"
            value={title}
            error={titleError}
            onChange={(event) => setTitle(event.target.value)}
          />
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              className={button('primary')}
              disabled={selected.length === 0 || titleError !== undefined}
              onClick={open}
            >
              Mở {selected.length} câu trong trình soạn quiz
            </button>
            <NewRequestLink />
          </div>
        </div>
      </DashboardCard>

      <ol className={`${panel} divide-y divide-border`}>
        {job.questions.map((question, index) => (
          <li key={index} className="space-y-2 p-4 transition-colors duration-150 hover:bg-page md:p-5">
            <label className="flex items-start gap-3">
              <input
                type="checkbox"
                className="mt-1"
                checked={chosen[index]}
                onChange={() => setChosen((current) => current.map((value, i) => (i === index ? !value : value)))}
              />
              <span className="min-w-0 space-y-2">
                <span className="flex flex-wrap items-center gap-2">
                  <span className="font-semibold text-ink">Câu {index + 1}</span>
                  <span className={badge('info')}>{KIND_LABELS[question.kind]}</span>
                </span>
                <span className="block break-words text-ink">{question.prompt}</span>
              </span>
            </label>
            {question.options.length > 0 && (
              <ul className="ml-7 space-y-1 text-sm">
                {question.options.map((option, i) => (
                  <li key={i} className={option.correct ? 'font-semibold text-success' : 'text-ink-muted'}>
                    {option.correct && <Icon name="check" className="mr-1 inline size-4" />}
                    {option.label}
                  </li>
                ))}
              </ul>
            )}
            {question.acceptedAnswers.length > 0 && (
              <p className="ml-7 text-sm text-ink-muted">Đáp án chấp nhận: {question.acceptedAnswers.join(' · ')}</p>
            )}
          </li>
        ))}
      </ol>

      {job.rejected.length > 0 && (
        <details className={`${card} space-y-2`}>
          <summary className={`${link} cursor-pointer`}>
            Đã bỏ {job.rejected.length} câu AI viết sai quy tắc
          </summary>
          <ul className="mt-3 space-y-2 text-sm">
            {job.rejected.map((item) => (
              <li key={item.index}>
                <p className="text-ink">{item.prompt || '(không có nội dung)'}</p>
                <p className="text-ink-muted">{item.reasons.join('; ')}</p>
              </li>
            ))}
          </ul>
        </details>
      )}
    </div>
  )
}
