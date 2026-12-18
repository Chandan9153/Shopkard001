import React, { useState } from 'react';

const ORDER_STATUSES = ['Placed', 'Packed', 'Shipped', 'Delivered', 'Cancelled'];
const DONUT_COLORS = ['#1e2433', '#6366f1', '#0ea5e9', '#10b981', '#f59e0b', '#ec4899', '#8b5cf6'];

export default function AdminOverviewSection({
  overview,
  overviewLoading,
  overviewError,
  exportingFormat,
  dashboardPeriod = 'all',
  onChangeDashboardPeriod,
  onReload,
  onDownloadReport,
  onSelectTab,
  onOrderStatusChange,
  onOpenOrderDetail,
  onOpenCustomerDetail,
  onOpenRestockModal,
}) {
  const [chartView, setChartView] = useState('trend'); // 'trend' | 'bars'
  const [topProductsSearch, setTopProductsSearch] = useState('');
  const [topProductsCollapsed, setTopProductsCollapsed] = useState(false);
  const [topProductsPeriod, setTopProductsPeriod] = useState(dashboardPeriod === 'all' ? 'day' : dashboardPeriod);
  const [topProductsOrder, setTopProductsOrder] = useState('desc'); // 'desc' (Max->Min) | 'asc' (Min->Max)
  const [showAllRecent, setShowAllRecent] = useState(false);

  React.useEffect(() => {
    setTopProductsPeriod(dashboardPeriod === 'all' ? 'day' : dashboardPeriod);
  }, [dashboardPeriod]);

  const categoryEntries = Object.entries(overview.categoryDistribution || {});
  const totalCategoryStock = categoryEntries.reduce((acc, [, v]) => acc + Number(v || 0), 0);

  let cumulativePercent = 0;
  const donutSegments = categoryEntries.map(([catName, count], idx) => {
    const numCount = Number(count || 0);
    const pct = totalCategoryStock > 0 ? (numCount / totalCategoryStock) * 100 : 0;
    const seg = {
      catName,
      count: numCount,
      pct,
      offset: -cumulativePercent,
      color: DONUT_COLORS[idx % DONUT_COLORS.length],
    };
    cumulativePercent += pct;
    return seg;
  });

  const series = overview.salesChart?.sevenDaySeries || [];
  const maxDailySales = Math.max(1, ...series.map((s) => Number(s.sales || 0)));

  const trendPoints = series
    .map((pt, idx) => {
      const x = series.length > 1 ? 22 + (idx * 216) / (series.length - 1) : 130;
      const val = Number(pt.sales || 0);
      const y = 72 - Math.round((val / maxDailySales) * 52);
      return { x, y, val, label: pt.label, orders: pt.orders || 0 };
    });

  const polylineStr = trendPoints.map((p) => `${p.x},${p.y}`).join(' ');
  const polygonStr = trendPoints.length
    ? `${trendPoints[0].x},74 ${polylineStr} ${trendPoints[trendPoints.length - 1].x},74`
    : '';

  const periodProductList =
    overview.rankedProductsByPeriod?.[topProductsPeriod] || overview.rankedProducts || [];
  const orderedPeriodProducts =
    topProductsOrder === 'asc' ? [...periodProductList].reverse() : periodProductList;
  const filteredTopProducts = orderedPeriodProducts.filter((p) =>
    !topProductsSearch.trim()
    || p.name.toLowerCase().includes(topProductsSearch.toLowerCase())
    || (p.type || '').toLowerCase().includes(topProductsSearch.toLowerCase())
  );
  const periodWinner = periodProductList.find((p) => Number(p.totalSales) > 0) || null;

  const periodLabels = {
    all: 'All Time',
    day: 'Today (Day)',
    month: 'This Month',
    year: 'This Year',
  };
  const activePeriodLabel = periodLabels[dashboardPeriod] || 'All Time';
  const activeKpi = overview.kpisByPeriod?.[dashboardPeriod] || {
    totalSales: overview.totalSales,
    totalOrders: overview.totalOrders,
    averageOrderValue: overview.averageOrderValue,
    uniqueCustomers: overview.totalCustomers,
  };
  const spotlightProduct =
    dashboardPeriod === 'all'
      ? overview.bestSellingThisMonth
      : (overview.rankedProductsByPeriod?.[dashboardPeriod] || []).find((p) => Number(p.totalSales) > 0) || null;

  const filteredRecentOrders = (overview.recentOrders || []).filter((ord) => {
    if (dashboardPeriod === 'all' || !ord.date) return true;
    const d = new Date(ord.date);
    const now = new Date();
    if (dashboardPeriod === 'day') {
      return d.getFullYear() === now.getFullYear() && d.getMonth() === now.getMonth() && d.getDate() === now.getDate();
    }
    if (dashboardPeriod === 'month') {
      return d.getFullYear() === now.getFullYear() && d.getMonth() === now.getMonth();
    }
    if (dashboardPeriod === 'year') {
      return d.getFullYear() === now.getFullYear();
    }
    return true;
  });

  return (
    <div className="admin-view-body">
      <div className="admin-view-header">
        <div>
          <h1 className="admin-page-title">
            {dashboardPeriod === 'all' ? 'Dashboard' : `Dashboard — ${activePeriodLabel}`}
          </h1>
          <p style={{ margin: '0.2rem 0 0', fontSize: '0.84rem', color: '#64748b' }}>
            {activePeriodLabel} • {overview.totalSkus} SKUs • {activeKpi.totalOrders} orders
          </p>
        </div>
        <div style={{ display: 'flex', gap: '0.55rem', flexWrap: 'wrap', alignItems: 'center' }}>
          {onChangeDashboardPeriod && (
            <div className="chart-toggle-group" role="group" aria-label="Dashboard period filter">
              {[
                { key: 'all', label: 'All' },
                { key: 'day', label: 'Day' },
                { key: 'month', label: 'Month' },
                { key: 'year', label: 'Year' },
              ].map((pTab) => (
                <button
                  key={pTab.key}
                  type="button"
                  className={`chart-toggle-btn ${dashboardPeriod === pTab.key ? 'active' : ''}`}
                  onClick={() => onChangeDashboardPeriod(pTab.key)}
                >
                  {pTab.label}
                </button>
              ))}
            </div>
          )}
          <button
            className="btn-admin-primary"
            disabled={!!exportingFormat}
            onClick={() => onDownloadReport('csv')}
          >
            <span>⬇</span> {exportingFormat === 'csv' ? 'Exporting...' : 'Download CSV'}
          </button>
          <button
            className="btn btn-outline"
            disabled={!!exportingFormat}
            onClick={() => onDownloadReport('pdf')}
          >
            <span>📄</span> {exportingFormat === 'pdf' ? 'Exporting...' : 'Download PDF'}
          </button>
        </div>
      </div>

      {overviewLoading && (
        <div className="admin-skeleton-grid" aria-label="Loading dashboard KPIs">
          {[1, 2, 3, 4, 5].map((k) => (
            <div key={k} className="admin-skeleton-card" />
          ))}
        </div>
      )}

      {overviewError && (
        <div className="admin-state-box error">
          <strong>Could not load dashboard:</strong> {overviewError}{' '}
          <button className="btn btn-outline" style={{ marginLeft: '0.75rem' }} onClick={onReload}>
            Retry
          </button>
        </div>
      )}

      {!overviewLoading && !overviewError && (
        <>
          {/* 1. Real Stock Alert Banner */}
          <div className="stock-alert-box">
            <div className="stock-alert-icon">ⓘ</div>
            <div style={{ flex: 1 }}>
              <span className="stock-alert-title">Stock Alert</span>
              <span>
                <b>{overview.outOfStockCount}</b> items are out of stock and <b>{overview.lowStockCount}</b> items are running low (≤ 30 units). Total Store Stock: <b>{Number(overview.totalStock).toLocaleString()}</b> units.
              </span>
            </div>
            <button
              type="button"
              className="btn btn-outline"
              style={{ padding: '0.35rem 0.75rem', fontSize: '0.8rem' }}
              onClick={() => onSelectTab('products')}
            >
              Manage Stock
            </button>
          </div>

          {/* 2. KPI Cards (100% DB Data, synced to Day / Month / Year / All) */}
          <div className="kpi-cards-grid admin-kpi-5col">
            <div className="kpi-card" onClick={() => onSelectTab('orders')} style={{ cursor: 'pointer' }}>
              <div className="kpi-card-header">
                <div className="kpi-icon-label">
                  <span className="kpi-icon kpi-icon-teal">₹</span>
                  <span>{dashboardPeriod === 'all' ? 'Total Sales' : `${activePeriodLabel} Sales`}</span>
                </div>
                <span className="kpi-arrow-btn">›</span>
              </div>
              <div className="kpi-value-row">
                <span className="kpi-number">₹{Number(activeKpi.totalSales || 0).toLocaleString('en-IN', { maximumFractionDigits: 0 })}</span>
              </div>
              <span className="kpi-compare-text">Confirmed non-cancelled ({activePeriodLabel})</span>
            </div>

            <div className="kpi-card" onClick={() => onSelectTab('orders')} style={{ cursor: 'pointer' }}>
              <div className="kpi-card-header">
                <div className="kpi-icon-label">
                  <span className="kpi-icon kpi-icon-blue">🛒</span>
                  <span>{dashboardPeriod === 'all' ? 'Total Orders' : `${activePeriodLabel} Orders`}</span>
                </div>
                <span className="kpi-arrow-btn">›</span>
              </div>
              <div className="kpi-value-row">
                <span className="kpi-number">{Number(activeKpi.totalOrders || 0).toLocaleString()}</span>
              </div>
              <span className="kpi-compare-text">Orders in {activePeriodLabel}</span>
            </div>

            <div className="kpi-card" onClick={() => onSelectTab('customers')} style={{ cursor: 'pointer' }}>
              <div className="kpi-card-header">
                <div className="kpi-icon-label">
                  <span className="kpi-icon kpi-icon-teal">👥</span>
                  <span>{dashboardPeriod === 'all' ? 'Customers' : 'Buying Users'}</span>
                </div>
                <span className="kpi-arrow-btn">›</span>
              </div>
              <div className="kpi-value-row">
                <span className="kpi-number">
                  {Number(dashboardPeriod === 'all' ? overview.totalCustomers || 0 : activeKpi.uniqueCustomers || 0).toLocaleString()}
                </span>
              </div>
              <span className="kpi-compare-text">
                {dashboardPeriod === 'all' ? 'Registered customer accounts' : `Ordered in ${activePeriodLabel}`}
              </span>
            </div>

            <div className="kpi-card" onClick={() => onSelectTab('analytics')} style={{ cursor: 'pointer' }}>
              <div className="kpi-card-header">
                <div className="kpi-icon-label"><span className="kpi-icon kpi-icon-blue">📊</span><span>Avg Order Value</span></div>
                <span className="kpi-arrow-btn">›</span>
              </div>
              <div className="kpi-value-row">
                <span className="kpi-number">₹{Number(activeKpi.averageOrderValue || 0).toFixed(0)}</span>
              </div>
              <span className="kpi-compare-text">{activePeriodLabel} Sales ÷ Orders</span>
            </div>

            <div className="kpi-card" onClick={() => onSelectTab('products')} style={{ cursor: 'pointer' }}>
              <div className="kpi-card-header">
                <div className="kpi-icon-label"><span className="kpi-icon kpi-icon-amber">⚠️</span><span>Low Stock Items</span></div>
                <span className="kpi-arrow-btn">›</span>
              </div>
              <div className="kpi-value-row">
                <span className="kpi-number">{Number(overview.lowStockCount || 0)}</span>
                <span className="kpi-badge kpi-badge-red">{overview.outOfStockCount} out</span>
              </div>
              <span className="kpi-compare-text">Out of {overview.totalSkus} SKUs</span>
            </div>
          </div>

          {/* 3. Best-Selling Product Spotlight for selected Day / Month / Year */}
          <div className="best-seller-spotlight">
            <div>
              <div style={{ fontSize: '0.74rem', textTransform: 'uppercase', letterSpacing: '0.06em', color: '#fcd34d', fontWeight: 800 }}>
                🏆 {dashboardPeriod === 'all' ? "This Month's Best-Selling Product" : `${activePeriodLabel} Best-Selling Product`}
              </div>
              {spotlightProduct ? (
                <div style={{ marginTop: '0.25rem' }}>
                  <strong style={{ fontSize: '1.15rem' }}>{spotlightProduct.name}</strong>
                  <span style={{ marginLeft: '0.6rem', fontSize: '0.84rem', color: '#cbd5e1' }}>
                    ({spotlightProduct.category || spotlightProduct.type} • ₹{Number(spotlightProduct.price).toFixed(2)})
                  </span>
                </div>
              ) : (
                <div style={{ marginTop: '0.25rem', fontSize: '0.92rem', color: '#e2e8f0' }}>
                  No confirmed sales recorded yet in {activePeriodLabel} — live rankings update automatically as orders arrive.
                </div>
              )}
            </div>
            {spotlightProduct && (
              <div style={{ display: 'flex', gap: '1.25rem', alignItems: 'center' }}>
                <div>
                  <small style={{ display: 'block', fontSize: '0.72rem', color: '#cbd5e1' }}>Units Sold</small>
                  <strong style={{ fontSize: '1.1rem' }}>{spotlightProduct.unitsSold ?? spotlightProduct.totalSales}</strong>
                </div>
                <div>
                  <small style={{ display: 'block', fontSize: '0.72rem', color: '#cbd5e1' }}>Revenue</small>
                  <strong style={{ fontSize: '1.1rem', color: '#34d399' }}>₹{Number(spotlightProduct.revenue || 0).toFixed(2)}</strong>
                </div>
              </div>
            )}
          </div>

          {/* 4. Middle Row: Category Stock Donut + Sales Trajectory + Recent Orders */}
          <div className="dashboard-mid-row">
            <div className="dashboard-card">
              <div className="card-header-row">
                <span className="card-title-text">Stock Distribution</span>
                <span style={{ fontSize: '0.76rem', color: '#64748b' }}>{categoryEntries.length} Categories</span>
              </div>
              <div className="card-sub-total">
                {totalCategoryStock.toLocaleString()} <span>Total Stock Items</span>
              </div>

              <div className="donut-chart-container">
                <div className="donut-svg-wrap">
                  <svg viewBox="0 0 36 36" style={{ width: '100%', height: '100%' }}>
                    <path
                      d="M18 2.0845 a 15.9155 15.9155 0 0 1 0 31.831 a 15.9155 15.9155 0 0 1 0 -31.831"
                      fill="none"
                      stroke="#e2e8f0"
                      strokeWidth="5"
                    />
                    {donutSegments.map((seg) => (
                      <path
                        key={seg.catName}
                        d="M18 2.0845 a 15.9155 15.9155 0 0 1 0 31.831 a 15.9155 15.9155 0 0 1 0 -31.831"
                        fill="none"
                        stroke={seg.color}
                        strokeWidth="5.5"
                        strokeDasharray={`${seg.pct.toFixed(2)}, 100`}
                        strokeDashoffset={seg.offset.toFixed(2)}
                      />
                    ))}
                    <text x="18" y="18.8" textAnchor="middle" fontSize="4.8" fontWeight="bold" fill="#1e2433">
                      {totalCategoryStock}
                    </text>
                    <text x="18" y="23.2" textAnchor="middle" fontSize="2.6" fill="#64748b">
                      UNITS
                    </text>
                  </svg>
                </div>

                <div className="donut-legend">
                  {donutSegments.map((seg) => (
                    <div key={seg.catName} className="donut-legend-item">
                      <span className="legend-name">
                        <span className="legend-color-dot" style={{ background: seg.color }}></span>
                        {seg.catName}
                      </span>
                      <span className="legend-count">
                        {seg.count.toLocaleString()} <small style={{ color: '#94a3b8', fontWeight: 500 }}>({seg.pct.toFixed(0)}%)</small>
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            </div>

            {/* Sales Chart with Trend / Bar Switcher */}
            <div className="dashboard-card dashboard-card-elevated">
              <div className="card-header-row">
                <span className="card-title-text">Sales Performance</span>
                <div className="sales-chart-toggle">
                  <button type="button" className={chartView === 'trend' ? 'active' : ''} onClick={() => setChartView('trend')}>
                    Trend
                  </button>
                  <button type="button" className={chartView === 'bars' ? 'active' : ''} onClick={() => setChartView('bars')}>
                    Bars
                  </button>
                </div>
              </div>

              <div className="sales-mini-grid">
                <div className="sales-mini-box">
                  <small>Today vs Yesterday</small>
                  <strong>
                    ₹{Number(overview.salesChart?.todaySales || 0).toFixed(0)} vs ₹{Number(overview.salesChart?.yesterdaySales || 0).toFixed(0)}
                  </strong>
                </div>
                <div className="sales-mini-box">
                  <small>This Week</small>
                  <strong>₹{Number(overview.salesChart?.thisWeekSales || 0).toFixed(0)}</strong>
                </div>
                <div className="sales-mini-box" style={{ gridColumn: '1 / -1' }}>
                  <small>This Month Revenue</small>
                  <strong>₹{Number(overview.salesChart?.thisMonthSales || 0).toFixed(2)}</strong>
                </div>
              </div>

              <svg className="order-chart-svg" viewBox="0 0 260 95" style={{ width: '100%' }}>
                <line x1="16" y1="22" x2="246" y2="22" stroke="#f1f5f9" strokeDasharray="3 3" />
                <line x1="16" y1="48" x2="246" y2="48" stroke="#f1f5f9" strokeDasharray="3 3" />
                <line x1="16" y1="74" x2="246" y2="74" stroke="#e2e8f0" />
                {chartView === 'trend' ? (
                  <>
                    <defs>
                      <linearGradient id="shopkartSalesGrad" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="0%" stopColor="#4f46e5" stopOpacity="0.28" />
                        <stop offset="100%" stopColor="#4f46e5" stopOpacity="0.0" />
                      </linearGradient>
                    </defs>
                    {polygonStr && <polygon points={polygonStr} fill="url(#shopkartSalesGrad)" />}
                    {polylineStr && (
                      <polyline
                        fill="none"
                        stroke="#4f46e5"
                        strokeWidth="2.4"
                        strokeLinecap="round"
                        strokeLinejoin="round"
                        points={polylineStr}
                      />
                    )}
                    {trendPoints.map((p) => (
                      <g key={p.label}>
                        <circle cx={p.x} cy={p.y} r="3.2" fill={p.val > 0 ? '#1e2433' : '#cbd5e1'} stroke="#fff" strokeWidth="1.2">
                          <title>{`${p.label}: Rs. ${p.val.toFixed(0)} (${p.orders} orders)`}</title>
                        </circle>
                        <text x={p.x} y="88" textAnchor="middle" fontSize="6.8" fill="#64748b">
                          {p.label}
                        </text>
                      </g>
                    ))}
                  </>
                ) : (
                  series.map((pt, idx) => {
                    const barWidth = 22;
                    const gap = 13;
                    const x = 18 + idx * (barWidth + gap);
                    const val = Number(pt.sales || 0);
                    const h = Math.max(4, Math.round((val / maxDailySales) * 52));
                    const y = 74 - h;
                    return (
                      <g key={pt.label}>
                        <rect x={x} y={y} width={barWidth} height={h} rx="4" fill={val > 0 ? '#4f46e5' : '#e2e8f0'}>
                          <title>{`${pt.label}: Rs. ${val.toFixed(0)}`}</title>
                        </rect>
                        <text x={x + barWidth / 2} y="88" textAnchor="middle" fontSize="6.8" fill="#64748b">
                          {pt.label}
                        </text>
                      </g>
                    );
                  })
                )}
              </svg>
            </div>

            {/* Recent Orders: Shows #1 Latest Customer Order clearly with optional expand */}
            <div className="dashboard-card">
              <div className="card-header-row">
                <span className="card-title-text">Recent Customer Order ({activePeriodLabel})</span>
                <div style={{ display: 'flex', alignItems: 'center', gap: '0.65rem' }}>
                  {filteredRecentOrders.length > 1 && (
                    <button
                      type="button"
                      className="recent-orders-link"
                      style={{ background: 'transparent', border: 'none', padding: 0 }}
                      onClick={() => setShowAllRecent((prev) => !prev)}
                    >
                      {showAllRecent ? 'Latest 1 Only' : `Show All (${Math.min(5, filteredRecentOrders.length)})`}
                    </button>
                  )}
                  <span className="recent-orders-link" onClick={() => onSelectTab('orders')}>See More &gt;</span>
                </div>
              </div>

              {filteredRecentOrders.length === 0 ? (
                <div className="admin-state-box" style={{ padding: '1.25rem' }}>
                  No confirmed customer orders in {activePeriodLabel}.
                </div>
              ) : (() => {
                const visibleRecent = showAllRecent
                  ? filteredRecentOrders.slice(0, 5)
                  : filteredRecentOrders.slice(0, 1);
                const latest = visibleRecent[0];
                return (
                  <div>
                    {/* Prominent #1 Most Recent Customer Order Highlight */}
                    <div
                      style={{
                        background: '#f8fafc',
                        border: '1px solid #e2e8f0',
                        borderRadius: '10px',
                        padding: '0.75rem 0.9rem',
                        marginBottom: showAllRecent && visibleRecent.length > 1 ? '0.8rem' : 0,
                      }}
                    >
                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', gap: '0.5rem', flexWrap: 'wrap' }}>
                        <div>
                          <div style={{ fontSize: '0.72rem', fontWeight: 700, color: '#4f46e5', textTransform: 'uppercase' }}>
                            🆕 Latest Order (#1 Recent User)
                          </div>
                          <div style={{ fontWeight: 800, fontSize: '0.96rem', color: '#111827', marginTop: '0.15rem' }}>
                            👤 {latest.customer || latest.shippingName || 'Customer'}
                            {latest.userId && onOpenCustomerDetail && (
                              <button
                                type="button"
                                style={{
                                  marginLeft: '0.45rem',
                                  background: '#eef2ff',
                                  color: '#4338ca',
                                  border: 'none',
                                  borderRadius: '6px',
                                  fontSize: '0.7rem',
                                  fontWeight: 700,
                                  padding: '0.12rem 0.45rem',
                                  cursor: 'pointer',
                                }}
                                onClick={() => onOpenCustomerDetail(latest.userId)}
                              >
                                View User
                              </button>
                            )}
                          </div>
                          <div style={{ fontSize: '0.75rem', color: '#6b7280', marginTop: '0.12rem' }}>
                            {latest.customerEmail || 'Verified Buyer'}
                            {latest.date ? ` • ${new Date(latest.date).toLocaleString('en-IN', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' })}` : ''}
                          </div>
                        </div>

                        <div style={{ textAlign: 'right' }}>
                          <div
                            style={{ fontWeight: 800, color: '#4f46e5', cursor: 'pointer', fontSize: '0.88rem' }}
                            onClick={() => onOpenOrderDetail(latest.orderId)}
                          >
                            #{latest.orderId}
                          </div>
                          <div style={{ fontWeight: 800, fontSize: '0.98rem', color: '#059669' }}>
                            ₹{Number(latest.total || 0).toFixed(0)}
                          </div>
                          <div style={{ fontSize: '0.72rem', color: '#6b7280' }}>
                            {latest.paymentMethod || 'RAZORPAY'} {latest.itemCount ? `• ${latest.itemCount} item(s)` : ''}
                          </div>
                        </div>
                      </div>

                      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '0.6rem', paddingTop: '0.55rem', borderTop: '1px solid #e2e8f0', gap: '0.5rem' }}>
                        <span style={{ fontSize: '0.76rem', fontWeight: 600, color: '#374151' }}>Order Status:</span>
                        <select
                          className="admin-status-select"
                          value={latest.fulfillmentStatus || 'Placed'}
                          onChange={(e) => onOrderStatusChange(latest.orderId, e.target.value)}
                        >
                          {ORDER_STATUSES.map((st) => (
                            <option key={st} value={st}>{st}</option>
                          ))}
                        </select>
                      </div>
                    </div>

                    {showAllRecent && visibleRecent.length > 1 && (
                      <div className="admin-table-wrap">
                        <table className="compact-order-table">
                          <thead>
                            <tr>
                              <th>Customer</th>
                              <th>Order ID</th>
                              <th>Total</th>
                              <th>Status</th>
                            </tr>
                          </thead>
                          <tbody>
                            {visibleRecent.slice(1).map((ord) => (
                              <tr key={ord.orderId}>
                                <td
                                  style={{ fontWeight: 600, cursor: ord.userId && onOpenCustomerDetail ? 'pointer' : 'default', color: '#111827' }}
                                  onClick={() => ord.userId && onOpenCustomerDetail && onOpenCustomerDetail(ord.userId)}
                                >
                                  {ord.customer || 'Customer'}
                                </td>
                                <td
                                  style={{ fontWeight: 700, cursor: 'pointer', color: '#4f46e5' }}
                                  onClick={() => onOpenOrderDetail(ord.orderId)}
                                >
                                  {ord.orderId}
                                </td>
                                <td>₹{Number(ord.total || 0).toFixed(0)}</td>
                                <td>
                                  <select
                                    className="admin-status-select"
                                    value={ord.fulfillmentStatus || 'Placed'}
                                    onChange={(e) => onOrderStatusChange(ord.orderId, e.target.value)}
                                  >
                                    {ORDER_STATUSES.map((st) => (
                                      <option key={st} value={st}>{st}</option>
                                    ))}
                                  </select>
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    )}
                  </div>
                );
              })()}
            </div>
          </div>

          {/* Low Stock Restock Panel */}
          <div className="dashboard-card" style={{ marginTop: '0.25rem' }}>
            <div className="card-header-row">
              <span className="card-title-text">⚠️ Low-Stock Quick Restock (Size-Wise)</span>
              <span className="recent-orders-link" onClick={() => onSelectTab('products')}>All Products &gt;</span>
            </div>
            {(overview.lowStock || []).length === 0 ? (
              <div style={{ color: '#059669', fontWeight: 600, fontSize: '0.88rem' }}>
                All catalog items currently have healthy stock (&gt; 30 units).
              </div>
            ) : (
              <div className="admin-table-wrap">
                <table className="inventory-table">
                  <thead>
                    <tr><th>Product</th><th>Category</th><th>Stock Left</th><th>Action</th></tr>
                  </thead>
                  <tbody>
                    {overview.lowStock.slice(0, 6).map((item) => (
                      <tr key={item.id}>
                        <td><strong>{item.name}</strong></td>
                        <td>{item.type}</td>
                        <td>
                          <span style={{ fontWeight: 700, color: item.stock <= 0 ? '#dc2626' : '#d97706' }}>
                            {item.stock} units
                          </span>
                        </td>
                        <td>
                          <button type="button" className="btn-save-stock" onClick={() => onOpenRestockModal(item)}>
                            Restock Sizes
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          {/* Bottom Ranked Top Products by Day / Month / Year (Max -> Min Sold) */}
          <div className="dashboard-card" style={{ marginTop: '0.25rem' }}>
            <div className="card-header-row" style={{ flexWrap: 'wrap', gap: '0.75rem' }}>
              <div>
                <span className="card-title-text">
                  Top Selling Products ({topProductsOrder === 'asc' ? 'Min → Max' : 'Max → Min'})
                </span>
                <small style={{ marginLeft: '0.5rem', color: '#64748b' }}>
                  ({filteredTopProducts.length} products)
                </small>
                {periodWinner && (
                  <div style={{ fontSize: '0.78rem', color: '#059669', fontWeight: 700, marginTop: '0.2rem' }}>
                    🏆 #1 in {topProductsPeriod === 'day' ? 'Today' : topProductsPeriod === 'month' ? 'This Month' : topProductsPeriod === 'year' ? 'This Year' : 'All Time'}:{' '}
                    {periodWinner.name} ({periodWinner.totalSales} sold • ₹{Number(periodWinner.revenue || 0).toFixed(0)})
                  </div>
                )}
              </div>

              <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
                {!topProductsCollapsed && (
                  <>
                    <div className="chart-toggle-group" role="group" aria-label="Product sales time window">
                      {[
                        { key: 'day', label: 'Day' },
                        { key: 'month', label: 'Month' },
                        { key: 'year', label: 'Year' },
                        { key: 'all', label: 'All' },
                      ].map((tab) => (
                        <button
                          key={tab.key}
                          type="button"
                          className={`chart-toggle-btn ${topProductsPeriod === tab.key ? 'active' : ''}`}
                          onClick={() => setTopProductsPeriod(tab.key)}
                        >
                          {tab.label}
                        </button>
                      ))}
                    </div>

                    <button
                      type="button"
                      className="btn btn-outline"
                      style={{ padding: '0.35rem 0.65rem', fontSize: '0.78rem', fontWeight: 700 }}
                      onClick={() => setTopProductsOrder((prev) => (prev === 'desc' ? 'asc' : 'desc'))}
                      title="Toggle Max to Min or Min to Max"
                    >
                      {topProductsOrder === 'desc' ? '↓ Max → Min' : '↑ Min → Max'}
                    </button>

                    <input
                      type="text"
                      className="form-control"
                      style={{ padding: '0.35rem 0.65rem', fontSize: '0.82rem', width: '190px' }}
                      placeholder="Search ranked products..."
                      value={topProductsSearch}
                      onChange={(e) => setTopProductsSearch(e.target.value)}
                    />
                  </>
                )}
                <button
                  type="button"
                  className="btn btn-outline"
                  style={{ padding: '0.35rem 0.75rem', fontSize: '0.8rem' }}
                  onClick={() => setTopProductsCollapsed((prev) => !prev)}
                >
                  {topProductsCollapsed ? 'Expand' : 'Minimise'}
                </button>
              </div>
            </div>

            {!topProductsCollapsed && (
              filteredTopProducts.length === 0 ? (
                <div className="admin-state-box">No products matched &quot;{topProductsSearch}&quot;.</div>
              ) : (
                <div className="admin-table-wrap">
                  <table className="inventory-table">
                    <thead>
                      <tr>
                        <th>#</th>
                        <th>Product</th>
                        <th>Category</th>
                        <th>Price</th>
                        <th>Units Sold</th>
                        <th>Revenue</th>
                        <th>Stock</th>
                      </tr>
                    </thead>
                    <tbody>
                      {filteredTopProducts.slice(0, 25).map((p, idx) => (
                        <tr key={p.id}>
                          <td><strong>{idx + 1}</strong></td>
                          <td><strong>{p.name}</strong></td>
                          <td>{p.type}</td>
                          <td>₹{Number(p.price).toFixed(2)}</td>
                          <td>
                            <strong style={{ color: Number(p.totalSales) > 0 ? '#059669' : '#64748b' }}>
                              {p.totalSales}
                            </strong>
                          </td>
                          <td>₹{Number(p.revenue || 0).toFixed(0)}</td>
                          <td>{p.stock}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )
            )}
          </div>
        </>
      )}
    </div>
  );
}
