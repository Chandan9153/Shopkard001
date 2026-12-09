import React, { useState, useEffect, useMemo } from 'react';
import ProductCard from '../components/ProductCard';
import FilterSidebar from '../components/FilterSidebar';
import { apiRequest } from '../services/api';
import { useCart } from '../context/CartContext';
import { useAuth } from '../context/AuthContext';
import { useWishlist } from '../context/WishlistContext';
import { calculateDiscountPercent, handleImageError } from '../utils/productImage';

const HERO_FASHION_IMAGE =
  'https://images.unsplash.com/photo-1490481651871-ab68de25d43d?auto=format&fit=crop&w=900&q=85';

const CATEGORY_ORDER = [
  'Men',
  'Women',
  'Kids',
  'Ethnic Wear',
  'Hoodies & Tees',
  'Winter Wear',
];

const DEFAULT_FILTERS = {
  subTypes: [],
  genders: [],
  sizes: [],
  occasions: [],
  fits: [],
  minPrice: 0,
  maxPrice: 8000,
  minRating: 0,
  minDiscount: 0,
  assuredOnly: false,
  couponEligible: false,
  specialPriceOnly: false,
  inStockOnly: false,
};

function getProductAttributes(product) {
  const text = `${product.name || ''} ${product.description || ''} ${product.categoryName || ''}`.toLowerCase();
  const cat = product.categoryName || '';

  let subType = 'Topwear';
  if (text.includes('trouser') || text.includes('chino') || text.includes('jogger')) {
    subType = 'Bottomwear';
  } else if (text.includes('dress') || text.includes('frock') || text.includes('anarkali') || text.includes('overalls') || text.includes('co-ord') || text.includes('kurta set')) {
    subType = 'Dresses & Sets';
  }

  const genders = [];
  if (cat === 'Kids') {
    genders.push('Kids');
  } else if (cat === 'Men') {
    genders.push('Men');
  } else if (cat === 'Women') {
    genders.push('Women');
  } else if (text.includes('anarkali')) {
    genders.push('Women');
  } else if (text.includes('kurta')) {
    genders.push('Men');
  } else {
    genders.push('Men', 'Women');
  }

  const occasions = [];
  if (cat === 'Ethnic Wear' || text.includes('festive') || text.includes('party') || text.includes('anarkali') || text.includes('kurta')) {
    occasions.push('Festive');
  }
  if (cat === 'Winter Wear' || text.includes('winter') || text.includes('puffer') || text.includes('trench') || text.includes('hoodie')) {
    occasions.push('Winter');
  }
  if (text.includes('oxford') || text.includes('chino') || text.includes('tailored') || text.includes('satin') || text.includes('trench')) {
    occasions.push('Smart / Formal');
  }
  if (occasions.length === 0 || text.includes('casual') || text.includes('streetwear') || text.includes('tee') || text.includes('denim') || text.includes('playtime')) {
    occasions.push('Casual');
  }

  const fits = [];
  if (text.includes('slim') || text.includes('tapered')) {
    fits.push('Slim Fit');
  } else if (text.includes('oversized') || text.includes('relaxed') || text.includes('wide leg') || text.includes('flared') || text.includes('wrap')) {
    fits.push('Oversized / Relaxed');
  } else {
    fits.push('Regular Fit');
  }

  return { subType, genders, occasions, fits };
}

export default function HomePage({ selectedCategory, onSelectCategory, onOpenProduct, navigateTo }) {
  const { currentUser } = useAuth();
  const { addToCart } = useCart();
  const { isWishlisted, toggleWishlist } = useWishlist();
  const [categories, setCategories] = useState([]);
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [toastMessage, setToastMessage] = useState(null);

  // Flipkart-style filter, search, sort & mobile drawer state
  const [filters, setFilters] = useState(DEFAULT_FILTERS);
  const [searchTerm, setSearchTerm] = useState('');
  const [sortBy, setSortBy] = useState('relevance');
  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false);
  const [desktopFiltersVisible, setDesktopFiltersVisible] = useState(true);
  const [visibleCount, setVisibleCount] = useState(24);

  const showNotification = (msg) => {
    setToastMessage(msg);
    setTimeout(() => setToastMessage(null), 3500);
  };

  useEffect(() => {
    async function fetchCategories() {
      const res = await apiRequest('/api/categories');
      if (res.ok && res.data) {
        setCategories(res.data);
      }
    }
    fetchCategories();
  }, []);

  useEffect(() => {
    async function fetchProducts() {
      setLoading(true);
      let endpoint = '/api/products';
      if (selectedCategory && selectedCategory !== 'All') {
        endpoint += `?category=${encodeURIComponent(selectedCategory)}`;
      }
      const res = await apiRequest(endpoint);
      if (res.ok && res.data) {
        const fetched = res.data.products || [];
        const filtered =
          selectedCategory && selectedCategory !== 'All'
            ? fetched.filter((p) => p.categoryName === selectedCategory)
            : fetched;
        setProducts(filtered);
      } else {
        setProducts([]);
      }
      setLoading(false);
    }
    fetchProducts();
  }, [selectedCategory]);

  const orderedCategories = useMemo(() => {
    const byName = new Map(categories.map((c) => [c.categoryName, c]));
    const ordered = CATEGORY_ORDER.map((name, idx) => byName.get(name) || { categoryId: `cat-${idx}`, categoryName: name });
    const extras = categories.filter((c) => !CATEGORY_ORDER.includes(c.categoryName));
    return [...ordered, ...extras];
  }, [categories]);

  const activeFilterCount = useMemo(() => {
    let count = 0;
    if (selectedCategory !== 'All') count++;
    if (searchTerm.trim()) count++;
    count += (filters.subTypes || []).length;
    count += (filters.genders || []).length;
    count += (filters.sizes || []).length;
    count += (filters.occasions || []).length;
    count += (filters.fits || []).length;
    if (filters.minPrice > 0 || filters.maxPrice < 8000) count++;
    if (filters.minRating > 0) count++;
    if (filters.minDiscount > 0) count++;
    if (filters.assuredOnly) count++;
    if (filters.couponEligible) count++;
    if (filters.specialPriceOnly) count++;
    if (filters.inStockOnly) count++;
    return count;
  }, [filters, selectedCategory, searchTerm]);

  const displayedProducts = useMemo(() => {
    const q = searchTerm.trim().toLowerCase();

    const filtered = products.filter((p) => {
      const price = Number(p.price) || 0;
      const discount = calculateDiscountPercent(p.price, p.originalPrice);
      const rating = Number(p.rating) || 0;
      const attrs = getProductAttributes(p);

      if (q) {
        const haystack = `${p.name} ${p.description} ${p.categoryName}`.toLowerCase();
        if (!haystack.includes(q)) return false;
      }

      if (filters.subTypes.length > 0 && !filters.subTypes.includes(attrs.subType)) {
        return false;
      }

      if (filters.genders.length > 0 && !filters.genders.some((g) => attrs.genders.includes(g))) {
        return false;
      }

      if (filters.sizes.length > 0) {
        const pSizes = p.sizes || [];
        if (!filters.sizes.some((sz) => pSizes.includes(sz))) return false;
      }

      if (filters.occasions.length > 0 && !filters.occasions.some((o) => attrs.occasions.includes(o))) {
        return false;
      }

      if (filters.fits.length > 0 && !filters.fits.some((f) => attrs.fits.includes(f))) {
        return false;
      }

      if (price < filters.minPrice) return false;
      if (filters.maxPrice < 8000 && price > filters.maxPrice) return false;

      if (filters.minRating > 0 && rating < filters.minRating) return false;
      if (filters.minDiscount > 0 && discount < filters.minDiscount) return false;
      if (filters.assuredOnly && (rating < 4.0 || (p.stock || 0) <= 0)) return false;
      if (filters.couponEligible && price < 999) return false;
      if (filters.specialPriceOnly && discount <= 0) return false;
      if (filters.inStockOnly && (p.stock || 0) <= 0) return false;

      return true;
    });

    const sorted = [...filtered];
    if (sortBy === 'price-asc') {
      sorted.sort((a, b) => Number(a.price) - Number(b.price));
    } else if (sortBy === 'price-desc') {
      sorted.sort((a, b) => Number(b.price) - Number(a.price));
    } else if (sortBy === 'rating') {
      sorted.sort((a, b) => (Number(b.rating) || 0) - (Number(a.rating) || 0));
    } else if (sortBy === 'discount') {
      sorted.sort(
        (a, b) =>
          calculateDiscountPercent(b.price, b.originalPrice) -
          calculateDiscountPercent(a.price, a.originalPrice)
      );
    }

    return sorted;
  }, [products, filters, searchTerm, sortBy]);

  useEffect(() => {
    setVisibleCount(24);
  }, [selectedCategory, searchTerm, sortBy, filters]);

  const visibleProducts = displayedProducts.slice(0, visibleCount);

  const handleClearAllFilters = () => {
    setFilters(DEFAULT_FILTERS);
    setSearchTerm('');
    setSortBy('relevance');
    onSelectCategory('All');
  };

  const handleAddToCart = async (productId, qty = 1, size = null) => {
    if (!currentUser) {
      showNotification('Please sign in to add items to your shopping bag');
      navigateTo('login');
      return;
    }
    const res = await addToCart(productId, qty, size);
    if (res.success) {
      showNotification(`Added to bag${size ? ` (Size: ${size})` : ''}!`);
    } else {
      showNotification(res.error || 'Failed to add item');
    }
  };

  const handleBuyNow = async (productId, qty = 1, size = null) => {
    if (!currentUser) {
      showNotification('Please sign in to checkout');
      navigateTo('login');
      return;
    }
    const res = await addToCart(productId, qty, size);
    if (res.success) {
      navigateTo('cart');
    } else {
      showNotification(res.error || 'Failed to add item');
    }
  };

  const handleToggleWishlist = async (productId) => {
    const res = await toggleWishlist(productId);
    if (res.requiresAuth) {
      showNotification('Please sign in to save items to your Wishlist');
      navigateTo('login');
      return;
    }
    if (res.success) {
      showNotification(res.wishlisted ? 'Added to Wishlist ❤️' : 'Removed from Wishlist');
    } else {
      showNotification(res.error || 'Could not update wishlist');
    }
  };

  return (
    <div>
      {toastMessage && (
        <div className="toast-container">
          <div className="toast toast-success">{toastMessage}</div>
        </div>
      )}

      {/* Hero Banner */}
      <div className="hero-banner">
        <div className="hero-content">
          <span className="badge" style={{ background: '#b45309', marginBottom: '0.75rem' }}>
            NEW SEASON 2026
          </span>
          <h1>New Styles for Every Day</h1>
          <p>
            Shop men's and women's fashion with clear prices, sizes, ratings, and fabric details. Click any product to see more photos and details.
          </p>
          <button className="btn btn-accent" onClick={() => onSelectCategory('All')}>
            Shop The Collection
          </button>
        </div>

        <div className="hero-visual">
          <img
            src={HERO_FASHION_IMAGE}
            alt="Curated fashion apparel collection"
            onError={handleImageError}
          />
        </div>
      </div>

      {/* Category Navigation Bar */}
      <div className="category-bar-wrapper">
        <div className="category-nav">
          <button
            className={`category-tab ${selectedCategory === 'All' ? 'active' : ''}`}
            onClick={() => onSelectCategory('All')}
          >
            All
          </button>
          {orderedCategories.map((cat) => (
            <button
              key={cat.categoryId}
              className={`category-tab ${selectedCategory === cat.categoryName ? 'active' : ''}`}
              onClick={() => onSelectCategory(cat.categoryName)}
            >
              {cat.categoryName}
            </button>
          ))}
        </div>
      </div>

      {/* Flipkart-Style Two-Column Shop Layout: Left Filters Sidebar + Right Products Area */}
      <div className={`shop-layout ${desktopFiltersVisible ? '' : 'filters-minimized'}`}>
        {mobileFiltersOpen && (
          <div className="fk-mobile-backdrop" onClick={() => setMobileFiltersOpen(false)} />
        )}

        <FilterSidebar
          filters={filters}
          onChangeFilters={setFilters}
          onClearAll={handleClearAllFilters}
          activeFilterCount={activeFilterCount}
          mobileOpen={mobileFiltersOpen}
          onCloseMobile={() => setMobileFiltersOpen(false)}
          onMinimizeDesktop={() => setDesktopFiltersVisible(false)}
        />

        <div className="shop-main-panel">
          {/* Search, Count, Filter Toggle & Sort Bar */}
          <div className="shop-toolbar">
            <div className="shop-search-box">
              <span>🔍</span>
              <input
                type="text"
                placeholder="Search products by name, fabric, or style..."
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
              />
              {searchTerm && (
                <button
                  type="button"
                  className="shop-search-clear"
                  onClick={() => setSearchTerm('')}
                  title="Clear search"
                >
                  ✕
                </button>
              )}
            </div>

            <div className="shop-toolbar-right">
              <button
                type="button"
                className="btn btn-outline fk-desktop-filter-trigger"
                onClick={() => setDesktopFiltersVisible((prev) => !prev)}
              >
                {desktopFiltersVisible ? '« Hide Filters' : `⚙️ Show Filters${activeFilterCount > 0 ? ` (${activeFilterCount})` : ''}`}
              </button>

              <button
                type="button"
                className="btn btn-outline fk-mobile-filter-trigger"
                onClick={() => setMobileFiltersOpen(true)}
              >
                ⚙️ Filters {activeFilterCount > 0 ? `(${activeFilterCount})` : ''}
              </button>

              <span className="shop-results-count">
                Showing <b>{displayedProducts.length}</b> of {products.length} styles
              </span>

              <select
                className="shop-sort-select"
                value={sortBy}
                onChange={(e) => setSortBy(e.target.value)}
                aria-label="Sort products"
              >
                <option value="relevance">Sort: Relevance</option>
                <option value="price-asc">Price: Low to High</option>
                <option value="price-desc">Price: High to Low</option>
                <option value="rating">Customer Rating</option>
                <option value="discount">Discount</option>
              </select>
            </div>
          </div>

          {/* Active Filter Pills Summary */}
          {activeFilterCount > 0 && (
            <div className="active-filter-bar">
              {selectedCategory !== 'All' && (
                <button type="button" className="active-filter-chip" onClick={() => onSelectCategory('All')}>
                  Category: {selectedCategory} ✕
                </button>
              )}
              {(filters.minPrice > 0 || filters.maxPrice < 8000) && (
                <button
                  type="button"
                  className="active-filter-chip"
                  onClick={() => setFilters({ ...filters, minPrice: 0, maxPrice: 8000 })}
                >
                  ₹{filters.minPrice} – {filters.maxPrice >= 8000 ? '₹8000+' : `₹${filters.maxPrice}`} ✕
                </button>
              )}
              {filters.minRating > 0 && (
                <button
                  type="button"
                  className="active-filter-chip"
                  onClick={() => setFilters({ ...filters, minRating: 0 })}
                >
                  {filters.minRating}★ &amp; above ✕
                </button>
              )}
              {filters.minDiscount > 0 && (
                <button
                  type="button"
                  className="active-filter-chip"
                  onClick={() => setFilters({ ...filters, minDiscount: 0 })}
                >
                  {filters.minDiscount}%+ OFF ✕
                </button>
              )}
              {filters.assuredOnly && (
                <button
                  type="button"
                  className="active-filter-chip"
                  onClick={() => setFilters({ ...filters, assuredOnly: false })}
                >
                  Shopkart Assured ✕
                </button>
              )}
              {filters.couponEligible && (
                <button
                  type="button"
                  className="active-filter-chip"
                  onClick={() => setFilters({ ...filters, couponEligible: false })}
                >
                  Coupon Eligible ✕
                </button>
              )}
              <button type="button" className="fk-clear-inline-btn" onClick={handleClearAllFilters}>
                Clear all filters
              </button>
            </div>
          )}

          {/* Products Grid */}
          {loading ? (
            <div style={{ textAlign: 'center', padding: '4rem' }}>Loading collection...</div>
          ) : displayedProducts.length === 0 ? (
            <div className="empty-state">
              <div className="empty-icon">🏷️</div>
              <h3>No matching products found</h3>
              <p>Try clearing one or more filters or searching for another style.</p>
              <button className="btn btn-outline" onClick={handleClearAllFilters}>
                Reset All Filters
              </button>
            </div>
          ) : (
            <>
              <div className="products-grid">
                {visibleProducts.map((product) => (
                  <ProductCard
                    key={product.id}
                    product={product}
                    onAddToCart={(id) => handleAddToCart(id, 1)}
                    onBuyNow={(id) => handleBuyNow(id, 1)}
                    onProductClick={(p) => onOpenProduct && onOpenProduct(p)}
                    isWishlisted={isWishlisted(product.id)}
                    onToggleWishlist={handleToggleWishlist}
                  />
                ))}
              </div>

              {visibleCount < displayedProducts.length && (
                <div className="load-more-bar">
                  <span className="load-more-text">
                    Showing <b>{visibleProducts.length}</b> of <b>{displayedProducts.length}</b> products
                  </span>
                  <div style={{ display: 'flex', gap: '0.75rem', justifyContent: 'center', flexWrap: 'wrap' }}>
                    <button
                      type="button"
                      className="btn btn-primary"
                      onClick={() => setVisibleCount((prev) => prev + 24)}
                    >
                      Load More (+{Math.min(24, displayedProducts.length - visibleCount)})
                    </button>
                    <button
                      type="button"
                      className="btn btn-outline"
                      onClick={() => setVisibleCount(displayedProducts.length)}
                    >
                      Show All ({displayedProducts.length})
                    </button>
                  </div>
                </div>
              )}
            </>
          )}
        </div>
      </div>
    </div>
  );
}
