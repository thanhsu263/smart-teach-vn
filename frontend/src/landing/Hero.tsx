import { useRef, useState } from 'react'
import { Link } from 'react-router'
import { button } from '../components/ui'
import { Icon } from '../components/Icon'
import { DemoButton } from './DemoButton'
import { HeroQuizDeck, type HeroCard } from './HeroQuizDeck'
import { HeroSceneBack, HeroSceneFront } from './HeroScene'

export function Hero() {
  const dialogRef = useRef<HTMLDialogElement>(null)
  const triggerRef = useRef<HTMLElement | null>(null)
  const [card, setCard] = useState<HeroCard | null>(null)
  const [picked, setPicked] = useState<number | null>(null)
  const [checked, setChecked] = useState(false)
  const [dialogOpen, setDialogOpen] = useState(false)

  function openTry(next: HeroCard) {
    triggerRef.current = document.activeElement as HTMLElement | null
    setCard(next)
    setPicked(null)
    setChecked(false)
    setDialogOpen(true)
    dialogRef.current?.showModal()
  }

  function onClose() {
    setDialogOpen(false)
    triggerRef.current?.focus()
  }

  const correct = card && checked && picked === card.correct

  return (
    <section
      id="top"
      className="relative isolate overflow-hidden pt-24 pb-44 md:pt-28 md:pb-52 lg:flex lg:min-h-[max(56.25rem,62.5vw)] lg:flex-col lg:justify-center lg:pt-20 lg:pb-[19vw]"
      aria-labelledby="hero-title"
    >
      <HeroSceneBack />

      <div className="lp-hero-content mx-auto grid w-full max-w-6xl items-center gap-10 px-4 md:px-6 lg:grid-cols-[1.1fr_1fr] lg:gap-6">
        <div className="max-w-xl">
          <p className="inline-flex items-center gap-2 rounded-full border border-primary/20 bg-surface/90 px-3 py-1 text-sm font-semibold text-primary-deep shadow-rest">
            <Icon name="star" className="size-4 text-accent-deep" />
            Dành cho giáo viên THPT Việt Nam
          </p>
          <h1 id="hero-title" tabIndex={-1} className="mt-5 outline-none text-4xl leading-tight font-extrabold text-brand md:text-5xl lg:text-6xl">
            Bật hứng khởi.
            <br />
            Mở <mark className="lp-underline">tri thức.</mark>
          </h1>
          <p className="mt-5 text-lg text-ink md:text-xl">
            Soạn quiz một lần, giao cho cả lớp và có điểm ngay khi các em nộp bài. Thầy cô thấy ngay câu nào cả
            lớp còn sai, em nào chưa làm.
          </p>
          <div className="mt-7 flex flex-wrap gap-3">
            <DemoButton className={`${button('primary')} lp-press`} />
            <Link to="/register" className={`${button('secondary')} lp-press`}>
              Tạo tài khoản
            </Link>
          </div>
          <p className="mt-4 flex items-start gap-2 text-sm text-ink">
            <Icon name="qr" className="mt-0.5 size-4 shrink-0 text-primary" />
            <span>
              Học sinh vào bằng mã, không cần tài khoản.{' '}
              <Link to="/s" className="font-semibold whitespace-nowrap text-primary-deep underline-offset-2 hover:underline">
                Nhập mã
              </Link>
            </span>
          </p>
        </div>

        <div className="relative mx-auto w-full max-w-md lg:mr-0">
          <HeroQuizDeck onTry={openTry} />
          <div className="absolute -bottom-6 -left-3 flex items-center gap-3 rounded-md bg-surface px-3 py-2.5 shadow-float md:-left-10">
            <span className="grid size-10 place-items-center rounded-sm bg-success/10 text-success">
              <Icon name="check" />
            </span>
            <span className="text-sm">
              <strong className="block text-ink">Chấm tự động</strong>
              <span className="text-ink-muted">ngay khi nộp bài</span>
            </span>
          </div>
          <div className="absolute -top-5 -left-2 hidden items-center gap-3 rounded-md bg-surface px-3 py-2.5 shadow-float sm:flex md:-left-12">
            <span className="grid size-10 place-items-center rounded-sm bg-accent-tint text-brand">
              <Icon name="users" />
            </span>
            <span className="text-sm">
              <strong className="block text-ink">Mã PIN cho cả lớp</strong>
              <span className="font-mono font-semibold tracking-widest text-primary">PIN 482 915</span>
            </span>
          </div>
        </div>
      </div>

      <HeroSceneFront />

      <dialog
        ref={dialogRef}
        onClose={onClose}
        aria-labelledby="try-title"
        className="m-auto w-[min(32rem,calc(100%-2rem))] rounded-lg bg-surface p-0 text-ink shadow-raised"
      >
        {card && dialogOpen && (
          <form
            method="dialog"
            className="p-5 md:p-6"
            onSubmit={(event) => {
              // "Kiểm tra" grades without closing; only the close button closes the dialog.
              if ((event.nativeEvent as SubmitEvent).submitter?.dataset.check !== undefined) {
                event.preventDefault()
                setChecked(true)
              }
            }}
          >
            <div className="flex items-start justify-between gap-4">
              <div>
                <p className="text-sm font-semibold text-primary">Thử một câu quiz · {card.subject}</p>
                <h2 id="try-title" className="mt-1 text-heading text-ink">
                  {card.question}
                </h2>
              </div>
              <button type="submit" aria-label="Đóng" className="rounded-sm p-2 text-ink-muted hover:bg-page">
                <Icon name="close" />
              </button>
            </div>
            <div className="mt-4 grid gap-2 sm:grid-cols-2">
              {card.options.map((option, i) => (
                <button
                  key={option}
                  type="button"
                  aria-pressed={picked === i}
                  onClick={() => {
                    setPicked(i)
                    setChecked(false)
                  }}
                  className="flex h-12 items-center gap-3 rounded-sm border border-border-strong px-3 text-left font-semibold hover:bg-primary-tint aria-pressed:border-primary aria-pressed:bg-primary-tint aria-pressed:text-primary-deep"
                >
                  <span className="grid size-6 place-items-center rounded-full bg-page text-xs">{'ABCD'[i]}</span>
                  {option}
                </button>
              ))}
            </div>
            <p role="status" className={`mt-4 min-h-6 text-sm ${correct ? 'text-success' : 'text-ink'}`}>
              {checked &&
                (picked === null
                  ? 'Chọn một đáp án.'
                  : correct
                    ? `Chính xác! ${card.explanation}`
                    : 'Chưa đúng. Thử suy nghĩ và chọn lại nhé.')}
            </p>
            <div className="mt-4 flex flex-wrap justify-end gap-2">
              <Link to="/play" className={button('ghost')}>
                Vào phòng bằng PIN
              </Link>
              <button type="submit" data-check className={`${button('primary')} lp-press`}>
                Kiểm tra
              </button>
            </div>
          </form>
        )}
      </dialog>
    </section>
  )
}
