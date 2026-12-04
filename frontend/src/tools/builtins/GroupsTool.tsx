import { useState } from 'react'
import { Icon } from '../../components/Icon'
import { button, card, input, label, muted, select } from '../../components/ui'
import { shuffled, useNames, useStoredState } from '../lib'
import { FullscreenBox, NamesField } from '../shared'

type Mode = 'count' | 'size'

/** Deal the shuffled names round-robin, so group sizes differ by at most one. */
function makeGroups(names: readonly string[], mode: Mode, value: number): string[][] {
  if (names.length === 0 || value < 1) return []
  const groupCount = mode === 'count' ? Math.min(value, names.length) : Math.ceil(names.length / value)
  const groups: string[][] = Array.from({ length: groupCount }, () => [])
  shuffled(names).forEach((name, i) => groups[i % groupCount].push(name))
  return groups
}

export default function GroupsTool() {
  const { text, setText, names } = useNames()
  const [mode, setMode] = useStoredState<Mode>('groups.mode', 'count')
  const [value, setValue] = useStoredState('groups.value', 4)
  const [groups, setGroups] = useStoredState<string[][]>('groups.result', [])
  const [copied, setCopied] = useState(false)

  const copy = async () => {
    const lines = groups.map((group, i) => `Nhóm ${i + 1}: ${group.join(', ')}`)
    await navigator.clipboard.writeText(lines.join('\n'))
    setCopied(true)
    setTimeout(() => setCopied(false), 2000)
  }

  return (
    <div className="grid gap-6 lg:grid-cols-[20rem_1fr]">
      <div className="space-y-4">
        <NamesField text={text} onChange={setText} count={names.length} />
        <div className="flex flex-wrap items-end gap-3">
          <div className="space-y-1.5">
            <label htmlFor="groups-mode" className={label}>
              Chia theo
            </label>
            <select id="groups-mode" value={mode} onChange={(e) => setMode(e.target.value as Mode)} className={select}>
              <option value="count">Số nhóm</option>
              <option value="size">Số người mỗi nhóm</option>
            </select>
          </div>
          <div className="w-24 space-y-1.5">
            <label htmlFor="groups-value" className={label}>
              {mode === 'count' ? 'Số nhóm' : 'Số người'}
            </label>
            <input
              id="groups-value"
              type="number"
              min={1}
              max={50}
              value={value}
              onChange={(e) => setValue(Math.max(1, Math.min(50, Number(e.target.value) || 1)))}
              className={input}
            />
          </div>
        </div>
        <button
          type="button"
          onClick={() => setGroups(makeGroups(names, mode, value))}
          disabled={names.length === 0}
          className={button()}
        >
          <Icon name="shuffle" />
          Chia nhóm
        </button>
      </div>

      <FullscreenBox className={`${card} min-h-64`}>
        {groups.length === 0 ? (
          <p className={`${muted} py-16 text-center`}>Nhập danh sách rồi bấm “Chia nhóm”.</p>
        ) : (
          <div className="w-full space-y-4">
            <ul className="grid gap-3 pr-10 sm:grid-cols-2 xl:grid-cols-3">
              {groups.map((group, i) => (
                <li key={i} className="rounded-md border border-border p-4">
                  <h2 className="mb-2 font-bold text-primary">
                    Nhóm {i + 1} <span className="font-normal text-ink-muted">({group.length})</span>
                  </h2>
                  <ul className="space-y-1 text-ink">
                    {group.map((name) => (
                      <li key={name}>{name}</li>
                    ))}
                  </ul>
                </li>
              ))}
            </ul>
            <button type="button" onClick={() => void copy()} className={button('secondary', 'sm')}>
              <Icon name={copied ? 'check' : 'copy'} className="size-4" />
              {copied ? 'Đã chép' : 'Chép kết quả'}
            </button>
          </div>
        )}
      </FullscreenBox>
    </div>
  )
}
