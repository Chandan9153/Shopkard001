import React, { useEffect, useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../services/api';

const QUERY_CATEGORIES = [
  'Order Issue',
  'Order Complaint',
  'Product / Quality Complaint',
  'Payment & Refund',
  'Delivery & PIN Code',
  'Talk to Admin',
  'General Question',
];

export default function SupportQueriesPage({ navigateTo, prefillQuery, onClearPrefill }) {
  const { currentUser } = useAuth();

  const [category, setCategory] = useState('General Question');
  const [orderId, setOrderId] = useState('');
  const [subject, setSubject] = useState('');
  const [question, setQuestion] = useState('');
  const [submittingQuery, setSubmittingQuery] = useState(false);
  const [queryFeedback, setQueryFeedback] = useState(null);

  const [myQueries, setMyQueries] = useState([]);
  const [loadingQueries, setLoadingQueries] = useState(true);
  const [supportInfo, setSupportInfo] = useState(null);

  const loadMyQueries = async () => {
    setLoadingQueries(true);
    const res = await apiRequest('/api/support/queries');
    if (res.ok && Array.isArray(res.data)) {
      setMyQueries(res.data);
    }
    setLoadingQueries(false);
  };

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

    loadMyQueries();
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
      if (onClearPrefill) {
        onClearPrefill();
      }
    }
  }, [prefillQuery]);

  const handleSubmitQuery = async (e) => {
    e.preventDefault();
    if (!currentUser) {
      navigateTo('login');
      return;
    }
    setQueryFeedback(null);

    if (!subject.trim()) {
      setQueryFeedback({ type: 'error', text: 'Please enter a subject for your query.' });
      return;
    }
    if (question.trim().length < 5) {
      setQueryFeedback({ type: 'error', text: 'Please write at least 5 characters in your message.' });
      return;
    }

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
        text: 'Your message has been sent to the ShopKart Admin! Track Admin replies on the right.',
      });
    } else {
      setQueryFeedback({
        type: 'error',
        text: res.error || 'Failed to send your query. Please make sure the server is running.',
      });
    }
  };

  if (!currentUser) {
    return (
      <div className="empty-state">
        <div className="empty-icon">📩</div>
        <h3>Sign in to Send Support Queries or Complaints</h3>
        <p>Write questions, complaints, or order help messages directly to the ShopKart Admin team.</p>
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
            Support Queries &amp; Talk to Admin
          </h2>
          <p style={{ color: '#6b7280', margin: '0.25rem 0 0', fontSize: '0.92rem' }}>
            Send questions, complaints, or order help requests directly to Admin and view replies here.
          </p>
        </div>
        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
          <button type="button" className="btn btn-outline" onClick={() => navigateTo('security')}>
            🔐 Account Security
          </button>
          <button type="button" className="btn btn-outline" onClick={() => navigateTo('home')}>
            ← Back to Shop
          </button>
        </div>
      </div>

      <div className="security-two-col">
        {/* LEFT CARD: Send Query / Complaint / Talk to Admin */}
        <section className="security-card">
          <div className="security-card-head">
            <h3>📩 Write Query / Complaint to Admin</h3>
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
                <label className="form-label">Category</label>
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
                  placeholder="e.g. ORD20261210..."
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
                placeholder="Brief summary of your question or complaint"
              />
            </div>

            <div className="form-group">
              <label className="form-label">Message for Admin *</label>
              <textarea
                rows={4}
                className="form-control"
                value={question}
                onChange={(e) => setQuestion(e.target.value)}
                required
                minLength={5}
                placeholder="Describe your query, complaint, order issue, or sizing help request..."
              />
            </div>

            <button type="submit" className="btn btn-accent btn-block" disabled={submittingQuery}>
              {submittingQuery ? 'Sending to Admin...' : 'Send Message to Admin'}
            </button>
          </form>
        </section>

        {/* RIGHT CARD: My Sent Queries & Admin Replies */}
        <section className="security-card">
          <div className="security-card-head">
            <h3>💬 My Sent Queries &amp; Admin Replies ({myQueries.length})</h3>
            <button type="button" className="btn btn-outline" style={{ padding: '0.28rem 0.65rem', fontSize: '0.78rem' }} onClick={loadMyQueries}>
              ↻ Refresh
            </button>
          </div>

          {loadingQueries ? (
            <div style={{ color: '#6b7280', padding: '1rem 0' }}>Loading your queries...</div>
          ) : myQueries.length === 0 ? (
            <div style={{ color: '#6b7280', padding: '1rem', background: '#f9fafb', borderRadius: '10px' }}>
              You haven&apos;t sent any queries or complaints to the Admin yet. Use the form on the left anytime!
            </div>
          ) : (
            <div className="security-query-list" style={{ maxHeight: '520px', overflowY: 'auto' }}>
              {myQueries.map((q) => (
                <div key={q.id} className="security-query-item">
                  <div className="security-query-top">
                    <div>
                      <span className="card-category-pill">{q.category}</span>{' '}
                      <strong>{q.subject}</strong>
                      {q.orderId && (
                        <span style={{ marginLeft: '0.5rem', fontSize: '0.78rem', color: '#6b7280' }}>
                          (Order: #{q.orderId})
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
                      {q.repliedAt && (
                        <div style={{ fontSize: '0.72rem', color: '#047857', marginTop: '0.25rem' }}>
                          Replied: {new Date(q.repliedAt).toLocaleString('en-IN')}
                        </div>
                      )}
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
