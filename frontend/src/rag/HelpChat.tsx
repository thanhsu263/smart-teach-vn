import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Icon } from '../components/Icon'
import { button } from '../components/ui'
import { ChatPanel } from './ChatPanel'
import { ragApi, ragKeys } from './api'

const suggestions = ['Làm sao cấp lại mã cho học sinh?', 'Chơi quiz trực tiếp thế nào?', 'Gói Pro có gì?']

/**
 * The help bot's button in the corner of the teacher pages. It answers from the app's guide only.
 * Hidden when the server has no assistant configured. The panel stays mounted while closed, so the
 * conversation survives closing and reopening it.
 */
export function HelpChat() {
  const [open, setOpen] = useState(false)
  const status = useQuery({ queryKey: ragKeys.helpStatus, queryFn: ragApi.helpStatus, staleTime: Infinity })

  if (!status.data?.enabled) return null

  return (
    <>
      <section
        id="help-chat"
        aria-label="Trợ lý hướng dẫn"
        hidden={!open}
        className="fixed right-4 bottom-20 z-30 flex h-[min(32rem,calc(100vh-7rem))] w-[min(24rem,calc(100vw-2rem))] flex-col rounded-md border border-border bg-surface shadow-raised"
      >
        <header className="flex items-center justify-between border-b border-border px-4 py-2">
          <h2 className="font-semibold text-ink">Trợ lý hướng dẫn</h2>
          <button
            type="button"
            aria-label="Đóng trợ lý"
            onClick={() => setOpen(false)}
            className="grid size-10 place-items-center rounded-sm text-ink hover:bg-primary-tint"
          >
            <Icon name="close" />
          </button>
        </header>
        <ChatPanel
          className="flex-1"
          ask={ragApi.askHelp}
          suggestions={suggestions}
          placeholder="Hỏi cách dùng SmartTeach…"
          intro="Mình trả lời theo hướng dẫn sử dụng SmartTeach. Câu trả lời có thể chưa đầy đủ, hãy xem nguồn đi kèm."
        />
      </section>
      <button
        type="button"
        aria-expanded={open}
        aria-controls="help-chat"
        onClick={() => setOpen((o) => !o)}
        className={`${button('primary')} fixed right-4 bottom-4 z-30 rounded-full shadow-raised`}
      >
        <Icon name={open ? 'close' : 'chat'} />
        <span className="hidden sm:inline">Trợ lý</span>
        <span className="sr-only sm:hidden">Trợ lý hướng dẫn</span>
      </button>
    </>
  )
}
