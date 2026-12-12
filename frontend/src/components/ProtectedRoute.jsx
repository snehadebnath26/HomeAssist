import { Navigate } from 'react-router-dom'
import { useAuth } from '../contexts/auth.js'

function ProtectedRoute({ allowedRole, children }) {
  const { account } = useAuth()

  if (!account) {
    return <Navigate to="/login" replace />
  }
  if (account.role !== allowedRole) {
    return <Navigate to="/" replace />
  }

  return children
}

export default ProtectedRoute
