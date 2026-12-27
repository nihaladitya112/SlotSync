import { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../api/client';
import { useRealtime } from '../context/RealtimeContext';

export default function NotificationsPage() {
  const { latestNotification, connected, decrementUnread, refreshUnreadCount } = useRealtime();
  const [items, setItems] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = () => {
    setLoading(true);
    api.get('/notifications', { params: { size: 30 } })
      .then((res) => {
        setItems(res.data.content || []);
        refreshUnreadCount();
      })
      .catch((err) => setError(getErrorMessage(err, 'Failed to load notifications')))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Prepend new notifications pushed live via SSE from RabbitMQ consumers
  useEffect(() => {
    if (!latestNotification?.id) return;
    setItems((prev) => {
      if (prev.some((n) => n.id === latestNotification.id)) return prev;
      return [latestNotification, ...prev];
    });
  }, [latestNotification]);

  const markRead = async (id) => {
    try {
      await api.patch(`/notifications/${id}/read`);
      setItems((prev) => prev.map((n) => (n.id === id ? { ...n, read: true } : n)));
      decrementUnread();
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to mark as read'));
    }
  };

  return (
    <div className="container">
      <div className="page-header">
        <div>
          <h1>
            Notifications{' '}
            <span className={`live-pill ${connected ? 'live-pill-on' : ''}`}>
              <span className={`live-dot ${connected ? 'live-dot-on' : ''}`} />
              {connected ? 'Live' : 'Reconnecting'}
            </span>
          </h1>
          <p>Booking confirmations, cancellations, and reminders streamed in real time from RabbitMQ.</p>
        </div>
        <button className="btn btn-outline btn-sm" onClick={load}>Refresh</button>
      </div>

      {error && <div className="alert alert-error">{error}</div>}

      {loading ? (
        <p className="muted">Loading notifications...</p>
      ) : items.length === 0 ? (
        <div className="card"><p className="muted">No notifications yet.</p></div>
      ) : (
        <div className="grid">
          {items.map((n) => (
            <div
              key={n.id}
              className="card"
              style={{
                borderLeft: n.read ? '4px solid var(--border)' : '4px solid var(--primary)',
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                gap: '1rem',
              }}
            >
              <div>
                <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', marginBottom: '0.25rem' }}>
                  <span className="badge badge-info">{n.type}</span>
                  <span className="muted" style={{ fontSize: '0.78rem' }}>{new Date(n.createdAt).toLocaleString()}</span>
                </div>
                <strong>{n.title}</strong>
                <p className="muted">{n.message}</p>
              </div>
              {!n.read && (
                <button className="btn btn-outline btn-sm" onClick={() => markRead(n.id)}>Mark Read</button>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
