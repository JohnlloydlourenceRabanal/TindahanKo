import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ProtectedRoute } from './components/ProtectedRoute';
import { Login } from './pages/Login';
import { Register } from './pages/Register';
import { ForgotPassword } from './pages/ForgotPassword';
import { Profile } from './pages/Profile';
import { OwnerDashboard } from './pages/OwnerDashboard';
import { CustomerDashboard } from './pages/CustomerDashboard';
import { Inventory } from './pages/Inventory';
import { PointOfSale } from './pages/PointOfSale';
import { CustomerLedger } from './pages/CustomerLedger';
import { AnalyticsReports } from './pages/AnalyticsReports';
import { CustomerPortal } from './pages/CustomerPortal';
import { Unauthorized } from './pages/Unauthorized';
import { NotFound } from './pages/NotFound';
import './styles/index.css';

function RootRedirect() {
  const { user, isAuthenticated, loading } = useAuth();

  if (loading) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', height: '100vh', fontFamily: 'sans-serif' }}>
        <p>Loading TindahanKo...</p>
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  if (user?.role === 'STORE_OWNER') {
    return <Navigate to="/owner/dashboard" replace />;
  }

  return <Navigate to="/customer/dashboard" replace />;
}

export function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/" element={<RootRedirect />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/forgot-password" element={<ForgotPassword />} />

          {/* Public Customer Balance Portal by Mobile Number (FR-017..FR-020) */}
          <Route path="/portal" element={<CustomerPortal />} />

          {/* Protected Profile & Password Management (Both Roles) */}
          <Route
            path="/profile"
            element={
              <ProtectedRoute allowedRoles={['STORE_OWNER', 'CUSTOMER']}>
                <Profile />
              </ProtectedRoute>
            }
          />

          {/* Protected Store Owner Routes */}
          <Route
            path="/owner/dashboard"
            element={
              <ProtectedRoute allowedRoles={['STORE_OWNER']}>
                <OwnerDashboard />
              </ProtectedRoute>
            }
          />
          <Route
            path="/owner/inventory"
            element={
              <ProtectedRoute allowedRoles={['STORE_OWNER']}>
                <Inventory />
              </ProtectedRoute>
            }
          />
          <Route
            path="/owner/pos"
            element={
              <ProtectedRoute allowedRoles={['STORE_OWNER']}>
                <PointOfSale />
              </ProtectedRoute>
            }
          />
          <Route
            path="/owner/ledger"
            element={
              <ProtectedRoute allowedRoles={['STORE_OWNER']}>
                <CustomerLedger />
              </ProtectedRoute>
            }
          />
          <Route
            path="/owner/analytics"
            element={
              <ProtectedRoute allowedRoles={['STORE_OWNER']}>
                <AnalyticsReports />
              </ProtectedRoute>
            }
          />

          {/* Protected Store Customer Dashboard */}
          <Route
            path="/customer/dashboard"
            element={
              <ProtectedRoute allowedRoles={['CUSTOMER']}>
                <CustomerDashboard />
              </ProtectedRoute>
            }
          />

          <Route path="/unauthorized" element={<Unauthorized />} />
          <Route path="*" element={<NotFound />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;
