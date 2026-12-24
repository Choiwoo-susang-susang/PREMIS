export type Role =
  | 'PM'
  | 'EXECUTIVE'
  | 'ACCOUNTANT'
  | 'ADMIN'

export interface User {
  username: string
  name: string | null
  email: string | null
  role: Role
}

export type AuthResult =
  | { status: 'ok', user: User }
  | { status: 'forbidden', user: null }

export type AuthContextValue = AuthResult & { logout: () => Promise<void> }
