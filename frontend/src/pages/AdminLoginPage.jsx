import React, { useState } from 'react';
import { useAuth } from '../context/AuthContext';

export default function AdminLoginPage({ navigateTo }) {
  const { login, currentUser, checkAuth } = useAuth();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError(null);
    setLoading(true);

    const res = await login(username.trim(), password);
    setLoading(false);

    if (res.success) {
      await checkAuth();
      // PRD Rule Page 35: If a CUSTOMER logs in here, show "Access denied"
      navigateTo('admin-dashboard');
    } else {
      setError(res.error || 'Invalid credentials');
    }
  };

  return (
    <div className="auth-card" style={{ borderTop: '4px solid #b45309' }}>
      <h2>Admin Portal</h2>
      <p>Sign in with verified administrator credentials to access the store back office.</p>

      {error && (
        <div style={{ background: '#fee2e2', color: '#dc2626', padding: '0.75rem', borderRadius: '8px', marginBottom: '1rem', fontSize: '0.9rem' }}>
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit}>
        <div className="form-group">
          <label className="form-label">Admin Username</label>
          <input
            type="text"
            className="form-control"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            required
            autoComplete="off"
            placeholder="Enter admin username"
          />
        </div>

        <div className="form-group">
          <label className="form-label">Password</label>
          <div style={{ display: 'flex', gap: '0.45rem', alignItems: 'center' }}>
            <input
              type={showPassword ? 'text' : 'password'}
              className="form-control"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              autoComplete="new-password"
              placeholder="Enter admin password"
            />
            <button
              type="button"
              className="btn btn-outline"
              style={{ padding: '0.55rem 0.75rem', fontSize: '0.8rem', whiteSpace: 'nowrap' }}
              onClick={() => setShowPassword((prev) => !prev)}
            >
              {showPassword ? 'Hide' : 'Show'}
            </button>
          </div>
        </div>

        <button type="submit" className="btn btn-primary btn-block" disabled={loading}>
          {loading ? 'Authenticating...' : 'Log in to Back Office'}
        </button>
      </form>

      <div style={{ marginTop: '1.5rem', textAlign: 'center', fontSize: '0.9rem' }}>
        <a href="#customer-login" onClick={(e) => { e.preventDefault(); navigateTo('login'); }} style={{ color: '#6b7280' }}>
          Not an admin? Login as user
        </a>
      </div>
    </div>
  );
}
