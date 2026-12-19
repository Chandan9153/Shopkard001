import React, { useState, useEffect, useRef } from 'react';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { useWishlist } from '../context/WishlistContext';
import { apiRequest } from '../services/api';
import { resolveProductImageUrl, handleImageError } from '../utils/productImage';

export default function Header({
  currentRoute,
  navigateTo,
  searchQuery = '',
  onSearchSubmit,
  onOpenProduct,
  onResetHome,
}) {
  const { currentUser, logout } = useAuth();
  const { cartCount } = useCart();
  const { wishlistCount } = useWishlist();
  const [menuOpen, setMenuOpen] = useState(false);
  const [localSearch, setLocalSearch] = useState(searchQuery || '');
  const [catalogCache, setCatalogCache] = useState([]);
  const [showSuggestions, setShowSuggestions] = useState(false);
  const searchWrapRef = useRef(null);

  useEffect(() => {
    setLocalSearch(searchQuery || '');
  }, [searchQuery]);

  useEffect(() => {
    const handleOutside = (e) => {
      if (searchWrapRef.current && !searchWrapRef.current.contains(e.target)) {
        setShowSuggestions(false);
      }
    };
    document.addEventListener('mousedown', handleOutside);
    return () => document.removeEventListener('mousedown', handleOutside);
  }, []);

  const ensureCatalogLoaded = async () => {
    if (catalogCache.length > 0) return;
    const res = await apiRequest('/api/products');
    if (res.ok && res.data?.products) {
      setCatalogCache(res.data.products);
    }
  };

  const trimmed = localSearch.trim().toLowerCase();
  const suggestions = trimmed.length >= 2
    ? catalogCache
        .filter((p) => {
          const text = `${p.name || ''} ${p.categoryName || ''} ${p.description || ''}`.toLowerCase();
          return text.includes(trimmed);
        })
        .slice(0, 6)
    : [];

  const handleSubmit = (e) => {
    e.preventDefault();
    setShowSuggestions(false);
    if (onSearchSubmit) {
      onSearchSubmit(localSearch);
    } else {
      navigateTo('home');
    }
  };

  return (
    <header className="site-header fk-header">
      <div className="header-inner container fk-header-inner">
        <div
          className="brand-logo fk-brand-logo"
          onClick={() => (onResetHome ? onResetHome() : navigateTo('home'))}
          title="ShopKart Home"
        >
          <div className="fk-brand-stack">
            <div className="fk-brand-row">
              <span className="brand-symbol">🛒</span>
              <span className="brand-name fk-brand-name">ShopKart</span>
            </div>
            <span className="fk-explore-plus">
              Explore <strong>Plus</strong> <span className="fk-plus-star">✦</span>
            </span>
          </div>
        </div>

        {/* Flipkart-style Global Search Bar with Live Product Suggestions */}
        <div className="fk-header-search-wrap" ref={searchWrapRef}>
          <form className="fk-header-search-form" onSubmit={handleSubmit}>
            <input
              type="text"
              className="fk-header-search-input"
              placeholder="Search for Shirts, Dresses, Hoodies, Kurtas and more..."
              value={localSearch}
              onFocus={() => {
                ensureCatalogLoaded();
                setShowSuggestions(true);
              }}
              onChange={(e) => {
                const val = e.target.value;
                setLocalSearch(val);
                ensureCatalogLoaded();
                setShowSuggestions(true);
                if (currentRoute === 'home' && onSearchSubmit) {
                  onSearchSubmit(val);
                }
              }}
              aria-label="Search products"
            />
            {localSearch && (
              <button
                type="button"
                className="fk-header-search-clear"
                onClick={() => {
                  setLocalSearch('');
                  setShowSuggestions(false);
                  if (onSearchSubmit) onSearchSubmit('');
                }}
                aria-label="Clear search"
              >
                ✕
              </button>
            )}
            <button type="submit" className="fk-header-search-btn" aria-label="Search">
              🔍
            </button>
          </form>

          {showSuggestions && suggestions.length > 0 && (
            <div className="fk-search-suggestions">
              {suggestions.map((item) => {
                const img = resolveProductImageUrl(item.imageUrls?.[0] || '');
                return (
                  <button
                    key={item.id}
                    type="button"
                    className="fk-search-suggestion-item"
                    onClick={() => {
                      setShowSuggestions(false);
                      if (onOpenProduct) onOpenProduct(item);
                    }}
                  >
                    <img src={img} alt={item.name} onError={handleImageError} />
                    <div className="fk-suggestion-meta">
                      <span className="fk-suggestion-title">{item.name}</span>
                      <span className="fk-suggestion-sub">in {item.categoryName || 'Fashion'}</span>
                    </div>
                    <span className="fk-suggestion-price">₹{Number(item.price || 0).toLocaleString('en-IN')}</span>
                  </button>
                );
              })}
            </div>
          )}
        </div>

        <div className="header-actions fk-header-actions">
          {currentUser ? (
            <div className="profile-dropdown-container">
              <button className="profile-trigger fk-profile-trigger" onClick={() => setMenuOpen(!menuOpen)}>
                <span className="avatar-circle fk-avatar-circle">{currentUser.username.charAt(0).toUpperCase()}</span>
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
              <button className="btn fk-login-btn" onClick={() => navigateTo('login')}>
                Login
              </button>
              <button className="btn fk-register-link" onClick={() => navigateTo('register')}>
                Sign Up
              </button>
            </div>
          )}

          {currentUser && (
            <button
              className="cart-btn fk-nav-pill fk-orders-nav-btn"
              onClick={() => navigateTo('orders')}
              title="My Orders"
            >
              <span className="cart-icon">📦</span>
              <span className="cart-label">Orders</span>
            </button>
          )}

          <button
            className="cart-btn fk-nav-pill wishlist-nav-btn"
            onClick={() => navigateTo('wishlist')}
            title="View Wishlist"
          >
            <span className="cart-icon">❤️</span>
            <span className="cart-label">Wishlist</span>
            <span className="badge fk-badge">{wishlistCount}</span>
          </button>

          <button className="cart-btn fk-nav-pill" onClick={() => navigateTo('cart')} title="View Cart">
            <span className="cart-icon">🛒</span>
            <span className="cart-label">Cart</span>
            <span className="badge fk-badge">{cartCount}</span>
          </button>
        </div>
      </div>
    </header>
  );
}
