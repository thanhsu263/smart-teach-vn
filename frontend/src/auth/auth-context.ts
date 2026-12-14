import { createContext, useContext } from 'react'
import type { User } from '../lib/types'

export interface LoginInput {
  email: string
  password: string
}

export interface RegisterInput extends LoginInput {
  fullName: string
}

export interface AuthState {
  user: User | null
  /** True until the first refresh call on page load has finished. */
  loading: boolean
  login: (input: LoginInput) => Promise<void>
  register: (input: RegisterInput) => Promise<void>
  /** Signs in with the ID token Google's button hands back; creates the account the first time. */
  loginWithGoogle: (credential: string) => Promise<void>
  logout: () => Promise<void>
  /** True after the user signed out themselves, so protected pages send them home instead of to /login. */
  signedOut: boolean
  /** After the user changed their own account, e.g. settings. */
  updateUser: (user: User) => void
}

export const AuthContext = createContext<AuthState | null>(null)

export function useAuth(): AuthState {
  const value = useContext(AuthContext)
  if (!value) throw new Error('useAuth must be used inside <AuthProvider>')
  return value
}
