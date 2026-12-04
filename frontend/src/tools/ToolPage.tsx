import { useQuery } from '@tanstack/react-query'
import { lazy, Suspense, type ComponentType, type LazyExoticComponent } from 'react'
import { Link, useParams } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { Icon } from '../components/Icon'
import { PageHeader } from '../components/page'
import { EmptyState, Spinner } from '../components/states'
import { button, card } from '../components/ui'
import { accessLabels, builtInFallback, toolKeys, toolsApi, type Tool } from './api'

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
  if (tool.kind === 'built_in') {
    const Component = builtIns[tool.slug]
    if (!Component) return <EmptyState icon="tools" title="Bản này chưa có tiện ích này" />
    return (
      <Suspense
        fallback={
          <div role="status" className="grid place-items-center py-16">
            <Spinner />
          </div>
        }
      >
        <Component />
      </Suspense>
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
