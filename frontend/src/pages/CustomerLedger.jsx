import { useState, useEffect, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { Navbar } from '../components/Navbar';
import { PaginationBar } from '../components/PaginationBar';
import { useAuth } from '../context/AuthContext';
import { storeApi, formatPhp, formatDate, formatDateTime } from '../api/store';

const EMPTY_CUSTOMER = {
  fullName: '',
  mobileNumber: '',
  addressNote: '',
  creditLimit: '1000',
  dueDate: '',
};

export function CustomerLedger() {
  const { token } = useAuth();
  const navigate = useNavigate();

  const [customers, setCustomers] = useState([]);
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  // Search, Filter & Pagination
  const [search, setSearch] = useState('');
  const [filter, setFilter] = useState('ALL');
  const [page, setPage] = useState(0);
  const [pageInfo, setPageInfo] = useState({ totalPages: 1, totalElements: 0 });
  const [busyActionId, setBusyActionId] = useState('');

  // Add / Edit Customer Modal (FR-012, FR-016)
  const [showCustomerModal, setShowCustomerModal] = useState(false);
  const [editingCustomer, setEditingCustomer] = useState(null);
  const [formData, setFormData] = useState(EMPTY_CUSTOMER);
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [mobileLookup, setMobileLookup] = useState(null);

  // Record Cash Repayment Modal (FR-013, FR-014, FR-024)
  const [paymentTarget, setPaymentTarget] = useState(null);
  const [paymentAmount, setPaymentAmount] = useState('');
  const [paymentNotes, setPaymentNotes] = useState('');
  const [paymentError, setPaymentError] = useState('');

  // Customer Ledger Detail Modal (FR-015)
  const [ledgerDetail, setLedgerDetail] = useState(null);
  const [ledgerTab, setLedgerTab] = useState('timeline'); // 'timeline' | 'purchases' | 'payments'
  const [loadingLedger, setLoadingLedger] = useState(false);

  const loadCustomers = useCallback(async () => {
    try {
      setError('');
      const data = await storeApi.listCustomers(token, { search, filter, page, size: 10 });
      setCustomers(data.customers || []);
      setSummary(data.summary || null);
      setPageInfo({
        totalPages: data.totalPages || 1,
        totalElements: data.totalElements ?? (data.customers ? data.customers.length : 0),
      });
    } catch (err) {
      setError(err.message || 'Failed to load customer utang ledger.');
    } finally {
      setLoading(false);
    }
  }, [token, search, filter, page]);

  useEffect(() => {
    setPage(0);
  }, [search, filter]);

  useEffect(() => {
    const timer = setTimeout(() => {
      loadCustomers();
    }, 150);
    return () => clearTimeout(timer);
  }, [loadCustomers]);

  const openAddModal = () => {
    setEditingCustomer(null);
    const defaultDue = new Date();
    defaultDue.setDate(defaultDue.getDate() + 14);
    setFormData({
      ...EMPTY_CUSTOMER,
      dueDate: defaultDue.toISOString().slice(0, 10),
    });
    setFormError('');
    setMobileLookup(null);
    setShowCustomerModal(true);
  };

  const openEditModal = (customer) => {
    setEditingCustomer(customer);
    setFormData({
      fullName: customer.fullName,
      mobileNumber: customer.mobileNumber,
      addressNote: customer.addressNote || '',
      creditLimit: String(customer.creditLimit),
      dueDate: customer.dueDate || '',
    });
    setFormError('');
    setMobileLookup(null);
    setShowCustomerModal(true);
  };

  useEffect(() => {
    if (!showCustomerModal || editingCustomer) {
      setMobileLookup(null);
      return;
    }

    const cleanMobile = formData.mobileNumber.trim();
    if (!/^(09|\+639)\d{9}$/.test(cleanMobile)) {
      setMobileLookup(null);
      return;
    }

    let cancelled = false;
    setMobileLookup({ loading: true });

    const timer = setTimeout(async () => {
      try {
        const res = await storeApi.lookupUserByMobile(token, cleanMobile);
        if (cancelled) return;
        if (res?.found && res.fullName) {
          setFormData((prev) => ({ ...prev, fullName: res.fullName }));
          setMobileLookup({
            loading: false,
            found: true,
            alreadyCustomer: Boolean(res.alreadyCustomer),
            message: res.alreadyCustomer
              ? 'A customer utang profile with this mobile number already exists.'
              : 'Registered user found — Customer Full Name filled automatically.',
          });
        } else {
          setMobileLookup({ loading: false, found: false, alreadyCustomer: false, message: '' });
        }
      } catch {
        if (!cancelled) setMobileLookup(null);
      }
    }, 250);

    return () => {
      cancelled = true;
      clearTimeout(timer);
    };
  }, [showCustomerModal, editingCustomer, formData.mobileNumber, token]);

  const handleSaveCustomer = async (e) => {
    e.preventDefault();
    setFormError('');

    const cleanMobile = formData.mobileNumber.trim();
    if (!/^(09|\+639)\d{9}$/.test(cleanMobile)) {
      setFormError('Mobile number must be a valid Philippine number (e.g., 09171234567 or +639171234567).');
      return;
    }
    const creditLimit = parseFloat(formData.creditLimit);
    if (Number.isNaN(creditLimit) || creditLimit < 0) {
      setFormError('Credit limit must be PHP 0.00 or higher.');
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        fullName: formData.fullName.trim(),
        mobileNumber: cleanMobile,
        addressNote: formData.addressNote.trim(),
        creditLimit,
        dueDate: formData.dueDate || null,
      };
      if (editingCustomer) {
        await storeApi.updateCustomer(token, editingCustomer.customerId, payload);
        setSuccessMsg(`Updated customer profile for ${payload.fullName}.`);
      } else {
        await storeApi.createCustomer(token, payload);
        setSuccessMsg(`Created customer profile for ${payload.fullName}.`);
      }
      setShowCustomerModal(false);
      await loadCustomers();
    } catch (err) {
      setFormError(err.message || 'Failed to save customer profile.');
    } finally {
      setSubmitting(false);
    }
  };

  const openPaymentModal = (customer) => {
    setPaymentTarget(customer);
    setPaymentAmount(String(customer.currentBalance));
    setPaymentNotes('');
    setPaymentError('');
  };

  const handleRecordPayment = async (e) => {
    e.preventDefault();
    setPaymentError('');
    const amt = parseFloat(paymentAmount);
    if (Number.isNaN(amt) || amt <= 0) {
      setPaymentError('Payment amount must be greater than PHP 0.00.');
      return;
    }
    if (amt > Number(paymentTarget.currentBalance)) {
      setPaymentError(`Payment exceeds current utang balance (${formatPhp(paymentTarget.currentBalance)}).`);
      return;
    }

    setSubmitting(true);
    try {
      const res = await storeApi.recordPayment(token, paymentTarget.customerId, {
        amountPaid: amt,
        paymentMethod: 'CASH',
        notes: paymentNotes.trim() || null,
      });
      setSuccessMsg(
        `Recorded ${formatPhp(res.amountPaid)} cash payment for ${res.customerName}. Updated balance: ${formatPhp(
          res.updatedBalance
        )}. SMS Receipt: ${res.smsStatus}.`
      );
      setPaymentTarget(null);
      await loadCustomers();
      if (ledgerDetail && ledgerDetail.customer.customerId === paymentTarget.customerId) {
        await openLedgerModal(paymentTarget.customerId);
      }
    } catch (err) {
      setPaymentError(err.message || 'Failed to record payment.');
    } finally {
      setSubmitting(false);
    }
  };

  const openLedgerModal = async (customerId) => {
    setLoadingLedger(true);
    setLedgerTab('timeline');
    try {
      const data = await storeApi.getCustomerLedger(token, customerId);
      setLedgerDetail(data);
    } catch (err) {
      setError(err.message || 'Failed to load customer ledger history.');
    } finally {
      setLoadingLedger(false);
    }
  };

  const handleSendReminder = async (customer) => {
    const lockKey = `remind-${customer.customerId}`;
    if (busyActionId) return;
    setBusyActionId(lockKey);
    try {
      setError('');
      const log = await storeApi.sendCustomerReminder(token, customer.customerId);
      if (log.deliveryStatus === 'FAILED') {
        setSuccessMsg(
          `External SMS gateway is temporarily unavailable — reminder for ${customer.fullName} (${customer.mobileNumber}) was safely logged in SMS Audit Logs for fallback.`
        );
      } else {
        setSuccessMsg(
          `SMS payment reminder (${log.deliveryStatus}) sent to ${customer.fullName} (${customer.mobileNumber}).`
        );
      }
    } catch (err) {
      setError(err.message || 'Failed to send SMS reminder.');
    } finally {
      setBusyActionId('');
    }
  };

  const handleDeleteCustomer = async (customer) => {
    const lockKey = `delete-${customer.customerId}`;
    if (busyActionId) return;
    if (!window.confirm(`Delete customer profile "${customer.fullName}"?`)) return;
    setBusyActionId(lockKey);
    try {
      setError('');
      const res = await storeApi.deleteCustomer(token, customer.customerId);
      setSuccessMsg(res.message || 'Customer deleted.');
      await loadCustomers();
    } catch (err) {
      setError(err.message || 'Failed to delete customer.');
    } finally {
      setBusyActionId('');
    }
  };

  return (
    <div className="dashboard-layout">
      <Navbar />

      <main className="dashboard-content">
        <div className="page-header-row">
          <div>
            <h1>Customer Utang Ledger</h1>
            <p className="dashboard-subtext">
              Manage neighborhood borrower profiles, credit limits, cash repayments, and automated SMS reminders.
            </p>
          </div>
          <div className="page-header-actions">
            <button type="button" className="btn btn-primary" onClick={openAddModal}>
              + Add Customer Profile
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

        {summary && (
          <div className="stats-grid">
            <div className="stat-card">
              <div className="stat-info">
                <span className="stat-label">Registered Customers</span>
                <span className="stat-value">{summary.totalCustomers}</span>
              </div>
            </div>
            <div className="stat-card">
              <div className="stat-info">
                <span className="stat-label">Total Utang Receivables</span>
                <span className="stat-value text-accent">{formatPhp(summary.totalReceivables)}</span>
              </div>
            </div>
            <div className="stat-card">
              <div className="stat-info">
                <span className="stat-label">Active Debtors</span>
                <span className="stat-value">{summary.activeDebtorsCount}</span>
              </div>
            </div>
            <div className="stat-card">
              <div className="stat-info">
                <span className="stat-label">Overdue Accounts</span>
                <span className="stat-value text-danger">{summary.overdueCount}</span>
              </div>
            </div>
          </div>
        )}

        <div className="section-card">
          <div className="toolbar">
            <div className="toolbar-search">
              <input
                type="text"
                placeholder="Search customer by name, mobile number, or address..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
            <select value={filter} onChange={(e) => setFilter(e.target.value)}>
              <option value="ALL">All Customers</option>
              <option value="WITH_BALANCE">With Unpaid Balance</option>
              <option value="OVERDUE">Overdue Only</option>
              <option value="PAID">Fully Paid (Zero Balance)</option>
            </select>
          </div>

          {loading ? (
            <div className="empty-state">Loading customer credit ledger...</div>
          ) : customers.length === 0 ? (
            <div className="empty-state">
              No customers matched your filter. Click <strong>+ Add Customer Profile</strong> to create one.
            </div>
          ) : (
            <div className="data-table-wrapper">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Customer Name</th>
                    <th>Mobile</th>
                    <th className="text-right">Utang Balance</th>
                    <th className="text-right">Credit Limit</th>
                    <th>Due Date</th>
                    <th>Status</th>
                    <th>Quick Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {customers.map((c) => (
                    <tr key={c.customerId} className={c.overdue ? 'row-overdue' : ''}>
                      <td>
                        <div className="fw-bold">{c.fullName}</div>
                        {c.addressNote && (
                          <div style={{ fontSize: '12px', color: 'var(--text-light)' }}>{c.addressNote}</div>
                        )}
                      </td>
                      <td>{c.mobileNumber}</td>
                      <td className="text-right fw-bold">
                        <span className={Number(c.currentBalance) > 0 ? 'text-danger' : 'text-success'}>
                          {formatPhp(c.currentBalance)}
                        </span>
                      </td>
                      <td className="text-right">{formatPhp(c.creditLimit)}</td>
                      <td>{formatDate(c.dueDate)}</td>
                      <td>
                        {c.overdue ? (
                          <span className="badge badge-danger">Overdue</span>
                        ) : c.paymentStatus === 'Paid' ? (
                          <span className="badge badge-success">Paid</span>
                        ) : c.paymentStatus === 'Partially Paid' ? (
                          <span className="badge badge-warning">Partially Paid</span>
                        ) : (
                          <span className="badge badge-info">Unpaid</span>
                        )}
                      </td>
                      <td>
                        <div className="table-actions">
                          <button
                            type="button"
                            className="btn btn-primary btn-xs"
                            onClick={() => openLedgerModal(c.customerId)}
                          >
                            Ledger
                          </button>
                          <button
                            type="button"
                            className="btn btn-success btn-xs"
                            disabled={Number(c.currentBalance) <= 0}
                            onClick={() => openPaymentModal(c)}
                            title="Record Cash Repayment"
                          >
                            Pay Cash
                          </button>
                          <button
                            type="button"
                            className="btn btn-secondary btn-xs"
                            onClick={() => navigate(`/owner/pos?customerId=${c.customerId}`)}
                            title="Open POS for new Utang charge"
                          >
                            + Utang
                          </button>
                          <button
                            type="button"
                            className="btn btn-secondary btn-xs"
                            disabled={Number(c.currentBalance) <= 0 || busyActionId === `remind-${c.customerId}`}
                            onClick={() => handleSendReminder(c)}
                            title="Send SMS Due Date Reminder"
                          >
                            {busyActionId === `remind-${c.customerId}` ? 'Sending...' : 'Remind'}
                          </button>
                          <button
                            type="button"
                            className="btn btn-secondary btn-xs"
                            onClick={() => openEditModal(c)}
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            className="btn btn-outline-danger btn-xs"
                            disabled={busyActionId === `delete-${c.customerId}`}
                            onClick={() => handleDeleteCustomer(c)}
                          >
                            {busyActionId === `delete-${c.customerId}` ? 'Deleting...' : 'Delete'}
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              <PaginationBar
                page={page}
                totalPages={pageInfo.totalPages}
                totalElements={pageInfo.totalElements}
                label="customers"
                onPageChange={setPage}
              />
            </div>
          )}
        </div>
      </main>

      {/* Add / Edit Customer Modal (FR-012, FR-016) */}
      {showCustomerModal && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-card">
            <div className="modal-header">
              <h3>{editingCustomer ? 'Edit Customer Profile' : 'Create Customer Utang Profile'}</h3>
              <button type="button" className="modal-close" onClick={() => setShowCustomerModal(false)}>
                &times;
              </button>
            </div>

            {formError && (
              <div className="alert alert-error" role="alert">
                <span>{formError}</span>
              </div>
            )}

            <form onSubmit={handleSaveCustomer} className="auth-form">
              <div className="form-group">
                <label htmlFor="custMobile">Mobile Number</label>
                <input
                  id="custMobile"
                  type="text"
                  required
                  placeholder="09171234567"
                  value={formData.mobileNumber}
                  onChange={(e) => setFormData({ ...formData, mobileNumber: e.target.value })}
                />
                {!editingCustomer && mobileLookup?.loading && (
                  <small className="form-hint" style={{ color: 'var(--text-light)' }}>
                    Checking registered accounts...
                  </small>
                )}
                {!editingCustomer && mobileLookup?.found && (
                  <small
                    className="form-hint"
                    style={{
                      color: mobileLookup.alreadyCustomer ? 'var(--danger, #dc2626)' : 'var(--success, #16a34a)',
                    }}
                  >
                    {mobileLookup.message}
                  </small>
                )}
              </div>

              <div className="form-group">
                <label htmlFor="custName">Customer Full Name</label>
                <input
                  id="custName"
                  type="text"
                  required
                  placeholder="e.g., Pedro Penduko"
                  value={formData.fullName}
                  onChange={(e) => setFormData({ ...formData, fullName: e.target.value })}
                />
              </div>

              <div className="form-group">
                <label htmlFor="custAddress">Address / Store Note</label>
                <input
                  id="custAddress"
                  type="text"
                  placeholder="e.g., Purok 3, near barangay hall"
                  value={formData.addressNote}
                  onChange={(e) => setFormData({ ...formData, addressNote: e.target.value })}
                />
              </div>

              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="custLimit">Credit Limit (PHP)</label>
                  <input
                    id="custLimit"
                    type="number"
                    step="0.01"
                    min="0"
                    required
                    value={formData.creditLimit}
                    onChange={(e) => setFormData({ ...formData, creditLimit: e.target.value })}
                  />
                </div>
                <div className="form-group">
                  <label htmlFor="custDue">Assigned Due Date</label>
                  <input
                    id="custDue"
                    type="date"
                    value={formData.dueDate}
                    onChange={(e) => setFormData({ ...formData, dueDate: e.target.value })}
                  />
                </div>
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setShowCustomerModal(false)}
                >
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary" disabled={submitting}>
                  {submitting ? 'Saving...' : editingCustomer ? 'Save Changes' : 'Create Profile'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Record Cash Repayment Modal (FR-013, FR-014, FR-024) */}
      {paymentTarget && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-card">
            <div className="modal-header">
              <h3>Record Cash Repayment</h3>
              <button type="button" className="modal-close" onClick={() => setPaymentTarget(null)}>
                &times;
              </button>
            </div>

            <div className="credit-bar-box" style={{ marginTop: 0, marginBottom: '14px' }}>
              <div>
                <strong>Customer:</strong> {paymentTarget.fullName} ({paymentTarget.mobileNumber})
              </div>
              <div>
                <strong>Current Utang Balance:</strong>{' '}
                <span className="fw-bold text-danger">{formatPhp(paymentTarget.currentBalance)}</span>
              </div>
            </div>

            {paymentError && (
              <div className="alert alert-error" role="alert">
                <span>{paymentError}</span>
              </div>
            )}

            <form onSubmit={handleRecordPayment} className="auth-form">
              <div className="form-group">
                <label htmlFor="payAmount">Amount Paid (PHP)</label>
                <input
                  id="payAmount"
                  type="number"
                  step="0.01"
                  min="0.01"
                  max={paymentTarget.currentBalance}
                  required
                  value={paymentAmount}
                  onChange={(e) => setPaymentAmount(e.target.value)}
                />
                <div style={{ display: 'flex', gap: '8px', marginTop: '4px' }}>
                  <button
                    type="button"
                    className="btn btn-secondary btn-xs"
                    onClick={() => setPaymentAmount(String(paymentTarget.currentBalance))}
                  >
                    Full Balance ({formatPhp(paymentTarget.currentBalance)})
                  </button>
                  <button
                    type="button"
                    className="btn btn-secondary btn-xs"
                    onClick={() =>
                      setPaymentAmount((Number(paymentTarget.currentBalance) / 2).toFixed(2))
                    }
                  >
                    Half (50%)
                  </button>
                </div>
              </div>

              <div className="form-group">
                <label htmlFor="payNotes">Payment Note (Optional)</label>
                <input
                  id="payNotes"
                  type="text"
                  placeholder="e.g., Cash paid at counter"
                  value={paymentNotes}
                  onChange={(e) => setPaymentNotes(e.target.value)}
                />
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setPaymentTarget(null)}
                >
                  Cancel
                </button>
                <button type="submit" className="btn btn-success" disabled={submitting}>
                  {submitting ? 'Recording...' : 'Confirm Cash Payment & Send SMS Receipt'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Full Customer Ledger Detail Modal (FR-015) */}
      {(ledgerDetail || loadingLedger) && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-card modal-card-wide">
            <div className="modal-header">
              <h3>
                {loadingLedger
                  ? 'Loading Ledger...'
                  : `Utang Ledger: ${ledgerDetail.customer.fullName}`}
              </h3>
              <button type="button" className="modal-close" onClick={() => setLedgerDetail(null)}>
                &times;
              </button>
            </div>

            {loadingLedger ? (
              <div className="empty-state">Fetching chronological ledger history...</div>
            ) : (
              <>
                <div className="stats-grid" style={{ marginBottom: '16px' }}>
                  <div className="stat-card">
                    <div className="stat-info">
                      <span className="stat-label">Current Balance</span>
                      <span className="stat-value text-danger">
                        {formatPhp(ledgerDetail.customer.currentBalance)}
                      </span>
                    </div>
                  </div>
                  <div className="stat-card">
                    <div className="stat-info">
                      <span className="stat-label">Credit Limit</span>
                      <span className="stat-value">{formatPhp(ledgerDetail.customer.creditLimit)}</span>
                    </div>
                  </div>
                  <div className="stat-card">
                    <div className="stat-info">
                      <span className="stat-label">Total Charged</span>
                      <span className="stat-value">{formatPhp(ledgerDetail.totalCharged)}</span>
                    </div>
                  </div>
                  <div className="stat-card">
                    <div className="stat-info">
                      <span className="stat-label">Total Paid</span>
                      <span className="stat-value text-success">{formatPhp(ledgerDetail.totalPaid)}</span>
                    </div>
                  </div>
                </div>

                <div className="tab-bar">
                  <button
                    type="button"
                    className={`tab-btn ${ledgerTab === 'timeline' ? 'active' : ''}`}
                    onClick={() => setLedgerTab('timeline')}
                  >
                    Running Ledger ({ledgerDetail.ledgerEntries.length})
                  </button>
                  <button
                    type="button"
                    className={`tab-btn ${ledgerTab === 'purchases' ? 'active' : ''}`}
                    onClick={() => setLedgerTab('purchases')}
                  >
                    Itemized Credit Purchases ({ledgerDetail.creditPurchases.length})
                  </button>
                  <button
                    type="button"
                    className={`tab-btn ${ledgerTab === 'payments' ? 'active' : ''}`}
                    onClick={() => setLedgerTab('payments')}
                  >
                    Payment History ({ledgerDetail.payments.length})
                  </button>
                </div>

                {ledgerTab === 'timeline' && (
                  ledgerDetail.ledgerEntries.length === 0 ? (
                    <div className="empty-state">No ledger entries recorded yet.</div>
                  ) : (
                    <div className="data-table-wrapper">
                      <table className="data-table">
                        <thead>
                          <tr>
                            <th>Date & Time</th>
                            <th>Type</th>
                            <th>Description</th>
                            <th className="text-right">Amount</th>
                            <th className="text-right">Running Balance</th>
                          </tr>
                        </thead>
                        <tbody>
                          {ledgerDetail.ledgerEntries.map((entry) => (
                            <tr key={entry.ledgerId}>
                              <td>{formatDateTime(entry.createdAt)}</td>
                              <td>
                                <span
                                  className={`badge ${
                                    entry.entryType === 'CHARGE' ? 'badge-danger' : 'badge-success'
                                  }`}
                                >
                                  {entry.entryType}
                                </span>
                              </td>
                              <td>{entry.description}</td>
                              <td
                                className={`text-right fw-bold ${
                                  entry.entryType === 'CHARGE' ? 'text-danger' : 'text-success'
                                }`}
                              >
                                {entry.entryType === 'CHARGE' ? '+' : '-'}
                                {formatPhp(entry.amount)}
                              </td>
                              <td className="text-right fw-bold">{formatPhp(entry.runningBalance)}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )
                )}

                {ledgerTab === 'purchases' && (
                  ledgerDetail.creditPurchases.length === 0 ? (
                    <div className="empty-state">No credit purchases recorded yet.</div>
                  ) : (
                    <div>
                      {ledgerDetail.creditPurchases.map((tx) => (
                        <div key={tx.transactionId} className="purchase-card">
                          <div className="purchase-card-header">
                            <div>
                              <strong>Sale #{tx.transactionId}</strong> • {formatDateTime(tx.createdAt)}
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
                      ))}
                    </div>
                  )
                )}

                {ledgerTab === 'payments' && (
                  ledgerDetail.payments.length === 0 ? (
                    <div className="empty-state">No repayments recorded yet.</div>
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
                          {ledgerDetail.payments.map((pay) => (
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
                  )
                )}

                <div className="modal-footer">
                  {Number(ledgerDetail.customer.currentBalance) > 0 && (
                    <button
                      type="button"
                      className="btn btn-success"
                      onClick={() => openPaymentModal(ledgerDetail.customer)}
                    >
                      Record Cash Repayment
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn btn-primary"
                    onClick={() => setLedgerDetail(null)}
                  >
                    Close
                  </button>
                </div>
              </>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
