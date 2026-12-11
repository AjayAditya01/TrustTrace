import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { authApi } from '../api/authApi';
import { profileApi } from '../api/profileApi';

const AuthContext = createContext(null);

function readStoredAuth() {
  const savedToken = localStorage.getItem('skillsift_token');
  const savedUser = localStorage.getItem('skillsift_user');
  if (savedToken && savedUser) {
    try {
      return { token: savedToken, user: JSON.parse(savedUser) };
    } catch {
      localStorage.removeItem('skillsift_token');
      localStorage.removeItem('skillsift_user');
    }
  }
  return { token: null, user: null };
}

export function AuthProvider({ children }) {
  const [initial] = useState(readStoredAuth);
  const [user, setUser] = useState(initial.user);
  const [token, setToken] = useState(initial.token);
  const [loading, setLoading] = useState(Boolean(initial.token));

  const logout = useCallback(() => {
    setToken(null);
    setUser(null);
    localStorage.removeItem('skillsift_token');
    localStorage.removeItem('skillsift_user');
  }, []);

  const updateUser = useCallback((partialUser) => {
    setUser((prev) => {
      const next = { ...(prev || {}), ...partialUser };
      localStorage.setItem('skillsift_user', JSON.stringify(next));
      return next;
    });
  }, []);

  useEffect(() => {
    const handleUnauthorized = () => {
      logout();
    };
    window.addEventListener('auth:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('auth:unauthorized', handleUnauthorized);
  }, [logout]);

  useEffect(() => {
    if (!initial.token) {
      setLoading(false);
      return;
    }

    let cancelled = false;
    profileApi
      .getProfile()
      .then((profile) => {
        if (cancelled) return;
        const syncedUser = {
          id: profile.id,
          name: profile.name,
          email: profile.email,
          education: profile.education,
          college: profile.college,
        };
        setUser(syncedUser);
        localStorage.setItem('skillsift_user', JSON.stringify(syncedUser));
      })
      .catch((err) => {
        if (cancelled) return;
        if (err.response?.status === 401) {
          logout();
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [initial.token, logout]);

  const saveSession = (data) => {
    const authUser = {
      id: data.id,
      name: data.name,
      email: data.email,
      education: data.education,
      college: data.college,
    };

    setToken(data.token);
    setUser(authUser);
    localStorage.setItem('skillsift_token', data.token);
    localStorage.setItem('skillsift_user', JSON.stringify(authUser));
    return data;
  };

  const login = async (credentials) => {
    const data = await authApi.login(credentials);
    return saveSession(data);
  };

  const register = async (userData) => {
    const data = await authApi.register(userData);
    return saveSession(data);
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        token,
        isAuthenticated: !!token,
        loading,
        login,
        register,
        logout,
        updateUser,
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
