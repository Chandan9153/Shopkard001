import React, { useState } from 'react';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { useWishlist } from '../context/WishlistContext';

export default function Header({ currentRoute, navigateTo }) {
  const { currentUser, logout } = useAuth();
  const { cartCount } = useCart();
  const { wishlistCount } = useWishlist();
  const [menuOpen, setMenuOpen] = useState(false);

  return (
    <header className="site-header">
      <div className="header-inner container">
        <div className="brand-logo" onClick={() => navigateTo('home')}>
          <span className="brand-symbol">🛒</span>
          <span className="brand-name">SHOPKART</span>
        </div>

        <div className="header-actions">
          <button
            className="cart-btn wishlist-nav-btn"
            onClick={() => navigateTo('wishlist')}
            title="View Wishlist"
          >
            <span className="cart-icon">❤️</span>
            <span className="cart-label">Wishlist</span>
            <span className="badge">{wishlistCount}</span>
          </button>

          <button className="cart-btn" onClick={() => navigateTo('cart')} title="View Bag">
            <span className="cart-icon">🛍️</span>
            <span className="cart-label">Bag</span>
            <span className="badge">{cartCount}</span>
          </button>

          {currentUser ? (
            <div className="profile-dropdown-container">
              <button className="profile-trigger" onClick={() => setMenuOpen(!menuOpen)}>
                <span className="avatar-circle">{currentUser.username.charAt(0).toUpperCase()}</span>
                <span className="profile-username">{currentUser.username}</span>
                <span className="dropdown-chevron">▼</span>
              </button>

              {menuOpen && (
                <div className="dropdown-menu active" onClick={() => setMenuOpen(false)}>
                  <div className="dropdown-header">
                    <div className="dropdown-user-greeting">Signed in as</div>
                    <strong>{currentUser.username}</strong>
                    <span className="role-badge">{currentUser.role}</span>
                  </div>
                  <hr />
                  <a href="#wishlist" onClick={(e) => { e.preventDefault(); navigateTo('wishlist'); }}>
                    ❤️ My Wishlist ({wishlistCount})
                  </a>
                  <a href="#orders" onClick={(e) => { e.preventDefault(); navigateTo('orders'); }}>
                    📦 My Orders
                  </a>
                  <a href="#addresses" onClick={(e) => { e.preventDefault(); navigateTo('addresses'); }}>
                    📍 My Addresses
                  </a>
                  <a href="#security" onClick={(e) => { e.preventDefault(); navigateTo('security'); }}>
                    🔐 Account Security
                  </a>
                  <a href="#support-queries" onClick={(e) => { e.preventDefault(); navigateTo('support-queries'); }}>
                    📩 Support &amp; Queries
                  </a>
                  {currentUser.role === 'ADMIN' && (
                    <a href="#admin" onClick={(e) => { e.preventDefault(); navigateTo('admin-dashboard'); }}>
                      ⚙️ Admin Dashboard
                    </a>
                  )}
                  <hr />
                  <a
                    href="#logout"
                    className="logout-link"
                    onClick={async (e) => {
                      e.preventDefault();
                      await logout();
                      navigateTo('login');
                    }}
                  >
                    🚪 Sign Out
                  </a>
                </div>
              )}
            </div>
          ) : (
            <div className="auth-buttons">
              <button className="btn btn-outline" onClick={() => navigateTo('login')}>
                Sign In
              </button>
              <button className="btn btn-primary" onClick={() => navigateTo('register')}>
                Register
              </button>
            </div>
          )}
        </div>
      </div>
    </header>
  );
}
