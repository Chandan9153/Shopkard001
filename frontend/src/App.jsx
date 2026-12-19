import React, { useState, useEffect } from 'react';
import { AuthProvider, useAuth } from './context/AuthContext';
import { CartProvider } from './context/CartContext';
import { WishlistProvider } from './context/WishlistContext';
import Header from './components/Header';
import Footer from './components/Footer';
import ChatbotWidget from './components/ChatbotWidget';
import HomePage from './pages/HomePage';
import ProductDetailPage from './pages/ProductDetailPage';
import CartPage from './pages/CartPage';
import WishlistPage from './pages/WishlistPage';
import OrdersPage from './pages/OrdersPage';
import AddressesPage from './pages/AddressesPage';
import AccountSecurityPage from './pages/AccountSecurityPage';
import SupportQueriesPage from './pages/SupportQueriesPage';
import LoginPage from './pages/LoginPage';
import RegisterPage from './pages/RegisterPage';
import AdminLoginPage from './pages/AdminLoginPage';
import AdminDashboard from './pages/AdminDashboard';

function parseProductHash() {
  if (typeof window === 'undefined') return null;
  const match = window.location.hash.match(/^#\/?product\/(\d+)/i);
  return match ? Number(match[1]) : null;
}

function AppContent() {
  const initialHashProductId = parseProductHash();
  const [currentRoute, setCurrentRoute] = useState(initialHashProductId ? 'product' : 'home');
  const [previousRoute, setPreviousRoute] = useState('home');
  const [selectedCategory, setSelectedCategory] = useState('All');
  const [selectedProductId, setSelectedProductId] = useState(initialHashProductId);
  const [selectedProductPreview, setSelectedProductPreview] = useState(null);
  const [queryPrefill, setQueryPrefill] = useState(null);
  const [headerSearchQuery, setHeaderSearchQuery] = useState('');

  useEffect(() => {
    const onHashChange = () => {
      const hashPid = parseProductHash();
      if (hashPid) {
        setSelectedProductId(hashPid);
        setSelectedProductPreview((prev) => (prev?.id === hashPid ? prev : null));
        setCurrentRoute('product');
      } else if (currentRoute === 'product') {
        setSelectedProductId(null);
        setSelectedProductPreview(null);
        setCurrentRoute(previousRoute || 'home');
      }
    };
    window.addEventListener('hashchange', onHashChange);
    return () => window.removeEventListener('hashchange', onHashChange);
  }, [currentRoute, previousRoute]);

  const navigateTo = (route) => {
    if (route !== 'product' && typeof window !== 'undefined' && parseProductHash()) {
      window.history.pushState(null, '', window.location.pathname + window.location.search);
    }
    setCurrentRoute(route);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleOpenProduct = (productOrId) => {
    const pid = typeof productOrId === 'object' ? productOrId?.id : Number(productOrId);
    if (!pid) return;
    if (currentRoute !== 'product') {
      setPreviousRoute(currentRoute);
    }
    setSelectedProductId(pid);
    setSelectedProductPreview(typeof productOrId === 'object' ? productOrId : null);
    setCurrentRoute('product');
    if (typeof window !== 'undefined') {
      const nextHash = `#product/${pid}`;
      if (window.location.hash !== nextHash) {
        window.location.hash = nextHash;
      }
    }
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleBackFromProduct = () => {
    const fallbackRoute = previousRoute && previousRoute !== 'product' ? previousRoute : 'home';
    if (typeof window !== 'undefined' && parseProductHash()) {
      window.history.pushState(null, '', window.location.pathname + window.location.search);
    }
    setCurrentRoute(fallbackRoute);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleCategorySelect = (categoryName) => {
    setSelectedCategory(categoryName);
    if (typeof window !== 'undefined' && parseProductHash()) {
      window.history.pushState(null, '', window.location.pathname + window.location.search);
    }
    setCurrentRoute('home');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const handleHeaderSearch = (query) => {
    setHeaderSearchQuery(query);
    if (typeof window !== 'undefined' && parseProductHash()) {
      window.history.pushState(null, '', window.location.pathname + window.location.search);
    }
    if (currentRoute !== 'home') {
      setCurrentRoute('home');
    }
  };

  return (
    <>
      {currentRoute === 'admin-dashboard' ? (
        <AdminDashboard navigateTo={navigateTo} />
      ) : (
        <div id="app">
          <Header
            currentRoute={currentRoute}
            navigateTo={navigateTo}
            searchQuery={headerSearchQuery}
            onSearchSubmit={handleHeaderSearch}
            onOpenProduct={handleOpenProduct}
            onResetHome={() => {
              setSelectedCategory('All');
              setHeaderSearchQuery('');
              navigateTo('home');
            }}
          />

          <main className="container" style={{ minHeight: 'calc(100vh - 400px)' }}>
            {currentRoute === 'home' && (
              <HomePage
                selectedCategory={selectedCategory}
                onSelectCategory={setSelectedCategory}
                onOpenProduct={handleOpenProduct}
                navigateTo={navigateTo}
                externalSearchQuery={headerSearchQuery}
                onSyncSearchQuery={setHeaderSearchQuery}
              />
            )}
            {currentRoute === 'product' && selectedProductId && (
              <ProductDetailPage
                productId={selectedProductId}
                initialProduct={selectedProductPreview}
                onOpenProduct={handleOpenProduct}
                onBack={handleBackFromProduct}
                onSelectCategory={handleCategorySelect}
                navigateTo={navigateTo}
              />
            )}
            {currentRoute === 'cart' && <CartPage navigateTo={navigateTo} />}
            {currentRoute === 'wishlist' && (
              <WishlistPage navigateTo={navigateTo} onOpenProduct={handleOpenProduct} />
            )}
            {currentRoute === 'orders' && (
              <OrdersPage
                navigateTo={navigateTo}
                onOpenProduct={handleOpenProduct}
                onNeedHelp={(orderId) => {
                  setQueryPrefill({ orderId, category: 'Order Issue' });
                  navigateTo('support-queries');
                }}
              />
            )}
            {currentRoute === 'addresses' && <AddressesPage navigateTo={navigateTo} />}
            {currentRoute === 'security' && <AccountSecurityPage navigateTo={navigateTo} />}
            {(currentRoute === 'support-queries' || currentRoute === 'security-support') && (
              <SupportQueriesPage
                navigateTo={navigateTo}
                prefillQuery={queryPrefill}
                onClearPrefill={() => setQueryPrefill(null)}
              />
            )}
            {currentRoute === 'login' && <LoginPage navigateTo={navigateTo} />}
            {currentRoute === 'register' && <RegisterPage navigateTo={navigateTo} />}
            {currentRoute === 'admin-login' && <AdminLoginPage navigateTo={navigateTo} />}
            {currentRoute === 'admin-dashboard' && <AdminDashboard navigateTo={navigateTo} />}
          </main>

          <Footer onCategoryClick={handleCategorySelect} navigateTo={navigateTo} />
        </div>
      )}

      <ChatbotWidget
        navigateTo={navigateTo}
        onViewProduct={(prod) => handleOpenProduct(prod)}
      />
    </>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <WishlistProvider>
        <CartProvider>
          <AppContent />
        </CartProvider>
      </WishlistProvider>
    </AuthProvider>
  );
}
