import { useMutation, useQuery } from '@tanstack/react-query'
import { useEffect, useId, useRef, useState, type ReactNode } from 'react'
import { Link } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { Switch } from '../components/form'
import { Icon } from '../components/Icon'
import { button, label, link, muted, select, textarea } from '../components/ui'
import { toolKeys, toolsApi } from './api'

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
      <ClassPicker onPick={onChange} />
    </div>
  )
}

/** Pro: fill the list from one of the teacher's classes instead of typing the names. */
function ClassPicker({ onPick }: { onPick: (text: string) => void }) {
  const { user } = useAuth()
  const id = useId()
  const [classId, setClassId] = useState('')
  const classes = useQuery({ queryKey: toolKeys.classes, queryFn: toolsApi.classes, enabled: !!user?.pro })
  const load = useMutation({
    mutationFn: toolsApi.students,
    onSuccess: (students) => onPick(students.map((s) => s.name).join('\n')),
  })

  if (!user) return null
  if (!user.pro) {
    return (
      <p className={muted}>
        <Icon name="star" className="inline size-4 text-primary" /> Gói Pro lấy được danh sách từ lớp của bạn.{' '}
        <Link to="/pricing" className={link}>
          Xem gói Pro
        </Link>
      </p>
    )
  }
  if (classes.data?.length === 0) return null

  return (
    <div className="flex flex-wrap items-center gap-2">
      <label htmlFor={id} className="sr-only">
        Chọn lớp để lấy danh sách
      </label>
      <select id={id} value={classId} onChange={(e) => setClassId(e.target.value)} className={select}>
        <option value="">Chọn lớp…</option>
        {classes.data?.map((c) => (
          <option key={c.id} value={c.id}>
            {c.name} ({c.studentCount} HS)
          </option>
        ))}
      </select>
      <button
        type="button"
        className={button('secondary', 'sm')}
        disabled={!classId || load.isPending}
        onClick={() => load.mutate(Number(classId))}
      >
        <Icon name="classes" />
        {load.isPending ? 'Đang lấy…' : 'Lấy từ lớp'}
      </button>
      {load.isError && <span className="text-sm text-danger">Không lấy được danh sách lớp.</span>}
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
