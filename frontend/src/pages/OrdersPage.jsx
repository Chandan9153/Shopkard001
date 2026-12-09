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

export default function OrdersPage({ navigateTo }) {
  const { currentUser } = useAuth();
  const [orders, setOrders] = useState([]);
  const [loading, setLoading] = useState(true);
  const [resendingOrderId, setResendingOrderId] = useState(null);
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
      showToast(`Downloaded payment slip for ${orderId}`);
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
    <div>
      {toast && (
        <div className="toast-container">
          <div className={`toast toast-${toast.type}`}>{toast.msg}</div>
        </div>
      )}

      <h2 style={{ fontFamily: 'Playfair Display, serif', fontSize: '2rem', margin: '2rem 0 1.5rem' }}>
        Your Order History
      </h2>

      <div className="orders-list">
        {orders.map((order) => {
          const formattedDate = new Date(order.createdAt).toLocaleDateString('en-IN', {
            day: 'numeric',
            month: 'short',
            year: 'numeric',
            hour: '2-digit',
            minute: '2-digit',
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

          return (
            <div key={order.orderId} className="order-card">
              <div className="order-card-header">
                <div className="order-meta">
                  <div className="meta-group">
                    <span>Order Placed</span>
                    <strong>{formattedDate}</strong>
                  </div>
                  <div className="meta-group">
                    <span>Order ID</span>
                    <strong>{order.orderId}</strong>
                  </div>
                  <div className="meta-group">
                    <span>Total Amount</span>
                    <strong style={{ color: '#059669' }}>₹{Number(order.totalAmount).toFixed(2)}</strong>
                  </div>
                  <div className="meta-group">
                    <span>Payment Method</span>
                    <strong>{isCod ? '💵 Cash on Delivery' : '💳 Razorpay Online'}</strong>
                  </div>
                  <div className="meta-group">
                    <span>Order Status</span>
                    <strong style={{ color: order.fulfillmentStatus === 'Cancelled' ? '#dc2626' : order.fulfillmentStatus === 'Delivered' ? '#059669' : '#1d4ed8' }}>
                      {order.fulfillmentStatus || 'Placed'}
                    </strong>
                  </div>
                  <div className="meta-group">
                    <span>Payment Status</span>
                    <strong style={{ color: isCod ? '#b45309' : '#059669' }}>{payStatus}</strong>
                  </div>
                  {order.returnStatus && order.returnStatus !== 'NONE' && (
                    <div className="meta-group">
                      <span>Return / Refund</span>
                      <strong style={{ color: '#7c3aed' }}>
                        {order.returnStatus}
                        {Number(order.refundAmount) > 0 ? ` (₹${Number(order.refundAmount).toFixed(2)})` : ''}
                      </strong>
                    </div>
                  )}
                  <div className="meta-group">
                    <span>Est. Delivery</span>
                    <strong>{estDateStr}</strong>
                  </div>
                  {order.couponCode && Number(order.discountAmount) > 0 && (
                    <div className="meta-group">
                      <span>Coupon Saved</span>
                      <strong style={{ color: '#059669' }}>
                        {order.couponCode} (-₹{Number(order.discountAmount).toFixed(2)})
                      </strong>
                    </div>
                  )}
                </div>

                <div className="slip-actions-row">
                  <span className={`slip-status-pill ${slipFailed ? 'failed' : 'sent'}`}>
                    {order.slipEmailStatus === 'SENT'
                      ? '✉️ Slip Emailed'
                      : slipFailed
                      ? '⚠️ Email Failed'
                      : '✉️ Slip Pending'}
                  </span>
                  <button
                    type="button"
                    className="btn btn-outline"
                    style={{ padding: '0.4rem 0.85rem', fontSize: '0.82rem' }}
                    onClick={() => handleDownloadSlip(order.orderId)}
                  >
                    📄 Download Slip
                  </button>
                  <button
                    type="button"
                    className={`btn ${slipFailed ? 'btn-accent' : 'btn-secondary'}`}
                    style={{ padding: '0.4rem 0.85rem', fontSize: '0.82rem' }}
                    disabled={resendingOrderId === order.orderId}
                    onClick={() => handleResendSlip(order.orderId)}
                  >
                    {resendingOrderId === order.orderId ? 'Sending...' : '🔄 Resend Slip'}
                  </button>
                </div>
              </div>

              {slipFailed && order.slipEmailError && (
                <div style={{ background: '#fef3c7', color: '#92400e', padding: '0.55rem 1.25rem', fontSize: '0.82rem', borderBottom: '1px solid #fde68a' }}>
                  Slip email failed ({order.slipEmailError}). You can download the PDF directly or click Resend Slip.
                </div>
              )}

              {order.shippingPinCode && (
                <div style={{ background: '#f8fafc', color: '#334155', padding: '0.55rem 1.25rem', fontSize: '0.83rem', borderBottom: '1px solid #e5e7eb' }}>
                  <strong>📍 Delivery Address:</strong> {order.shippingName}
                  {order.shippingPhone ? ` (${order.shippingPhone})` : ''} — {order.shippingFullAddress}
                  {order.shippingArea ? `, ${order.shippingArea}` : ''}, {order.shippingDistrict}, {order.shippingState} - <b>{order.shippingPinCode}</b> ({order.shippingCountry || 'India'})
                </div>
              )}

              <table className="order-card-table">
                <thead>
                  <tr>
                    <th>Clothing Item</th>
                    <th>Size</th>
                    <th>Qty</th>
                    <th>Price at Order (Saved)</th>
                    <th>Line Total</th>
                  </tr>
                </thead>
                <tbody>
                  {(order.items || []).map((item) => (
                    <tr key={item.id}>
                      <td>
                        <div className="table-product-cell">
                          <img src={item.imageUrl} alt={item.name} />
                          <div>
                            <strong>{item.name}</strong>
                            <p style={{ fontSize: '0.8rem', color: '#6b7280' }}>
                              {item.description}
                            </p>
                          </div>
                        </div>
                      </td>
                      <td>
                        <span style={{ background: '#f3f4f6', padding: '0.2rem 0.55rem', borderRadius: '6px', fontWeight: 600, fontSize: '0.82rem' }}>
                          {item.size || 'M'}
                        </span>
                      </td>
                      <td>{item.quantity}</td>
                      <td>₹{Number(item.pricePerUnit).toFixed(2)}</td>
                      <td>
                        <strong>₹{Number(item.totalPrice).toFixed(2)}</strong>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          );
        })}
      </div>
    </div>
  );
}
