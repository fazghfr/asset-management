import { Navigate, Route, Routes } from 'react-router'
import { useAuth, homeFor } from './auth/context'
import { DashboardPage } from './pages/DashboardPage'
import { LoginPage } from './pages/LoginPage'
import { ErrorNotice } from './components/ui'

function RoleRoute({ role }) {
  const { account } = useAuth()
  if (!account) return <Navigate to="/login" replace />
  if (account.role !== role) return <Navigate to={homeFor(account)} replace />
  return <DashboardPage key={account.id + role} />
}
export default function App() {
  const { account, loading, error, restore } = useAuth()
  if (loading)
    return (
      <main className="session-screen" role="status">
        Memuat sesi…
      </main>
    )
  if (error)
    return (
      <main className="session-screen">
        <ErrorNotice error={error} />
        <button className="btn" onClick={restore}>
          Coba lagi
        </button>
      </main>
    )
  return (
    <>
      <a className="skip-link" href="#main">
        Lewati ke konten
      </a>
      <Routes>
        <Route
          path="/login"
          element={
            account ? (
              <Navigate to={homeFor(account)} replace />
            ) : (
              <LoginPage key="login" />
            )
          }
        />
        <Route
          path="/register"
          element={
            account ? (
              <Navigate to={homeFor(account)} replace />
            ) : (
              <LoginPage key="register" register />
            )
          }
        />
        <Route path="/admin" element={<RoleRoute role="ADMIN" />} />
        <Route path="/user" element={<RoleRoute role="USER" />} />
        <Route
          path="*"
          element={
            <Navigate to={account ? homeFor(account) : '/login'} replace />
          }
        />
      </Routes>
    </>
  )
}
