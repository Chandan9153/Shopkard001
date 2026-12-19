import React, { useState } from 'react';

const SUB_TYPES = ['Topwear', 'Bottomwear', 'Dresses & Sets'];
const GENDERS = ['Men', 'Women', 'Kids'];
const SIZES = ['XS', 'S', 'M', 'L', 'XL', 'XXL', '2-3Y', '4-5Y', '6-7Y', '8-9Y', '10-12Y'];
const OCCASIONS = ['Casual', 'Festive', 'Smart / Formal', 'Winter'];
const FITS = ['Regular Fit', 'Slim Fit', 'Oversized / Relaxed'];
const MIN_PRICES = [0, 1000, 1500, 2000, 3000, 5000];
const MAX_PRICES = [1500, 2500, 4000, 5500, 8000];

export default function FilterSidebar({
  filters,
  onChangeFilters,
  onClearAll,
  activeFilterCount,
  mobileOpen,
  onCloseMobile,
  onMinimizeDesktop,
}) {
  const [openSections, setOpenSections] = useState({
    gender: false,
    subType: false,
    size: false,
    occasion: false,
    fit: false,
    price: true,
    rating: true,
    discount: false,
    offers: false,
    availability: false,
  });

  const [brandSearch, setBrandSearch] = useState('');

  const toggleSection = (key) => {
    setOpenSections((prev) => ({ ...prev, [key]: !prev[key] }));
  };

  const toggleArrayFilter = (key, value) => {
    const current = filters[key] || [];
    const next = current.includes(value)
      ? current.filter((v) => v !== value)
      : [...current, value];
    onChangeFilters({ ...filters, [key]: next });
  };

  const filteredSubTypes = SUB_TYPES.filter((s) =>
    s.toLowerCase().includes(brandSearch.trim().toLowerCase())
  );

  return (
    <aside className={`fk-filter-sidebar ${mobileOpen ? 'mobile-open' : ''}`}>
      <div className="fk-filter-header">
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
          <h3>Filters</h3>
          {activeFilterCount > 0 && (
            <span className="fk-filter-badge">{activeFilterCount}</span>
          )}
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
          {activeFilterCount > 0 && (
            <button type="button" className="fk-clear-all-btn" onClick={onClearAll}>
              CLEAR ALL
            </button>
          )}
          {onMinimizeDesktop && (
            <button
              type="button"
              className="fk-desktop-min-btn"
              onClick={onMinimizeDesktop}
              title="Close Filters"
              aria-label="Close filters"
            >
              ✕
            </button>
          )}
          <button
            type="button"
            className="fk-mobile-close-btn"
            onClick={onCloseMobile}
            aria-label="Close filters"
          >
            ✕
          </button>
        </div>
      </div>

      {/* APPAREL TYPE (Topwear / Bottomwear / Dresses & Sets) */}
      <div className="fk-filter-section">
        <button type="button" className="fk-section-toggle" onClick={() => toggleSection('subType')}>
          <span>APPAREL TYPE</span>
          <span>{openSections.subType ? '⌃' : '⌄'}</span>
        </button>
        {openSections.subType && (
          <div className="fk-section-body">
            <div className="fk-brand-search-wrap">
              <span>🔍</span>
              <input
                type="text"
                placeholder="Search Type..."
                value={brandSearch}
                onChange={(e) => setBrandSearch(e.target.value)}
              />
            </div>
            {filteredSubTypes.map((st) => (
              <label key={st} className="fk-check-row">
                <input
                  type="checkbox"
                  checked={(filters.subTypes || []).includes(st)}
                  onChange={() => toggleArrayFilter('subTypes', st)}
                />
                <span>{st}</span>
              </label>
            ))}
          </div>
        )}
      </div>

      {/* GENDER */}
      <div className="fk-filter-section">
        <button type="button" className="fk-section-toggle" onClick={() => toggleSection('gender')}>
          <span>GENDER</span>
          <span>{openSections.gender ? '⌃' : '⌄'}</span>
        </button>
        {openSections.gender && (
          <div className="fk-section-body">
            {GENDERS.map((g) => (
              <label key={g} className="fk-check-row">
                <input
                  type="checkbox"
                  checked={(filters.genders || []).includes(g)}
                  onChange={() => toggleArrayFilter('genders', g)}
                />
                <span>{g}</span>
              </label>
            ))}
          </div>
        )}
      </div>

      {/* SIZE */}
      <div className="fk-filter-section">
        <button type="button" className="fk-section-toggle" onClick={() => toggleSection('size')}>
          <span>SIZE</span>
          <span>{openSections.size ? '⌃' : '⌄'}</span>
        </button>
        {openSections.size && (
          <div className="fk-section-body fk-size-chips">
            {SIZES.map((sz) => {
              const active = (filters.sizes || []).includes(sz);
              return (
                <button
                  key={sz}
                  type="button"
                  className={`fk-size-chip ${active ? 'active' : ''}`}
                  onClick={() => toggleArrayFilter('sizes', sz)}
                >
                  {sz}
                </button>
              );
            })}
          </div>
        )}
      </div>

      {/* OCCASION */}
      <div className="fk-filter-section">
        <button type="button" className="fk-section-toggle" onClick={() => toggleSection('occasion')}>
          <span>OCCASION</span>
          <span>{openSections.occasion ? '⌃' : '⌄'}</span>
        </button>
        {openSections.occasion && (
          <div className="fk-section-body">
            {OCCASIONS.map((occ) => (
              <label key={occ} className="fk-check-row">
                <input
                  type="checkbox"
                  checked={(filters.occasions || []).includes(occ)}
                  onChange={() => toggleArrayFilter('occasions', occ)}
                />
                <span>{occ}</span>
              </label>
            ))}
          </div>
        )}
      </div>

      {/* FIT */}
      <div className="fk-filter-section">
        <button type="button" className="fk-section-toggle" onClick={() => toggleSection('fit')}>
          <span>FIT</span>
          <span>{openSections.fit ? '⌃' : '⌄'}</span>
        </button>
        {openSections.fit && (
          <div className="fk-section-body">
            {FITS.map((fit) => (
              <label key={fit} className="fk-check-row">
                <input
                  type="checkbox"
                  checked={(filters.fits || []).includes(fit)}
                  onChange={() => toggleArrayFilter('fits', fit)}
                />
                <span>{fit}</span>
              </label>
            ))}
          </div>
        )}
      </div>

      {/* PRICE */}
      <div className="fk-filter-section">
        <button type="button" className="fk-section-toggle" onClick={() => toggleSection('price')}>
          <span>PRICE</span>
          <span>{openSections.price ? '⌃' : '⌄'}</span>
        </button>
        {openSections.price && (
          <div className="fk-section-body">
            <div className="fk-price-slider-wrap">
              <input
                type="range"
                min="500"
                max="8000"
                step="250"
                value={filters.maxPrice}
                onChange={(e) =>
                  onChangeFilters({ ...filters, maxPrice: Number(e.target.value) })
                }
                className="fk-price-range"
              />
              <div className="fk-price-range-labels">
                <span>₹{filters.minPrice}</span>
                <span>{filters.maxPrice >= 8000 ? '₹8000+' : `₹${filters.maxPrice}`}</span>
              </div>
            </div>

            <div className="fk-price-selects">
              <select
                value={filters.minPrice}
                onChange={(e) => {
                  const nextMin = Number(e.target.value);
                  onChangeFilters({
                    ...filters,
                    minPrice: nextMin,
                    maxPrice: Math.max(nextMin + 500, filters.maxPrice),
                  });
                }}
              >
                {MIN_PRICES.map((p) => (
                  <option key={p} value={p}>
                    {p === 0 ? 'Min' : `₹${p}`}
                  </option>
                ))}
              </select>
              <span className="fk-to-text">to</span>
              <select
                value={filters.maxPrice}
                onChange={(e) => {
                  const nextMax = Number(e.target.value);
                  onChangeFilters({
                    ...filters,
                    maxPrice: nextMax,
                    minPrice: Math.min(filters.minPrice, nextMax),
                  });
                }}
              >
                {MAX_PRICES.map((p) => (
                  <option key={p} value={p}>
                    {p >= 8000 ? '8000+' : `₹${p}`}
                  </option>
                ))}
              </select>
            </div>
          </div>
        )}
      </div>

      {/* CUSTOMER RATINGS */}
      <div className="fk-filter-section">
        <button type="button" className="fk-section-toggle" onClick={() => toggleSection('rating')}>
          <span>CUSTOMER RATINGS</span>
          <span>{openSections.rating ? '⌃' : '⌄'}</span>
        </button>
        {openSections.rating && (
          <div className="fk-section-body">
            {[4, 3].map((minStar) => (
              <label key={minStar} className="fk-check-row">
                <input
                  type="checkbox"
                  checked={filters.minRating === minStar}
                  onChange={() =>
                    onChangeFilters({
                      ...filters,
                      minRating: filters.minRating === minStar ? 0 : minStar,
                    })
                  }
                />
                <span>{minStar}★ &amp; above</span>
              </label>
            ))}
          </div>
        )}
      </div>

      {/* DISCOUNT */}
      <div className="fk-filter-section">
        <button type="button" className="fk-section-toggle" onClick={() => toggleSection('discount')}>
          <span>DISCOUNT</span>
          <span>{openSections.discount ? '⌃' : '⌄'}</span>
        </button>
        {openSections.discount && (
          <div className="fk-section-body">
            {[40, 30, 20].map((pct) => (
              <label key={pct} className="fk-check-row">
                <input
                  type="checkbox"
                  checked={filters.minDiscount === pct}
                  onChange={() =>
                    onChangeFilters({
                      ...filters,
                      minDiscount: filters.minDiscount === pct ? 0 : pct,
                    })
                  }
                />
                <span>{pct}% or more</span>
              </label>
            ))}
          </div>
        )}
      </div>

      {/* SHOPKART ASSURED */}
      <div className="fk-filter-section">
        <div className="fk-section-body" style={{ paddingTop: '0.2rem' }}>
          <label className="fk-check-row">
            <input
              type="checkbox"
              checked={filters.assuredOnly}
              onChange={(e) =>
                onChangeFilters({ ...filters, assuredOnly: e.target.checked })
              }
            />
            <span className="fk-assured-label">🛡️ ShopKart Assured</span>
          </label>
        </div>
      </div>

      {/* OFFERS */}
      <div className="fk-filter-section">
        <button type="button" className="fk-section-toggle" onClick={() => toggleSection('offers')}>
          <span>OFFERS</span>
          <span>{openSections.offers ? '⌃' : '⌄'}</span>
        </button>
        {openSections.offers && (
          <div className="fk-section-body">
            <label className="fk-check-row">
              <input
                type="checkbox"
                checked={filters.couponEligible}
                onChange={(e) =>
                  onChangeFilters({ ...filters, couponEligible: e.target.checked })
                }
              />
              <span>Coupon Eligible (₹999+)</span>
            </label>
            <label className="fk-check-row">
              <input
                type="checkbox"
                checked={filters.specialPriceOnly}
                onChange={(e) =>
                  onChangeFilters({ ...filters, specialPriceOnly: e.target.checked })
                }
              />
              <span>Special Price</span>
            </label>
          </div>
        )}
      </div>

      {/* AVAILABILITY */}
      <div className="fk-filter-section" style={{ borderBottom: 'none' }}>
        <button type="button" className="fk-section-toggle" onClick={() => toggleSection('availability')}>
          <span>AVAILABILITY</span>
          <span>{openSections.availability ? '⌃' : '⌄'}</span>
        </button>
        {openSections.availability && (
          <div className="fk-section-body">
            <label className="fk-check-row">
              <input
                type="checkbox"
                checked={filters.inStockOnly}
                onChange={(e) =>
                  onChangeFilters({ ...filters, inStockOnly: e.target.checked })
                }
              />
              <span>Include In-Stock Only</span>
            </label>
          </div>
        )}
      </div>
    </aside>
  );
}
