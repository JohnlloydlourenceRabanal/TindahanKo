import { useState, useEffect, useCallback } from 'react';
import { Navbar } from '../components/Navbar';
import { useAuth } from '../context/AuthContext';
import { authApi } from '../api/auth';
import { formatPhp, formatDateTime } from '../api/store';

export function CustomerDashboard() {
  const { user, token } = useAuth();
  const [dashboardData, setDashboardData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const fetchDashboard = useCallback(async () => {
    try {
      setError('');
      const data = await authApi.getCustomerDashboard(token);
      setDashboardData(data);
    } catch (err) {
      setError(err.message || 'Failed to load Customer Balance Portal from backend.');
    } finally {
      setLoading(false);
    }
  }, [token]);

  useEffect(() => {
    fetchDashboard();
  }, [fetchDashboard]);

  const overview = dashboardData?.accountOverview;
  const portal = dashboardData?.portal;
  const isLinked = dashboardData?.linked;

  return (
    <div className="dashboard-layout">
      <Navbar />

      <main className="dashboard-content">
        <div className="page-header-row">
          <div className="dashboard-header-brand">
            <img
              src="/logo.png"
              alt="TindahanKo"
              className="dashboard-header-logo"
              style={{ height: '36px', width: 'auto', maxHeight: '36px', objectFit: 'contain', display: 'block' }}
            />
            <div>
              <h1>My Store Utang & Balance Portal</h1>
              <p className="dashboard-subtext">
                Welcome, <strong>{user?.fullName}</strong> • Registered Mobile: {user?.mobileNumber}
              </p>
            </div>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={fetchDashboard}>
            Refresh Balance
          </button>
        </div>

        {error && (
          <div className="alert alert-error" role="alert">
            <span>⚠️ {error}</span>
          </div>
        )}

        {loading ? (
          <div className="loading-card">
            <p>Loading your live balance record from Spring Boot backend...</p>
          </div>
        ) : (
          <>
            <div className="stats-grid">
              <div className="stat-card stat-highlight">
                <div className="stat-icon">💳</div>
                <div className="stat-info">
                  <span className="stat-label">Outstanding Utang Balance</span>
                  <span className="stat-value text-danger">
                    {overview?.currentUtangBalance || 'PHP 0.00'}
                  </span>
                </div>
              </div>

              <div className="stat-card">
                <div className="stat-icon">🛡️</div>
                <div className="stat-info">
                  <span className="stat-label">Assigned Credit Limit</span>
                  <span className="stat-value">{overview?.creditLimit || 'Not assigned'}</span>
                </div>
              </div>

              <div className="stat-card">
                <div className="stat-icon">📅</div>
                <div className="stat-info">
                  <span className="stat-label">Payment Due Date</span>
                  <span className={`stat-value ${overview?.overdue ? 'text-danger' : ''}`}>
                    {overview?.dueDate || 'No Active Due Date'}
                  </span>
                </div>
              </div>

              <div className="stat-card">
                <div className="stat-icon">✅</div>
                <div className="stat-info">
                  <span className="stat-label">Payment Status</span>
                  <span className="stat-value">{overview?.paymentStatus || 'Good Standing'}</span>
                </div>
              </div>
            </div>

            {!isLinked ? (
              <div className="section-card">
                <div className="alert alert-info" style={{ marginBottom: 0 }}>
                  <span>
                    ℹ️ Your account mobile number (<strong>{user?.mobileNumber}</strong>) does not have an active credit ledger profile with the store yet. Once the Store Owner adds your mobile number to the Customer Utang Ledger, your itemized purchases and balance will automatically appear here.
                  </span>
                </div>
              </div>
            ) : (
              <>
                {/* Credit Limit Utilization */}
                <div className="section-card">
                  <h3>Credit Line Summary</h3>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '13.5px', marginBottom: '6px' }}>
                    <span>
                      Available Credit: <strong>{overview?.availableCredit}</strong>
                    </span>
                    <span>
                      Credit Utilization: <strong>{overview?.utilizationPercent ?? 0}%</strong>
                    </span>
                  </div>
                  <div className="progress-track">
                    <div
                      className={`progress-fill ${
                        (overview?.utilizationPercent ?? 0) >= 90
                          ? 'danger'
                          : (overview?.utilizationPercent ?? 0) >= 75
                          ? 'warn'
                          : ''
                      }`}
                      style={{ width: `${Math.min(100, overview?.utilizationPercent ?? 0)}%` }}
                    />
                  </div>
                </div>

                {/* FR-019: Itemized breakdown of unpaid and past credit purchases */}
                <div className="section-card">
                  <h3>Itemized Credit Purchases ({portal?.creditPurchases?.length || 0})</h3>
                  {!portal?.creditPurchases?.length ? (
                    <div className="empty-state">You have no credit (utang) purchases recorded.</div>
                  ) : (
                    portal.creditPurchases.map((tx) => (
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
                              <th className="text-center">Qty</th>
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
                  <h3>Payment History ({portal?.payments?.length || 0})</h3>
                  {!portal?.payments?.length ? (
                    <div className="empty-state">No repayments have been recorded yet.</div>
                  ) : (
                    <div className="data-table-wrapper">
                      <table className="data-table">
                        <thead>
                          <tr>
                            <th>Date & Time</th>
                            <th>Method</th>
                            <th>Status</th>
                            <th>Notes</th>
                            <th className="text-right">Amount Paid</th>
                          </tr>
                        </thead>
                        <tbody>
                          {portal.payments.map((pay) => (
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
          </>
        )}
      </main>
    </div>
  );
}
