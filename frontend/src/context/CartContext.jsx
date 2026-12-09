import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { apiRequest } from '../services/api';
import { useAuth } from './AuthContext';

const CartContext = createContext();

export function CartProvider({ children }) {
  const { currentUser } = useAuth();
  const [cart, setCart] = useState(null);
  const [cartCount, setCartCount] = useState(0);
  const [loading, setLoading] = useState(false);

  const refreshCartCount = useCallback(async () => {
    if (!currentUser) {
      setCartCount(0);
      return;
    }
    const res = await apiRequest('/api/cart/count');
    if (res.ok && res.data) {
      setCartCount(res.data.count || 0);
    }
  }, [currentUser]);

  const fetchCart = useCallback(async () => {
    if (!currentUser) {
      setCart(null);
      return;
    }
    setLoading(true);
    const res = await apiRequest('/api/cart');
    if (res.ok && res.data) {
      setCart(res.data);
      setCartCount(res.data.totalProducts || 0);
    }
    setLoading(false);
  }, [currentUser]);

  useEffect(() => {
    if (currentUser) {
      refreshCartCount();
    } else {
      setCart(null);
      setCartCount(0);
    }
  }, [currentUser, refreshCartCount]);

  const addToCart = async (productId, quantity = 1, size = null) => {
    const res = await apiRequest('/api/cart/add', {
      method: 'POST',
      body: JSON.stringify({ productId, quantity, ...(size ? { size } : {}) }),
    });
    if (res.ok) {
      await refreshCartCount();
      return { success: true };
    }
    return { success: false, error: res.error };
  };

  const updateQuantity = async (productId, quantity, size = null) => {
    const res = await apiRequest('/api/cart/update', {
      method: 'PUT',
      body: JSON.stringify({ productId, quantity, ...(size ? { size } : {}) }),
    });
    if (res.ok) {
      await fetchCart();
      await refreshCartCount();
      return { success: true };
    }
    return { success: false, error: res.error };
  };

  const removeItem = async (productId, size = null) => {
    const query = size
      ? `productId=${productId}&size=${encodeURIComponent(size)}`
      : `productId=${productId}`;
    const res = await apiRequest(`/api/cart/remove?${query}`, {
      method: 'DELETE',
    });
    if (res.ok) {
      await fetchCart();
      await refreshCartCount();
      return { success: true };
    }
    return { success: false, error: res.error };
  };

  return (
    <CartContext.Provider
      value={{
        cart,
        cartCount,
        loading,
        fetchCart,
        refreshCartCount,
        addToCart,
        updateQuantity,
        removeItem,
      }}
    >
      {children}
    </CartContext.Provider>
  );
}

export function useCart() {
  return useContext(CartContext);
}
