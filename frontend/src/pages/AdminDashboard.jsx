import React, { useState, useEffect, useCallback, useRef } from 'react';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../services/api';
import AdminOverviewSection from '../components/admin/AdminOverviewSection';
import AdminModals from '../components/admin/AdminModals';
import '../admin-dashboard.css';

const ORDER_STATUSES = ['Placed', 'Packed', 'Shipped', 'Delivered', 'Cancelled'];

export default function AdminDashboard({ navigateTo }) {
  const { currentUser, logout } = useAuth();

  // Security guard: prevent non-admin rendering
  useEffect(() => {
    if (!currentUser || currentUser.role !== 'ADMIN') {
      navigateTo('admin-login');
    }
  }, [currentUser, navigateTo]);

  const [activeTab, setActiveTab] = useState('dashboard');
  const [dashboardPeriod, setDashboardPeriod] = useState('all'); // 'all' | 'day' | 'month' | 'year'
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [notifOpen, setNotifOpen] = useState(false);
  const [profileMenuOpen, setProfileMenuOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  const handleAdminLogout = async () => {
    if (loggingOut) return;
    setLoggingOut(true);
    setNotifOpen(false);
    setProfileMenuOpen(false);
    setMobileMenuOpen(false);
    try {
      await logout();
    } finally {
      setLoggingOut(false);
      navigateTo('admin-login');
    }
  };

  // Loading & error states
  const [overviewLoading, setOverviewLoading] = useState(true);
  const [overviewError, setOverviewError] = useState('');

  // Real DB Overview state (no hardcoded dummy numbers)
  const [overview, setOverview] = useState({
    totalSkus: 0,
    totalStock: 0,
    lowStockCount: 0,
    outOfStockCount: 0,
    totalSales: 0,
    totalOrders: 0,
    totalCustomers: 0,
    averageOrderValue: 0,
    categoryDistribution: {},
    bestSellingThisMonth: null,
    topSelling: [],
    rankedProducts: [],
    lowStock: [],
    recentOrders: [],
    salesChart: {
      todaySales: 0,
      yesterdaySales: 0,
      thisWeekSales: 0,
      thisMonthSales: 0,
      sevenDaySeries: [],
    },
  });

  // Global Admin Search
  const [globalQuery, setGlobalQuery] = useState('');
  const [searchResults, setSearchResults] = useState(null);
  const [searchingGlobal, setSearchingGlobal] = useState(false);

  // Bottom Ranked Products section controls handled inside AdminOverviewSection

  // Products & Categories
  const [products, setProducts] = useState([]);
  const [categories, setCategories] = useState([]);
  const [selectedCategoryFilter, setSelectedCategoryFilter] = useState('All');
  const [productListSearch, setProductListSearch] = useState('');
  const [priceEditMap, setPriceEditMap] = useState({});

  // Size-wise Restock Modal
  const [restockModalProduct, setRestockModalProduct] = useState(null);
  const [sizeStockDraft, setSizeStockDraft] = useState({});
  const [savingStock, setSavingStock] = useState(false);

  // Add Product Form
  const [newProductForm, setNewProductForm] = useState({
    name: '',
    category: 'Men',
    price: '',
    stock: '',
    description: '',
    imageUrl: '',
  });
  const [addingProduct, setAddingProduct] = useState(false);

  // Orders & Order Detail Modal
  const [allOrders, setAllOrders] = useState([]);
  const [orderDetail, setOrderDetail] = useState(null);
  const [returnDraft, setReturnDraft] = useState({ returnStatus: 'NONE', returnReason: '', refundAmount: '' });

  // Customers & Customer Detail Modal
  const [customers, setCustomers] = useState([]);
  const [customerSearch, setCustomerSearch] = useState('');
  const [customerDetail, setCustomerDetail] = useState(null);
  const [loadingCustomerId, setLoadingCustomerId] = useState(null);

  // Analytics
  const [reportType, setReportType] = useState('daily');
  const [reportDate, setReportDate] = useState(new Date().toISOString().split('T')[0]);
  const [reportYear, setReportYear] = useState(new Date().getFullYear());
  const [reportMonth, setReportMonth] = useState(new Date().getMonth() + 1);
  const [analyticsData, setAnalyticsData] = useState(null);

  // Reviews Moderation
  const [reviews, setReviews] = useState([]);
  const [verifiedReviewsOnly, setVerifiedReviewsOnly] = useState(true);

  // New Category
  const [newCategoryName, setNewCategoryName] = useState('');

  // Coupons
  const [coupons, setCoupons] = useState([]);
  const [editingCouponId, setEditingCouponId] = useState(null);
  const [couponForm, setCouponForm] = useState({
    code: '',
    discountType: 'PERCENT',
    discountValue: '',
    minOrderAmount: '499',
    maxDiscountAmount: '',
    active: true,
    firstOrderOnly: false,
    description: '',
  });

  // Store Settings (Payments Test Key & Help Settings)
  const [storeSettings, setStoreSettings] = useState({
    storeName: 'ShopKart',
    supportPhone: '',
    supportEmail: '',
    supportHours: '',
    razorpayTestKeyId: '',
    livePaymentBlockedMessage: 'Live payment blocked until KYC is complete.',
  });
  const [testKeyInput, setTestKeyInput] = useState('');

  // Reports Log & Audit Log
  const [reportLogs, setReportLogs] = useState([]);
  const [auditLogs, setAuditLogs] = useState([]);
  const [exportingFormat, setExportingFormat] = useState(null);

  // Chatbot & FAQ Manager
  const [chatOverview, setChatOverview] = useState({
    totalSessions: 0,
    totalMessages: 0,
    openUnansweredCount: 0,
    totalFaqs: 0,
    recentMessages: [],
    unansweredMessages: [],
  });
  const [faqs, setFaqs] = useState([]);
  const [editingFaqId, setEditingFaqId] = useState(null);
  const [resolvingMsgId, setResolvingMsgId] = useState(null);
  const [faqForm, setFaqForm] = useState({
    question: '',
    answer: '',
    keywords: '',
    category: 'GENERAL',
    active: true,
  });

  // Customer Support Queries & Admin Security Password state
  const [customerQueries, setCustomerQueries] = useState([]);
  const [queryReplyDrafts, setQueryReplyDrafts] = useState({});
  const [replyingQueryId, setReplyingQueryId] = useState(null);
  const [adminPwForm, setAdminPwForm] = useState({ currentPassword: '', newPassword: '', confirmPassword: '' });
  const [savingAdminPw, setSavingAdminPw] = useState(false);

  const [toast, setToast] = useState(null);
  const [orderNotifications, setOrderNotifications] = useState([]);
  const [unreadOrderNotifs, setUnreadOrderNotifs] = useState(0);
  const latestNotifIdRef = useRef(0);

  const showToast = (msg, type = 'success') => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 4000);
  };

  const loadOrderNotifications = useCallback(async (isPoll = false) => {
    const res = await apiRequest('/admin/notifications');
    if (res.ok && res.data) {
      const list = Array.isArray(res.data.notifications) ? res.data.notifications : [];
      const unread = Number(res.data.unreadCount || 0);
      const topNotif = list[0];
      if (isPoll && topNotif && topNotif.id > latestNotifIdRef.current && latestNotifIdRef.current > 0) {
        showToast(`🔔 ${topNotif.title}: ${topNotif.message}`);
        apiRequest('/admin/overview').then((ov) => ov.ok && ov.data && setOverview(ov.data));
        apiRequest('/admin/orders').then((ord) => ord.ok && Array.isArray(ord.data) && setAllOrders(ord.data));
      }
      if (topNotif) {
        latestNotifIdRef.current = topNotif.id;
      }
      setOrderNotifications(list);
      setUnreadOrderNotifs(unread);
    }
  }, []);

  const handleMarkNotifRead = async (notifId) => {
    const res = await apiRequest(`/admin/notifications/${notifId}/read`, { method: 'PUT' });
    if (res.ok && res.data) {
      setOrderNotifications(res.data.notifications || []);
      setUnreadOrderNotifs(Number(res.data.unreadCount || 0));
    }
  };

  const handleMarkAllNotifsRead = async () => {
    const res = await apiRequest('/admin/notifications/read-all', { method: 'PUT' });
    if (res.ok && res.data) {
      setOrderNotifications(res.data.notifications || []);
      setUnreadOrderNotifs(0);
    }
  };

  const loadCoreDashboardData = useCallback(async () => {
    setOverviewLoading(true);
    setOverviewError('');
    const [ovRes, pRes, cRes, oRes, nRes] = await Promise.all([
      apiRequest('/admin/overview'),
      apiRequest('/api/products'),
      apiRequest('/admin/categories'),
      apiRequest('/admin/orders'),
      apiRequest('/admin/notifications'),
    ]);

    if (ovRes.ok && ovRes.data) {
      setOverview(ovRes.data);
    } else {
      setOverviewError(ovRes.error || 'Failed to load dashboard overview');
    }
    if (pRes.ok && pRes.data?.products) {
      setProducts(pRes.data.products);
    }
    if (cRes.ok && Array.isArray(cRes.data)) {
      setCategories(cRes.data);
    }
    if (oRes.ok && Array.isArray(oRes.data)) {
      setAllOrders(oRes.data);
    }
    if (nRes.ok && nRes.data) {
      const list = Array.isArray(nRes.data.notifications) ? nRes.data.notifications : [];
      if (list[0]) {
        latestNotifIdRef.current = list[0].id;
      }
      setOrderNotifications(list);
      setUnreadOrderNotifs(Number(nRes.data.unreadCount || 0));
    }
    setOverviewLoading(false);
  }, []);

  useEffect(() => {
    if (currentUser?.role !== 'ADMIN') return;
    loadCoreDashboardData();
    const timer = setInterval(() => {
      loadOrderNotifications(true);
    }, 12000);
    return () => clearInterval(timer);
  }, [currentUser, loadCoreDashboardData, loadOrderNotifications]);

  // Debounced Global Admin Search
  useEffect(() => {
    const q = globalQuery.trim();
    if (!q) {
      setSearchResults(null);
      return;
    }
    const timer = setTimeout(async () => {
      setSearchingGlobal(true);
      const res = await apiRequest(`/admin/search?q=${encodeURIComponent(q)}`);
      setSearchingGlobal(false);
      if (res.ok && res.data) {
        setSearchResults(res.data);
      }
    }, 250);
    return () => clearTimeout(timer);
  }, [globalQuery]);

  // Tab-specific lazy loading
  useEffect(() => {
    if (currentUser?.role !== 'ADMIN') return;
    if (activeTab === 'customers') {
      apiRequest('/admin/customers').then((r) => r.ok && setCustomers(r.data || []));
    } else if (activeTab === 'analytics') {
      fetchAnalytics();
    } else if (activeTab === 'reviews') {
      fetchReviews(verifiedReviewsOnly);
    } else if (activeTab === 'coupons') {
      apiRequest('/admin/coupons').then((r) => r.ok && setCoupons(r.data || []));
    } else if (activeTab === 'payments' || activeTab === 'help-settings') {
      apiRequest('/admin/settings').then((r) => {
        if (r.ok && r.data) {
          setStoreSettings(r.data);
          setTestKeyInput(r.data.razorpayTestKeyId || '');
        }
      });
    } else if (activeTab === 'chatbot') {
      fetchChatbotAdminData();
    } else if (activeTab === 'queries') {
      fetchCustomerQueries();
    } else if (activeTab === 'reports') {
      fetchReportsAndAudit();
    }
  }, [activeTab, currentUser]);

  const fetchAnalytics = async () => {
    let url = '/admin/business/daily?date=' + reportDate;
    if (reportType === 'monthly') url = `/admin/business/monthly?year=${reportYear}&month=${reportMonth}`;
    if (reportType === 'yearly') url = `/admin/business/yearly?year=${reportYear}`;
    if (reportType === 'overall') url = '/admin/business/overall';
    const res = await apiRequest(url);
    if (res.ok && res.data) setAnalyticsData(res.data);
  };

  const fetchReviews = async (verifiedOnlyFlag) => {
    const res = await apiRequest(`/admin/reviews?verifiedOnly=${verifiedOnlyFlag}`);
    if (res.ok && Array.isArray(res.data)) setReviews(res.data);
  };

  const fetchChatbotAdminData = async () => {
    const [chatRes, faqRes] = await Promise.all([
      apiRequest('/admin/chat/overview'),
      apiRequest('/admin/chat/faqs'),
    ]);
    if (chatRes.ok && chatRes.data) setChatOverview(chatRes.data);
    if (faqRes.ok && Array.isArray(faqRes.data)) setFaqs(faqRes.data);
  };

  const fetchCustomerQueries = async () => {
    const res = await apiRequest('/admin/queries');
    if (res.ok && Array.isArray(res.data)) {
      setCustomerQueries(res.data);
    }
  };

  const handleReplyCustomerQuery = async (queryId) => {
    const draft = (queryReplyDrafts[queryId] || '').trim();
    if (!draft) {
      showToast('Please write a reply before sending', 'error');
      return;
    }
    setReplyingQueryId(queryId);
    const res = await apiRequest(`/admin/queries/${queryId}/reply`, {
      method: 'PUT',
      body: JSON.stringify({ adminReply: draft, status: 'ANSWERED' }),
    });
    setReplyingQueryId(null);
    if (res.ok) {
      showToast('Reply sent to customer');
      setQueryReplyDrafts((prev) => ({ ...prev, [queryId]: '' }));
      fetchCustomerQueries();
    } else {
      showToast(res.error || 'Could not send reply', 'error');
    }
  };

  const handleChangeAdminPassword = async (e) => {
    e.preventDefault();
    if (adminPwForm.newPassword.length < 6) {
      showToast('New password must have at least 6 characters', 'error');
      return;
    }
    if (adminPwForm.newPassword !== adminPwForm.confirmPassword) {
      showToast('New password and confirm password must match', 'error');
      return;
    }
    setSavingAdminPw(true);
    const res = await apiRequest('/api/auth/change-password', {
      method: 'POST',
      body: JSON.stringify({
        currentPassword: adminPwForm.currentPassword,
        newPassword: adminPwForm.newPassword,
      }),
    });
    setSavingAdminPw(false);
    if (res.ok) {
      showToast('Admin password updated successfully');
      setAdminPwForm({ currentPassword: '', newPassword: '', confirmPassword: '' });
    } else {
      showToast(res.error || 'Failed to update admin password', 'error');
    }
  };

  const fetchReportsAndAudit = async () => {
    const [rRes, aRes] = await Promise.all([
      apiRequest('/admin/reports/logs'),
      apiRequest('/admin/audit-logs'),
    ]);
    if (rRes.ok && Array.isArray(rRes.data)) setReportLogs(rRes.data);
    if (aRes.ok && Array.isArray(aRes.data)) setAuditLogs(aRes.data);
  };

  // ---------- Handlers ----------

  const openRestockModal = async (productItem) => {
    const pid = productItem.id;
    const res = await apiRequest(`/admin/products/${pid}/size-stock`);
    const sizeMap = res.ok && res.data?.sizeStock
      ? res.data.sizeStock
      : (productItem.sizeStock || { XS: 5, S: 5, M: 5, L: 5, XL: 5, XXL: 5 });
    setSizeStockDraft(sizeMap);
    setRestockModalProduct(productItem);
  };

  const handleSaveSizeStock = async (e) => {
    e.preventDefault();
    if (!restockModalProduct) return;
    setSavingStock(true);
    const res = await apiRequest('/admin/products/update-stock', {
      method: 'POST',
      body: JSON.stringify({
        productId: restockModalProduct.id,
        sizeStock: sizeStockDraft,
      }),
    });
    setSavingStock(false);
    if (res.ok) {
      showToast(`Stock updated to ${res.data.stock} total units`);
      setRestockModalProduct(null);
      await loadCoreDashboardData();
    } else {
      showToast(res.error || 'Failed to update stock', 'error');
    }
  };

  const handleUpdatePrice = async (productId) => {
    const rawPrice = priceEditMap[productId];
    if (!rawPrice || Number(rawPrice) < 1) {
      showToast('Enter a valid price (>= Rs. 1)', 'error');
      return;
    }
    const res = await apiRequest(`/admin/products/${productId}/price`, {
      method: 'PUT',
      body: JSON.stringify({ price: Number(rawPrice) }),
    });
    if (res.ok) {
      showToast('Price updated and logged in audit trail');
      await loadCoreDashboardData();
    } else {
      showToast(res.error || 'Failed to update price', 'error');
    }
  };

  const handleAddProduct = async (e) => {
    e.preventDefault();
    setAddingProduct(true);
    const res = await apiRequest('/admin/products/add', {
      method: 'POST',
      body: JSON.stringify({
        name: newProductForm.name,
        category: newProductForm.category,
        price: Number(newProductForm.price),
        stock: Number(newProductForm.stock),
        description: newProductForm.description,
        imageUrl: newProductForm.imageUrl,
      }),
    });
    setAddingProduct(false);
    if (res.ok) {
      showToast('Product published to catalog');
      setNewProductForm({ name: '', category: categories[0]?.categoryName || 'Men', price: '', stock: '', description: '', imageUrl: '' });
      await loadCoreDashboardData();
      setActiveTab('products');
    } else {
      showToast(res.error || 'Could not add product', 'error');
    }
  };

  const handleDeleteProduct = async (productId, name) => {
    if (!window.confirm(`Delete "${name}" from catalog?`)) return;
    const res = await apiRequest(`/admin/products/delete?productId=${productId}`, { method: 'DELETE' });
    if (res.ok) {
      showToast('Product deleted');
      await loadCoreDashboardData();
    } else {
      showToast(res.error || 'Failed to delete product', 'error');
    }
  };

  const handleOrderStatusChange = async (orderId, nextStatus) => {
    const res = await apiRequest(`/admin/orders/${encodeURIComponent(orderId)}/status`, {
      method: 'PUT',
      body: JSON.stringify({ status: nextStatus }),
    });
    if (res.ok) {
      showToast(`Order ${orderId} updated to ${nextStatus}`);
      setAllOrders((prev) => prev.map((o) => (o.orderId === orderId ? { ...o, fulfillmentStatus: nextStatus } : o)));
      setOverview((prev) => ({
        ...prev,
        recentOrders: (prev.recentOrders || []).map((o) =>
          o.orderId === orderId ? { ...o, fulfillmentStatus: nextStatus } : o
        ),
      }));
      loadCoreDashboardData();
    } else {
      showToast(res.error || 'Failed to update order status', 'error');
    }
  };

  const openOrderDetailModal = async (orderId) => {
    const res = await apiRequest(`/admin/orders/${encodeURIComponent(orderId)}`);
    if (res.ok && res.data) {
      setOrderDetail(res.data);
      setReturnDraft({
        returnStatus: res.data.returnStatus || 'NONE',
        returnReason: res.data.returnReason || '',
        refundAmount: res.data.refundAmount ?? '',
      });
    } else {
      showToast(res.error || 'Could not load order detail', 'error');
    }
  };

  const handleSaveReturnRefund = async (e) => {
    e.preventDefault();
    if (!orderDetail) return;
    const res = await apiRequest(`/admin/orders/${encodeURIComponent(orderDetail.orderId)}/return`, {
      method: 'PUT',
      body: JSON.stringify({
        returnStatus: returnDraft.returnStatus,
        returnReason: returnDraft.returnReason,
        refundAmount: returnDraft.refundAmount === '' ? null : Number(returnDraft.refundAmount),
      }),
    });
    if (res.ok) {
      showToast('Return / Refund status updated');
      await openOrderDetailModal(orderDetail.orderId);
      await loadCoreDashboardData();
    } else {
      showToast(res.error || 'Failed to update return details', 'error');
    }
  };

  const handleDownloadAdminInvoice = async (orderId) => {
    const resp = await fetch(`/admin/orders/${encodeURIComponent(orderId)}/invoice`, {
      credentials: 'include',
    });
    if (!resp.ok) {
      showToast('Could not download invoice', 'error');
      return;
    }
    const blob = await resp.blob();
    const url = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `ShopKart-Invoice-${orderId}.pdf`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    window.URL.revokeObjectURL(url);
  };

  const openCustomerDetailModal = async (userId) => {
    setLoadingCustomerId(userId);
    const res = await apiRequest(`/admin/customers/${userId}`);
    setLoadingCustomerId(null);
    if (res.ok && res.data) {
      setCustomerDetail(res.data);
    } else {
      showToast(res.error || 'Could not load customer details', 'error');
    }
  };

  const handleResetCustomerPassword = async (userId, newPassword, options = {}) => {
    const res = await apiRequest(`/admin/customers/${userId}/reset-password`, {
      method: 'POST',
      body: JSON.stringify({
        newPassword,
        autoGenerate: Boolean(options.autoGenerate),
        sendEmail: Boolean(options.sendEmail),
      }),
    });
    if (res.ok) {
      showToast(res.data?.message || 'Temporary password ready to send');
      return { ok: true, data: res.data };
    }
    showToast(res.error || 'Could not set temporary password', 'error');
    return { ok: false, error: res.error };
  };

  const handleDownloadReport = async (format = 'csv') => {
    setExportingFormat(format);
    const resp = await fetch(`/admin/reports/export?format=${format}&scope=${encodeURIComponent('Store Overview')}`, {
      credentials: 'include',
    });
    setExportingFormat(null);
    if (!resp.ok) {
      showToast('Failed to export report', 'error');
      return;
    }
    const blob = await resp.blob();
    const url = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `ShopKart-Report-${new Date().toISOString().slice(0, 10)}.${format}`;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    window.URL.revokeObjectURL(url);
    showToast(`${format.toUpperCase()} report downloaded & logged in Reports Log`);
    if (activeTab === 'reports') {
      fetchReportsAndAudit();
    }
  };

  const handleToggleReviewVisibility = async (reviewId, currentHidden) => {
    const res = await apiRequest(`/admin/reviews/${reviewId}/visibility`, {
      method: 'PUT',
      body: JSON.stringify({ hidden: !currentHidden }),
    });
    if (res.ok) {
      showToast(res.data.message);
      fetchReviews(verifiedReviewsOnly);
    } else {
      showToast(res.error || 'Failed to moderate review', 'error');
    }
  };

  const handleCreateCategory = async (e) => {
    e.preventDefault();
    if (!newCategoryName.trim()) return;
    const res = await apiRequest('/admin/categories', {
      method: 'POST',
      body: JSON.stringify({ categoryName: newCategoryName.trim() }),
    });
    if (res.ok) {
      showToast(`Category "${newCategoryName.trim()}" added`);
      setNewCategoryName('');
      await loadCoreDashboardData();
    } else {
      showToast(res.error || 'Could not create category', 'error');
    }
  };

  const handleSaveCoupon = async (e) => {
    e.preventDefault();
    const url = editingCouponId ? `/admin/coupons/${editingCouponId}` : '/admin/coupons';
    const method = editingCouponId ? 'PUT' : 'POST';
    const res = await apiRequest(url, {
      method,
      body: JSON.stringify({
        code: couponForm.code,
        discountType: couponForm.discountType,
        discountValue: Number(couponForm.discountValue),
        minOrderAmount: Number(couponForm.minOrderAmount || 0),
        maxDiscountAmount: couponForm.maxDiscountAmount ? Number(couponForm.maxDiscountAmount) : null,
        active: couponForm.active,
        firstOrderOnly: couponForm.firstOrderOnly,
        description: couponForm.description,
      }),
    });
    if (res.ok) {
      showToast(editingCouponId ? 'Coupon updated' : 'Coupon created');
      setEditingCouponId(null);
      setCouponForm({
        code: '',
        discountType: 'PERCENT',
        discountValue: '',
        minOrderAmount: '499',
        maxDiscountAmount: '',
        active: true,
        firstOrderOnly: false,
        description: '',
      });
      apiRequest('/admin/coupons').then((r) => r.ok && setCoupons(r.data || []));
    } else {
      showToast(res.error || 'Could not save coupon', 'error');
    }
  };

  const handleSaveTestKey = async (e) => {
    e.preventDefault();
    const res = await apiRequest('/admin/settings/payments', {
      method: 'PUT',
      body: JSON.stringify({ razorpayTestKeyId: testKeyInput }),
    });
    if (res.ok && res.data) {
      setStoreSettings(res.data);
      showToast('Razorpay Test Key ID saved');
    } else {
      showToast(res.error || 'Invalid Test Key ID', 'error');
    }
  };

  const handleSaveHelpSettings = async (e) => {
    e.preventDefault();
    const res = await apiRequest('/admin/settings/help', {
      method: 'PUT',
      body: JSON.stringify({
        storeName: storeSettings.storeName,
        supportPhone: storeSettings.supportPhone,
        supportEmail: storeSettings.supportEmail,
        supportHours: storeSettings.supportHours,
      }),
    });
    if (res.ok && res.data) {
      setStoreSettings(res.data);
      showToast('Help settings saved & logged');
    } else {
      showToast(res.error || 'Failed to save Help Settings', 'error');
    }
  };

  const handleSaveFaq = async (e) => {
    e.preventDefault();
    if (resolvingMsgId) {
      const res = await apiRequest(`/admin/chat/unanswered/${resolvingMsgId}/resolve`, {
        method: 'PUT',
        body: JSON.stringify(faqForm),
      });
      if (res.ok) {
        showToast('Question resolved & saved as FAQ');
        setResolvingMsgId(null);
        setFaqForm({ question: '', answer: '', keywords: '', category: 'GENERAL', active: true });
        fetchChatbotAdminData();
      } else {
        showToast(res.error || 'Failed to save FAQ', 'error');
      }
      return;
    }

    const url = editingFaqId ? `/admin/chat/faqs/${editingFaqId}` : '/admin/chat/faqs';
    const method = editingFaqId ? 'PUT' : 'POST';
    const res = await apiRequest(url, { method, body: JSON.stringify(faqForm) });
    if (res.ok) {
      showToast(editingFaqId ? 'FAQ updated' : 'New FAQ created');
      setEditingFaqId(null);
      setFaqForm({ question: '', answer: '', keywords: '', category: 'GENERAL', active: true });
      fetchChatbotAdminData();
    } else {
      showToast(res.error || 'Failed to save FAQ', 'error');
    }
  };

  const handleResolveOnly = async (msgId) => {
    const res = await apiRequest(`/admin/chat/unanswered/${msgId}/resolve`, { method: 'PUT' });
    if (res.ok) {
      showToast('Marked unanswered question as resolved');
      fetchChatbotAdminData();
    }
  };

  const handleDeleteFaq = async (faqId) => {
    const res = await apiRequest(`/admin/chat/faqs/${faqId}`, { method: 'DELETE' });
    if (res.ok) {
      showToast('FAQ deleted');
      fetchChatbotAdminData();
    }
  };

  if (!currentUser || currentUser.role !== 'ADMIN') {
    return null;
  }

  const filteredInventoryProducts = products.filter((p) => {
    const matchesCat = selectedCategoryFilter === 'All' || p.categoryName === selectedCategoryFilter;
    const matchesQ = !productListSearch.trim() || p.name.toLowerCase().includes(productListSearch.toLowerCase());
    return matchesCat && matchesQ;
  });

  const navSections = [
    {
      heading: 'Overview',
      items: [
        { key: 'dashboard', period: 'all', icon: '▦', label: 'Dashboard' },
        { key: 'analytics', icon: '📊', label: 'Analytics' },
      ],
    },
    {
      heading: 'Catalog & Orders',
      items: [
        { key: 'products', icon: '📦', label: 'Products', badge: overview.lowStockCount > 0 ? overview.lowStockCount : null },
        { key: 'add-product', icon: '➕', label: 'Add Product' },
        { key: 'categories', icon: '🏷️', label: 'Categories' },
        { key: 'orders', icon: '🛒', label: 'Orders', badge: overview.totalOrders > 0 ? overview.totalOrders : null },
        { key: 'customers', icon: '👥', label: 'Customers' },
      ],
    },
    {
      heading: 'Engagement & Config',
      items: [
        { key: 'reviews', icon: '★', label: 'Reviews' },
        { key: 'coupons', icon: '🎟️', label: 'Coupons' },
        { key: 'payments', icon: '💳', label: 'Payments' },
        { key: 'chatbot', icon: '💬', label: 'Chatbot & FAQs', badge: chatOverview.openUnansweredCount > 0 ? chatOverview.openUnansweredCount : null },
        { key: 'queries', icon: '📩', label: 'Customer Queries', badge: customerQueries.filter((q) => q.status === 'OPEN').length || null },
        { key: 'help-settings', icon: '🛟', label: 'Help & Security' },
        { key: 'reports', icon: '📋', label: 'Reports Log' },
      ],
    },
  ];

  const selectTab = (key, periodOverride = null) => {
    setActiveTab(key);
    if (periodOverride) {
      setDashboardPeriod(periodOverride);
    }
    setMobileMenuOpen(false);
  };

  return (
    <div className="admin-portal-wrapper">
      {toast && (
        <div style={{
          position: 'fixed', top: '20px', right: '20px', zIndex: 9999,
          background: toast.type === 'error' ? '#ef4444' : '#10b981', color: '#fff',
          padding: '0.8rem 1.35rem', borderRadius: '10px', fontWeight: 700,
          boxShadow: '0 10px 25px rgba(0,0,0,0.2)',
        }}>
          {toast.type === 'error' ? '✕ ' : '✓ '}{toast.msg}
        </div>
      )}

      <div className="admin-portal-container">
        {/* ==================== LEFT SIDEBAR ==================== */}
        <aside className={`admin-sidebar ${mobileMenuOpen ? '' : 'mobile-collapsed'}`}>
          <div className="admin-brand-header" onClick={() => selectTab('dashboard')}>
            <span className="admin-brand-logo-icon">🛒</span>
            <span className="admin-brand-title" style={{ fontSize: '1.15rem' }}>ShopKart Admin Dashboard</span>
            <button
              type="button"
              className="admin-mobile-toggle-btn"
              onClick={(e) => { e.stopPropagation(); setMobileMenuOpen((prev) => !prev); }}
            >
              {mobileMenuOpen ? '✕' : '☰ Menu'}
            </button>
          </div>

          <div className="admin-profile-box">
            <div className="admin-avatar-wrap">
              <span>{currentUser.username.charAt(0).toUpperCase()}</span>
            </div>
            <div className="admin-profile-info">
              <div className="admin-greeting">Admin Portal</div>
              <div className="admin-name">{currentUser.username}</div>
              <div className="admin-login-time">Role: {currentUser.role}</div>
            </div>
          </div>

          <ul className="admin-nav-menu">
            {navSections.map((sec) => (
              <React.Fragment key={sec.heading}>
                <li className="admin-nav-section-label">{sec.heading}</li>
                {sec.items.map((item) => {
                  const targetTab = item.tab || item.key;
                  const isActive = item.period
                    ? activeTab === 'dashboard' && dashboardPeriod === item.period
                    : activeTab === item.key;
                  return (
                    <React.Fragment key={item.key}>
                      <li
                        className={`admin-nav-item ${isActive ? 'active' : ''}`}
                        onClick={() => selectTab(targetTab, item.period || null)}
                      >
                        <span className="admin-nav-left">
                          <span className="admin-nav-icon">{item.icon}</span>
                          <span>{item.label}</span>
                        </span>
                        {item.badge != null && <span className="admin-nav-badge">{item.badge}</span>}
                      </li>
                      {item.key === 'dashboard' && (
                        <li className="admin-period-pills-row">
                          <div className="admin-period-pills" role="group" aria-label="Sales period filter">
                            {[
                              { key: 'day', label: 'Day' },
                              { key: 'month', label: 'Month' },
                              { key: 'year', label: 'Year' },
                            ].map((p) => (
                              <button
                                key={p.key}
                                type="button"
                                className={`admin-period-pill-btn ${activeTab === 'dashboard' && dashboardPeriod === p.key ? 'active' : ''}`}
                                onClick={(e) => {
                                  e.stopPropagation();
                                  selectTab('dashboard', p.key);
                                  window.scrollTo({ top: 0, behavior: 'smooth' });
                                }}
                              >
                                {p.label}
                              </button>
                            ))}
                          </div>
                        </li>
                      )}
                    </React.Fragment>
                  );
                })}
              </React.Fragment>
            ))}
            <li className="admin-nav-item" onClick={() => navigateTo('home')}>
              <span className="admin-nav-left">
                <span className="admin-nav-icon">🛍️</span>
                <span>Storefront View</span>
              </span>
            </li>
          </ul>

          <div className="admin-sidebar-bottom">
            <button
              type="button"
              className="admin-sidebar-btn"
              style={{ color: '#ef4444' }}
              disabled={loggingOut}
              onClick={handleAdminLogout}
            >
              <span>🚪</span> {loggingOut ? 'Signing Out...' : 'Sign Out'}
            </button>
          </div>
        </aside>

        {/* ==================== MAIN CONTENT ==================== */}
        <main className="admin-main">
          <header className="admin-topbar">
            {/* Global Search (Product, Order ID, Customer) */}
            <div className="admin-global-search-wrap">
              <div className="admin-search-wrap" style={{ width: '100%' }}>
                <span className="admin-search-icon">🔍</span>
                <input
                  type="text"
                  className="admin-search-input"
                  placeholder="Global search: product, order ID, customer..."
                  value={globalQuery}
                  onChange={(e) => setGlobalQuery(e.target.value)}
                />
              </div>

              {globalQuery.trim() && (
                <div className="admin-search-dropdown">
                  {searchingGlobal ? (
                    <div style={{ padding: '0.6rem', fontSize: '0.82rem', color: '#64748b' }}>Searching...</div>
                  ) : searchResults ? (
                    <>
                      {searchResults.products?.length > 0 && (
                        <>
                          <div className="search-group-title">Products</div>
                          {searchResults.products.map((p) => (
                            <div
                              key={p.id}
                              className="search-result-row"
                              onClick={() => {
                                setGlobalQuery('');
                                setProductListSearch(p.name);
                                selectTab('products');
                              }}
                            >
                              <span>{p.name} ({p.category})</span>
                              <b>₹{Number(p.price).toFixed(0)} • {p.stock} left</b>
                            </div>
                          ))}
                        </>
                      )}
                      {searchResults.orders?.length > 0 && (
                        <>
                          <div className="search-group-title">Orders</div>
                          {searchResults.orders.map((o) => (
                            <div
                              key={o.orderId}
                              className="search-result-row"
                              onClick={() => {
                                setGlobalQuery('');
                                openOrderDetailModal(o.orderId);
                              }}
                            >
                              <span>{o.orderId} ({o.customer})</span>
                              <b>₹{Number(o.totalAmount).toFixed(0)} • {o.fulfillmentStatus}</b>
                            </div>
                          ))}
                        </>
                      )}
                      {searchResults.customers?.length > 0 && (
                        <>
                          <div className="search-group-title">Customers</div>
                          {searchResults.customers.map((c) => (
                            <div
                              key={c.userId}
                              className="search-result-row"
                              onClick={() => {
                                setGlobalQuery('');
                                openCustomerDetailModal(c.userId);
                              }}
                            >
                              <span>{c.username}</span>
                              <small>{c.email}</small>
                            </div>
                          ))}
                        </>
                      )}
                      {!searchResults.products?.length && !searchResults.orders?.length && !searchResults.customers?.length && (
                        <div style={{ padding: '0.6rem', fontSize: '0.82rem', color: '#64748b' }}>No matches found.</div>
                      )}
                    </>
                  ) : null}
                </div>
              )}
            </div>

            <div className="admin-topbar-actions">
              <div className="admin-notif-wrap">
                <div
                  className="admin-icon-btn"
                  title={`${unreadOrderNotifs} new order notification(s) & ${overview.lowStockCount || 0} stock alerts`}
                  onClick={() => {
                    setNotifOpen((prev) => !prev);
                    loadOrderNotifications(false);
                  }}
                >
                  <span>🔔</span>
                  {unreadOrderNotifs > 0 ? (
                    <span className="admin-notif-count-badge">{unreadOrderNotifs > 9 ? '9+' : unreadOrderNotifs}</span>
                  ) : (overview.lowStockCount > 0 || overview.outOfStockCount > 0) && (
                    <span className="admin-badge-dot"></span>
                  )}
                </div>
                {notifOpen && (
                  <div className="admin-notif-popover" style={{ width: '360px', maxHeight: '78vh', overflowY: 'auto' }}>
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.5rem' }}>
                      <strong style={{ fontSize: '0.86rem' }}>🛒 Customer Order Alerts ({unreadOrderNotifs} new)</strong>
                      {unreadOrderNotifs > 0 && (
                        <button
                          type="button"
                          className="btn btn-outline"
                          style={{ padding: '0.18rem 0.5rem', fontSize: '0.72rem' }}
                          onClick={handleMarkAllNotifsRead}
                        >
                          Mark All Read
                        </button>
                      )}
                    </div>

                    {orderNotifications.length === 0 ? (
                      <div style={{ fontSize: '0.8rem', color: '#64748b', marginBottom: '0.75rem' }}>
                        No customer order notifications yet. New orders will alert you here automatically!
                      </div>
                    ) : (
                      <div style={{ marginBottom: '0.85rem' }}>
                        {orderNotifications.slice(0, 8).map((n) => (
                          <div
                            key={n.id}
                            className={`admin-notif-item ${!n.readByAdmin ? 'unread' : ''}`}
                            style={{ cursor: 'pointer', borderRadius: '8px', padding: '0.55rem 0.6rem', marginBottom: '0.3rem' }}
                            onClick={() => {
                              if (!n.readByAdmin) handleMarkNotifRead(n.id);
                              setNotifOpen(false);
                              openOrderDetailModal(n.orderId);
                            }}
                          >
                            <div style={{ minWidth: 0 }}>
                              <div style={{ fontWeight: 700, fontSize: '0.82rem', color: '#111827' }}>
                                {!n.readByAdmin && <span style={{ color: '#ef4444', marginRight: '0.3rem' }}>●</span>}
                                {n.title}
                              </div>
                              <div style={{ fontSize: '0.77rem', color: '#374151' }}>{n.message}</div>
                              <small style={{ color: '#6b7280', fontSize: '0.71rem' }}>
                                {n.createdAt ? new Date(n.createdAt).toLocaleString('en-IN') : ''}
                              </small>
                            </div>
                            <span style={{ color: '#4f46e5', fontWeight: 700, fontSize: '0.75rem', flexShrink: 0 }}>
                              View →
                            </span>
                          </div>
                        ))}
                      </div>
                    )}

                    <hr style={{ margin: '0.5rem 0', border: 'none', borderTop: '1px solid #e2e8f0' }} />

                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.5rem' }}>
                      <strong style={{ fontSize: '0.84rem' }}>⚠️ Stock Alerts ({overview.lowStockCount + overview.outOfStockCount})</strong>
                      <button
                        type="button"
                        className="btn btn-outline"
                        style={{ padding: '0.2rem 0.5rem', fontSize: '0.72rem' }}
                        onClick={() => { setNotifOpen(false); selectTab('products'); }}
                      >
                        View All
                      </button>
                    </div>
                    {(overview.lowStock || []).length === 0 ? (
                      <div style={{ fontSize: '0.8rem', color: '#059669' }}>All SKUs have healthy inventory.</div>
                    ) : (
                      overview.lowStock.slice(0, 4).map((item) => (
                        <div key={item.id} className="admin-notif-item">
                          <div>
                            <div style={{ fontWeight: 600 }}>{item.name}</div>
                            <small style={{ color: item.stock <= 0 ? '#dc2626' : '#d97706' }}>{item.stock} units left</small>
                          </div>
                          <button
                            type="button"
                            className="btn-save-stock"
                            onClick={() => { setNotifOpen(false); openRestockModal(item); }}
                          >
                            Restock
                          </button>
                        </div>
                      ))
                    )}
                  </div>
                )}
              </div>
              <div className="admin-icon-btn" title="Help Settings" onClick={() => selectTab('help-settings')}>
                <span>⚙️</span>
              </div>

              <div className="admin-profile-dropdown-wrap">
                <button
                  type="button"
                  className="admin-user-pill"
                  onClick={() => {
                    setNotifOpen(false);
                    setProfileMenuOpen((prev) => !prev);
                  }}
                  title="Admin account menu"
                >
                  <div className="admin-avatar-wrap" style={{ width: '36px', height: '36px' }}>
                    <span>{currentUser.username.charAt(0).toUpperCase()}</span>
                  </div>
                  <div className="admin-user-meta">
                    <strong>{currentUser.username}</strong>
                    <small>Administrator ▾</small>
                  </div>
                </button>

                {profileMenuOpen && (
                  <div className="admin-profile-popover">
                    <button
                      type="button"
                      className="admin-profile-popover-item"
                      onClick={() => {
                        setProfileMenuOpen(false);
                        selectTab('help-settings');
                      }}
                    >
                      ⚙️ Help Settings
                    </button>
                    <button
                      type="button"
                      className="admin-profile-popover-item"
                      onClick={() => {
                        setProfileMenuOpen(false);
                        navigateTo('home');
                      }}
                    >
                      🛍️ Storefront View
                    </button>
                    <hr style={{ margin: '0.25rem 0', border: 'none', borderTop: '1px solid #f1f5f9' }} />
                    <button
                      type="button"
                      className="admin-profile-popover-item danger"
                      disabled={loggingOut}
                      onClick={handleAdminLogout}
                    >
                      🚪 {loggingOut ? 'Signing Out...' : 'Sign Out'}
                    </button>
                  </div>
                )}
              </div>

              <button
                type="button"
                className="admin-topbar-logout-btn"
                disabled={loggingOut}
                onClick={handleAdminLogout}
                title="Sign out of Admin Dashboard"
              >
                🚪 {loggingOut ? 'Signing out...' : 'Logout'}
              </button>
            </div>
          </header>

          {/* ==================== TAB: DASHBOARD ==================== */}
          {activeTab === 'dashboard' && (
            <AdminOverviewSection
              overview={overview}
              overviewLoading={overviewLoading}
              overviewError={overviewError}
              exportingFormat={exportingFormat}
              dashboardPeriod={dashboardPeriod}
              onChangeDashboardPeriod={setDashboardPeriod}
              onReload={loadCoreDashboardData}
              onDownloadReport={handleDownloadReport}
              onSelectTab={selectTab}
              onOrderStatusChange={handleOrderStatusChange}
              onOpenOrderDetail={openOrderDetailModal}
              onOpenCustomerDetail={openCustomerDetailModal}
              onOpenRestockModal={openRestockModal}
            />
          )}

          {/* ==================== TAB: PRODUCTS & INVENTORY ==================== */}
          {activeTab === 'products' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Products & Inventory ({filteredInventoryProducts.length})</h1>
                <button className="btn-add-product" onClick={() => selectTab('add-product')}>
                  + Add Product
                </button>
              </div>

              <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
                <input
                  type="text"
                  className="form-control"
                  style={{ maxWidth: '280px' }}
                  placeholder="Filter by product name..."
                  value={productListSearch}
                  onChange={(e) => setProductListSearch(e.target.value)}
                />
                <select
                  className="form-control"
                  style={{ maxWidth: '220px' }}
                  value={selectedCategoryFilter}
                  onChange={(e) => setSelectedCategoryFilter(e.target.value)}
                >
                  <option value="All">All Categories</option>
                  {categories.map((c) => (
                    <option key={c.categoryId} value={c.categoryName}>{c.categoryName}</option>
                  ))}
                </select>
              </div>

              <div className="admin-table-wrap">
                <table className="inventory-table">
                  <thead>
                    <tr>
                      <th>Product</th>
                      <th>Category</th>
                      <th>Price (₹)</th>
                      <th>Total Stock</th>
                      <th>Restock & Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredInventoryProducts.map((p) => (
                      <tr key={p.id}>
                        <td>
                          <div className="inventory-product-cell">
                            <img src={p.imageUrls?.[0] || ''} alt={p.name} className="inventory-thumb" />
                            <div>
                              <strong>{p.name}</strong>
                              <div style={{ fontSize: '0.76rem', color: '#64748b' }}>ID #{p.id}</div>
                            </div>
                          </div>
                        </td>
                        <td>{p.categoryName}</td>
                        <td>
                          <div className="stock-adjust-box">
                            <input
                              type="number"
                              min="1"
                              className="stock-adjust-input"
                              style={{ width: '82px' }}
                              value={priceEditMap[p.id] ?? Number(p.price)}
                              onChange={(e) => setPriceEditMap({ ...priceEditMap, [p.id]: e.target.value })}
                            />
                            <button type="button" className="btn-save-stock" onClick={() => handleUpdatePrice(p.id)}>
                              Save ₹
                            </button>
                          </div>
                        </td>
                        <td>
                          <strong style={{ color: p.stock <= 0 ? '#dc2626' : p.stock <= 30 ? '#d97706' : '#059669' }}>
                            {p.stock}
                          </strong>
                        </td>
                        <td>
                          <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
                            <button type="button" className="btn-save-stock" onClick={() => openRestockModal(p)}>
                              Restock Sizes
                            </button>
                            <button type="button" className="btn-delete-row" onClick={() => handleDeleteProduct(p.id, p.name)}>
                              Delete
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* ==================== TAB: ADD PRODUCT ==================== */}
          {activeTab === 'add-product' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Add New Product</h1>
                <button className="btn btn-outline" onClick={() => selectTab('products')}>← Back to Products</button>
              </div>
              <form onSubmit={handleAddProduct} className="dashboard-card" style={{ maxWidth: '640px' }}>
                <div className="form-group">
                  <label className="form-label">Product Name *</label>
                  <input
                    type="text"
                    className="form-control"
                    required
                    value={newProductForm.name}
                    onChange={(e) => setNewProductForm({ ...newProductForm, name: e.target.value })}
                  />
                </div>
                <div className="form-group">
                  <label className="form-label">Category *</label>
                  <select
                    className="form-control"
                    value={newProductForm.category}
                    onChange={(e) => setNewProductForm({ ...newProductForm, category: e.target.value })}
                  >
                    {categories.map((c) => (
                      <option key={c.categoryId} value={c.categoryName}>{c.categoryName}</option>
                    ))}
                  </select>
                </div>
                <div className="sales-mini-grid">
                  <div className="form-group">
                    <label className="form-label">Price (₹) *</label>
                    <input
                      type="number"
                      step="0.01"
                      min="1"
                      required
                      className="form-control"
                      value={newProductForm.price}
                      onChange={(e) => setNewProductForm({ ...newProductForm, price: e.target.value })}
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label">Initial Stock *</label>
                    <input
                      type="number"
                      min="0"
                      required
                      className="form-control"
                      value={newProductForm.stock}
                      onChange={(e) => setNewProductForm({ ...newProductForm, stock: e.target.value })}
                    />
                  </div>
                </div>
                <div className="form-group">
                  <label className="form-label">Image URL</label>
                  <input
                    type="url"
                    className="form-control"
                    placeholder="https://images.unsplash.com/..."
                    value={newProductForm.imageUrl}
                    onChange={(e) => setNewProductForm({ ...newProductForm, imageUrl: e.target.value })}
                  />
                </div>
                <div className="form-group">
                  <label className="form-label">Description *</label>
                  <textarea
                    rows={3}
                    required
                    className="form-control"
                    value={newProductForm.description}
                    onChange={(e) => setNewProductForm({ ...newProductForm, description: e.target.value })}
                  />
                </div>
                <button type="submit" className="btn-admin-primary" disabled={addingProduct}>
                  {addingProduct ? 'Publishing...' : 'Publish Product'}
                </button>
              </form>
            </div>
          )}

          {/* ==================== TAB: ORDERS ==================== */}
          {activeTab === 'orders' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Orders & Return Management ({allOrders.length})</h1>
                <button className="btn btn-outline" onClick={loadCoreDashboardData}>Refresh</button>
              </div>
              {allOrders.length === 0 ? (
                <div className="admin-state-box">No customer orders recorded yet.</div>
              ) : (
                <div className="admin-table-wrap">
                  <table className="inventory-table">
                    <thead>
                      <tr>
                        <th>Order ID</th>
                        <th>Customer</th>
                        <th>Date</th>
                        <th>Payment</th>
                        <th>Total</th>
                        <th>Order Status</th>
                        <th>Return</th>
                        <th>Actions</th>
                      </tr>
                    </thead>
                    <tbody>
                      {allOrders.map((o) => (
                        <tr key={o.orderId}>
                          <td><strong>{o.orderId}</strong></td>
                          <td>
                            <div>{o.customer}</div>
                            <small style={{ color: '#64748b' }}>{o.customerEmail}</small>
                          </td>
                          <td>{o.date ? new Date(o.date).toLocaleDateString('en-IN') : '-'}</td>
                          <td>{o.paymentMethod} ({o.paymentStatus})</td>
                          <td><strong>₹{Number(o.totalAmount || 0).toFixed(2)}</strong></td>
                          <td>
                            <select
                              className="admin-status-select"
                              value={o.fulfillmentStatus || 'Placed'}
                              onChange={(e) => handleOrderStatusChange(o.orderId, e.target.value)}
                            >
                              {ORDER_STATUSES.map((st) => (
                                <option key={st} value={st}>{st}</option>
                              ))}
                            </select>
                          </td>
                          <td>{o.returnStatus || 'NONE'}</td>
                          <td>
                            <div style={{ display: 'flex', gap: '0.4rem' }}>
                              <button type="button" className="btn-save-stock" onClick={() => openOrderDetailModal(o.orderId)}>
                                Details / Return
                              </button>
                              <button type="button" className="btn btn-outline" style={{ padding: '0.28rem 0.55rem', fontSize: '0.75rem' }} onClick={() => handleDownloadAdminInvoice(o.orderId)}>
                                Invoice PDF
                              </button>
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}

          {/* ==================== TAB: CUSTOMERS ==================== */}
          {activeTab === 'customers' && (() => {
            const q = customerSearch.trim().toLowerCase();
            const filteredCustomers = customers.filter((c) =>
              !q
              || (c.username || '').toLowerCase().includes(q)
              || (c.email || '').toLowerCase().includes(q)
              || (c.phone || '').toLowerCase().includes(q)
              || (c.primaryAddress || '').toLowerCase().includes(q)
              || String(c.userId).includes(q)
            );
            return (
              <div className="admin-view-body">
                <div className="admin-view-header">
                  <div>
                    <h1 className="admin-page-title">Customers ({filteredCustomers.length})</h1>
                    <p style={{ margin: '0.2rem 0 0', fontSize: '0.84rem', color: '#64748b' }}>
                      Click any customer to inspect full profile, saved addresses, orders, cart, wishlist, reviews & chats.
                    </p>
                  </div>
                  <div style={{ display: 'flex', gap: '0.65rem', alignItems: 'center', flexWrap: 'wrap' }}>
                    <input
                      type="text"
                      className="form-control"
                      style={{ maxWidth: '280px' }}
                      placeholder="Search name, email, phone, PIN..."
                      value={customerSearch}
                      onChange={(e) => setCustomerSearch(e.target.value)}
                    />
                    <button
                      type="button"
                      className="btn btn-outline"
                      onClick={() => apiRequest('/admin/customers').then((r) => r.ok && setCustomers(r.data || []))}
                    >
                      ↻ Refresh
                    </button>
                  </div>
                </div>
                {filteredCustomers.length === 0 ? (
                  <div className="admin-state-box">No customers matched &quot;{customerSearch}&quot;.</div>
                ) : (
                  <div className="admin-table-wrap">
                    <table className="inventory-table">
                      <thead>
                        <tr>
                          <th>Customer</th>
                          <th>Email &amp; Phone</th>
                          <th>Password</th>
                          <th>Orders &amp; Items</th>
                          <th>Bag / Wishlist</th>
                          <th>Total Spent</th>
                          <th>Primary Address</th>
                          <th>Actions</th>
                        </tr>
                      </thead>
                      <tbody>
                        {filteredCustomers.map((c) => (
                          <tr key={c.userId} style={{ cursor: 'pointer' }} onClick={() => openCustomerDetailModal(c.userId)}>
                            <td>
                              <strong>{c.username}</strong>
                              <div style={{ fontSize: '0.74rem', color: '#64748b' }}>
                                ID #{c.userId} • Joined {c.createdAt ? new Date(c.createdAt).toLocaleDateString('en-IN') : '-'}
                              </div>
                            </td>
                            <td>
                              <div>{c.email}</div>
                              <small style={{ color: '#64748b' }}>{c.phone && c.phone !== '-' ? `📞 ${c.phone}` : 'No phone saved'}</small>
                            </td>
                            <td>
                              <span className="status-badge-chip delivered">
                                {c.passwordProtected === false ? 'Not Set' : '🔐 Encrypted'}
                              </span>
                            </td>
                            <td>
                              <strong>{c.orderCount} orders</strong>
                              <div style={{ fontSize: '0.75rem', color: '#64748b' }}>{c.totalItemsBought || 0} items bought</div>
                            </td>
                            <td style={{ fontSize: '0.8rem', color: '#475569' }}>
                              🛍️ {c.cartItemCount || 0} in bag • ❤️ {c.wishlistCount || 0}
                            </td>
                            <td><strong>₹{Number(c.totalSpent || 0).toFixed(2)}</strong></td>
                            <td style={{ maxWidth: '250px', fontSize: '0.8rem', color: '#475569' }}>{c.primaryAddress}</td>
                            <td>
                              <div style={{ display: 'flex', gap: '0.4rem', flexWrap: 'wrap' }}>
                                <button
                                  type="button"
                                  className="btn-save-stock"
                                  disabled={loadingCustomerId === c.userId}
                                  onClick={(e) => { e.stopPropagation(); openCustomerDetailModal(c.userId); }}
                                >
                                  {loadingCustomerId === c.userId ? 'Loading...' : 'View All Details'}
                                </button>
                                <button
                                  type="button"
                                  className="btn btn-outline"
                                  style={{ padding: '0.28rem 0.55rem', fontSize: '0.75rem' }}
                                  disabled={loadingCustomerId === c.userId}
                                  onClick={(e) => { e.stopPropagation(); openCustomerDetailModal(c.userId); }}
                                >
                                  🔑 Set Password
                                </button>
                              </div>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            );
          })()}

          {/* ==================== TAB: ANALYTICS ==================== */}
          {activeTab === 'analytics' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Sales Analytics</h1>
                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <select className="form-control" style={{ width: '140px' }} value={reportType} onChange={(e) => setReportType(e.target.value)}>
                    <option value="daily">Daily</option>
                    <option value="monthly">Monthly</option>
                    <option value="yearly">Yearly</option>
                    <option value="overall">Overall</option>
                  </select>
                  {reportType === 'daily' && (
                    <input type="date" className="form-control" style={{ width: '160px' }} value={reportDate} onChange={(e) => setReportDate(e.target.value)} />
                  )}
                  {(reportType === 'monthly' || reportType === 'yearly') && (
                    <input type="number" className="form-control" style={{ width: '100px' }} value={reportYear} onChange={(e) => setReportYear(e.target.value)} />
                  )}
                  {reportType === 'monthly' && (
                    <input type="number" min="1" max="12" className="form-control" style={{ width: '80px' }} value={reportMonth} onChange={(e) => setReportMonth(e.target.value)} />
                  )}
                  <button className="btn-admin-primary" onClick={fetchAnalytics}>Run</button>
                </div>
              </div>

              {analyticsData && (
                <div className="dashboard-card">
                  <h3>{analyticsData.periodLabel}</h3>
                  <p>
                    Total Revenue: <b>₹{Number(analyticsData.totalRevenue || 0).toFixed(2)}</b> • Items Sold: <b>{analyticsData.totalItemsSold || 0}</b>
                  </p>
                  <div className="admin-table-wrap">
                    <table className="inventory-table">
                      <thead>
                        <tr><th>Category</th><th>Items Sold</th><th>Revenue</th></tr>
                      </thead>
                      <tbody>
                        {(analyticsData.categoryBreakdowns || []).map((b) => (
                          <tr key={b.categoryName}>
                            <td>{b.categoryName}</td>
                            <td>{b.itemsSold}</td>
                            <td>₹{Number(b.revenue || 0).toFixed(2)}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              )}
            </div>
          )}

          {/* ==================== TAB: REVIEWS MODERATION ==================== */}
          {activeTab === 'reviews' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Review Moderation ({reviews.length})</h1>
                <label className="address-checkbox-row">
                  <input
                    type="checkbox"
                    checked={verifiedReviewsOnly}
                    onChange={(e) => {
                      setVerifiedReviewsOnly(e.target.checked);
                      fetchReviews(e.target.checked);
                    }}
                  />
                  <span>Verified-Purchase Reviews Only</span>
                </label>
              </div>
              <div className="admin-table-wrap">
                <table className="inventory-table">
                  <thead>
                    <tr>
                      <th>Product</th>
                      <th>Reviewer</th>
                      <th>Rating & Review</th>
                      <th>Status</th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {reviews.slice(0, 80).map((r) => (
                      <tr key={r.id}>
                        <td><strong>{r.productName}</strong></td>
                        <td>
                          {r.reviewerName}
                          <div style={{ fontSize: '0.72rem', color: r.verifiedPurchase ? '#059669' : '#64748b' }}>
                            {r.verifiedPurchase ? '✓ Verified Purchase' : 'Unverified'}
                          </div>
                        </td>
                        <td>
                          <b>{'★'.repeat(r.rating)}</b> — {r.title}
                          <div style={{ fontSize: '0.8rem', color: '#475569' }}>{r.comment}</div>
                        </td>
                        <td>{r.hiddenByAdmin ? 'Hidden' : 'Approved'}</td>
                        <td>
                          <button
                            type="button"
                            className={r.hiddenByAdmin ? 'btn-save-stock' : 'btn-delete-row'}
                            onClick={() => handleToggleReviewVisibility(r.id, r.hiddenByAdmin)}
                          >
                            {r.hiddenByAdmin ? 'Approve' : 'Hide'}
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* ==================== TAB: CATEGORIES ==================== */}
          {activeTab === 'categories' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Categories ({categories.length})</h1>
              </div>

              <form onSubmit={handleCreateCategory} className="dashboard-card" style={{ display: 'flex', gap: '0.75rem', alignItems: 'center', maxWidth: '480px' }}>
                <input
                  type="text"
                  className="form-control"
                  placeholder="Add new category name..."
                  value={newCategoryName}
                  onChange={(e) => setNewCategoryName(e.target.value)}
                  required
                />
                <button type="submit" className="btn-admin-primary">Add</button>
              </form>

              <div className="admin-table-wrap">
                <table className="inventory-table">
                  <thead>
                    <tr>
                      <th>Category</th>
                      <th>Products Count</th>
                      <th>Total Stock Units</th>
                    </tr>
                  </thead>
                  <tbody>
                    {categories.map((c) => (
                      <tr key={c.categoryId}>
                        <td><strong>{c.categoryName}</strong></td>
                        <td>{c.productCount}</td>
                        <td>{c.totalStock}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* ==================== TAB: COUPONS ==================== */}
          {activeTab === 'coupons' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Coupons & FIRST10 Rules</h1>
              </div>

              <form onSubmit={handleSaveCoupon} className="dashboard-card">
                <h3 style={{ margin: '0 0 0.75rem' }}>{editingCouponId ? 'Edit Coupon' : 'Create / Update Coupon'}</h3>
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(170px, 1fr))', gap: '0.75rem' }}>
                  <div>
                    <label className="form-label">Code *</label>
                    <input type="text" className="form-control" required placeholder="FIRST10" value={couponForm.code} onChange={(e) => setCouponForm({ ...couponForm, code: e.target.value.toUpperCase() })} />
                  </div>
                  <div>
                    <label className="form-label">Type</label>
                    <select className="form-control" value={couponForm.discountType} onChange={(e) => setCouponForm({ ...couponForm, discountType: e.target.value })}>
                      <option value="PERCENT">PERCENT</option>
                      <option value="FLAT">FLAT</option>
                    </select>
                  </div>
                  <div>
                    <label className="form-label">Value *</label>
                    <input type="number" step="0.01" required className="form-control" value={couponForm.discountValue} onChange={(e) => setCouponForm({ ...couponForm, discountValue: e.target.value })} />
                  </div>
                  <div>
                    <label className="form-label">Min Order (₹)</label>
                    <input type="number" step="0.01" className="form-control" value={couponForm.minOrderAmount} onChange={(e) => setCouponForm({ ...couponForm, minOrderAmount: e.target.value })} />
                  </div>
                  <div>
                    <label className="form-label">Max Discount (₹)</label>
                    <input type="number" step="0.01" className="form-control" value={couponForm.maxDiscountAmount} onChange={(e) => setCouponForm({ ...couponForm, maxDiscountAmount: e.target.value })} />
                  </div>
                </div>
                <div style={{ marginTop: '0.75rem' }}>
                  <label className="form-label">Description</label>
                  <input type="text" className="form-control" value={couponForm.description} onChange={(e) => setCouponForm({ ...couponForm, description: e.target.value })} />
                </div>
                <div style={{ display: 'flex', gap: '1.25rem', margin: '0.75rem 0', flexWrap: 'wrap' }}>
                  <label className="address-checkbox-row">
                    <input type="checkbox" checked={couponForm.active} onChange={(e) => setCouponForm({ ...couponForm, active: e.target.checked })} />
                    <span>Active</span>
                  </label>
                  <label className="address-checkbox-row">
                    <input type="checkbox" checked={couponForm.firstOrderOnly} onChange={(e) => setCouponForm({ ...couponForm, firstOrderOnly: e.target.checked })} />
                    <span>1st Order Only (FIRST10 rule)</span>
                  </label>
                </div>
                <button type="submit" className="btn-admin-primary">{editingCouponId ? 'Update Coupon' : 'Save Coupon'}</button>
              </form>

              <div className="admin-table-wrap">
                <table className="inventory-table">
                  <thead>
                    <tr>
                      <th>Code</th>
                      <th>Discount</th>
                      <th>Min Order</th>
                      <th>Rule</th>
                      <th>Status</th>
                      <th>Actions</th>
                    </tr>
                  </thead>
                  <tbody>
                    {coupons.map((c) => (
                      <tr key={c.id}>
                        <td><strong>{c.code}</strong></td>
                        <td>{c.discountType === 'PERCENT' ? `${c.discountValue}%` : `₹${c.discountValue}`}</td>
                        <td>₹{c.minOrderAmount}</td>
                        <td>{c.firstOrderOnly ? '1st Order Only' : 'All Orders'}</td>
                        <td>{c.active ? 'Active' : 'Inactive'}</td>
                        <td>
                          <button
                            type="button"
                            className="btn-save-stock"
                            onClick={() => {
                              setEditingCouponId(c.id);
                              setCouponForm({
                                code: c.code,
                                discountType: c.discountType,
                                discountValue: String(c.discountValue),
                                minOrderAmount: String(c.minOrderAmount || 0),
                                maxDiscountAmount: c.maxDiscountAmount ? String(c.maxDiscountAmount) : '',
                                active: !!c.active,
                                firstOrderOnly: !!c.firstOrderOnly,
                                description: c.description || '',
                              });
                            }}
                          >
                            Edit
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* ==================== TAB: PAYMENTS (TEST MODE ONLY) ==================== */}
          {activeTab === 'payments' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Payments Configuration</h1>
              </div>

              <div className="dashboard-card" style={{ maxWidth: '640px' }}>
                <div className="kyc-block-banner">
                  ⚠️ {storeSettings.livePaymentBlockedMessage || 'Live payment blocked until KYC is complete.'}
                </div>
                <form onSubmit={handleSaveTestKey}>
                  <div className="form-group">
                    <label className="form-label">Active Mode</label>
                    <input type="text" className="form-control" value="Razorpay Test Mode Only" disabled />
                  </div>
                  <div className="form-group">
                    <label className="form-label">Razorpay Test Key ID * (must start with rzp_test_)</label>
                    <input
                      type="text"
                      className="form-control"
                      required
                      placeholder="rzp_test_..."
                      value={testKeyInput}
                      onChange={(e) => setTestKeyInput(e.target.value)}
                    />
                    <small style={{ color: '#64748b' }}>
                      Security rule: Key Secret is never accepted or shown in Admin UI; configure server secrets via environment variables only.
                    </small>
                  </div>
                  <button type="submit" className="btn-admin-primary">Save Test Key ID</button>
                </form>
              </div>
            </div>
          )}

          {/* ==================== TAB: CHATBOT & FAQS ==================== */}
          {activeTab === 'chatbot' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Chatbot History & FAQs</h1>
                <button className="btn-admin-primary" onClick={fetchChatbotAdminData}>Refresh</button>
              </div>

              <div className="admin-kpi-grid">
                <div className="admin-kpi-card"><div className="kpi-label">Chat Sessions</div><div className="kpi-value">{chatOverview.totalSessions || 0}</div></div>
                <div className="admin-kpi-card"><div className="kpi-label">Total Messages</div><div className="kpi-value">{chatOverview.totalMessages || 0}</div></div>
                <div className="admin-kpi-card"><div className="kpi-label">Open Unanswered</div><div className="kpi-value" style={{ color: '#d97706' }}>{chatOverview.openUnansweredCount || 0}</div></div>
                <div className="admin-kpi-card"><div className="kpi-label">Saved FAQs</div><div className="kpi-value">{faqs.length}</div></div>
              </div>

              <div className="dashboard-card">
                <h3 style={{ margin: '0 0 0.75rem' }}>❓ Unanswered Questions</h3>
                {(chatOverview.unansweredMessages || []).length === 0 ? (
                  <div className="admin-state-box">No unanswered questions logged.</div>
                ) : (
                  <div style={{ display: 'flex', flexDirection: 'column', gap: '0.6rem' }}>
                    {chatOverview.unansweredMessages.map((u) => (
                      <div key={u.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.75rem', flexWrap: 'wrap', padding: '0.75rem', borderRadius: '10px', background: u.resolvedByAdmin ? '#f8fafc' : '#fffbeb', border: '1px solid #e2e8f0' }}>
                        <div>
                          <strong>{u.userMessage}</strong>
                          <div style={{ fontSize: '0.78rem', color: '#64748b' }}>User: {u.username} • {u.resolvedByAdmin ? 'Resolved' : 'Needs FAQ'}</div>
                        </div>
                        {!u.resolvedByAdmin && (
                          <div style={{ display: 'flex', gap: '0.45rem' }}>
                            <button
                              type="button"
                              className="btn-save-stock"
                              onClick={() => {
                                setEditingFaqId(null);
                                setResolvingMsgId(u.id);
                                setFaqForm({
                                  question: u.userMessage,
                                  answer: '',
                                  keywords: u.userMessage.toLowerCase().replace(/[^a-z0-9\s]/g, '').split(/\s+/).filter((w) => w.length >= 4).slice(0, 4).join(','),
                                  category: 'CUSTOM',
                                  active: true,
                                });
                              }}
                            >
                              + Turn into FAQ
                            </button>
                            <button type="button" className="btn btn-outline" style={{ padding: '0.3rem 0.65rem', fontSize: '0.75rem' }} onClick={() => handleResolveOnly(u.id)}>
                              Mark Resolved
                            </button>
                          </div>
                        )}
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <form onSubmit={handleSaveFaq} className="dashboard-card">
                <h3 style={{ margin: '0 0 0.75rem' }}>{resolvingMsgId ? 'Resolve Question into FAQ' : editingFaqId ? 'Edit FAQ' : 'Add New FAQ'}</h3>
                <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: '0.75rem', marginBottom: '0.75rem' }}>
                  <div><label className="form-label">Question *</label><input type="text" className="form-control" required value={faqForm.question} onChange={(e) => setFaqForm({ ...faqForm, question: e.target.value })} /></div>
                  <div><label className="form-label">Keywords *</label><input type="text" className="form-control" required value={faqForm.keywords} onChange={(e) => setFaqForm({ ...faqForm, keywords: e.target.value })} /></div>
                  <div><label className="form-label">Category</label><input type="text" className="form-control" value={faqForm.category} onChange={(e) => setFaqForm({ ...faqForm, category: e.target.value })} /></div>
                </div>
                <div className="form-group">
                  <label className="form-label">Bot Answer *</label>
                  <textarea rows={2} className="form-control" required value={faqForm.answer} onChange={(e) => setFaqForm({ ...faqForm, answer: e.target.value })} />
                </div>
                <button type="submit" className="btn-admin-primary">{resolvingMsgId ? 'Save FAQ & Resolve' : editingFaqId ? 'Update FAQ' : 'Add FAQ'}</button>
              </form>

              <div className="dashboard-card">
                <h3 style={{ margin: '0 0 0.75rem' }}>Saved FAQs ({faqs.length})</h3>
                <div className="admin-table-wrap">
                  <table className="inventory-table">
                    <thead><tr><th>Question & Answer</th><th>Keywords</th><th>Actions</th></tr></thead>
                    <tbody>
                      {faqs.map((f) => (
                        <tr key={f.id}>
                          <td><strong>{f.question}</strong><div style={{ fontSize: '0.8rem', color: '#64748b' }}>{f.answer}</div></td>
                          <td><code>{f.keywords}</code></td>
                          <td>
                            <div style={{ display: 'flex', gap: '0.4rem' }}>
                              <button type="button" className="btn-save-stock" onClick={() => { setEditingFaqId(f.id); setResolvingMsgId(null); setFaqForm({ question: f.question, answer: f.answer, keywords: f.keywords, category: f.category || 'GENERAL', active: f.active }); }}>Edit</button>
                              <button type="button" className="btn-delete-row" onClick={() => handleDeleteFaq(f.id)}>Delete</button>
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>

              <div className="dashboard-card">
                <h3 style={{ margin: '0 0 0.75rem' }}>Recent Chat History</h3>
                <div className="admin-table-wrap">
                  <table className="inventory-table">
                    <thead><tr><th>User</th><th>Message</th><th>Intent</th><th>Bot Reply</th></tr></thead>
                    <tbody>
                      {(chatOverview.recentMessages || []).map((m) => (
                        <tr key={m.id}>
                          <td><strong>{m.username}</strong></td>
                          <td>{m.userMessage}</td>
                          <td>{m.detectedIntent}</td>
                          <td style={{ fontSize: '0.8rem', color: '#475569' }}>{m.botReply}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          )}

          {/* ==================== TAB: CUSTOMER QUERIES ==================== */}
          {activeTab === 'queries' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Customer Queries &amp; Questions ({customerQueries.length})</h1>
                <button type="button" className="btn btn-outline" onClick={fetchCustomerQueries}>↻ Refresh</button>
              </div>
              {customerQueries.length === 0 ? (
                <div className="admin-state-box">No customer support questions received yet.</div>
              ) : (
                <div style={{ display: 'flex', flexDirection: 'column', gap: '0.85rem' }}>
                  {customerQueries.map((q) => (
                    <div key={q.id} className="dashboard-card">
                      <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '0.4rem' }}>
                        <div>
                          <span className="status-badge-chip placed">{q.category}</span>{' '}
                          <strong style={{ fontSize: '0.96rem' }}>{q.subject}</strong>
                          {q.orderId && <span style={{ marginLeft: '0.5rem', fontSize: '0.8rem', color: '#64748b' }}>Order: {q.orderId}</span>}
                        </div>
                        <span className={`status-badge-chip ${q.status === 'ANSWERED' ? 'delivered' : 'shipped'}`}>
                          {q.status}
                        </span>
                      </div>
                      <div style={{ fontSize: '0.82rem', color: '#64748b', marginBottom: '0.45rem' }}>
                        From: <b>{q.username}</b> ({q.email}) • {q.createdAt ? new Date(q.createdAt).toLocaleString('en-IN') : '-'}
                      </div>
                      <p style={{ margin: '0 0 0.65rem', fontSize: '0.9rem', color: '#1e293b' }}>{q.question}</p>

                      {q.adminReply && (
                        <div style={{ background: '#ecfdf5', border: '1px solid #a7f3d0', borderRadius: '8px', padding: '0.55rem 0.8rem', marginBottom: '0.65rem', fontSize: '0.84rem', color: '#065f46' }}>
                          <strong>Replied ({q.repliedBy || 'admin'}):</strong> {q.adminReply}
                        </div>
                      )}

                      <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}>
                        <input
                          type="text"
                          className="form-control"
                          style={{ flex: 1, minWidth: '240px' }}
                          placeholder={q.adminReply ? 'Update your reply...' : 'Write reply to customer...'}
                          value={queryReplyDrafts[q.id] ?? ''}
                          onChange={(e) => setQueryReplyDrafts((prev) => ({ ...prev, [q.id]: e.target.value }))}
                        />
                        <button
                          type="button"
                          className="btn-admin-primary"
                          disabled={replyingQueryId === q.id}
                          onClick={() => handleReplyCustomerQuery(q.id)}
                        >
                          {replyingQueryId === q.id ? 'Sending...' : 'Send Reply'}
                        </button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}

          {/* ==================== TAB: HELP SETTINGS & ADMIN SECURITY ==================== */}
          {activeTab === 'help-settings' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Help Settings &amp; Admin Security</h1>
              </div>
              <div className="admin-split-grid">
                <form onSubmit={handleSaveHelpSettings} className="dashboard-card">
                  <h3 style={{ margin: '0 0 0.85rem' }}>🛟 Store Support Contact</h3>
                  <div className="form-group">
                    <label className="form-label">Store Brand Name</label>
                    <input type="text" className="form-control" value={storeSettings.storeName || ''} onChange={(e) => setStoreSettings({ ...storeSettings, storeName: e.target.value })} />
                  </div>
                  <div className="form-group">
                    <label className="form-label">Support Contact Number</label>
                    <input type="text" className="form-control" value={storeSettings.supportPhone || ''} onChange={(e) => setStoreSettings({ ...storeSettings, supportPhone: e.target.value })} />
                  </div>
                  <div className="form-group">
                    <label className="form-label">Support Email</label>
                    <input type="email" className="form-control" value={storeSettings.supportEmail || ''} onChange={(e) => setStoreSettings({ ...storeSettings, supportEmail: e.target.value })} />
                  </div>
                  <div className="form-group">
                    <label className="form-label">Support Hours / Time</label>
                    <input type="text" className="form-control" value={storeSettings.supportHours || ''} onChange={(e) => setStoreSettings({ ...storeSettings, supportHours: e.target.value })} />
                  </div>
                  <button type="submit" className="btn-admin-primary">Save Help Settings</button>
                </form>

                <form onSubmit={handleChangeAdminPassword} className="dashboard-card">
                  <h3 style={{ margin: '0 0 0.85rem' }}>🔐 Change Admin Password</h3>
                  <div className="form-group">
                    <label className="form-label">Current Password *</label>
                    <input
                      type="password"
                      className="form-control"
                      required
                      value={adminPwForm.currentPassword}
                      onChange={(e) => setAdminPwForm({ ...adminPwForm, currentPassword: e.target.value })}
                      placeholder="Enter current admin password"
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label">New Password * (min 6 characters)</label>
                    <input
                      type="password"
                      className="form-control"
                      required
                      minLength={6}
                      value={adminPwForm.newPassword}
                      onChange={(e) => setAdminPwForm({ ...adminPwForm, newPassword: e.target.value })}
                      placeholder="Enter new admin password"
                    />
                  </div>
                  <div className="form-group">
                    <label className="form-label">Confirm New Password *</label>
                    <input
                      type="password"
                      className="form-control"
                      required
                      minLength={6}
                      value={adminPwForm.confirmPassword}
                      onChange={(e) => setAdminPwForm({ ...adminPwForm, confirmPassword: e.target.value })}
                      placeholder="Re-enter new admin password"
                    />
                  </div>
                  <button type="submit" className="btn-admin-primary" disabled={savingAdminPw}>
                    {savingAdminPw ? 'Updating...' : 'Update Admin Password'}
                  </button>
                </form>
              </div>
            </div>
          )}

          {/* ==================== TAB: REPORTS LOG & AUDIT LOG ==================== */}
          {activeTab === 'reports' && (
            <div className="admin-view-body">
              <div className="admin-view-header">
                <h1 className="admin-page-title">Reports Log & Admin Audit Log</h1>
                <div style={{ display: 'flex', gap: '0.5rem' }}>
                  <button className="btn-admin-primary" onClick={() => handleDownloadReport('csv')}>⬇ Export CSV</button>
                  <button className="btn btn-outline" onClick={() => handleDownloadReport('pdf')}>📄 Export PDF</button>
                </div>
              </div>

              <div className="dashboard-card">
                <h3 style={{ margin: '0 0 0.75rem' }}>📋 Reports Download History ({reportLogs.length})</h3>
                {reportLogs.length === 0 ? (
                  <div className="admin-state-box">No reports downloaded yet. Click Export CSV or Export PDF above.</div>
                ) : (
                  <div className="admin-table-wrap">
                    <table className="inventory-table">
                      <thead><tr><th>Date & Time</th><th>Format</th><th>Scope</th><th>Generated By</th><th>Snapshot Summary</th></tr></thead>
                      <tbody>
                        {reportLogs.map((r) => (
                          <tr key={r.id}>
                            <td>{r.createdAt ? new Date(r.createdAt).toLocaleString('en-IN') : '-'}</td>
                            <td><strong>{r.reportType}</strong></td>
                            <td>{r.reportScope}</td>
                            <td>{r.generatedBy}</td>
                            <td style={{ fontSize: '0.8rem', color: '#475569' }}>{r.summaryText}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>

              <div className="dashboard-card">
                <h3 style={{ margin: '0 0 0.75rem' }}>🛡️ Audit Log ({auditLogs.length})</h3>
                {auditLogs.length === 0 ? (
                  <div className="admin-state-box">No audit actions logged yet.</div>
                ) : (
                  <div className="admin-table-wrap">
                    <table className="inventory-table">
                      <thead><tr><th>Timestamp</th><th>Admin</th><th>Action</th><th>Target</th><th>Details</th></tr></thead>
                      <tbody>
                        {auditLogs.map((a) => (
                          <tr key={a.id}>
                            <td>{a.createdAt ? new Date(a.createdAt).toLocaleString('en-IN') : '-'}</td>
                            <td><strong>{a.adminUsername}</strong></td>
                            <td><code>{a.actionType}</code></td>
                            <td>{a.targetEntity} ({a.targetId})</td>
                            <td style={{ fontSize: '0.82rem' }}>{a.details}</td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </div>
            </div>
          )}
        </main>
      </div>

      <AdminModals
        restockModalProduct={restockModalProduct}
        sizeStockDraft={sizeStockDraft}
        setSizeStockDraft={setSizeStockDraft}
        savingStock={savingStock}
        onCloseRestock={() => setRestockModalProduct(null)}
        onSaveSizeStock={handleSaveSizeStock}
        orderDetail={orderDetail}
        returnDraft={returnDraft}
        setReturnDraft={setReturnDraft}
        onCloseOrderDetail={() => setOrderDetail(null)}
        onDownloadInvoice={handleDownloadAdminInvoice}
        onSaveReturnRefund={handleSaveReturnRefund}
        customerDetail={customerDetail}
        onCloseCustomerDetail={() => setCustomerDetail(null)}
        onResetCustomerPassword={handleResetCustomerPassword}
      />
    </div>
  );
}
