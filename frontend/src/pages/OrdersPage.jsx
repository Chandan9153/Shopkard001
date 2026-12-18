import React, { useState, useEffect } from 'react';
import { apiRequest } from '../services/api';
import { useAuth } from '../context/AuthContext';

export async function downloadPaymentSlipPdf(orderId) {
  const response = await fetch(`/api/orders/${encodeURIComponent(orderId)}/slip`, {
    method: 'GET',
    credentials: 'include',
  });
  if (!response.ok) {
    throw new Error('Could not download payment slip');
  }
  const blob = await response.blob();
  const url = window.URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `ShopKart-Slip-${orderId}.pdf`;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  window.URL.revokeObjectURL(url);
}

const PROGRESS_STEPS = [
  { key: 'Placed', label: 'Confirmed', icon: '✓', hint: 'Order confirmed and received by ShopKart' },
  { key: 'Packed', label: 'Packed', icon: '📦', hint: 'Items quality-checked & packed for dispatch' },
  { key: 'Shipped', label: 'Shipped', icon: '🚚', hint: 'On the way to your delivery PIN code' },
  { key: 'Delivered', label: 'Delivered', icon: '📬', hint: 'Handed over at your delivery address' },
];

function formatMoney(val) {
  return `₹${Number(val || 0).toLocaleString('en-IN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
}

export default function OrdersPage({ navigateTo, onOpenProduct, onNeedHelp }) {
  const { currentUser } = useAuth();
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [resendingOrderId, setResendingOrderId] = useState(null);
  const [confirmCancelId, setConfirmCancelId] = useState(null);
  const [cancellingOrderId, setCancellingOrderId] = useState(null);
  const [expandedDetails, setExpandedDetails] = useState({});
  const [activeStepTip, setActiveStepTip] = useState({});
  const [toast, setToast] = useState(null);

  const showToast = (msg, type = 'success') => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3500);
  };

  useEffect(() => {
    if (!currentUser) {
      navigateTo('login');
      return;
    }

    async function loadOrders() {
      setLoading(true);
      const res = await apiRequest('/api/orders');
      if (res.ok && res.data) {
        setOrders(res.data);
      }
      setLoading(false);
    }
    loadOrders();
  }, [currentUser, navigateTo]);

  const handleDownloadSlip = async (orderId) => {
    try {
      await downloadPaymentSlipPdf(orderId);
      showToast(`Downloaded PDF slip for #${orderId}`);
    } catch (err) {
      showToast(err.message || 'Failed to download slip', 'error');
    }
  };

  const handleResendSlip = async (orderId) => {
    setResendingOrderId(orderId);
    const res = await apiRequest(`/api/orders/${encodeURIComponent(orderId)}/resend-slip`, {
      method: 'POST',
    });
    setResendingOrderId(null);

    if (res.ok && res.data) {
      setOrders((prev) =>
        prev.map((o) =>
          o.orderId === orderId
            ? { ...o, slipEmailStatus: res.data.slipEmailStatus || 'SENT', slipEmailError: null }
            : o
        )
      );
      showToast(res.data.message || 'Payment slip sent!', 'success');
    } else {
      setOrders((prev) =>
        prev.map((o) =>
          o.orderId === orderId
            ? { ...o, slipEmailStatus: 'FAILED', slipEmailError: res.error || 'Email send failed' }
            : o
        )
      );
      showToast(res.error || 'Failed to resend payment slip', 'error');
    }
  };

  const handleCancelOrder = async (orderId) => {
    setCancellingOrderId(orderId);
    const res = await apiRequest(`/api/orders/${encodeURIComponent(orderId)}/cancel`, {
      method: 'POST',
    });
    setCancellingOrderId(null);
    setConfirmCancelId(null);

    if (res.ok && res.data) {
      setOrders((prev) =>
        prev.map((o) =>
          o.orderId === orderId
            ? { ...o, fulfillmentStatus: res.data.fulfillmentStatus || 'Cancelled' }
            : o
        )
      );
      showToast(res.data.message || `Order #${orderId} cancelled.`, 'success');
    } else {
      showToast(res.error || 'Could not cancel order.', 'error');
    }
  };

  const toggleOrderDetails = (orderId) => {
    setExpandedDetails((prev) => ({ ...prev, [orderId]: !prev[orderId] }));
  };

  if (loading) {
    return <div style={{ textAlign: 'center', padding: '4rem' }}>Loading your orders...</div>;
  }

  if (orders.length === 0) {
    return (
      <div className="empty-state">
        <div className="empty-icon">📦</div>
        <h3>You have not placed any orders yet</h3>
        <p>Explore our latest apparel collection and place your first order.</p>
        <button className="btn btn-accent" onClick={() => navigateTo('home')}>
          Start Shopping
        </button>
      </div>
    );
  }

  return (
    <div className="orders-page-container">
      {toast && (
        <div className="toast-container">
          <div className={`toast toast-${toast.type}`}>{toast.msg}</div>
        </div>
      )}

      <div className="orders-page-head">
        <div>
          <h2 style={{ fontFamily: 'Playfair Display, serif', fontSize: '2rem', margin: 0 }}>
            Your Orders ({orders.length})
          </h2>
          <p style={{ color: '#6b7280', margin: '0.25rem 0 0', fontSize: '0.9rem' }}>
            Track delivery progress, rate your styles, download PDF payment slips, or message Support directly.
          </p>
        </div>
        <button type="button" className="btn btn-outline" onClick={() => navigateTo('home')}>
          ← Continue Shopping
        </button>
      </div>

      <div className="orders-list">
        {orders.map((order) => {
          const formattedDate = new Date(order.createdAt).toLocaleString('en-IN', {
            day: 'numeric',
            month: 'short',
            year: 'numeric',
            hour: '2-digit',
            minute: '2-digit',
            hour12: true,
          });

          const estDateStr = order.estimatedDeliveryDate
            ? new Date(order.estimatedDeliveryDate).toLocaleDateString('en-IN', {
                day: 'numeric',
                month: 'short',
                year: 'numeric',
              })
            : '4-5 business days';

          const isCod = order.paymentMethod === 'COD';
          const payStatus = order.paymentStatus || (isCod ? 'COD - Pay at Delivery' : 'Paid');
          const slipFailed = order.slipEmailStatus === 'FAILED';
          const fulfillment = order.fulfillmentStatus || 'Placed';
          const isCancelled = fulfillment.toLowerCase() === 'cancelled';
          const canCancel = ['placed', 'packed'].includes(fulfillment.toLowerCase());
          const activeStepIdx = Math.max(
            0,
            PROGRESS_STEPS.findIndex((s) => s.key.toLowerCase() === fulfillment.toLowerCase())
          );
          const detailsOpen = Boolean(expandedDetails[order.orderId]);

          return (
            <article key={order.orderId} className="order-card-modern">
              {/* Top Rose-Tinted Summary Header */}
              <div className="order-card-top">
                <div className="order-top-meta">
                  <div className="order-meta-col">
                    <span className="order-meta-label">ORDER ID</span>
                    <strong className="order-meta-id">#{order.orderId}</strong>
                  </div>

                  <div className="order-meta-col">
                    <span className="order-meta-label">ORDER DATE</span>
                    <span className="order-meta-val">📅 {formattedDate}</span>
                  </div>

                  <div className="order-meta-col">
                    <span className="order-meta-label">STATUS</span>
                    <div className="order-status-pills-wrap">
                      <span className={`order-pill-status ${isCancelled ? 'cancelled' : 'success'}`}>
                        {isCancelled ? 'CANCELLED' : (order.status || 'SUCCESS')}
                      </span>
                      <span className={`order-pill-pay ${isCod ? 'cod' : 'paid'}`}>
                        {isCod ? '💵 COD' : '💳 Paid'}
                      </span>
                    </div>
                  </div>
                </div>

                <div className="order-top-total">
                  <span className="order-meta-label">ORDER TOTAL</span>
                  <strong className="order-total-amount">{formatMoney(order.totalAmount)}</strong>
                  {order.couponCode && Number(order.discountAmount) > 0 && (
                    <span className="order-coupon-saved">
                      Saved {formatMoney(order.discountAmount)} ({order.couponCode})
                    </span>
                  )}
                </div>
              </div>

              {/* Product Table */}
              <div className="order-table-scroll">
                <table className="order-modern-table">
                  <thead>
                    <tr>
                      <th>PRODUCT</th>
                      <th>DESCRIPTION</th>
                      <th style={{ textAlign: 'center' }}>QTY</th>
                      <th style={{ textAlign: 'right' }}>UNIT PRICE</th>
                      <th style={{ textAlign: 'right' }}>LINE TOTAL</th>
                    </tr>
                  </thead>
                  <tbody>
                    {(order.items || []).map((item) => (
                      <tr key={item.id}>
                        <td>
                          <div className="order-prod-cell">
                            <img
                              src={item.imageUrl}
                              alt={item.name}
                              onClick={() => onOpenProduct && item.productId && onOpenProduct(item.productId)}
                              style={{ cursor: onOpenProduct && item.productId ? 'pointer' : 'default' }}
                            />
                            <div>
                              <div
                                className="order-prod-title"
                                onClick={() => onOpenProduct && item.productId && onOpenProduct(item.productId)}
                                style={{ cursor: onOpenProduct && item.productId ? 'pointer' : 'default' }}
                              >
                                {item.name}
                              </div>
                              <div className="order-prod-sub">
                                <span className="order-size-tag">Size: {item.size || 'M'}</span>
                                {onOpenProduct && item.productId && (
                                  <button
                                    type="button"
                                    className="order-rate-link"
                                    onClick={() => onOpenProduct(item.productId)}
                                  >
                                    ⭐ Rate &amp; Review
                                  </button>
                                )}
                              </div>
                            </div>
                          </div>
                        </td>
                        <td className="order-desc-cell">
                          {item.description || 'ShopKart curated apparel item'}
                        </td>
                        <td style={{ textAlign: 'center', fontWeight: 700 }}>{item.quantity}</td>
                        <td style={{ textAlign: 'right', fontWeight: 600 }}>{formatMoney(item.pricePerUnit)}</td>
                        <td style={{ textAlign: 'right' }}>
                          <strong className="order-line-total">{formatMoney(item.totalPrice)}</strong>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {/* Optional Toggleable Delivery, Payment & Email Details Strip */}
              <div className="order-sub-strip">
                <button
                  type="button"
                  className="order-details-toggle"
                  onClick={() => toggleOrderDetails(order.orderId)}
                >
                  {detailsOpen ? '▾ Hide Delivery & Payment Info' : '▸ View Delivery Address & Slip Status'}
                </button>
                <div className="order-strip-right">
                  <span style={{ fontSize: '0.8rem', color: '#6b7280' }}>
                    Est. Delivery: <strong>{isCancelled ? 'Cancelled' : estDateStr}</strong>
                  </span>
                  <span className={`slip-status-pill ${slipFailed ? 'failed' : 'sent'}`}>
                    {order.slipEmailStatus === 'SENT'
                      ? '✉️ Slip Emailed'
                      : slipFailed
                      ? '⚠️ Email Failed'
                      : '✉️ Slip Pending'}
                  </span>
                  <button
                    type="button"
                    className="order-mini-resend"
                    disabled={resendingOrderId === order.orderId}
                    onClick={() => handleResendSlip(order.orderId)}
                  >
                    {resendingOrderId === order.orderId ? 'Sending...' : '↻ Resend Email'}
                  </button>
                </div>
              </div>

              {detailsOpen && (
                <div className="order-expanded-info">
                  <div>
                    <strong>📍 Delivery Address:</strong>{' '}
                    {order.shippingPinCode ? (
                      <>
                        {order.shippingName}
                        {order.shippingPhone ? ` (${order.shippingPhone})` : ''} — {order.shippingFullAddress}
                        {order.shippingArea ? `, ${order.shippingArea}` : ''}, {order.shippingDistrict}, {order.shippingState} -{' '}
                        <b>{order.shippingPinCode}</b> ({order.shippingCountry || 'India'})
                      </>
                    ) : (
                      <span>{order.customerEmail || 'Standard account delivery'}</span>
                    )}
                  </div>
                  <div style={{ display: 'flex', flexWrap: 'wrap', gap: '1.25rem', marginTop: '0.45rem' }}>
                    <span><strong>Payment Status:</strong> {payStatus}</span>
                    <span><strong>Subtotal:</strong> {formatMoney(order.subtotalAmount ?? order.totalAmount)}</span>
                    <span><strong>Delivery:</strong> {Number(order.shippingAmount) > 0 ? formatMoney(order.shippingAmount) : 'FREE'}</span>
                    {order.returnStatus && order.returnStatus !== 'NONE' && (
                      <span>
                        <strong>Return/Refund:</strong> {order.returnStatus}
                        {Number(order.refundAmount) > 0 ? ` (${formatMoney(order.refundAmount)})` : ''}
                      </span>
                    )}
                  </div>
                  {slipFailed && order.slipEmailError && (
                    <div style={{ color: '#b45309', marginTop: '0.4rem' }}>
                      Note: Email delivery issue ({order.slipEmailError}). You can download the PDF slip directly below.
                    </div>
                  )}
                </div>
              )}

              {/* Inline Cancel Confirmation Banner */}
              {confirmCancelId === order.orderId && (
                <div className="order-cancel-confirm-bar">
                  <span>Cancel order <strong>#{order.orderId}</strong>? Stock will be released immediately.</span>
                  <div style={{ display: 'flex', gap: '0.5rem' }}>
                    <button
                      type="button"
                      className="btn order-btn-cancel-confirm"
                      disabled={cancellingOrderId === order.orderId}
                      onClick={() => handleCancelOrder(order.orderId)}
                    >
                      {cancellingOrderId === order.orderId ? 'Cancelling...' : 'Yes, Cancel Order'}
                    </button>
                    <button
                      type="button"
                      className="btn btn-outline"
                      style={{ padding: '0.35rem 0.85rem', fontSize: '0.82rem' }}
                      onClick={() => setConfirmCancelId(null)}
                    >
                      Keep Order
                    </button>
                  </div>
                </div>
              )}

              {/* Bottom Interactive Progress Stepper + Action Buttons */}
              <div className="order-card-footer">
                {isCancelled ? (
                  <div className="order-cancelled-stepper">
                    <span className="order-step-circle cancelled">✕</span>
                    <div>
                      <strong style={{ color: '#b91c1c', fontSize: '0.88rem' }}>Order Cancelled</strong>
                      <div style={{ fontSize: '0.76rem', color: '#6b7280' }}>
                        Need a refund update? Click Need Help? to message Admin.
                      </div>
                    </div>
                  </div>
                ) : (
                  <div className="order-stepper">
                    {PROGRESS_STEPS.map((step, idx) => {
                      const done = idx <= activeStepIdx;
                      const isCurrent = idx === activeStepIdx;
                      return (
                        <React.Fragment key={step.key}>
                          <button
                            type="button"
                            className={`order-step-item ${done ? 'done' : ''} ${isCurrent ? 'current' : ''}`}
                            onClick={() =>
                              setActiveStepTip((prev) => ({
                                ...prev,
                                [order.orderId]:
                                  prev[order.orderId] === step.hint ? null : step.hint,
                              }))
                            }
                            title={step.hint}
                          >
                            <span className="order-step-circle">{done ? (idx === 0 || idx < activeStepIdx ? '✓' : step.icon) : step.icon}</span>
                            <span className="order-step-label">{step.label}</span>
                          </button>
                          {idx < PROGRESS_STEPS.length - 1 && (
                            <span className={`order-step-line ${idx < activeStepIdx ? 'done' : ''}`} />
                          )}
                        </React.Fragment>
                      );
                    })}
                  </div>
                )}

                <div className="order-footer-actions">
                  <button
                    type="button"
                    className="order-action-pill help"
                    onClick={() => {
                      if (onNeedHelp) {
                        onNeedHelp(order.orderId);
                      } else {
                        navigateTo('support-queries');
                      }
                    }}
                  >
                    🛟 Need Help?
                  </button>

                  <button
                    type="button"
                    className="order-action-pill invoice"
                    onClick={() => handleDownloadSlip(order.orderId)}
                  >
                    📥 Download Slip (PDF)
                  </button>

                  {canCancel && (
                    <button
                      type="button"
                      className="order-action-pill cancel"
                      onClick={() =>
                        setConfirmCancelId((prev) => (prev === order.orderId ? null : order.orderId))
                      }
                    >
                      ⊗ Cancel Order
                    </button>
                  )}
                </div>
              </div>

              {activeStepTip[order.orderId] && (
                <div className="order-step-tip">
                  ℹ️ {activeStepTip[order.orderId]} (Est. delivery: {estDateStr})
                </div>
              )}
            </article>
          );
        })}
      </div>
    </div>
  );
}
