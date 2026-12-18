import React, { useEffect, useState } from 'react';

const RETURN_STATUSES = ['NONE', 'REQUESTED', 'APPROVED', 'REFUNDED', 'REJECTED'];

export default function AdminModals({
  restockModalProduct,
  sizeStockDraft,
  setSizeStockDraft,
  savingStock,
  onCloseRestock,
  onSaveSizeStock,
  orderDetail,
  returnDraft,
  setReturnDraft,
  onCloseOrderDetail,
  onDownloadInvoice,
  onSaveReturnRefund,
  customerDetail,
  onCloseCustomerDetail,
  onResetCustomerPassword,
}) {
  const [customerSection, setCustomerSection] = useState('overview'); // 'overview' | 'orders' | 'bag' | 'activity'
  const [resetPwDraft, setResetPwDraft] = useState('');
  const [showResetPw, setShowResetPw] = useState(false);
  const [resetPwMsg, setResetPwMsg] = useState(null);
  const [issuedTempPw, setIssuedTempPw] = useState('');
  const [resettingPw, setResettingPw] = useState(false);

  useEffect(() => {
    if (customerDetail) {
      setCustomerSection('overview');
      setResetPwDraft('');
      setShowResetPw(false);
      setResetPwMsg(null);
      setIssuedTempPw('');
    }
  }, [customerDetail?.userId]);

  useEffect(() => {
    const onKeyDown = (e) => {
      if (e.key === 'Escape') {
        if (restockModalProduct) onCloseRestock();
        else if (orderDetail) onCloseOrderDetail();
        else if (customerDetail) onCloseCustomerDetail();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [restockModalProduct, orderDetail, customerDetail, onCloseRestock, onCloseOrderDetail, onCloseCustomerDetail]);

  const addresses = customerDetail?.addresses || [];
  const orders = customerDetail?.orders || [];
  const cartItems = customerDetail?.cartItems || [];
  const wishlistItems = customerDetail?.wishlistItems || [];
  const reviews = customerDetail?.reviews || [];
  const chatMessages = customerDetail?.chatMessages || [];
  const supportQueries = customerDetail?.supportQueries || [];

  return (
    <>
      {restockModalProduct && (
        <div className="modal-overlay" onClick={onCloseRestock}>
          <div className="modal-container" onClick={(e) => e.stopPropagation()} style={{ maxWidth: '480px' }}>
            <div className="modal-header">
              <h3>Size-Wise Restock — {restockModalProduct.name}</h3>
              <button className="modal-close-btn" onClick={onCloseRestock}>&times;</button>
            </div>
            <form onSubmit={onSaveSizeStock} className="modal-body">
              <p style={{ fontSize: '0.84rem', color: '#64748b', marginTop: 0 }}>
                Adjust size inventory below. Total stock &amp; category totals sync automatically.
              </p>
              <div className="size-stock-grid">
                {Object.entries(sizeStockDraft).map(([sz, qty]) => (
                  <div key={sz}>
                    <label className="form-label">{sz}</label>
                    <input
                      type="number"
                      min="0"
                      className="form-control"
                      value={qty}
                      onChange={(e) => setSizeStockDraft({ ...sizeStockDraft, [sz]: Math.max(0, Number(e.target.value || 0)) })}
                    />
                  </div>
                ))}
              </div>
              <div style={{ fontWeight: 700, marginBottom: '1rem' }}>
                New Total Stock: {Object.values(sizeStockDraft).reduce((a, b) => a + Number(b || 0), 0)} units
              </div>
              <div style={{ display: 'flex', gap: '0.65rem', justifyContent: 'flex-end' }}>
                <button type="button" className="btn btn-outline" onClick={onCloseRestock}>Cancel</button>
                <button type="submit" className="btn-admin-primary" disabled={savingStock}>
                  {savingStock ? 'Saving...' : 'Save Stock'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {orderDetail && (
        <div className="modal-overlay" onClick={onCloseOrderDetail}>
          <div className="modal-container" onClick={(e) => e.stopPropagation()} style={{ maxWidth: '680px' }}>
            <div className="modal-header">
              <h3>Order {orderDetail.orderId}</h3>
              <button className="modal-close-btn" onClick={onCloseOrderDetail}>&times;</button>
            </div>
            <div className="modal-body" style={{ maxHeight: '78vh', overflowY: 'auto' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.75rem', marginBottom: '1rem' }}>
                <div>
                  <div><strong>Customer:</strong> {orderDetail.customer} ({orderDetail.customerEmail})</div>
                  <div style={{ marginTop: '0.25rem' }}>
                    <span className={`status-badge-chip ${(orderDetail.fulfillmentStatus || 'Placed').toLowerCase()}`}>
                      {orderDetail.fulfillmentStatus}
                    </span>{' '}
                    <span style={{ fontSize: '0.84rem', color: '#475569' }}>
                      {orderDetail.paymentMethod} • {orderDetail.paymentStatus}
                    </span>
                  </div>
                  {orderDetail.shippingPinCode && (
                    <div style={{ fontSize: '0.84rem', color: '#475569', marginTop: '0.3rem' }}>
                      📍 {orderDetail.shippingName} — {orderDetail.shippingFullAddress}, {orderDetail.shippingArea}, {orderDetail.shippingDistrict}, {orderDetail.shippingState} - {orderDetail.shippingPinCode}
                    </div>
                  )}
                </div>
                <button type="button" className="btn-admin-primary" onClick={() => onDownloadInvoice(orderDetail.orderId)}>
                  📄 Download Invoice
                </button>
              </div>

              <table className="inventory-table" style={{ marginBottom: '1rem' }}>
                <thead><tr><th>Item</th><th>Size</th><th>Qty</th><th>Unit Price</th><th>Total</th></tr></thead>
                <tbody>
                  {(orderDetail.items || []).map((it, i) => (
                    <tr key={i}>
                      <td>{it.productName}</td>
                      <td>{it.size}</td>
                      <td>{it.quantity}</td>
                      <td>₹{Number(it.pricePerUnit).toFixed(2)}</td>
                      <td>₹{Number(it.totalPrice).toFixed(2)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>

              <form onSubmit={onSaveReturnRefund} style={{ background: '#f8fafc', padding: '1rem', borderRadius: '10px', border: '1px solid #e2e8f0' }}>
                <h4 style={{ margin: '0 0 0.65rem' }}>Return &amp; Refund Management</h4>
                <div className="sales-mini-grid">
                  <div>
                    <label className="form-label">Return Status</label>
                    <select className="form-control" value={returnDraft.returnStatus} onChange={(e) => setReturnDraft({ ...returnDraft, returnStatus: e.target.value })}>
                      {RETURN_STATUSES.map((rs) => <option key={rs} value={rs}>{rs}</option>)}
                    </select>
                  </div>
                  <div>
                    <label className="form-label">Refund Amount (₹)</label>
                    <input type="number" step="0.01" min="0" className="form-control" value={returnDraft.refundAmount} onChange={(e) => setReturnDraft({ ...returnDraft, refundAmount: e.target.value })} />
                  </div>
                </div>
                <div className="form-group" style={{ marginTop: '0.6rem' }}>
                  <label className="form-label">Return / Refund Note</label>
                  <input type="text" className="form-control" value={returnDraft.returnReason} onChange={(e) => setReturnDraft({ ...returnDraft, returnReason: e.target.value })} />
                </div>
                <button type="submit" className="btn-admin-primary">Update Return / Refund</button>
              </form>
            </div>
          </div>
        </div>
      )}

      {customerDetail && (
        <div className="modal-overlay" style={{ zIndex: 9999 }} onClick={onCloseCustomerDetail}>
          <div className="modal-container" onClick={(e) => e.stopPropagation()} style={{ maxWidth: '840px', width: '95%' }}>
            <div className="modal-header">
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
                <div className="admin-avatar-wrap" style={{ width: '40px', height: '40px' }}>
                  {(customerDetail.username || 'C').charAt(0).toUpperCase()}
                </div>
                <div>
                  <h3 style={{ margin: 0 }}>{customerDetail.username}</h3>
                  <small style={{ color: '#64748b' }}>
                    Customer ID #{customerDetail.userId} • {customerDetail.email}
                    {customerDetail.phone && customerDetail.phone !== '-' ? ` • 📞 ${customerDetail.phone}` : ''}
                  </small>
                </div>
              </div>
              <button className="modal-close-btn" onClick={onCloseCustomerDetail}>&times;</button>
            </div>

            <div className="modal-body" style={{ maxHeight: '78vh', overflowY: 'auto' }}>
              {/* Top Customer 360 KPI Strip */}
              <div className="admin-kpi-grid" style={{ marginBottom: '1rem' }}>
                <div className="admin-kpi-card">
                  <div className="kpi-label">Total Spent</div>
                  <div className="kpi-value" style={{ fontSize: '1.25rem', color: '#059669' }}>
                    ₹{Number(customerDetail.totalSpent || 0).toFixed(2)}
                  </div>
                </div>
                <div className="admin-kpi-card">
                  <div className="kpi-label">Orders &amp; Items</div>
                  <div className="kpi-value" style={{ fontSize: '1.25rem' }}>
                    {customerDetail.totalOrders ?? orders.length}{' '}
                    <small style={{ fontSize: '0.76rem', fontWeight: 600, color: '#64748b' }}>
                      ({customerDetail.totalItemsPurchased || 0} pcs)
                    </small>
                  </div>
                </div>
                <div className="admin-kpi-card">
                  <div className="kpi-label">Avg Order Value</div>
                  <div className="kpi-value" style={{ fontSize: '1.25rem' }}>
                    ₹{Number(customerDetail.averageOrderValue || 0).toFixed(2)}
                  </div>
                </div>
                <div className="admin-kpi-card">
                  <div className="kpi-label">Registered</div>
                  <div className="kpi-value" style={{ fontSize: '1rem' }}>
                    {customerDetail.createdAt ? new Date(customerDetail.createdAt).toLocaleDateString('en-IN') : '-'}
                  </div>
                </div>
              </div>

              {/* Section Switcher Tabs */}
              <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '1rem', borderBottom: '1px solid #e2e8f0', paddingBottom: '0.65rem' }}>
                <button
                  type="button"
                  className={customerSection === 'overview' ? 'btn-admin-primary' : 'btn btn-outline'}
                  style={{ padding: '0.4rem 0.85rem', fontSize: '0.82rem' }}
                  onClick={() => setCustomerSection('overview')}
                >
                  Profile &amp; Addresses ({addresses.length})
                </button>
                <button
                  type="button"
                  className={customerSection === 'orders' ? 'btn-admin-primary' : 'btn btn-outline'}
                  style={{ padding: '0.4rem 0.85rem', fontSize: '0.82rem' }}
                  onClick={() => setCustomerSection('orders')}
                >
                  Orders ({orders.length})
                </button>
                <button
                  type="button"
                  className={customerSection === 'bag' ? 'btn-admin-primary' : 'btn btn-outline'}
                  style={{ padding: '0.4rem 0.85rem', fontSize: '0.82rem' }}
                  onClick={() => setCustomerSection('bag')}
                >
                  Cart ({cartItems.length}) &amp; Wishlist ({wishlistItems.length})
                </button>
                <button
                  type="button"
                  className={customerSection === 'activity' ? 'btn-admin-primary' : 'btn btn-outline'}
                  style={{ padding: '0.4rem 0.85rem', fontSize: '0.82rem' }}
                  onClick={() => setCustomerSection('activity')}
                >
                  Reviews ({reviews.length}) • Chats ({chatMessages.length}) • Queries ({supportQueries.length})
                </button>
              </div>

              {/* TAB 1: Profile Summary & Saved Addresses */}
              {customerSection === 'overview' && (
                <div>
                  <div style={{ background: '#f8fafc', padding: '0.85rem 1rem', borderRadius: '10px', border: '1px solid #e2e8f0', marginBottom: '1rem', fontSize: '0.86rem', display: 'flex', flexDirection: 'column', gap: '0.3rem' }}>
                    <div><strong>Name / Username:</strong> {customerDetail.username} • <strong>Role:</strong> {customerDetail.role}</div>
                    <div><strong>Registered Email:</strong> {customerDetail.email} • <strong>Phone:</strong> {customerDetail.phone || '-'}</div>
                    <div>
                      <strong>Password Security:</strong>{' '}
                      <span className="status-badge-chip delivered">
                        {customerDetail.passwordProtected === false ? 'Not Set' : 'Encrypted (BCrypt Set)'}
                      </span>{' '}
                      • <strong>Last Order:</strong>{' '}
                      {customerDetail.lastOrderDate ? new Date(customerDetail.lastOrderDate).toLocaleString('en-IN') : 'No orders yet'}
                      <div style={{ fontSize: '0.75rem', color: '#64748b', marginTop: '0.2rem' }}>
                        Passwords are stored using one-way BCrypt encryption (existing plain passwords cannot be viewed). Admin can set a new password below anytime.
                      </div>
                    </div>

                    {onResetCustomerPassword && (
                      <div style={{ marginTop: '0.55rem', paddingTop: '0.6rem', borderTop: '1px solid #e2e8f0' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '0.5rem' }}>
                          <strong style={{ fontSize: '0.84rem', color: '#111827' }}>
                            🔑 Generate or Set Temp Password to Send to {customerDetail.username}
                          </strong>
                          <button
                            type="button"
                            className="btn-save-stock"
                            disabled={resettingPw}
                            onClick={async () => {
                              setResettingPw(true);
                              setResetPwMsg(null);
                              const res = await onResetCustomerPassword(customerDetail.userId, '', {
                                autoGenerate: true,
                                sendEmail: true,
                              });
                              setResettingPw(false);
                              if (res?.ok && res.data) {
                                setIssuedTempPw(res.data.temporaryPassword || '');
                                setResetPwDraft('');
                                setResetPwMsg({
                                  type: 'success',
                                  text: res.data.emailNote || 'Temporary password ready to send! User will be prompted to set a new password on login.',
                                });
                              } else {
                                setResetPwMsg({ type: 'error', text: res?.error || 'Could not generate password' });
                              }
                            }}
                          >
                            {resettingPw ? 'Generating...' : '🎲 Generate & Email Temp Password'}
                          </button>
                        </div>

                        <form
                          onSubmit={async (e) => {
                            e.preventDefault();
                            if (resetPwDraft.length < 6) {
                              setResetPwMsg({ type: 'error', text: 'Enter at least 6 characters' });
                              return;
                            }
                            setResettingPw(true);
                            setResetPwMsg(null);
                            const res = await onResetCustomerPassword(customerDetail.userId, resetPwDraft, {
                              autoGenerate: false,
                              sendEmail: true,
                            });
                            setResettingPw(false);
                            if (res?.ok && res.data) {
                              setIssuedTempPw(res.data.temporaryPassword || resetPwDraft);
                              setResetPwDraft('');
                              setResetPwMsg({
                                type: 'success',
                                text: res.data.emailNote || 'Password set & ready to send. Customer can log in and change it.',
                              });
                            } else {
                              setResetPwMsg({ type: 'error', text: res?.error || 'Could not set password' });
                            }
                          }}
                          style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap', alignItems: 'center' }}
                        >
                          <input
                            type={showResetPw ? 'text' : 'password'}
                            minLength={6}
                            className="form-control"
                            style={{ maxWidth: '220px', padding: '0.35rem 0.65rem', fontSize: '0.82rem' }}
                            placeholder="Or type custom temp password..."
                            value={resetPwDraft}
                            onChange={(e) => setResetPwDraft(e.target.value)}
                          />
                          <button
                            type="button"
                            className="btn btn-outline"
                            style={{ padding: '0.32rem 0.6rem', fontSize: '0.76rem' }}
                            onClick={() => setShowResetPw((prev) => !prev)}
                          >
                            {showResetPw ? 'Hide' : 'Show'}
                          </button>
                          <button type="submit" className="btn btn-outline" style={{ padding: '0.34rem 0.7rem', fontSize: '0.78rem', fontWeight: 700 }} disabled={resettingPw || resetPwDraft.length < 6}>
                            Set &amp; Email Password
                          </button>
                        </form>

                        {issuedTempPw && (
                          <div style={{ marginTop: '0.6rem', background: '#ecfdf5', border: '1px solid #a7f3d0', borderRadius: '8px', padding: '0.55rem 0.75rem', display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.5rem' }}>
                            <div style={{ fontSize: '0.82rem', color: '#065f46' }}>
                              <strong>Send to User ({customerDetail.username}):</strong>{' '}
                              <code style={{ background: '#ffffff', padding: '0.15rem 0.45rem', borderRadius: '4px', fontSize: '0.9rem', fontWeight: 800, color: '#111827', border: '1px solid #d1fae5' }}>
                                {issuedTempPw}
                              </code>
                            </div>
                            <button
                              type="button"
                              className="btn btn-outline"
                              style={{ padding: '0.24rem 0.6rem', fontSize: '0.75rem', background: '#ffffff' }}
                              onClick={() => {
                                navigator.clipboard?.writeText(issuedTempPw).catch(() => {});
                                setResetPwMsg({ type: 'success', text: `Copied "${issuedTempPw}" to clipboard! Send it to ${customerDetail.username}.` });
                              }}
                            >
                              📋 Copy Password
                            </button>
                          </div>
                        )}

                        {resetPwMsg && (
                          <div style={{ fontSize: '0.78rem', fontWeight: 600, marginTop: '0.4rem', color: resetPwMsg.type === 'error' ? '#dc2626' : '#059669' }}>
                            {resetPwMsg.text}
                          </div>
                        )}
                      </div>
                    )}
                  </div>

                  <h4 style={{ margin: '0 0 0.6rem' }}>Saved Delivery Addresses ({addresses.length})</h4>
                  {addresses.length === 0 ? (
                    <div className="admin-state-box" style={{ padding: '1rem' }}>Customer has no saved delivery addresses.</div>
                  ) : (
                    addresses.map((a) => (
                      <div key={a.id} style={{ background: '#ffffff', padding: '0.75rem 0.9rem', border: '1px solid #e2e8f0', borderRadius: '10px', marginBottom: '0.55rem', fontSize: '0.85rem' }}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.2rem' }}>
                          <strong>{a.label || 'Home'} — {a.fullName}</strong>
                          {a.isDefault && <span className="status-badge-chip delivered">Default</span>}
                        </div>
                        <div>{a.fullAddress}{a.area ? `, ${a.area}` : ''}</div>
                        <div>{a.district}, {a.state} - <b>{a.pinCode}</b> ({a.country || 'India'})</div>
                        {a.phone && <div style={{ color: '#64748b', marginTop: '0.15rem' }}>📞 {a.phone}</div>}
                      </div>
                    ))
                  )}
                </div>
              )}

              {/* TAB 2: Full Order History + Products + Shipping + Invoice */}
              {customerSection === 'orders' && (
                orders.length === 0 ? (
                  <div className="admin-state-box">No orders placed by this customer yet.</div>
                ) : (
                  orders.map((ord) => (
                    <div key={ord.orderId} style={{ border: '1px solid #e2e8f0', borderRadius: '12px', padding: '0.9rem', marginBottom: '0.85rem', background: '#ffffff' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.5rem', marginBottom: '0.55rem' }}>
                        <div>
                          <strong>{ord.orderId}</strong>{' '}
                          <span className={`status-badge-chip ${(ord.fulfillmentStatus || 'Placed').toLowerCase()}`}>
                            {ord.fulfillmentStatus}
                          </span>{' '}
                          <small style={{ color: '#64748b' }}>
                            {ord.createdAt ? new Date(ord.createdAt).toLocaleString('en-IN') : ''}
                          </small>
                        </div>
                        <div style={{ display: 'flex', alignItems: 'center', gap: '0.6rem' }}>
                          <strong>₹{Number(ord.totalAmount).toFixed(2)}</strong>
                          <button
                            type="button"
                            className="btn-save-stock"
                            onClick={() => onDownloadInvoice(ord.orderId)}
                          >
                            📄 Invoice
                          </button>
                        </div>
                      </div>

                      <div style={{ fontSize: '0.8rem', color: '#475569', marginBottom: '0.55rem' }}>
                        Payment: <b>{ord.paymentMethod}</b> ({ord.paymentStatus})
                        {ord.couponCode ? ` • Coupon: ${ord.couponCode} (-₹${ord.discountAmount})` : ''}
                        {ord.returnStatus && ord.returnStatus !== 'NONE' ? ` • Return: ${ord.returnStatus}` : ''}
                      </div>

                      {ord.shippingPinCode && (
                        <div style={{ fontSize: '0.8rem', background: '#f8fafc', padding: '0.45rem 0.65rem', borderRadius: '8px', marginBottom: '0.55rem', color: '#334155' }}>
                          📍 Ship To: <b>{ord.shippingName}</b>{ord.shippingPhone ? ` (${ord.shippingPhone})` : ''} — {ord.shippingFullAddress}
                          {ord.shippingArea ? `, ${ord.shippingArea}` : ''}, {ord.shippingDistrict}, {ord.shippingState} - <b>{ord.shippingPinCode}</b>
                        </div>
                      )}

                      <table className="inventory-table">
                        <thead><tr><th>Product</th><th>Size</th><th>Qty</th><th>Unit Price</th><th>Line Total</th></tr></thead>
                        <tbody>
                          {(ord.items || []).map((it, idx) => (
                            <tr key={idx}>
                              <td>{it.productName}</td>
                              <td>{it.size}</td>
                              <td>{it.quantity}</td>
                              <td>₹{Number(it.pricePerUnit).toFixed(2)}</td>
                              <td><strong>₹{Number(it.totalPrice).toFixed(2)}</strong></td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  ))
                )
              )}

              {/* TAB 3: Current Cart Bag & Saved Wishlist */}
              {customerSection === 'bag' && (
                <div>
                  <h4 style={{ margin: '0 0 0.5rem' }}>
                    Active Shopping Cart ({cartItems.length} items • Subtotal ₹{Number(customerDetail.cartSubtotal || 0).toFixed(2)})
                  </h4>
                  {cartItems.length === 0 ? (
                    <div className="admin-state-box" style={{ padding: '0.9rem', marginBottom: '1rem' }}>Shopping bag is currently empty.</div>
                  ) : (
                    <div className="admin-table-wrap" style={{ marginBottom: '1.2rem' }}>
                      <table className="inventory-table">
                        <thead><tr><th>Product</th><th>Category</th><th>Size</th><th>Qty</th><th>Unit Price</th><th>Total</th></tr></thead>
                        <tbody>
                          {cartItems.map((ci, idx) => (
                            <tr key={idx}>
                              <td><strong>{ci.productName}</strong></td>
                              <td>{ci.categoryName}</td>
                              <td>{ci.size}</td>
                              <td>{ci.quantity}</td>
                              <td>₹{Number(ci.unitPrice).toFixed(2)}</td>
                              <td><strong>₹{Number(ci.lineTotal).toFixed(2)}</strong></td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}

                  <h4 style={{ margin: '0 0 0.5rem' }}>Saved Wishlist ({wishlistItems.length} items)</h4>
                  {wishlistItems.length === 0 ? (
                    <div className="admin-state-box" style={{ padding: '0.9rem' }}>No saved wishlist items.</div>
                  ) : (
                    <div className="admin-table-wrap">
                      <table className="inventory-table">
                        <thead><tr><th>Product</th><th>Category</th><th>Current Price</th></tr></thead>
                        <tbody>
                          {wishlistItems.map((wi, idx) => (
                            <tr key={idx}>
                              <td><strong>{wi.productName}</strong></td>
                              <td>{wi.categoryName}</td>
                              <td>₹{Number(wi.price).toFixed(2)}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              )}

              {/* TAB 4: Product Reviews & Chatbot History */}
              {customerSection === 'activity' && (
                <div>
                  <h4 style={{ margin: '0 0 0.5rem' }}>Product Reviews Written ({reviews.length})</h4>
                  {reviews.length === 0 ? (
                    <div className="admin-state-box" style={{ padding: '0.9rem', marginBottom: '1rem' }}>No reviews submitted by this customer.</div>
                  ) : (
                    <div className="admin-table-wrap" style={{ marginBottom: '1.2rem' }}>
                      <table className="inventory-table">
                        <thead><tr><th>Product</th><th>Rating &amp; Review</th><th>Status</th></tr></thead>
                        <tbody>
                          {reviews.map((r) => (
                            <tr key={r.id}>
                              <td><strong>{r.productName}</strong></td>
                              <td>
                                <b>{'★'.repeat(r.rating)}</b> — {r.title}
                                <div style={{ fontSize: '0.78rem', color: '#475569' }}>{r.comment}</div>
                              </td>
                              <td>{r.hiddenByAdmin ? 'Hidden' : 'Visible'}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}

                  <h4 style={{ margin: '0 0 0.5rem' }}>Support Queries &amp; Complaints ({supportQueries.length})</h4>
                  {supportQueries.length === 0 ? (
                    <div className="admin-state-box" style={{ padding: '0.9rem', marginBottom: '1.2rem' }}>No support queries sent by this customer yet.</div>
                  ) : (
                    <div className="admin-table-wrap" style={{ marginBottom: '1.2rem' }}>
                      <table className="inventory-table">
                        <thead><tr><th>Category &amp; Subject</th><th>Message</th><th>Admin Reply</th></tr></thead>
                        <tbody>
                          {supportQueries.map((sq) => (
                            <tr key={sq.id}>
                              <td>
                                <strong>{sq.subject}</strong>
                                <div style={{ fontSize: '0.74rem', color: '#64748b' }}>
                                  {sq.category}{sq.orderId ? ` • #${sq.orderId}` : ''} ({sq.status})
                                </div>
                              </td>
                              <td style={{ fontSize: '0.8rem' }}>{sq.question}</td>
                              <td style={{ fontSize: '0.8rem', color: sq.adminReply ? '#065f46' : '#9ca3af' }}>
                                {sq.adminReply || 'Pending reply'}
                              </td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}

                  <h4 style={{ margin: '0 0 0.5rem' }}>Chatbot History ({chatMessages.length})</h4>
                  {chatMessages.length === 0 ? (
                    <div className="admin-state-box" style={{ padding: '0.9rem' }}>No chatbot messages linked to this customer yet.</div>
                  ) : (
                    <div className="admin-table-wrap">
                      <table className="inventory-table">
                        <thead><tr><th>Customer Asked</th><th>Intent</th><th>Bot Reply</th></tr></thead>
                        <tbody>
                          {chatMessages.map((m) => (
                            <tr key={m.id}>
                              <td><strong>{m.userMessage}</strong></td>
                              <td><code>{m.detectedIntent}</code></td>
                              <td style={{ fontSize: '0.8rem', color: '#475569' }}>{m.botReply}</td>
                            </tr>
                          ))}
                        </tbody>
                      </table>
                    </div>
                  )}
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </>
  );
}
