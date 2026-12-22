import { createContext, useContext } from 'react'
export const AuthContext = createContext(null)
export function useAuth() {
  return useContext(AuthContext)
}
export const homeFor = (account) =>
  account?.role === 'ADMIN' ? '/admin' : '/user'
