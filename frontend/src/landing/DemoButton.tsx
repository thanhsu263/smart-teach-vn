import { useMutation } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { Link, useNavigate } from 'react-router'
import { useAuth } from '../auth/auth-context'
import { demoAccount } from '../auth/demo'

// Signs straight into the shared demo teacher. Without demo credentials (a local build) it is a link
// to the login page instead.
export function DemoButton({ className, children = 'Dùng tài khoản demo' }: { className: string; children?: ReactNode }) {
  const { login } = useAuth()
  const navigate = useNavigate()
  const demo = useMutation({
    mutationFn: () => login(demoAccount!),
    onSuccess: () => navigate('/dashboard', { replace: true }),
    // The login page shows the error and the server cold-start hint.
    onError: () => navigate('/login'),
  })

  if (!demoAccount) {
    return (
      <Link to="/login" className={className}>
        {children}
      </Link>
    )
  }
  return (
    <button type="button" className={className} onClick={() => demo.mutate()} disabled={demo.isPending}>
      {demo.isPending ? 'Đang mở lớp demo…' : children}
    </button>
  )
}
