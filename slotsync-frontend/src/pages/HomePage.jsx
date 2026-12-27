import { Link } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { ActivityIcon, BellIcon, CalendarIcon, ClockIcon, ShieldIcon, ZapIcon } from '../components/Icons';

export default function HomePage() {
  const { isAuthenticated, user } = useAuth();
  const canBrowseProviders = !isAuthenticated || user?.role === 'USER';

  const dashboardPath =
    user?.role === 'ADMIN'
      ? '/admin/dashboard'
      : user?.role === 'SERVICE_PROVIDER'
      ? '/provider/dashboard'
      : '/patient/dashboard';

  return (
    <div className="container">
      {/* Asymmetric Flagship Hero */}
      <section className="hero-modern">
        <div>
          <span className="hero-eyebrow">
            <span className="live-dot live-dot-on" />
            Real-time SSE + RabbitMQ Outbox
          </span>
          <h1 className="hero-title">
            Healthcare booking that <span className="gradient-text">never double-books.</span>
          </h1>
          <p className="hero-subtitle">
            SlotSync pairs instant MySQL InnoDB row-level locking with live availability updates,
            automated waitlist alerts, deadlock-free rescheduling, and verified post-visit reviews.
          </p>

          <div className="hero-cta-row">
            {canBrowseProviders && (
              <Link to="/providers" className="btn btn-primary btn-lg">
                Browse Specialists →
              </Link>
            )}
            {!isAuthenticated ? (
              <Link to="/register" className="btn btn-outline btn-lg">
                Create Free Account
              </Link>
            ) : (
              <Link
                to={dashboardPath}
                className={`btn btn-lg ${canBrowseProviders ? 'btn-outline' : 'btn-primary'}`}
              >
                Open My Dashboard →
              </Link>
            )}
          </div>

          <div className="hero-stats">
            <div className="hero-stat">
              <strong>0%</strong>
              <span>Double-booking rate</span>
            </div>
            <div className="hero-stat">
              <strong>Live SSE</strong>
              <span>Instant slot sync</span>
            </div>
            <div className="hero-stat">
              <strong>At-least-once</strong>
              <span>Outbox + DLQ delivery</span>
            </div>
          </div>
        </div>

        {/* Floating Live Booking Card Mockup */}
        <div className="hero-visual" aria-hidden="true">
          <div className="preview-card">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '0.9rem' }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: '0.75rem' }}>
                <div className="avatar" style={{ background: 'linear-gradient(135deg, #0d9488, #0284c7)' }}>PS</div>
                <div>
                  <strong style={{ display: 'block', fontSize: '0.96rem' }}>Dr. Priya Sharma</strong>
                  <span className="muted" style={{ fontSize: '0.78rem' }}>Cardiology · ★ 4.9</span>
                </div>
              </div>
              <span className="live-pill live-pill-on">
                <span className="live-dot live-dot-on" />
                Live
              </span>
            </div>

            <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.78rem', color: 'var(--text-muted)' }}>
              <span>Tomorrow · Morning Slots</span>
              <span style={{ fontWeight: 700, color: 'var(--primary)' }}>₹1,200</span>
            </div>

            <div className="preview-slots">
              <div className="preview-slot taken">09:00 AM</div>
              <div className="preview-slot selected">09:30 AM</div>
              <div className="preview-slot">10:00 AM</div>
              <div className="preview-slot">10:30 AM</div>
              <div className="preview-slot taken">11:00 AM</div>
              <div className="preview-slot">11:30 AM</div>
            </div>

            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', paddingTop: '0.75rem', borderTop: '1px solid var(--border)', fontSize: '0.8rem' }}>
              <span className="muted">Pessimistic Lock Active</span>
              <span className="badge badge-success">Verified Ready</span>
            </div>
          </div>

          <div className="preview-float-toast">
            <span className="preview-check-dot">✓</span>
            <div>
              <strong style={{ display: 'block' }}>Appointment Confirmed</strong>
              <span className="muted">Event relayed via RabbitMQ → live toast pushed</span>
            </div>
          </div>
        </div>
      </section>

      {/* How It Works */}
      <section className="section-block">
        <div className="section-heading">
          <h2>How SlotSync works</h2>
          <p>From picking a specialist to receiving live reminders and post-visit review prompts.</p>
        </div>
        <div className="grid grid-3">
          <div className="card step-card">
            <div className="step-num">1</div>
            <h3>Pick a Live Slot</h3>
            <p className="muted" style={{ marginTop: '0.35rem', fontSize: '0.92rem' }}>
              Browse specialists by specialty and view real-time availability grouped into Morning, Afternoon, and Evening chips.
            </p>
          </div>
          <div className="card step-card">
            <div className="step-num">2</div>
            <h3>Atomic Confirmation</h3>
            <p className="muted" style={{ marginTop: '0.35rem', fontSize: '0.92rem' }}>
              MySQL InnoDB locks the slot row with <code>SELECT FOR UPDATE</code> and issues a unique booking reference + <code>.ics</code> invite.
            </p>
          </div>
          <div className="card step-card">
            <div className="step-num">3</div>
            <h3>Async Alerts & Reviews</h3>
            <p className="muted" style={{ marginTop: '0.35rem', fontSize: '0.92rem' }}>
              RabbitMQ fans out confirmations, cancellations, waitlist openings, reminders, and review prompts right to your browser.
            </p>
          </div>
        </div>
      </section>

      {/* Feature Bento Grid */}
      <section className="section-block">
        <div className="section-heading">
          <h2>Engineered like a flagship product</h2>
          <p>Every workflow is backed by reliable distributed patterns and crisp, responsive UI.</p>
        </div>
        <div className="bento-grid">
          <div className="card bento-card">
            <div className="bento-icon" style={{ background: 'linear-gradient(135deg, #0d9488, #14b8a6)' }}>
              <ZapIcon />
            </div>
            <h3>Zero Race Conditions</h3>
            <p className="muted" style={{ marginTop: '0.4rem', fontSize: '0.9rem' }}>
              Three-layer safety: ACID transaction, pessimistic row lock, and a MySQL generated-column unique index allowing safe re-booking after cancellations.
            </p>
          </div>
          <div className="card bento-card">
            <div className="bento-icon" style={{ background: 'linear-gradient(135deg, #0284c7, #38bdf8)' }}>
              <ActivityIcon />
            </div>
            <h3>Outbox + RabbitMQ + SSE</h3>
            <p className="muted" style={{ marginTop: '0.4rem', fontSize: '0.9rem' }}>
              Transactional outbox relays events to topic, fanout, retry, and dead-letter exchanges—streamed live to browsers with manual acks and idempotency.
            </p>
          </div>
          <div className="card bento-card">
            <div className="bento-icon" style={{ background: 'linear-gradient(135deg, #4f46e5, #818cf8)' }}>
              <CalendarIcon size={20} />
            </div>
            <h3>Bulk Schedule Generator</h3>
            <p className="muted" style={{ marginTop: '0.4rem', fontSize: '0.9rem' }}>
              Providers generate weeks of slots in one click with weekday filters, custom durations, and automatic break & overlap skipping.
            </p>
          </div>
          <div className="card bento-card">
            <div className="bento-icon" style={{ background: 'linear-gradient(135deg, #d97706, #fbbf24)' }}>
              <BellIcon size={20} />
            </div>
            <h3>Smart Waitlist Alerts</h3>
            <p className="muted" style={{ marginTop: '0.4rem', fontSize: '0.9rem' }}>
              Full schedule? Join the waitlist. When anyone cancels, RabbitMQ's fanout exchange notifies the next waiting patient instantly.
            </p>
          </div>
          <div className="card bento-card">
            <div className="bento-icon" style={{ background: 'linear-gradient(135deg, #059669, #34d399)' }}>
              <ClockIcon size={20} />
            </div>
            <h3>Deadlock-Free Reschedule</h3>
            <p className="muted" style={{ marginTop: '0.4rem', fontSize: '0.9rem' }}>
              Move appointments atomically in one step—locks are acquired in ascending slot ID order so concurrent swaps never deadlock.
            </p>
          </div>
          <div className="card bento-card">
            <div className="bento-icon" style={{ background: 'linear-gradient(135deg, #e11d48, #fb7185)' }}>
              <ShieldIcon />
            </div>
            <h3>Strict Role-Based Security</h3>
            <p className="muted" style={{ marginTop: '0.4rem', fontSize: '0.9rem' }}>
              Dedicated portals for Patients, Providers, and Admins with stateless JWT auth, BCrypt passwords, and verified post-visit reviews.
            </p>
          </div>
        </div>
      </section>

      {/* Bottom CTA Banner */}
      <section className="cta-banner">
        <h2>Ready to experience modern scheduling?</h2>
        <p>
          {isAuthenticated
            ? 'Jump straight into your personalized portal and manage appointments in real time.'
            : 'Create an account in seconds or explore with the seeded Patient, Provider, and Admin demo logins.'}
        </p>
        <div style={{ display: 'flex', justifyContent: 'center', gap: '0.75rem', flexWrap: 'wrap' }}>
          {!isAuthenticated ? (
            <>
              <Link to="/register" className="btn btn-lg" style={{ background: '#fff', color: '#0f766e' }}>
                Get Started Free
              </Link>
              <Link to="/login" className="btn btn-lg" style={{ background: 'rgba(255,255,255,0.14)', color: '#fff', border: '1px solid rgba(255,255,255,0.35)' }}>
                Try Demo Accounts
              </Link>
            </>
          ) : (
            <Link to={dashboardPath} className="btn btn-lg" style={{ background: '#fff', color: '#0f766e' }}>
              Go to Dashboard →
            </Link>
          )}
        </div>
      </section>
    </div>
  );
}
