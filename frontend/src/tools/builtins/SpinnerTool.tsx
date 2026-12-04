import { useState } from 'react'
import { Icon } from '../../components/Icon'
import { button, card, muted } from '../../components/ui'
import { prefersReducedMotion, useNames, useStoredState } from '../lib'
import { FullscreenBox, NamesField, SwitchRow } from '../shared'

const colors = ['var(--color-primary)', 'var(--color-brand)', 'var(--color-accent)', 'var(--color-primary-deep)']
const textColors = ['#fff', '#fff', 'var(--color-ink)', '#fff']
const turnMs = 4000

export default function SpinnerTool() {
  const { text, setText, names } = useNames()
  const [picked, setPicked] = useStoredState<string[]>('spinner.picked', [])
  const [removePicked, setRemovePicked] = useStoredState('spinner.removePicked', true)
  const [rotation, setRotation] = useState(0)
  const [spinning, setSpinning] = useState(false)
  const [winner, setWinner] = useState<string | null>(null)

  const left = removePicked ? names.filter((name) => !picked.includes(name)) : names
  const slice = left.length ? 360 / left.length : 360

  const spin = () => {
    if (spinning || left.length === 0) return
    const index = Math.floor(Math.random() * left.length)
    // Turn the wheel so the middle of the chosen slice stops under the pointer at the top.
    const target = (360 - (index + 0.5) * slice) % 360
    const current = ((rotation % 360) + 360) % 360
    setRotation(rotation + 5 * 360 + ((target - current + 360) % 360))
    setSpinning(true)
    setWinner(null)
    setTimeout(() => {
      setSpinning(false)
      setWinner(left[index])
      if (removePicked) setPicked((list) => [...list, left[index]])
    }, prefersReducedMotion() ? 0 : turnMs)
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_20rem]">
      <FullscreenBox className={`${card} flex flex-col items-center gap-5`}>
        <div className="relative w-full max-w-[min(28rem,70vh)]">
          {/* Pointer */}
          <div
            aria-hidden="true"
            className="absolute -top-1 left-1/2 z-10 size-0 -translate-x-1/2 border-x-[14px] border-t-[24px] border-x-transparent border-t-danger"
          />
          <svg
            viewBox="-100 -100 200 200"
            className="w-full"
            style={{
              transform: `rotate(${rotation}deg)`,
              transition: `transform ${turnMs}ms cubic-bezier(0.15, 0.85, 0.25, 1)`,
            }}
            aria-hidden="true"
          >
            {left.length === 0 ? (
              <circle r="98" fill="var(--color-page)" stroke="var(--color-border)" />
            ) : left.length === 1 ? (
              <circle r="98" fill={colors[0]} />
            ) : (
              left.map((name, i) => <Slice key={`${name}-${i}`} index={i} slice={slice} name={name} count={left.length} />)
            )}
            {left.length === 1 && (
              <text y="5" textAnchor="middle" fill="#fff" fontSize="14" fontWeight="600">
                {short(left[0])}
              </text>
            )}
            <circle r="10" fill="var(--color-surface)" stroke="var(--color-border)" />
          </svg>
        </div>

        <p aria-live="polite" className="min-h-12 text-center text-3xl font-bold text-ink">
          {winner ?? (spinning ? '…' : '')}
        </p>

        <button type="button" onClick={spin} disabled={spinning || left.length === 0} className={button()}>
          <Icon name="play" />
          Quay
        </button>
        {names.length === 0 && <p className={muted}>Nhập danh sách học sinh để bắt đầu.</p>}
        {names.length > 0 && left.length === 0 && <p className={muted}>Đã gọi hết danh sách.</p>}
      </FullscreenBox>

      <div className="space-y-4">
        <NamesField text={text} onChange={setText} count={names.length} />
        <SwitchRow checked={removePicked} onChange={setRemovePicked} label="Bỏ tên đã được gọi khỏi vòng quay" />
        {removePicked && picked.length > 0 && (
          <div className="space-y-2">
            <p className={muted}>Đã gọi: {picked.join(', ')}</p>
            <button type="button" onClick={() => setPicked([])} className={button('secondary', 'sm')}>
              Bắt đầu lại
            </button>
          </div>
        )}
      </div>
    </div>
  )
}

function Slice({ index, slice, name, count }: { index: number; slice: number; name: string; count: number }) {
  // Angles start at the top (12 o'clock) and go clockwise.
  const start = ((index * slice - 90) * Math.PI) / 180
  const end = (((index + 1) * slice - 90) * Math.PI) / 180
  const r = 98
  const large = slice > 180 ? 1 : 0
  const path = `M0 0 L${r * Math.cos(start)} ${r * Math.sin(start)} A${r} ${r} 0 ${large} 1 ${r * Math.cos(end)} ${r * Math.sin(end)} Z`
  // An odd count would put two slices of the same colour next to each other at the seam.
  const colorIndex = index === count - 1 && count % colors.length === 1 ? 1 : index % colors.length
  const mid = (index + 0.5) * slice - 90
  const fontSize = count > 30 ? 5 : count > 16 ? 7 : 9

  return (
    <g>
      <path d={path} fill={colors[colorIndex]} stroke="var(--color-surface)" strokeWidth="0.5" />
      <text
        transform={`rotate(${mid}) translate(92 0)`}
        textAnchor="end"
        dominantBaseline="middle"
        fill={textColors[colorIndex]}
        fontSize={fontSize}
        fontWeight="600"
      >
        {short(name)}
      </text>
    </g>
  )
}

function short(name: string) {
  return name.length > 16 ? `${name.slice(0, 15)}…` : name
}
