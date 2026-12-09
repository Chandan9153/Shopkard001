import React from 'react';
import {
  calculateDiscountPercent,
  handleImageError,
  resolveProductImageUrl,
} from '../utils/productImage';

export default function ProductCard({
  product,
  onAddToCart,
  onBuyNow,
  onProductClick,
  isWishlisted = false,
  onToggleWishlist,
}) {
  const rawImageUrl =
    product.imageUrls && product.imageUrls.length > 0 ? product.imageUrls[0] : '';
  const imageUrl = resolveProductImageUrl(rawImageUrl);

  const sellingPrice = Number(product.price) || 0;
  const originalPrice = Number(product.originalPrice) || 0;
  const hasMrp = originalPrice > sellingPrice && sellingPrice > 0;
  const discountPercent = calculateDiscountPercent(sellingPrice, originalPrice);
  const hasRating = product.rating !== null && product.rating !== undefined && Number(product.rating) > 0;

  return (
    <div className="product-card" onClick={() => onProductClick(product)}>
      <div className="card-image-wrap">
        <img
          src={imageUrl}
          alt={product.name}
          loading="lazy"
          onError={handleImageError}
        />
        {onToggleWishlist && (
          <button
            type="button"
            className={`wishlist-heart-btn ${isWishlisted ? 'wishlisted' : ''}`}
            title={isWishlisted ? 'Remove from Wishlist' : 'Add to Wishlist'}
            aria-label={isWishlisted ? 'Remove from Wishlist' : 'Add to Wishlist'}
            onClick={(e) => {
              e.stopPropagation();
              onToggleWishlist(product.id);
            }}
          >
            <svg viewBox="0 0 24 24" width="18" height="18" fill={isWishlisted ? '#ef4444' : 'none'} stroke={isWishlisted ? '#ef4444' : '#374151'} strokeWidth="2">
              <path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z" />
            </svg>
          </button>
        )}
      </div>

      <div className="card-body">
        <div className="card-meta-top">
          <span className="card-brand">SHOPKART</span>
          {product.categoryName && (
            <span className="card-category-pill">{product.categoryName}</span>
          )}
        </div>

        <h3 className="product-title">{product.name}</h3>
        <p className="product-desc">{product.description}</p>

        {/* Rating, only shown if available */}
        {hasRating && (
          <div className="card-rating-row">
            <span className="card-star-badge">
              <span>★</span> {Number(product.rating).toFixed(1)}
            </span>
            {product.reviewCount != null && Number(product.reviewCount) > 0 && (
              <span className="card-rating-count">
                ({Number(product.reviewCount).toLocaleString()})
              </span>
            )}
            <span className="card-assured-tag">Assured</span>
          </div>
        )}

        {/* Selling Price, MRP with Strikethrough & Real Calculated Discount */}
        <div className="card-pricing">
          <span className="price-text">₹{sellingPrice.toFixed(2)}</span>
          {hasMrp && (
            <span className="mrp-text">
              <del>₹{originalPrice.toFixed(2)}</del>
            </span>
          )}
          {discountPercent > 0 && (
            <span className="card-discount-pill">{discountPercent}% OFF</span>
          )}
        </div>

        {/* Clean Stock Status Below Photo */}
        <div className="card-stock-row">
          {product.stock > 0 ? (
            <span className="card-stock-pill in-stock">
              ● In Stock ({product.stock} left)
            </span>
          ) : (
            <span className="card-stock-pill out-of-stock">
              ● Out of Stock
            </span>
          )}
        </div>

        <div className="card-footer-action" onClick={(e) => e.stopPropagation()}>
          <button
            type="button"
            className="btn btn-outline btn-view-details"
            onClick={() => onAddToCart(product.id)}
            disabled={product.stock <= 0}
          >
            🛒 Add to Cart
          </button>
          <button
            type="button"
            className="btn btn-accent btn-quick-add"
            onClick={() => onBuyNow(product.id)}
            disabled={product.stock <= 0}
          >
            {product.stock > 0 ? '⚡ Buy Now' : 'Sold Out'}
          </button>
        </div>
      </div>
    </div>
  );
}
