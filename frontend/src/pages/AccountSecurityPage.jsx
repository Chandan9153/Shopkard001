import React, { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { apiRequest } from '../services/api';

export default function AccountSecurityPage({ navigateTo }) {
  const { currentUser, checkAuth } = useAuth();

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [showPasswords, setShowPasswords] = useState(false);
  const [savingPassword, setSavingPassword] = useState(false);
  const [passwordFeedback, setPasswordFeedback] = useState(null);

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
      await checkAuth();
      setPasswordFeedback({
        type: 'success',
        text: 'Password updated! Your new private password is active right now.',
      });
    } else {
      setPasswordFeedback({
        type: 'error',
        text: res.error || 'Could not update password. Please verify your current password.',
      });
    }
  };

  if (!currentUser) {
    return (
      <div className="empty-state">
        <div className="empty-icon">🔐</div>
        <h3>Sign in to manage Account Security</h3>
        <p>Update your current password or create a new password for your ShopKart account.</p>
        <button type="button" className="btn btn-primary" onClick={() => navigateTo('login')}>
          Sign In
        </button>
      </div>
    );
  }

  return (
    <div className="security-support-wrap" style={{ maxWidth: '680px' }}>
      <div className="security-page-header">
        <div>
          <h2 style={{ fontFamily: 'Playfair Display, serif', fontSize: '2rem', margin: 0 }}>
            Account Security
          </h2>
          <p style={{ color: '#6b7280', margin: '0.25rem 0 0', fontSize: '0.92rem' }}>
            Manage your password and keep your ShopKart account secure.
          </p>
        </div>
        <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
          <button type="button" className="btn btn-outline" onClick={() => navigateTo('support-queries')}>
            📩 Support &amp; Queries
          </button>
          <button type="button" className="btn btn-outline" onClick={() => navigateTo('home')}>
            ← Back to Shop
          </button>
        </div>
      </div>

      <section className="security-card">
        <div className="security-card-head">
          <h3>🔐 Change or Create New Password</h3>
          <span className="otp-verified-pill">Active Account</span>
        </div>

        <div className="security-account-summary">
          <div><strong>Account Name:</strong> {currentUser.username}</div>
          <div><strong>Registered Email:</strong> {currentUser.email}</div>
          <div><strong>Role:</strong> {currentUser.role}</div>
        </div>

        {currentUser.mustChangePassword && (
          <div style={{ background: '#fef3c7', border: '1px solid #fde68a', color: '#92400e', padding: '0.75rem 0.9rem', borderRadius: '10px', marginBottom: '0.9rem', fontSize: '0.86rem', fontWeight: 600 }}>
            🔐 You signed in using a temporary password sent by Admin. Please enter that temporary password below and create your own new password.
          </div>
        )}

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
    </div>
  );
}
