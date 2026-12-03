import { useState, useEffect, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { Navbar } from '../components/Navbar';
import { useAuth } from '../context/AuthContext';
import { authApi } from '../api/auth';
import { storeApi, formatPhp, formatDate } from '../api/store';

export function OwnerDashboard() {
  const { user, token } = useAuth();
  const navigate = useNavigate();

  const [dashboardData, setDashboardData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [actionMsg, setActionMsg] = useState('');
  const [busyReminder, setBusyReminder] = useState(false);

  const fetchDashboard = useCallback(async () => {
    try {
      setError('');
      const data = await authApi.getOwnerDashboard(token);
      setDashboardData(data);
    } catch (err) {
      setError(err.message || 'Failed to load Store Owner Dashboard from backend.');
    } finally {
      setLoading(false);
    }
  }, [token]);

  useEffect(() => {
    fetchDashboard();
  }, [fetchDashboard]);

  const handleDispatchReminders = async () => {
    setBusyReminder(true);
    setError('');
    setActionMsg('');
    try {
      const res = await storeApi.sendOverdueReminders(token);
      setActionMsg(res.message);
    } catch (err) {
      setError(err.message || 'Failed to dispatch SMS reminders.');
    } finally {
      setBusyReminder(false);
    }
  };

  const stats = dashboardData?.stats;
  const lowStockItems = dashboardData?.lowStockItems || [];
  const topDebtors = dashboardData?.topDebtors || [];

  return (
    <div className="dashboard-layout">
      <Navbar />

      <main className="dashboard-content">
        <div className="dashboard-header">
          <div className="dashboard-header-brand">
            <img
              src="/logo.png"
              alt="TindahanKo"
              className="dashboard-header-logo"
              style={{ height: '36px', width: 'auto', maxHeight: '36px', objectFit: 'contain', display: 'block' }}
            />
            <div>
              <h1>Sari-Sari Store Management Hub</h1>
              <p className="dashboard-subtext">
                Welcome back, <strong>{user?.fullName}</strong> • Mobile: {user?.mobileNumber}
              </p>
            </div>
          </div>
        </div>

        {error && (
          <div className="alert alert-error" role="alert">
            <span>⚠️ {error}</span>
          </div>
        )}
        {actionMsg && (
          <div className="alert alert-success" role="status">
            <span>✅ {actionMsg}</span>
          </div>
        )}

        {loading ? (
          <div className="loading-card">
            <p>Loading real-time store metrics from Spring Boot backend...</p>
          </div>
        ) : (
          <>
            <div className="stats-grid">
              <div className="stat-card stat-highlight">
                <div className="stat-icon">💵</div>
                <div className="stat-info">
                  <span className="stat-label">Today&apos;s Sales Revenue</span>
                  <span className="stat-value text-accent">{stats?.todaySalesRevenue || 'PHP 0.00'}</span>
                </div>
              </div>

              <div className="stat-card">
                <div className="stat-icon">📋</div>
                <div className="stat-info">
                  <span className="stat-label">Total Utang Receivables</span>
                  <span className="stat-value text-danger">{stats?.totalReceivables || 'PHP 0.00'}</span>
                </div>
              </div>

              <div className="stat-card">
                <div className="stat-icon">📦</div>
                <div className="stat-info">
                  <span className="stat-label">Active Products</span>
                  <span className="stat-value">{stats?.totalProducts ?? 0} Items</span>
                </div>
              </div>

              <div className="stat-card">
                <div className="stat-icon">⚠️</div>
                <div className="stat-info">
                  <span className="stat-label">Low / Out of Stock</span>
                  <span className={`stat-value ${(stats?.lowStockCount ?? 0) > 0 ? 'text-danger' : 'text-success'}`}>
                    {stats?.lowStockCount ?? 0} Items
                  </span>
                </div>
              </div>
            </div>

            {/* Quick 3-Step Store Operations (FR-013, NFR-004) */}
            <div className="section-card">
              <h3>Quick Store Operations</h3>
              <div className="action-buttons-grid">
                <button type="button" className="action-btn" onClick={() => navigate('/owner/pos')}>
                  <span className="action-btn-icon">🛒</span>
                  <span>Point of Sale & Utang Charge</span>
                </button>
                <button type="button" className="action-btn" onClick={() => navigate('/owner/ledger')}>
                  <span className="action-btn-icon">💵</span>
                  <span>Record Cash Repayment</span>
                </button>
                <button type="button" className="action-btn" onClick={() => navigate('/owner/inventory')}>
                  <span className="action-btn-icon">📦</span>
                  <span>Manage Product Inventory</span>
                </button>
                <button
                  type="button"
                  className="action-btn"
                  disabled={busyReminder}
                  onClick={handleDispatchReminders}
                >
                  <span className="action-btn-icon">📱</span>
                  <span>{busyReminder ? 'Sending SMS...' : 'Send Due SMS Reminders'}</span>
                </button>
              </div>
            </div>

            <div className="two-col-grid">
              {/* Live Low Stock Alerts (FR-005) */}
              <div className="section-card" style={{ marginBottom: 0 }}>
                <div className="page-header-row" style={{ marginBottom: '12px' }}>
                  <h3>Low Stock Alerts</h3>
                  <button
                    type="button"
                    className="btn btn-secondary btn-xs"
                    onClick={() => navigate('/owner/inventory')}
                  >
                    Open Inventory
                  </button>
                </div>

                {lowStockItems.length === 0 ? (
                  <div className="empty-state">All products are healthy and above reorder thresholds.</div>
                ) : (
                  <div className="data-table-wrapper">
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>Product</th>
                          <th className="text-center">Stock</th>
                          <th className="text-center">Min</th>
                          <th>Status</th>
                        </tr>
                      </thead>
                      <tbody>
                        {lowStockItems.map((p) => (
                          <tr
                            key={p.productId}
                            className={p.stockStatus === 'OUT_OF_STOCK' ? 'row-out-of-stock' : 'row-low-stock'}
                          >
                            <td className="fw-bold">{p.productName}</td>
                            <td className="text-center fw-bold">{p.stockQty}</td>
                            <td className="text-center text-muted">{p.reorderThreshold}</td>
                            <td>
                              <span
                                className={`badge ${
                                  p.stockStatus === 'OUT_OF_STOCK' ? 'badge-danger' : 'badge-warning'
                                }`}
                              >
                                {p.stockStatus === 'OUT_OF_STOCK' ? 'Out of Stock' : 'Low Stock'}
                              </span>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>

              {/* Top Active Utang Debtors */}
              <div className="section-card" style={{ marginBottom: 0 }}>
                <div className="page-header-row" style={{ marginBottom: '12px' }}>
                  <h3>Active Utang Accounts ({stats?.activeDebtorsCount ?? 0})</h3>
                  <button
                    type="button"
                    className="btn btn-secondary btn-xs"
                    onClick={() => navigate('/owner/ledger')}
                  >
                    Open Ledger
                  </button>
                </div>

                {topDebtors.length === 0 ? (
                  <div className="empty-state">No customers currently owe an unpaid balance.</div>
                ) : (
                  <div className="data-table-wrapper">
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>Customer</th>
                          <th className="text-right">Balance</th>
                          <th>Due Date</th>
                        </tr>
                      </thead>
                      <tbody>
                        {topDebtors.slice(0, 6).map((c) => (
                          <tr key={c.customerId} className={c.overdue ? 'row-overdue' : ''}>
                            <td>
                              <div className="fw-bold">{c.fullName}</div>
                              <div style={{ fontSize: '12px', color: 'var(--text-light)' }}>{c.mobileNumber}</div>
                            </td>
                            <td className="text-right fw-bold text-danger">{formatPhp(c.currentBalance)}</td>
                            <td>
                              {formatDate(c.dueDate)}
                              {c.overdue && (
                                <span className="badge badge-danger" style={{ marginLeft: '6px' }}>
                                  Overdue
                                </span>
                              )}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>
          </>
        )}
      </main>
    </div>
  );
}
