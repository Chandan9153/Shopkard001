import React, { useState } from 'react';
import { useAuth } from '../context/AuthContext';

export default function LoginPage({ navigateTo }) {
  const { login } = useAuth();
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
      navigateTo('home');
    } else {
      setError(res.error || 'Invalid email/username or password');
    }
  };

  return (
    <div className="auth-card">
      <h2>Welcome Back</h2>
      <p>Sign in to access your shopping bag, order receipts, and personalized fashion styles.</p>

      {error && (
        <div style={{ background: '#fee2e2', color: '#dc2626', padding: '0.75rem', borderRadius: '8px', marginBottom: '1rem', fontSize: '0.9rem' }}>
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit}>
        <div className="form-group">
          <label className="form-label">Email or Username</label>
          <input
            type="text"
            className="form-control"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            required
            autoComplete="username"
            placeholder="Enter your email or username"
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
              autoComplete="current-password"
              placeholder="Enter your password"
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
          {loading ? 'Signing in...' : 'Sign In'}
        </button>
      </form>

      <div style={{ marginTop: '1.5rem', textAlign: 'center', fontSize: '0.9rem' }}>
        Don't have an account?{' '}
        <a href="#register" onClick={(e) => { e.preventDefault(); navigateTo('register'); }} style={{ color: '#b45309', fontWeight: 600 }}>
          Sign up here
        </a>
      </div>

      <div style={{ marginTop: '1rem', textAlign: 'center', fontSize: '0.85rem', borderTop: '1px solid #e5e7eb', paddingTop: '1rem' }}>
        Store Administrator?{' '}
        <a href="#admin-login" onClick={(e) => { e.preventDefault(); navigateTo('admin-login'); }} style={{ color: '#111827', fontWeight: 600 }}>
          Admin Portal Login
        </a>
      </div>
    </div>
  );
}
