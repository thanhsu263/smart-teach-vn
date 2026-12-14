import { Navigate, Outlet, useLocation } from 'react-router'
import { FullPageLoading } from '../components/states'
import { useAuth } from './auth-context'

/**
 * Protected routes: wait for session restore, then send anonymous users to /login. Someone who just
 * pressed "Đăng xuất" goes to the home page instead; an expired session still goes to /login.
 */
export function RequireAuth() {
  const { user, loading, signedOut } = useAuth()
  const location = useLocation()

  if (loading) return <FullPageLoading />
  if (!user && signedOut) return <Navigate to="/" replace />
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  return <Outlet />
}

/**
 * Login / register pages: signed-in users go straight to the app, or back to the page that sent them
 * to log in. This redirect runs as soon as the login sets the user, before the login page could.
 */
export function GuestOnly() {
  const { user, loading } = useAuth()
  const from = (useLocation().state as { from?: string } | null)?.from

  if (loading) return <FullPageLoading />
  if (user) return <Navigate to={from ?? '/dashboard'} replace />
  return <Outlet />
}

