import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useId, useState, type FormEvent } from 'react'
import { useConfirm } from '../components/confirm-context'
import { DashboardCard } from '../components/DashboardCard'
import { ConflictError, FormError, Switch } from '../components/form'
import { Icon } from '../components/Icon'
import { QueryState, SkeletonList } from '../components/states'
import { badge, button, input, label, muted, select } from '../components/ui'
import { isModifiedElsewhere, problemOf } from '../lib/api'
import { accessLabels, type ToolAccess } from '../tools/api'
import { pickableToolIcons, toolIcon } from '../tools/icons'
import { adminApi, adminKeys, type AdminTool, type CreateToolInput } from './api'

const kindLabels = { built_in: 'Có sẵn', link: 'Link', embed: 'Nhúng' } as const
const accessOptions: ToolAccess[] = ['public', 'account', 'pro']

function errorMessage(error: unknown) {
  const problem = problemOf(error)
  if (problem?.status === 409) return 'Đã có tiện ích dùng mã này.'
  const fieldError = Object.values(problem?.errors ?? {})[0]
  return fieldError ?? problem?.detail ?? 'Không lưu được, hãy thử lại.'
}

/** List, order, access and on/off for every tool on /tools, plus a form to add a link or an embed. */
export function ToolsCard() {
  const queryClient = useQueryClient()
  const tools = useQuery({ queryKey: adminKeys.tools, queryFn: adminApi.tools })

  // The public list (any user) changes with every save here.
  const saved = (data: AdminTool[]) => {
    queryClient.setQueryData(adminKeys.tools, data)
    void queryClient.invalidateQueries({ queryKey: ['tools'] })
  }
  const replaceOne = (tool: AdminTool) =>
    saved((tools.data ?? []).map((t) => (t.id === tool.id ? tool : t)))

  const update = useMutation({ mutationFn: adminApi.updateTool, onSuccess: replaceOne })
  const reorder = useMutation({ mutationFn: adminApi.reorderTools, onSuccess: saved })
  const remove = useMutation({
    mutationFn: adminApi.deleteTool,
    onSuccess: (_, id) => saved((tools.data ?? []).filter((t) => t.id !== id)),
  })
  const failed = update.error ?? reorder.error ?? remove.error
  const busy = update.isPending || reorder.isPending || remove.isPending

  const move = (list: AdminTool[], index: number, by: -1 | 1) => {
    const ids = list.map((t) => t.id)
    ;[ids[index], ids[index + by]] = [ids[index + by], ids[index]]
    reorder.mutate(ids)
  }

  const reload = () => {
    update.reset()
    reorder.reset()
    remove.reset()
    void tools.refetch()
  }

  return (
    <DashboardCard
      title="Tiện ích lớp học"
      description="Thứ tự, quyền dùng và bật/tắt các tiện ích ở trang /tools. Tiện ích có sẵn chỉ tắt được, không xoá."
      flush
    >
      {failed && (
        <div className="px-5 pb-4">
          {isModifiedElsewhere(failed) ? (
            <ConflictError
              message="Tiện ích vừa được sửa ở nơi khác."
              onReload={reload}
              reloading={tools.isFetching}
            />
          ) : (
            <FormError message={errorMessage(failed)} />
          )}
        </div>
      )}

      <QueryState
        query={tools}
        error="Không tải được danh sách tiện ích."
        loading={
          <div className="px-5 pb-5">
            <SkeletonList rows={4} />
          </div>
        }
      >
        {(list) => (
          <ul className="divide-y divide-border border-t border-border">
            {list.map((tool, i) => (
              <ToolRow
                key={tool.id}
                tool={tool}
                busy={busy}
                first={i === 0}
                last={i === list.length - 1}
                onMove={(by) => move(list, i, by)}
                onSave={(changes) => update.mutate({ ...toInput(tool), ...changes, id: tool.id })}
                onDelete={() => remove.mutate(tool.id)}
              />
            ))}
          </ul>
        )}
      </QueryState>

      <div className="border-t border-border p-5">
        <AddToolForm onAdded={(tool) => saved([...(tools.data ?? []), tool])} />
      </div>
    </DashboardCard>
  )
}

function toInput(tool: AdminTool) {
  const { name, description, icon, url, access, enabled, version } = tool
  return { name, description, icon, url, access, enabled, version }
}

function ToolRow({
  tool,
  busy,
  first,
  last,
  onMove,
  onSave,
  onDelete,
}: {
  tool: AdminTool
  busy: boolean
  first: boolean
  last: boolean
  onMove: (by: -1 | 1) => void
  onSave: (changes: Partial<ReturnType<typeof toInput>>) => void
  onDelete: () => void
}) {
  const confirm = useConfirm()
  const [editing, setEditing] = useState(false)
  const builtIn = tool.kind === 'built_in'

  const confirmDelete = async () => {
    const ok = await confirm({
      title: `Xoá tiện ích "${tool.name}"?`,
      message: 'Tiện ích biến mất khỏi trang /tools. Có thể thêm lại sau.',
      confirmLabel: 'Xoá',
      danger: true,
    })
    if (ok) onDelete()
  }

  const submitEdit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    const data = new FormData(e.currentTarget)
    onSave({
      name: String(data.get('name')),
      description: String(data.get('description')),
      icon: String(data.get('icon')),
      ...(builtIn ? {} : { url: String(data.get('url')) }),
    })
    setEditing(false)
  }

  return (
    <li className="space-y-3 px-5 py-4 transition-colors duration-150 hover:bg-page">
      <div className="flex flex-wrap items-center gap-3">
        <div className="flex flex-col">
          <button
            type="button"
            onClick={() => onMove(-1)}
            disabled={first || busy}
            aria-label={`Đưa ${tool.name} lên`}
            className="grid size-6 place-items-center rounded-sm text-ink-muted hover:bg-primary-tint disabled:opacity-30"
          >
            <Icon name="up" className="size-4" />
          </button>
          <button
            type="button"
            onClick={() => onMove(1)}
            disabled={last || busy}
            aria-label={`Đưa ${tool.name} xuống`}
            className="grid size-6 place-items-center rounded-sm text-ink-muted hover:bg-primary-tint disabled:opacity-30"
          >
            <Icon name="down" className="size-4" />
          </button>
        </div>
        <span aria-hidden="true" className="grid size-10 shrink-0 place-items-center rounded-md bg-primary-tint text-primary">
          <Icon name={toolIcon(tool.icon)} />
        </span>
        {/* min-w-40: on phones the controls drop to the next line instead of squeezing the name. */}
        <div className="min-w-40 flex-1">
          <p className="font-semibold text-ink">
            {tool.name} <span className={badge(builtIn ? 'neutral' : 'info')}>{kindLabels[tool.kind]}</span>
          </p>
          <p className="truncate text-sm text-ink-muted">{tool.url ?? `/tools/${tool.slug}`}</p>
        </div>
        <select
          aria-label={`Ai được dùng ${tool.name}`}
          value={tool.access}
          disabled={busy}
          onChange={(e) => onSave({ access: e.target.value as ToolAccess })}
          className={`${select} h-10 text-sm md:h-10`}
        >
          {accessOptions.map((access) => (
            <option key={access} value={access}>
              {accessLabels[access]}
            </option>
          ))}
        </select>
        <Switch
          checked={tool.enabled}
          label={`Hiện ${tool.name} trên trang tiện ích`}
          disabled={busy}
          onChange={(enabled) => onSave({ enabled })}
        />
        <button type="button" onClick={() => setEditing(!editing)} className={button('ghost', 'sm')}>
          {editing ? 'Đóng' : 'Sửa'}
        </button>
        {!builtIn && (
          <button
            type="button"
            onClick={() => void confirmDelete()}
            disabled={busy}
            aria-label={`Xoá ${tool.name}`}
            className={button('ghostDanger', 'sm')}
          >
            <Icon name="trash" className="size-4" />
          </button>
        )}
      </div>

      {editing && (
        <form onSubmit={submitEdit} className="grid gap-3 rounded-md border border-border bg-surface p-4 sm:grid-cols-2">
          <TextField name="name" label="Tên" defaultValue={tool.name} maxLength={60} required />
          <IconField defaultValue={tool.icon} />
          <TextField name="description" label="Mô tả" defaultValue={tool.description ?? ''} maxLength={200} />
          {!builtIn && <TextField name="url" label="Địa chỉ (https)" defaultValue={tool.url ?? ''} maxLength={500} required />}
          <div className="sm:col-span-2">
            <button type="submit" disabled={busy} className={button('primary', 'sm')}>
              Lưu
            </button>
          </div>
        </form>
      )}
    </li>
  )
}

function AddToolForm({ onAdded }: { onAdded: (tool: AdminTool) => void }) {
  const [open, setOpen] = useState(false)
  const create = useMutation({ mutationFn: adminApi.createTool })

  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault()
    const form = e.currentTarget
    const data = Object.fromEntries(new FormData(form)) as unknown as CreateToolInput
    create.mutate(data, {
      onSuccess: (tool) => {
        onAdded(tool)
        form.reset()
        setOpen(false)
      },
    })
  }

  if (!open) {
    return (
      <button type="button" onClick={() => setOpen(true)} className={button('secondary')}>
        <Icon name="plus" />
        Thêm tiện ích
      </button>
    )
  }

  return (
    <form onSubmit={submit} className="grid gap-3 sm:grid-cols-2">
      <h3 className="font-semibold text-ink sm:col-span-2">Thêm link hoặc trang nhúng</h3>
      <FormError message={create.error ? errorMessage(create.error) : undefined} />
      <div className="space-y-1.5">
        <label htmlFor="tool-kind" className={label}>
          Loại
        </label>
        <select id="tool-kind" name="kind" defaultValue="link" className={`${select} w-full`}>
          <option value="link">Link (mở tab mới, mọi trang https)</option>
          <option value="embed">Nhúng (hiện trong trang, chỉ trang được phép)</option>
        </select>
      </div>
      <TextField
        name="slug"
        label="Mã (chữ thường, số, gạch ngang)"
        pattern="[a-z0-9]+(-[a-z0-9]+)*"
        maxLength={40}
        placeholder="padlet"
        required
      />
      <TextField name="name" label="Tên" maxLength={60} required />
      <IconField defaultValue="link" />
      <TextField name="description" label="Mô tả" maxLength={200} />
      <TextField name="url" label="Địa chỉ (https)" type="url" maxLength={500} placeholder="https://" required />
      <div className="space-y-1.5">
        <label htmlFor="tool-access" className={label}>
          Ai được dùng
        </label>
        <select id="tool-access" name="access" defaultValue="public" className={`${select} w-full`}>
          {accessOptions.map((access) => (
            <option key={access} value={access}>
              {accessLabels[access]}
            </option>
          ))}
        </select>
      </div>
      <div className="flex gap-2 sm:col-span-2">
        <button type="submit" disabled={create.isPending} className={button()}>
          {create.isPending ? 'Đang thêm…' : 'Thêm'}
        </button>
        <button type="button" onClick={() => setOpen(false)} className={button('ghost')}>
          Huỷ
        </button>
      </div>
    </form>
  )
}

function TextField({ name, label: text, ...props }: { name: string; label: string } & React.ComponentProps<'input'>) {
  const id = useId()
  return (
    <div className="space-y-1.5">
      <label htmlFor={id} className={label}>
        {text}
      </label>
      <input id={id} name={name} className={input} {...props} />
    </div>
  )
}

function IconField({ defaultValue }: { defaultValue: string }) {
  const id = useId()
  return (
    <div className="space-y-1.5">
      <label htmlFor={id} className={label}>
        Biểu tượng
      </label>
      <select id={id} name="icon" defaultValue={defaultValue} className={`${select} w-full`}>
        {pickableToolIcons.map((icon) => (
          <option key={icon} value={icon}>
            {icon}
          </option>
        ))}
      </select>
    </div>
  )
}

/** The switch for teachers' own tools. Only the setting for now; what teachers can add comes later. */
export function UserToolsCard() {
  const queryClient = useQueryClient()
  const settings = useQuery({ queryKey: adminKeys.settings, queryFn: adminApi.settings })
  const toggle = useMutation({
    mutationFn: adminApi.setSettings,
    onSuccess: (data) => {
      queryClient.setQueryData(adminKeys.settings, data)
      void queryClient.invalidateQueries({ queryKey: ['tools'] })
    },
  })

  return (
    <QueryState query={settings} error="Không tải được cài đặt." loading={<SkeletonList rows={1} />}>
      {(data) => (
        <DashboardCard
          title="Cho người dùng thêm tiện ích"
          description="Bật để giáo viên tự thêm link tiện ích của mình."
          actions={
            <Switch
              checked={data.userToolsEnabled}
              label="Cho người dùng thêm tiện ích"
              disabled={toggle.isPending}
              onChange={(userToolsEnabled) => toggle.mutate({ userToolsEnabled })}
            />
          }
        >
          <div className="space-y-3 text-sm">
            {toggle.isError && <FormError message="Không đổi được cài đặt. Thử lại." />}
            <p className="flex items-center gap-3">
              <span className="text-ink-muted">Trạng thái</span>
              <span className={badge(data.userToolsEnabled ? 'success' : 'neutral')}>
                {data.userToolsEnabled ? 'Đang bật' : 'Đang tắt'}
              </span>
            </p>
            <p className={muted}>Hiện mới có công tắc; phần giáo viên tự thêm sẽ làm sau.</p>
          </div>
        </DashboardCard>
      )}
    </QueryState>
  )
}
