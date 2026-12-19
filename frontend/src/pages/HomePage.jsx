import React, { useState, useEffect, useMemo } from 'react';
import ProductCard from '../components/ProductCard';
import FilterSidebar from '../components/FilterSidebar';
import { apiRequest } from '../services/api';
import { useCart } from '../context/CartContext';
import { useAuth } from '../context/AuthContext';
import { useWishlist } from '../context/WishlistContext';
import { calculateDiscountPercent, handleImageError, resolveProductImageUrl } from '../utils/productImage';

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

const CATEGORY_THUMBNAILS = {
  All: 'https://images.unsplash.com/photo-1441986300917-64674bd600d8?auto=format&fit=crop&w=240&q=80',
  Men: 'https://images.unsplash.com/photo-1596755094514-f87e34085b2c?auto=format&fit=crop&w=240&q=80',
  Women: 'https://images.unsplash.com/photo-1572804013309-59a88b7e92f1?auto=format&fit=crop&w=240&q=80',
  Kids: 'https://images.unsplash.com/photo-1519238263530-99bdd11df2ea?auto=format&fit=crop&w=240&q=80',
  'Ethnic Wear': 'https://images.unsplash.com/photo-1583391733956-3750e0ff4e8b?auto=format&fit=crop&w=240&q=80',
  'Hoodies & Tees': 'https://images.unsplash.com/photo-1556905055-8f358a7a47b2?auto=format&fit=crop&w=240&q=80',
  'Winter Wear': 'https://images.unsplash.com/photo-1544441893-675973e31985?auto=format&fit=crop&w=240&q=80',
};

const SHOPKART_POSTERS = [
  {
    id: 0,
    tabLabel: 'Grand Fashion Sale',
    badge: 'SHOPKART GRAND SALE 2026',
    promoChip: '🔥 UP TO 50% OFF',
    title: 'Style That Moves With You',
    subtitle: 'Curated shirts, dresses, ethnic sets & hoodies with live size stock and fast delivery.',
    ctaLabel: 'Explore All Styles →',
    secondaryLabel: '💸 Under ₹999 Steals',
    categoryTarget: 'All',
    minDiscount: 0,
    maxPrice: 8000,
    themeClass: 'sk-poster-theme-0',
  },
  {
    id: 1,
    tabLabel: 'Festive & Ethnic',
    badge: 'SHOPKART FESTIVE EDIT',
    promoChip: '✨ FLAT 40%+ OFF',
    title: 'Festive Grace, Woven Fresh',
    subtitle: 'Breathable Chanderi, Chikankari & silk weaves made for every celebration.',
    ctaLabel: 'Shop Ethnic Wear →',
    secondaryLabel: '🎟️ Extra 20% Off (ORDER20)',
    categoryTarget: 'Ethnic Wear',
    minDiscount: 0,
    maxPrice: 8000,
    themeClass: 'sk-poster-theme-1',
  },
  {
    id: 2,
    tabLabel: 'Streetwear Drop',
    badge: 'NEW SEASON STREETWEAR',
    promoChip: '⚡ 450 GSM TERRY',
    title: 'Heavyweight Street, Clean Fit',
    subtitle: 'Oversized French Terry hoodies, box tees & utility cargos built for daily wear.',
    ctaLabel: 'Shop Hoodies & Tees →',
    secondaryLabel: '💸 Under ₹999 Steals',
    categoryTarget: 'Hoodies & Tees',
    minDiscount: 0,
    maxPrice: 8000,
    themeClass: 'sk-poster-theme-2',
  },
  {
    id: 3,
    tabLabel: 'Menswear & Winter',
    badge: 'WORKWEAR & WINTER',
    promoChip: '🧥 FROM ₹899',
    title: 'Sharp Cuts & Warm Layers',
    subtitle: 'Crisp cotton Oxfords, stretch chinos & insulated winter jackets for every day.',
    ctaLabel: 'Shop Men & Winter →',
    secondaryLabel: '🔥 40%+ OFF Steals',
    categoryTarget: 'Men',
    minDiscount: 0,
    maxPrice: 8000,
    themeClass: 'sk-poster-theme-3',
  },
];

function getSecondsToMidnight() {
  const now = new Date();
  const midnight = new Date(now);
  midnight.setHours(23, 59, 59, 999);
  return Math.max(0, Math.floor((midnight.getTime() - now.getTime()) / 1000));
}

function formatCountdown(totalSecs) {
  const hrs = String(Math.floor(totalSecs / 3600)).padStart(2, '0');
  const mins = String(Math.floor((totalSecs % 3600) / 60)).padStart(2, '0');
  const secs = String(totalSecs % 60).padStart(2, '0');
  return `${hrs}h : ${mins}m : ${secs}s`;
}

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

export default function HomePage({
  selectedCategory,
  onSelectCategory,
  onOpenProduct,
  navigateTo,
  externalSearchQuery = '',
  onSyncSearchQuery,
}) {
  const { currentUser } = useAuth();
  const { addToCart } = useCart();
  const { isWishlisted, toggleWishlist } = useWishlist();
  const [categories, setCategories] = useState([]);
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [productsLoadError, setProductsLoadError] = useState(false);
  const [reloadNonce, setReloadNonce] = useState(0);
  const [toastMessage, setToastMessage] = useState(null);

  // Storefront filter, search, sort & mobile drawer state
  const [filters, setFilters] = useState(DEFAULT_FILTERS);
  const [searchTerm, setSearchTerm] = useState(externalSearchQuery || '');
  const [sortBy, setSortBy] = useState('relevance');
  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false);
  const [desktopFiltersVisible, setDesktopFiltersVisible] = useState(false);
  const [visibleCount, setVisibleCount] = useState(24);
  const [heroIndex, setHeroIndex] = useState(0);
  const [heroPaused, setHeroPaused] = useState(false);
  const [recentlyViewed, setRecentlyViewed] = useState([]);
  const [dealSecondsLeft, setDealSecondsLeft] = useState(getSecondsToMidnight);

  useEffect(() => {
    const t = setInterval(() => setDealSecondsLeft(getSecondsToMidnight()), 1000);
    return () => clearInterval(t);
  }, []);

  useEffect(() => {
    setSearchTerm(externalSearchQuery || '');
  }, [externalSearchQuery]);

  useEffect(() => {
    try {
      const saved = JSON.parse(localStorage.getItem('shopkart_recently_viewed') || '[]');
      if (Array.isArray(saved)) setRecentlyViewed(saved.slice(0, 6));
    } catch {
      setRecentlyViewed([]);
    }
  }, []);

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
      setProductsLoadError(false);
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
        setProductsLoadError(true);
      }
      setLoading(false);
    }
    fetchProducts();
  }, [selectedCategory, reloadNonce]);

  const orderedCategories = useMemo(() => {
    const byName = new Map(categories.map((c) => [c.categoryName, c]));
    const ordered = CATEGORY_ORDER.map((name, idx) => byName.get(name) || { categoryId: `cat-${idx}`, categoryName: name });
    const extras = categories.filter((c) => !CATEGORY_ORDER.includes(c.categoryName));
    return [...ordered, ...extras];
  }, [categories]);

  // Curated rotating New Season hero spotlight: prioritizes Saree, Trending Men, Women, Ethnic, Streetwear & Winter with unique images
  const heroProducts = useMemo(() => {
    const inStock = products.filter((p) => Number(p.stock) > 0);
    const pool = inStock.length > 0 ? inStock : products;
    if (pool.length === 0) return [];

    const getPrimaryImg = (p) =>
      resolveProductImageUrl(p.imageUrls?.[0] || p.images?.[0] || p.imageUrl || '');
    const getBaseImgKey = (url) => (url || '').split('?')[0];

    const picked = [];
    const seenIds = new Set();
    const seenImages = new Set();

    const tryAdd = (matcher) => {
      const candidate = pool.find((p) => {
        const pid = p.id ?? p.productId;
        if (seenIds.has(pid)) return false;
        const imgKey = getBaseImgKey(getPrimaryImg(p));
        if (!imgKey || seenImages.has(imgKey)) return false;
        return matcher(p);
      });
      if (candidate) {
        const pid = candidate.id ?? candidate.productId;
        seenIds.add(pid);
        seenImages.add(getBaseImgKey(getPrimaryImg(candidate)));
        picked.push(candidate);
      }
    };

    tryAdd((p) => (p.name || '').toLowerCase().includes('saree'));
    tryAdd((p) => p.categoryName === 'Men' && (p.name || '').toLowerCase().includes('jacket'));
    tryAdd((p) => p.categoryName === 'Women');
    tryAdd((p) => p.categoryName === 'Men');
    tryAdd((p) => p.categoryName === 'Ethnic Wear');
    tryAdd((p) => p.categoryName === 'Hoodies & Tees');
    tryAdd((p) => p.categoryName === 'Winter Wear');

    // Fill remaining up to 6 with diverse unique images
    for (const p of pool) {
      if (picked.length >= 6) break;
      tryAdd(() => true);
    }
    return picked;
  }, [products]);

  useEffect(() => {
    setHeroIndex(0);
  }, [heroProducts.length]);

  useEffect(() => {
    if (heroProducts.length <= 1 || heroPaused) return undefined;
    const timer = setInterval(() => {
      setHeroIndex((prev) => (prev + 1) % heroProducts.length);
    }, 2800);
    return () => clearInterval(timer);
  }, [heroProducts.length, heroPaused]);

  const activePoster = SHOPKART_POSTERS[heroIndex % SHOPKART_POSTERS.length];

  const activeHeroProduct = heroProducts.length > 0 ? heroProducts[heroIndex % heroProducts.length] : null;
  const activeHeroDiscount = activeHeroProduct
    ? calculateDiscountPercent(activeHeroProduct.price, activeHeroProduct.originalPrice)
    : 0;
  const activeHeroImage = activeHeroProduct
    ? resolveProductImageUrl(
        activeHeroProduct.imageUrls?.[0] || activeHeroProduct.images?.[0] || activeHeroProduct.imageUrl
      )
    : HERO_FASHION_IMAGE;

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

  const dealProducts = useMemo(() => {
    return [...products]
      .filter((p) => Number(p.stock) > 0)
      .sort(
        (a, b) =>
          calculateDiscountPercent(b.price, b.originalPrice) -
          calculateDiscountPercent(a.price, a.originalPrice)
      )
      .slice(0, 10);
  }, [products]);

  const handleClearAllFilters = () => {
    setFilters(DEFAULT_FILTERS);
    setSearchTerm('');
    if (onSyncSearchQuery) onSyncSearchQuery('');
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

      {/* ShopKart Visual Category Strip */}
      <div className="fk-category-strip-card">
        <div className="fk-category-strip">
          <button
            type="button"
            className={`fk-cat-tile ${selectedCategory === 'All' ? 'active' : ''}`}
            onClick={() => onSelectCategory('All')}
          >
            <img src={CATEGORY_THUMBNAILS.All} alt="Top Offers" onError={handleImageError} />
            <span>Top Offers</span>
          </button>
          {orderedCategories.map((cat) => (
            <button
              key={cat.categoryId}
              type="button"
              className={`fk-cat-tile ${selectedCategory === cat.categoryName ? 'active' : ''}`}
              onClick={() => onSelectCategory(cat.categoryName)}
            >
              <img
                src={CATEGORY_THUMBNAILS[cat.categoryName] || CATEGORY_THUMBNAILS.All}
                alt={cat.categoryName}
                onError={handleImageError}
              />
              <span>{cat.categoryName}</span>
            </button>
          ))}
        </div>
      </div>

      {/* ShopKart Interactive Promotional Poster Banner */}
      <div
        className={`hero-banner fk-hero-banner ${activePoster.themeClass}`}
        onMouseEnter={() => setHeroPaused(true)}
        onMouseLeave={() => setHeroPaused(false)}
      >
        <div className="hero-content">
          <div className="hero-badge-row">
            <span className="badge fk-hero-season-badge">
              {activePoster.badge}
            </span>
            <button
              type="button"
              className="hero-sale-chip"
              onClick={() => {
                onSelectCategory('All');
                setFilters((prev) => ({ ...prev, minDiscount: 30 }));
                setSortBy('discount');
              }}
              title="Browse Sale Items"
            >
              {activePoster.promoChip}
            </button>
            <button
              type="button"
              className="sk-poster-coupon-pill"
              onClick={() => {
                localStorage.setItem('shopkart_preferred_coupon', 'ORDER20');
                showNotification('Coupon ORDER20 (20% OFF on ₹2,000+) saved for Cart!');
              }}
              title="Save ORDER20 coupon for checkout"
            >
              🎟️ Code: ORDER20
            </button>
          </div>

          <h1 key={`poster-title-${activePoster.id}`} className="hero-fade-in">
            {activePoster.title}
          </h1>
          <p>{activePoster.subtitle}</p>

          <div className="hero-cta-group">
            <button
              type="button"
              className="btn fk-hero-primary-cta"
              onClick={() => {
                onSelectCategory(activePoster.categoryTarget);
                setFilters(DEFAULT_FILTERS);
              }}
            >
              {activePoster.ctaLabel}
            </button>
            <button
              type="button"
              className="btn fk-hero-secondary-cta"
              onClick={() => {
                if (activePoster.id === 1) {
                  localStorage.setItem('shopkart_preferred_coupon', 'ORDER20');
                  showNotification('ORDER20 (20% OFF ₹2,000+) applied for your next cart checkout!');
                } else if (activePoster.id === 3) {
                  onSelectCategory('All');
                  setFilters({ ...DEFAULT_FILTERS, minDiscount: 40 });
                  setSortBy('discount');
                } else {
                  onSelectCategory('All');
                  setFilters({ ...DEFAULT_FILTERS, minPrice: 0, maxPrice: 999 });
                  setSortBy('price-asc');
                }
              }}
            >
              {activePoster.secondaryLabel}
            </button>
          </div>

          <div className="sk-poster-tabs" role="tablist" aria-label="ShopKart promotional posters">
            {SHOPKART_POSTERS.map((poster) => (
              <button
                key={poster.id}
                type="button"
                role="tab"
                aria-selected={activePoster.id === poster.id}
                className={`sk-poster-tab-btn ${activePoster.id === poster.id ? 'active' : ''}`}
                onClick={() => setHeroIndex(poster.id)}
              >
                {poster.tabLabel}
              </button>
            ))}
          </div>
        </div>

        <div
          className="hero-showcase-right"
          onMouseEnter={() => setHeroPaused(true)}
          onMouseLeave={() => setHeroPaused(false)}
        >
          <div
            className="hero-visual hero-visual-clickable"
            onClick={() => activeHeroProduct && onOpenProduct && onOpenProduct(activeHeroProduct)}
            title={activeHeroProduct ? `View & Buy ${activeHeroProduct.name}` : 'Explore collection'}
          >
            <img
              key={activeHeroImage}
              src={activeHeroImage}
              alt={activeHeroProduct ? activeHeroProduct.name : 'Curated fashion apparel collection'}
              className="hero-fade-in"
              onError={handleImageError}
            />
            <span className="hero-img-discount-tag">
              {activeHeroDiscount > 0 ? `${activeHeroDiscount}% OFF` : 'UP TO 50% OFF'}
              {activeHeroProduct?.categoryName ? ` • ${activeHeroProduct.categoryName === 'Men' ? '🔥 Trending Men' : activeHeroProduct.categoryName}` : ''}
            </span>
            {heroProducts.length > 1 && (
              <>
                <button
                  type="button"
                  className="hero-nav-arrow prev"
                  aria-label="Previous look"
                  onClick={(e) => {
                    e.stopPropagation();
                    setHeroIndex((prev) => (prev - 1 + heroProducts.length) % heroProducts.length);
                  }}
                >
                  ‹
                </button>
                <button
                  type="button"
                  className="hero-nav-arrow next"
                  aria-label="Next look"
                  onClick={(e) => {
                    e.stopPropagation();
                    setHeroIndex((prev) => (prev + 1) % heroProducts.length);
                  }}
                >
                  ›
                </button>
              </>
            )}
            {activeHeroProduct && (
              <div className="hero-img-caption">
                <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap', maxWidth: '215px' }}>
                  {activeHeroProduct.name} • <strong>₹{Number(activeHeroProduct.price).toLocaleString('en-IN')}</strong>
                </span>
                <span style={{ color: '#fde68a', fontWeight: 700, flexShrink: 0 }}>Shop →</span>
              </div>
            )}
          </div>

          {heroProducts.length > 1 && (
            <div className="hero-dots-row" aria-label="Featured looks">
              {heroProducts.map((item, idx) => (
                <button
                  key={item.id ?? item.productId ?? idx}
                  type="button"
                  className={`hero-dot ${idx === heroIndex % heroProducts.length ? 'active' : ''}`}
                  aria-label={`Show ${item.name}`}
                  onClick={() => setHeroIndex(idx)}
                />
              ))}
            </div>
          )}
        </div>
      </div>

      {/* ShopKart Trust & Quick Deals Strip */}
      <div className="fk-trust-strip">
        <button
          type="button"
          className="fk-trust-tile"
          onClick={() => {
            onSelectCategory('All');
            setFilters({ ...DEFAULT_FILTERS, minPrice: 0, maxPrice: 999 });
            setSortBy('price-asc');
          }}
        >
          <span className="fk-trust-icon">💸</span>
          <div>
            <strong>Budget Steals</strong>
            <small>Styles under ₹999</small>
          </div>
        </button>
        <button
          type="button"
          className="fk-trust-tile"
          onClick={() => {
            onSelectCategory('All');
            setFilters({ ...DEFAULT_FILTERS, minDiscount: 40 });
            setSortBy('discount');
          }}
        >
          <span className="fk-trust-icon">⚡</span>
          <div>
            <strong>Mega Offers</strong>
            <small>40%+ OFF curated picks</small>
          </div>
        </button>
        <button
          type="button"
          className="fk-trust-tile"
          onClick={() => {
            onSelectCategory('All');
            setFilters({ ...DEFAULT_FILTERS, assuredOnly: true });
            setSortBy('rating');
          }}
        >
          <span className="fk-trust-icon">🛡️</span>
          <div>
            <strong>ShopKart Assured</strong>
            <small>Top rated 4★+ quality</small>
          </div>
        </button>
        <div className="fk-trust-tile fk-trust-static">
          <span className="fk-trust-icon">🚚</span>
          <div>
            <strong>Free Delivery ₹999+</strong>
            <small>7-Day Easy Returns &amp; COD</small>
          </div>
        </div>
      </div>

      {/* ShopKart Deals of the Day Shelf */}
      {!loading && dealProducts.length > 0 && selectedCategory === 'All' && !searchTerm.trim() && (
        <section className="fk-deals-section">
          <div className="fk-deals-header">
            <div className="fk-deals-title-group">
              <h2>Deals of the Day</h2>
              <span className="fk-deals-timer-pill">⏱ Ends in {formatCountdown(dealSecondsLeft)}</span>
            </div>
            <button
              type="button"
              className="btn fk-deals-view-all"
              onClick={() => {
                setFilters({ ...DEFAULT_FILTERS, minDiscount: 40 });
                setSortBy('discount');
              }}
            >
              VIEW ALL
            </button>
          </div>
          <div className="fk-deals-scroll">
            {dealProducts.map((deal) => {
              const img = resolveProductImageUrl(deal.imageUrls?.[0] || '');
              const disc = calculateDiscountPercent(deal.price, deal.originalPrice);
              return (
                <button
                  key={deal.id}
                  type="button"
                  className="fk-deal-mini-card"
                  onClick={() => onOpenProduct && onOpenProduct(deal)}
                >
                  <div className="fk-deal-thumb">
                    <img src={img} alt={deal.name} loading="lazy" onError={handleImageError} />
                  </div>
                  <div className="fk-deal-name" title={deal.name}>{deal.name}</div>
                  <div className="fk-deal-price-row">
                    <span className="fk-deal-price">₹{Number(deal.price || 0).toLocaleString('en-IN')}</span>
                    {disc > 0 && <span className="fk-deal-off">{disc}% Off</span>}
                  </div>
                </button>
              );
            })}
          </div>
        </section>
      )}

      {/* ShopKart Recently Viewed Shelf */}
      {recentlyViewed.length > 0 && (
        <section className="fk-deals-section fk-recent-section">
          <div className="fk-deals-header">
            <div className="fk-deals-title-group">
              <h2>Recently Viewed</h2>
              <span className="fk-recent-sub">Pick up right where you left off</span>
            </div>
          </div>
          <div className="fk-deals-scroll">
            {recentlyViewed.map((item) => {
              const img = resolveProductImageUrl(item.imageUrl || item.imageUrls?.[0] || '');
              return (
                <button
                  key={item.id}
                  type="button"
                  className="fk-deal-mini-card"
                  onClick={() => onOpenProduct && onOpenProduct(item.id)}
                >
                  <div className="fk-deal-thumb">
                    <img src={img} alt={item.name} loading="lazy" onError={handleImageError} />
                  </div>
                  <div className="fk-deal-name" title={item.name}>{item.name}</div>
                  <div className="fk-deal-price-row">
                    <span className="fk-deal-price">₹{Number(item.price || 0).toLocaleString('en-IN')}</span>
                    {item.categoryName && <span className="fk-recent-cat">{item.categoryName}</span>}
                  </div>
                </button>
              );
            })}
          </div>
        </section>
      )}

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

      {/* ShopKart Two-Column Catalog Layout: Left Filters Sidebar + Right Products Area */}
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
                onChange={(e) => {
                  const val = e.target.value;
                  setSearchTerm(val);
                  if (onSyncSearchQuery) onSyncSearchQuery(val);
                }}
              />
              {searchTerm && (
                <button
                  type="button"
                  className="shop-search-clear"
                  onClick={() => {
                    setSearchTerm('');
                    if (onSyncSearchQuery) onSyncSearchQuery('');
                  }}
                  title="Clear search"
                >
                  ✕
                </button>
              )}
            </div>

            <div className="shop-toolbar-right">
              <button
                type="button"
                className={`btn btn-outline fk-desktop-filter-trigger ${desktopFiltersVisible ? 'active' : ''}`}
                onClick={() => setDesktopFiltersVisible((prev) => !prev)}
                aria-expanded={desktopFiltersVisible}
              >
                {desktopFiltersVisible
                  ? `✕ Close Filters${activeFilterCount > 0 ? ` (${activeFilterCount})` : ''}`
                  : `⚙️ Filters${activeFilterCount > 0 ? ` (${activeFilterCount})` : ''}`}
              </button>

              <button
                type="button"
                className={`btn btn-outline fk-mobile-filter-trigger ${mobileFiltersOpen ? 'active' : ''}`}
                onClick={() => setMobileFiltersOpen((prev) => !prev)}
                aria-expanded={mobileFiltersOpen}
              >
                {mobileFiltersOpen
                  ? `✕ Close Filters${activeFilterCount > 0 ? ` (${activeFilterCount})` : ''}`
                  : `⚙️ Filters${activeFilterCount > 0 ? ` (${activeFilterCount})` : ''}`}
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
                  ShopKart Assured ✕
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
          ) : productsLoadError ? (
            <div className="empty-state">
              <div className="empty-icon">⚠️</div>
              <h3>Unable to load products</h3>
              <p>The store server is reconnecting. Please try again in a moment.</p>
              <button
                type="button"
                className="btn btn-outline"
                onClick={() => setReloadNonce((n) => n + 1)}
              >
                Retry
              </button>
            </div>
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
                    onAddToCart={(id, sz) => handleAddToCart(id, 1, sz)}
                    onBuyNow={(id, sz) => handleBuyNow(id, 1, sz)}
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
