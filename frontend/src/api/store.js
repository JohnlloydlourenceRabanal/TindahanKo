const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api';

async function handleResponse(response, { isPublic = false } = {}) {
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    if (response.status === 401 && !isPublic && typeof window !== 'undefined') {
      window.dispatchEvent(new CustomEvent('tindahanko:session-expired'));
    }
    const errorMsg =
      data?.message ||
      (data?.fieldErrors ? Object.values(data.fieldErrors).join(', ') : 'An unexpected error occurred');
    const error = new Error(errorMsg);
    error.status = response.status;
    error.data = data;
    throw error;
  }
  return data;
}

function authHeaders(token) {
  return {
    Authorization: `Bearer ${token}`,
    'Content-Type': 'application/json',
  };
}

export const storeApi = {
  // === Feature 1: Product & Stock Management ===
  async listProducts(token, { search = '', category = '', status = '', page = 0, size = 10 } = {}) {
    const params = new URLSearchParams();
    if (search) params.set('search', search);
    if (category && category !== 'ALL') params.set('category', category);
    if (status && status !== 'ALL') params.set('status', status);
    params.set('page', String(page));
    params.set('size', String(size));
    const qs = `?${params.toString()}`;
    const res = await fetch(`${API_BASE_URL}/owner/products${qs}`, {
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  async createProduct(token, payload) {
    const res = await fetch(`${API_BASE_URL}/owner/products`, {
      method: 'POST',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    });
    return handleResponse(res);
  },

  async updateProduct(token, productId, payload) {
    const res = await fetch(`${API_BASE_URL}/owner/products/${productId}`, {
      method: 'PUT',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    });
    return handleResponse(res);
  },

  async adjustStock(token, productId, payload) {
    const res = await fetch(`${API_BASE_URL}/owner/products/${productId}/stock`, {
      method: 'PATCH',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    });
    return handleResponse(res);
  },

  async deleteProduct(token, productId) {
    const res = await fetch(`${API_BASE_URL}/owner/products/${productId}`, {
      method: 'DELETE',
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  // === Feature 2: Point of Sale & Credit Recording ===
  async createSale(token, payload) {
    const res = await fetch(`${API_BASE_URL}/owner/sales`, {
      method: 'POST',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    });
    return handleResponse(res);
  },

  async listSales(token, { type = '', customerId = '', page = 0, size = 10 } = {}) {
    const params = new URLSearchParams();
    if (type && type !== 'ALL') params.set('type', type);
    if (customerId) params.set('customerId', customerId);
    params.set('page', String(page));
    params.set('size', String(size));
    const qs = `?${params.toString()}`;
    const res = await fetch(`${API_BASE_URL}/owner/sales${qs}`, {
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  // === Feature 3: Customer Utang Ledger ===
  async listCustomers(token, { search = '', filter = 'ALL', page = 0, size = 10 } = {}) {
    const params = new URLSearchParams();
    if (search) params.set('search', search);
    if (filter && filter !== 'ALL') params.set('filter', filter);
    params.set('page', String(page));
    params.set('size', String(size));
    const qs = `?${params.toString()}`;
    const res = await fetch(`${API_BASE_URL}/owner/customers${qs}`, {
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  async lookupUserByMobile(token, mobileNumber) {
    const params = new URLSearchParams({ mobileNumber });
    const res = await fetch(`${API_BASE_URL}/owner/customers/lookup-by-mobile?${params.toString()}`, {
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  async createCustomer(token, payload) {
    const res = await fetch(`${API_BASE_URL}/owner/customers`, {
      method: 'POST',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    });
    return handleResponse(res);
  },

  async updateCustomer(token, customerId, payload) {
    const res = await fetch(`${API_BASE_URL}/owner/customers/${customerId}`, {
      method: 'PUT',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    });
    return handleResponse(res);
  },

  async deleteCustomer(token, customerId) {
    const res = await fetch(`${API_BASE_URL}/owner/customers/${customerId}`, {
      method: 'DELETE',
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  async getCustomerLedger(token, customerId) {
    const res = await fetch(`${API_BASE_URL}/owner/customers/${customerId}/ledger`, {
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  async recordPayment(token, customerId, payload) {
    const res = await fetch(`${API_BASE_URL}/owner/customers/${customerId}/payments`, {
      method: 'POST',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    });
    return handleResponse(res);
  },

  async sendCustomerReminder(token, customerId) {
    const res = await fetch(`${API_BASE_URL}/owner/customers/${customerId}/remind`, {
      method: 'POST',
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  // === Feature 4: Customer Balance Portal ===
  async lookupPublicBalance(mobileNumber) {
    const params = new URLSearchParams({ mobileNumber });
    const res = await fetch(`${API_BASE_URL}/portal/balance?${params.toString()}`, {
      headers: { 'Content-Type': 'application/json' },
    });
    return handleResponse(res, { isPublic: true });
  },

  async getMyCustomerPortal(token) {
    const res = await fetch(`${API_BASE_URL}/customer/portal`, {
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  async submitOnlinePayment(token, payload) {
    const res = await fetch(`${API_BASE_URL}/customer/portal/payments`, {
      method: 'POST',
      headers: authHeaders(token),
      body: JSON.stringify(payload),
    });
    return handleResponse(res);
  },

  // === Feature 5: Automated SMS Notification System ===
  async listSmsLogs(token, { type = 'ALL', status = 'ALL', page = 0, size = 10 } = {}) {
    const params = new URLSearchParams();
    if (type && type !== 'ALL') params.set('type', type);
    if (status && status !== 'ALL') params.set('status', status);
    params.set('page', String(page));
    params.set('size', String(size));
    const qs = `?${params.toString()}`;
    const res = await fetch(`${API_BASE_URL}/owner/sms/logs${qs}`, {
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  async sendOverdueReminders(token) {
    const res = await fetch(`${API_BASE_URL}/owner/sms/remind-overdue`, {
      method: 'POST',
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  async triggerLowStockCheck(token) {
    const res = await fetch(`${API_BASE_URL}/owner/sms/check-low-stock`, {
      method: 'POST',
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  // === Feature 7: Sales & Receivables Analytics + 1-Click Export ===
  async getAnalytics(token) {
    const res = await fetch(`${API_BASE_URL}/owner/analytics`, {
      headers: authHeaders(token),
    });
    return handleResponse(res);
  },

  async exportReport(token, type, format) {
    const params = new URLSearchParams({ type, format });
    const res = await fetch(`${API_BASE_URL}/owner/analytics/export?${params.toString()}`, {
      headers: { Authorization: `Bearer ${token}` },
    });
    if (!res.ok) {
      if (res.status === 401 && typeof window !== 'undefined') {
        window.dispatchEvent(new CustomEvent('tindahanko:session-expired'));
      }
      const errData = await res.json().catch(() => null);
      throw new Error(errData?.message || 'Failed to export report.');
    }
    const blob = await res.blob();
    const disposition = res.headers.get('Content-Disposition') || '';
    const match = disposition.match(/filename="?([^"]+)"?/);
    const filename = match ? match[1] : `tindahanko-${type}.${format}`;

    const url = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    window.URL.revokeObjectURL(url);
    return filename;
  },
};

export function formatPhp(value) {
  const num = Number(value ?? 0);
  return `PHP ${num.toLocaleString('en-PH', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export function formatDateTime(iso) {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString('en-PH', {
    month: 'short',
    day: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function formatDate(isoDate) {
  if (!isoDate) return 'No due date';
  const d = new Date(`${isoDate}T00:00:00`);
  if (Number.isNaN(d.getTime())) return isoDate;
  return d.toLocaleDateString('en-PH', { month: 'short', day: '2-digit', year: 'numeric' });
}
