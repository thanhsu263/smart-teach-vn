import { Link, Outlet } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { AppLayout } from '../components/AppLayout'
import { Logo } from '../components/form'
import { button } from '../components/ui'
import { HelpChat } from '../rag/HelpChat'

/**
 * /tools works without an account. A signed-in teacher sees it inside the usual app shell; a guest
 * gets a plain header with sign-in links. While the session is being restored (half a minute when the
 * free-plan backend is asleep) the guest layout is shown, so the tools are usable at once.
 */
export function ToolsLayout() {
  const { user, loading } = useAuth()

  if (user) return <AppLayout />

  return (
    <div className="min-h-screen">
      <header className="sticky top-0 z-10 flex h-16 items-center gap-3 border-b border-border bg-surface px-4 md:h-18 md:px-8">
        <Link to="/tools" className="rounded-sm">
          <Logo />
        </Link>
        {!loading && (
          <nav aria-label="Tài khoản" className="ml-auto flex items-center gap-2">
            <Link to="/login" className={button('ghost', 'sm')}>
              Đăng nhập
            </Link>
            <Link to="/register" className={button('primary', 'sm')}>
              Đăng ký
            </Link>
          </nav>
        )}
      </header>
      <main id="main" tabIndex={-1} className="mx-auto max-w-[75rem] px-4 pt-6 pb-24 outline-none md:px-8 md:pt-8">
        <Outlet />
      </main>
      <HelpChat />
    </div>
  )
}
