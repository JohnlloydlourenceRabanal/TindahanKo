import React from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export function NotFound() {
  const { isAuthenticated, user } = useAuth();
  const homePath = !isAuthenticated
    ? '/login'
    : user?.role === 'STORE_OWNER'
      ? '/owner/dashboard'
      : '/customer/dashboard';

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
          <div style={{ fontSize: '48px', fontWeight: '800', color: '#163C63', lineHeight: 1.1, marginBottom: '8px' }}>
            404
          </div>
          <h2>Page Not Found</h2>
          <p className="auth-subtitle" style={{ marginTop: '8px' }}>
            The page you requested does not exist or may have been moved. Please check the URL or return to TindahanKo.
          </p>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '10px', marginTop: '20px' }}>
          <Link to={homePath} className="btn btn-primary btn-block" style={{ textDecoration: 'none', textAlign: 'center' }}>
            {isAuthenticated ? 'Return to Dashboard' : 'Go to Sign In'}
          </Link>
          <Link to="/portal" className="btn btn-secondary btn-block" style={{ textDecoration: 'none', textAlign: 'center' }}>
            Open Customer Balance Portal
          </Link>
        </div>
      </div>
    </div>
  );
}
