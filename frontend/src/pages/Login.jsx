import React, { useState } from 'react';
import { Link, useNavigate, useLocation, useSearchParams } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';

export function Login() {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const { login, sessionExpired, clearSessionExpired } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const isExpiredNotice = sessionExpired || searchParams.get('expired') === '1';

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (!username.trim() || !password) {
      setError('Please provide both username and password.');
      return;
    }

    setSubmitting(true);
    try {
      const user = await login(username.trim(), password);
      const defaultPath = user.role === 'STORE_OWNER' ? '/owner/dashboard' : '/customer/dashboard';
      const fromPath = location.state?.from?.pathname;
      const isAllowedFromPath =
        fromPath &&
        !['/login', '/register', '/forgot-password', '/unauthorized'].includes(fromPath) &&
        !(user.role === 'STORE_OWNER' && fromPath.startsWith('/customer')) &&
        !(user.role === 'CUSTOMER' && fromPath.startsWith('/owner'));
      const redirectPath = isAllowedFromPath ? fromPath : defaultPath;
      navigate(redirectPath, { replace: true });
    } catch (err) {
      setError(err.message || 'Invalid username or password.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-container">
      <div className="auth-card">
        <div className="auth-header">
          <img
            src="/logo.png"
            alt="TindahanKo Logo"
            className="auth-logo-img"
            style={{ maxWidth: '210px', width: '100%', height: 'auto', maxHeight: '54px', objectFit: 'contain', margin: '0 auto 16px', display: 'block' }}
          />
          <h2>Sign In</h2>
          <p className="auth-subtitle">Sari-Sari Store Inventory & Credit Management</p>
        </div>

        {isExpiredNotice && !error && (
          <div className="alert alert-error" role="alert" onClick={clearSessionExpired}>
            <span>Your session has expired. Please sign in again to continue.</span>
          </div>
        )}

        {error && (
          <div className="alert alert-error" role="alert">
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="auth-form" noValidate>
          <div className="form-group">
            <label htmlFor="username">Username</label>
            <input
              id="username"
              type="text"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="e.g. maria_santos"
              autoComplete="username"
              required
              disabled={submitting}
            />
          </div>

          <div className="form-group">
            <div className="label-with-link">
              <label htmlFor="password">Password</label>
              <Link to="/forgot-password" className="auth-forgot-link">
                Forgot password?
              </Link>
            </div>
            <input
              id="password"
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••••"
              autoComplete="current-password"
              required
              disabled={submitting}
            />
          </div>

          <button type="submit" className="btn btn-primary btn-block" disabled={submitting}>
            {submitting ? 'Authenticating...' : 'Sign In'}
          </button>
        </form>

        <div className="auth-footer">
          <p>
            Don't have an account yet?{' '}
            <Link to="/register" className="auth-link">
              Create an account
            </Link>
          </p>
          <p style={{ marginTop: '10px' }}>
            Customer?{' '}
            <Link to="/portal" className="auth-link">
              Check Utang Balance via Mobile Number
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
