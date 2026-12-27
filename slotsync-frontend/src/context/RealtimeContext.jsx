import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { useAuth } from './AuthContext';
import api from '../api/client';
import { subscribeSSE } from '../api/sse';

const RealtimeContext = createContext(null);

export function RealtimeProvider({ children }) {
  const { token, isAuthenticated } = useAuth();
  const [connected, setConnected] = useState(false);
  const [unreadCount, setUnreadCount] = useState(0);
  const [toasts, setToasts] = useState([]);
  const [latestNotification, setLatestNotification] = useState(null);
  const toastSeq = useRef(0);

  const dismissToast = useCallback((id) => {
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const pushToast = useCallback((toast) => {
    const id = ++toastSeq.current;
    const item = {
      id,
      type: toast.type || 'info',
      title: toast.title || 'Update',
      message: toast.message || '',
      href: toast.href || null,
    };
    setToasts((prev) => [item, ...prev].slice(0, 4));
    setTimeout(() => {
      setToasts((prev) => prev.filter((t) => t.id !== id));
    }, 5500);
  }, []);

  const refreshUnreadCount = useCallback(() => {
    if (!isAuthenticated) {
      setUnreadCount(0);
      return;
    }
    api.get('/notifications/unread-count')
      .then((res) => setUnreadCount(res.data.unreadCount || 0))
      .catch(() => {});
  }, [isAuthenticated]);

  const decrementUnread = useCallback(() => {
    setUnreadCount((prev) => Math.max(0, prev - 1));
  }, []);

  useEffect(() => {
    if (!isAuthenticated || !token) {
      setConnected(false);
      setUnreadCount(0);
      setLatestNotification(null);
      return undefined;
    }

    refreshUnreadCount();

    const unsubscribe = subscribeSSE('/api/notifications/stream', {
      token,
      onStatus: setConnected,
      onEvent: (eventName, payload) => {
        if (eventName === 'notification' && payload) {
          setLatestNotification(payload);
          setUnreadCount((prev) => prev + 1);
          pushToast({
            type: payload.type === 'CANCELLATION' ? 'warning' : 'success',
            title: payload.title,
            message: payload.message,
            href: '/notifications',
          });
        }
      },
    });

    return () => {
      unsubscribe();
    };
  }, [isAuthenticated, token, refreshUnreadCount, pushToast]);

  return (
    <RealtimeContext.Provider
      value={{
        connected,
        unreadCount,
        latestNotification,
        toasts,
        pushToast,
        dismissToast,
        refreshUnreadCount,
        decrementUnread,
      }}
    >
      {children}
    </RealtimeContext.Provider>
  );
}

export function useRealtime() {
  const ctx = useContext(RealtimeContext);
  if (!ctx) throw new Error('useRealtime must be used inside RealtimeProvider');
  return ctx;
}
