import { Navigate, Route, Routes } from 'react-router'
import { PreviewLayout } from './components/PreviewLayout'
import { DashboardPage } from './pages/DashboardPage'
import { LoginPage } from './pages/LoginPage'

export default function App() {
  return (
    <Routes>
      <Route element={<PreviewLayout />}>
        <Route path="/login" element={<LoginPage />} />
        <Route
          path="/admin"
          element={<DashboardPage key="admin" role="ADMIN" />}
        />
        <Route
          path="/user"
          element={<DashboardPage key="user" role="USER" />}
        />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Route>
    </Routes>
  )
}
