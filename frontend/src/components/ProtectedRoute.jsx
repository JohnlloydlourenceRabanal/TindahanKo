import React, { useEffect } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export function ProtectedRoute({ children, allowedRoles }) {
  const { user, isAuthenticated, loading, sessionExpired } = useAuth();
  const location = useLocation();
  const isRoleDenied = allowedRoles && user && !allowedRoles.includes(user.role);

  if (loading) {
    return (
      <div style={{ display: 'flex', justifyContent: 'center', alignItems: 'center', height: '100vh', fontFamily: 'sans-serif' }}>
        <p>Loading...</p>
      </div>
    );
  }

  if (!isAuthenticated) {
    const loginTarget = sessionExpired ? '/login?expired=1' : '/login';
    return <Navigate to={loginTarget} state={{ from: location }} replace />;
  }

  if (isRoleDenied) {
    return <Navigate to="/unauthorized" replace />;
  }

  return children;
}
