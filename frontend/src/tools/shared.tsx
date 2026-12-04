import { useEffect, useRef, useState, type ReactNode } from 'react'
import { Switch } from '../components/form'
import { Icon } from '../components/Icon'
import { button, label, textarea } from '../components/ui'

export function NamesField({ text, onChange, count }: { text: string; onChange: (text: string) => void; count: number }) {
  return (
    <div className="space-y-1.5">
      <label htmlFor="tool-names" className={label}>
        Danh sách học sinh <span className="font-normal text-ink-muted">({count} tên, mỗi dòng một tên)</span>
      </label>
      <textarea
        id="tool-names"
        value={text}
        onChange={(e) => onChange(e.target.value)}
        rows={8}
        placeholder={'Nguyễn Minh Anh\nTrần Bảo Ngọc\n...'}
        className={textarea}
      />
    </div>
  )
}

/** The shared Switch only has an aria-label; tools show the label next to it as well. */
export function SwitchRow({ checked, onChange, label: text }: { checked: boolean; onChange: (v: boolean) => void; label: string }) {
  return (
    <div className="flex items-center gap-3">
      <Switch checked={checked} onChange={onChange} label={text} />
      <span aria-hidden="true" className="text-sm text-ink">
        {text}
      </span>
    </div>
  )
}

/** Wraps a tool so it can fill the projector screen. */
export function FullscreenBox({ children, className = '' }: { children: ReactNode; className?: string }) {
  const ref = useRef<HTMLDivElement>(null)
  const [full, setFull] = useState(false)

  useEffect(() => {
    const onChange = () => setFull(document.fullscreenElement === ref.current)
    document.addEventListener('fullscreenchange', onChange)
    return () => document.removeEventListener('fullscreenchange', onChange)
  }, [])

  const toggle = () => {
    if (document.fullscreenElement) {
      void document.exitFullscreen()
    } else {
      void ref.current?.requestFullscreen?.()
    }
  }

  return (
    <div ref={ref} className={`relative bg-surface ${full ? 'grid place-items-center p-8' : ''} ${className}`}>
      <button
        type="button"
        onClick={toggle}
        className={`${button('ghost', 'sm')} absolute top-2 right-2 z-10`}
        title={full ? 'Thoát toàn màn hình' : 'Toàn màn hình'}
      >
        <Icon name={full ? 'close' : 'expand'} className="size-4" />
        <span className="sr-only">{full ? 'Thoát toàn màn hình' : 'Toàn màn hình'}</span>
      </button>
      {children}
    </div>
  )
}
