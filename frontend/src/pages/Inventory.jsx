import { useState, useEffect, useCallback } from 'react';
import { Navbar } from '../components/Navbar';
import { PaginationBar } from '../components/PaginationBar';
import { useAuth } from '../context/AuthContext';
import { storeApi, formatPhp } from '../api/store';

const EMPTY_FORM = {
  productName: '',
  category: 'Beverages',
  unitPrice: '',
  costPrice: '',
  stockQty: '',
  reorderThreshold: '5',
};

const SUGGESTED_CATEGORIES = [
  'Beverages',
  'Canned Goods',
  'Condiments',
  'Dairy & Milk',
  'Household',
  'Instant Noodles',
  'Personal Care',
  'Rice & Grains',
  'Snacks',
  'Other',
];

export function Inventory() {
  const { token } = useAuth();
  const [products, setProducts] = useState([]);
  const [categories, setCategories] = useState([]);
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [successMsg, setSuccessMsg] = useState('');

  // Filters & Pagination (FR-006)
  const [search, setSearch] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [page, setPage] = useState(0);
  const [pageInfo, setPageInfo] = useState({ totalPages: 1, totalElements: 0 });
  const [deletingId, setDeletingId] = useState(null);

  // Add / Edit Product Modal (FR-002, FR-003)
  const [showProductModal, setShowProductModal] = useState(false);
  const [editingProduct, setEditingProduct] = useState(null);
  const [formData, setFormData] = useState(EMPTY_FORM);
  const [formError, setFormError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  // Manual Stock Adjustment Modal (FR-004)
  const [stockModalProduct, setStockModalProduct] = useState(null);
  const [adjustMode, setAdjustMode] = useState('ADD');
  const [adjustQty, setAdjustQty] = useState('1');
  const [adjustReason, setAdjustReason] = useState('');
  const [adjustError, setAdjustError] = useState('');

  const loadProducts = useCallback(async () => {
    try {
      setError('');
      const data = await storeApi.listProducts(token, {
        search,
        category: categoryFilter,
        status: statusFilter,
        page,
        size: 10,
      });
      setProducts(data.products || []);
      setCategories(data.categories || []);
      setSummary(data.summary || null);
      setPageInfo({
        totalPages: data.totalPages || 1,
        totalElements: data.totalElements ?? (data.products ? data.products.length : 0),
      });
    } catch (err) {
      setError(err.message || 'Failed to load product catalog.');
    } finally {
      setLoading(false);
    }
  }, [token, search, categoryFilter, statusFilter, page]);

  useEffect(() => {
    setPage(0);
  }, [search, categoryFilter, statusFilter]);

  useEffect(() => {
    const timer = setTimeout(() => {
      loadProducts();
    }, 150);
    return () => clearTimeout(timer);
  }, [loadProducts]);

  const openAddModal = () => {
    setEditingProduct(null);
    setFormData(EMPTY_FORM);
    setFormError('');
    setShowProductModal(true);
  };

  const openEditModal = (product) => {
    setEditingProduct(product);
    setFormData({
      productName: product.productName,
      category: product.category,
      unitPrice: String(product.unitPrice),
      costPrice: String(product.costPrice),
      stockQty: String(product.stockQty),
      reorderThreshold: String(product.reorderThreshold),
    });
    setFormError('');
    setShowProductModal(true);
  };

  const handleSaveProduct = async (e) => {
    e.preventDefault();
    setFormError('');

    const unitPrice = parseFloat(formData.unitPrice);
    const costPrice = parseFloat(formData.costPrice);
    const stockQty = parseInt(formData.stockQty, 10);
    const reorderThreshold = parseInt(formData.reorderThreshold, 10);

    if (!formData.productName.trim()) {
      setFormError('Product name is required.');
      return;
    }
    if (Number.isNaN(unitPrice) || unitPrice <= 0) {
      setFormError('Unit selling price must be greater than PHP 0.00.');
      return;
    }
    if (Number.isNaN(costPrice) || costPrice < 0) {
      setFormError('Cost price cannot be negative.');
      return;
    }
    if (Number.isNaN(stockQty) || stockQty < 0) {
      setFormError('Stock quantity cannot be negative.');
      return;
    }
    if (Number.isNaN(reorderThreshold) || reorderThreshold < 0) {
      setFormError('Reorder threshold cannot be negative.');
      return;
    }

    setSubmitting(true);
    try {
      const payload = {
        productName: formData.productName.trim(),
        category: formData.category.trim(),
        unitPrice,
        costPrice,
        stockQty,
        reorderThreshold,
      };
      if (editingProduct) {
        await storeApi.updateProduct(token, editingProduct.productId, payload);
        setSuccessMsg(`Updated product "${payload.productName}" successfully.`);
      } else {
        await storeApi.createProduct(token, payload);
        setSuccessMsg(`Added new product "${payload.productName}" to inventory.`);
      }
      setShowProductModal(false);
      await loadProducts();
    } catch (err) {
      setFormError(err.message || 'Failed to save product.');
    } finally {
      setSubmitting(false);
    }
  };

  const openStockModal = (product, defaultMode = 'ADD') => {
    setStockModalProduct(product);
    setAdjustMode(defaultMode);
    setAdjustQty('1');
    setAdjustReason(defaultMode === 'ADD' ? 'New supply delivery' : 'Damaged / expired stock');
    setAdjustError('');
  };

  const handleStockAdjust = async (e) => {
    e.preventDefault();
    setAdjustError('');
    const qty = parseInt(adjustQty, 10);
    if (Number.isNaN(qty) || qty <= 0) {
      setAdjustError('Please enter a positive whole number quantity.');
      return;
    }
    const delta = adjustMode === 'ADD' ? qty : -qty;
    setSubmitting(true);
    try {
      const res = await storeApi.adjustStock(token, stockModalProduct.productId, {
        delta,
        reason: adjustReason.trim(),
      });
      const alertInfo = res.alert ? ` ${res.alert}` : '';
      setSuccessMsg(
        `Adjusted stock for "${stockModalProduct.productName}": ${res.previousStockQty} -> ${res.newStockQty} units.${alertInfo}`
      );
      setStockModalProduct(null);
      await loadProducts();
    } catch (err) {
      setAdjustError(err.message || 'Failed to adjust stock.');
    } finally {
      setSubmitting(false);
    }
  };

  const handleDeleteProduct = async (product) => {
    if (deletingId) return;
    if (!window.confirm(`Remove "${product.productName}" from the active product catalog?`)) {
      return;
    }
    setDeletingId(product.productId);
    try {
      setError('');
      const res = await storeApi.deleteProduct(token, product.productId);
      setSuccessMsg(res.message || 'Product removed.');
      await loadProducts();
    } catch (err) {
      setError(err.message || 'Failed to delete product.');
    } finally {
      setDeletingId(null);
    }
  };

  const renderStatusBadge = (status) => {
    if (status === 'OUT_OF_STOCK') {
      return <span className="badge badge-danger">Out of Stock</span>;
    }
    if (status === 'LOW_STOCK') {
      return <span className="badge badge-warning">Low Stock</span>;
    }
    return <span className="badge badge-success">In Stock</span>;
  };

  return (
    <div className="dashboard-layout">
      <Navbar />

      <main className="dashboard-content">
        <div className="page-header-row">
          <div>
            <h1>Product Catalog & Stock Management</h1>
            <p className="dashboard-subtext">
              Manage sari-sari store products, monitor reorder thresholds, and adjust live stock quantities.
            </p>
          </div>
          <div className="page-header-actions">
            <button type="button" className="btn btn-primary" onClick={openAddModal}>
              + Add New Product
            </button>
          </div>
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

        {summary && (
          <div className="stats-grid">
            <div className="stat-card">
              <div className="stat-icon">📦</div>
              <div className="stat-info">
                <span className="stat-label">Active Products</span>
                <span className="stat-value">{summary.totalProducts}</span>
              </div>
            </div>
            <div className="stat-card">
              <div className="stat-icon">⚠️</div>
              <div className="stat-info">
                <span className="stat-label">Low / Out of Stock</span>
                <span className="stat-value text-danger">
                  {summary.lowStockCount + summary.outOfStockCount} Items
                </span>
              </div>
            </div>
            <div className="stat-card">
              <div className="stat-icon">🏷️</div>
              <div className="stat-info">
                <span className="stat-label">Inventory Cost Value</span>
                <span className="stat-value">{formatPhp(summary.totalCostValuation)}</span>
              </div>
            </div>
            <div className="stat-card">
              <div className="stat-icon">💰</div>
              <div className="stat-info">
                <span className="stat-label">Inventory Retail Value</span>
                <span className="stat-value">{formatPhp(summary.totalRetailValuation)}</span>
              </div>
            </div>
          </div>
        )}

        <div className="section-card">
          <div className="toolbar">
            <div className="toolbar-search">
              <input
                type="text"
                placeholder="Search products by name or category..."
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                aria-label="Search products"
              />
            </div>
            <select
              value={categoryFilter}
              onChange={(e) => setCategoryFilter(e.target.value)}
              aria-label="Filter by category"
            >
              <option value="ALL">All Categories</option>
              {categories.map((cat) => (
                <option key={cat} value={cat}>
                  {cat}
                </option>
              ))}
            </select>
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              aria-label="Filter by stock status"
            >
              <option value="ALL">All Stock Statuses</option>
              <option value="IN_STOCK">In Stock</option>
              <option value="LOW_STOCK">Low Stock</option>
              <option value="OUT_OF_STOCK">Out of Stock</option>
            </select>
          </div>

          {loading ? (
            <div className="empty-state">Loading live inventory catalog...</div>
          ) : products.length === 0 ? (
            <div className="empty-state">
              No products matched your current filter. Click <strong>+ Add New Product</strong> to add items.
            </div>
          ) : (
            <div className="data-table-wrapper">
              <table className="data-table">
                <thead>
                  <tr>
                    <th>Product Name</th>
                    <th>Category</th>
                    <th className="text-right">Cost Price</th>
                    <th className="text-right">Unit Price</th>
                    <th className="text-center">Stock Qty</th>
                    <th className="text-center">Reorder Min</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {products.map((p) => (
                    <tr
                      key={p.productId}
                      className={
                        p.stockStatus === 'OUT_OF_STOCK'
                          ? 'row-out-of-stock'
                          : p.stockStatus === 'LOW_STOCK'
                          ? 'row-low-stock'
                          : ''
                      }
                    >
                      <td className="fw-bold">{p.productName}</td>
                      <td>{p.category}</td>
                      <td className="text-right">{formatPhp(p.costPrice)}</td>
                      <td className="text-right fw-bold">{formatPhp(p.unitPrice)}</td>
                      <td className="text-center fw-bold">{p.stockQty}</td>
                      <td className="text-center text-muted">{p.reorderThreshold}</td>
                      <td>{renderStatusBadge(p.stockStatus)}</td>
                      <td>
                        <div className="table-actions">
                          <button
                            type="button"
                            className="btn btn-success btn-xs"
                            onClick={() => openStockModal(p, 'ADD')}
                            title="Restock product"
                          >
                            + Stock
                          </button>
                          <button
                            type="button"
                            className="btn btn-secondary btn-xs"
                            onClick={() => openStockModal(p, 'DEDUCT')}
                            title="Deduct damaged or spoiled stock"
                          >
                            - Deduct
                          </button>
                          <button
                            type="button"
                            className="btn btn-secondary btn-xs"
                            onClick={() => openEditModal(p)}
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            className="btn btn-outline-danger btn-xs"
                            disabled={deletingId === p.productId}
                            onClick={() => handleDeleteProduct(p)}
                          >
                            {deletingId === p.productId ? 'Removing...' : 'Delete'}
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
                label="products"
                onPageChange={setPage}
              />
            </div>
          )}
        </div>
      </main>

      {/* Add / Edit Product Modal */}
      {showProductModal && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-card">
            <div className="modal-header">
              <h3>{editingProduct ? 'Edit Product Details' : 'Add New Store Product'}</h3>
              <button type="button" className="modal-close" onClick={() => setShowProductModal(false)}>
                &times;
              </button>
            </div>

            {formError && (
              <div className="alert alert-error" role="alert">
                <span>⚠️ {formError}</span>
              </div>
            )}

            <form onSubmit={handleSaveProduct} className="auth-form">
              <div className="form-group">
                <label htmlFor="productName">Product Name</label>
                <input
                  id="productName"
                  type="text"
                  required
                  placeholder="e.g., Lucky Me Pancit Canton Calamansi"
                  value={formData.productName}
                  onChange={(e) => setFormData({ ...formData, productName: e.target.value })}
                />
              </div>

              <div className="form-group">
                <label htmlFor="category">Category</label>
                <select
                  id="category"
                  value={formData.category}
                  onChange={(e) => setFormData({ ...formData, category: e.target.value })}
                >
                  {SUGGESTED_CATEGORIES.map((cat) => (
                    <option key={cat} value={cat}>
                      {cat}
                    </option>
                  ))}
                </select>
              </div>

              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="costPrice">Cost Price (PHP)</label>
                  <input
                    id="costPrice"
                    type="number"
                    step="0.01"
                    min="0"
                    required
                    placeholder="14.00"
                    value={formData.costPrice}
                    onChange={(e) => setFormData({ ...formData, costPrice: e.target.value })}
                  />
                </div>
                <div className="form-group">
                  <label htmlFor="unitPrice">Unit Selling Price (PHP)</label>
                  <input
                    id="unitPrice"
                    type="number"
                    step="0.01"
                    min="0.01"
                    required
                    placeholder="18.00"
                    value={formData.unitPrice}
                    onChange={(e) => setFormData({ ...formData, unitPrice: e.target.value })}
                  />
                </div>
              </div>

              <div className="form-row">
                <div className="form-group">
                  <label htmlFor="stockQty">Current Stock Quantity</label>
                  <input
                    id="stockQty"
                    type="number"
                    min="0"
                    required
                    placeholder="25"
                    value={formData.stockQty}
                    onChange={(e) => setFormData({ ...formData, stockQty: e.target.value })}
                  />
                </div>
                <div className="form-group">
                  <label htmlFor="reorderThreshold">Reorder Threshold</label>
                  <input
                    id="reorderThreshold"
                    type="number"
                    min="0"
                    required
                    placeholder="5"
                    value={formData.reorderThreshold}
                    onChange={(e) => setFormData({ ...formData, reorderThreshold: e.target.value })}
                  />
                </div>
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setShowProductModal(false)}
                >
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary" disabled={submitting}>
                  {submitting ? 'Saving...' : editingProduct ? 'Save Changes' : 'Create Product'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Manual Stock Adjustment Modal (FR-004) */}
      {stockModalProduct && (
        <div className="modal-backdrop" role="dialog" aria-modal="true">
          <div className="modal-card">
            <div className="modal-header">
              <h3>Adjust Stock: {stockModalProduct.productName}</h3>
              <button type="button" className="modal-close" onClick={() => setStockModalProduct(null)}>
                &times;
              </button>
            </div>

            <p className="dashboard-subtext" style={{ marginBottom: '14px' }}>
              Current Stock: <strong>{stockModalProduct.stockQty} units</strong> • Reorder Threshold:{' '}
              <strong>{stockModalProduct.reorderThreshold} units</strong>
            </p>

            {adjustError && (
              <div className="alert alert-error" role="alert">
                <span>⚠️ {adjustError}</span>
              </div>
            )}

            <form onSubmit={handleStockAdjust} className="auth-form">
              <div className="sale-type-toggle">
                <button
                  type="button"
                  className={`sale-type-btn ${adjustMode === 'ADD' ? 'active-cash' : ''}`}
                  onClick={() => {
                    setAdjustMode('ADD');
                    setAdjustReason('New supply delivery');
                  }}
                >
                  + Add Supply
                </button>
                <button
                  type="button"
                  className={`sale-type-btn ${adjustMode === 'DEDUCT' ? 'active-credit' : ''}`}
                  onClick={() => {
                    setAdjustMode('DEDUCT');
                    setAdjustReason('Damaged / expired stock');
                  }}
                >
                  - Deduct Stock
                </button>
              </div>

              <div className="form-group">
                <label htmlFor="adjustQty">Quantity (Units)</label>
                <input
                  id="adjustQty"
                  type="number"
                  min="1"
                  required
                  value={adjustQty}
                  onChange={(e) => setAdjustQty(e.target.value)}
                />
              </div>

              <div className="form-group">
                <label htmlFor="adjustReason">Adjustment Reason</label>
                <input
                  id="adjustReason"
                  type="text"
                  placeholder="e.g., Restock from wholesaler or damaged packaging"
                  value={adjustReason}
                  onChange={(e) => setAdjustReason(e.target.value)}
                />
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => setStockModalProduct(null)}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className={`btn ${adjustMode === 'ADD' ? 'btn-success' : 'btn-primary'}`}
                  disabled={submitting}
                >
                  {submitting
                    ? 'Updating...'
                    : adjustMode === 'ADD'
                    ? 'Confirm Restock'
                    : 'Confirm Deduction'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
