import React from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export function Unauthorized() {
  const { user, logout } = useAuth();
  const dashboardPath = user?.role === 'STORE_OWNER' ? '/owner/dashboard' : '/customer/dashboard';

  return (
    <div className="auth-container">
      <div className="auth-card" style={{ textAlign: 'center', maxWidth: '480px' }}>
        <div className="auth-header">
          <img
            src="/logo.png"
            alt="TindahanKo Logo"
            className="auth-logo-img"
            style={{ maxWidth: '200px', width: '100%', height: 'auto', maxHeight: '52px', objectFit: 'contain', margin: '0 auto 16px', display: 'block' }}
          />
          <div style={{ fontSize: '44px', fontWeight: '800', color: '#dc2626', lineHeight: 1.1, marginBottom: '8px' }}>
            403
          </div>
          <h2>Access Denied</h2>
          <p className="auth-subtitle" style={{ marginTop: '8px' }}>
            You do not have permission to access this resource with your current account role.
          </p>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '10px', marginTop: '20px' }}>
          <Link to={dashboardPath} className="btn btn-primary btn-block" style={{ textDecoration: 'none', textAlign: 'center' }}>
            Return to My Dashboard
          </Link>
          <button
            type="button"
            className="btn btn-secondary btn-block"
            onClick={logout}
          >
            Sign In with Another Account
          </button>
        </div>
      </div>
    </div>
  );
}
