import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { lazy, Suspense, useState, type ComponentType, type LazyExoticComponent } from 'react'
import { Link, useParams } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { useConfirm } from '../components/confirm-context'
import { FormError } from '../components/form'
import { Icon } from '../components/Icon'
import { PageHeader } from '../components/page'
import { EmptyState, Spinner } from '../components/states'
import { button, card, link, muted } from '../components/ui'
import { problemOf } from '../lib/api'
import { accessLabels, builtInFallback, toolKeys, toolsApi, type Tool, type ToolData } from './api'

// Each built-in tool is its own chunk: opening the timer does not download the QR library.
const builtIns: Record<string, LazyExoticComponent<ComponentType>> = {
  spinner: lazy(() => import('./builtins/SpinnerTool')),
  groups: lazy(() => import('./builtins/GroupsTool')),
  timer: lazy(() => import('./builtins/TimerTool')),
  noise: lazy(() => import('./builtins/NoiseTool')),
  seating: lazy(() => import('./builtins/SeatingTool')),
  random: lazy(() => import('./builtins/RandomTool')),
  qr: lazy(() => import('./builtins/QrTool')),
}

// Built-in tools keep their state in localStorage under "smartteach.tools.<slug>.*"; the list of names
// is shared by these three. Saving to the account copies exactly those keys.
const STORAGE_PREFIX = 'smartteach.tools.'
const usesNames = new Set(['spinner', 'groups', 'seating'])
const belongsTo = (slug: string, key: string) =>
  key.startsWith(`${slug}.`) || (key === 'names' && usesNames.has(slug))

function collect(slug: string) {
  const data: Record<string, unknown> = {}
  for (let i = 0; i < localStorage.length; i++) {
    const full = localStorage.key(i)
    if (!full?.startsWith(STORAGE_PREFIX)) continue
    const key = full.slice(STORAGE_PREFIX.length)
    if (!belongsTo(slug, key)) continue
    try {
      data[key] = JSON.parse(localStorage.getItem(full) ?? 'null')
    } catch {
      // A value written by hand or by an old version: leave it out rather than fail the save.
    }
  }
  return data
}

function restore(slug: string, data: Record<string, unknown>) {
  for (const [key, value] of Object.entries(data)) {
    if (belongsTo(slug, key)) localStorage.setItem(STORAGE_PREFIX + key, JSON.stringify(value))
  }
}

export function ToolPage() {
  const { slug = '' } = useParams()
  const { user } = useAuth()
  const query = useQuery({ queryKey: toolKeys.catalog(user?.id), queryFn: toolsApi.catalog })
  const tool: Tool | undefined = (query.data?.tools ?? builtInFallback).find((t) => t.slug === slug)
  const back = { to: '/tools', label: 'Tất cả tiện ích' }

  if (!tool) {
    if (query.isPending) {
      return (
        <div role="status" className="grid place-items-center py-16">
          <Spinner />
        </div>
      )
    }
    return (
      <div className="space-y-6">
        <PageHeader title="Không tìm thấy tiện ích" back={back} />
        <EmptyState icon="tools" title="Tiện ích này không có hoặc đã bị tắt" />
      </div>
    )
  }

  return (
    <div className="space-y-6">
      <PageHeader title={tool.name} description={tool.description} back={back} />
      {tool.locked ? <Locked tool={tool} signedIn={!!user} /> : <ToolBody tool={tool} />}
    </div>
  )
}

function ToolBody({ tool }: { tool: Tool }) {
  // Tools read localStorage only when they mount, so a new key remounts one after restoring a save.
  const [revision, setRevision] = useState(0)

  if (tool.kind === 'built_in') {
    const Component = builtIns[tool.slug]
    if (!Component) return <EmptyState icon="tools" title="Bản này chưa có tiện ích này" />
    return (
      <div className="space-y-4">
        <SavedBar slug={tool.slug} onRestored={() => setRevision((r) => r + 1)} />
        <Suspense
          fallback={
            <div role="status" className="grid place-items-center py-16">
              <Spinner />
            </div>
          }
        >
          <Component key={revision} />
        </Suspense>
      </div>
    )
  }

  if (tool.kind === 'embed' && tool.url) {
    return (
      <iframe
        src={tool.url}
        title={tool.name}
        // The host is on the server's allowlist; the sandbox still keeps the page from navigating this tab.
        sandbox="allow-scripts allow-same-origin allow-popups allow-forms allow-presentation"
        allow="fullscreen"
        referrerPolicy="no-referrer"
        className="h-[75vh] w-full rounded-md border border-border bg-surface"
      />
    )
  }

  // A link tool reached by URL instead of from the list.
  return (
    <div className={card}>
      <a href={tool.url ?? '#'} target="_blank" rel="noopener noreferrer" className={button()}>
        <Icon name="link" />
        Mở {tool.name}
      </a>
    </div>
  )
}

/** Pro: keep a tool's names and settings in the account, to open them on another computer. */
function SavedBar({ slug, onRestored }: { slug: string; onRestored: () => void }) {
  const { user } = useAuth()
  if (!user) return null
  if (!user.pro) {
    return (
      <p className={muted}>
        Danh sách và cài đặt đang lưu trên máy này.{' '}
        <Link to="/pricing" className={link}>
          Gói Pro
        </Link>{' '}
        lưu chúng vào tài khoản để mở ở máy khác.
      </p>
    )
  }
  return <ProSavedBar slug={slug} onRestored={onRestored} />
}

function ProSavedBar({ slug, onRestored }: { slug: string; onRestored: () => void }) {
  const queryClient = useQueryClient()
  const confirm = useConfirm()
  const key = ['tools', 'data', slug]
  const saved = useQuery({ queryKey: key, queryFn: () => toolsApi.loadData(slug) })
  const save = useMutation({
    mutationFn: toolsApi.saveData,
    onSuccess: (data) => queryClient.setQueryData<ToolData>(key, data),
    // Fetch the newer save, so "Mở bản đã lưu" opens that one.
    onError: () => void queryClient.invalidateQueries({ queryKey: key }),
  })
  // Another computer saved after this page loaded: offer to overwrite that save on purpose.
  const status = problemOf(save.error)?.status
  const conflict = status === 409

  const open = async () => {
    const data = saved.data?.data
    if (!data) return
    const ok = await confirm({
      title: 'Mở bản đã lưu?',
      message: 'Danh sách và cài đặt đang có trên máy này sẽ được thay bằng bản lưu trong tài khoản.',
      confirmLabel: 'Mở bản đã lưu',
    })
    if (!ok) return
    restore(slug, data)
    onRestored()
  }

  return (
    <section className={`${card} flex flex-wrap items-center gap-3`}>
      <Icon name="save" className="size-5 text-primary" />
      <p className="flex-1 text-sm text-ink">
        {saved.isPending
          ? 'Đang kiểm tra bản đã lưu…'
          : saved.data?.updatedAt
            ? `Bản lưu trong tài khoản: ${new Date(saved.data.updatedAt).toLocaleString('vi-VN')}`
            : 'Chưa lưu vào tài khoản.'}
      </p>
      <button type="button" className={button('secondary', 'sm')} disabled={!saved.data?.data} onClick={() => void open()}>
        Mở bản đã lưu
      </button>
      <button
        type="button"
        className={button('primary', 'sm')}
        disabled={saved.isPending || save.isPending}
        onClick={() => save.mutate({ slug, data: collect(slug), version: saved.data?.version ?? null })}
      >
        <Icon name="save" />
        {save.isPending ? 'Đang lưu…' : 'Lưu vào tài khoản'}
      </button>
      {save.isError && (
        <div className="basis-full space-y-2">
          <FormError
            message={
              conflict
                ? 'Một máy khác vừa lưu bản mới hơn. Mở bản đó, hoặc lưu đè bằng bản trên máy này.'
                : status === 413
                  ? 'Dữ liệu quá lớn để lưu (tối đa 64 KB).'
                  : 'Không lưu được, hãy thử lại.'
            }
          />
          {conflict && (
            <button
              type="button"
              className={button('ghostDanger', 'sm')}
              onClick={() => save.mutate({ slug, data: collect(slug), version: null })}
            >
              Lưu đè
            </button>
          )}
        </div>
      )}
    </section>
  )
}

function Locked({ tool, signedIn }: { tool: Tool; signedIn: boolean }) {
  return (
    <EmptyState
      icon="lock"
      title={accessLabels[tool.access]}
      description={
        tool.access === 'account' || !signedIn
          ? 'Đăng nhập tài khoản giáo viên để dùng tiện ích này.'
          : 'Tiện ích này dành cho gói Pro.'
      }
      action={
        !signedIn && (
          <Link to="/login" className={button()}>
            Đăng nhập
          </Link>
        )
      }
    />
  )
}
