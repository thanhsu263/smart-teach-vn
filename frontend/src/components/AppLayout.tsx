import { useEffect, useId, useRef } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { HelpChat } from '../rag/HelpChat'
import { Logo } from './form'
import { Icon, type IconName } from './Icon'
import { button } from './ui'
import { UserMenu } from './UserMenu'

type NavLinkItem = { to: string; label: string; icon: IconName; adminOnly?: boolean }

const groups: { heading: string; links: NavLinkItem[] }[] = [
  {
    heading: 'Dạy học',
    links: [
      { to: '/dashboard', label: 'Tổng quan', icon: 'dashboard' },
      { to: '/classes', label: 'Lớp học', icon: 'classes' },
      { to: '/quizzes', label: 'Quiz', icon: 'quiz' },
      { to: '/assignments', label: 'Bài tập', icon: 'assignment' },
    ],
  },
  {
    heading: 'Công cụ',
    links: [
      { to: '/tools', label: 'Công cụ lớp học', icon: 'tools' },
      { to: '/documents', label: 'Tài liệu', icon: 'book' },
    ],
  },
  {
    heading: 'Tài khoản',
    links: [
      { to: '/pricing', label: 'Gói Pro', icon: 'star' },
      { to: '/admin', label: 'Admin', icon: 'admin', adminOnly: true },
    ],
  },
]

/**
 * Teacher app shell from Figma: sidebar of 248px from 960px wide, 208px from 720px, and below that a
 * drawer opened from the top bar. The sidebar groups the pages and, for free accounts, ends with a small
 * Pro card. Admin accounts get a navy sidebar, so it is clear which account is in use.
 */
export function AppLayout() {
  const { user } = useAuth()
  const admin = user?.role === 'ADMIN'
  const drawerRef = useRef<HTMLDialogElement>(null)
  const { pathname } = useLocation()

  // Picking a page in the drawer navigates; close the drawer when that happens.
  useEffect(() => drawerRef.current?.close(), [pathname])

  const nav = <Nav admin={admin} pro={user?.pro ?? false} />

  return (
    <div className="min-h-screen md:grid md:grid-cols-[13rem_1fr] lg:grid-cols-[15.5rem_1fr]">
      <a
        href="#main"
        className={`${button('primary', 'sm')} fixed top-2 left-2 z-50 -translate-y-20 focus:translate-y-0`}
      >
        Bỏ qua tới nội dung
      </a>

      {/* The outer box stretches to the page's full height (colour and border); the inner one stays in view. */}
      <aside className={`hidden border-r md:block ${admin ? 'border-ink bg-ink' : 'border-border bg-surface'}`}>
        <div className="sticky top-0 flex h-screen flex-col">
          <div className="flex h-18 shrink-0 items-center px-5">
            <Logo inverse={admin} />
          </div>
          {nav}
        </div>
      </aside>

      <dialog
        ref={drawerRef}
        aria-label="Menu"
        // A click on the backdrop lands on the <dialog> element itself.
        onClick={(e) => e.target === e.currentTarget && e.currentTarget.close()}
        className={`m-0 h-full max-h-none w-76 max-w-[85vw] shadow-raised open:flex open:flex-col md:hidden ${admin ? 'bg-ink' : 'bg-surface'}`}
      >
        <div className="flex h-16 shrink-0 items-center justify-between px-4">
          <Logo inverse={admin} />
          <button
            type="button"
            aria-label="Đóng menu"
            onClick={() => drawerRef.current?.close()}
            className={`grid size-11 place-items-center rounded-sm ${
              admin ? 'text-white hover:bg-white/10' : 'text-ink hover:bg-primary-tint'
            }`}
          >
            <Icon name="close" />
          </button>
        </div>
        {nav}
      </dialog>

      <div className="min-w-0">
        <header className="sticky top-0 z-10 flex h-16 items-center gap-3 border-b border-border bg-surface px-4 md:h-18 md:px-8">
          <button
            type="button"
            aria-label="Mở menu"
            onClick={() => drawerRef.current?.showModal()}
            className="-ml-2 grid size-11 place-items-center rounded-sm text-ink hover:bg-primary-tint md:hidden"
          >
            <Icon name="menu" />
          </button>
          <Logo className="md:hidden" />
          <div className="ml-auto">
            <UserMenu />
          </div>
        </header>
        <main id="main" tabIndex={-1} className="mx-auto max-w-[75rem] px-4 pt-6 pb-24 outline-none md:px-8 md:pt-8">
          <Outlet />
        </main>
      </div>
      {/* The documents page has its own chat; a second floating one would cover its input. */}
      {pathname !== '/documents' && <HelpChat />}
    </div>
  )
}

function Nav({ admin, pro }: { admin: boolean; pro: boolean }) {
  // The sidebar and the drawer both render a Nav, so heading ids must be unique per copy.
  const id = useId()
  const item = ({ isActive }: { isActive: boolean }) => {
    const base = 'flex h-11 items-center gap-3 rounded-sm px-3 font-semibold transition-colors duration-150'
    if (admin) {
      return `${base} focus-visible:outline-accent ${
        isActive ? 'bg-primary text-white' : 'text-on-primary-muted hover:bg-white/10 hover:text-white'
      }`
    }
    return `${base} ${isActive ? 'bg-primary-tint text-primary' : 'text-ink-muted hover:bg-page hover:text-ink'}`
  }

  return (
    // Scrolls on its own when the window is short, so the Pro card stays reachable.
    <div className="flex min-h-0 flex-1 flex-col overflow-y-auto px-3 pb-4">
      <nav aria-label="Chính" className="space-y-5 py-2">
        {groups.map((group, i) => {
          const links = group.links.filter((link) => admin || !link.adminOnly)
          return (
            <div key={group.heading} role="group" aria-labelledby={`${id}-${i}`}>
              <p
                id={`${id}-${i}`}
                className={`mb-1 px-3 text-xs font-semibold tracking-wide uppercase ${
                  admin ? 'text-on-primary-muted/70' : 'text-ink-muted'
                }`}
              >
                {group.heading}
              </p>
              <ul className="space-y-1">
                {links.map((link) => (
                  <li key={link.to}>
                    <NavLink to={link.to} className={item}>
                      <Icon name={link.icon} />
                      {link.label}
                    </NavLink>
                  </li>
                ))}
              </ul>
            </div>
          )
        })}
      </nav>
      {!pro && <ProCard />}
    </div>
  )
}

/** Free accounts only (admins are always Pro). The copy says what Pro is, like the pricing page. */
function ProCard() {
  return (
    <div className="mt-auto rounded-md bg-primary-tint p-4">
      <span className="grid size-9 place-items-center rounded-full bg-accent text-brand">
        <Icon name="star" className="size-5" />
      </span>
      <p className="mt-3 font-semibold text-ink">Nâng cấp Pro</p>
      <p className="mt-0.5 text-sm text-ink-muted">Mang tiện ích lớp học theo tài khoản của bạn.</p>
      <Link to="/pricing" className={`${button('primary', 'sm')} mt-3 w-full`}>
        Xem gói Pro
      </Link>
    </div>
  )
}
