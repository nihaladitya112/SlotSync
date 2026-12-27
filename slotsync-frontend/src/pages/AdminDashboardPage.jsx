import { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../api/client';
import StatusBadge from '../components/StatusBadge';

export default function AdminDashboardPage() {
  const [tab, setTab] = useState('overview');
  const [stats, setStats] = useState(null);
  const [users, setUsers] = useState([]);
  const [providers, setProviders] = useState([]);
  const [appointments, setAppointments] = useState([]);
  const [auditLogs, setAuditLogs] = useState([]);
  const [error, setError] = useState('');

  const loadAll = () => {
    setError('');
    Promise.all([
      api.get('/admin/dashboard'),
      api.get('/admin/users', { params: { size: 50 } }),
      api.get('/admin/providers', { params: { size: 50 } }),
      api.get('/admin/appointments', { params: { size: 50 } }),
      api.get('/admin/audit-logs', { params: { size: 50 } }),
    ])
      .then(([s, u, p, a, l]) => {
        setStats(s.data);
        setUsers(u.data.content || []);
        setProviders(p.data.content || []);
        setAppointments(a.data.content || []);
        setAuditLogs(l.data.content || []);
      })
      .catch((err) => setError(getErrorMessage(err, 'Failed to load admin data')));
  };

  useEffect(() => {
    loadAll();
  }, []);

  const toggleUser = async (u) => {
    try {
      await api.patch(`/admin/users/${u.id}/status`, null, { params: { enabled: !u.enabled } });
      loadAll();
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to update user'));
    }
  };

  const toggleProvider = async (p) => {
    try {
      await api.patch(`/admin/providers/${p.id}/status`, null, { params: { active: !p.active } });
      loadAll();
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to update provider'));
    }
  };

  return (
    <div className="container">
      <div className="page-header">
        <div>
          <h1>Admin Dashboard</h1>
          <p>Monitor users, providers, appointments, outbox delivery, and RabbitMQ audit logs.</p>
        </div>
        <button className="btn btn-outline btn-sm" onClick={loadAll}>Refresh</button>
      </div>

      {error && <div className="alert alert-error">{error}</div>}

      {stats && (
        <div className="grid grid-4" style={{ marginBottom: '1.25rem' }}>
          <div className="card"><div className="stat-label">Total Users</div><div className="stat-value">{stats.totalUsers}</div></div>
          <div className="card"><div className="stat-label">Providers</div><div className="stat-value">{stats.totalProviders}</div></div>
          <div className="card"><div className="stat-label">Appointments</div><div className="stat-value">{stats.totalAppointments}</div></div>
          <div className="card"><div className="stat-label">Outbox Published</div><div className="stat-value">{stats.publishedOutboxEvents}</div></div>
        </div>
      )}

      <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '1rem', flexWrap: 'wrap' }}>
        {['overview', 'users', 'providers', 'appointments', 'audit'].map((t) => (
          <button key={t} className={`btn btn-sm ${tab === t ? 'btn-primary' : 'btn-outline'}`} onClick={() => setTab(t)}>
            {t.charAt(0).toUpperCase() + t.slice(1)}
          </button>
        ))}
      </div>

      {tab === 'overview' && stats && (() => {
        const totalAppts = Math.max(1, stats.bookedAppointments + stats.completedAppointments + stats.cancelledAppointments);
        const bookedPct = (stats.bookedAppointments / totalAppts) * 100;
        const completedPct = (stats.completedAppointments / totalAppts) * 100;
        const cancelledPct = (stats.cancelledAppointments / totalAppts) * 100;

        const outboxTotal = Math.max(1, stats.pendingOutboxEvents + stats.publishedOutboxEvents + stats.failedOutboxEvents);
        const pubPct = (stats.publishedOutboxEvents / outboxTotal) * 100;
        const pendPct = (stats.pendingOutboxEvents / outboxTotal) * 100;
        const failPct = (stats.failedOutboxEvents / outboxTotal) * 100;
        const r = 42;
        const c = 2 * Math.PI * r;
        const segBooked = (bookedPct / 100) * c;
        const segCompleted = (completedPct / 100) * c;
        const segCancelled = (cancelledPct / 100) * c;

        return (
          <div className="grid grid-2">
            <div className="card">
              <h3 style={{ marginBottom: '0.9rem' }}>Appointment Breakdown</h3>
              <div className="donut-wrap">
                <svg width="110" height="110" viewBox="0 0 110 110" aria-label="Appointment distribution chart">
                  <circle cx="55" cy="55" r={r} fill="none" stroke="var(--surface-muted)" strokeWidth="14" />
                  <circle
                    cx="55" cy="55" r={r} fill="none" stroke="var(--info)" strokeWidth="14"
                    strokeDasharray={`${segBooked} ${c - segBooked}`}
                    strokeDashoffset="0" transform="rotate(-90 55 55)"
                  />
                  <circle
                    cx="55" cy="55" r={r} fill="none" stroke="var(--success)" strokeWidth="14"
                    strokeDasharray={`${segCompleted} ${c - segCompleted}`}
                    strokeDashoffset={-segBooked} transform="rotate(-90 55 55)"
                  />
                  <circle
                    cx="55" cy="55" r={r} fill="none" stroke="var(--danger)" strokeWidth="14"
                    strokeDasharray={`${segCancelled} ${c - segCancelled}`}
                    strokeDashoffset={-(segBooked + segCompleted)} transform="rotate(-90 55 55)"
                  />
                  <text x="55" y="59" textAnchor="middle" fill="var(--text)" fontSize="18" fontWeight="800">
                    {stats.totalAppointments}
                  </text>
                </svg>
                <div style={{ flex: 1, minWidth: 160 }}>
                  <div className="bar-row">
                    <div className="bar-meta"><span>Booked</span><strong>{stats.bookedAppointments} ({bookedPct.toFixed(0)}%)</strong></div>
                    <div className="bar-track"><div className="bar-fill" style={{ width: `${bookedPct}%`, background: 'var(--info)' }} /></div>
                  </div>
                  <div className="bar-row">
                    <div className="bar-meta"><span>Completed</span><strong>{stats.completedAppointments} ({completedPct.toFixed(0)}%)</strong></div>
                    <div className="bar-track"><div className="bar-fill" style={{ width: `${completedPct}%`, background: 'var(--success)' }} /></div>
                  </div>
                  <div className="bar-row" style={{ marginBottom: 0 }}>
                    <div className="bar-meta"><span>Cancelled</span><strong>{stats.cancelledAppointments} ({cancelledPct.toFixed(0)}%)</strong></div>
                    <div className="bar-track"><div className="bar-fill" style={{ width: `${cancelledPct}%`, background: 'var(--danger)' }} /></div>
                  </div>
                </div>
              </div>
            </div>

            <div className="card">
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.9rem' }}>
                <h3>Transactional Outbox Health</h3>
                <span className={`badge ${stats.failedOutboxEvents > 0 ? 'badge-danger' : 'badge-success'}`}>
                  {pubPct.toFixed(0)}% Delivered
                </span>
              </div>
              <div className="bar-row">
                <div className="bar-meta"><span>Published to RabbitMQ</span><strong>{stats.publishedOutboxEvents}</strong></div>
                <div className="bar-track"><div className="bar-fill" style={{ width: `${pubPct}%`, background: 'var(--success)' }} /></div>
              </div>
              <div className="bar-row">
                <div className="bar-meta"><span>Pending Relay</span><strong>{stats.pendingOutboxEvents}</strong></div>
                <div className="bar-track"><div className="bar-fill" style={{ width: `${pendPct}%`, background: 'var(--warning)' }} /></div>
              </div>
              <div className="bar-row" style={{ marginBottom: 0 }}>
                <div className="bar-meta"><span>Failed (Needs Retry)</span><strong>{stats.failedOutboxEvents}</strong></div>
                <div className="bar-track"><div className="bar-fill" style={{ width: `${failPct}%`, background: 'var(--danger)' }} /></div>
              </div>
            </div>
          </div>
        );
      })()}

      {tab === 'users' && (
        <div className="card table-wrap">
          <table>
            <thead><tr><th>ID</th><th>Name</th><th>Email</th><th>Role</th><th>Status</th><th>Action</th></tr></thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id}>
                  <td>{u.id}</td>
                  <td>{u.name}</td>
                  <td>{u.email}</td>
                  <td><span className="badge badge-info">{u.role}</span></td>
                  <td><StatusBadge status={u.enabled ? 'ACTIVE' : 'INACTIVE'} /></td>
                  <td>
                    <button className="btn btn-outline btn-sm" onClick={() => toggleUser(u)}>
                      {u.enabled ? 'Disable' : 'Enable'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'providers' && (
        <div className="card table-wrap">
          <table>
            <thead><tr><th>ID</th><th>Name</th><th>Specialization</th><th>Fee</th><th>Status</th><th>Action</th></tr></thead>
            <tbody>
              {providers.map((p) => (
                <tr key={p.id}>
                  <td>{p.id}</td>
                  <td>{p.name}</td>
                  <td>{p.specialization}</td>
                  <td>₹{Number(p.consultationFee).toFixed(0)}</td>
                  <td><StatusBadge status={p.active ? 'ACTIVE' : 'INACTIVE'} /></td>
                  <td>
                    <button className="btn btn-outline btn-sm" onClick={() => toggleProvider(p)}>
                      {p.active ? 'Deactivate' : 'Activate'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'appointments' && (
        <div className="card table-wrap">
          <table>
            <thead><tr><th>ID</th><th>Patient</th><th>Provider</th><th>Slot</th><th>Status</th></tr></thead>
            <tbody>
              {appointments.map((a) => (
                <tr key={a.id}>
                  <td>#{a.id}</td>
                  <td>{a.patientName}</td>
                  <td>{a.providerName}</td>
                  <td>{new Date(a.slotStartTime).toLocaleString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })}</td>
                  <td><StatusBadge status={a.status} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {tab === 'audit' && (
        <div className="card table-wrap">
          {auditLogs.length === 0 ? (
            <p className="muted">No audit logs recorded yet (start RabbitMQ to consume outbox events).</p>
          ) : (
            <table>
              <thead><tr><th>Time</th><th>Action</th><th>Appointment</th><th>Details</th></tr></thead>
              <tbody>
                {auditLogs.map((l) => (
                  <tr key={l.id}>
                    <td>{new Date(l.createdAt).toLocaleString()}</td>
                    <td><span className="badge badge-info">{l.action}</span></td>
                    <td>#{l.appointmentId}</td>
                    <td className="muted">{l.details}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>
      )}
    </div>
  );
}
