import { useState } from 'react'
import { button, card, input, label, muted } from '../../components/ui'
import { useStoredState } from '../lib'

const random = (min: number, max: number) => min + Math.floor(Math.random() * (max - min + 1))
const pips = ['', '⚀', '⚁', '⚂', '⚃', '⚄', '⚅']

export default function RandomTool() {
  return (
    <div className="grid gap-6 lg:grid-cols-3">
      <Dice />
      <Coin />
      <Draw />
    </div>
  )
}

function Dice() {
  const [count, setCount] = useStoredState('random.dice', 1)
  const [faces, setFaces] = useState<number[]>([])

  return (
    <section className={`${card} space-y-4`}>
      <h2 className="text-heading text-ink">Xúc xắc</h2>
      <div className="flex items-center gap-2">
        {[1, 2, 3].map((n) => (
          <button
            key={n}
            type="button"
            aria-pressed={count === n}
            onClick={() => setCount(n)}
            className={button(count === n ? 'primary' : 'secondary', 'sm')}
          >
            {n} viên
          </button>
        ))}
      </div>
      <p aria-live="polite" className="min-h-24 text-center text-7xl text-ink">
        {faces.map((face, i) => (
          <span key={i} title={String(face)}>
            {pips[face]}
          </span>
        ))}
      </p>
      {faces.length > 1 && <p className={`${muted} text-center`}>Tổng: {faces.reduce((a, b) => a + b, 0)}</p>}
      <button
        type="button"
        onClick={() => setFaces(Array.from({ length: count }, () => random(1, 6)))}
        className={`${button()} w-full`}
      >
        Tung
      </button>
    </section>
  )
}

function Coin() {
  const [side, setSide] = useState<'Sấp' | 'Ngửa' | null>(null)
  const [flips, setFlips] = useState(0)

  return (
    <section className={`${card} space-y-4`}>
      <h2 className="text-heading text-ink">Đồng xu</h2>
      <div className="grid min-h-36 place-items-center">
        {side && (
          <span
            key={flips}
            aria-live="polite"
            className={`grid size-28 place-items-center rounded-full text-2xl font-bold ring-4 ${
              side === 'Ngửa' ? 'bg-accent text-ink ring-accent-deep' : 'bg-primary-tint text-primary-deep ring-primary'
            }`}
          >
            {side}
          </span>
        )}
      </div>
      <button
        type="button"
        onClick={() => {
          setSide(Math.random() < 0.5 ? 'Sấp' : 'Ngửa')
          setFlips(flips + 1)
        }}
        className={`${button()} w-full`}
      >
        Tung
      </button>
    </section>
  )
}

/** Numbers from min to max, each drawn at most once (e.g. the class register numbers). */
function Draw() {
  const [min, setMin] = useStoredState('random.min', 1)
  const [max, setMax] = useStoredState('random.max', 40)
  const [drawn, setDrawn] = useStoredState<number[]>('random.drawn', [])

  const left = Math.max(0, max - min + 1) - drawn.filter((n) => n >= min && n <= max).length
  const draw = () => {
    const pool: number[] = []
    for (let n = min; n <= max; n++) if (!drawn.includes(n)) pool.push(n)
    if (pool.length) setDrawn([...drawn, pool[random(0, pool.length - 1)]])
  }
  const last = drawn.at(-1)

  return (
    <section className={`${card} space-y-4`}>
      <h2 className="text-heading text-ink">Bốc số</h2>
      <div className="flex gap-3">
        <div className="w-24 space-y-1.5">
          <label htmlFor="draw-min" className={label}>
            Từ
          </label>
          <input
            id="draw-min"
            type="number"
            value={min}
            onChange={(e) => {
              setMin(Number(e.target.value) || 0)
              setDrawn([])
            }}
            className={input}
          />
        </div>
        <div className="w-24 space-y-1.5">
          <label htmlFor="draw-max" className={label}>
            Đến
          </label>
          <input
            id="draw-max"
            type="number"
            value={max}
            onChange={(e) => {
              setMax(Number(e.target.value) || 0)
              setDrawn([])
            }}
            className={input}
          />
        </div>
      </div>
      <p aria-live="polite" className="min-h-20 text-center text-7xl font-bold text-primary tabular-nums">
        {last ?? ''}
      </p>
      {drawn.length > 0 && <p className={muted}>Đã bốc: {drawn.join(', ')}</p>}
      <div className="flex gap-2">
        <button type="button" onClick={draw} disabled={left === 0 || max - min > 9999} className={`${button()} flex-1`}>
          {left === 0 ? 'Đã bốc hết' : 'Bốc'}
        </button>
        <button type="button" onClick={() => setDrawn([])} className={button('secondary')}>
          Làm lại
        </button>
      </div>
    </section>
  )
}
