import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { getErrorMessage } from '../api/client';
import { ActivityIcon, ShieldIcon, ZapIcon } from '../components/Icons';

const DEMO_ACCOUNTS = [
  { label: 'Patient', email: 'patient@slotsync.com', pass: 'Patient@123' },
  { label: 'Provider', email: 'priya@slotsync.com', pass: 'Provider@123' },
  { label: 'Admin', email: 'admin@slotsync.com', pass: 'Admin@123' },
];

export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const user = await login(email, password);
      if (user.role === 'ADMIN') navigate('/admin/dashboard');
      else if (user.role === 'SERVICE_PROVIDER') navigate('/provider/dashboard');
      else navigate('/patient/dashboard');
    } catch (err) {
      setError(getErrorMessage(err, 'Invalid email or password'));
    } finally {
      setSubmitting(false);
    }
  };

  const fillDemo = (acc) => {
    setEmail(acc.email);
    setPassword(acc.pass);
    setError('');
  };

  return (
    <div className="auth-split-wrap">
      <div className="auth-showcase">
        <div>
          <span className="hero-eyebrow" style={{ background: 'rgba(255,255,255,0.14)', color: '#fff', borderColor: 'rgba(255,255,255,0.25)' }}>
            SlotSync Platform
          </span>
          <h2>Seamless, conflict-free scheduling.</h2>
          <p>
            Manage appointments, live availability, automated reminders, and verified reviews from one modern portal.
          </p>

          <div className="auth-feature-list">
            <div className="auth-feature-item">
              <span className="auth-feature-badge"><ZapIcon size={15} /></span>
              <span>Instant row-locked booking confirmations</span>
            </div>
            <div className="auth-feature-item">
              <span className="auth-feature-badge"><ActivityIcon size={15} /></span>
              <span>Live SSE notifications & waitlist alerts</span>
            </div>
            <div className="auth-feature-item">
              <span className="auth-feature-badge"><ShieldIcon size={15} /></span>
              <span>Stateless JWT & role-based portals</span>
            </div>
          </div>
        </div>

        <p style={{ fontSize: '0.78rem', opacity: 0.72, marginTop: '2rem', position: 'relative', zIndex: 1 }}>
          Trusted healthcare scheduling architecture · Spring Boot + MySQL + RabbitMQ
        </p>
      </div>

      <div className="card auth-form-panel">
        <h1 style={{ fontSize: '1.65rem', marginBottom: '0.25rem' }}>Welcome back</h1>
        <p className="muted" style={{ marginBottom: '1.35rem' }}>Sign in to continue to your SlotSync workspace.</p>

        {error && <div className="alert alert-error">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">Email address</label>
            <input
              type="email"
              className="form-control"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              required
            />
          </div>
          <div className="form-group">
            <label className="form-label">Password</label>
            <input
              type="password"
              className="form-control"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••••"
              required
            />
          </div>
          <button type="submit" className="btn btn-primary btn-lg" style={{ width: '100%' }} disabled={submitting}>
            {submitting ? 'Signing in...' : 'Sign In →'}
          </button>
        </form>

        <p className="muted" style={{ marginTop: '1.1rem', textAlign: 'center', fontSize: '0.9rem' }}>
          New to SlotSync? <Link to="/register"><strong>Create an account</strong></Link>
        </p>

        <div style={{ marginTop: '1.35rem', paddingTop: '1.1rem', borderTop: '1px solid var(--border)' }}>
          <p className="muted" style={{ fontSize: '0.78rem', fontWeight: 600 }}>Quick-fill a demo account:</p>
          <div className="demo-chip-row">
            {DEMO_ACCOUNTS.map((acc) => (
              <button key={acc.label} type="button" className="demo-chip" onClick={() => fillDemo(acc)}>
                {acc.label}
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
