import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { useConfirm } from '../components/confirm-context'
import { Field, FormError } from '../components/form'
import { Icon } from '../components/Icon'
import { PageHeader } from '../components/page'
import { EmptyState, QueryState } from '../components/states'
import { button, card, label, muted, panel, textarea } from '../components/ui'
import { MAX_FILE_BYTES } from '../lib/files'
import { ChatPanel } from './ChatPanel'
import { addErrorMessage, DOCUMENT_TYPES, ragApi, ragKeys, type Documents } from './api'

/** Pro: the teacher uploads their own documents (rules, lesson plans…) and asks questions about them. */
export function DocumentsPage() {
  const { user } = useAuth()
  const documents = useQuery({ queryKey: ragKeys.documents, queryFn: ragApi.documents })
  const pro = user?.pro === true

  return (
    <div className="space-y-6">
      <PageHeader
        title="Tài liệu"
        description="Tải lên quy chế, giáo án, đề cương… rồi hỏi trợ lý. Câu trả lời chỉ dựa trên tài liệu của bạn và ghi rõ nguồn."
      />
      <QueryState query={documents} error="Không tải được danh sách tài liệu.">
        {(data) =>
          !data.enabled ? (
            <EmptyState icon="book" title="Trợ lý đang tạm nghỉ" description="Máy chủ chưa bật tính năng hỏi đáp tài liệu." />
          ) : (
            <div className="grid items-start gap-6 lg:grid-cols-[22rem_1fr]">
              <div className="space-y-6">
                {pro ? <AddDocument limits={data} full={data.documents.length >= data.limit} /> : <ProUpsell />}
                <DocumentList data={data} />
              </div>
              <section aria-label="Hỏi đáp tài liệu" className={`${panel} lg:sticky lg:top-24`}>
                <ChatPanel
                  className="h-[min(36rem,calc(100vh-10rem))]"
                  ask={ragApi.askDocuments}
                  disabled={!pro || data.documents.length === 0}
                  placeholder="Hỏi về tài liệu của bạn…"
                  intro={
                    !pro
                      ? 'Hỏi đáp tài liệu dành cho gói Pro.'
                      : data.documents.length === 0
                        ? 'Thêm một tài liệu để bắt đầu hỏi.'
                        : 'Mình chỉ trả lời từ tài liệu của bạn. Bấm "Nguồn" dưới câu trả lời để xem đoạn trích.'
                  }
                />
              </section>
            </div>
          )
        }
      </QueryState>
    </div>
  )
}

function ProUpsell() {
  return (
    <div className={`${card} space-y-3`}>
      <h2 className="flex items-center gap-2 text-heading text-ink">
        <Icon name="star" className="size-5 text-primary" /> Tính năng của gói Pro
      </h2>
      <p className={muted}>Nâng cấp Pro để tải lên tới 20 tài liệu và hỏi đáp trên chính tài liệu của bạn.</p>
      <Link to="/pricing" className={button('primary', 'sm')}>
        Xem gói Pro
      </Link>
    </div>
  )
}

type Source = 'file' | 'text'

function AddDocument({ limits, full }: { limits: Pick<Documents, 'limit' | 'maxChars'>; full: boolean }) {
  const queryClient = useQueryClient()
  const [source, setSource] = useState<Source>('file')
  const [file, setFile] = useState<File | null>(null)
  const [title, setTitle] = useState('')
  const [text, setText] = useState('')
  const [formError, setFormError] = useState<string>()
  // A new key empties the file input after a successful upload.
  const [fileKey, setFileKey] = useState(0)

  const add = useMutation({
    mutationFn: () => (source === 'file' && file ? ragApi.addFile(file, title.trim()) : ragApi.addText(title.trim(), text)),
    onSuccess: () => {
      setFile(null)
      setFileKey((k) => k + 1)
      setTitle('')
      setText('')
      void queryClient.invalidateQueries({ queryKey: ragKeys.documents })
    },
  })

  const submit = (e: FormEvent) => {
    e.preventDefault()
    setFormError(undefined)
    if (source === 'file') {
      if (!file) return setFormError('Chọn một file .txt, .md hoặc .docx.')
      if (file.size > MAX_FILE_BYTES) return setFormError('File tối đa 2 MB.')
    } else {
      if (!title.trim()) return setFormError('Nhập tên tài liệu.')
      if (!text.trim()) return setFormError('Dán nội dung tài liệu.')
      if (text.length > limits.maxChars) {
        return setFormError(`Nội dung tối đa ${limits.maxChars.toLocaleString('vi-VN')} ký tự.`)
      }
    }
    add.mutate()
  }

  return (
    <form className={`${card} space-y-4`} noValidate onSubmit={submit}>
      <h2 className="text-heading text-ink">Thêm tài liệu</h2>
      {full ? (
        <p className={muted}>Bạn đã có {limits.limit} tài liệu, mức tối đa. Xoá bớt để thêm tài liệu mới.</p>
      ) : (
        <>
          <fieldset className="flex gap-4">
            <legend className="sr-only">Nguồn tài liệu</legend>
            {(
              [
                ['file', 'Tải file lên'],
                ['text', 'Dán nội dung'],
              ] as const
            ).map(([value, name]) => (
              <label key={value} className="flex items-center gap-2 text-sm font-semibold text-ink">
                <input
                  type="radio"
                  name="source"
                  value={value}
                  checked={source === value}
                  onChange={() => setSource(value)}
                  className="size-4 accent-primary"
                />
                {name}
              </label>
            ))}
          </fieldset>

          {source === 'file' ? (
            <div className="space-y-1.5">
              <label htmlFor="document-file" className={label}>
                File
              </label>
              <input
                key={fileKey}
                id="document-file"
                type="file"
                accept={DOCUMENT_TYPES}
                onChange={(e) => setFile(e.target.files?.[0] ?? null)}
                className="block w-full text-sm text-ink file:mr-3 file:rounded-sm file:border-0 file:bg-primary-tint file:px-3 file:py-2 file:font-semibold file:text-primary"
              />
              <p className={muted}>.txt, .md hoặc Word (.docx), tối đa 2 MB. Chưa hỗ trợ PDF.</p>
            </div>
          ) : (
            <div className="space-y-1.5">
              <label htmlFor="document-text" className={label}>
                Nội dung
              </label>
              <textarea
                id="document-text"
                rows={8}
                value={text}
                onChange={(e) => setText(e.target.value)}
                className={textarea}
              />
              <p className={muted}>
                {text.length.toLocaleString('vi-VN')} / {limits.maxChars.toLocaleString('vi-VN')} ký tự
              </p>
            </div>
          )}

          <Field
            id="document-title"
            label={source === 'file' ? 'Tên tài liệu (không bắt buộc)' : 'Tên tài liệu'}
            hint={source === 'file' ? 'Để trống thì dùng tên file.' : undefined}
            maxLength={200}
            value={title}
            onChange={(e) => setTitle(e.target.value)}
          />

          <FormError message={formError ?? (add.isError ? addErrorMessage(add.error, limits) : undefined)} />
          <button type="submit" disabled={add.isPending} className={button('primary')}>
            <Icon name="upload" />
            {add.isPending ? 'Đang xử lý…' : 'Thêm tài liệu'}
          </button>
        </>
      )}
    </form>
  )
}

function DocumentList({ data }: { data: Documents }) {
  const queryClient = useQueryClient()
  const confirm = useConfirm()
  const remove = useMutation({
    mutationFn: ragApi.remove,
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ragKeys.documents }),
  })

  const onDelete = async (id: number, title: string) => {
    const ok = await confirm({
      title: `Xoá "${title}"?`,
      message: 'Trợ lý sẽ không trả lời từ tài liệu này nữa.',
      confirmLabel: 'Xoá',
      danger: true,
    })
    if (ok) remove.mutate(id)
  }

  return (
    <section aria-labelledby="documents-heading" className={panel}>
      <h2 id="documents-heading" className="flex items-center justify-between px-5 pt-4 text-heading text-ink">
        Tài liệu của bạn
        <span className={muted}>
          {data.documents.length} / {data.limit}
        </span>
      </h2>
      {data.documents.length === 0 ? (
        <p className={`${muted} px-5 pt-2 pb-5`}>Chưa có tài liệu nào.</p>
      ) : (
        <ul className="divide-y divide-border">
          {data.documents.map((d) => (
            <li key={d.id} className="flex items-center gap-3 px-5 py-3">
              <Icon name="book" className="size-5 shrink-0 text-primary" />
              <div className="min-w-0 flex-1">
                <p className="truncate font-semibold text-ink" title={d.title}>
                  {d.title}
                </p>
                <p className={muted}>
                  {d.charCount.toLocaleString('vi-VN')} ký tự · {new Date(d.createdAt).toLocaleDateString('vi-VN')}
                </p>
              </div>
              <button
                type="button"
                aria-label={`Xoá ${d.title}`}
                disabled={remove.isPending}
                onClick={() => void onDelete(d.id, d.title)}
                className={button('ghostDanger', 'sm')}
              >
                <Icon name="trash" />
              </button>
            </li>
          ))}
        </ul>
      )}
      {remove.isError && <p className="px-5 pb-4 text-sm text-danger">Không xoá được tài liệu, vui lòng thử lại.</p>}
    </section>
  )
}
