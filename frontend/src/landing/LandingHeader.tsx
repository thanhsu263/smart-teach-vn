import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { Link } from 'react-router'
import { button } from '../components/ui'
import { Icon } from '../components/Icon'
import { navItems, type SectionId } from './landing-nav'


// Which section the reader is in: the last one whose top has passed a line a third down the screen.
function useActiveSection() {
  const [active, setActive] = useState<SectionId | null>(null)
  useEffect(() => {
    const sections = navItems
      .map((item) => document.getElementById(item.id))
      .filter((el): el is HTMLElement => el !== null)
    const visible = new Set<string>()
    const observer = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (entry.isIntersecting) visible.add(entry.target.id)
          else visible.delete(entry.target.id)
        }
        const current = navItems.find((item) => visible.has(item.id))
        setActive(current?.id ?? null)
      },
      { rootMargin: '-35% 0px -60% 0px' },
    )
    sections.forEach((section) => observer.observe(section))
    return () => observer.disconnect()
  }, [])
  return active
}

export function LandingHeader() {
  const [scrolled, setScrolled] = useState(false)
  const active = useActiveSection()
  const menuRef = useRef<HTMLDetailsElement>(null)
  const segRef = useRef<HTMLDivElement>(null)
  const lastIndex = useRef(-1)

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 40)
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [])

  // Moves the rubber thumb under the active link: the edge in the direction of travel goes first.
  useLayoutEffect(() => {
    const seg = segRef.current
    if (!seg) return
    const index = navItems.findIndex((item) => item.id === active)
    const link = index >= 0 ? seg.querySelectorAll<HTMLElement>('a')[index] : null
    if (!link) {
      seg.style.setProperty('--seg-thumb-opacity', '0')
      lastIndex.current = -1
      return
    }
    seg.dataset.dir = index < lastIndex.current ? 'left' : 'right'
    seg.style.setProperty('--seg-l', `${link.offsetLeft}px`)
    seg.style.setProperty('--seg-r', `${seg.clientWidth - link.offsetLeft - link.offsetWidth}px`)
    seg.style.setProperty('--seg-thumb-opacity', '1')
    lastIndex.current = index
  }, [active])

  // The mobile menu closes on Escape, on a click outside it, and after picking a link.
  useEffect(() => {
    const close = (event: Event) => {
      const menu = menuRef.current
      if (!menu?.open) return
      if (event instanceof KeyboardEvent ? event.key === 'Escape' : !menu.contains(event.target as Node)) {
        menu.open = false
        if (event instanceof KeyboardEvent) menu.querySelector('summary')?.focus()
      }
    }
    document.addEventListener('keydown', close)
    document.addEventListener('pointerdown', close)
    return () => {
      document.removeEventListener('keydown', close)
      document.removeEventListener('pointerdown', close)
    }
  }, [])

  return (
    <header
      className={`fixed inset-x-0 top-0 z-40 transition-[background-color,box-shadow] duration-300 ${
        scrolled ? 'bg-surface/95 shadow-raised backdrop-blur' : 'bg-transparent'
      }`}
    >
      <div className="mx-auto flex h-16 max-w-6xl items-center gap-4 px-4 md:h-[4.5rem] md:px-6">
        <Link to="/" className="flex items-center gap-2 rounded-sm text-lg font-extrabold text-brand">
          <span className="grid size-9 place-items-center rounded-sm bg-primary text-white">
            <Icon name="quiz" className="size-5" />
          </span>
          SmartTeach
        </Link>

        <nav aria-label="Trang giới thiệu" className="ml-auto hidden lg:block">
          <div ref={segRef} className="lp-seg relative flex rounded-full bg-surface/80 p-1">
            <span className="lp-seg-thumb" style={{ opacity: 'var(--seg-thumb-opacity, 0)' }} aria-hidden="true" />
            {navItems.map((item) => (
              <a
                key={item.id}
                href={`#${item.id}`}
                aria-current={active === item.id ? 'true' : undefined}
                className="relative rounded-full px-4 py-2 text-sm font-semibold text-ink hover:text-primary aria-[current]:text-primary-deep"
              >
                {item.label}
              </a>
            ))}
          </div>
        </nav>

        <div className="ml-auto flex items-center gap-2 lg:ml-2">
          <Link to="/login" className={`${button('ghost', 'sm')} max-sm:hidden`}>
            Đăng nhập
          </Link>
          <Link to="/register" className={`${button('primary', 'sm')} lp-press max-sm:hidden`}>
            Bắt đầu miễn phí
          </Link>
          <details ref={menuRef} className="relative lg:hidden">
            <summary
              aria-label="Mở menu"
              className="grid size-11 cursor-pointer list-none place-items-center rounded-sm text-ink hover:bg-primary-tint [&::-webkit-details-marker]:hidden"
            >
              <Icon name="menu" />
            </summary>
            <nav
              aria-label="Trang giới thiệu"
              className="absolute top-full right-0 mt-2 w-64 rounded-md border border-border bg-surface p-2 shadow-raised"
              onClick={(event) => {
                if ((event.target as HTMLElement).closest('a') && menuRef.current) menuRef.current.open = false
              }}
            >
              {navItems.map((item) => (
                <a
                  key={item.id}
                  href={`#${item.id}`}
                  className="block rounded-sm px-3 py-3 font-semibold text-ink hover:bg-primary-tint"
                >
                  {item.label}
                </a>
              ))}
              <div className="mt-2 grid gap-2 border-t border-border pt-3">
                <Link to="/login" className={button('secondary')}>
                  Đăng nhập
                </Link>
                <Link to="/register" className={button('primary')}>
                  Bắt đầu miễn phí
                </Link>
              </div>
            </nav>
          </details>
        </div>
      </div>
    </header>
  )
}
