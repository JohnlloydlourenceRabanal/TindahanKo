import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { authApi } from '../api/auth';

export function ForgotPassword() {
  const navigate = useNavigate();

  // Step 1: Identity Verification | Step 2: Enter Code & Reset Password | Step 3: Success
  const [step, setStep] = useState(1);

  // Identity Verification Form Fields (Email-only recovery)
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [fullName, setFullName] = useState('');

  // Password Reset Form Fields
  const [token, setToken] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);

  // UI State
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [successInfo, setSuccessInfo] = useState(null);

  const handleRequestToken = async (e) => {
    e.preventDefault();
    setError('');

    if (!username.trim() || !email.trim() || !fullName.trim()) {
      setError('Please provide your Username, Registered Email Address, and Full Name for identity verification.');
      return;
    }

    const emailPattern = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailPattern.test(email.trim())) {
      setError('Please enter a valid email address (e.g. akosirabanal@gmail.com).');
      return;
    }

    setLoading(true);
    try {
      const res = await authApi.forgotPassword({
        username: username.trim(),
        fullName: fullName.trim(),
        email: email.trim(),
        method: 'email',
      });
      setSuccessInfo(res);
      setToken('');
      setStep(2);
    } catch (err) {
      setError(err.message || 'Identity verification failed. Please verify your account details.');
    } finally {
      setLoading(false);
    }
  };

  const handleResetPassword = async (e) => {
    e.preventDefault();
    setError('');

    if (!token.trim()) {
      setError('Please enter the verification code sent to your registered email address.');
      return;
    }

    if (newPassword.length < 8) {
      setError('New password must be at least 8 characters long.');
      return;
    }

    if (newPassword !== confirmPassword) {
      setError('New password and confirmation do not match.');
      return;
    }

    setLoading(true);
    try {
      await authApi.resetPassword({
        token: token.trim().toUpperCase(),
        newPassword,
        confirmPassword,
      });
      setStep(3);
    } catch (err) {
      setError(err.message || 'Failed to reset password. Please check your verification code.');
    } finally {
      setLoading(false);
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
          <h2>{step === 3 ? 'Password Reset Complete' : 'Reset Your Password'}</h2>
          <p className="auth-subtitle">
            {step === 1 && 'Verify your identity to receive a secure recovery code via Gmail'}
            {step === 2 && 'Enter the verification code sent to your Gmail to set a new password'}
            {step === 3 && 'Your account credentials have been securely updated with BCrypt hashing'}
          </p>
        </div>

        {error && (
          <div className="alert alert-error" role="alert">
            <span>{error}</span>
          </div>
        )}

        {/* STEP 1: Email Identity Verification */}
        {step === 1 && (
          <form onSubmit={handleRequestToken} className="auth-form">
            <div className="form-group">
              <label htmlFor="username">Account Username *</label>
              <input
                id="username"
                type="text"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="e.g. admin or customer_ana"
                required
                autoFocus
              />
            </div>

            <div className="form-group">
              <label htmlFor="email">Registered Email Address *</label>
              <input
                id="email"
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="e.g. akosirabanal@gmail.com"
                required
              />
              <span className="field-hint">A single-use verification code will be sent to this Gmail address.</span>
            </div>

            <div className="form-group">
              <label htmlFor="fullName">Registered Full Name *</label>
              <input
                id="fullName"
                type="text"
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="e.g. John Lloyd Lourence Rabanal"
                required
              />
              <span className="field-hint">
                Multi-factor identity verification ensures only legitimate account owners can request password recovery.
              </span>
            </div>

            <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
              {loading ? 'Verifying Identity...' : 'Verify Identity & Send Code'}
            </button>

            <div className="auth-footer">
              Remembered your password?{' '}
              <Link to="/login" className="auth-link">
                Back to Sign In
              </Link>
            </div>
          </form>
        )}

        {/* STEP 2: Enter Token & Set New Password */}
        {step === 2 && (
          <form onSubmit={handleResetPassword} className="auth-form">
            <div className="alert alert-success" style={{ marginBottom: '20px', alignItems: 'flex-start' }}>
              <div>
                <strong>Identity Verified!</strong>
                <div style={{ marginTop: '4px', fontSize: '0.9rem' }}>
                  {successInfo?.liveEmailSent ? (
                    <span>Verification code sent to your Gmail (<strong>{successInfo?.maskedEmail}</strong>). Please check your inbox or spam!</span>
                  ) : (
                    <span>External email service is in fallback mode — verification code for <strong>{successInfo?.maskedEmail}</strong> was safely generated via server fallback.</span>
                  )}
                </div>
                <div style={{ fontSize: '0.8rem', marginTop: '6px', opacity: 0.9 }}>
                  Code is single-use and expires in {successInfo?.expiresInMinutes || 15} minutes.
                </div>
              </div>
            </div>

            <div className="form-group">
              <label htmlFor="token">Verification Code *</label>
              <input
                id="token"
                type="text"
                value={token}
                onChange={(e) => setToken(e.target.value)}
                placeholder="Enter 8-character code (e.g. TK-XXXXXXXX)"
                required
                autoFocus
              />
              <span className="field-hint">
                Enter the 8-character code received at {successInfo?.maskedEmail || 'your Gmail address'}.
              </span>
            </div>

            <div className="form-group">
              <label htmlFor="newPassword">New Password *</label>
              <div className="password-input-wrapper">
                <input
                  id="newPassword"
                  type={showPassword ? 'text' : 'password'}
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  placeholder="Minimum 8 characters"
                  required
                  minLength={8}
                />
                <button
                  type="button"
                  className="btn-toggle-pw"
                  onClick={() => setShowPassword(!showPassword)}
                  title={showPassword ? 'Hide password' : 'Show password'}
                >
                  {showPassword ? 'Hide' : 'Show'}
                </button>
              </div>
            </div>

            <div className="form-group">
              <label htmlFor="confirmPassword">Confirm New Password *</label>
              <input
                id="confirmPassword"
                type={showPassword ? 'text' : 'password'}
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                placeholder="Re-enter new password"
                required
              />
              {confirmPassword && newPassword !== confirmPassword && (
                <span className="field-error">Passwords do not match</span>
              )}
            </div>

            <button
              type="submit"
              className="btn btn-primary btn-block"
              disabled={loading || (confirmPassword && newPassword !== confirmPassword)}
            >
              {loading ? 'Resetting Password...' : 'Confirm & Save Password'}
            </button>

            <div className="auth-footer">
              <button
                type="button"
                className="btn-link"
                onClick={() => { setStep(1); setError(''); setToken(''); }}
              >
                ← Back to Identity Verification
              </button>
            </div>
          </form>
        )}

        {/* STEP 3: Success Screen */}
        {step === 3 && (
          <div className="reset-success-box">
            <div className="success-icon-badge">OK</div>
            <h3>Password Reset Successfully!</h3>
            <p>
              Your new password is now active and hashed with BCrypt. You can proceed to sign in with your updated credentials.
            </p>
            <button
              onClick={() => navigate('/login')}
              className="btn btn-primary btn-block"
              style={{ marginTop: '20px' }}
            >
              Sign In Now
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
