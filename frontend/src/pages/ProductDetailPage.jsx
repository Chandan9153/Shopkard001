import React, { useState, useEffect, useRef } from 'react';
import { apiRequest } from '../services/api';
import { useAuth } from '../context/AuthContext';
import { useCart } from '../context/CartContext';
import { useWishlist } from '../context/WishlistContext';
import { usePincodeLookup } from '../utils/usePincodeLookup';
import {
  calculateDiscountPercent,
  handleImageError,
  resolveProductImageUrl,
} from '../utils/productImage';

const ANGLE_LABELS = [
  'Front View',
  'Collar & Neck',
  'Chest & Buttons',
  'Hem & Stitching',
  'Fit & Silhouette',
];

const RECENTLY_VIEWED_KEY = 'shopkart_recently_viewed';

const SIZE_CHART_STANDARD = [
  { size: 'XS', chest: '36 in', shoulder: '16.5 in', length: '26.5 in' },
  { size: 'S', chest: '38 in', shoulder: '17.0 in', length: '27.5 in' },
  { size: 'M', chest: '40 in', shoulder: '17.5 in', length: '28.5 in' },
  { size: 'L', chest: '42 in', shoulder: '18.2 in', length: '29.5 in' },
  { size: 'XL', chest: '44 in', shoulder: '19.0 in', length: '30.5 in' },
  { size: 'XXL', chest: '46 in', shoulder: '19.8 in', length: '31.2 in' },
];

const SIZE_CHART_KIDS = [
  { size: '2-3Y', chest: '22 in', shoulder: '10.0 in', length: '15.5 in' },
  { size: '4-5Y', chest: '24 in', shoulder: '10.8 in', length: '17.0 in' },
  { size: '6-7Y', chest: '26 in', shoulder: '11.6 in', length: '19.0 in' },
  { size: '8-9Y', chest: '28 in', shoulder: '12.5 in', length: '21.0 in' },
  { size: '10-12Y', chest: '31 in', shoulder: '13.5 in', length: '23.0 in' },
];

function getEstimatedDeliveryLabel() {
  const eta = new Date();
  eta.setDate(eta.getDate() + 4);
  return eta.toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short' });
}

function readRecentlyViewed() {
  try {
    const raw = localStorage.getItem(RECENTLY_VIEWED_KEY);
    const parsed = raw ? JSON.parse(raw) : [];
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function pushRecentlyViewed(prod) {
  if (!prod?.id) return [];
  try {
    const existing = readRecentlyViewed().filter((item) => item.id !== prod.id);
    const compact = {
      id: prod.id,
      name: prod.name,
      price: prod.price,
      originalPrice: prod.originalPrice,
      categoryName: prod.categoryName,
      imageUrls: prod.imageUrls || [],
      rating: prod.rating,
      reviewCount: prod.reviewCount,
      stock: prod.stock,
    };
    const updated = [compact, ...existing].slice(0, 8);
    localStorage.setItem(RECENTLY_VIEWED_KEY, JSON.stringify(updated));
    return updated;
  } catch {
    return [];
  }
}

export default function ProductDetailPage({
  productId,
  initialProduct = null,
  onOpenProduct,
  onBack,
  onSelectCategory,
  navigateTo,
}) {
  const { currentUser } = useAuth();
  const { addToCart } = useCart();
  const { isWishlisted, toggleWishlist } = useWishlist();

  const reviewsRef = useRef(null);
  const similarRef = useRef(null);

  const [product, setProduct] = useState(initialProduct);
  const [loadingProduct, setLoadingProduct] = useState(!initialProduct);
  const [loadError, setLoadError] = useState(null);

  const [selectedImageIndex, setSelectedImageIndex] = useState(0);
  const [zoomActive, setZoomActive] = useState(false);
  const [zoomOrigin, setZoomOrigin] = useState({ x: 50, y: 50 });
  const [lightboxOpen, setLightboxOpen] = useState(false);

  const [selectedSize, setSelectedSize] = useState('M');
  const [quantity, setQuantity] = useState(1);
  const [showSizeChart, setShowSizeChart] = useState(false);
  const [toast, setToast] = useState(null);
  const [copiedCode, setCopiedCode] = useState('');
  const [shareCopied, setShareCopied] = useState(false);

  // Reviews state
  const [reviewData, setReviewData] = useState({
    averageRating: 0,
    totalReviews: 0,
    breakdown: { 5: 0, 4: 0, 3: 0, 2: 0, 1: 0 },
    reviews: [],
  });
  const [reviewsLoading, setReviewsLoading] = useState(false);
  const [reviewFilter, setReviewFilter] = useState('all');
  const [showReviewForm, setShowReviewForm] = useState(false);
  const [reviewForm, setReviewForm] = useState({ rating: 5, title: '', comment: '' });
  const [reviewSubmitMsg, setReviewSubmitMsg] = useState(null);
  const [submittingReview, setSubmittingReview] = useState(false);
  const [helpfulClickedIds, setHelpfulClickedIds] = useState([]);

  // Similar & Recently Viewed products
  const [similarProducts, setSimilarProducts] = useState([]);
  const [recentlyViewed, setRecentlyViewed] = useState([]);

  // Product-page Delivery PIN Check
  const [pinCheckInput, setPinCheckInput] = useState('');
  const [selectedDeliveryArea, setSelectedDeliveryArea] = useState('');
  const {
    lookingUp: pinChecking,
    areas: deliveryAreas,
    pinError: deliveryPinError,
    pinInfo: deliveryPinInfo,
    fallbackManual: deliveryLookupFallback,
    lookupResult: deliveryLookupResult,
    lookupPincode: runDeliveryLookup,
    resetLookup: resetDeliveryLookup,
  } = usePincodeLookup();

  const showToast = (msg, type = 'success') => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3200);
  };

  useEffect(() => {
    let cancelled = false;
    const activeId = productId || initialProduct?.id;
    if (!activeId) return;

    if (initialProduct && Number(initialProduct.id) === Number(activeId)) {
      setProduct(initialProduct);
      setLoadingProduct(false);
      setLoadError(null);
    } else {
      setLoadingProduct(true);
      setLoadError(null);
    }

    setSelectedImageIndex(0);
    setQuantity(1);
    setReviewFilter('all');
    setShowReviewForm(false);
    setReviewSubmitMsg(null);
    setShowSizeChart(false);
    setLightboxOpen(false);
    setSelectedDeliveryArea('');
    window.scrollTo({ top: 0, behavior: 'smooth' });

    async function loadProductDetails() {
      setReviewsLoading(true);
      const [prodRes, revRes, simRes] = await Promise.all([
        apiRequest(`/api/products/${activeId}`),
        apiRequest(`/api/products/${activeId}/reviews`),
        apiRequest(`/api/products/${activeId}/similar`),
      ]);

      if (cancelled) return;

      if (prodRes.ok && prodRes.data) {
        setProduct(prodRes.data);
        setLoadingProduct(false);
        const sizes = prodRes.data.sizes || [];
        if (sizes.length > 0) {
          setSelectedSize(sizes.includes('M') ? 'M' : sizes[0]);
        }
        const recent = pushRecentlyViewed(prodRes.data);
        setRecentlyViewed(recent.filter((item) => item.id !== prodRes.data.id));
      } else if (initialProduct && Number(initialProduct.id) === Number(activeId)) {
        const sizes = initialProduct.sizes || [];
        if (sizes.length > 0) {
          setSelectedSize(sizes.includes('M') ? 'M' : sizes[0]);
        }
        const recent = pushRecentlyViewed(initialProduct);
        setRecentlyViewed(recent.filter((item) => item.id !== initialProduct.id));
      } else {
        setLoadingProduct(false);
        setLoadError(prodRes.error || 'Product could not be loaded.');
      }

      if (revRes.ok && revRes.data) {
        setReviewData(revRes.data);
      }
      setReviewsLoading(false);

      if (simRes.ok && Array.isArray(simRes.data)) {
        setSimilarProducts(simRes.data);
      }
    }

    loadProductDetails();
    return () => {
      cancelled = true;
    };
  }, [productId]);

  // Keyboard shortcuts for Lightbox (Esc, ArrowLeft, ArrowRight)
  useEffect(() => {
    if (!lightboxOpen) return;
    const onKeyDown = (e) => {
      if (e.key === 'Escape') setLightboxOpen(false);
      if (e.key === 'ArrowRight') {
        setSelectedImageIndex((prev) => (prev + 1) % Math.max(1, product?.imageUrls?.length || 1));
      }
      if (e.key === 'ArrowLeft') {
        setSelectedImageIndex((prev) => {
          const len = Math.max(1, product?.imageUrls?.length || 1);
          return (prev - 1 + len) % len;
        });
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [lightboxOpen, product?.imageUrls?.length]);

  if (loadingProduct) {
    return (
      <div className="pdp-page-wrap">
        <div className="pdp-page-loading">
          <div className="spinner"></div>
          <p>Loading product details...</p>
        </div>
      </div>
    );
  }

  if (loadError || !product) {
    return (
      <div className="pdp-page-wrap">
        <div className="empty-state">
          <div className="empty-icon">🛍️</div>
          <h3>{loadError || 'Product not found'}</h3>
          <p>The product you requested may have been moved or removed.</p>
          <button type="button" className="btn btn-primary" onClick={onBack}>
            ← Back to Shop
          </button>
        </div>
      </div>
    );
  }

  const images =
    product.imageUrls && product.imageUrls.length > 0
      ? product.imageUrls.map(resolveProductImageUrl)
      : [resolveProductImageUrl('')];

  const sellingPrice = Number(product.price) || 0;
  const originalPrice = Number(product.originalPrice) || 0;
  const hasMrp = originalPrice > sellingPrice && sellingPrice > 0;
  const discountPercent = calculateDiscountPercent(sellingPrice, originalPrice);
  const liveRating =
    reviewData.totalReviews > 0 ? reviewData.averageRating : Number(product.rating) || 0;
  const liveReviewCount =
    reviewData.totalReviews > 0 ? reviewData.totalReviews : Number(product.reviewCount) || 0;
  const hasRating = liveRating > 0;
  const wishlisted = isWishlisted(product.id);
  const maxBuyQty = Math.max(1, Math.min(10, Number(product.stock) || 1));
  const deliveryChargeFree = sellingPrice * quantity >= 999;
  const estDeliveryDate = getEstimatedDeliveryLabel();

  const handleAddToCartAction = async () => {
    if (!currentUser) {
      showToast('Please sign in to add items to your shopping bag', 'error');
      navigateTo('login');
      return;
    }
    const res = await addToCart(product.id, quantity, selectedSize);
    if (res.success) {
      showToast(`Added ${quantity} item(s) (Size: ${selectedSize}) to Cart!`);
    } else {
      showToast(res.error || 'Could not add item to cart', 'error');
    }
  };

  const handleBuyNowAction = async () => {
    if (!currentUser) {
      showToast('Please sign in to proceed with Buy Now', 'error');
      navigateTo('login');
      return;
    }
    const res = await addToCart(product.id, quantity, selectedSize);
    if (res.success) {
      navigateTo('cart');
    } else {
      showToast(res.error || 'Could not start checkout', 'error');
    }
  };

  const handleWishlistAction = async () => {
    const res = await toggleWishlist(product.id);
    if (res.requiresAuth) {
      showToast('Please sign in to save items to your Wishlist', 'error');
      navigateTo('login');
      return;
    }
    if (res.success) {
      showToast(res.wishlisted ? 'Saved to Wishlist ❤️' : 'Removed from Wishlist');
    } else {
      showToast(res.error || 'Could not update wishlist', 'error');
    }
  };

  const handleCopyCoupon = (code) => {
    navigator.clipboard?.writeText(code).catch(() => {});
    setCopiedCode(code);
    showToast(`Coupon code "${code}" copied! Apply at checkout.`);
    setTimeout(() => setCopiedCode(''), 2500);
  };

  const handleShareProduct = () => {
    const shareUrl = `${window.location.origin}/#product/${product.id}`;
    navigator.clipboard?.writeText(shareUrl).catch(() => {});
    setShareCopied(true);
    showToast('Product link copied to clipboard!');
    setTimeout(() => setShareCopied(false), 2500);
  };

  const handleMainImageMouseMove = (e) => {
    const rect = e.currentTarget.getBoundingClientRect();
    const x = Math.max(0, Math.min(100, ((e.clientX - rect.left) / rect.width) * 100));
    const y = Math.max(0, Math.min(100, ((e.clientY - rect.top) / rect.height) * 100));
    setZoomOrigin({ x, y });
  };

  const handleReviewSubmit = async (e) => {
    e.preventDefault();
    if (!currentUser) {
      navigateTo('login');
      return;
    }
    setSubmittingReview(true);
    setReviewSubmitMsg(null);

    const res = await apiRequest(`/api/products/${product.id}/reviews`, {
      method: 'POST',
      body: JSON.stringify({
        rating: reviewForm.rating,
        title: reviewForm.title,
        comment: reviewForm.comment,
      }),
    });

    setSubmittingReview(false);
    if (res.ok && res.data) {
      setReviewData(res.data);
      setProduct((prev) =>
        prev
          ? {
              ...prev,
              rating: res.data.averageRating,
              reviewCount: res.data.totalReviews,
            }
          : prev
      );
      setReviewForm({ rating: 5, title: '', comment: '' });
      setShowReviewForm(false);
      setReviewSubmitMsg({ type: 'success', text: 'Thank you! Your review has been published.' });
    } else {
      setReviewSubmitMsg({ type: 'error', text: res.error || 'Could not submit review' });
    }
  };

  const handleHelpfulClick = async (reviewId) => {
    if (helpfulClickedIds.includes(reviewId)) return;
    setHelpfulClickedIds((prev) => [...prev, reviewId]);
    setReviewData((prev) => ({
      ...prev,
      reviews: prev.reviews.map((r) =>
        r.id === reviewId ? { ...r, helpfulCount: (r.helpfulCount || 0) + 1 } : r
      ),
    }));
    if (currentUser) {
      await apiRequest(`/api/products/reviews/${reviewId}/helpful`, { method: 'POST' });
    }
  };

  const filteredReviews = (reviewData.reviews || []).filter((r) => {
    if (reviewFilter === '5') return r.rating === 5;
    if (reviewFilter === '4') return r.rating === 4;
    if (reviewFilter === 'low') return r.rating <= 3;
    if (reviewFilter === 'verified') return r.verifiedPurchase;
    return true;
  });

  const scrollToSection = (ref) => {
    if (ref?.current) {
      ref.current.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  };

  const sizeChartRows =
    (product.categoryName || '').toLowerCase() === 'kids' ? SIZE_CHART_KIDS : SIZE_CHART_STANDARD;

  return (
    <div className="pdp-page-wrap">
      {toast && (
        <div className="toast-container">
          <div className={`toast ${toast.type === 'error' ? 'toast-error' : 'toast-success'}`}>
            {toast.msg}
          </div>
        </div>
      )}

      {/* Top Flipkart/Amazon Breadcrumb & Actions Bar */}
      <div className="pdp-page-topbar">
        <div className="pdp-page-nav-left">
          <button type="button" className="pdp-back-btn" onClick={onBack}>
            ← Back to Shop
          </button>
          <nav className="pdp-breadcrumb" aria-label="Breadcrumb">
            <button type="button" className="pdp-crumb-link" onClick={() => navigateTo('home')}>
              Home
            </button>
            <span>›</span>
            <button
              type="button"
              className="pdp-crumb-link"
              onClick={() => onSelectCategory(product.categoryName || 'All')}
            >
              {product.categoryName || 'Apparel'}
            </button>
            <span>›</span>
            <span className="pdp-crumb-current">{product.name}</span>
          </nav>
        </div>

        <div className="pdp-page-nav-right">
          <button type="button" className="pdp-share-btn" onClick={handleShareProduct}>
            {shareCopied ? '✓ Link Copied' : '🔗 Share'}
          </button>
        </div>
      </div>

      {/* Main 3-Column Flipkart + Amazon Product Card */}
      <div className="pdp-page-surface">
        <div className="pdp-amazon-grid">
          {/* LEFT COLUMN: Sticky Multi-Angle Gallery + Hover Zoom + Twin Flipkart CTA */}
          <div className="pdp-left-sticky">
            <div className="pdp-gallery">
              <div className="pdp-thumbnails">
                {images.map((imgUrl, idx) => (
                  <div
                    key={idx}
                    className={`pdp-thumb-item ${selectedImageIndex === idx ? 'active' : ''}`}
                    onMouseEnter={() => setSelectedImageIndex(idx)}
                    onClick={() => setSelectedImageIndex(idx)}
                    title={ANGLE_LABELS[idx] || `View ${idx + 1}`}
                  >
                    <img
                      src={imgUrl}
                      alt={ANGLE_LABELS[idx] || `View ${idx + 1}`}
                      onError={handleImageError}
                    />
                    <span className="pdp-thumb-caption">
                      {ANGLE_LABELS[idx] || `View ${idx + 1}`}
                    </span>
                  </div>
                ))}
              </div>

              <div
                className="pdp-main-image-wrap pdp-zoom-stage"
                onMouseEnter={() => setZoomActive(true)}
                onMouseLeave={() => setZoomActive(false)}
                onMouseMove={handleMainImageMouseMove}
                onClick={() => setLightboxOpen(true)}
                title="Hover to zoom • Click for fullscreen view"
              >
                <img
                  src={images[selectedImageIndex] || images[0]}
                  alt={`${product.name} - ${ANGLE_LABELS[selectedImageIndex] || 'Angle'}`}
                  className="pdp-main-image pdp-zoom-img"
                  style={
                    zoomActive
                      ? {
                          transform: 'scale(1.85)',
                          transformOrigin: `${zoomOrigin.x}% ${zoomOrigin.y}%`,
                        }
                      : undefined
                  }
                  onError={handleImageError}
                />

                {images.length > 1 && (
                  <>
                    <button
                      type="button"
                      className="pdp-arrow-btn pdp-arrow-left"
                      onClick={(e) => {
                        e.stopPropagation();
                        setSelectedImageIndex((prev) => (prev - 1 + images.length) % images.length);
                      }}
                      title="Previous Photo"
                    >
                      &#10094;
                    </button>
                    <button
                      type="button"
                      className="pdp-arrow-btn pdp-arrow-right"
                      onClick={(e) => {
                        e.stopPropagation();
                        setSelectedImageIndex((prev) => (prev + 1) % images.length);
                      }}
                      title="Next Photo"
                    >
                      &#10095;
                    </button>
                  </>
                )}

                <div className="pdp-active-angle-badge">
                  📷 {ANGLE_LABELS[selectedImageIndex] || `View ${selectedImageIndex + 1}`} ({selectedImageIndex + 1}/{images.length})
                </div>

                <span className="pdp-category-tag">{product.categoryName}</span>

                <button
                  type="button"
                  className={`wishlist-heart-btn pdp-heart-overlay ${wishlisted ? 'wishlisted' : ''}`}
                  title={wishlisted ? 'Remove from Wishlist' : 'Save to Wishlist'}
                  onClick={(e) => {
                    e.stopPropagation();
                    handleWishlistAction();
                  }}
                >
                  <svg
                    viewBox="0 0 24 24"
                    width="20"
                    height="20"
                    fill={wishlisted ? '#ef4444' : 'none'}
                    stroke={wishlisted ? '#ef4444' : '#374151'}
                    strokeWidth="2"
                  >
                    <path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z" />
                  </svg>
                </button>

                <div className="pdp-zoom-hint">
                  🔍 {zoomActive ? 'Click for Fullscreen' : 'Hover to Zoom • Click to Expand'}
                </div>
              </div>
            </div>

            {/* Flipkart-style Twin Action Buttons pinned directly beneath Gallery */}
            <div className="pdp-flipkart-cta-bar">
              <button
                type="button"
                className="btn pdp-flipkart-cart-btn"
                onClick={handleAddToCartAction}
                disabled={product.stock <= 0}
              >
                🛒 ADD TO CART
              </button>
              <button
                type="button"
                className="btn pdp-flipkart-buy-btn"
                onClick={handleBuyNowAction}
                disabled={product.stock <= 0}
              >
                ⚡ BUY NOW
              </button>
            </div>
          </div>

          {/* CENTER COLUMN: Title, Ratings, Price, Offers, Sizes, Delivery PIN & Specs */}
          <div className="pdp-info">
            <div className="pdp-brand-strip">
              <span className="pdp-brand-tag">SHOPKART ORIGINAL</span>
              <span className="pdp-assured-badge">🛡️ ShopKart Assured</span>
            </div>

            <h1 className="pdp-title">{product.name}</h1>

            <p className="pdp-subtitle-desc">{product.description}</p>

            {/* Rating & Jump Links */}
            <div className="pdp-rating-row">
              {hasRating && (
                <>
                  <button
                    type="button"
                    className="pdp-rating-badge"
                    onClick={() => scrollToSection(reviewsRef)}
                  >
                    <span>★</span> {liveRating.toFixed(1)}
                  </button>
                  <button
                    type="button"
                    className="pdp-review-count-btn"
                    onClick={() => scrollToSection(reviewsRef)}
                  >
                    {liveReviewCount.toLocaleString()} Ratings & Verified Reviews
                  </button>
                </>
              )}
              <button
                type="button"
                className="pdp-jump-pill"
                onClick={() => scrollToSection(similarRef)}
              >
                ✨ Similar Styles ({similarProducts.length})
              </button>
            </div>

            <hr className="pdp-divider" />

            {/* Flipkart / Amazon Pricing Block */}
            <div className="pdp-price-box">
              <div className="pdp-special-label">Special Price</div>
              <div className="pdp-price-inline">
                <span className="pdp-current-price">₹{sellingPrice.toFixed(2)}</span>
                {hasMrp && (
                  <span className="pdp-mrp-price">
                    M.R.P.: <del>₹{originalPrice.toFixed(2)}</del>
                  </span>
                )}
                {discountPercent > 0 && (
                  <span className="pdp-discount-badge">{discountPercent}% OFF</span>
                )}
              </div>
              {hasMrp && (
                <div className="pdp-savings">
                  You Save ₹{(originalPrice - sellingPrice).toFixed(2)} • Inclusive of all taxes
                </div>
              )}
            </div>

            {/* Available Offers (Flipkart / Amazon style) */}
            <div className="pdp-offers-box">
              <div className="pdp-offers-title">Available Offers</div>
              <ul className="pdp-offers-list">
                <li>
                  <span className="offer-tag">🏷️ Partner Offer</span>
                  <span>
                    Flat <b>10% OFF</b> on your first ShopKart order with code <code>FIRST10</code>
                  </span>
                  <button
                    type="button"
                    className="offer-copy-btn"
                    onClick={() => handleCopyCoupon('FIRST10')}
                  >
                    {copiedCode === 'FIRST10' ? 'Copied' : 'Copy'}
                  </button>
                </li>
                <li>
                  <span className="offer-tag">💳 Bank & UPI</span>
                  <span>Zero convenience fee on UPI, Cards & NetBanking via Razorpay</span>
                </li>
                <li>
                  <span className="offer-tag">🚚 Free Shipping</span>
                  <span>Free Express Delivery on orders of ₹999 or above</span>
                </li>
              </ul>
            </div>

            {/* Size Selector + Interactive Size Chart */}
            <div className="pdp-size-section">
              <div className="pdp-size-header">
                <div>
                  <strong>Size:</strong>{' '}
                  <span className="pdp-size-selected-label">
                    <b>{selectedSize}</b>
                  </span>
                </div>
                <button
                  type="button"
                  className="pdp-size-chart-toggle"
                  onClick={() => setShowSizeChart((prev) => !prev)}
                >
                  📏 {showSizeChart ? 'Hide Size Chart' : 'Size Chart'}
                </button>
              </div>
              <div className="pdp-size-options">
                {(product.sizes || ['XS', 'S', 'M', 'L', 'XL', 'XXL']).map((sz) => (
                  <button
                    key={sz}
                    type="button"
                    className={`size-btn ${selectedSize === sz ? 'selected' : ''}`}
                    onClick={() => setSelectedSize(sz)}
                  >
                    {sz}
                  </button>
                ))}
              </div>

              {showSizeChart && (
                <div className="pdp-size-chart-panel">
                  <div className="pdp-size-chart-head">
                    <strong>ShopKart Fit Guide ({product.categoryName})</strong>
                    <span>Measurements in inches (garment fit)</span>
                  </div>
                  <table className="pdp-size-chart-table">
                    <thead>
                      <tr>
                        <th>Size</th>
                        <th>Chest</th>
                        <th>Shoulder</th>
                        <th>Length</th>
                      </tr>
                    </thead>
                    <tbody>
                      {sizeChartRows.map((row) => (
                        <tr
                          key={row.size}
                          className={selectedSize === row.size ? 'active-size-row' : ''}
                          onClick={() => setSelectedSize(row.size)}
                        >
                          <td><strong>{row.size}</strong></td>
                          <td>{row.chest}</td>
                          <td>{row.shoulder}</td>
                          <td>{row.length}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            {/* Product-Page PIN Code Delivery Availability Check */}
            <div className="pdp-pincode-box">
              <div className="pdp-pincode-header">
                <strong>📍 Deliver to — Check PIN Code Availability</strong>
              </div>
              <div className="pdp-pincode-row">
                <input
                  type="text"
                  inputMode="numeric"
                  maxLength={6}
                  className="form-control"
                  placeholder="Enter 6-digit PIN code (e.g. 560001)"
                  value={pinCheckInput}
                  onChange={async (e) => {
                    const cleanPin = e.target.value.replace(/\D/g, '').slice(0, 6);
                    setPinCheckInput(cleanPin);
                    setSelectedDeliveryArea('');
                    if (cleanPin.length === 6) {
                      const res = await runDeliveryLookup(cleanPin, { force: true });
                      if (res?.status === 'SUCCESS' && res.areas?.length > 0) {
                        setSelectedDeliveryArea(res.areas[0]);
                      }
                    } else {
                      resetDeliveryLookup();
                    }
                  }}
                />
                <button
                  type="button"
                  className="btn btn-primary"
                  style={{ padding: '0.45rem 0.95rem', fontSize: '0.84rem', whiteSpace: 'nowrap' }}
                  disabled={pinChecking || pinCheckInput.length !== 6}
                  onClick={async () => {
                    const res = await runDeliveryLookup(pinCheckInput, { force: true });
                    if (res?.status === 'SUCCESS' && res.areas?.length > 0) {
                      setSelectedDeliveryArea(res.areas[0]);
                    }
                  }}
                >
                  {pinChecking ? 'Checking...' : 'Check'}
                </button>
              </div>

              {pinChecking && <div className="pin-status-text loading">Finding your area...</div>}
              {!pinChecking && deliveryPinError && (
                <div className="pin-status-text error">{deliveryPinError}</div>
              )}
              {!pinChecking && !deliveryPinError && deliveryLookupFallback && (
                <div className="pin-status-text manual">
                  ⚠️ {deliveryPinInfo} Delivery & manual address entry remain available at checkout.
                </div>
              )}
              {!pinChecking && deliveryLookupResult?.status === 'SUCCESS' && (
                <div className="pdp-pincode-result">
                  <div style={{ color: '#065f46', fontWeight: 600, fontSize: '0.85rem' }}>
                    ✓ Delivering to {deliveryLookupResult.district}, {deliveryLookupResult.state} (
                    {deliveryLookupResult.country || 'India'}) - {deliveryLookupResult.pinCode}
                  </div>
                  {deliveryAreas.length > 1 && (
                    <div style={{ marginTop: '0.45rem' }}>
                      <select
                        className="form-control"
                        style={{ padding: '0.35rem 0.6rem', fontSize: '0.82rem' }}
                        value={selectedDeliveryArea || deliveryAreas[0]}
                        onChange={(e) => setSelectedDeliveryArea(e.target.value)}
                      >
                        {deliveryAreas.map((areaName) => (
                          <option key={areaName} value={areaName}>
                            Area: {areaName}
                          </option>
                        ))}
                      </select>
                    </div>
                  )}
                  <div style={{ fontSize: '0.8rem', color: '#374151', marginTop: '0.35rem' }}>
                    Estimated Delivery by <b>{estDeliveryDate}</b> • Cash on Delivery available
                  </div>
                </div>
              )}
            </div>

            {/* Service & Seller Trust Badges */}
            <div className="pdp-trust-grid">
              <div className="trust-item">
                <span className="trust-icon">⚡</span>
                <div>
                  <strong>Express Delivery</strong>
                  <p>Delivered in 2–4 business days</p>
                </div>
              </div>
              <div className="trust-item">
                <span className="trust-icon">🔄</span>
                <div>
                  <strong>7 Days Replacement</strong>
                  <p>Easy doorstep return & exchange</p>
                </div>
              </div>
              <div className="trust-item">
                <span className="trust-icon">💵</span>
                <div>
                  <strong>Pay on Delivery</strong>
                  <p>COD, UPI & Card options</p>
                </div>
              </div>
            </div>

            {/* Product Highlights */}
            {product.highlights && product.highlights.length > 0 && (
              <div className="pdp-specs-box">
                <h4>About this item</h4>
                <ul>
                  {product.highlights.map((h, i) => (
                    <li key={i}>{h}</li>
                  ))}
                </ul>
              </div>
            )}

            {/* Specifications Table */}
            {product.specifications && (
              <div className="pdp-specs-box">
                <h4>Product Specifications</h4>
                <table className="pdp-specs-table">
                  <tbody>
                    {Object.entries(product.specifications).map(([key, val]) => (
                      <tr key={key}>
                        <td className="spec-label">{key}</td>
                        <td className="spec-value">{val}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {/* RIGHT COLUMN: Amazon-Style Sticky Buy Box */}
          <aside className="pdp-buy-box">
            <div className="pdp-buybox-price">₹{(sellingPrice * quantity).toFixed(2)}</div>
            <div className="pdp-buybox-delivery">
              {deliveryChargeFree ? (
                <span>
                  <strong style={{ color: '#047857' }}>FREE delivery</strong> by{' '}
                  <b>{estDeliveryDate}</b>
                </span>
              ) : (
                <span>
                  Delivery <b>₹79</b> by <b>{estDeliveryDate}</b> (Free over ₹999)
                </span>
              )}
            </div>

            {deliveryLookupResult?.status === 'SUCCESS' && (
              <div className="pdp-buybox-pin">
                📍 Deliver to {deliveryLookupResult.district} - {deliveryLookupResult.pinCode}
              </div>
            )}

            <div className="pdp-buybox-stock">
              {product.stock > 10 ? (
                <span className="in-stock-label">In Stock ({product.stock} available)</span>
              ) : product.stock > 0 ? (
                <span className="low-stock-label">
                  Hurry! Only {product.stock} left in stock
                </span>
              ) : (
                <span className="out-of-stock-label">Currently Out of Stock</span>
              )}
            </div>

            <div className="pdp-buybox-meta-row">
              <span>Selected Size:</span>
              <strong>{selectedSize}</strong>
            </div>

            <div className="pdp-buybox-qty">
              <label htmlFor="pdp-qty-select">Quantity:</label>
              <select
                id="pdp-qty-select"
                className="form-control"
                value={quantity}
                disabled={product.stock <= 0}
                onChange={(e) => setQuantity(Number(e.target.value))}
              >
                {Array.from({ length: maxBuyQty }, (_, i) => i + 1).map((n) => (
                  <option key={n} value={n}>
                    {n}
                  </option>
                ))}
              </select>
            </div>

            <div className="pdp-buybox-actions">
              <button
                type="button"
                className="btn pdp-amazon-cart-btn"
                onClick={handleAddToCartAction}
                disabled={product.stock <= 0}
              >
                🛒 Add to Cart
              </button>
              <button
                type="button"
                className="btn pdp-amazon-buy-btn"
                onClick={handleBuyNowAction}
                disabled={product.stock <= 0}
              >
                ⚡ Buy Now
              </button>
              <button
                type="button"
                className={`btn btn-outline pdp-wishlist-btn ${wishlisted ? 'wishlisted' : ''}`}
                onClick={handleWishlistAction}
              >
                {wishlisted ? '❤️ Saved in Wishlist' : '🤍 Add to Wishlist'}
              </button>
            </div>

            <div className="pdp-buybox-seller">
              <div>
                <span>Ships from</span>
                <strong>ShopKart</strong>
              </div>
              <div>
                <span>Sold by</span>
                <strong>ShopKart Verified Apparel</strong>
              </div>
              <div>
                <span>Payment</span>
                <strong>Secure OTP & Razorpay / COD</strong>
              </div>
            </div>
          </aside>
        </div>

        {/* FULL WIDTH SECTION 1: CUSTOMER RATINGS & REVIEWS */}
        <section ref={reviewsRef} className="pdp-section-card pdp-full-section">
          <div className="pdp-section-header">
            <div>
              <h3>Ratings & Customer Reviews</h3>
              <p>Verified buyer feedback, ratings breakdown, and customer experiences.</p>
            </div>
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => {
                if (!currentUser) {
                  setReviewSubmitMsg({
                    type: 'error',
                    text: 'Please sign in first to write a product review.',
                  });
                  return;
                }
                setShowReviewForm((prev) => !prev);
              }}
            >
              ✍️ {showReviewForm ? 'Cancel Review' : 'Write a Review'}
            </button>
          </div>

          {reviewSubmitMsg && (
            <div
              className={`pdp-review-alert ${reviewSubmitMsg.type === 'error' ? 'error' : 'success'}`}
            >
              <span>{reviewSubmitMsg.text}</span>
              {!currentUser && (
                <button
                  type="button"
                  className="btn btn-outline"
                  style={{ padding: '0.25rem 0.65rem', fontSize: '0.8rem' }}
                  onClick={() => navigateTo('login')}
                >
                  Sign In
                </button>
              )}
            </div>
          )}

          {showReviewForm && (
            <form onSubmit={handleReviewSubmit} className="review-form-box">
              <div className="form-group">
                <label className="form-label">Your Rating</label>
                <div className="star-picker">
                  {[1, 2, 3, 4, 5].map((star) => (
                    <button
                      key={star}
                      type="button"
                      className={`star-pick-btn ${reviewForm.rating >= star ? 'active' : ''}`}
                      onClick={() => setReviewForm({ ...reviewForm, rating: star })}
                    >
                      ★ {star}
                    </button>
                  ))}
                </div>
              </div>

              <div className="form-group">
                <label className="form-label">Review Headline</label>
                <input
                  type="text"
                  className="form-control"
                  placeholder="e.g. Great fabric quality and perfect fit!"
                  value={reviewForm.title}
                  onChange={(e) => setReviewForm({ ...reviewForm, title: e.target.value })}
                />
              </div>

              <div className="form-group">
                <label className="form-label">Your Review *</label>
                <textarea
                  className="form-control"
                  rows="3"
                  required
                  placeholder="Share details about sizing, comfort, stitching, or colour..."
                  value={reviewForm.comment}
                  onChange={(e) => setReviewForm({ ...reviewForm, comment: e.target.value })}
                ></textarea>
              </div>

              <button type="submit" className="btn btn-accent" disabled={submittingReview}>
                {submittingReview ? 'Submitting...' : 'Submit Review'}
              </button>
            </form>
          )}

          <div className="reviews-summary-grid">
            <div className="reviews-score-box">
              <div className="reviews-big-score">
                <span>{liveRating ? liveRating.toFixed(1) : '0.0'}</span>
                <span className="reviews-big-star">★</span>
              </div>
              <div className="reviews-total-label">
                {reviewData.totalReviews} {reviewData.totalReviews === 1 ? 'Review' : 'Reviews'}
              </div>
              <div className="reviews-sub-note">100% Authentic Buyer Feedback</div>
            </div>

            <div className="rating-bars-list">
              {[5, 4, 3, 2, 1].map((star) => {
                const count = Number(reviewData.breakdown?.[star] || 0);
                const pct =
                  reviewData.totalReviews > 0
                    ? Math.round((count / reviewData.totalReviews) * 100)
                    : 0;
                return (
                  <div key={star} className="rating-bar-row">
                    <span className="bar-star-label">{star} ★</span>
                    <div className="bar-track">
                      <div
                        className={`bar-fill ${star <= 2 ? 'bar-warn' : ''}`}
                        style={{ width: `${pct}%` }}
                      ></div>
                    </div>
                    <span className="bar-count-label">{count}</span>
                  </div>
                );
              })}
            </div>
          </div>

          <div className="review-filter-chips">
            {[
              { id: 'all', label: `All (${reviewData.totalReviews})` },
              { id: '5', label: '5 ★' },
              { id: '4', label: '4 ★' },
              { id: 'low', label: '3 ★ & Below' },
              { id: 'verified', label: '✓ Verified Buyers' },
            ].map((chip) => (
              <button
                key={chip.id}
                type="button"
                className={`review-chip ${reviewFilter === chip.id ? 'active' : ''}`}
                onClick={() => setReviewFilter(chip.id)}
              >
                {chip.label}
              </button>
            ))}
          </div>

          {reviewsLoading ? (
            <div style={{ padding: '1.5rem 0', color: '#6b7280' }}>Loading customer reviews...</div>
          ) : filteredReviews.length === 0 ? (
            <div
              style={{
                padding: '1.5rem',
                background: '#f9fafb',
                borderRadius: '10px',
                textAlign: 'center',
                color: '#6b7280',
              }}
            >
              No reviews match this filter yet. Be the first to review!
            </div>
          ) : (
            <div className="reviews-list">
              {filteredReviews.map((rev) => (
                <div key={rev.id} className="review-card">
                  <div className="review-card-top">
                    <div className="review-author-wrap">
                      <span className="review-avatar">
                        {(rev.reviewerName || 'U').charAt(0).toUpperCase()}
                      </span>
                      <div>
                        <div className="review-author-name">{rev.reviewerName}</div>
                        <div className="review-date">
                          {rev.createdAt
                            ? new Date(rev.createdAt).toLocaleDateString('en-IN', {
                                day: 'numeric',
                                month: 'short',
                                year: 'numeric',
                              })
                            : 'Recent'}
                        </div>
                      </div>
                    </div>

                    <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap' }}>
                      <span className={`card-star-badge ${rev.rating <= 2 ? 'badge-low' : ''}`}>
                        ★ {rev.rating}
                      </span>
                      {rev.verifiedPurchase && (
                        <span className="verified-buyer-pill">✓ Verified Buyer</span>
                      )}
                    </div>
                  </div>

                  {rev.title && <div className="review-title">{rev.title}</div>}
                  <p className="review-comment">{rev.comment}</p>

                  <div className="review-footer">
                    <button
                      type="button"
                      className={`helpful-btn ${helpfulClickedIds.includes(rev.id) ? 'clicked' : ''}`}
                      onClick={() => handleHelpfulClick(rev.id)}
                    >
                      👍 Helpful ({rev.helpfulCount || 0})
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>

        {/* FULL WIDTH SECTION 2: SIMILAR PRODUCTS */}
        {similarProducts.length > 0 && (
          <section ref={similarRef} className="pdp-section-card pdp-full-section">
            <div className="pdp-section-header">
              <div>
                <h3>Similar Products You May Like</h3>
                <p>More styles from {product.categoryName} & curated picks — click any item to view</p>
              </div>
            </div>

            <div className="similar-products-grid">
              {similarProducts.map((sim) => {
                const simImg = resolveProductImageUrl(sim.imageUrls?.[0] || '');
                const simPrice = Number(sim.price) || 0;
                const simMrp = Number(sim.originalPrice) || 0;
                const simDiscount = calculateDiscountPercent(simPrice, simMrp);

                return (
                  <div
                    key={sim.id}
                    className="similar-card"
                    onClick={() => onOpenProduct && onOpenProduct(sim)}
                  >
                    <div className="similar-img-wrap">
                      <img src={simImg} alt={sim.name} loading="lazy" onError={handleImageError} />
                    </div>
                    <div className="similar-card-body">
                      <span className="similar-cat-tag">{sim.categoryName}</span>
                      <h4 className="similar-title">{sim.name}</h4>
                      {sim.rating > 0 && (
                        <div className="similar-rating">
                          <span className="card-star-badge">★ {Number(sim.rating).toFixed(1)}</span>
                          <span style={{ fontSize: '0.72rem', color: '#6b7280' }}>
                            ({sim.reviewCount || 0})
                          </span>
                        </div>
                      )}
                      <div className="similar-pricing">
                        <strong>₹{simPrice.toFixed(0)}</strong>
                        {simMrp > simPrice && <del>₹{simMrp.toFixed(0)}</del>}
                        {simDiscount > 0 && <span className="similar-off">{simDiscount}% OFF</span>}
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          </section>
        )}

        {/* FULL WIDTH SECTION 3: RECENTLY VIEWED PRODUCTS */}
        {recentlyViewed.length > 0 && (
          <section className="pdp-section-card pdp-full-section">
            <div className="pdp-section-header">
              <div>
                <h3>Your Recently Viewed Items</h3>
                <p>Pick up right where you left off</p>
              </div>
            </div>

            <div className="similar-products-grid">
              {recentlyViewed.map((item) => {
                const itemImg = resolveProductImageUrl(item.imageUrls?.[0] || '');
                const itemPrice = Number(item.price) || 0;
                const itemMrp = Number(item.originalPrice) || 0;
                const itemDiscount = calculateDiscountPercent(itemPrice, itemMrp);

                return (
                  <div
                    key={item.id}
                    className="similar-card"
                    onClick={() => onOpenProduct && onOpenProduct(item)}
                  >
                    <div className="similar-img-wrap">
                      <img src={itemImg} alt={item.name} loading="lazy" onError={handleImageError} />
                    </div>
                    <div className="similar-card-body">
                      <span className="similar-cat-tag">{item.categoryName}</span>
                      <h4 className="similar-title">{item.name}</h4>
                      <div className="similar-pricing">
                        <strong>₹{itemPrice.toFixed(0)}</strong>
                        {itemMrp > itemPrice && <del>₹{itemMrp.toFixed(0)}</del>}
                        {itemDiscount > 0 && <span className="similar-off">{itemDiscount}% OFF</span>}
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          </section>
        )}
      </div>

      {/* MOBILE STICKY BOTTOM ACTION BAR (Flipkart / Amazon mobile app feel) */}
      <div className="pdp-mobile-sticky-bar">
        <div className="pdp-mobile-sticky-price">
          <strong>₹{sellingPrice.toFixed(0)}</strong>
          {hasMrp && <del>₹{originalPrice.toFixed(0)}</del>}
        </div>
        <button
          type="button"
          className="btn pdp-flipkart-cart-btn"
          onClick={handleAddToCartAction}
          disabled={product.stock <= 0}
        >
          Add to Cart
        </button>
        <button
          type="button"
          className="btn pdp-flipkart-buy-btn"
          onClick={handleBuyNowAction}
          disabled={product.stock <= 0}
        >
          Buy Now
        </button>
      </div>

      {/* FULLSCREEN IMAGE LIGHTBOX */}
      {lightboxOpen && (
        <div className="pdp-lightbox-overlay" onClick={() => setLightboxOpen(false)}>
          <div className="pdp-lightbox-inner" onClick={(e) => e.stopPropagation()}>
            <button
              type="button"
              className="pdp-lightbox-close"
              onClick={() => setLightboxOpen(false)}
              title="Close (Esc)"
            >
              &times;
            </button>

            <div className="pdp-lightbox-stage">
              {images.length > 1 && (
                <button
                  type="button"
                  className="pdp-arrow-btn pdp-arrow-left"
                  onClick={() =>
                    setSelectedImageIndex((prev) => (prev - 1 + images.length) % images.length)
                  }
                >
                  &#10094;
                </button>
              )}
              <img
                src={images[selectedImageIndex] || images[0]}
                alt={product.name}
                className="pdp-lightbox-img"
                onError={handleImageError}
              />
              {images.length > 1 && (
                <button
                  type="button"
                  className="pdp-arrow-btn pdp-arrow-right"
                  onClick={() => setSelectedImageIndex((prev) => (prev + 1) % images.length)}
                >
                  &#10095;
                </button>
              )}
            </div>

            <div className="pdp-lightbox-thumbs">
              {images.map((imgUrl, idx) => (
                <button
                  key={idx}
                  type="button"
                  className={`pdp-lightbox-thumb ${selectedImageIndex === idx ? 'active' : ''}`}
                  onClick={() => setSelectedImageIndex(idx)}
                >
                  <img src={imgUrl} alt={`View ${idx + 1}`} onError={handleImageError} />
                </button>
              ))}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
