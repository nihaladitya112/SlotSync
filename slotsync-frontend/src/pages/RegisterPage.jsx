import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { getErrorMessage } from '../api/client';
import { BellIcon, CalendarIcon, ShieldIcon } from '../components/Icons';

export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    name: '',
    email: '',
    password: '',
    role: 'USER',
    specialization: '',
    qualification: '',
    experience: 0,
    consultationFee: 500,
    description: '',
  });
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const update = (k, v) => setForm((prev) => ({ ...prev, [k]: v }));

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSubmitting(true);
    try {
      const payload = {
        name: form.name,
        email: form.email,
        password: form.password,
        role: form.role,
      };
      if (form.role === 'SERVICE_PROVIDER') {
        payload.specialization = form.specialization;
        payload.qualification = form.qualification;
        payload.experience = Number(form.experience);
        payload.consultationFee = Number(form.consultationFee);
        payload.description = form.description;
      }
      const user = await register(payload);
      navigate(user.role === 'SERVICE_PROVIDER' ? '/provider/dashboard' : '/patient/dashboard');
    } catch (err) {
      setError(getErrorMessage(err, 'Registration failed'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-split-wrap">
      <div className="auth-showcase">
        <div>
          <span className="hero-eyebrow" style={{ background: 'rgba(255,255,255,0.14)', color: '#fff', borderColor: 'rgba(255,255,255,0.25)' }}>
            Get Started Free
          </span>
          <h2>Built for both patients and specialists.</h2>
          <p>
            Join SlotSync to book appointments in seconds or publish your recurring weekly clinic schedule effortlessly.
          </p>

          <div className="auth-feature-list">
            <div className="auth-feature-item">
              <span className="auth-feature-badge"><CalendarIcon size={15} /></span>
              <span>Interactive day-picker & .ics calendar invites</span>
            </div>
            <div className="auth-feature-item">
              <span className="auth-feature-badge"><BellIcon size={15} /></span>
              <span>Automatic waitlist & appointment reminders</span>
            </div>
            <div className="auth-feature-item">
              <span className="auth-feature-badge"><ShieldIcon size={15} /></span>
              <span>Encrypted passwords & private dashboards</span>
            </div>
          </div>
        </div>

        <p style={{ fontSize: '0.78rem', opacity: 0.72, marginTop: '2rem', position: 'relative', zIndex: 1 }}>
          Switch between Patient or Service Provider setup anytime during registration.
        </p>
      </div>

      <div className="card auth-form-panel">
        <h1 style={{ fontSize: '1.6rem', marginBottom: '0.25rem' }}>Create your account</h1>
        <p className="muted" style={{ marginBottom: '1.25rem' }}>Choose your role and get started in under a minute.</p>

        {error && <div className="alert alert-error">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="form-group">
            <label className="form-label">I am joining as a</label>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.5rem' }}>
              <button
                type="button"
                className={`btn btn-sm ${form.role === 'USER' ? 'btn-primary' : 'btn-outline'}`}
                onClick={() => update('role', 'USER')}
              >
                Patient
              </button>
              <button
                type="button"
                className={`btn btn-sm ${form.role === 'SERVICE_PROVIDER' ? 'btn-primary' : 'btn-outline'}`}
                onClick={() => update('role', 'SERVICE_PROVIDER')}
              >
                Service Provider
              </button>
            </div>
          </div>

          <div className="form-group">
            <label className="form-label">Full Name</label>
            <input className="form-control" placeholder="e.g. Aarav Mehta" value={form.name} onChange={(e) => update('name', e.target.value)} required />
          </div>
          <div className="form-row">
            <div className="form-group">
              <label className="form-label">Email</label>
              <input type="email" className="form-control" placeholder="you@example.com" value={form.email} onChange={(e) => update('email', e.target.value)} required />
            </div>
            <div className="form-group">
              <label className="form-label">Password</label>
              <input type="password" className="form-control" placeholder="Min. 6 characters" minLength={6} value={form.password} onChange={(e) => update('password', e.target.value)} required />
            </div>
          </div>

          {form.role === 'SERVICE_PROVIDER' && (
            <>
              <div className="form-row">
                <div className="form-group">
                  <label className="form-label">Specialization</label>
                  <input className="form-control" placeholder="e.g. Cardiology" value={form.specialization} onChange={(e) => update('specialization', e.target.value)} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Qualification</label>
                  <input className="form-control" placeholder="e.g. MBBS, MD" value={form.qualification} onChange={(e) => update('qualification', e.target.value)} required />
                </div>
              </div>
              <div className="form-row">
                <div className="form-group">
                  <label className="form-label">Experience (years)</label>
                  <input type="number" min={0} className="form-control" value={form.experience} onChange={(e) => update('experience', e.target.value)} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Consultation Fee (₹)</label>
                  <input type="number" min={0} step="0.01" className="form-control" value={form.consultationFee} onChange={(e) => update('consultationFee', e.target.value)} required />
                </div>
              </div>
              <div className="form-group">
                <label className="form-label">Bio / Description</label>
                <textarea className="form-control" rows={2} placeholder="Brief overview of your practice..." value={form.description} onChange={(e) => update('description', e.target.value)} />
              </div>
            </>
          )}

          <button type="submit" className="btn btn-primary btn-lg" style={{ width: '100%' }} disabled={submitting}>
            {submitting ? 'Creating account...' : 'Create Account →'}
          </button>
        </form>

        <p className="muted" style={{ marginTop: '1rem', textAlign: 'center', fontSize: '0.9rem' }}>
          Already have an account? <Link to="/login"><strong>Sign in</strong></Link>
        </p>
      </div>
    </div>
  );
}
