import React, { useState } from 'react';
import { useAuth } from '../context/AuthContext';

export default function RegisterPage({ navigateTo }) {
  const { register } = useAuth();
  const [username, setUsername] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError(null);
    setLoading(true);

    const res = await register(username.trim(), email.trim(), password);
    setLoading(false);

    if (res.success) {
      navigateTo('home');
    } else {
      setError(res.error || 'Registration failed. Please check your details.');
    }
  };

  return (
    <div className="auth-card">
      <h2>Create Account</h2>
      <p>Join ShopKart for seamless checkout, bag persistence, and wardrobe tracking.</p>

      {error && (
        <div style={{ background: '#fee2e2', color: '#dc2626', padding: '0.75rem', borderRadius: '8px', marginBottom: '1rem', fontSize: '0.9rem' }}>
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit}>
        <div className="form-group">
          <label className="form-label">Username</label>
          <input
            type="text"
            className="form-control"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            required
            placeholder="Choose a username"
          />
        </div>

        <div className="form-group">
          <label className="form-label">Email Address</label>
          <input
            type="email"
            className="form-control"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
            placeholder="name@example.com"
          />
        </div>

        <div className="form-group">
          <label className="form-label">Password (at least 6 characters)</label>
          <div style={{ display: 'flex', gap: '0.45rem', alignItems: 'center' }}>
            <input
              type={showPassword ? 'text' : 'password'}
              className="form-control"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              required
              minLength={6}
              autoComplete="new-password"
              placeholder="Create password"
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

        <button type="submit" className="btn btn-accent btn-block" disabled={loading}>
          {loading ? 'Creating Account...' : 'Sign Up'}
        </button>
      </form>

      <div style={{ marginTop: '1.5rem', textAlign: 'center', fontSize: '0.9rem' }}>
        Already a user?{' '}
        <a href="#login" onClick={(e) => { e.preventDefault(); navigateTo('login'); }} style={{ color: '#111827', fontWeight: 600 }}>
          Log in here
        </a>
      </div>
    </div>
  );
}
