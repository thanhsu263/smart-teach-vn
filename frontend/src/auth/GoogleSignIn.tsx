import { useMutation, useQuery } from '@tanstack/react-query'
import { useEffect, useRef, useState } from 'react'
import { FormError } from '../components/form'
import { api, problemOf, tooManyRequestsMessage } from '../lib/api'
import { useAuth } from './auth-context'

/** The part of Google Identity Services this page uses. */
interface GoogleAccountsId {
  initialize(config: { client_id: string; callback: (response: { credential: string }) => void }): void
  renderButton(parent: HTMLElement, options: Record<string, string | number>): void
}

declare global {
  interface Window {
    google?: { accounts: { id: GoogleAccountsId } }
  }
}

let scriptLoad: Promise<GoogleAccountsId> | undefined

/** Google's script is loaded only on the pages that show the button, and only once. */
function loadGoogleScript(): Promise<GoogleAccountsId> {
  scriptLoad ??= new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.src = 'https://accounts.google.com/gsi/client'
    script.async = true
    script.onload = () => (window.google ? resolve(window.google.accounts.id) : reject(new Error('No Google')))
    script.onerror = () => {
      scriptLoad = undefined
      reject(new Error('Google script blocked'))
    }
    document.head.append(script)
  })
  return scriptLoad
}

function errorMessage(error: unknown): string {
  const problem = problemOf(error)
  switch (problem?.status) {
    case 401:
      return 'Google chưa xác minh được tài khoản này, hãy thử lại'
    case 409:
      return problem.detail?.startsWith('This email')
        ? 'Email này đã gắn với một tài khoản Google khác'
        : 'Đang đăng nhập, vui lòng thử lại'
    case 503:
      return 'Tạm thời không đăng nhập bằng Google được, hãy dùng email và mật khẩu'
    default:
      return tooManyRequestsMessage(error) ?? 'Có lỗi xảy ra, vui lòng thử lại'
  }
}

/**
 * "Sign in with Google" followed by an "or" line. Shows nothing when the server has no Google client ID
 * or the browser blocks Google's script, so the email form keeps working on its own.
 */
export function GoogleSignIn({ text, onSignedIn }: { text: 'signin_with' | 'signup_with'; onSignedIn: () => void }) {
  const { loginWithGoogle } = useAuth()
  const container = useRef<HTMLDivElement>(null)
  const [blocked, setBlocked] = useState(false)
  const { data: clientId } = useQuery({
    queryKey: ['auth-providers'],
    queryFn: async () => (await api.get<{ googleClientId: string | null }>('/api/auth/providers')).data.googleClientId,
    staleTime: Infinity,
  })
  const { mutate, error, isPending } = useMutation({ mutationFn: loginWithGoogle, onSuccess: onSignedIn })

  useEffect(() => {
    if (!clientId) return
    let cancelled = false
    loadGoogleScript()
      .then((google) => {
        if (cancelled || !container.current) return
        google.initialize({ client_id: clientId, callback: (response) => mutate(response.credential) })
        google.renderButton(container.current, {
          type: 'standard',
          theme: 'outline',
          size: 'large',
          text,
          locale: 'vi',
          width: Math.min(container.current.offsetWidth, 400),
        })
      })
      .catch(() => setBlocked(true))
    return () => {
      cancelled = true
    }
  }, [clientId, text, mutate])

  if (!clientId || blocked) return null

  return (
    <div className="mb-4 space-y-4">
      <FormError message={error ? errorMessage(error) : undefined} />
      <div ref={container} className="flex min-h-10 justify-center" aria-busy={isPending} />
      <p className="flex items-center gap-3 text-sm text-ink-muted before:h-px before:flex-1 before:bg-border after:h-px after:flex-1 after:bg-border">
        hoặc dùng email
      </p>
    </div>
  )
}
