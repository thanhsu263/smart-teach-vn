import { useState } from 'react'
import { Icon } from '../../components/Icon'
import { button, card, input, label, muted } from '../../components/ui'
import { shuffled, useNames, useStoredState } from '../lib'
import { FullscreenBox, NamesField } from '../shared'

const maxSide = 12

export default function SeatingTool() {
  const { text, setText, names } = useNames()
  const [rows, setRows] = useStoredState('seating.rows', 5)
  const [cols, setCols] = useStoredState('seating.cols', 8)
  const [seats, setSeats] = useStoredState<(string | null)[]>('seating.seats', [])
  const [selected, setSelected] = useState<number | null>(null)

  const total = rows * cols
  // Seats saved for a bigger room are cut; a smaller saved plan gets empty seats.
  const plan = Array.from({ length: total }, (_, i) => seats[i] ?? null)

  const arrange = () => {
    const order = shuffled(names)
    setSeats(Array.from({ length: total }, (_, i) => order[i] ?? null))
    setSelected(null)
  }

  // Click one seat, then another, to swap them (an empty seat works too).
  const pick = (index: number) => {
    if (selected === null) {
      setSelected(index)
      return
    }
    if (selected !== index) {
      const next = [...plan]
      ;[next[selected], next[index]] = [next[index], next[selected]]
      setSeats(next)
    }
    setSelected(null)
  }

  const size = (value: string) => Math.max(1, Math.min(maxSide, Number(value) || 1))

  return (
    <div className="grid gap-6 lg:grid-cols-[18rem_1fr]">
      <div className="space-y-4">
        <NamesField text={text} onChange={setText} count={names.length} />
        <div className="flex gap-3">
          <div className="w-24 space-y-1.5">
            <label htmlFor="seating-rows" className={label}>
              Số dãy
            </label>
            <input
              id="seating-rows"
              type="number"
              min={1}
              max={maxSide}
              value={rows}
              onChange={(e) => setRows(size(e.target.value))}
              className={input}
            />
          </div>
          <div className="w-24 space-y-1.5">
            <label htmlFor="seating-cols" className={label}>
              Chỗ mỗi dãy
            </label>
            <input
              id="seating-cols"
              type="number"
              min={1}
              max={maxSide}
              value={cols}
              onChange={(e) => setCols(size(e.target.value))}
              className={input}
            />
          </div>
        </div>
        {names.length > total && (
          <p role="alert" className="text-sm text-warning">
            Có {names.length} học sinh nhưng chỉ {total} chỗ. Thêm dãy hoặc thêm chỗ.
          </p>
        )}
        <button type="button" onClick={arrange} disabled={names.length === 0} className={button()}>
          <Icon name="shuffle" />
          Xếp ngẫu nhiên
        </button>
        <p className={muted}>Bấm vào hai chỗ để đổi chỗ hai bạn.</p>
      </div>

      <FullscreenBox className={`${card} overflow-x-auto`}>
        <div className="w-full min-w-max space-y-4 pr-10">
          <div className="mx-auto w-1/2 rounded-sm bg-brand py-2 text-center text-sm font-semibold text-white">
            Bảng
          </div>
          <ol
            aria-label="Sơ đồ chỗ ngồi"
            className="grid gap-2"
            style={{ gridTemplateColumns: `repeat(${cols}, minmax(5.5rem, 1fr))` }}
          >
            {plan.map((name, i) => (
              <li key={i}>
                <button
                  type="button"
                  onClick={() => pick(i)}
                  aria-pressed={selected === i}
                  aria-label={`Dãy ${Math.floor(i / cols) + 1}, chỗ ${(i % cols) + 1}: ${name ?? 'trống'}`}
                  className={`flex h-14 w-full items-center justify-center rounded-sm border px-1 text-center text-sm leading-tight font-semibold ${
                    selected === i
                      ? 'border-primary bg-primary text-white'
                      : name
                        ? 'border-border bg-primary-tint text-ink hover:border-primary'
                        : 'border-dashed border-border text-ink-muted hover:border-primary'
                  }`}
                >
                  {name ?? '—'}
                </button>
              </li>
            ))}
          </ol>
        </div>
      </FullscreenBox>
    </div>
  )
}
