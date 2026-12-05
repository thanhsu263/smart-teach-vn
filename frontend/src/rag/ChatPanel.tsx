import { useMutation } from '@tanstack/react-query'
import { useEffect, useId, useRef, useState, type FormEvent, type KeyboardEvent, type ReactNode } from 'react'
import { Icon } from '../components/Icon'
import { Spinner } from '../components/states'
import { button, textarea } from '../components/ui'
import { chatErrorMessage, MAX_QUESTION_CHARS, type ChatAnswer, type ChatMessage, type Source } from './api'

interface Turn extends ChatMessage {
  sources?: Source[]
}

/**
 * A conversation with one of the assistants. The whole conversation lives in this component; each
 * question sends the latest messages, since the server keeps no history.
 */
export function ChatPanel({
  ask,
  intro,
  suggestions = [],
  placeholder,
  disabled = false,
  className = '',
}: {
  ask: (messages: ChatMessage[]) => Promise<ChatAnswer>
  intro: ReactNode
  suggestions?: string[]
  placeholder: string
  disabled?: boolean
  className?: string
}) {
  const [turns, setTurns] = useState<Turn[]>([])
  const [question, setQuestion] = useState('')
  const endRef = useRef<HTMLDivElement>(null)
  const inputId = useId()

  const send = useMutation({
    mutationFn: (messages: ChatMessage[]) => ask(messages),
    onSuccess: (reply) => setTurns((t) => [...t, { role: 'assistant', content: reply.answer, sources: reply.sources }]),
    // Drop the unanswered question, so the messages keep alternating, and put it back in the box.
    onError: (_error, messages) => {
      setQuestion(messages.at(-1)?.content ?? '')
      setTurns((t) => t.slice(0, -1))
    },
  })

  // A block body: newer browsers return a promise from scrollIntoView, which React would take for a cleanup.
  useEffect(() => {
    endRef.current?.scrollIntoView({ block: 'end' })
  }, [turns, send.isPending])

  const submit = (text: string) => {
    const content = text.trim()
    if (!content || send.isPending || disabled) return
    const next: Turn[] = [...turns, { role: 'user', content }]
    setTurns(next)
    setQuestion('')
    send.mutate(next.map(({ role, content }) => ({ role, content })))
  }

  const onSubmit = (e: FormEvent) => {
    e.preventDefault()
    submit(question)
  }

  // Enter sends, Shift+Enter starts a new line, as in most chat apps.
  const onKeyDown = (e: KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault()
      submit(question)
    }
  }

  return (
    <div className={`flex min-h-0 flex-col ${className}`}>
      <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4" aria-live="polite">
        <div className="text-sm text-ink-muted">{intro}</div>
        {turns.length === 0 && suggestions.length > 0 && (
          <div className="flex flex-wrap gap-2">
            {suggestions.map((s) => (
              <button
                key={s}
                type="button"
                disabled={disabled}
                onClick={() => submit(s)}
                className="rounded-full border border-border bg-page px-3 py-1.5 text-left text-sm text-ink hover:border-primary hover:text-primary disabled:opacity-50"
              >
                {s}
              </button>
            ))}
          </div>
        )}
        {turns.map((turn, i) => (turn.role === 'user' ? <Question key={i} text={turn.content} /> : <Answer key={i} turn={turn} />))}
        {send.isPending && (
          <p role="status" className="flex items-center gap-2 text-sm text-ink-muted">
            <Spinner className="size-4" /> Đang tìm trong tài liệu…
          </p>
        )}
        {send.isError && (
          <p role="alert" className="rounded-sm bg-danger/10 px-3 py-2 text-sm text-danger">
            {chatErrorMessage(send.error)}
          </p>
        )}
        <div ref={endRef} />
      </div>

      <form onSubmit={onSubmit} className="flex items-end gap-2 border-t border-border p-3">
        <label className="sr-only" htmlFor={inputId}>
          Câu hỏi
        </label>
        <textarea
          id={inputId}
          rows={2}
          maxLength={MAX_QUESTION_CHARS}
          value={question}
          disabled={disabled}
          placeholder={placeholder}
          onChange={(e) => setQuestion(e.target.value)}
          onKeyDown={onKeyDown}
          className={`${textarea} min-h-12 flex-1 resize-none`}
        />
        <button
          type="submit"
          aria-label="Gửi câu hỏi"
          disabled={disabled || send.isPending || !question.trim()}
          className={`${button('primary')} px-3.5`}
        >
          <Icon name="send" />
        </button>
      </form>
    </div>
  )
}

function Question({ text }: { text: string }) {
  return (
    <p className="ml-8 rounded-md rounded-br-none bg-primary px-3 py-2 whitespace-pre-wrap text-white">
      <span className="sr-only">Bạn hỏi: </span>
      {text}
    </p>
  )
}

function Answer({ turn }: { turn: Turn }) {
  return (
    <div className="mr-4 space-y-2">
      <p className="rounded-md rounded-bl-none bg-page px-3 py-2 whitespace-pre-wrap text-ink">
        <span className="sr-only">Trợ lý trả lời: </span>
        {withCitations(plain(turn.content))}
      </p>
      {turn.sources && turn.sources.length > 0 && (
        <details className="text-sm">
          <summary className="cursor-pointer rounded-sm font-semibold text-primary">
            Nguồn ({turn.sources.length})
          </summary>
          <ol className="mt-2 space-y-2">
            {turn.sources.map((s) => (
              <li key={s.number} className="rounded-sm border border-border p-2">
                <p className="font-semibold text-ink">
                  [{s.number}] {s.title}
                </p>
                <p className="mt-1 text-ink-muted">{plain(s.excerpt)}</p>
              </li>
            ))}
          </ol>
        </details>
      )}
    </div>
  )
}

/** The guide and many documents are Markdown; drop the heading and bold marks the app does not render. */
function plain(text: string) {
  return text.replace(/^#{1,6}\s+/gm, '').replaceAll('**', '')
}

/** Shows the [1], [2] markers of an answer as small badges; the sources list below explains them. */
function withCitations(text: string) {
  return text.split(/(\[\d+\])/).map((part, i) =>
    /^\[\d+\]$/.test(part) ? (
      <sup key={i} className="mx-0.5 rounded-sm bg-primary-tint px-1 text-xs font-semibold text-primary-deep">
        {part.slice(1, -1)}
      </sup>
    ) : (
      part
    ),
  )
}
