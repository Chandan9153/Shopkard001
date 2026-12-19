import React, { useEffect, useState } from 'react';
import { useCart } from '../context/CartContext';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../services/api';
import RazorpayModal from '../components/RazorpayModal';
import AddressFormFields, { EMPTY_ADDRESS_FORM } from '../components/AddressFormFields';
import { downloadPaymentSlipPdf } from './OrdersPage';

export default function CartPage({ navigateTo }) {
  const { currentUser } = useAuth();
  const { cart, loading, fetchCart, updateQuantity, removeItem, refreshCartCount } = useCart();
  const [checkingOut, setCheckingOut] = useState(false);
  const [razorpayData, setRazorpayData] = useState(null);
  const [isSimModalOpen, setIsSimModalOpen] = useState(false);
  const [confirmedOrder, setConfirmedOrder] = useState(null);
  const [resendingSlip, setResendingSlip] = useState(false);
  const [notification, setNotification] = useState(null);

  // Payment method: 'RAZORPAY' | 'COD'
  const [paymentMethod, setPaymentMethod] = useState('RAZORPAY');

  // Coupon state
  const [availableCoupons, setAvailableCoupons] = useState([]);
  const [couponInput, setCouponInput] = useState('');
  const [appliedCoupon, setAppliedCoupon] = useState(null);
  const [couponFeedback, setCouponFeedback] = useState(null);
  const [applyingCoupon, setApplyingCoupon] = useState(false);

  // Order-time Delivery Address & Mandatory Mobile state
  const [savedAddresses, setSavedAddresses] = useState([]);
  const [selectedAddressId, setSelectedAddressId] = useState(null);
  const [useNewAddressForm, setUseNewAddressForm] = useState(true);
  const [saveNewAddress, setSaveNewAddress] = useState(true);
  const [checkoutAddress, setCheckoutAddress] = useState({ ...EMPTY_ADDRESS_FORM });
  const [orderPhone, setOrderPhone] = useState('');

  const normalizePhone10 = (raw) => {
    let digits = String(raw || '').replace(/\D/g, '');
    if (digits.length === 12 && digits.startsWith('91')) digits = digits.slice(2);
    else if (digits.length === 11 && digits.startsWith('0')) digits = digits.slice(1);
    return /^\d{10}$/.test(digits) ? digits : '';
  };

  // Optional receipt email (OTP verification removed so orders place directly)
  const [checkoutEmail, setCheckoutEmail] = useState('');

  const notify = (msg, type = 'info') => {
    setNotification({ msg, type });
    setTimeout(() => setNotification(null), 3800);
  };

  useEffect(() => {
    if (!currentUser) {
      navigateTo('login');
      return;
    }
    const defaultEmail = currentUser.email || '';
    const defaultPhone = normalizePhone10(currentUser.phone || '');
    setCheckoutEmail(defaultEmail);
    if (defaultPhone) {
      setOrderPhone((prev) => prev || defaultPhone);
    }
    setCheckoutAddress((prev) => ({
      ...prev,
      fullName: prev.fullName || currentUser.username || '',
      phone: prev.phone || defaultPhone,
    }));
    fetchCart();

    apiRequest('/api/addresses').then((res) => {
      if (res.ok && Array.isArray(res.data) && res.data.length > 0) {
        setSavedAddresses(res.data);
        const def = res.data.find((a) => a.default || a.isDefault) || res.data[0];
        setSelectedAddressId(def.id);
        setUseNewAddressForm(false);
      } else {
        setSavedAddresses([]);
        setSelectedAddressId(null);
        setUseNewAddressForm(true);
      }
    });

    apiRequest('/api/coupons').then((res) => {
      if (res.ok && Array.isArray(res.data)) {
        setAvailableCoupons(res.data);
      }
    });
  }, [currentUser, fetchCart, navigateTo]);

  // Auto-apply preferred coupon selected from PDP WOW! Deal once cart items load
  useEffect(() => {
    if (!currentUser || !cart?.items?.length || appliedCoupon) return;
    let preferred = '';
    try {
      preferred = localStorage.getItem('shopkart_preferred_coupon') || '';
    } catch {}
    if (!preferred) return;
    try {
      localStorage.removeItem('shopkart_preferred_coupon');
    } catch {}
    handleApplyCoupon(preferred);
  }, [currentUser, cart?.items?.length]);

  // Re-validate applied coupon whenever cart subtotal changes
  useEffect(() => {
    if (!appliedCoupon || !cart?.items?.length) return;
    apiRequest('/api/coupons/apply', {
      method: 'POST',
      body: JSON.stringify({ code: appliedCoupon.code }),
    }).then((res) => {
      if (res.ok && res.data) {
        setAppliedCoupon(res.data);
      } else {
        setAppliedCoupon(null);
        setCouponFeedback({ type: 'error', text: res.error || 'Coupon removed as cart changed' });
      }
    });
  }, [cart?.subtotal]);

  const handleApplyCoupon = async (overrideCode) => {
    const codeToApply = (overrideCode ?? couponInput).trim().toUpperCase();
    if (!codeToApply) {
      setCouponFeedback({ type: 'error', text: 'Please enter a coupon code' });
      return;
    }
    setApplyingCoupon(true);
    setCouponFeedback(null);

    const res = await apiRequest('/api/coupons/apply', {
      method: 'POST',
      body: JSON.stringify({ code: codeToApply }),
    });

    setApplyingCoupon(false);
    if (res.ok && res.data) {
      setAppliedCoupon(res.data);
      setCouponInput(res.data.code);
      setCouponFeedback({ type: 'success', text: res.data.message });
    } else {
      setAppliedCoupon(null);
      setCouponFeedback({ type: 'error', text: res.error || 'Invalid coupon code' });
    }
  };

  const handleRemoveCoupon = () => {
    setAppliedCoupon(null);
    setCouponInput('');
    setCouponFeedback(null);
  };

  const discountAmount = appliedCoupon ? Number(appliedCoupon.discountAmount || 0) : 0;
  const finalPayableTotal = cart
    ? Math.max(1, Number(cart.total || 0) - discountAmount)
    : 0;

  // Checkout Handler (supports both Online Razorpay & Cash on Delivery, gated by OTP, Address & Mobile Number)
  const handleCheckout = async () => {
    const usingSaved = !useNewAddressForm && selectedAddressId;
    const selectedAddr = usingSaved ? savedAddresses.find((a) => a.id === selectedAddressId) : null;
    const effectivePhone = usingSaved
      ? normalizePhone10(selectedAddr?.phone) || normalizePhone10(orderPhone)
      : normalizePhone10(checkoutAddress.phone);

    if (!usingSaved) {
      if (!/^\d{6}$/.test((checkoutAddress.pinCode || '').trim())) {
        notify('Please enter a valid 6-digit PIN code for delivery', 'error');
        return;
      }
      if (!checkoutAddress.district?.trim() || !checkoutAddress.state?.trim()) {
        notify('Please fill District/City and State for delivery', 'error');
        return;
      }
      if (!checkoutAddress.fullAddress?.trim()) {
        notify('Please enter your Full Address for delivery', 'error');
        return;
      }
    }

    if (!effectivePhone) {
      notify('Please enter a valid 10-digit mobile number to place your order', 'error');
      return;
    }

    setCheckingOut(true);
    const checkoutPayload = {
      email: checkoutEmail.trim(),
      phone: effectivePhone,
      ...(appliedCoupon ? { couponCode: appliedCoupon.code } : {}),
      ...(usingSaved
        ? { addressId: selectedAddressId }
        : {
            saveAddress: saveNewAddress,
            address: {
              ...checkoutAddress,
              phone: effectivePhone,
              fullName: checkoutAddress.fullName?.trim() || currentUser?.username || 'Customer',
              country: checkoutAddress.country?.trim() || 'India',
            },
          }),
    };

    if (paymentMethod === 'COD') {
      const res = await apiRequest('/api/payment/cod', {
        method: 'POST',
        body: JSON.stringify(checkoutPayload),
      });
      setCheckingOut(false);

      if (res.ok && res.data) {
        await refreshCartCount();
        setConfirmedOrder({
          orderId: res.data.orderId,
          paymentMethod: 'Cash on Delivery (COD)',
          paymentStatus: res.data.paymentStatus || 'COD - Pay at Delivery',
          totalAmount: res.data.totalAmount,
          couponCode: res.data.couponCode,
          discountAmount: res.data.discountAmount,
          customerEmail: res.data.customerEmail || checkoutEmail,
          estimatedDeliveryDate: res.data.estimatedDeliveryDate,
          slipEmailStatus: res.data.slipEmailStatus || 'PENDING',
          slipEmailError: res.data.slipEmailError || null,
          shippingPinCode: res.data.shippingPinCode,
          shippingArea: res.data.shippingArea,
          shippingDistrict: res.data.shippingDistrict,
          shippingState: res.data.shippingState,
          shippingFullAddress: res.data.shippingFullAddress,
          shippingName: res.data.shippingName,
          shippingPhone: res.data.shippingPhone,
        });
        notify(`Order placed via Cash on Delivery! Order ID: ${res.data.orderId}`, 'success');
      } else {
        notify(res.error || 'Failed to place COD order', 'error');
      }
      return;
    }

    // Online Razorpay Flow
    const res = await apiRequest('/api/payment/create', {
      method: 'POST',
      body: JSON.stringify(checkoutPayload),
    });

    if (!res.ok) {
      notify(res.error || 'Failed to initiate checkout', 'error');
      setCheckingOut(false);
      return;
    }

    const paymentInfo = res.data;
    setRazorpayData(paymentInfo);

    if (!paymentInfo.simulationMode && typeof window.Razorpay !== 'undefined') {
      const options = {
        key: paymentInfo.keyId,
        amount: paymentInfo.amount,
        currency: paymentInfo.currency,
        name: paymentInfo.storeName || 'ShopKart',
        description: appliedCoupon ? `Order Payment (Coupon: ${appliedCoupon.code})` : 'Order Payment',
        order_id: paymentInfo.razorpayOrderId,
        handler: async function (response) {
          await verifyPaymentAndComplete({
            razorpay_order_id: response.razorpay_order_id,
            razorpay_payment_id: response.razorpay_payment_id,
            razorpay_signature: response.razorpay_signature,
          });
        },
        prefill: {
          name: currentUser.username,
          email: checkoutEmail.trim() || currentUser.email || 'customer@shopkart.com',
          contact: effectivePhone,
        },
        theme: { color: '#111827' },
        modal: {
          ondismiss: function () {
            notify('Payment cancelled', 'info');
            setCheckingOut(false);
          },
        },
      };

      try {
        const rzp = new window.Razorpay(options);
        rzp.on('payment.failed', function (resp) {
          notify('Payment failed: ' + resp.error.description, 'error');
          setCheckingOut(false);
        });
        rzp.open();
      } catch (err) {
        setIsSimModalOpen(true);
      }
    } else {
      setIsSimModalOpen(true);
    }
  };

  const verifyPaymentAndComplete = async (payload) => {
    const res = await apiRequest('/api/payment/verify', {
      method: 'POST',
      body: JSON.stringify(payload),
    });

    if (res.ok) {
      await refreshCartCount();
      setCheckingOut(false);
      setConfirmedOrder({
        orderId: res.data?.orderId || razorpayData?.razorpayOrderId || 'Confirmed',
        paymentMethod: 'Online Payment (Razorpay)',
        paymentStatus: res.data?.paymentStatus || 'Paid',
        totalAmount: res.data?.totalAmount ?? finalPayableTotal,
        couponCode: res.data?.couponCode || appliedCoupon?.code,
        discountAmount: res.data?.discountAmount ?? discountAmount,
        customerEmail: res.data?.customerEmail || checkoutEmail,
        estimatedDeliveryDate: res.data?.estimatedDeliveryDate,
        slipEmailStatus: res.data?.slipEmailStatus || 'PENDING',
        slipEmailError: res.data?.slipEmailError || null,
        shippingPinCode: res.data?.shippingPinCode,
        shippingArea: res.data?.shippingArea,
        shippingDistrict: res.data?.shippingDistrict,
        shippingState: res.data?.shippingState,
        shippingFullAddress: res.data?.shippingFullAddress,
        shippingName: res.data?.shippingName,
        shippingPhone: res.data?.shippingPhone,
      });
      notify(`Payment successful! Order ID: ${res.data?.orderId || ''}`, 'success');
    } else {
      notify(res.error || 'Payment signature verification failed', 'error');
      setCheckingOut(false);
    }
  };

  const handleResendSlipOnSuccess = async () => {
    if (!confirmedOrder?.orderId) return;
    setResendingSlip(true);
    const res = await apiRequest(`/api/orders/${encodeURIComponent(confirmedOrder.orderId)}/resend-slip`, {
      method: 'POST',
    });
    setResendingSlip(false);
    if (res.ok && res.data) {
      setConfirmedOrder((prev) => ({
        ...prev,
        slipEmailStatus: res.data.slipEmailStatus || 'SENT',
        slipEmailError: null,
      }));
      notify(res.data.message || 'Payment slip emailed!', 'success');
    } else {
      setConfirmedOrder((prev) => ({
        ...prev,
        slipEmailStatus: 'FAILED',
        slipEmailError: res.error || 'Email send failed',
      }));
      notify(res.error || 'Could not send slip email', 'error');
    }
  };

  if (confirmedOrder) {
    const isCod = confirmedOrder.paymentMethod?.includes('COD');
    const slipFailed = confirmedOrder.slipEmailStatus === 'FAILED';
    const estDateDisplay = confirmedOrder.estimatedDeliveryDate
      ? new Date(confirmedOrder.estimatedDeliveryDate).toLocaleDateString('en-IN', {
          day: 'numeric',
          month: 'short',
          year: 'numeric',
        })
      : '4-5 business days';

    return (
      <div className="empty-state" style={{ borderStyle: 'solid', borderColor: '#a7f3d0', background: '#ecfdf5' }}>
        <div className="empty-icon">✅</div>
        <h3 style={{ color: '#065f46' }}>Order Placed Successfully!</h3>
        <p style={{ color: '#047857', marginBottom: '0.75rem' }}>
          {isCod
            ? 'Your Cash on Delivery order is confirmed. Pay when your parcel arrives.'
            : 'Your payment has been verified and your order is confirmed.'}
        </p>
        <div style={{ display: 'inline-flex', flexDirection: 'column', gap: '0.4rem', background: '#ffffff', border: '1px solid #6ee7b7', padding: '1rem 1.5rem', borderRadius: '10px', marginBottom: '1.25rem', textAlign: 'left' }}>
          <div style={{ fontWeight: 800, fontFamily: 'monospace', fontSize: '1.08rem', color: '#065f46' }}>
            Order ID: {confirmedOrder.orderId}
          </div>
          <div style={{ fontSize: '0.86rem', color: '#374151' }}>
            Payment Method: <b>{confirmedOrder.paymentMethod}</b> • Status:{' '}
            <b style={{ color: isCod ? '#b45309' : '#059669' }}>{confirmedOrder.paymentStatus}</b>
          </div>
          <div style={{ fontSize: '0.86rem', color: '#374151' }}>
            Total: <b>₹{Number(confirmedOrder.totalAmount).toFixed(2)}</b> • Est. Delivery: <b>{estDateDisplay}</b>
          </div>
          {confirmedOrder.shippingPinCode && (
            <div style={{ fontSize: '0.82rem', color: '#374151' }}>
              📍 Deliver to: <b>{confirmedOrder.shippingName}</b>
              {confirmedOrder.shippingPhone ? ` (📱 ${confirmedOrder.shippingPhone})` : ''} — {confirmedOrder.shippingFullAddress}
              {confirmedOrder.shippingArea ? `, ${confirmedOrder.shippingArea}` : ''}, {confirmedOrder.shippingDistrict}, {confirmedOrder.shippingState} - <b>{confirmedOrder.shippingPinCode}</b>
            </div>
          )}
          {confirmedOrder.couponCode && Number(confirmedOrder.discountAmount) > 0 && (
            <div style={{ fontSize: '0.82rem', color: '#059669', fontWeight: 600 }}>
              🏷️ Coupon {confirmedOrder.couponCode} saved ₹{Number(confirmedOrder.discountAmount).toFixed(2)}
            </div>
          )}
          <div style={{ fontSize: '0.82rem', marginTop: '0.2rem', color: slipFailed ? '#b45309' : '#065f46', fontWeight: 600 }}>
            {confirmedOrder.slipEmailStatus === 'SENT'
              ? `✉️ Payment slip PDF emailed to ${confirmedOrder.customerEmail}`
              : `⚠️ Slip email failed (${confirmedOrder.slipEmailError || 'email not configured'}). You can download it below or retry.`}
          </div>
        </div>

        <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'center', flexWrap: 'wrap' }}>
          <button
            className="btn btn-accent"
            onClick={() => downloadPaymentSlipPdf(confirmedOrder.orderId).catch((err) => notify(err.message, 'error'))}
          >
            📄 Download Slip (PDF)
          </button>
          {slipFailed && (
            <button
              className="btn btn-secondary"
              disabled={resendingSlip}
              onClick={handleResendSlipOnSuccess}
            >
              {resendingSlip ? 'Sending...' : '🔄 Resend Slip'}
            </button>
          )}
          <button className="btn btn-primary" onClick={() => navigateTo('orders')}>
            View My Orders
          </button>
          <button className="btn btn-outline" onClick={() => navigateTo('home')}>
            Continue Shopping
          </button>
        </div>
      </div>
    );
  }

  if (loading || !cart) {
    return <div style={{ textAlign: 'center', padding: '4rem' }}>Loading shopping bag...</div>;
  }

  if (!cart.items || cart.items.length === 0) {
    return (
      <div className="empty-state">
        <div className="empty-icon">🛍️</div>
        <h3>Your shopping bag is empty</h3>
        <p>Looks like you haven't added any clothing pieces to your bag yet.</p>
        <button className="btn btn-accent" onClick={() => navigateTo('home')}>
          Continue Shopping
        </button>
      </div>
    );
  }

  return (
    <div>
      {notification && (
        <div className="toast-container">
          <div className={`toast toast-${notification.type}`}>{notification.msg}</div>
        </div>
      )}

      <h2 style={{ fontFamily: 'Playfair Display, serif', fontSize: '2rem', margin: '2rem 0 1rem' }}>
        Shopping Bag ({cart.totalProducts} items)
      </h2>

      <div className="cart-layout">
        {/* Left Column: Cart Line Items + Checkout Delivery Address */}
        <div className="cart-left-col">
          <div className="cart-items-panel">
            {cart.items.map((item) => (
              <div key={`${item.productId}-${item.size || 'M'}`} className="cart-item-row">
                <img src={item.firstImageUrl} alt={item.name} className="cart-item-img" />
                <div className="cart-item-details">
                  <div className="cart-item-name">{item.name}</div>
                  <div className="cart-item-price">
                    Size: <b>{item.size || 'M'}</b> • Unit Price: ₹{Number(item.unitPrice).toFixed(2)}
                  </div>
                  <div className="quantity-controls">
                    <button
                      className="qty-btn"
                      onClick={() => updateQuantity(item.productId, item.quantity - 1, item.size)}
                    >
                      -
                    </button>
                    <span className="qty-display">{item.quantity}</span>
                    <button
                      className="qty-btn"
                      onClick={() => updateQuantity(item.productId, item.quantity + 1, item.size)}
                    >
                      +
                    </button>
                  </div>
                </div>
                <div className="cart-item-total">₹{Number(item.itemTotal).toFixed(2)}</div>
                <button
                  className="delete-btn"
                  onClick={() => removeItem(item.productId, item.size)}
                  title="Remove item"
                >
                  🗑️
                </button>
              </div>
            ))}
          </div>

          {/* Checkout Delivery Address Card (PIN-Code Auto-Fill) */}
          <div className="checkout-address-card">
            <div className="checkout-address-header">
              <div>
                <h3 style={{ margin: 0, fontSize: '1.15rem' }}>📍 Delivery Address</h3>
                <p style={{ margin: '0.2rem 0 0', fontSize: '0.82rem', color: '#6b7280' }}>
                  Enter a 6-digit PIN code to auto-fill area, district & state.
                </p>
              </div>
              {savedAddresses.length > 0 && (
                <button
                  type="button"
                  className="btn btn-outline"
                  style={{ padding: '0.38rem 0.78rem', fontSize: '0.8rem' }}
                  onClick={() => setUseNewAddressForm((prev) => !prev)}
                >
                  {useNewAddressForm ? 'Use Saved Address' : '+ Add New Address'}
                </button>
              )}
            </div>

            {savedAddresses.length > 0 && !useNewAddressForm ? (
              <div>
                <div className="saved-address-selector-list">
                  {savedAddresses.map((addr) => {
                    const isSelected = selectedAddressId === addr.id;
                    return (
                      <label
                        key={addr.id}
                        className={`saved-address-option ${isSelected ? 'selected' : ''}`}
                      >
                        <input
                          type="radio"
                          name="checkoutSavedAddress"
                          checked={isSelected}
                          onChange={() => setSelectedAddressId(addr.id)}
                        />
                        <div style={{ flex: 1 }}>
                          <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                            <strong>{addr.fullName}</strong>
                            <span className="address-label-badge">{addr.label || 'Home'}</span>
                            {(addr.default || addr.isDefault) && (
                              <span className="address-default-badge">Default</span>
                            )}
                            {addr.phone ? (
                              <span style={{ fontSize: '0.8rem', color: '#374151', fontWeight: 600 }}>📱 {addr.phone}</span>
                            ) : (
                              <span style={{ fontSize: '0.75rem', color: '#dc2626', fontWeight: 600 }}>Mobile number missing</span>
                            )}
                          </div>
                          <div style={{ fontSize: '0.86rem', color: '#374151', marginTop: '0.25rem' }}>
                            {addr.fullAddress}
                            {addr.area ? `, ${addr.area}` : ''}, {addr.district}, {addr.state} - <b>{addr.pinCode}</b> ({addr.country || 'India'})
                          </div>
                        </div>
                      </label>
                    );
                  })}
                </div>

                {(() => {
                  const sel = savedAddresses.find((a) => a.id === selectedAddressId);
                  if (!sel || normalizePhone10(sel.phone)) return null;
                  return (
                    <div className="form-group" style={{ marginTop: '0.75rem', marginBottom: 0 }}>
                      <label className="form-label">📱 Mobile Number * (Required to place order)</label>
                      <input
                        type="tel"
                        inputMode="numeric"
                        maxLength={10}
                        className="form-control"
                        placeholder="Enter 10-digit mobile number"
                        value={orderPhone}
                        onChange={(e) => setOrderPhone(e.target.value.replace(/\D/g, '').slice(0, 10))}
                        required
                      />
                    </div>
                  );
                })()}
              </div>
            ) : (
              <div>
                <AddressFormFields
                  value={checkoutAddress}
                  onChange={setCheckoutAddress}
                  showLabelAndDefault={false}
                  compact={true}
                />
                <label className="address-checkbox-row" style={{ marginTop: '0.45rem' }}>
                  <input
                    type="checkbox"
                    checked={saveNewAddress}
                    onChange={(e) => setSaveNewAddress(e.target.checked)}
                  />
                  <span>Save this address to my account for future orders</span>
                </label>
              </div>
            )}
          </div>
        </div>

        {/* Order Summary, Coupon, Email OTP & Payment Method Card */}
        <div className="order-summary-card">
          <h3 className="summary-title">Order Summary</h3>

          {/* Coupon Code Box */}
          <div className="coupon-box">
            <label className="form-label" style={{ fontSize: '0.82rem', marginBottom: '0.4rem' }}>
              🏷️ Have a Coupon Code?
            </label>
            <div className="coupon-input-row">
              <input
                type="text"
                className="form-control"
                placeholder="e.g. SHOP10"
                value={couponInput}
                disabled={!!appliedCoupon || applyingCoupon}
                onChange={(e) => setCouponInput(e.target.value.toUpperCase())}
                style={{ fontSize: '0.88rem', padding: '0.5rem 0.75rem' }}
              />
              {appliedCoupon ? (
                <button
                  type="button"
                  className="btn btn-outline"
                  style={{ padding: '0.5rem 0.85rem', fontSize: '0.82rem', color: '#dc2626', borderColor: '#fca5a5' }}
                  onClick={handleRemoveCoupon}
                >
                  Remove
                </button>
              ) : (
                <button
                  type="button"
                  className="btn btn-primary"
                  style={{ padding: '0.5rem 0.9rem', fontSize: '0.82rem' }}
                  disabled={applyingCoupon}
                  onClick={() => handleApplyCoupon()}
                >
                  {applyingCoupon ? '...' : 'Apply'}
                </button>
              )}
            </div>

            {couponFeedback && (
              <div className={`coupon-feedback ${couponFeedback.type}`}>
                {couponFeedback.text}
              </div>
            )}

            {availableCoupons.length > 0 && !appliedCoupon && (
              <div className="coupon-offers-list">
                <span className="coupon-offers-heading">Available Offers (click to apply):</span>
                <div className="coupon-chips-wrap">
                  {availableCoupons.map((c) => (
                    <button
                      key={c.id}
                      type="button"
                      className="coupon-chip-btn"
                      onClick={() => handleApplyCoupon(c.code)}
                      title={c.description}
                    >
                      <b>{c.code}</b> — {c.description}
                    </button>
                  ))}
                </div>
              </div>
            )}
          </div>

          <div className="summary-row">
            <span>Subtotal ({cart.totalProducts} items)</span>
            <strong>₹{Number(cart.subtotal).toFixed(2)}</strong>
          </div>
          <div className="summary-row">
            <span>Delivery Charge</span>
            <span>
              {Number(cart.shipping) === 0 ? (
                <span style={{ color: '#059669', fontWeight: 700 }}>FREE</span>
              ) : (
                `₹${Number(cart.shipping).toFixed(2)}`
              )}
            </span>
          </div>
          {Number(cart.shipping) > 0 && (
            <small style={{ color: '#6b7280', display: 'block', marginBottom: '0.5rem' }}>
              Add ₹{Math.max(0, 999 - cart.subtotal).toFixed(2)} more for FREE shipping
            </small>
          )}
          {appliedCoupon && discountAmount > 0 && (
            <div className="summary-row" style={{ color: '#059669', fontWeight: 600 }}>
              <span>Coupon ({appliedCoupon.code})</span>
              <span>- ₹{discountAmount.toFixed(2)}</span>
            </div>
          )}
          <div className="summary-row total-row">
            <span>Grand Total</span>
            <span>₹{finalPayableTotal.toFixed(2)}</span>
          </div>

          {/* Receipt Email (Optional — no OTP verification needed) */}
          <div className="otp-verification-card">
            <div className="otp-card-title-row">
              <strong>📧 Email for Order Slip (Optional)</strong>
            </div>
            <input
              type="email"
              className="form-control otp-email-input"
              value={checkoutEmail}
              onChange={(e) => setCheckoutEmail(e.target.value)}
              placeholder="Enter email for PDF payment slip"
            />
          </div>

          {/* Payment Method Selector */}
          <div className="payment-method-selector">
            <div className="form-label" style={{ fontSize: '0.82rem', marginBottom: '0.5rem' }}>
              Select Payment Method
            </div>
            <label className={`pay-method-option ${paymentMethod === 'RAZORPAY' ? 'selected' : ''}`}>
              <input
                type="radio"
                name="paymentMethod"
                value="RAZORPAY"
                checked={paymentMethod === 'RAZORPAY'}
                onChange={() => setPaymentMethod('RAZORPAY')}
              />
              <div>
                <strong>💳 Online Payment (Razorpay)</strong>
                <small>UPI, Card, Net Banking (Test Mode)</small>
              </div>
            </label>
            <label className={`pay-method-option ${paymentMethod === 'COD' ? 'selected' : ''}`}>
              <input
                type="radio"
                name="paymentMethod"
                value="COD"
                checked={paymentMethod === 'COD'}
                onChange={() => setPaymentMethod('COD')}
              />
              <div>
                <strong>💵 Cash on Delivery (COD)</strong>
                <small>Pay in cash or UPI when your order arrives</small>
              </div>
            </label>
          </div>

          <button
            className="btn btn-accent btn-block"
            style={{ marginTop: '1.1rem' }}
            disabled={checkingOut}
            onClick={handleCheckout}
          >
            {checkingOut
              ? 'Processing Order...'
              : paymentMethod === 'COD'
              ? `Place Order (COD) • ₹${finalPayableTotal.toFixed(2)}`
              : `Place Order & Pay ₹${finalPayableTotal.toFixed(2)}`}
          </button>

          <div style={{ textAlign: 'center', marginTop: '1rem' }}>
            <a
              href="#continue"
              onClick={(e) => { e.preventDefault(); navigateTo('home'); }}
              style={{ fontSize: '0.85rem', color: '#6b7280', textDecoration: 'none' }}
            >
              ← Continue Shopping
            </a>
          </div>
        </div>
      </div>

      {/* Fallback Simulator Modal */}
      <RazorpayModal
        isOpen={isSimModalOpen}
        paymentData={razorpayData}
        onConfirm={async (payload) => {
          setIsSimModalOpen(false);
          await verifyPaymentAndComplete(payload);
        }}
        onCancel={() => {
          setIsSimModalOpen(false);
          setCheckingOut(false);
          notify('Payment cancelled', 'info');
        }}
      />
    </div>
  );
}
