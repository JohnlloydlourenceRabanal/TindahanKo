import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { authApi } from '../api/auth';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    const savedUser = localStorage.getItem('tindahanko_user');
    try {
      return savedUser ? JSON.parse(savedUser) : null;
    } catch {
      return null;
    }
  });
  const [token, setToken] = useState(() => localStorage.getItem('tindahanko_token'));
  const [loading, setLoading] = useState(true);
  const [sessionExpired, setSessionExpired] = useState(false);

  const logout = useCallback((expired = false) => {
    setToken(null);
    setUser(null);
    setSessionExpired(Boolean(expired));
    localStorage.removeItem('tindahanko_token');
    localStorage.removeItem('tindahanko_user');
  }, []);

  useEffect(() => {
    const handleExpired = () => {
      logout(true);
    };
    window.addEventListener('tindahanko:session-expired', handleExpired);
    return () => window.removeEventListener('tindahanko:session-expired', handleExpired);
  }, [logout]);

  useEffect(() => {
    async function verifyToken() {
      if (token) {
        try {
          const userData = await authApi.getCurrentUser(token);
          setUser(userData);
          localStorage.setItem('tindahanko_user', JSON.stringify(userData));
        } catch (err) {
          console.warn('Session expired or invalid token:', err);
          logout(true);
        }
      }
      setLoading(false);
    }
    verifyToken();
  }, [token, logout]);

  const login = async (username, password) => {
    const data = await authApi.login({ username, password });
    setSessionExpired(false);
    setToken(data.token);
    const userInfo = {
      userId: data.userId,
      username: data.username,
      fullName: data.fullName,
      mobileNumber: data.mobileNumber,
      email: data.email,
      role: data.role,
    };
    setUser(userInfo);
    localStorage.setItem('tindahanko_token', data.token);
    localStorage.setItem('tindahanko_user', JSON.stringify(userInfo));
    return userInfo;
  };

  const register = async (formData) => {
    const data = await authApi.register(formData);
    setSessionExpired(false);
    setToken(data.token);
    const userInfo = {
      userId: data.userId,
      username: data.username,
      fullName: data.fullName,
      mobileNumber: data.mobileNumber,
      email: data.email,
      role: data.role,
    };
    setUser(userInfo);
    localStorage.setItem('tindahanko_token', data.token);
    localStorage.setItem('tindahanko_user', JSON.stringify(userInfo));
    return userInfo;
  };

  const updateUser = (updatedFields) => {
    setUser((prev) => {
      const merged = { ...prev, ...updatedFields };
      localStorage.setItem('tindahanko_user', JSON.stringify(merged));
      return merged;
    });
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        loading,
        sessionExpired,
        clearSessionExpired: () => setSessionExpired(false),
        login,
        register,
        logout: () => logout(false),
        updateUser,
        isAuthenticated: !!token,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}
