import React, { useState, useEffect, useRef } from 'react';
import { apiRequest } from '../services/api';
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

export default function ProductDetailModal({
  product,
  isOpen,
  onClose,
  onAddToCart,
  onBuyNow,
  allProducts = [],
  onSelectProduct,
  currentUser,
  onRequireLogin,
  onReviewSubmitted,
  isWishlisted = false,
  onToggleWishlist,
}) {
  const modalBodyRef = useRef(null);
  const reviewsRef = useRef(null);
  const similarRef = useRef(null);

  const [selectedImageIndex, setSelectedImageIndex] = useState(0);
  const [selectedSize, setSelectedSize] = useState('M');
  const [quantity, setQuantity] = useState(1);
  const [addedToast, setAddedToast] = useState(false);

  // Reviews state
  const [reviewData, setReviewData] = useState({
    averageRating: 0,
    totalReviews: 0,
    breakdown: { 5: 0, 4: 0, 3: 0, 2: 0, 1: 0 },
    reviews: [],
  });
  const [reviewsLoading, setReviewsLoading] = useState(false);
  const [reviewFilter, setReviewFilter] = useState('all'); // 'all' | '5' | '4' | 'low' | 'verified'
  const [showReviewForm, setShowReviewForm] = useState(false);
  const [reviewForm, setReviewForm] = useState({ rating: 5, title: '', comment: '' });
  const [reviewSubmitMsg, setReviewSubmitMsg] = useState(null);
  const [submittingReview, setSubmittingReview] = useState(false);
  const [helpfulClickedIds, setHelpfulClickedIds] = useState([]);

  // Similar products state
  const [similarProducts, setSimilarProducts] = useState([]);

  // Product-page Delivery PIN Check state (shared PIN lookup hook)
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

  useEffect(() => {
    if (!isOpen || !product) return;

    setSelectedImageIndex(0);
    setQuantity(1);
    setReviewFilter('all');
    setShowReviewForm(false);
    setReviewSubmitMsg(null);
    setSelectedDeliveryArea('');
    if (product.sizes && product.sizes.length > 0) {
      setSelectedSize(product.sizes.includes('M') ? 'M' : product.sizes[0]);
    }

    // Smoothly scroll product view back to the top whenever a product opens or switches
    if (modalBodyRef.current) {
      modalBodyRef.current.scrollTo({ top: 0, behavior: 'smooth' });
    }

    async function loadExtras() {
      setReviewsLoading(true);
      const [revRes, simRes] = await Promise.all([
        apiRequest(`/api/products/${product.id}/reviews`),
        apiRequest(`/api/products/${product.id}/similar`),
      ]);

      if (revRes.ok && revRes.data) {
        setReviewData(revRes.data);
      }
      setReviewsLoading(false);

      if (simRes.ok && Array.isArray(simRes.data)) {
        setSimilarProducts(simRes.data);
      } else {
        const fallback = (allProducts || [])
          .filter((p) => p.id !== product.id)
          .sort((a, b) => (a.categoryName === product.categoryName ? -1 : 1))
          .slice(0, 6);
        setSimilarProducts(fallback);
      }
    }

    loadExtras();
  }, [isOpen, product?.id]);

  if (!isOpen || !product) return null;

  const images = product.imageUrls && product.imageUrls.length > 0
    ? product.imageUrls.map(resolveProductImageUrl)
    : [resolveProductImageUrl('')];

  const sellingPrice = Number(product.price) || 0;
  const originalPrice = Number(product.originalPrice) || 0;
  const hasMrp = originalPrice > sellingPrice && sellingPrice > 0;
  const discountPercent = calculateDiscountPercent(sellingPrice, originalPrice);

  const liveRating = reviewData.totalReviews > 0
    ? reviewData.averageRating
    : Number(product.rating) || 0;
  const liveReviewCount = reviewData.totalReviews > 0
    ? reviewData.totalReviews
    : Number(product.reviewCount) || 0;
  const hasRating = liveRating > 0;

  const handleAdd = () => {
    onAddToCart(product.id, quantity, selectedSize);
    setAddedToast(true);
    setTimeout(() => setAddedToast(false), 2500);
  };

  const handleBuy = () => {
    onBuyNow(product.id, quantity, selectedSize);
  };

  const nextImage = (e) => {
    e.stopPropagation();
    setSelectedImageIndex((prev) => (prev + 1) % images.length);
  };

  const prevImage = (e) => {
    e.stopPropagation();
    setSelectedImageIndex((prev) => (prev - 1 + images.length) % images.length);
  };

  const handleReviewSubmit = async (e) => {
    e.preventDefault();
    if (!currentUser) {
      if (onRequireLogin) onRequireLogin();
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
      setReviewForm({ rating: 5, title: '', comment: '' });
      setShowReviewForm(false);
      setReviewSubmitMsg({ type: 'success', text: 'Thank you! Your review has been published.' });
      if (onReviewSubmitted) {
        onReviewSubmitted(product.id, res.data.averageRating, res.data.totalReviews);
      }
    } else {
      setReviewSubmitMsg({ type: 'error', text: res.error || 'Could not submit review' });
    }
  };

  const handleHelpfulClick = async (reviewId) => {
    if (helpfulClickedIds.includes(reviewId)) return;
    setHelpfulClickedIds((prev) => [...prev, reviewId]);

    // Optimistic UI update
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

  return (
    <div className="modal-overlay" onClick={onClose}>
      <div
        ref={modalBodyRef}
        className="product-detail-modal-container"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Top Navigation Bar: Back + Breadcrumb + Close */}
        <div className="pdp-topbar">
          <button type="button" className="pdp-back-btn" onClick={onClose}>
            ← Back to Shop
          </button>
          <div className="pdp-breadcrumb">
            <span>Home</span> › <span>{product.categoryName}</span> › <b>{product.name}</b>
          </div>
          <button className="modal-close-icon pdp-close-inline" onClick={onClose} title="Close">
            &times;
          </button>
        </div>

        <div className="product-detail-grid">
          {/* Left Column: Image Gallery (Same Product, Multiple Angles) */}
          <div className="pdp-gallery">
            <div className="pdp-thumbnails">
              {images.map((imgUrl, idx) => (
                <div
                  key={idx}
                  className={`pdp-thumb-item ${selectedImageIndex === idx ? 'active' : ''}`}
                  onMouseEnter={() => setSelectedImageIndex(idx)}
                  onClick={() => setSelectedImageIndex(idx)}
                  title={ANGLE_LABELS[idx] || `Angle ${idx + 1}`}
                >
                  <img
                    src={imgUrl}
                    alt={ANGLE_LABELS[idx] || `Angle ${idx + 1}`}
                    onError={handleImageError}
                  />
                  <span className="pdp-thumb-caption">
                    {ANGLE_LABELS[idx] || `Angle ${idx + 1}`}
                  </span>
                </div>
              ))}
            </div>

            <div className="pdp-main-image-wrap">
              <img
                src={images[selectedImageIndex] || images[0]}
                alt={`${product.name} - ${ANGLE_LABELS[selectedImageIndex] || 'Angle'}`}
                className="pdp-main-image"
                onError={handleImageError}
              />

              {images.length > 1 && (
                <>
                  <button
                    type="button"
                    className="pdp-arrow-btn pdp-arrow-left"
                    onClick={prevImage}
                    title="Previous Angle"
                  >
                    &#10094;
                  </button>
                  <button
                    type="button"
                    className="pdp-arrow-btn pdp-arrow-right"
                    onClick={nextImage}
                    title="Next Angle"
                  >
                    &#10095;
                  </button>
                </>
              )}

              <div className="pdp-active-angle-badge">
                📷 {ANGLE_LABELS[selectedImageIndex] || `Angle ${selectedImageIndex + 1}`} ({selectedImageIndex + 1}/{images.length})
              </div>

              <span className="pdp-category-tag">{product.categoryName}</span>
              {onToggleWishlist && (
                <button
                  type="button"
                  className={`wishlist-heart-btn pdp-heart-overlay ${isWishlisted ? 'wishlisted' : ''}`}
                  title={isWishlisted ? 'Remove from Wishlist' : 'Save to Wishlist'}
                  onClick={(e) => {
                    e.stopPropagation();
                    onToggleWishlist(product.id);
                  }}
                >
                  <svg viewBox="0 0 24 24" width="20" height="20" fill={isWishlisted ? '#ef4444' : 'none'} stroke={isWishlisted ? '#ef4444' : '#374151'} strokeWidth="2">
                    <path d="M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5c0 3.78-3.4 6.86-8.55 11.54L12 21.35z" />
                  </svg>
                </button>
              )}
              <div className="pdp-zoom-hint">🔍 Roll over image to zoom</div>
            </div>
          </div>

          {/* Right Column: Product Information & E-Commerce Attributes */}
          <div className="pdp-info">
            <div className="pdp-brand-tag">SHOPKART ORIGINAL</div>
            <h1 className="pdp-title">{product.name}</h1>

            {/* Rating & Quick Jump Pills */}
            <div className="pdp-rating-row">
              {hasRating && (
                <>
                  <div className="pdp-rating-badge" onClick={() => scrollToSection(reviewsRef)} style={{ cursor: 'pointer' }}>
                    <span>★</span> {liveRating.toFixed(1)}
                  </div>
                  <span
                    className="pdp-review-count"
                    onClick={() => scrollToSection(reviewsRef)}
                    style={{ cursor: 'pointer', textDecoration: 'underline' }}
                  >
                    {liveReviewCount.toLocaleString()} Ratings & Reviews
                  </span>
                </>
              )}
              <span className="pdp-assured-badge">✓ Verified Quality</span>
            </div>

            {/* Quick Section Tabs (Flipkart / Amazon style jump) */}
            <div className="pdp-jump-links">
              <button type="button" className="pdp-jump-pill" onClick={() => scrollToSection(reviewsRef)}>
                ★ Customer Reviews ({reviewData.totalReviews})
              </button>
              <button type="button" className="pdp-jump-pill" onClick={() => scrollToSection(similarRef)}>
                ✨ Similar Products ({similarProducts.length})
              </button>
            </div>

            <hr className="pdp-divider" />

            {/* Price Box */}
            <div className="pdp-price-box">
              <div className="pdp-current-price">₹{sellingPrice.toFixed(2)}</div>
              {hasMrp && (
                <div className="pdp-mrp-price">
                  M.R.P.: <del>₹{originalPrice.toFixed(2)}</del>
                </div>
              )}
              {discountPercent > 0 && (
                <div className="pdp-savings">
                  You Save: ₹{(originalPrice - sellingPrice).toFixed(2)} ({discountPercent}% OFF)
                </div>
              )}
              <div className="pdp-tax-note">Inclusive of all taxes</div>
            </div>

            {/* Stock Availability */}
            <div className="pdp-stock-status">
              {product.stock > 0 ? (
                <span className="in-stock-label">
                  ● In Stock ({product.stock} units available)
                </span>
              ) : (
                <span className="out-of-stock-label">● Currently Out of Stock</span>
              )}
            </div>

            {/* Size Selector */}
            <div className="pdp-size-section">
              <div className="pdp-size-header">
                <strong>Select Size:</strong>
                <span className="pdp-size-selected-label">Selected: <b>{selectedSize}</b></span>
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
            </div>

            {/* Quantity Selector */}
            <div className="pdp-qty-section">
              <strong>Quantity:</strong>
              <div className="pdp-qty-controls">
                <button
                  type="button"
                  className="qty-btn"
                  onClick={() => setQuantity(Math.max(1, quantity - 1))}
                >
                  -
                </button>
                <span className="qty-value">{quantity}</span>
                <button
                  type="button"
                  className="qty-btn"
                  onClick={() => setQuantity(Math.min(product.stock, quantity + 1))}
                  disabled={quantity >= product.stock}
                >
                  +
                </button>
              </div>
            </div>

            {/* Action Buttons */}
            <div className="pdp-actions-row">
              <button
                type="button"
                className="btn btn-primary pdp-btn-cart"
                onClick={handleAdd}
                disabled={product.stock <= 0}
              >
                🛒 Add to Cart
              </button>
              <button
                type="button"
                className="btn btn-accent pdp-btn-buy"
                onClick={handleBuy}
                disabled={product.stock <= 0}
              >
                ⚡ Buy Now
              </button>
            </div>

            {onToggleWishlist && (
              <button
                type="button"
                className={`btn btn-outline btn-block pdp-wishlist-btn ${isWishlisted ? 'wishlisted' : ''}`}
                onClick={() => onToggleWishlist(product.id)}
              >
                {isWishlisted ? '❤️ Saved in Wishlist' : '🤍 Add to Wishlist'}
              </button>
            )}

            {addedToast && (
              <div className="pdp-success-alert">
                ✓ Added {quantity} item(s) (Size: {selectedSize}) to your cart!
              </div>
            )}

            {/* Product-Page PIN Code Delivery Availability Check */}
            <div className="pdp-pincode-box">
              <div className="pdp-pincode-header">
                <strong>📍 Check Delivery Availability</strong>
              </div>
              <div className="pdp-pincode-row">
                <input
                  type="text"
                  inputMode="numeric"
                  maxLength={6}
                  className="form-control"
                  placeholder="Enter 6-digit PIN code"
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
                  style={{ padding: '0.45rem 0.9rem', fontSize: '0.82rem', whiteSpace: 'nowrap' }}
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
              {!pinChecking && deliveryPinError && <div className="pin-status-text error">{deliveryPinError}</div>}
              {!pinChecking && !deliveryPinError && deliveryLookupFallback && (
                <div className="pin-status-text manual">
                  ⚠️ {deliveryPinInfo} Delivery & manual address entry remain available at checkout.
                </div>
              )}
              {!pinChecking && deliveryLookupResult?.status === 'SUCCESS' && (
                <div className="pdp-pincode-result">
                  <div style={{ color: '#065f46', fontWeight: 600, fontSize: '0.84rem' }}>
                    ✓ Delivering to {deliveryLookupResult.district}, {deliveryLookupResult.state} ({deliveryLookupResult.country || 'India'}) - {deliveryLookupResult.pinCode}
                  </div>
                  {deliveryAreas.length > 1 && (
                    <div style={{ marginTop: '0.4rem' }}>
                      <select
                        className="form-control"
                        style={{ padding: '0.35rem 0.6rem', fontSize: '0.8rem' }}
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
                  <div style={{ fontSize: '0.78rem', color: '#4b5563', marginTop: '0.3rem' }}>
                    Estimated Delivery in 4–5 business days • Cash on Delivery available
                  </div>
                </div>
              )}
            </div>

            {/* Service & Delivery Badges */}
            <div className="pdp-trust-grid">
              <div className="trust-item">
                <span className="trust-icon">⚡</span>
                <div>
                  <strong>Free Express Delivery</strong>
                  <p>Order today for delivery in 2-3 business days</p>
                </div>
              </div>
              <div className="trust-item">
                <span className="trust-icon">🔄</span>
                <div>
                  <strong>7 Days Easy Return</strong>
                  <p>Hassle-free replacement & doorstep pickup</p>
                </div>
              </div>
              <div className="trust-item">
                <span className="trust-icon">🛡️</span>
                <div>
                  <strong>100% Genuine Apparel</strong>
                  <p>Sourced directly from verified master weavers</p>
                </div>
              </div>
            </div>

            {/* Product Highlights */}
            {product.highlights && product.highlights.length > 0 && (
              <div className="pdp-specs-box">
                <h4>Product Highlights</h4>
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
                <h4>Product Details & Specifications</h4>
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
        </div>

        {/* ============================================================
            SCROLL SECTION 1: RATINGS & CUSTOMER REVIEWS (Flipkart/Amazon/Meesho Style)
            ============================================================ */}
        <section ref={reviewsRef} className="pdp-section-card">
          <div className="pdp-section-header">
            <div>
              <h3>Ratings & Customer Reviews</h3>
              <p>Check verified buyer feedback or share your experience with this style.</p>
            </div>
            <button
              type="button"
              className="btn btn-primary"
              onClick={() => {
                if (!currentUser) {
                  setReviewSubmitMsg({ type: 'error', text: 'Please sign in first to write a product review.' });
                  return;
                }
                setShowReviewForm((prev) => !prev);
              }}
            >
              ✍️ {showReviewForm ? 'Cancel Review' : 'Write a Review'}
            </button>
          </div>

          {reviewSubmitMsg && (
            <div className={`pdp-review-alert ${reviewSubmitMsg.type === 'error' ? 'error' : 'success'}`}>
              <span>{reviewSubmitMsg.text}</span>
              {!currentUser && onRequireLogin && (
                <button type="button" className="btn btn-outline" style={{ padding: '0.25rem 0.65rem', fontSize: '0.8rem' }} onClick={onRequireLogin}>
                  Sign In
                </button>
              )}
            </div>
          )}

          {/* Write a Review Form */}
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

          {/* Rating Breakdown & Score */}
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
                const pct = reviewData.totalReviews > 0 ? Math.round((count / reviewData.totalReviews) * 100) : 0;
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

          {/* Filter Chips */}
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

          {/* Reviews List */}
          {reviewsLoading ? (
            <div style={{ padding: '1.5rem 0', color: '#6b7280' }}>Loading customer reviews...</div>
          ) : filteredReviews.length === 0 ? (
            <div style={{ padding: '1.5rem', background: '#f9fafb', borderRadius: '10px', textAlign: 'center', color: '#6b7280' }}>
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
                            ? new Date(rev.createdAt).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })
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

        {/* ============================================================
            SCROLL SECTION 2: SIMILAR PRODUCTS (Flipkart / Meesho / Amazon)
            ============================================================ */}
        {similarProducts.length > 0 && (
          <section ref={similarRef} className="pdp-section-card">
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
                    onClick={() => onSelectProduct && onSelectProduct(sim)}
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
                        {simMrp > simPrice && (
                          <del>₹{simMrp.toFixed(0)}</del>
                        )}
                        {simDiscount > 0 && (
                          <span className="similar-off">{simDiscount}% OFF</span>
                        )}
                      </div>
                    </div>
                  </div>
                );
              })}
            </div>
          </section>
        )}
      </div>
    </div>
  );
}
