import { useState, useEffect, useCallback } from 'react';
import { Navbar } from '../components/Navbar';
import { PaginationBar } from '../components/PaginationBar';
import { useAuth } from '../context/AuthContext';
import { storeApi, formatPhp, formatDate, formatDateTime } from '../api/store';

export function AnalyticsReports() {
  const { token } = useAuth();
  const [activeTab, setActiveTab] = useState('analytics'); // 'analytics' | 'sms'

  const [analytics, setAnalytics] = useState(null);
  const [smsData, setSmsData] = useState(null);
  const [smsTypeFilter, setSmsTypeFilter] = useState('ALL');
  const [smsStatusFilter, setSmsStatusFilter] = useState('ALL');
  const [smsPage, setSmsPage] = useState(0);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');
  const [busyAction, setBusyAction] = useState('');

  const loadAll = useCallback(async () => {
    try {
      setError('');
      const [analyticsRes, smsRes] = await Promise.all([
        storeApi.getAnalytics(token),
        storeApi.listSmsLogs(token, { type: smsTypeFilter, status: smsStatusFilter, page: smsPage, size: 10 }),
      ]);
      setAnalytics(analyticsRes);
      setSmsData(smsRes);
    } catch (err) {
      setError(err.message || 'Failed to load analytics and SMS logs.');
    } finally {
      setLoading(false);
    }
  }, [token, smsTypeFilter, smsStatusFilter, smsPage]);

  useEffect(() => {
    setSmsPage(0);
  }, [smsTypeFilter, smsStatusFilter]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const handleExport = async (type, format) => {
    setBusyAction(`${type}-${format}`);
    setError('');
    try {
      const filename = await storeApi.exportReport(token, type, format);
      setSuccessMsg(`Downloaded report: ${filename}`);
    } catch (err) {
      setError(err.message || 'Failed to export report.');
    } finally {
      setBusyAction('');
    }
  };

  const handleBulkReminders = async () => {
    setBusyAction('remind');
    setError('');
    try {
      const res = await storeApi.sendOverdueReminders(token);
      setSuccessMsg(res.message);
      await loadAll();
    } catch (err) {
      setError(err.message || 'Failed to dispatch reminders.');
    } finally {
      setBusyAction('');
    }
  };

  const handleLowStockAlerts = async () => {
    setBusyAction('lowstock');
    setError('');
    try {
      const res = await storeApi.triggerLowStockCheck(token);
      setSuccessMsg(res.message);
      await loadAll();
    } catch (err) {
      setError(err.message || 'Failed to dispatch low stock alerts.');
    } finally {
      setBusyAction('');
    }
  };

  const maxDailyTotal = analytics?.dailySalesTrend
    ? Math.max(1, ...analytics.dailySalesTrend.map((d) => Number(d.totalSales)))
    : 1;

  const maxTopUnits = analytics?.topSellingProducts?.length
    ? Math.max(1, ...analytics.topSellingProducts.map((p) => Number(p.totalUnitsSold)))
    : 1;

  return (
    <div className="dashboard-layout">
      <Navbar />

      <main className="dashboard-content">
        <div className="page-header-row">
          <div>
            <h1>Sales Analytics, Exports & SMS Logs</h1>
            <p className="dashboard-subtext">
              Real-time revenue summaries, inventory valuation, 1-click CSV/PDF reports, and Semaphore SMS audit logs.
            </p>
          </div>
        </div>

        <div className="tab-bar">
          <button
            type="button"
            className={`tab-btn ${activeTab === 'analytics' ? 'active' : ''}`}
            onClick={() => setActiveTab('analytics')}
          >
            📊 Sales & Receivables Analytics
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'sms' ? 'active' : ''}`}
            onClick={() => setActiveTab('sms')}
          >
            📱 SMS Notification Logs ({smsData?.summary?.total ?? 0})
          </button>
        </div>

        {error && (
          <div className="alert alert-error" role="alert">
            <span>⚠️ {error}</span>
          </div>
        )}
        {successMsg && (
          <div className="alert alert-success" role="status">
            <span>✅ {successMsg}</span>
          </div>
        )}

        {loading ? (
          <div className="loading-card">Loading analytics and reporting metrics...</div>
        ) : activeTab === 'analytics' && analytics ? (
          <>
            {/* FR-029 KPI Cards */}
            <div className="stats-grid">
              <div className="stat-card stat-highlight">
                <div className="stat-icon">💵</div>
                <div className="stat-info">
                  <span className="stat-label">Today&apos;s Sales Revenue</span>
                  <span className="stat-value text-accent">{formatPhp(analytics.todaySalesRevenue)}</span>
                </div>
              </div>
              <div className="stat-card">
                <div className="stat-icon">📋</div>
                <div className="stat-info">
                  <span className="stat-label">Outstanding Utang Receivables</span>
                  <span className="stat-value text-danger">
                    {formatPhp(analytics.totalOutstandingReceivables)}
                  </span>
                </div>
              </div>
              <div className="stat-card">
                <div className="stat-icon">📈</div>
                <div className="stat-info">
                  <span className="stat-label">Debt Collection Rate</span>
                  <span className="stat-value text-success">{analytics.collectionRate}%</span>
                </div>
              </div>
              <div className="stat-card">
                <div className="stat-icon">🏷️</div>
                <div className="stat-info">
                  <span className="stat-label">Inventory Valuation (Retail)</span>
                  <span className="stat-value">{formatPhp(analytics.inventoryRetailValuation)}</span>
                </div>
              </div>
            </div>

            {/* Charts Grid (FR-030) */}
            <div className="two-col-grid">
              <div className="section-card" style={{ marginBottom: 0 }}>
                <h3>Last 7 Days Sales Revenue</h3>
                <p className="dashboard-subtext" style={{ marginBottom: '12px' }}>
                  Today: Cash {formatPhp(analytics.todayCashSales)} • Credit{' '}
                  {formatPhp(analytics.todayCreditSales)}
                </p>
                <div className="daily-chart-grid">
                  {analytics.dailySalesTrend.map((pt) => {
                    const pct = Math.max(
                      Number(pt.totalSales) > 0 ? 8 : 2,
                      Math.round((Number(pt.totalSales) / maxDailyTotal) * 100)
                    );
                    return (
                      <div key={pt.date} className="daily-col" title={`${pt.label}: ${formatPhp(pt.totalSales)} (${pt.transactionCount} sales)`}>
                        <span className="daily-amount">
                          {Number(pt.totalSales) > 0 ? `₱${Math.round(Number(pt.totalSales))}` : '₱0'}
                        </span>
                        <div className="daily-bar-wrap">
                          <div className="daily-bar" style={{ height: `${pct}%` }} />
                        </div>
                        <span className="daily-label">{pt.label}</span>
                      </div>
                    );
                  })}
                </div>
              </div>

              <div className="section-card" style={{ marginBottom: 0 }}>
                <h3>Top Selling Products</h3>
                {analytics.topSellingProducts.length === 0 ? (
                  <div className="empty-state">Complete sales in POS to see top-selling items.</div>
                ) : (
                  <div className="bar-chart-list">
                    {analytics.topSellingProducts.map((item) => {
                      const widthPct = Math.max(
                        10,
                        Math.round((Number(item.totalUnitsSold) / maxTopUnits) * 100)
                      );
                      return (
                        <div key={`${item.productId}-${item.productName}`} className="bar-chart-row">
                          <div className="bar-chart-meta">
                            <span className="fw-bold">{item.productName}</span>
                            <span>
                              {item.totalUnitsSold} sold • <strong>{formatPhp(item.totalRevenue)}</strong>
                            </span>
                          </div>
                          <div className="bar-track">
                            <div className="bar-fill-primary" style={{ width: `${widthPct}%` }} />
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </div>
            </div>

            {/* Customers with Highest Unpaid Balances (FR-030) */}
            <div className="section-card">
              <h3>Customers with Highest Unpaid Balances</h3>
              {analytics.topUnpaidCustomers.length === 0 ? (
                <div className="empty-state">All customer accounts are settled with PHP 0.00 balance.</div>
              ) : (
                <div className="data-table-wrapper">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Customer Name</th>
                        <th>Mobile Number</th>
                        <th className="text-right">Unpaid Balance</th>
                        <th className="text-right">Credit Limit</th>
                        <th>Due Date</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {analytics.topUnpaidCustomers.map((c) => (
                        <tr key={c.customerId} className={c.overdue ? 'row-overdue' : ''}>
                          <td className="fw-bold">{c.fullName}</td>
                          <td>{c.mobileNumber}</td>
                          <td className="text-right fw-bold text-danger">{formatPhp(c.currentBalance)}</td>
                          <td className="text-right">{formatPhp(c.creditLimit)}</td>
                          <td>{formatDate(c.dueDate)}</td>
                          <td>
                            <span className={`badge ${c.overdue ? 'badge-danger' : 'badge-warning'}`}>
                              {c.overdue ? 'Overdue' : c.paymentStatus}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            {/* 1-Click CSV & PDF Exports (FR-031, NFR-006) */}
            <div className="section-card">
              <h3>1-Click Data Export (CSV & PDF)</h3>
              <p className="dashboard-subtext" style={{ marginBottom: '16px' }}>
                Download live store reports generated directly from your current database records.
              </p>
              <div className="export-grid">
                <div className="export-card">
                  <h4>🧾 Sales Transactions Report</h4>
                  <p>All recorded Cash and Credit (Utang) sales with itemized descriptions and totals.</p>
                  <div className="export-btn-row">
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      disabled={busyAction === 'sales-csv'}
                      onClick={() => handleExport('sales', 'csv')}
                    >
                      {busyAction === 'sales-csv' ? 'Exporting...' : 'Export CSV'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      disabled={busyAction === 'sales-pdf'}
                      onClick={() => handleExport('sales', 'pdf')}
                    >
                      {busyAction === 'sales-pdf' ? 'Exporting...' : 'Export PDF'}
                    </button>
                  </div>
                </div>

                <div className="export-card">
                  <h4>📦 Inventory & Valuation Report</h4>
                  <p>Live product stock counts, reorder thresholds, cost valuation, and retail valuation.</p>
                  <div className="export-btn-row">
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      disabled={busyAction === 'inventory-csv'}
                      onClick={() => handleExport('inventory', 'csv')}
                    >
                      {busyAction === 'inventory-csv' ? 'Exporting...' : 'Export CSV'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      disabled={busyAction === 'inventory-pdf'}
                      onClick={() => handleExport('inventory', 'pdf')}
                    >
                      {busyAction === 'inventory-pdf' ? 'Exporting...' : 'Export PDF'}
                    </button>
                  </div>
                </div>

                <div className="export-card">
                  <h4>📋 Utang Receivables Report</h4>
                  <p>Customer credit limits, current unpaid balances, available credit, and overdue flags.</p>
                  <div className="export-btn-row">
                    <button
                      type="button"
                      className="btn btn-primary btn-sm"
                      disabled={busyAction === 'receivables-csv'}
                      onClick={() => handleExport('receivables', 'csv')}
                    >
                      {busyAction === 'receivables-csv' ? 'Exporting...' : 'Export CSV'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-secondary btn-sm"
                      disabled={busyAction === 'receivables-pdf'}
                      onClick={() => handleExport('receivables', 'pdf')}
                    >
                      {busyAction === 'receivables-pdf' ? 'Exporting...' : 'Export PDF'}
                    </button>
                  </div>
                </div>
              </div>
            </div>
          </>
        ) : (
          /* Feature 5: SMS Notification Logs Tab */
          <>
            <div className="section-card">
              <div className="page-header-row" style={{ marginBottom: '14px' }}>
                <div>
                  <h3>Semaphore SMS & External Gateway Status</h3>
                  <p className="dashboard-subtext">
                    SMS Gateway:{' '}
                    <strong>
                      {smsData?.semaphoreLiveConfigured
                        ? 'Live Semaphore API v4 Active'
                        : 'Resilient Audit Fallback Active (Persisted in sms_logs)'}
                    </strong>
                    {' • '}Email Gateway:{' '}
                    <strong>
                      {smsData?.emailLiveConfigured
                        ? 'Live Gmail SMTP / Resend Active'
                        : 'Console Audit Fallback Active'}
                    </strong>
                  </p>
                </div>
                <div className="page-header-actions">
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    disabled={busyAction === 'remind'}
                    onClick={handleBulkReminders}
                  >
                    {busyAction === 'remind' ? 'Sending...' : '📱 Send Due/Overdue Reminders'}
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-sm"
                    disabled={busyAction === 'lowstock'}
                    onClick={handleLowStockAlerts}
                  >
                    {busyAction === 'lowstock' ? 'Checking...' : '⚠️ Trigger Low Stock Alerts'}
                  </button>
                </div>
              </div>

              <div className="toolbar">
                <select value={smsTypeFilter} onChange={(e) => setSmsTypeFilter(e.target.value)}>
                  <option value="ALL">All Message Types</option>
                  <option value="UTANG_PURCHASE">Utang Purchase Alert (FR-021)</option>
                  <option value="DUE_REMINDER">Due Date Reminder (FR-022)</option>
                  <option value="LOW_STOCK">Low Stock Alert (FR-023)</option>
                  <option value="PAYMENT_RECEIPT">Payment Receipt (FR-024)</option>
                </select>
                <select value={smsStatusFilter} onChange={(e) => setSmsStatusFilter(e.target.value)}>
                  <option value="ALL">All Delivery Statuses</option>
                  <option value="SENT">Sent (Live Carrier)</option>
                  <option value="SIMULATED">Simulated (Console Fallback)</option>
                  <option value="FAILED">Failed</option>
                </select>
              </div>

              {!smsData || smsData.logs.length === 0 ? (
                <div className="empty-state">
                  No SMS logs recorded yet. Record an Utang sale, cash payment, or click a trigger button above.
                </div>
              ) : (
                <div className="data-table-wrapper">
                  <table className="data-table">
                    <thead>
                      <tr>
                        <th>Timestamp</th>
                        <th>Type</th>
                        <th>Recipient</th>
                        <th>Message Body</th>
                        <th>Status</th>
                      </tr>
                    </thead>
                    <tbody>
                      {smsData.logs.map((log) => (
                        <tr key={log.smsId}>
                          <td style={{ whiteSpace: 'nowrap' }}>{formatDateTime(log.sentAt)}</td>
                          <td>
                            <span className="badge badge-info">{log.messageType.replace('_', ' ')}</span>
                          </td>
                          <td>
                            <div className="fw-bold">{log.recipientMobile}</div>
                            {(log.customerName || log.productName) && (
                              <div style={{ fontSize: '12px', color: 'var(--text-light)' }}>
                                {log.customerName || log.productName}
                              </div>
                            )}
                          </td>
                          <td style={{ maxWidth: '420px', fontSize: '12.5px' }}>{log.messageBody}</td>
                          <td>
                            <span
                              className={`badge ${
                                log.deliveryStatus === 'SENT'
                                  ? 'badge-success'
                                  : log.deliveryStatus === 'SIMULATED'
                                  ? 'badge-warning'
                                  : 'badge-danger'
                              }`}
                            >
                              {log.deliveryStatus}
                            </span>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                  <PaginationBar
                    page={smsPage}
                    totalPages={smsData.totalPages || 1}
                    totalElements={smsData.totalElements ?? smsData.logs.length}
                    label="SMS logs"
                    onPageChange={setSmsPage}
                  />
                </div>
              )}
            </div>
          </>
        )}
      </main>
    </div>
  );
}
