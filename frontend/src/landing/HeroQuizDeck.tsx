import { useEffect, useState } from 'react'
import { Icon } from '../components/Icon'
import { heroQuizCards } from './hero-quiz'

export type HeroCard = (typeof heroQuizCards)[number]

const tones = {
  blue: { bar: 'bg-primary text-white', chip: 'bg-primary-tint text-primary-deep' },
  yellow: { bar: 'bg-accent text-ink', chip: 'bg-accent-tint text-ink' },
  navy: { bar: 'bg-brand text-white', chip: 'bg-primary-tint text-brand' },
} as const

const classSize = 32

// Three sample questions stacked like cards. The front one rotates every few seconds (not with reduced
// motion, and not while someone is pointing at or tabbing through the deck); any card opens the dialog.
export function HeroQuizDeck({ onTry }: { onTry: (card: HeroCard) => void }) {
  const [front, setFront] = useState(0)
  const [held, setHeld] = useState(false)

  useEffect(() => {
    if (held || matchMedia('(prefers-reduced-motion: reduce)').matches) return
    const timer = setInterval(() => {
      if (!document.hidden) setFront((i) => (i + 1) % heroQuizCards.length)
    }, 5000)
    return () => clearInterval(timer)
  }, [held])

  return (
    <div
      className="lp-deck w-full max-w-md pt-10 pr-10 md:pr-12"
      data-hero-quiz-deck
      onPointerEnter={() => setHeld(true)}
      onPointerLeave={() => setHeld(false)}
      onFocus={() => setHeld(true)}
      onBlur={() => setHeld(false)}
    >
      {heroQuizCards.map((card, index) => {
        const depth = (index - front + heroQuizCards.length) % heroQuizCards.length
        const tone = tones[card.tone]
        return (
          <article
            key={card.title}
            className="lp-deck-card overflow-hidden rounded-lg border border-border bg-surface shadow-float"
            data-depth={depth}
            aria-hidden={depth !== 0}
            inert={depth !== 0}
          >
            <div className={`flex items-center justify-between px-4 py-2.5 text-sm font-semibold ${tone.bar}`}>
              <span>{card.title}</span>
              <span className="opacity-90">Câu 08 / 15</span>
            </div>
            <div className="p-4">
              <div className="flex items-center justify-between gap-2 text-xs">
                <span className={`rounded-full px-2.5 py-1 font-semibold ${tone.chip}`}>{card.subject}</span>
                <span className="inline-flex items-center gap-1 font-semibold text-ink-muted">
                  <Icon name="timer" className="size-4" />
                  00:24
                </span>
              </div>
              <h2 className="mt-3 font-semibold text-ink">{card.question}</h2>
              <ul className="mt-3 grid grid-cols-2 gap-2 text-sm">
                {card.options.map((option, i) => (
                  <li
                    key={option}
                    className={`flex items-center gap-2 rounded-sm border px-2.5 py-2 ${
                      i === card.correct ? 'border-success/40 bg-success/10 font-semibold text-success' : 'border-border'
                    }`}
                  >
                    <span className="grid size-5 place-items-center rounded-full bg-page text-xs font-bold text-ink-muted">
                      {'ABCD'[i]}
                    </span>
                    {option}
                    {i === card.correct && <Icon name="check" className="ml-auto size-4" />}
                  </li>
                ))}
              </ul>
              <div className="mt-4 flex items-center justify-between text-xs text-ink-muted">
                <span>
                  <strong className="text-ink">
                    {card.answered}/{classSize}
                  </strong>{' '}
                  học sinh đã trả lời
                </span>
                <span>{card.status}</span>
              </div>
              <div className="mt-2 h-1.5 overflow-hidden rounded-full bg-page">
                <div className="h-full rounded-full bg-primary" style={{ width: `${(card.answered / classSize) * 100}%` }} />
              </div>
              <button
                type="button"
                onClick={() => onTry(card)}
                className="lp-press mt-4 inline-flex h-11 w-full items-center justify-center gap-2 rounded-sm border border-primary font-semibold text-primary hover:bg-primary-tint"
              >
                Trả lời thử
                <Icon name="next" className="size-4" />
              </button>
            </div>
          </article>
        )
      })}
    </div>
  )
}
