import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { Icon } from '../components/Icon'
import { button } from '../components/ui'
import { DemoButton } from './DemoButton'
import { Mountains, SectionScene } from './Journey'
import { navItems } from './landing-nav'
import { SectionHeading } from './ProductSections'

const faqs = [
  {
    id: 'faq-students',
    q: 'Học sinh có cần tạo tài khoản không?',
    a: 'Không. Mỗi em có một mã riêng do thầy cô cấp. Các em mở đường link bài tập, nhập mã là làm bài được. Mất mã thì thầy cô cấp lại, mã cũ hết hiệu lực.',
  },
  {
    id: 'faq-free',
    q: 'SmartTeach có miễn phí không?',
    a: 'Có. Lớp học, quiz, bài tập và quiz trực tiếp đều dùng miễn phí. Gói Pro chỉ thêm việc lưu tiện ích lớp học theo tài khoản.',
  },
  {
    id: 'data-retention',
    q: 'Dữ liệu học sinh được giữ thế nào?',
    a: 'Mỗi giáo viên chỉ thấy lớp và bài làm của mình. Học sinh chỉ lưu tên, không cần email. Bài làm tự xoá sau 90 ngày; xoá lớp thì danh sách và bài làm của lớp đó cũng bị xoá.',
  },
  {
    id: 'faq-limits',
    q: 'Một lớp được bao nhiêu học sinh?',
    a: 'Tối đa 100 học sinh mỗi lớp. Thầy cô có thể nhập danh sách từ file Excel thay vì gõ từng tên.',
  },
  {
    id: 'faq-tabs',
    q: 'Học sinh chuyển sang tab khác thì sao?',
    a: 'SmartTeach ghi lại số lần các em rời trang làm bài để thầy cô tham khảo. Điểm không bị trừ tự động.',
  },
  {
    id: 'faq-phone',
    q: 'Có dùng được trên điện thoại không?',
    a: 'Có. Học sinh làm bài và chơi quiz trực tiếp trên điện thoại; thầy cô xem lớp và kết quả trên điện thoại hoặc máy tính.',
  },
]

export function FaqSection() {
  // "Chính sách" in the footer links to an item here; open it when the hash points at it.
  useEffect(() => {
    const openFromHash = () => {
      const target = document.getElementById(decodeURIComponent(location.hash.slice(1)))
      if (target instanceof HTMLDetailsElement) target.open = true
    }
    openFromHash()
    window.addEventListener('hashchange', openFromHash)
    return () => window.removeEventListener('hashchange', openFromHash)
  }, [])

  return (
    <section id="faq" className="relative scroll-mt-20 py-20 md:py-28" aria-labelledby="faq-title">
      <SectionScene name="faq" />
      <div className="lp-cv mx-auto max-w-6xl px-4 md:px-6">
        <SectionHeading eyebrow="Hỏi đáp" title={<span id="faq-title">Thầy cô hay hỏi</span>} center />
        <div className="mt-12 grid items-start gap-4 md:grid-cols-2">
          {faqs.map((faq) => (
            <details
              key={faq.id}
              id={faq.id}
              className="group scroll-mt-24 rounded-md border border-border bg-page open:bg-surface open:shadow-card"
            >
              <summary className="flex cursor-pointer list-none items-center justify-between gap-4 p-5 font-semibold text-ink [&::-webkit-details-marker]:hidden">
                {faq.q}
                <Icon name="down" className="size-5 shrink-0 text-primary transition-transform group-open:rotate-180" />
              </summary>
              <p className="px-5 pb-5 text-ink-muted">{faq.a}</p>
            </details>
          ))}
        </div>
      </div>
    </section>
  )
}

export function FinalCta() {
  return (
    <section id="start" className="relative px-4 pt-20 pb-32 md:px-6 md:pt-28 md:pb-56" aria-labelledby="start-title">
      <SectionScene name="cta" />
      <Mountains />
      <div className="lp-reveal mx-auto max-w-6xl rounded-lg bg-primary px-6 py-14 text-center md:px-12 md:py-16">
        <h2 id="start-title" className="mx-auto max-w-2xl text-3xl leading-tight font-extrabold text-white md:text-4xl">
          Thử ngay với một lớp demo có sẵn.
        </h2>
        <p className="mx-auto mt-4 max-w-xl text-lg text-on-primary-muted">
          Lớp, quiz và bài tập mẫu đã có sẵn. Không cần đăng ký, xem xong thì tạo tài khoản riêng.
        </p>
        <div className="mt-8 flex flex-wrap justify-center gap-3">
          {/* The only yellow button on the page. */}
          <DemoButton className="lp-press inline-flex h-12 items-center justify-center rounded-sm bg-accent px-6 font-bold text-ink hover:bg-accent-deep disabled:opacity-60" />
          <Link
            to="/register"
            className="lp-press inline-flex h-12 items-center justify-center rounded-sm border border-white/70 px-6 font-semibold text-white hover:bg-white/10"
          >
            Tạo tài khoản
          </Link>
        </div>
      </div>
    </section>
  )
}

const apiUrl = import.meta.env.VITE_API_URL
const year = new Date().getFullYear()

export function LandingFooter() {
  const columns = [
    {
      title: 'Sản phẩm',
      links: navItems.map((item) => ({ label: item.label, href: `#${item.id}` })),
    },
    {
      title: 'Học sinh',
      links: [
        { label: 'Vào bài bằng mã', to: '/s' },
        { label: 'Vào phòng bằng PIN', to: '/play' },
      ],
    },
    {
      title: 'Dự án',
      links: [
        { label: 'Mã nguồn trên GitHub', href: 'https://github.com/thanhsu263/smart-teach-vn' },
        ...(apiUrl ? [{ label: 'Tài liệu API', href: `${apiUrl}/swagger-ui.html` }] : []),
        { label: 'Chính sách dữ liệu', href: '#data-retention' },
      ],
    },
  ]

  return (
    <footer className="bg-brand text-on-primary-muted">
      <div className="mx-auto grid max-w-6xl gap-10 px-4 py-14 md:grid-cols-[1.4fr_1fr_1fr_1fr] md:px-6">
        <div>
          <p className="flex items-center gap-2 text-lg font-extrabold text-white">
            <span className="grid size-9 place-items-center rounded-sm bg-primary">
              <Icon name="quiz" className="size-5" />
            </span>
            SmartTeach
          </p>
          <p className="mt-3 max-w-xs text-sm">Lớp học, quiz và bài tập cho giáo viên THPT Việt Nam.</p>
        </div>
        {columns.map((column) => (
          <nav key={column.title} aria-label={column.title}>
            <h2 className="font-semibold text-white">{column.title}</h2>
            <ul className="mt-3 space-y-2 text-sm">
              {column.links.map((item) => (
                <li key={item.label}>
                  {'to' in item ? (
                    <Link to={item.to} className="hover:text-white hover:underline">
                      {item.label}
                    </Link>
                  ) : (
                    <a
                      href={item.href}
                      className="hover:text-white hover:underline"
                      {...(item.href.startsWith('http') ? { target: '_blank', rel: 'noreferrer' } : {})}
                    >
                      {item.label}
                    </a>
                  )}
                </li>
              ))}
            </ul>
          </nav>
        ))}
      </div>
      <div className="border-t border-white/10 bg-brand-deep">
        <p className="mx-auto max-w-6xl px-4 py-5 text-sm md:px-6">© {year} SmartTeach. Dự án mã nguồn mở.</p>
      </div>
    </footer>
  )
}

// Phones only: a demo button pinned to the bottom once the hero has scrolled away. It hides again near
// the final call to action (which has the same button) and while the on-screen keyboard is open.
export function MobileCtaBar() {
  const [heroGone, setHeroGone] = useState(false)
  const [ctaVisible, setCtaVisible] = useState(false)
  const [keyboard, setKeyboard] = useState(false)

  useEffect(() => {
    const hero = document.getElementById('top')
    const cta = document.getElementById('start')
    const observer = new IntersectionObserver((entries) => {
      for (const entry of entries) {
        if (entry.target === hero) setHeroGone(!entry.isIntersecting)
        if (entry.target === cta) setCtaVisible(entry.isIntersecting)
      }
    })
    if (hero) observer.observe(hero)
    if (cta) observer.observe(cta)

    const viewport = window.visualViewport
    const onResize = () => viewport && setKeyboard(viewport.height < window.innerHeight * 0.75)
    viewport?.addEventListener('resize', onResize)
    return () => {
      observer.disconnect()
      viewport?.removeEventListener('resize', onResize)
    }
  }, [])

  const shown = heroGone && !ctaVisible && !keyboard
  return (
    <div
      className={`fixed inset-x-0 bottom-0 z-30 border-t border-border bg-surface/95 px-4 py-3 backdrop-blur transition-transform duration-300 md:hidden ${
        shown ? 'translate-y-0' : 'translate-y-full'
      }`}
      inert={!shown}
      aria-hidden={!shown}
    >
      <DemoButton className={`${button('primary')} w-full`} />
    </div>
  )
}

export function ScrollTopButton() {
  const [shown, setShown] = useState(false)
  useEffect(() => {
    const onScroll = () => setShown(window.scrollY > 900)
    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [])

  return (
    <button
      type="button"
      aria-label="Lên đầu trang"
      tabIndex={shown ? 0 : -1}
      onClick={() => {
        const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches
        window.scrollTo({ top: 0, behavior: reduced ? 'auto' : 'smooth' })
        document.getElementById('hero-title')?.focus({ preventScroll: true })
      }}
      className={`lp-press fixed right-4 bottom-20 z-30 grid size-12 place-items-center rounded-full bg-brand text-white shadow-raised transition-opacity md:right-6 md:bottom-6 ${
        shown ? 'opacity-100' : 'pointer-events-none opacity-0'
      }`}
    >
      <Icon name="up" />
    </button>
  )
}
