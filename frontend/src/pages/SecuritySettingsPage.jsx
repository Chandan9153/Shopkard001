import React, { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../services/api';

const QUERY_CATEGORIES = [
  'Order Issue',
  'Product Question',
  'Payment & Refund',
  'Delivery & PIN Code',
  'Account & Password',
  'General Question',
];

export default function SecuritySettingsPage({ navigateTo, prefillQuery, onClearPrefill }) {
  const { currentUser } = useAuth();
  const querySectionRef = React.useRef(null);

  // Change / Create New Password state
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPasswords, setShowPasswords] = useState(false);
  const [savingPassword, setSavingPassword] = useState(false);
  const [passwordFeedback, setPasswordFeedback] = useState(null);

  // Customer Query / Question to Admin state
  const [category, setCategory] = useState('General Question');
  const [orderId, setOrderId] = useState('');
  const [subject, setSubject] = useState('');
  const [question, setQuestion] = useState('');
  const [submittingQuery, setSubmittingQuery] = useState(false);
  const [queryFeedback, setQueryFeedback] = useState(null);

  // History & Support Info
  const [myQueries, setMyQueries] = useState([]);
  const [loadingQueries, setLoadingQueries] = useState(true);
  const [supportInfo, setSupportInfo] = useState(null);

  useEffect(() => {
    apiRequest('/api/support/info').then((res) => {
      if (res.ok && res.data) {
        setSupportInfo(res.data);
      }
    });

    if (!currentUser) {
      setLoadingQueries(false);
      return;
    }

    setLoadingQueries(true);
    apiRequest('/api/support/queries').then((res) => {
      if (res.ok && Array.isArray(res.data)) {
        setMyQueries(res.data);
      }
      setLoadingQueries(false);
    });
  }, [currentUser]);

  useEffect(() => {
    if (prefillQuery && prefillQuery.orderId) {
      setOrderId(prefillQuery.orderId);
      if (prefillQuery.category) {
        setCategory(prefillQuery.category);
      }
      if (!subject) {
        setSubject(`Help needed for Order #${prefillQuery.orderId}`);
      }
      setTimeout(() => {
        querySectionRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
      }, 150);
      if (onClearPrefill) {
        onClearPrefill();
      }
    }
  }, [prefillQuery]);

  const handleChangePassword = async (e) => {
    e.preventDefault();
    setPasswordFeedback(null);

    if (newPassword.length < 6) {
      setPasswordFeedback({ type: 'error', text: 'New password must be at least 6 characters long.' });
      return;
    }
    if (newPassword !== confirmPassword) {
      setPasswordFeedback({ type: 'error', text: 'New password and confirm password do not match.' });
      return;
    }

    setSavingPassword(true);
    const res = await apiRequest('/api/auth/change-password', {
      method: 'POST',
      body: JSON.stringify({ currentPassword, newPassword }),
    });
    setSavingPassword(false);

    if (res.ok) {
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setPasswordFeedback({
        type: 'success',
        text: 'Password updated! Your new password is active right now.',
      });
    } else {
      setPasswordFeedback({
        type: 'error',
        text: res.error || 'Could not update password. Please verify your current password.',
      });
    }
  };

  const handleSubmitQuery = async (e) => {
    e.preventDefault();
    if (!currentUser) {
      navigateTo('login');
      return;
    }
    setQueryFeedback(null);
    setSubmittingQuery(true);

    const res = await apiRequest('/api/support/queries', {
      method: 'POST',
      body: JSON.stringify({
        category,
        orderId: orderId.trim(),
        subject: subject.trim(),
        question: question.trim(),
      }),
    });
    setSubmittingQuery(false);

    if (res.ok && res.data) {
      setMyQueries((prev) => [res.data, ...prev]);
      setSubject('');
      setOrderId('');
      setQuestion('');
      setQueryFeedback({
        type: 'success',
        text: 'Your question has been sent to the ShopKart Admin! Check replies below.',
      });
    } else {
      setQueryFeedback({
        type: 'error',
        text: res.error || 'Failed to send your question.',
      });
    }
  };

  if (!currentUser) {
    return (
      <div className="empty-state">
        <div className="empty-icon">🔐</div>
        <h3>Sign in to manage Account Security &amp; Support Queries</h3>
        <p>Change your password, create a new password, or send questions directly to our Admin team.</p>
        {supportInfo && (
          <div style={{ marginBottom: '1rem', fontSize: '0.88rem', color: '#4b5563' }}>
            📞 {supportInfo.supportPhone} • ✉️ {supportInfo.supportEmail} • 🕒 {supportInfo.supportHours}
          </div>
        )}
        <button type="button" className="btn btn-primary" onClick={() => navigateTo('login')}>
          Sign In
        </button>
      </div>
    );
  }

  return (
    <div className="security-support-wrap">
      <div className="security-page-header">
        <div>
          <h2 style={{ fontFamily: 'Playfair Display, serif', fontSize: '2rem', margin: 0 }}>
            Account Security &amp; Support Queries
          </h2>
          <p style={{ color: '#6b7280', margin: '0.25rem 0 0', fontSize: '0.92rem' }}>
            Update your password or send a direct question to the Admin support team.
          </p>
        </div>
        <button type="button" className="btn btn-outline" onClick={() => navigateTo('home')}>
          ← Back to Shop
        </button>
      </div>

      <div className="security-two-col">
        {/* LEFT CARD: Account Security & Change / Create New Password */}
        <section className="security-card">
          <div className="security-card-head">
            <h3>🔐 Security Settings &amp; Change Password</h3>
            <span className="otp-verified-pill">Active Account</span>
          </div>

          <div className="security-account-summary">
            <div><strong>Account Name:</strong> {currentUser.username}</div>
            <div><strong>Registered Email:</strong> {currentUser.email}</div>
            <div><strong>Role:</strong> {currentUser.role}</div>
          </div>

          {passwordFeedback && (
            <div className={`coupon-feedback ${passwordFeedback.type}`} style={{ marginBottom: '0.85rem' }}>
              {passwordFeedback.text}
            </div>
          )}

          <form onSubmit={handleChangePassword}>
            <div className="form-group">
              <label className="form-label">Current Password *</label>
              <input
                type={showPasswords ? 'text' : 'password'}
                className="form-control"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
                required
                autoComplete="current-password"
                placeholder="Enter your existing password"
              />
            </div>

            <div className="form-group">
              <label className="form-label">Create New Password * (min 6 characters)</label>
              <input
                type={showPasswords ? 'text' : 'password'}
                className="form-control"
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                required
                minLength={6}
                autoComplete="new-password"
                placeholder="Enter new password"
              />
            </div>

            <div className="form-group">
              <label className="form-label">Confirm New Password *</label>
              <input
                type={showPasswords ? 'text' : 'password'}
                className="form-control"
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                required
                minLength={6}
                autoComplete="new-password"
                placeholder="Re-enter new password"
              />
            </div>

            <label className="address-checkbox-row" style={{ marginBottom: '1rem' }}>
              <input
                type="checkbox"
                checked={showPasswords}
                onChange={(e) => setShowPasswords(e.target.checked)}
              />
              <span>Show passwords while typing</span>
            </label>

            <button type="submit" className="btn btn-primary btn-block" disabled={savingPassword}>
              {savingPassword ? 'Updating Password...' : 'Save New Password'}
            </button>
          </form>
        </section>

        {/* RIGHT CARD: Write Question / Query & Send to Admin */}
        <section ref={querySectionRef} className="security-card">
          <div className="security-card-head">
            <h3>📩 Ask Admin / Send Support Query</h3>
          </div>

          {supportInfo && (
            <div className="security-support-strip">
              <span>📞 {supportInfo.supportPhone}</span>
              <span>✉️ {supportInfo.supportEmail}</span>
              <span>🕒 {supportInfo.supportHours}</span>
            </div>
          )}

          {queryFeedback && (
            <div className={`coupon-feedback ${queryFeedback.type}`} style={{ marginBottom: '0.85rem' }}>
              {queryFeedback.text}
            </div>
          )}

          <form onSubmit={handleSubmitQuery}>
            <div className="address-two-col">
              <div className="form-group">
                <label className="form-label">Question Category</label>
                <select
                  className="form-control"
                  value={category}
                  onChange={(e) => setCategory(e.target.value)}
                >
                  {QUERY_CATEGORIES.map((c) => (
                    <option key={c} value={c}>{c}</option>
                  ))}
                </select>
              </div>
              <div className="form-group">
                <label className="form-label">Order ID (Optional)</label>
                <input
                  type="text"
                  className="form-control"
                  value={orderId}
                  onChange={(e) => setOrderId(e.target.value)}
                  placeholder="e.g. ORD20261209..."
                />
              </div>
            </div>

            <div className="form-group">
              <label className="form-label">Subject *</label>
              <input
                type="text"
                className="form-control"
                value={subject}
                onChange={(e) => setSubject(e.target.value)}
                required
                placeholder="Brief summary of your question"
              />
            </div>

            <div className="form-group">
              <label className="form-label">Write Your Question / Query for Admin *</label>
              <textarea
                rows={4}
                className="form-control"
                value={question}
                onChange={(e) => setQuestion(e.target.value)}
                required
                minLength={5}
                placeholder="Describe your question, order issue, sizing help, or account request..."
              />
            </div>

            <button type="submit" className="btn btn-accent btn-block" disabled={submittingQuery}>
              {submittingQuery ? 'Sending to Admin...' : 'Send Question to Admin'}
            </button>
          </form>
        </section>
      </div>

      {/* My Sent Questions & Admin Replies */}
      <section className="security-card" style={{ marginTop: '1.5rem' }}>
        <div className="security-card-head">
          <h3>💬 My Sent Questions &amp; Admin Replies ({myQueries.length})</h3>
        </div>

        {loadingQueries ? (
          <div style={{ color: '#6b7280', padding: '1rem 0' }}>Loading your questions...</div>
        ) : myQueries.length === 0 ? (
          <div style={{ color: '#6b7280', padding: '1rem', background: '#f9fafb', borderRadius: '10px' }}>
            You haven&apos;t sent any questions to the Admin yet. Use the form above anytime!
          </div>
        ) : (
          <div className="security-query-list">
            {myQueries.map((q) => (
              <div key={q.id} className="security-query-item">
                <div className="security-query-top">
                  <div>
                    <span className="card-category-pill">{q.category}</span>{' '}
                    <strong>{q.subject}</strong>
                    {q.orderId && (
                      <span style={{ marginLeft: '0.5rem', fontSize: '0.78rem', color: '#6b7280' }}>
                        (Order: {q.orderId})
                      </span>
                    )}
                  </div>
                  <span className={`query-status-badge ${(q.status || 'OPEN').toLowerCase()}`}>
                    {q.status === 'ANSWERED' ? '✓ Replied by Admin' : '⏳ Open'}
                  </span>
                </div>
                <p style={{ margin: '0.45rem 0', fontSize: '0.88rem', color: '#374151' }}>{q.question}</p>
                <div style={{ fontSize: '0.75rem', color: '#9ca3af' }}>
                  Sent: {q.createdAt ? new Date(q.createdAt).toLocaleString('en-IN') : '-'}
                </div>

                {q.adminReply && (
                  <div className="security-admin-reply-box">
                    <div style={{ fontWeight: 700, fontSize: '0.8rem', color: '#065f46', marginBottom: '0.2rem' }}>
                      🛡️ Admin Reply ({q.repliedBy || 'Support Team'}):
                    </div>
                    <div style={{ fontSize: '0.86rem', color: '#064e3b' }}>{q.adminReply}</div>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
