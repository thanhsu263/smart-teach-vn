import { useEffect, useId, useRef, useState, type KeyboardEvent } from 'react'
import { Link } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { Icon } from './Icon'

/**
 * The avatar in the top bar opens a small menu: account, Pro plan, sign out. Keyboard: Enter, Space or
 * the arrows open it, the arrows / Home / End move between items, Escape closes it and returns focus
 * to the avatar, Tab closes it and moves on.
 */
export function UserMenu() {
  const { user, logout } = useAuth()
  const [open, setOpen] = useState(false)
  // Which item gets focus when the menu opens: the first, or the last after ArrowUp on the button.
  const [startAt, setStartAt] = useState<'first' | 'last'>('first')
  const rootRef = useRef<HTMLDivElement>(null)
  const buttonRef = useRef<HTMLButtonElement>(null)
  const menuRef = useRef<HTMLDivElement>(null)
  const menuId = useId()
  const admin = user?.role === 'ADMIN'

  const items = () => Array.from(menuRef.current?.querySelectorAll<HTMLElement>('[role="menuitem"]') ?? [])

  useEffect(() => {
    if (!open) return
    const list = items()
    list[startAt === 'first' ? 0 : list.length - 1]?.focus()
    // A press anywhere outside closes the menu (and leaves focus where the press put it).
    const onPointerDown = (e: PointerEvent) => {
      if (!rootRef.current?.contains(e.target as Node)) setOpen(false)
    }
    document.addEventListener('pointerdown', onPointerDown)
    return () => document.removeEventListener('pointerdown', onPointerDown)
  }, [open, startAt])

  const openAt = (at: 'first' | 'last') => {
    setStartAt(at)
    setOpen(true)
  }

  const close = (returnFocus: boolean) => {
    setOpen(false)
    if (returnFocus) buttonRef.current?.focus()
  }

  const onButtonKeyDown = (e: KeyboardEvent) => {
    if (e.key === 'Escape' && open) {
      e.preventDefault()
      close(true)
    } else if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault()
      openAt(e.key === 'ArrowDown' ? 'first' : 'last')
    }
  }

  const onMenuKeyDown = (e: KeyboardEvent) => {
    const list = items()
    const index = list.indexOf(document.activeElement as HTMLElement)
    const move: Record<string, number> = {
      ArrowDown: (index + 1) % list.length,
      ArrowUp: (index - 1 + list.length) % list.length,
      Home: 0,
      End: list.length - 1,
    }
    if (e.key in move) {
      e.preventDefault()
      list[move[e.key]]?.focus()
    } else if (e.key === 'Escape') {
      e.preventDefault()
      close(true)
    } else if (e.key === 'Tab') {
      close(false)
    }
  }

  // The focused item is highlighted like a hovered one; that is the focus indicator inside a menu.
  const base = 'flex h-11 w-full items-center gap-3 rounded-sm px-3 text-left font-semibold outline-none'
  const item = `${base} text-ink hover:bg-primary-tint focus:bg-primary-tint focus:text-primary`
  const dangerItem = `${base} text-danger hover:bg-danger/10 focus:bg-danger/10`

  return (
    <div ref={rootRef} className="relative">
      <button
        ref={buttonRef}
        type="button"
        aria-haspopup="menu"
        aria-expanded={open}
        aria-controls={menuId}
        onClick={() => (open ? close(false) : openAt('first'))}
        onKeyDown={onButtonKeyDown}
        className="flex items-center gap-3 rounded-sm p-1 hover:bg-primary-tint"
      >
        <span className="hidden text-right text-sm leading-tight sm:block">
          <span className="block font-semibold text-ink">{user?.fullName}</span>
          <span className="text-ink-muted">{admin ? 'Quản trị viên' : user?.pro ? 'Giáo viên · Pro' : 'Giáo viên'}</span>
        </span>
        <span
          aria-hidden="true"
          className="grid size-10 place-items-center rounded-full bg-primary-tint font-semibold text-primary-deep"
        >
          {initials(user?.fullName)}
        </span>
        <span className="sr-only">Tài khoản của {user?.fullName}</span>
        <Icon
          name="down"
          className={`size-4 text-ink-muted transition-transform duration-150 max-sm:hidden ${open ? 'rotate-180' : ''}`}
        />
      </button>

      {/* Always rendered so it can fade; `invisible` keeps a closed menu out of the tab order. */}
      <div
        ref={menuRef}
        id={menuId}
        role="menu"
        aria-label="Tài khoản"
        onKeyDown={onMenuKeyDown}
        className={`absolute top-full right-0 z-20 mt-2 w-64 origin-top-right rounded-md border border-border bg-surface p-2 shadow-float duration-150 ${
          // Visibility is animated only on close (so the fade shows); on open it must flip at once,
          // or the first item cannot take focus yet.
          open ? 'visible scale-100 opacity-100 transition-[opacity,scale]' : 'invisible scale-95 opacity-0 transition-[opacity,scale,visibility]'
        }`}
      >
        <div role="none" className="mb-1 border-b border-border px-3 pt-1 pb-3">
          <p className="truncate font-semibold text-ink">{user?.fullName}</p>
          <p className="truncate text-sm text-ink-muted">{user?.email}</p>
        </div>
        <Link role="menuitem" tabIndex={-1} to="/account" onClick={() => close(false)} className={item}>
          <Icon name="user" className="size-5 text-ink-muted" />
          Tài khoản
        </Link>
        <Link role="menuitem" tabIndex={-1} to="/pricing" onClick={() => close(false)} className={item}>
          <Icon name="star" className="size-5 text-ink-muted" />
          Gói Pro
        </Link>
        <button
          role="menuitem"
          tabIndex={-1}
          type="button"
          onClick={() => {
            setOpen(false)
            void logout()
          }}
          className={dangerItem}
        >
          <Icon name="logout" className="size-5" />
          Đăng xuất
        </button>
      </div>
    </div>
  )
}

/** "Nguyễn Minh Anh" -> "MA": the last two words, as Vietnamese names put the given name last. */
function initials(name = '') {
  return name
    .trim()
    .split(/\s+/)
    .slice(-2)
    .map((word) => word[0]?.toUpperCase() ?? '')
    .join('')
}
