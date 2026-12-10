import { useState, useEffect, useCallback, useMemo } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Navbar } from '../components/Navbar';
import { PaginationBar } from '../components/PaginationBar';
import { useAuth } from '../context/AuthContext';
import { storeApi, formatPhp, formatDateTime, formatDate } from '../api/store';

export function PointOfSale() {
  const { token } = useAuth();
  const [searchParams] = useSearchParams();
  const preselectedCustomerId = searchParams.get('customerId') || '';

  const [activeTab, setActiveTab] = useState('pos'); // 'pos' | 'history'
  const [products, setProducts] = useState([]);
  const [customers, setCustomers] = useState([]);
  const [salesHistory, setSalesHistory] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // POS Catalog Search
  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('ALL');

  // Cart & Sale State (FR-007, FR-008, FR-009)
  const [cart, setCart] = useState([]); // [{ product, quantity }]
  const [saleType, setSaleType] = useState(preselectedCustomerId ? 'CREDIT' : 'CASH');
  const [selectedCustomerId, setSelectedCustomerId] = useState(preselectedCustomerId);
  const [notes, setNotes] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // Completed Receipt Modal
  const [receipt, setReceipt] = useState(null);

  // Sales History filter & pagination
  const [historyTypeFilter, setHistoryTypeFilter] = useState('ALL');
  const [historyPage, setHistoryPage] = useState(0);
  const [historyPageInfo, setHistoryPageInfo] = useState({ totalPages: 1, totalElements: 0 });

  const loadData = useCallback(async () => {
    try {
      setError('');
      const [prodRes, custRes, salesRes] = await Promise.all([
        storeApi.listProducts(token, { page: 0, size: 100 }),
        storeApi.listCustomers(token, { page: 0, size: 100 }),
        storeApi.listSales(token, { type: historyTypeFilter, page: historyPage, size: 10 }),
      ]);
      setProducts(prodRes.products || []);
      setCustomers(custRes.customers || []);
      const salesList = Array.isArray(salesRes) ? salesRes : salesRes.sales || [];
      setSalesHistory(salesList);
      setHistoryPageInfo({
        totalPages: salesRes.totalPages || 1,
        totalElements: salesRes.totalElements ?? salesList.length,
      });
    } catch (err) {
      setError(err.message || 'Failed to load Point of Sale data.');
    } finally {
      setLoading(false);
    }
  }, [token, historyTypeFilter, historyPage]);

  useEffect(() => {
    setHistoryPage(0);
  }, [historyTypeFilter]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  const categories = useMemo(() => {
    return Array.from(new Set(products.map((p) => p.category))).sort();
  }, [products]);

  const filteredProducts = useMemo(() => {
    const q = search.trim().toLowerCase();
    return products.filter((p) => {
      const matchSearch =
        !q || p.productName.toLowerCase().includes(q) || p.category.toLowerCase().includes(q);
      const matchCat = categoryFilter === 'ALL' || p.category === categoryFilter;
      return matchSearch && matchCat;
    });
  }, [products, search, categoryFilter]);

  const addToCart = (product) => {
    if (product.stockQty <= 0) return;
    setError('');
    setCart((prev) => {
      const existing = prev.find((c) => c.product.productId === product.productId);
      if (existing) {
        if (existing.quantity >= product.stockQty) {
          setError(`Maximum available stock reached for "${product.productName}" (${product.stockQty} units).`);
          return prev;
        }
        return prev.map((c) =>
          c.product.productId === product.productId ? { ...c, quantity: c.quantity + 1 } : c
        );
      }
      return [...prev, { product, quantity: 1 }];
    });
  };

  const updateCartQty = (productId, delta) => {
    setError('');
    setCart((prev) =>
      prev
        .map((c) => {
          if (c.product.productId !== productId) return c;
          const nextQty = c.quantity + delta;
          if (nextQty > c.product.stockQty) {
            setError(`Cannot exceed available stock (${c.product.stockQty}) for "${c.product.productName}".`);
            return c;
          }
          return { ...c, quantity: nextQty };
        })
        .filter((c) => c.quantity > 0)
    );
  };

  const removeFromCart = (productId) => {
    setCart((prev) => prev.filter((c) => c.product.productId !== productId));
  };

  // FR-008: Automatic subtotal and total calculation
  const cartTotal = useMemo(() => {
    return cart.reduce((sum, item) => sum + Number(item.product.unitPrice) * item.quantity, 0);
  }, [cart]);

  const selectedCustomer = useMemo(() => {
    if (!selectedCustomerId) return null;
    return customers.find((c) => String(c.customerId) === String(selectedCustomerId)) || null;
  }, [customers, selectedCustomerId]);

  // FR-011: Credit Limit Overflow Check
  const projectedBalance = selectedCustomer ? Number(selectedCustomer.currentBalance) + cartTotal : 0;
  const creditLimitExceeded =
    saleType === 'CREDIT' &&
    selectedCustomer != null &&
    projectedBalance > Number(selectedCustomer.creditLimit);

  const handleCheckout = async (e) => {
    e.preventDefault();
    setError('');

    if (cart.length === 0) {
      setError('Please select at least one product before completing a sale.');
      return;
    }

    if (saleType === 'CREDIT' && !selectedCustomerId) {
      setError('Please select a registered customer for a Credit (Utang) sale.');
      return;
    }

    if (creditLimitExceeded) {
      setError(
        `Credit limit exceeded for ${selectedCustomer.fullName}! Projected balance (${formatPhp(
          projectedBalance
        )}) exceeds limit (${formatPhp(selectedCustomer.creditLimit)}).`
      );
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        saleType,
        customerId: selectedCustomerId ? Number(selectedCustomerId) : null,
        notes: notes.trim() || null,
        items: cart.map((item) => ({
          productId: item.product.productId,
          quantity: item.quantity,
        })),
      };
      const completed = await storeApi.createSale(token, payload);
      setReceipt(completed);
      setCart([]);
      setNotes('');
      await loadData();
    } catch (err) {
      setError(err.message || 'Failed to complete sale transaction.');
    } finally {
      setSubmitting(false);
    }
  };

  const filteredHistory = useMemo(() => {
    if (historyTypeFilter === 'ALL') return salesHistory;
    return salesHistory.filter((tx) => tx.saleType === historyTypeFilter);
  }, [salesHistory, historyTypeFilter]);

  return (
    <div className="dashboard-layout">
      <Navbar />

      <main className="dashboard-content">
        <div className="page-header-row">
          <div>
            <h1>Point of Sale & Credit Recording</h1>
            <p className="dashboard-subtext">
              Process instant Cash sales or charge Credit (Utang) purchases with automatic stock deduction & credit limit checks.
            </p>
          </div>
        </div>

        <div className="tab-bar">
          <button
            type="button"
            className={`tab-btn ${activeTab === 'pos' ? 'active' : ''}`}
            onClick={() => setActiveTab('pos')}
          >
            🛒 New Sale Terminal
          </button>
          <button
            type="button"
            className={`tab-btn ${activeTab === 'history' ? 'active' : ''}`}
            onClick={() => setActiveTab('history')}
          >
            🧾 Sales History ({salesHistory.length})
          </button>
        </div>

        {error && (
          <div className="alert alert-error" role="alert">
            <span>⚠️ {error}</span>
          </div>
        )}

        {loading ? (
          <div className="loading-card">Loading POS catalog & customer credit accounts...</div>
        ) : activeTab === 'pos' ? (
          <div className="pos-grid">
            {/* Left: Selectable Product Catalog */}
            <div className="section-card">
              <h3>Select Products</h3>
              <div className="toolbar">
                <div className="toolbar-search">
                  <input
                    type="text"
                    placeholder="Search items to add to cart..."
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                  />
                </div>
                <select value={categoryFilter} onChange={(e) => setCategoryFilter(e.target.value)}>
                  <option value="ALL">All Categories</option>
                  {categories.map((cat) => (
                    <option key={cat} value={cat}>
                      {cat}
                    </option>
                  ))}
                </select>
              </div>

              {filteredProducts.length === 0 ? (
                <div className="empty-state">No products found.</div>
              ) : (
                <div className="pos-catalog-grid">
                  {filteredProducts.map((p) => {
                    const inCartItem = cart.find((c) => c.product.productId === p.productId);
                    const outOfStock = p.stockQty <= 0;
                    return (
                      <button
                        type="button"
                        key={p.productId}
                        className={`pos-product-card ${inCartItem ? 'in-cart' : ''} ${
                          outOfStock ? 'disabled' : ''
                        }`}
                        disabled={outOfStock}
                        onClick={() => addToCart(p)}
                      >
                        <div>
                          <div className="pos-product-name">{p.productName}</div>
                          <div className="pos-product-category">{p.category}</div>
                        </div>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                          <span className="pos-product-price">{formatPhp(p.unitPrice)}</span>
                          <span
                            className={`badge ${
                              outOfStock
                                ? 'badge-danger'
                                : p.lowStock
                                ? 'badge-warning'
                                : 'badge-neutral'
                            }`}
                          >
                            {outOfStock ? 'Out' : `${p.stockQty} left`}
                          </span>
                        </div>
                        {inCartItem && (
                          <div style={{ fontSize: '11.5px', fontWeight: 700, color: 'var(--success)' }}>
                            In Cart: {inCartItem.quantity}x
                          </div>
                        )}
                      </button>
                    );
                  })}
                </div>
              )}
            </div>

            {/* Right: Live Transaction Cart & Checkout */}
            <div className="section-card pos-cart-panel">
              <h3>Current Sale Cart</h3>

              {cart.length === 0 ? (
                <div className="empty-state">
                  Tap any product on the left to start building a Cash or Utang sale.
                </div>
              ) : (
                <div>
                  {cart.map(({ product, quantity }) => (
                    <div key={product.productId} className="pos-cart-item">
                      <div style={{ flex: 1 }}>
                        <div style={{ fontWeight: 700, fontSize: '13.5px' }}>{product.productName}</div>
                        <div style={{ fontSize: '12px', color: 'var(--text-muted)' }}>
                          {formatPhp(product.unitPrice)} each
                        </div>
                      </div>
                      <div className="qty-stepper">
                        <button type="button" onClick={() => updateCartQty(product.productId, -1)}>
                          -
                        </button>
                        <span>{quantity}</span>
                        <button type="button" onClick={() => updateCartQty(product.productId, 1)}>
                          +
                        </button>
                      </div>
                      <div style={{ minWidth: '82px', textAlign: 'right', fontWeight: 700, fontSize: '13.5px' }}>
                        {formatPhp(Number(product.unitPrice) * quantity)}
                      </div>
                      <button
                        type="button"
                        className="modal-close"
                        onClick={() => removeFromCart(product.productId)}
                        title="Remove item"
                      >
                        &times;
                      </button>
                    </div>
                  ))}
                </div>
              )}

              <form onSubmit={handleCheckout}>
                <div className="sale-type-toggle">
                  <button
                    type="button"
                    className={`sale-type-btn ${saleType === 'CASH' ? 'active-cash' : ''}`}
                    onClick={() => setSaleType('CASH')}
                  >
                    💵 Cash Sale
                  </button>
                  <button
                    type="button"
                    className={`sale-type-btn ${saleType === 'CREDIT' ? 'active-credit' : ''}`}
                    onClick={() => setSaleType('CREDIT')}
                  >
                    📝 Credit (Utang)
                  </button>
                </div>

                {saleType === 'CREDIT' && (
                  <div className="form-group" style={{ marginBottom: '12px' }}>
                    <label htmlFor="posCustomer">Select Customer (Borrower)</label>
                    <select
                      id="posCustomer"
                      required
                      value={selectedCustomerId}
                      onChange={(e) => setSelectedCustomerId(e.target.value)}
                    >
                      <option value="">-- Choose Registered Customer --</option>
                      {customers.map((c) => (
                        <option key={c.customerId} value={c.customerId}>
                          {c.fullName} ({c.mobileNumber}) — Bal: {formatPhp(c.currentBalance)} /{' '}
                          {formatPhp(c.creditLimit)}
                        </option>
                      ))}
                    </select>

                    {selectedCustomer && (
                      <div className={`credit-bar-box ${creditLimitExceeded ? 'exceeded' : ''}`}>
                        <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                          <span>Current Balance:</span>
                          <strong>{formatPhp(selectedCustomer.currentBalance)}</strong>
                        </div>
                        <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                          <span>Projected After Sale:</span>
                          <strong className={creditLimitExceeded ? 'text-danger' : ''}>
                            {formatPhp(projectedBalance)}
                          </strong>
                        </div>
                        <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                          <span>Assigned Credit Limit:</span>
                          <strong>{formatPhp(selectedCustomer.creditLimit)}</strong>
                        </div>
                        <div style={{ display: 'flex', justifyContent: 'space-between' }}>
                          <span>Due Date:</span>
                          <span>{formatDate(selectedCustomer.dueDate)}</span>
                        </div>
                        <div className="progress-track">
                          <div
                            className={`progress-fill ${
                              creditLimitExceeded
                                ? 'danger'
                                : projectedBalance / Math.max(1, Number(selectedCustomer.creditLimit)) > 0.8
                                ? 'warn'
                                : ''
                            }`}
                            style={{
                              width: `${Math.min(
                                100,
                                (projectedBalance / Math.max(1, Number(selectedCustomer.creditLimit))) * 100
                              )}%`,
                            }}
                          />
                        </div>
                        {creditLimitExceeded && (
                          <div className="text-danger fw-bold" style={{ marginTop: '4px' }}>
                            🚫 Blocked: Purchase exceeds customer credit limit!
                          </div>
                        )}
                      </div>
                    )}
                  </div>
                )}

                <div className="form-group" style={{ marginBottom: '8px' }}>
                  <label htmlFor="saleNotes">Transaction Note (Optional)</label>
                  <input
                    id="saleNotes"
                    type="text"
                    placeholder="e.g., Morning groceries"
                    value={notes}
                    onChange={(e) => setNotes(e.target.value)}
                  />
                </div>

                <div className="cart-total-row">
                  <span>Total Amount</span>
                  <span>{formatPhp(cartTotal)}</span>
                </div>

                <button
                  type="submit"
                  className={`btn btn-block ${saleType === 'CASH' ? 'btn-success' : 'btn-primary'}`}
                  disabled={submitting || cart.length === 0 || creditLimitExceeded}
                >
                  {submitting
                    ? 'Processing Transaction...'
                    : saleType === 'CASH'
                    ? `Complete Cash Sale (${formatPhp(cartTotal)})`
                    : `Record Credit (Utang) Sale (${formatPhp(cartTotal)})`}
                </button>
              </form>
            </div>
          </div>
        ) : (
          /* Sales History Tab */
          <div className="section-card">
            <div className="toolbar">
              <select value={historyTypeFilter} onChange={(e) => setHistoryTypeFilter(e.target.value)}>
                <option value="ALL">All Sales Types</option>
                <option value="CASH">Cash Sales Only</option>
                <option value="CREDIT">Credit (Utang) Sales Only</option>
              </select>
            </div>

            {filteredHistory.length === 0 ? (
              <div className="empty-state">No sales transactions recorded yet.</div>
            ) : (
              <div className="data-table-wrapper">
                <table className="data-table">
                  <thead>
                    <tr>
                      <th>ID</th>
                      <th>Date & Time</th>
                      <th>Type</th>
                      <th>Customer</th>
                      <th>Items</th>
                      <th className="text-right">Total</th>
                      <th>Status</th>
                      <th>Receipt</th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredHistory.map((tx) => (
                      <tr key={tx.transactionId}>
                        <td className="fw-bold">#{tx.transactionId}</td>
                        <td>{formatDateTime(tx.createdAt)}</td>
                        <td>
                          <span className={`badge ${tx.saleType === 'CASH' ? 'badge-success' : 'badge-info'}`}>
                            {tx.saleType}
                          </span>
                        </td>
                        <td>{tx.customerName || 'Walk-in Cash'}</td>
                        <td>
                          {tx.items.map((i) => `${i.quantity}x ${i.productName}`).join(', ')}
                        </td>
                        <td className="text-right fw-bold">{formatPhp(tx.totalAmount)}</td>
                        <td>
                          <span
                            className={`badge ${
                              tx.status === 'COMPLETED' || tx.status === 'PAID'
                                ? 'badge-success'
                                : tx.status === 'PARTIALLY_PAID'
                                ? 'badge-warning'
                                : 'badge-danger'
                            }`}
                          >
                            {tx.status.replace('_', ' ')}
                          </span>
                        </td>
                        <td>
                          <button
                            type="button"
                            className="btn btn-secondary btn-xs"
                            onClick={() => setReceipt(tx)}
                          >
                            View
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <PaginationBar
                  page={historyPage}
                  totalPages={historyPageInfo.totalPages}
                  totalElements={historyPageInfo.totalElements}
                  label="transactions"
                  onPageChange={setHistoryPage}
                />
              </div>
            )}
          </div>
        )}
      </main>

      {/* Sale Receipt Modal */}
      {receipt && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-card">
            <div className="modal-header">
              <h3>Transaction Receipt #{receipt.transactionId}</h3>
              <button type="button" className="modal-close" onClick={() => setReceipt(null)}>
                &times;
              </button>
            </div>

            <div className="alert alert-success">
              <span>
                ✅ {receipt.saleType === 'CASH' ? 'Cash Sale completed' : 'Credit (Utang) Sale recorded'} and inventory updated automatically.
              </span>
            </div>

            <div style={{ fontSize: '13.5px', marginBottom: '14px', display: 'grid', gap: '4px' }}>
              <div>
                <strong>Date:</strong> {formatDateTime(receipt.createdAt)}
              </div>
              <div>
                <strong>Sale Type:</strong> {receipt.saleType} ({receipt.status.replace('_', ' ')})
              </div>
              <div>
                <strong>Customer:</strong> {receipt.customerName || 'Walk-in Cash Customer'}
                {receipt.customerMobile ? ` (${receipt.customerMobile})` : ''}
              </div>
              {receipt.saleType === 'CREDIT' && receipt.customerUpdatedBalance != null && (
                <div>
                  <strong>Updated Customer Utang Balance:</strong>{' '}
                  <span className="fw-bold text-danger">{formatPhp(receipt.customerUpdatedBalance)}</span>
                </div>
              )}
              {receipt.notes && (
                <div>
                  <strong>Notes:</strong> {receipt.notes}
                </div>
              )}
            </div>

            <div className="data-table-wrapper" style={{ marginBottom: '14px' }}>
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Item</th>
                    <th className="text-center">Qty</th>
                    <th className="text-right">Price</th>
                    <th className="text-right">Subtotal</th>
                  </tr>
                </thead>
                <tbody>
                  {receipt.items.map((item) => (
                    <tr key={item.itemId || `${item.productId}-${item.productName}`}>
                      <td>{item.productName}</td>
                      <td className="text-center">{item.quantity}</td>
                      <td className="text-right">{formatPhp(item.unitPrice)}</td>
                      <td className="text-right fw-bold">{formatPhp(item.subtotal)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="cart-total-row" style={{ marginTop: 0 }}>
              <span>Total</span>
              <span>{formatPhp(receipt.totalAmount)}</span>
            </div>

            {receipt.alertsTriggered && receipt.alertsTriggered.length > 0 && (
              <div className="alert alert-info" style={{ flexDirection: 'column', alignItems: 'flex-start' }}>
                <strong>Automated SMS Notifications:</strong>
                {receipt.alertsTriggered.map((msg, idx) => (
                  <div key={idx}>📱 {msg}</div>
                ))}
              </div>
            )}

            <div className="modal-footer">
              <button type="button" className="btn btn-primary" onClick={() => setReceipt(null)}>
                Done
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
