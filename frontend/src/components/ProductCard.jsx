import React, { useState } from 'react';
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
  const isFreeDelivery = sellingPrice >= 1999;

  const availableSizes = Array.isArray(product.sizes) && product.sizes.length > 0
    ? product.sizes
    : (product.categoryName === 'Kids' ? ['2-3Y', '4-5Y', '6-7Y', '8-9Y'] : ['S', 'M', 'L', 'XL']);
  const defaultSize = availableSizes.includes('M') ? 'M' : availableSizes[0];
  const [selectedSize, setSelectedSize] = useState(defaultSize);

  const getSizeQty = (sz) => {
    if (!product.sizeStock || typeof product.sizeStock !== 'object') return null;
    return product.sizeStock[sz] ?? null;
  };

  return (
    <div className="product-card fk-product-card" onClick={() => onProductClick(product)}>
      <div className="card-image-wrap fk-card-image-wrap">
        <img
          src={imageUrl}
          alt={product.name}
          loading="lazy"
          onError={handleImageError}
        />

        {/* Upper small discount & availability badges on photo */}
        <div className="card-photo-badges-top">
          {discountPercent > 0 && (
            <span className="card-photo-discount-badge fk-photo-off-badge">{discountPercent}% OFF</span>
          )}
          {product.stock > 0 ? (
            <span className="card-photo-stock-badge in-stock">
              ✓ {product.stock <= 10 ? `Only ${product.stock} left` : `In Stock (${product.stock})`}
            </span>
          ) : (
            <span className="card-photo-stock-badge out-of-stock">
              Out of Stock
            </span>
          )}
        </div>

        <span className="sk-card-quickview-pill">👁 Quick View</span>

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
            <svg viewBox="0 0 24 24" width="16" height="16" fill={isWishlisted ? '#ef4444' : 'none'} stroke={isWishlisted ? '#ef4444' : '#6b7280'} strokeWidth="2">
              <path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z" />
            </svg>
          </button>
        )}
      </div>

      <div className="card-body">
        <div className="card-meta-top">
          <div style={{ display: 'flex', alignItems: 'center', gap: '0.35rem', minWidth: 0 }}>
            <span className="card-brand">ShopKart</span>
            <span className="fk-card-assured">🛡️ Assured</span>
          </div>
          {product.categoryName && (
            <span className="card-category-pill">{product.categoryName}</span>
          )}
        </div>

        <h3 className="product-title" title={product.name}>{product.name}</h3>

        {hasRating && (
          <div className="fk-card-rating-row">
            <span className="fk-green-rating-pill">
              {Number(product.rating).toFixed(1)} ★
            </span>
            <span className="fk-rating-count">({Number(product.reviewCount || 0)})</span>
          </div>
        )}

        {/* ShopKart Selling Price + MRP + Green % off */}
        <div className="card-pricing fk-card-pricing">
          <span className="price-text">₹{sellingPrice.toLocaleString('en-IN')}</span>
          {hasMrp && (
            <span className="mrp-text">
              <del>₹{originalPrice.toLocaleString('en-IN')}</del>
            </span>
          )}
          {discountPercent > 0 && (
            <span className="fk-price-off-inline">{discountPercent}% off</span>
          )}
        </div>

        <div className="fk-card-delivery-hint">
          {isFreeDelivery ? '🚚 Free delivery' : '💳 COD & Easy Returns'}
        </div>

        {/* Interactive Quick Size Selector */}
        {product.stock > 0 && (
          <div className="sk-card-sizes" onClick={(e) => e.stopPropagation()}>
            <span className="sk-size-label">Size:</span>
            <div className="sk-size-pills">
              {availableSizes.slice(0, 5).map((sz) => {
                const szQty = getSizeQty(sz);
                const out = szQty !== null && szQty <= 0;
                return (
                  <button
                    key={sz}
                    type="button"
                    disabled={out}
                    className={`sk-size-chip ${selectedSize === sz ? 'active' : ''}`}
                    onClick={() => setSelectedSize(sz)}
                    title={szQty !== null ? `${sz}: ${szQty} in stock` : sz}
                  >
                    {sz}
                  </button>
                );
              })}
            </div>
          </div>
        )}

        <div className="card-footer-action fk-card-actions" onClick={(e) => e.stopPropagation()}>
          <button
            type="button"
            className="btn fk-btn-add-cart"
            onClick={() => onAddToCart(product.id, selectedSize)}
            disabled={product.stock <= 0}
          >
            🛒 Add ({selectedSize})
          </button>
          <button
            type="button"
            className="btn fk-btn-buy-now"
            onClick={() => onBuyNow(product.id, selectedSize)}
            disabled={product.stock <= 0}
          >
            {product.stock > 0 ? '⚡ Buy Now' : 'Sold Out'}
          </button>
        </div>
      </div>
    </div>
  );
}
