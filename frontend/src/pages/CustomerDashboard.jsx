import { useState, useEffect, useCallback } from 'react';
import { Navbar } from '../components/Navbar';
import { useAuth } from '../context/AuthContext';
import { authApi } from '../api/auth';
import { storeApi, formatPhp, formatDateTime } from '../api/store';

export function CustomerDashboard() {
  const { user, token } = useAuth();
  const [dashboardData, setDashboardData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  // Online Repayment Modal
  const [showPayModal, setShowPayModal] = useState(false);
  const [payMethod, setPayMethod] = useState('GCASH');
  const [payAmount, setPayAmount] = useState('');
  const [payRef, setPayRef] = useState('');
  const [payNotes, setPayNotes] = useState('');
  const [payError, setPayError] = useState('');
  const [submittingPay, setSubmittingPay] = useState(false);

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
  const currentBalanceNum = Number(portal?.customer?.currentBalance ?? 0);

  const openOnlinePayModal = () => {
    setPayMethod('GCASH');
    setPayAmount(currentBalanceNum > 0 ? currentBalanceNum.toFixed(2) : '');
    setPayRef('');
    setPayNotes('');
    setPayError('');
    setShowPayModal(true);
  };

  const handleOnlinePayment = async (e) => {
    e.preventDefault();
    setPayError('');
    const amt = parseFloat(payAmount);
    if (Number.isNaN(amt) || amt <= 0) {
      setPayError('Payment amount must be greater than PHP 0.00.');
      return;
    }
    if (amt > currentBalanceNum) {
      setPayError(`Payment exceeds your current utang balance (${formatPhp(currentBalanceNum)}).`);
      return;
    }

    setSubmittingPay(true);
    try {
      const res = await storeApi.submitOnlinePayment(token, {
        amountPaid: amt,
        paymentMethod: payMethod,
        referenceNumber: payRef.trim() || null,
        notes: payNotes.trim() || null,
      });
      setShowPayModal(false);
      setSuccessMsg(
        `Online ${res.paymentMethod} repayment of ${formatPhp(res.amountPaid)} completed. Updated balance: ${formatPhp(
          res.updatedBalance
        )}.`
      );
      await fetchDashboard();
    } catch (err) {
      setPayError(err.message || 'Failed to complete online repayment.');
    } finally {
      setSubmittingPay(false);
    }
  };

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
          <div className="page-header-actions">
            {isLinked && currentBalanceNum > 0 && (
              <button type="button" className="btn btn-primary btn-sm" onClick={openOnlinePayModal}>
                Pay Online
              </button>
            )}
            <button type="button" className="btn btn-secondary btn-sm" onClick={fetchDashboard}>
              Refresh Balance
            </button>
          </div>
        </div>

        {error && (
          <div className="alert alert-error" role="alert">
            <span>{error}</span>
          </div>
        )}
        {successMsg && (
          <div className="alert alert-success" role="status">
            <span>{successMsg}</span>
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
                <div className="stat-info">
                  <span className="stat-label">Outstanding Utang Balance</span>
                  <span className="stat-value text-danger">
                    {overview?.currentUtangBalance || 'PHP 0.00'}
                  </span>
                </div>
              </div>

              <div className="stat-card">
                <div className="stat-info">
                  <span className="stat-label">Assigned Credit Limit</span>
                  <span className="stat-value">{overview?.creditLimit || 'Not assigned'}</span>
                </div>
              </div>

              <div className="stat-card">
                <div className="stat-info">
                  <span className="stat-label">Payment Due Date</span>
                  <span className={`stat-value ${overview?.overdue ? 'text-danger' : ''}`}>
                    {overview?.dueDate || 'No Active Due Date'}
                  </span>
                </div>
              </div>

              <div className="stat-card">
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
                    Your account mobile number (<strong>{user?.mobileNumber}</strong>) does not have an active credit ledger profile with the store yet. Once the Store Owner adds your mobile number to the Customer Utang Ledger, your itemized purchases and balance will automatically appear here.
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

      {showPayModal && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-card">
            <div className="modal-header">
              <h3>Online Utang Repayment</h3>
              <button type="button" className="modal-close" onClick={() => setShowPayModal(false)}>
                &times;
              </button>
            </div>

            <div className="credit-bar-box" style={{ marginTop: 0, marginBottom: '14px' }}>
              <div>
                <strong>Account:</strong> {user?.fullName} ({user?.mobileNumber})
              </div>
              <div>
                <strong>Outstanding Utang Balance:</strong>{' '}
                <span className="fw-bold text-danger">{formatPhp(currentBalanceNum)}</span>
              </div>
            </div>

            {payError && (
              <div className="alert alert-error" role="alert">
                <span>{payError}</span>
              </div>
            )}

            <form onSubmit={handleOnlinePayment} className="auth-form">
              <div className="form-group">
                <label>Payment Method</label>
                <div style={{ display: 'flex', gap: '8px' }}>
                  <button
                    type="button"
                    className={`btn btn-sm ${payMethod === 'GCASH' ? 'btn-primary' : 'btn-secondary'}`}
                    style={{ flex: 1 }}
                    onClick={() => setPayMethod('GCASH')}
                  >
                    GCash
                  </button>
                  <button
                    type="button"
                    className={`btn btn-sm ${payMethod === 'MAYA' ? 'btn-primary' : 'btn-secondary'}`}
                    style={{ flex: 1 }}
                    onClick={() => setPayMethod('MAYA')}
                  >
                    Maya
                  </button>
                </div>
              </div>

              <div className="form-group">
                <label htmlFor="onlinePayAmount">Amount to Pay (PHP)</label>
                <input
                  id="onlinePayAmount"
                  type="number"
                  step="0.01"
                  min="0.01"
                  max={currentBalanceNum}
                  required
                  value={payAmount}
                  onChange={(e) => setPayAmount(e.target.value)}
                />
                <div style={{ display: 'flex', gap: '8px', marginTop: '6px' }}>
                  <button
                    type="button"
                    className="btn btn-secondary btn-xs"
                    onClick={() => setPayAmount(currentBalanceNum.toFixed(2))}
                  >
                    Full Balance ({formatPhp(currentBalanceNum)})
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-xs"
                    onClick={() => setPayAmount((currentBalanceNum / 2).toFixed(2))}
                  >
                    Half (50%)
                  </button>
                </div>
              </div>

              <div className="form-group">
                <label htmlFor="onlinePayRef">{payMethod === 'GCASH' ? 'GCash' : 'Maya'} Reference Number (Optional)</label>
                <input
                  id="onlinePayRef"
                  type="text"
                  maxLength={100}
                  placeholder="Leave blank to auto-generate reference ID"
                  value={payRef}
                  onChange={(e) => setPayRef(e.target.value)}
                />
              </div>

              <div className="form-group">
                <label htmlFor="onlinePayNotes">Note (Optional)</label>
                <input
                  id="onlinePayNotes"
                  type="text"
                  maxLength={255}
                  placeholder="e.g., Partial payment via e-wallet"
                  value={payNotes}
                  onChange={(e) => setPayNotes(e.target.value)}
                />
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setShowPayModal(false)}
                  disabled={submittingPay}
                >
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary" disabled={submittingPay}>
                  {submittingPay ? 'Processing...' : `Pay with ${payMethod === 'GCASH' ? 'GCash' : 'Maya'}`}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
