import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import api, { getErrorMessage } from '../api/client';
import { subscribeSSE } from '../api/sse';
import { useAuth } from '../context/AuthContext';
import { useRealtime } from '../context/RealtimeContext';
import { CalendarIcon, ClockIcon, DownloadIcon, PrinterIcon } from '../components/Icons';
import {
  bucketSlotsByPeriod,
  downloadAppointmentIcs,
  getAvatarGradient,
  getInitials,
  groupSlotsByDay,
} from '../utils/calendar';

const VISIT_REASONS = [
  'General Consultation',
  'Follow-up Visit',
  'New Symptoms / Check-up',
  'Lab Report Review',
  'Prescription Renewal',
  'Other',
];

export default function ProviderDetailPage() {
  const { id } = useParams();
  const { isAuthenticated, user } = useAuth();
  const { pushToast } = useRealtime();
  const navigate = useNavigate();

  const [provider, setProvider] = useState(null);
  const [slots, setSlots] = useState([]);
  const [reviewsSummary, setReviewsSummary] = useState({ averageRating: 0, totalReviews: 0, reviews: [] });
  const [joiningWaitlist, setJoiningWaitlist] = useState(false);
  const [onWaitlist, setOnWaitlist] = useState(false);
  const [selectedDayKey, setSelectedDayKey] = useState('');
  const [liveConnected, setLiveConnected] = useState(false);
  const [slotTakenWarning, setSlotTakenWarning] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Booking formality modal state
  const [selectedSlot, setSelectedSlot] = useState(null);
  const [reasonForVisit, setReasonForVisit] = useState('General Consultation');
  const [customReason, setCustomReason] = useState('');
  const [notes, setNotes] = useState('');
  const [paymentMethod, setPaymentMethod] = useState('PAY_AT_CLINIC');
  const [agreed, setAgreed] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState('');

  // Confirmation receipt state
  const [receipt, setReceipt] = useState(null);

  const load = () => {
    setLoading(true);
    Promise.all([
      api.get(`/providers/${id}`),
      api.get(`/providers/${id}/slots`),
      api.get(`/providers/${id}/reviews`).catch(() => ({ data: { averageRating: 0, totalReviews: 0, reviews: [] } })),
    ])
      .then(([provRes, slotRes, revRes]) => {
        setProvider(provRes.data);
        setSlots(slotRes.data);
        setReviewsSummary(revRes.data || { averageRating: 0, totalReviews: 0, reviews: [] });
      })
      .catch((err) => setError(getErrorMessage(err, 'Failed to load provider details')))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  // Subscribe to live slot availability updates for this provider via SSE
  useEffect(() => {
    const unsubscribe = subscribeSSE(`/api/providers/${id}/slots/stream`, {
      onStatus: setLiveConnected,
      onEvent: (eventName, slotUpdate) => {
        if (eventName !== 'slot-update' || !slotUpdate?.id) return;

        setSlots((prev) => {
          const isFuture = new Date(slotUpdate.startTime) > new Date();
          if (slotUpdate.status === 'AVAILABLE' && isFuture) {
            const exists = prev.some((s) => s.id === slotUpdate.id);
            const next = exists
              ? prev.map((s) => (s.id === slotUpdate.id ? slotUpdate : s))
              : [...prev, slotUpdate];
            return next.sort((a, b) => new Date(a.startTime) - new Date(b.startTime));
          }
          return prev.filter((s) => s.id !== slotUpdate.id);
        });

        setSelectedSlot((current) => {
          if (current && current.id === slotUpdate.id && slotUpdate.status !== 'AVAILABLE') {
            setSlotTakenWarning('Heads up: this slot was just booked or updated by someone else. Please pick another slot.');
            pushToast({
              type: 'warning',
              title: 'Slot just taken',
              message: `The slot at ${formatTime(slotUpdate.startTime)} is no longer available.`,
            });
          }
          return current;
        });
      },
    });
    return () => unsubscribe();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id, pushToast]);

  const canBook = !isAuthenticated || user?.role === 'USER';

  const openBookingModal = (slot) => {
    if (!isAuthenticated) {
      navigate('/login');
      return;
    }
    if (user?.role !== 'USER') return;
    setSelectedSlot(slot);
    setReasonForVisit('General Consultation');
    setCustomReason('');
    setNotes('');
    setPaymentMethod('PAY_AT_CLINIC');
    setAgreed(false);
    setModalError('');
    setSlotTakenWarning('');
  };

  const closeBookingModal = () => {
    if (submitting) return;
    setSelectedSlot(null);
    setModalError('');
    setSlotTakenWarning('');
  };

  const handleConfirmBooking = async (e) => {
    e.preventDefault();
    const finalReason = reasonForVisit === 'Other' ? customReason.trim() : reasonForVisit;
    if (!finalReason) {
      setModalError('Please specify a reason for your visit.');
      return;
    }
    if (!agreed) {
      setModalError('Please accept the cancellation policy to confirm your booking.');
      return;
    }

    setSubmitting(true);
    setModalError('');
    try {
      const { data } = await api.post('/appointments', {
        slotId: selectedSlot.id,
        reasonForVisit: finalReason,
        notes: notes.trim() || undefined,
      });
      setSelectedSlot(null);
      setReceipt({ ...data, paymentMethod });
      load();
    } catch (err) {
      setModalError(getErrorMessage(err, 'Unable to book this slot. It may have just been taken.'));
      load();
    } finally {
      setSubmitting(false);
    }
  };

  const handleJoinWaitlist = async () => {
    if (!isAuthenticated) {
      navigate('/login');
      return;
    }
    setJoiningWaitlist(true);
    setError('');
    try {
      await api.post(`/providers/${id}/waitlist`);
      setOnWaitlist(true);
      pushToast({
        type: 'success',
        title: 'Added to waitlist',
        message: `You'll get a live alert as soon as a slot opens with ${provider?.name || 'this provider'}.`,
      });
    } catch (err) {
      const msg = getErrorMessage(err, 'Could not join waitlist');
      if (msg.toLowerCase().includes('already')) setOnWaitlist(true);
      setError(msg);
    } finally {
      setJoiningWaitlist(false);
    }
  };

  const dayGroups = useMemo(() => groupSlotsByDay(slots), [slots]);

  useEffect(() => {
    if (dayGroups.length === 0) {
      setSelectedDayKey('');
      return;
    }
    if (!dayGroups.some((g) => g.key === selectedDayKey)) {
      setSelectedDayKey(dayGroups[0].key);
    }
  }, [dayGroups, selectedDayKey]);

  const activeDay = dayGroups.find((g) => g.key === selectedDayKey) || dayGroups[0] || null;
  const periodBuckets = useMemo(
    () => (activeDay ? bucketSlotsByPeriod(activeDay.slots) : { Morning: [], Afternoon: [], Evening: [] }),
    [activeDay]
  );

  const formatDate = (iso) =>
    new Date(iso).toLocaleDateString(undefined, { weekday: 'short', month: 'short', day: 'numeric', year: 'numeric' });
  const formatTime = (iso) =>
    new Date(iso).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });

  if (loading) return <div className="container"><p className="muted">Loading provider...</p></div>;
  if (!provider) return <div className="container"><div className="alert alert-error">{error || 'Provider not found'}</div></div>;

  return (
    <div className="container">
      <p style={{ marginBottom: '0.75rem' }}><Link to="/providers">← Back to Providers</Link></p>

      <div className="card" style={{ marginBottom: '1.5rem' }}>
        <div className="provider-head" style={{ alignItems: 'flex-start', flexWrap: 'wrap' }}>
          <div className="avatar avatar-lg" style={{ background: getAvatarGradient(provider.id) }}>
            {getInitials(provider.name)}
          </div>
          <div style={{ flex: 1, minWidth: 220 }}>
            <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
              <span className="badge badge-info">{provider.specialization}</span>
              {reviewsSummary.totalReviews > 0 && (
                <span className="badge badge-warning">
                  ★ {Number(reviewsSummary.averageRating).toFixed(1)} ({reviewsSummary.totalReviews})
                </span>
              )}
            </div>
            <h1 style={{ marginTop: '0.4rem', fontSize: '1.75rem' }}>{provider.name}</h1>
            <p className="muted">
              {provider.qualification} · {provider.experience} years experience · Consultation Fee:{' '}
              <strong>₹{Number(provider.consultationFee).toFixed(2)}</strong>
            </p>
            <p style={{ marginTop: '0.65rem' }}>{provider.description || 'No biography provided yet.'}</p>
          </div>
        </div>
      </div>

      {error && <div className="alert alert-error">{error}</div>}

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '0.35rem' }}>
          <h2 style={{ fontSize: '1.2rem', display: 'inline-flex', alignItems: 'center', gap: '0.45rem' }}>
            <CalendarIcon size={18} /> Available Appointment Slots
          </h2>
          <div style={{ display: 'flex', gap: '0.55rem', alignItems: 'center', flexWrap: 'wrap' }}>
            {canBook && (
              <button
                type="button"
                className="btn btn-sm btn-outline"
                disabled={joiningWaitlist || onWaitlist}
                onClick={handleJoinWaitlist}
              >
                {onWaitlist ? '✓ On Waitlist' : joiningWaitlist ? 'Joining...' : 'Join Waitlist'}
              </button>
            )}
            <span className={`live-pill ${liveConnected ? 'live-pill-on' : ''}`}>
              <span className={`live-dot ${liveConnected ? 'live-dot-on' : ''}`} />
              {liveConnected ? 'Live availability' : 'Syncing...'}
            </span>
          </div>
        </div>
        <p className="muted" style={{ marginBottom: '1rem' }}>
          {canBook
            ? 'Pick a day and time chip to review visit details and confirm. Updates appear live across tabs.'
            : 'Viewing live availability in read-only mode. Only Patient accounts can book slots or join waitlists.'}
        </p>

        {slots.length === 0 ? (
          <div className="empty-state">
            <strong>No upcoming slots available</strong>
            <p>{canBook ? 'Join the waitlist to get an instant live alert the moment someone cancels a slot.' : 'No upcoming slots scheduled right now.'}</p>
            {canBook && (
              <button
                type="button"
                className="btn btn-primary btn-sm"
                style={{ marginTop: '0.85rem' }}
                disabled={joiningWaitlist || onWaitlist}
                onClick={handleJoinWaitlist}
              >
                {onWaitlist ? '✓ On Waitlist' : 'Notify Me When a Slot Opens'}
              </button>
            )}
          </div>
        ) : (
          <>
            <div className="day-strip" role="tablist" aria-label="Select appointment date">
              {dayGroups.map((g) => (
                <button
                  key={g.key}
                  type="button"
                  role="tab"
                  aria-selected={activeDay?.key === g.key}
                  className={`day-pill ${activeDay?.key === g.key ? 'day-pill-active' : ''}`}
                  onClick={() => setSelectedDayKey(g.key)}
                >
                  <span className="day-dow">{g.date.toLocaleDateString(undefined, { weekday: 'short' })}</span>
                  <span className="day-num">{g.date.toLocaleDateString(undefined, { month: 'short', day: 'numeric' })}</span>
                  <span className="day-count">{g.slots.length} {g.slots.length === 1 ? 'slot' : 'slots'}</span>
                </button>
              ))}
            </div>

            {activeDay && ['Morning', 'Afternoon', 'Evening'].map((period) => {
              const list = periodBuckets[period];
              if (!list || list.length === 0) return null;
              return (
                <div key={period} className="period-group">
                  <div className="period-label">
                    <ClockIcon size={14} /> {period} ({list.length})
                  </div>
                  <div className="time-chip-grid">
                    {list.map((s) => (
                      <button
                        key={s.id}
                        type="button"
                        className="time-chip"
                        disabled={!canBook}
                        onClick={() => openBookingModal(s)}
                      >
                        <span>{formatTime(s.startTime)}</span>
                        <small>until {formatTime(s.endTime)}</small>
                      </button>
                    ))}
                  </div>
                </div>
              );
            })}
          </>
        )}
      </div>

      {/* Patient Reviews Section */}
      <div className="card" style={{ marginTop: '1.25rem' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.75rem', flexWrap: 'wrap', marginBottom: '0.85rem' }}>
          <h2 style={{ fontSize: '1.2rem' }}>Patient Reviews</h2>
          {reviewsSummary.totalReviews > 0 ? (
            <span className="badge badge-warning" style={{ fontSize: '0.86rem' }}>
              ★ {Number(reviewsSummary.averageRating).toFixed(1)} · {reviewsSummary.totalReviews}{' '}
              {reviewsSummary.totalReviews === 1 ? 'review' : 'reviews'}
            </span>
          ) : (
            <span className="muted" style={{ fontSize: '0.86rem' }}>No reviews yet</span>
          )}
        </div>

        {reviewsSummary.reviews.length === 0 ? (
          <p className="muted">Be the first patient to leave a review after completing a visit with {provider.name}.</p>
        ) : (
          <div className="grid" style={{ gap: '0.75rem' }}>
            {reviewsSummary.reviews.map((r) => (
              <div
                key={r.id}
                style={{
                  padding: '0.85rem 1rem',
                  borderRadius: '10px',
                  background: 'var(--surface-muted)',
                  border: '1px solid var(--border)',
                }}
              >
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '0.25rem' }}>
                  <strong>{r.patientName}</strong>
                  <span style={{ color: 'var(--warning)', fontWeight: 700, letterSpacing: '0.06em' }}>
                    {'★'.repeat(r.rating)}{'☆'.repeat(Math.max(0, 5 - r.rating))}
                  </span>
                </div>
                {r.comment && <p style={{ fontSize: '0.9rem', marginBottom: '0.25rem' }}>{r.comment}</p>}
                <span className="muted" style={{ fontSize: '0.76rem' }}>
                  {new Date(r.createdAt).toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' })}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Step 1: Review & Booking Formalities Modal */}
      {selectedSlot && (
        <div className="modal-backdrop" onClick={closeBookingModal}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <div>
                <h2 style={{ fontSize: '1.3rem' }}>Confirm Appointment Details</h2>
                <p className="muted" style={{ fontSize: '0.86rem' }}>
                  Please review the slot and complete visit formalities before confirming.
                </p>
              </div>
              <button className="modal-close" onClick={closeBookingModal} aria-label="Close">×</button>
            </div>

            <div className="summary-box">
              <div className="summary-item">
                <span className="label">Provider</span>
                <strong>{provider.name}</strong>
              </div>
              <div className="summary-item">
                <span className="label">Specialization</span>
                <strong>{provider.specialization}</strong>
              </div>
              <div className="summary-item">
                <span className="label">Date</span>
                <strong>{formatDate(selectedSlot.startTime)}</strong>
              </div>
              <div className="summary-item">
                <span className="label">Time</span>
                <strong>{formatTime(selectedSlot.startTime)} – {formatTime(selectedSlot.endTime)}</strong>
              </div>
              <div className="summary-item">
                <span className="label">Patient</span>
                <strong>{user?.name}</strong>
              </div>
              <div className="summary-item">
                <span className="label">Consultation Fee</span>
                <strong>₹{Number(provider.consultationFee).toFixed(2)}</strong>
              </div>
            </div>

            {slotTakenWarning && <div className="alert alert-warning">{slotTakenWarning}</div>}
            {modalError && <div className="alert alert-error">{modalError}</div>}

            <form onSubmit={handleConfirmBooking}>
              <div className="form-group">
                <label className="form-label">Reason for Visit *</label>
                <select
                  className="form-control"
                  value={reasonForVisit}
                  onChange={(e) => setReasonForVisit(e.target.value)}
                >
                  {VISIT_REASONS.map((r) => (
                    <option key={r} value={r}>{r}</option>
                  ))}
                </select>
              </div>

              {reasonForVisit === 'Other' && (
                <div className="form-group">
                  <label className="form-label">Specify Reason *</label>
                  <input
                    className="form-control"
                    placeholder="Briefly describe your visit reason"
                    value={customReason}
                    onChange={(e) => setCustomReason(e.target.value)}
                    maxLength={255}
                    required
                  />
                </div>
              )}

              <div className="form-group">
                <label className="form-label">Symptoms / Notes for Provider (optional)</label>
                <textarea
                  className="form-control"
                  rows={3}
                  placeholder="Share relevant symptoms, medications, or questions for the doctor..."
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  maxLength={1000}
                />
              </div>

              <div className="form-group">
                <label className="form-label">Payment Preference</label>
                <div style={{ display: 'flex', gap: '0.75rem', flexWrap: 'wrap' }}>
                  <label className="btn btn-outline btn-sm" style={{ borderColor: paymentMethod === 'PAY_AT_CLINIC' ? 'var(--primary)' : undefined }}>
                    <input
                      type="radio"
                      name="payment"
                      checked={paymentMethod === 'PAY_AT_CLINIC'}
                      onChange={() => setPaymentMethod('PAY_AT_CLINIC')}
                    />
                    Pay at Clinic
                  </label>
                  <label className="btn btn-outline btn-sm" style={{ borderColor: paymentMethod === 'SIMULATED_ONLINE' ? 'var(--primary)' : undefined }}>
                    <input
                      type="radio"
                      name="payment"
                      checked={paymentMethod === 'SIMULATED_ONLINE'}
                      onChange={() => setPaymentMethod('SIMULATED_ONLINE')}
                    />
                    Online Payment (Demo)
                  </label>
                </div>
              </div>

              <label className="checkbox-row">
                <input
                  type="checkbox"
                  checked={agreed}
                  onChange={(e) => setAgreed(e.target.checked)}
                />
                <span>
                  I confirm the details above are accurate and agree to cancel at least 2 hours before the slot if I cannot attend.
                </span>
              </label>

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.6rem' }}>
                <button type="button" className="btn btn-outline" onClick={closeBookingModal} disabled={submitting}>
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary" disabled={submitting || !agreed}>
                  {submitting ? 'Confirming...' : `Confirm & Book (₹${Number(provider.consultationFee).toFixed(0)})`}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Step 2: Booking Confirmation Receipt Modal */}
      {receipt && (
        <div className="modal-backdrop" onClick={() => setReceipt(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()} style={{ textAlign: 'center' }}>
            <div className="receipt-check">✓</div>
            <h2 style={{ fontSize: '1.4rem', marginBottom: '0.3rem' }}>Appointment Confirmed</h2>
            <p className="muted" style={{ marginBottom: '0.85rem' }}>
              Your slot has been locked and confirmed instantly.
            </p>
            <div style={{ marginBottom: '1.15rem' }}>
              <span className="muted" style={{ display: 'block', fontSize: '0.78rem', marginBottom: '0.25rem' }}>
                Booking Reference
              </span>
              <span className="ref-code">{receipt.referenceCode || `#${receipt.id}`}</span>
            </div>

            <div className="summary-box" style={{ textAlign: 'left' }}>
              <div className="summary-item">
                <span className="label">Provider</span>
                <strong>{receipt.providerName}</strong>
              </div>
              <div className="summary-item">
                <span className="label">Status</span>
                <strong>{receipt.status}</strong>
              </div>
              <div className="summary-item">
                <span className="label">Date</span>
                <strong>{formatDate(receipt.slotStartTime)}</strong>
              </div>
              <div className="summary-item">
                <span className="label">Time</span>
                <strong>{formatTime(receipt.slotStartTime)} – {formatTime(receipt.slotEndTime)}</strong>
              </div>
              <div className="summary-item">
                <span className="label">Reason</span>
                <strong>{receipt.reasonForVisit || '—'}</strong>
              </div>
              <div className="summary-item">
                <span className="label">Payment</span>
                <strong>{receipt.paymentMethod === 'SIMULATED_ONLINE' ? 'Paid (Demo)' : `Pay at Clinic (₹${Number(receipt.consultationFee).toFixed(0)})`}</strong>
              </div>
            </div>

            <p className="muted" style={{ fontSize: '0.82rem', marginBottom: '1.1rem' }}>
              A confirmation notification and reminder are being processed asynchronously via RabbitMQ.
            </p>

            <div className="no-print" style={{ display: 'flex', justifyContent: 'center', gap: '0.6rem', flexWrap: 'wrap', marginBottom: '0.9rem' }}>
              <button type="button" className="btn btn-outline btn-sm" onClick={() => downloadAppointmentIcs(receipt)}>
                <DownloadIcon size={14} /> Add to Calendar (.ics)
              </button>
              <button type="button" className="btn btn-outline btn-sm" onClick={() => window.print()}>
                <PrinterIcon size={14} /> Print Receipt
              </button>
            </div>

            <div className="no-print" style={{ display: 'flex', justifyContent: 'center', gap: '0.65rem' }}>
              <button className="btn btn-outline" onClick={() => setReceipt(null)}>Done</button>
              <Link to="/patient/dashboard" className="btn btn-primary">View My Appointments</Link>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
