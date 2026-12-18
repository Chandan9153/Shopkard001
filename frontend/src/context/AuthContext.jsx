import React, { createContext, useContext, useState, useEffect } from 'react';
import { apiRequest } from '../services/api';

const AuthContext = createContext();

export function AuthProvider({ children }) {
  const [currentUser, setCurrentUser] = useState(null);
  const [loading, setLoading] = useState(true);

  const checkAuth = async () => {
    try {
      const res = await apiRequest('/api/auth/me');
      if (res.ok && res.data) {
        setCurrentUser(res.data);
        return res.data;
      } else {
        setCurrentUser(null);
        return null;
      }
    } catch {
      setCurrentUser(null);
      return null;
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    checkAuth();
  }, []);

  const login = async (username, password) => {
    const res = await apiRequest('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    });

    if (res.ok) {
      const user = await checkAuth();
      return { success: true, user };
    }
    return { success: false, error: res.error };
  };

  const register = async (username, email, password) => {
    const res = await apiRequest('/api/users/register', {
      method: 'POST',
      body: JSON.stringify({ username, email, password }),
    });

    if (res.ok) {
      // Backend sets authToken cookie on registration; load authenticated session immediately
      if (res.data) {
        setCurrentUser(res.data);
      }
      await checkAuth();
      return { success: true };
    }
    return { success: false, error: res.error };
  };

  const logout = async () => {
    try {
      await apiRequest('/api/auth/logout', { method: 'POST' });
    } finally {
      setCurrentUser(null);
    }
  };

  return (
    <AuthContext.Provider value={{ currentUser, loading, login, register, logout, checkAuth }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
