import type { InputHTMLAttributes, ReactNode } from 'react'
import { Link } from 'react-router'
import { button, input, label as labelClass } from './ui'

interface FieldProps extends InputHTMLAttributes<HTMLInputElement> {
  label: string
  error?: string
  hint?: string
}

/** Label + input + error. The error is linked with aria-describedby so screen readers read it. */
export function Field({ label, error, hint, id, ...props }: FieldProps) {
  const describedBy = error ? `${id}-error` : hint ? `${id}-hint` : undefined
  return (
    <div className="space-y-1.5">
      <label htmlFor={id} className={labelClass}>
        {label}
      </label>
      <input
        id={id}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        className={input}
        {...props}
      />
      {error ? (
        <p id={`${id}-error`} className="text-sm text-danger">
          {error}
        </p>
      ) : (
        hint && (
          <p id={`${id}-hint`} className="text-sm text-ink-muted">
            {hint}
          </p>
        )
      )}
    </div>
  )
}

export function Logo({ inverse = false, className = '' }: { inverse?: boolean; className?: string }) {
  return (
    <span className={`inline-flex items-center gap-2 font-bold ${inverse ? 'text-white' : 'text-brand'} ${className}`}>
      <span aria-hidden="true" className="grid size-8 place-items-center rounded-sm bg-primary text-white">
        S
      </span>
      SmartTeach
    </span>
  )
}

/**
 * White card centred on a soft background, logo above. Used by sign-in, sign-up and the student entry
 * pages; `homeLink` makes the logo a link back to the home page (teacher pages only, so a student in
 * the middle of a quiz is not sent away).
 */
export function AuthCard({
  title,
  description,
  children,
  footer,
  homeLink = false,
}: {
  title: string
  description?: ReactNode
  children: ReactNode
  footer?: ReactNode
  homeLink?: boolean
}) {
  const logo = <Logo className="text-lg" />
  return (
    <main className="flex min-h-screen flex-col items-center justify-center gap-6 bg-page bg-[radial-gradient(40rem_24rem_at_12%_0%,color-mix(in_srgb,var(--color-primary)_12%,transparent),transparent),radial-gradient(36rem_22rem_at_90%_100%,color-mix(in_srgb,var(--color-accent)_22%,transparent),transparent)] px-4 py-10">
      {homeLink ? (
        <Link to="/" aria-label="SmartTeach – trang chủ" className="rounded-sm">
          {logo}
        </Link>
      ) : (
        logo
      )}
      <div className="w-full max-w-md rounded-lg border border-border bg-surface p-6 shadow-float sm:p-8">
        <h1 className="text-2xl font-bold text-ink">{title}</h1>
        {description && <p className="mt-1 text-ink-muted">{description}</p>}
        <div className="mt-6">{children}</div>
      </div>
      {footer && <div className="text-center text-sm text-ink-muted">{footer}</div>}
    </main>
  )
}

export function SubmitButton({ pending, children }: { pending: boolean; children: ReactNode }) {
  return (
    <button type="submit" disabled={pending} className={`${button('primary')} w-full`}>
      {pending ? 'Đang xử lý…' : children}
    </button>
  )
}

export function FormError({ message }: { message?: string }) {
  if (!message) return null
  return (
    <p role="alert" className="rounded-sm border border-danger/30 bg-danger/5 px-3 py-2.5 text-sm text-danger">
      {message}
    </p>
  )
}

/** On/off control. The label is for screen readers; the visible text sits next to it on the page. */
export function Switch({
  checked,
  label,
  disabled,
  onChange,
}: {
  checked: boolean
  label: string
  disabled?: boolean
  onChange: (checked: boolean) => void
}) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      className={`relative inline-flex h-7 w-12 shrink-0 items-center rounded-full transition disabled:opacity-60 ${
        checked ? 'bg-primary' : 'bg-border-strong'
      }`}
    >
      <span
        className={`inline-block size-5 rounded-full bg-white shadow-rest transition ${
          checked ? 'translate-x-6' : 'translate-x-1'
        }`}
      />
    </button>
  )
}

/** Shown when a save is refused with 409 because the item was saved elsewhere (another tab). */
export function ConflictError({ message, onReload, reloading }: { message: string; onReload: () => void; reloading: boolean }) {
  return (
    <div
      role="alert"
      className="flex flex-wrap items-center justify-between gap-3 rounded-sm border border-danger/30 bg-danger/5 px-3 py-2.5 text-sm text-danger"
    >
      <span>{message}</span>
      <button type="button" className={button('secondary', 'sm')} onClick={onReload} disabled={reloading}>
        {reloading ? 'Đang tải…' : 'Tải lại'}
      </button>
    </div>
  )
}
