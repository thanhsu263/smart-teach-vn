import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { Icon, type IconName } from '../components/Icon'
import { PageHeader } from '../components/page'
import { badge, panel } from '../components/ui'
import { accessLabels, builtInFallback, toolKeys, toolsApi, type Tool } from './api'
import { toolIcon } from './icons'

export function ToolsPage() {
  const { user } = useAuth()
  const query = useQuery({ queryKey: toolKeys.catalog(user?.id), queryFn: toolsApi.catalog })
  // Until the server answers, show the built-in tools so they can be used during a cold start.
  const tools = query.data?.tools ?? builtInFallback

  return (
    <div className="space-y-6">
      <PageHeader
        title="Tiện ích lớp học"
        description="Công cụ nhỏ cho tiết học. Không cần tài khoản; dữ liệu chỉ lưu trên máy này."
      />
      <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {tools.map((tool) => (
          <li key={tool.slug}>
            <ToolCard tool={tool} />
          </li>
        ))}
      </ul>
    </div>
  )
}

function ToolCard({ tool }: { tool: Tool }) {
  const body = (
    <>
      <span
        aria-hidden="true"
        className={`grid size-12 shrink-0 place-items-center rounded-md ${
          tool.locked ? 'bg-page text-ink-muted' : 'bg-primary-tint text-primary'
        }`}
      >
        <Icon name={toolIcon(tool.icon)} className="size-6" />
      </span>
      <span className="min-w-0 space-y-1">
        <span className="flex flex-wrap items-center gap-2">
          <span className="text-heading text-ink">{tool.name}</span>
          {tool.kind === 'link' && <KindHint icon="link" text="Mở tab mới" />}
          {tool.locked && (
            <span className={badge('warning')}>
              <Icon name="lock" className="mr-1 size-3.5" />
              {accessLabels[tool.access]}
            </span>
          )}
        </span>
        {tool.description && <span className="block text-sm text-ink-muted">{tool.description}</span>}
      </span>
    </>
  )
  const className = `${panel} flex h-full gap-4 p-5 transition-colors ${
    tool.locked ? 'opacity-75 hover:border-border-strong' : 'hover:border-primary'
  }`

  // A link tool opens the other site directly; locked ones go to the tool page, which says how to unlock.
  if (tool.kind === 'link' && !tool.locked && tool.url) {
    return (
      <a href={tool.url} target="_blank" rel="noopener noreferrer" className={className}>
        {body}
      </a>
    )
  }
  return (
    <Link to={`/tools/${tool.slug}`} className={className}>
      {body}
    </Link>
  )
}

function KindHint({ icon, text }: { icon: IconName; text: string }) {
  return (
    <span className="inline-flex items-center gap-1 text-xs text-ink-muted">
      <Icon name={icon} className="size-3.5" />
      {text}
    </span>
  )
}
