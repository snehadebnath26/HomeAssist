import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth, getDashboardPath } from './contexts/auth.js'
import ForbiddenPage from './pages/ForbiddenPage.jsx'
import HomePage from './pages/HomePage.jsx'
import LoginPage from './pages/LoginPage.jsx'
import ResidentDashboard from './pages/ResidentDashboard.jsx'
import TechnicianDashboard from './pages/TechnicianDashboard.jsx'
import ProtectedRoute from './components/ProtectedRoute.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import RoleDashboard from './pages/RoleDashboard.jsx'

function App() {
  const { account } = useAuth()

  return (
    <Routes>
      <Route path="/" element={<HomePage />} />
      <Route
        path="/login"
        element={account ? <Navigate to={getDashboardPath(account.role)} replace /> : <LoginPage />}
      />
      <Route
        path="/register"
        element={account ? <Navigate to={getDashboardPath(account.role)} replace /> : <RegisterPage />}
      />
      <Route
        path="/resident"
        element={(
          <ProtectedRoute allowedRole="RESIDENT">
            <ResidentDashboard />
          </ProtectedRoute>
        )}
      />
      <Route
        path="/technician"
        element={(
          <ProtectedRoute allowedRole="TECHNICIAN">
            <TechnicianDashboard />
          </ProtectedRoute>
        )}
      />
      <Route
        path="/admin"
        element={(
          <ProtectedRoute allowedRole="ADMIN">
            <RoleDashboard role="ADMIN" />
          </ProtectedRoute>
        )}
      />
      <Route path="/forbidden" element={<ForbiddenPage />} />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}

export default App
