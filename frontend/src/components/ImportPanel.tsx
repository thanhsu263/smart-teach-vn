import { useMutation } from '@tanstack/react-query'
import { type ReactNode, useId, useRef, useState } from 'react'
import { problemOf } from '../lib/api'
import { MAX_FILE_BYTES, templateUrl } from '../lib/files'
import { FormError } from './form'
import { Icon } from './Icon'
import { button, card, link, muted } from './ui'

// Column names the teacher sees in the template, for the field names in the row errors.
const FIELD_LABELS: Record<string, string> = {
  name: 'Họ và tên',
  kind: 'Loại',
  prompt: 'Câu hỏi',
  options: 'Đáp án',
  correct: 'Đáp án đúng',
  acceptedAnswers: 'Đáp án',
  timeLimitSeconds: 'Thời gian',
  ignoreDiacritics: 'Bỏ dấu',
}

/**
 * Two-step file import: the file is first sent with dryRun=true to show what would be saved (or
 * every wrong row), and only "save" sends it again for real. The server checks everything again.
 */
export function ImportPanel<P, R>(props: {
  title: string
  hint: ReactNode
  accept: string
  templates: { file: string; label: string }[]
  preview: (file: File) => Promise<P>
  renderPreview: (preview: P) => ReactNode
  saveLabel: (preview: P) => string
  save: (file: File) => Promise<R>
  onSaved: (result: R) => void
  onCancel?: () => void
}) {
  const { title, hint, accept, templates, preview, renderPreview, saveLabel, save, onSaved, onCancel } = props
  const inputId = useId()
  const inputRef = useRef<HTMLInputElement>(null)
  const [file, setFile] = useState<File | null>(null)
  const [tooLarge, setTooLarge] = useState(false)

  const check = useMutation({ mutationFn: preview })
  const commit = useMutation({
    mutationFn: save,
    onSuccess: (result) => {
      reset()
      onSaved(result)
    },
  })

  function reset() {
    setFile(null)
    setTooLarge(false)
    check.reset()
    commit.reset()
    if (inputRef.current) inputRef.current.value = ''
  }

  const choose = (chosen: File | undefined) => {
    reset()
    if (!chosen) return
    setFile(chosen)
    if (chosen.size > MAX_FILE_BYTES) {
      setTooLarge(true)
      return
    }
    check.mutate(chosen)
  }

  const failed = check.error ?? commit.error
  const problem = problemOf(failed)

  return (
    <section className={`${card} space-y-3`} aria-labelledby={`${inputId}-title`}>
      <div className="flex items-start justify-between gap-3">
        <div>
          <h2 id={`${inputId}-title`} className="text-heading text-ink">
            {title}
          </h2>
          <p className={muted}>{hint}</p>
        </div>
        {onCancel && (
          <button type="button" className={button('ghost', 'sm')} onClick={onCancel} aria-label="Đóng">
            <Icon name="close" className="size-4" />
          </button>
        )}
      </div>

      <p className="flex flex-wrap gap-x-4 gap-y-1 text-sm">
        {templates.map((t) => (
          <a key={t.file} href={templateUrl(t.file)} className={`${link} inline-flex items-center gap-1`} download>
            <Icon name="download" className="size-4" />
            {t.label}
          </a>
        ))}
      </p>

      <label htmlFor={inputId} className={`${button('secondary', 'sm')} w-full cursor-pointer`}>
        <Icon name="upload" className="size-4" />
        {file ? 'Chọn file khác' : 'Chọn file'}
      </label>
      <input
        ref={inputRef}
        id={inputId}
        type="file"
        accept={accept}
        className="sr-only"
        onChange={(e) => choose(e.target.files?.[0])}
      />
      {file && <p className="truncate text-sm text-ink">{file.name}</p>}

      {tooLarge && <FormError message="File lớn hơn 2 MB, hãy bỏ bớt các sheet hoặc dòng không cần." />}
      {check.isPending && <p className={muted}>Đang đọc file…</p>}

      {problem?.rowErrors ? (
        <div role="alert" className="space-y-2 rounded-sm border border-danger/30 bg-danger/5 px-3 py-2.5">
          <p className="text-sm font-semibold text-danger">
            File có {problem.rowErrors.length} lỗi, chưa lưu gì. Sửa trong file rồi chọn lại:
          </p>
          <ul className="max-h-60 space-y-1 overflow-y-auto text-sm text-danger">
            {problem.rowErrors.map((e, i) => (
              <li key={i}>
                Dòng {e.row} · {FIELD_LABELS[e.field] ?? e.field}: {e.message}
              </li>
            ))}
          </ul>
        </div>
      ) : (
        failed && (
          <FormError
            message={
              problem?.status === 413
                ? 'File lớn hơn 2 MB.'
                : problem?.status === 400 && problem.detail
                  ? `Không đọc được file: ${problem.detail}`
                  : 'Không gửi được file, vui lòng thử lại.'
            }
          />
        )
      )}

      {check.data !== undefined && file && !commit.error && (
        <div className="space-y-3">
          {renderPreview(check.data)}
          <button
            type="button"
            className={`${button('primary')} w-full`}
            disabled={commit.isPending}
            onClick={() => commit.mutate(file)}
          >
            {commit.isPending ? 'Đang lưu…' : saveLabel(check.data)}
          </button>
        </div>
      )}
    </section>
  )
}
