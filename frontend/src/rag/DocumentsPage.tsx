import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { useConfirm } from '../components/confirm-context'
import { DashboardCard } from '../components/DashboardCard'
import { Field, FormError } from '../components/form'
import { Icon } from '../components/Icon'
import { PageHeader } from '../components/page'
import { EmptyState, QueryState } from '../components/states'
import { badge, button, label, muted, panel, textarea } from '../components/ui'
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
              <section aria-labelledby="documents-chat-title" className={`${panel} lg:sticky lg:top-24`}>
                <div className="flex items-center gap-3 border-b border-border px-5 py-4">
                  <span className="grid size-10 shrink-0 place-items-center rounded-md bg-primary-tint text-primary">
                    <Icon name="chat" className="size-5" />
                  </span>
                  <h2 id="documents-chat-title" className="text-heading text-ink">
                    Hỏi đáp tài liệu
                  </h2>
                </div>
                <ChatPanel
                  className="h-[min(32rem,calc(100vh-15rem))]"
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
    <div className={`${panel} space-y-3 p-5`}>
      <span className="grid size-10 place-items-center rounded-full bg-accent text-brand">
        <Icon name="star" className="size-5" />
      </span>
      <h2 className="text-heading text-ink">Tính năng của gói Pro</h2>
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
    <DashboardCard title="Thêm tài liệu">
      <form className="space-y-4" noValidate onSubmit={submit}>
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
    </DashboardCard>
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
    <DashboardCard
      title="Tài liệu của bạn"
      flush
      actions={
        <span className={badge('neutral')}>
          {data.documents.length} / {data.limit}
        </span>
      }
    >
      {data.documents.length === 0 ? (
        <p className={`${muted} px-5 pb-5`}>Chưa có tài liệu nào.</p>
      ) : (
        <ul className="divide-y divide-border border-t border-border">
          {data.documents.map((d) => (
            <li key={d.id} className="flex items-center gap-3 px-5 py-3 transition-colors duration-150 hover:bg-page">
              <span className="grid size-9 shrink-0 place-items-center rounded-md bg-primary-tint text-primary">
                <Icon name="book" className="size-5" />
              </span>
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
    </DashboardCard>
  )
}
