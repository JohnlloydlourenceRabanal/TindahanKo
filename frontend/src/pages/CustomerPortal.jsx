import { useState } from 'react';
import { Link } from 'react-router-dom';
import { storeApi, formatPhp, formatDate, formatDateTime } from '../api/store';

export function CustomerPortal() {
  const [mobileNumber, setMobileNumber] = useState('');
  const [portalData, setPortalData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleLookup = async (e) => {
    e.preventDefault();
    setError('');
    setPortalData(null);

    const clean = mobileNumber.trim();
    if (!/^(09|\+639)\d{9}$/.test(clean)) {
      setError('Please enter a valid 11-digit Philippine mobile number (e.g., 09205556677).');
      return;
    }

    setLoading(true);
    try {
      const data = await storeApi.lookupPublicBalance(clean);
      setPortalData(data);
    } catch (err) {
      setError(err.message || 'Unable to find a balance record for this mobile number.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="dashboard-layout" style={{ minHeight: '100vh' }}>
      <header className="navbar">
        <div className="navbar-container">
          <div className="navbar-brand">
            <Link to="/portal" className="brand-logo">
              <img
                src="/logo.png"
                alt="TindahanKo"
                style={{ height: '32px', width: 'auto', objectFit: 'contain', display: 'block' }}
              />
            </Link>
            <span className="brand-badge">Customer Balance Portal</span>
          </div>
          <div className="navbar-user">
            <Link to="/login" className="btn btn-primary btn-sm">
              Sign In
            </Link>
          </div>
        </div>
      </header>

      <main className="dashboard-content" style={{ maxWidth: '900px' }}>
        <div className="section-card">
          <h1 style={{ fontSize: '22px', marginBottom: '6px' }}>Check Your Store Utang Balance</h1>
          <p className="dashboard-subtext" style={{ marginBottom: '18px' }}>
            Enter your registered 11-digit Philippine mobile number to view your live credit balance, due date, itemized purchases, and payment history.
          </p>

          <form onSubmit={handleLookup} className="toolbar" style={{ marginBottom: 0 }}>
            <div className="toolbar-search">
              <input
                type="tel"
                required
                placeholder="Enter 11-digit Philippine mobile number (e.g., 09205556677)"
                value={mobileNumber}
                onChange={(e) => setMobileNumber(e.target.value)}
                aria-label="Registered Philippine mobile number"
              />
            </div>
            <button type="submit" className="btn btn-primary" disabled={loading}>
              {loading ? 'Looking up...' : 'Check Balance'}
            </button>
          </form>

          {error && (
            <div className="alert alert-error" role="alert" style={{ marginTop: '14px', marginBottom: 0 }}>
              <span>⚠️ {error}</span>
            </div>
          )}
        </div>

        {portalData && (
          <>
            {/* FR-018: Balance, Credit Limit, Due Date, Payment Status */}
            <div className="stats-grid">
              <div className="stat-card stat-highlight">
                <div className="stat-icon">💳</div>
                <div className="stat-info">
                  <span className="stat-label">Current Utang Balance</span>
                  <span className="stat-value text-danger">
                    {formatPhp(portalData.customer.currentBalance)}
                  </span>
                </div>
              </div>
              <div className="stat-card">
                <div className="stat-icon">🛡️</div>
                <div className="stat-info">
                  <span className="stat-label">Assigned Credit Limit</span>
                  <span className="stat-value">{formatPhp(portalData.customer.creditLimit)}</span>
                </div>
              </div>
              <div className="stat-card">
                <div className="stat-icon">📅</div>
                <div className="stat-info">
                  <span className="stat-label">Assigned Due Date</span>
                  <span className={`stat-value ${portalData.customer.overdue ? 'text-danger' : ''}`}>
                    {formatDate(portalData.customer.dueDate)}
                  </span>
                </div>
              </div>
              <div className="stat-card">
                <div className="stat-icon">✅</div>
                <div className="stat-info">
                  <span className="stat-label">Payment Status</span>
                  <span className="stat-value">{portalData.customer.paymentStatus}</span>
                </div>
              </div>
            </div>

            <div className="section-card">
              <h3>Borrower Profile: {portalData.customer.fullName}</h3>
              <p className="dashboard-subtext" style={{ marginBottom: '12px' }}>
                Mobile: <strong>{portalData.customer.mobileNumber}</strong> • Available Credit:{' '}
                <strong>{formatPhp(portalData.customer.availableCredit)}</strong>
                {portalData.customer.overdue && (
                  <span className="badge badge-danger" style={{ marginLeft: '10px' }}>
                    Overdue Account
                  </span>
                )}
              </p>

              {/* FR-019: Itemized breakdown of unpaid and past credit purchases */}
              <h4 style={{ marginTop: '16px', marginBottom: '10px', color: 'var(--primary)' }}>
                Itemized Credit Purchases ({portalData.creditPurchases.length})
              </h4>
              {portalData.creditPurchases.length === 0 ? (
                <div className="empty-state">No credit purchases recorded for this account.</div>
              ) : (
                portalData.creditPurchases.map((tx) => (
                  <div key={tx.transactionId} className="purchase-card">
                    <div className="purchase-card-header">
                      <div>
                        <strong>Purchase #{tx.transactionId}</strong> • {formatDateTime(tx.createdAt)}
                      </div>
                      <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
                        <span
                          className={`badge ${
                            tx.status === 'PAID'
                              ? 'badge-success'
                              : tx.status === 'PARTIALLY_PAID'
                              ? 'badge-warning'
                              : 'badge-danger'
                          }`}
                        >
                          {tx.status.replace('_', ' ')}
                        </span>
                        <strong>{formatPhp(tx.totalAmount)}</strong>
                      </div>
                    </div>
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>Product</th>
                          <th className="text-center">Quantity</th>
                          <th className="text-right">Unit Price</th>
                          <th className="text-right">Subtotal</th>
                        </tr>
                      </thead>
                      <tbody>
                        {tx.items.map((item) => (
                          <tr key={item.itemId}>
                            <td>{item.productName}</td>
                            <td className="text-center">{item.quantity}</td>
                            <td className="text-right">{formatPhp(item.unitPrice)}</td>
                            <td className="text-right fw-bold">{formatPhp(item.subtotal)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                ))
              )}
            </div>

            {/* FR-020: Payment History */}
            <div className="section-card">
              <h3>Payment History ({portalData.payments.length})</h3>
              {portalData.payments.length === 0 ? (
                <div className="empty-state">No payments have been recorded yet.</div>
              ) : (
                <div className="data-table-wrapper">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Date & Time</th>
                        <th>Payment Method</th>
                        <th>Status</th>
                        <th>Notes</th>
                        <th className="text-right">Amount Paid</th>
                      </tr>
                    </thead>
                    <tbody>
                      {portalData.payments.map((pay) => (
                        <tr key={pay.paymentId}>
                          <td>{formatDateTime(pay.paidAt)}</td>
                          <td>
                            <span className="badge badge-info">{pay.paymentMethod}</span>
                          </td>
                          <td>
                            <span className="badge badge-success">{pay.paymentStatus}</span>
                          </td>
                          <td>{pay.notes || '—'}</td>
                          <td className="text-right fw-bold text-success">
                            {formatPhp(pay.amountPaid)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </>
        )}
      </main>
    </div>
  );
}
