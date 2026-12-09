import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { apiRequest } from '../services/api';
import { useAuth } from './AuthContext';

const WishlistContext = createContext();

export function WishlistProvider({ children }) {
  const { currentUser } = useAuth();
  const [wishlistIds, setWishlistIds] = useState([]);
  const [wishlistItems, setWishlistItems] = useState([]);
  const [loading, setLoading] = useState(false);

  const refreshWishlistIds = useCallback(async () => {
    if (!currentUser) {
      setWishlistIds([]);
      setWishlistItems([]);
      return;
    }
    const res = await apiRequest('/api/wishlist/ids');
    if (res.ok && res.data?.productIds) {
      setWishlistIds(res.data.productIds);
    }
  }, [currentUser]);

  const fetchWishlist = useCallback(async () => {
    if (!currentUser) {
      setWishlistItems([]);
      setWishlistIds([]);
      return;
    }
    setLoading(true);
    const res = await apiRequest('/api/wishlist');
    if (res.ok && Array.isArray(res.data)) {
      setWishlistItems(res.data);
      setWishlistIds(res.data.map((p) => p.id));
    }
    setLoading(false);
  }, [currentUser]);

  useEffect(() => {
    if (currentUser) {
      refreshWishlistIds();
    } else {
      setWishlistIds([]);
      setWishlistItems([]);
    }
  }, [currentUser, refreshWishlistIds]);

  const isWishlisted = useCallback(
    (productId) => wishlistIds.includes(productId),
    [wishlistIds]
  );

  const toggleWishlist = async (productId) => {
    if (!currentUser) {
      return { success: false, requiresAuth: true, error: 'Please sign in to save items to your Wishlist' };
    }
    const res = await apiRequest('/api/wishlist/toggle', {
      method: 'POST',
      body: JSON.stringify({ productId }),
    });
    if (res.ok && res.data) {
      setWishlistIds(res.data.productIds || []);
      if (!res.data.wishlisted) {
        setWishlistItems((prev) => prev.filter((item) => item.id !== productId));
      }
      return {
        success: true,
        wishlisted: res.data.wishlisted,
        message: res.data.message,
      };
    }
    return { success: false, error: res.error || 'Failed to update wishlist' };
  };

  const removeFromWishlist = async (productId) => {
    const res = await apiRequest(`/api/wishlist/remove?productId=${productId}`, {
      method: 'DELETE',
    });
    if (res.ok) {
      setWishlistIds((prev) => prev.filter((id) => id !== productId));
      setWishlistItems((prev) => prev.filter((item) => item.id !== productId));
      return { success: true };
    }
    return { success: false, error: res.error };
  };

  return (
    <WishlistContext.Provider
      value={{
        wishlistIds,
        wishlistItems,
        wishlistCount: wishlistIds.length,
        loading,
        isWishlisted,
        toggleWishlist,
        fetchWishlist,
        removeFromWishlist,
      }}
    >
      {children}
    </WishlistContext.Provider>
  );
}

export function useWishlist() {
  return useContext(WishlistContext);
}
