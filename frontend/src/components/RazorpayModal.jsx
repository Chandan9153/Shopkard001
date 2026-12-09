import React, { useState } from 'react';

export default function RazorpayModal({ isOpen, paymentData, onConfirm, onCancel }) {
  const [selectedMethod, setSelectedMethod] = useState('upi');

  if (!isOpen || !paymentData) return null;

  return (
    <div className="modal-overlay">
      <div className="razorpay-box">
        <div className="rzp-header">
          <div className="rzp-title">
            <span className="rzp-badge">Razorpay [Test Mode]</span>
            <h4>{paymentData.storeName || 'Shopkart'}</h4>
          </div>
          <button className="modal-close-btn" style={{ color: '#fff' }} onClick={onCancel}>
            &times;
          </button>
        </div>

        <div className="rzp-body">
          <div className="rzp-amount-box">
            <span>Payable Amount</span>
            <h2>₹{(paymentData.amount / 100).toFixed(2)}</h2>
            <small>Order Ref: {paymentData.razorpayOrderId}</small>
          </div>

          <div className="rzp-payment-methods">
            <p className="form-label" style={{ marginBottom: '0.75rem' }}>Select Test Payment Method</p>
            <div
              className={`payment-option ${selectedMethod === 'upi' ? 'selected' : ''}`}
              onClick={() => setSelectedMethod('upi')}
            >
              <span>⚡ UPI / QR Code (Google Pay, PhonePe, Paytm)</span>
            </div>
            <div
              className={`payment-option ${selectedMethod === 'card' ? 'selected' : ''}`}
              onClick={() => setSelectedMethod('card')}
            >
              <span>💳 Credit / Debit Card (Visa, MasterCard, Rupay)</span>
            </div>
            <div
              className={`payment-option ${selectedMethod === 'netbanking' ? 'selected' : ''}`}
              onClick={() => setSelectedMethod('netbanking')}
            >
              <span>🏦 Net Banking (SBI, HDFC, ICICI, Axis)</span>
            </div>
          </div>

          <div className="rzp-actions">
            <button
              className="btn btn-success btn-block"
              onClick={() => {
                const mockPaymentId = 'pay_' + Math.random().toString(36).substring(2, 12);
                const mockSignature = 'sim_' + Math.random().toString(36).substring(2, 16);
                onConfirm({
                  razorpay_order_id: paymentData.razorpayOrderId,
                  razorpay_payment_id: mockPaymentId,
                  razorpay_signature: mockSignature,
                });
              }}
            >
              Authorize & Pay Now
            </button>
            <button className="btn btn-secondary btn-block" style={{ marginTop: '0.6rem' }} onClick={onCancel}>
              Cancel Transaction
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
