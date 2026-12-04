import { useEffect, useState } from 'react'
import { Icon } from '../../components/Icon'
import { button, card, input, label } from '../../components/ui'
import { beep, useStoredState } from '../lib'
import { FullscreenBox } from '../shared'

const presets = [1, 3, 5, 10, 15]

export default function TimerTool() {
  const [tab, setTab] = useState<'countdown' | 'stopwatch'>('countdown')

  return (
    <div className="space-y-4">
      <div role="tablist" aria-label="Chế độ" className="inline-flex rounded-sm border border-border bg-surface p-1">
        {(
          [
            ['countdown', 'Đếm ngược'],
            ['stopwatch', 'Bấm giờ'],
          ] as const
        ).map(([value, text]) => (
          <button
            key={value}
            type="button"
            role="tab"
            aria-selected={tab === value}
            onClick={() => setTab(value)}
            className={`h-10 rounded-sm px-4 text-sm font-semibold ${
              tab === value ? 'bg-primary text-white' : 'text-ink-muted hover:text-ink'
            }`}
          >
            {text}
          </button>
        ))}
      </div>
      {tab === 'countdown' ? <Countdown /> : <Stopwatch />}
    </div>
  )
}

function Countdown() {
  const [seconds, setSeconds] = useStoredState('timer.seconds', 5 * 60)
  const [endsAt, setEndsAt] = useState<number | null>(null)
  const [left, setLeft] = useState(seconds * 1000)
  const [now, setNow] = useState(() => Date.now())
  const remaining = endsAt === null ? left : Math.max(0, endsAt - now)

  // Time comes from Date.now(), not from counting ticks, so a throttled background tab does not drift.
  useEffect(() => {
    if (endsAt === null) return
    const id = setInterval(() => {
      const time = Date.now()
      if (time >= endsAt) {
        setEndsAt(null)
        setLeft(0)
        beep()
      } else {
        setNow(time)
      }
    }, 200)
    return () => clearInterval(id)
  }, [endsAt])

  const set = (total: number) => {
    setSeconds(total)
    setEndsAt(null)
    setLeft(total * 1000)
  }
  const start = () => {
    setNow(Date.now())
    setEndsAt(Date.now() + (left > 0 ? left : seconds * 1000))
  }
  const pause = () => {
    setLeft(remaining)
    setEndsAt(null)
  }

  const finished = endsAt === null && left === 0
  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_18rem]">
      <FullscreenBox className={`${card} grid place-items-center py-10`}>
        <p
          aria-live="off"
          className={`font-bold tabular-nums ${finished ? 'text-danger' : 'text-ink'} text-[clamp(4rem,16vw,12rem)] leading-none`}
        >
          {format(remaining)}
        </p>
        {finished && <p className="mt-2 text-2xl font-bold text-danger">Hết giờ!</p>}
        <div className="mt-6 flex gap-3">
          {endsAt === null ? (
            <button type="button" onClick={start} className={button()}>
              <Icon name="play" />
              {left > 0 && left < seconds * 1000 ? 'Tiếp tục' : 'Bắt đầu'}
            </button>
          ) : (
            <button type="button" onClick={pause} className={button()}>
              Tạm dừng
            </button>
          )}
          <button type="button" onClick={() => set(seconds)} className={button('secondary')}>
            Đặt lại
          </button>
        </div>
      </FullscreenBox>

      <div className="space-y-4">
        <div className="flex flex-wrap gap-2">
          {presets.map((minutes) => (
            <button key={minutes} type="button" onClick={() => set(minutes * 60)} className={button('secondary', 'sm')}>
              {minutes} phút
            </button>
          ))}
        </div>
        <form
          key={seconds}
          className="flex items-end gap-2"
          onSubmit={(e) => {
            e.preventDefault()
            const data = new FormData(e.currentTarget)
            const total = Number(data.get('minutes')) * 60 + Number(data.get('seconds'))
            if (total > 0) set(Math.min(total, 99 * 60 + 59))
          }}
        >
          <div className="w-20 space-y-1.5">
            <label htmlFor="timer-minutes" className={label}>
              Phút
            </label>
            <input id="timer-minutes" name="minutes" type="number" min={0} max={99} defaultValue={Math.floor(seconds / 60)} className={input} />
          </div>
          <div className="w-20 space-y-1.5">
            <label htmlFor="timer-seconds" className={label}>
              Giây
            </label>
            <input id="timer-seconds" name="seconds" type="number" min={0} max={59} defaultValue={seconds % 60} className={input} />
          </div>
          <button type="submit" className={button('secondary')}>
            Đặt
          </button>
        </form>
      </div>
    </div>
  )
}

function Stopwatch() {
  const [startedAt, setStartedAt] = useState<number | null>(null)
  const [before, setBefore] = useState(0)
  const [laps, setLaps] = useState<number[]>([])
  const [now, setNow] = useState(() => Date.now())

  useEffect(() => {
    if (startedAt === null) return
    const id = setInterval(() => setNow(Date.now()), 100)
    return () => clearInterval(id)
  }, [startedAt])

  const elapsed = before + (startedAt === null ? 0 : now - startedAt)

  return (
    <FullscreenBox className={`${card} grid place-items-center py-10`}>
      <p className="text-[clamp(4rem,16vw,12rem)] leading-none font-bold text-ink tabular-nums">
        {format(elapsed, true)}
      </p>
      <div className="mt-6 flex gap-3">
        {startedAt === null ? (
          <button
            type="button"
            onClick={() => {
              setNow(Date.now())
              setStartedAt(Date.now())
            }}
            className={button()}
          >
            <Icon name="play" />
            {elapsed > 0 ? 'Tiếp tục' : 'Bắt đầu'}
          </button>
        ) : (
          <>
            <button
              type="button"
              onClick={() => {
                setBefore(elapsed)
                setStartedAt(null)
              }}
              className={button()}
            >
              Dừng
            </button>
            <button type="button" onClick={() => setLaps([...laps, elapsed])} className={button('secondary')}>
              Ghi mốc
            </button>
          </>
        )}
        <button
          type="button"
          onClick={() => {
            setStartedAt(null)
            setBefore(0)
            setLaps([])
          }}
          className={button('secondary')}
        >
          Đặt lại
        </button>
      </div>
      {laps.length > 0 && (
        <ol className="mt-6 space-y-1 text-lg text-ink tabular-nums">
          {laps.map((lap, i) => (
            <li key={i}>
              Mốc {i + 1}: {format(lap, true)}
            </li>
          ))}
        </ol>
      )}
    </FullscreenBox>
  )
}

/** mm:ss, rounded up for a countdown (shows 0:01 until the very end); with tenths for the stopwatch. */
function format(ms: number, tenths = false) {
  const total = tenths ? Math.floor(ms / 1000) : Math.ceil(ms / 1000)
  const minutes = Math.floor(total / 60)
  const seconds = String(total % 60).padStart(2, '0')
  return tenths ? `${minutes}:${seconds}.${Math.floor((ms % 1000) / 100)}` : `${minutes}:${seconds}`
}
