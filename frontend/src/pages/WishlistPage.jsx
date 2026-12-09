import React, { useEffect, useState } from 'react';
import { useWishlist } from '../context/WishlistContext';
import { useCart } from '../context/CartContext';
import { useAuth } from '../context/AuthContext';
import {
  calculateDiscountPercent,
  handleImageError,
  resolveProductImageUrl,
} from '../utils/productImage';

export default function WishlistPage({ navigateTo, onOpenProduct }) {
  const { currentUser } = useAuth();
  const { wishlistItems, loading, fetchWishlist, removeFromWishlist } = useWishlist();
  const { addToCart } = useCart();
  const [toast, setToast] = useState(null);

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(null), 3200);
  };

  useEffect(() => {
    if (!currentUser) {
      navigateTo('login');
      return;
    }
    fetchWishlist();
  }, [currentUser, fetchWishlist, navigateTo]);

  const handleMoveToCart = async (product) => {
    const res = await addToCart(product.id, 1);
    if (res.success) {
      await removeFromWishlist(product.id);
      showToast(`Moved "${product.name}" to your Cart!`);
    } else {
      showToast(res.error || 'Could not move item to Cart');
    }
  };

  const handleRemove = async (product) => {
    await removeFromWishlist(product.id);
    showToast(`Removed "${product.name}" from Wishlist`);
  };

  if (loading) {
    return <div style={{ textAlign: 'center', padding: '4rem' }}>Loading your wishlist...</div>;
  }

  if (!wishlistItems || wishlistItems.length === 0) {
    return (
      <div className="empty-state">
        <div className="empty-icon">🤍</div>
        <h3>Your wishlist is empty</h3>
        <p>Tap the heart icon on any product photo to save your favourite styles here.</p>
        <button className="btn btn-accent" onClick={() => navigateTo('home')}>
          Explore Collection
        </button>
      </div>
    );
  }

  return (
    <div>
      {toast && (
        <div className="toast-container">
          <div className="toast toast-success">{toast}</div>
        </div>
      )}

      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '1rem', margin: '2rem 0 1.25rem' }}>
        <h2 style={{ fontFamily: 'Playfair Display, serif', fontSize: '2rem' }}>
          My Wishlist ({wishlistItems.length} {wishlistItems.length === 1 ? 'item' : 'items'})
        </h2>
        <button className="btn btn-outline" onClick={() => navigateTo('home')}>
          ← Back to Shop
        </button>
      </div>

      <div className="products-grid">
        {wishlistItems.map((product) => {
          const img = resolveProductImageUrl(product.imageUrls?.[0] || '');
          const sellingPrice = Number(product.price) || 0;
          const originalPrice = Number(product.originalPrice) || 0;
          const discountPercent = calculateDiscountPercent(sellingPrice, originalPrice);

          return (
            <div
              key={product.id}
              className="product-card"
              onClick={() => onOpenProduct && onOpenProduct(product)}
            >
              <div className="card-image-wrap">
                <img src={img} alt={product.name} loading="lazy" onError={handleImageError} />
                <button
                  type="button"
                  className="wishlist-heart-btn wishlisted"
                  title="Remove from Wishlist"
                  onClick={(e) => {
                    e.stopPropagation();
                    handleRemove(product);
                  }}
                >
                  ❤️
                </button>
              </div>

              <div className="card-body">
                <div className="card-meta-top">
                  <span className="card-brand">SHOPKART</span>
                  {product.categoryName && (
                    <span className="card-category-pill">{product.categoryName}</span>
                  )}
                </div>

                <h3 className="product-title">{product.name}</h3>

                {product.rating > 0 && (
                  <div className="card-rating-row">
                    <span className="card-star-badge">★ {Number(product.rating).toFixed(1)}</span>
                    <span className="card-rating-count">({product.reviewCount || 0})</span>
                  </div>
                )}

                <div className="card-pricing">
                  <span className="price-text">₹{sellingPrice.toFixed(2)}</span>
                  {originalPrice > sellingPrice && (
                    <span className="mrp-text">
                      <del>₹{originalPrice.toFixed(2)}</del>
                    </span>
                  )}
                  {discountPercent > 0 && (
                    <span className="card-discount-pill">{discountPercent}% OFF</span>
                  )}
                </div>

                <div className="card-stock-row">
                  {product.stock > 0 ? (
                    <span className="card-stock-pill in-stock">● In Stock ({product.stock} left)</span>
                  ) : (
                    <span className="card-stock-pill out-of-stock">● Out of Stock</span>
                  )}
                </div>

                <div className="card-footer-action" onClick={(e) => e.stopPropagation()}>
                  <button
                    type="button"
                    className="btn btn-outline btn-view-details"
                    onClick={() => handleRemove(product)}
                  >
                    Remove
                  </button>
                  <button
                    type="button"
                    className="btn btn-accent btn-quick-add"
                    disabled={product.stock <= 0}
                    onClick={() => handleMoveToCart(product)}
                  >
                    {product.stock > 0 ? '🛒 Move to Cart' : 'Sold Out'}
                  </button>
                </div>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
