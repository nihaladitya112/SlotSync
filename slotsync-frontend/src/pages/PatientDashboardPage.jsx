import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { getErrorMessage } from '../api/client';
import StatusBadge from '../components/StatusBadge';
import { DownloadIcon } from '../components/Icons';
import { downloadAppointmentIcs } from '../utils/calendar';
import { useRealtime } from '../context/RealtimeContext';

export default function PatientDashboardPage() {
  const { pushToast } = useRealtime();
  const [data, setData] = useState({ content: [], page: 0, totalPages: 0 });
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  // Reschedule modal state
  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [availableSlots, setAvailableSlots] = useState([]);
  const [loadingSlots, setLoadingSlots] = useState(false);
  const [selectedNewSlotId, setSelectedNewSlotId] = useState(null);
  const [rescheduling, setRescheduling] = useState(false);
  const [modalError, setModalError] = useState('');

  // Waitlist state
  const [waitlist, setWaitlist] = useState([]);

  // Review state
  const [reviewedIds, setReviewedIds] = useState([]);
  const [reviewTarget, setReviewTarget] = useState(null);
  const [rating, setRating] = useState(5);
  const [reviewComment, setReviewComment] = useState('');
  const [submittingReview, setSubmittingReview] = useState(false);
  const [reviewError, setReviewError] = useState('');

  const load = (targetPage = page, targetStatus = status) => {
    setLoading(true);
    setError('');
    api.get('/appointments/my', {
      params: { status: targetStatus || undefined, page: targetPage, size: 10 },
    })
      .then((res) => setData(res.data))
      .catch((err) => setError(getErrorMessage(err, 'Failed to load appointments')))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    load(page, status);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [page, status]);

  const loadExtras = () => {
    api.get('/waitlist/my')
      .then((res) => setWaitlist(res.data || []))
      .catch(() => {});
    api.get('/reviews/my-appointment-ids')
      .then((res) => setReviewedIds(res.data || []))
      .catch(() => {});
  };

  useEffect(() => {
    loadExtras();
  }, []);

  const handleLeaveWaitlist = async (entryId) => {
    try {
      await api.delete(`/waitlist/${entryId}`);
      setWaitlist((prev) => prev.filter((w) => w.id !== entryId));
      pushToast({ type: 'info', title: 'Removed from waitlist', message: 'You will no longer receive alerts for this provider.' });
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to leave waitlist'));
    }
  };

  const openReviewModal = (appt) => {
    setReviewTarget(appt);
    setRating(5);
    setReviewComment('');
    setReviewError('');
  };

  const handleSubmitReview = async (e) => {
    e.preventDefault();
    if (!reviewTarget) return;
    setSubmittingReview(true);
    setReviewError('');
    try {
      await api.post(`/appointments/${reviewTarget.id}/review`, {
        rating,
        comment: reviewComment.trim() || null,
      });
      setReviewedIds((prev) => [...prev, reviewTarget.id]);
      pushToast({
        type: 'success',
        title: 'Thank you for your review!',
        message: `Your ${rating}-star rating for ${reviewTarget.providerName} has been published.`,
      });
      setReviewTarget(null);
    } catch (err) {
      setReviewError(getErrorMessage(err, 'Failed to submit review'));
    } finally {
      setSubmittingReview(false);
    }
  };

  const handleCancel = async (id) => {
    const reason = window.prompt('Optional cancellation reason:');
    if (reason === null) return;
    setError('');
    setSuccess('');
    try {
      await api.patch(`/appointments/${id}/cancel`, { reason });
      setSuccess(`Appointment #${id} cancelled. The slot is available again.`);
      load(page, status);
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to cancel appointment'));
    }
  };

  const openRescheduleModal = async (appt) => {
    setRescheduleTarget(appt);
    setSelectedNewSlotId(null);
    setModalError('');
    setLoadingSlots(true);
    try {
      const { data: slotList } = await api.get(`/providers/${appt.providerId}/slots`);
      setAvailableSlots((slotList || []).filter((s) => s.id !== appt.slotId));
    } catch (err) {
      setModalError(getErrorMessage(err, 'Failed to load available slots'));
      setAvailableSlots([]);
    } finally {
      setLoadingSlots(false);
    }
  };

  const handleConfirmReschedule = async () => {
    if (!rescheduleTarget || !selectedNewSlotId) return;
    setRescheduling(true);
    setModalError('');
    setError('');
    setSuccess('');
    try {
      await api.patch(`/appointments/${rescheduleTarget.id}/reschedule`, {
        newSlotId: selectedNewSlotId,
      });
      const msg = `Appointment ${rescheduleTarget.referenceCode || `#${rescheduleTarget.id}`} rescheduled successfully.`;
      setSuccess(msg);
      pushToast({ type: 'success', title: 'Appointment rescheduled', message: msg });
      setRescheduleTarget(null);
      load(page, status);
    } catch (err) {
      setModalError(getErrorMessage(err, 'Unable to reschedule. Please pick another slot.'));
    } finally {
      setRescheduling(false);
    }
  };

  return (
    <div className="container">
      <div className="page-header">
        <div>
          <h1>My Appointments</h1>
          <p>View upcoming visits, booking status, and appointment history.</p>
        </div>
        <Link to="/providers" className="btn btn-primary">Book New Appointment</Link>
      </div>

      <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '1rem', flexWrap: 'wrap' }}>
        {['', 'BOOKED', 'COMPLETED', 'CANCELLED'].map((st) => (
          <button
            key={st || 'ALL'}
            className={`btn btn-sm ${status === st ? 'btn-primary' : 'btn-outline'}`}
            onClick={() => { setStatus(st); setPage(0); }}
          >
            {st || 'All'}
          </button>
        ))}
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {success && <div className="alert alert-success">{success}</div>}

      <div className="card">
        {loading ? (
          <p className="muted">Loading appointments...</p>
        ) : data.content.length === 0 ? (
          <div className="empty-state">
            <strong>No appointments found</strong>
            <p>Book a consultation with one of our specialists to get started.</p>
          </div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Reference</th>
                  <th>Provider</th>
                  <th>Reason</th>
                  <th>Slot Time</th>
                  <th>Fee</th>
                  <th>Status</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                {data.content.map((a) => (
                  <tr key={a.id}>
                    <td><span style={{ fontFamily: 'monospace', fontWeight: 700, fontSize: '0.82rem' }}>{a.referenceCode || `#${a.id}`}</span></td>
                    <td>
                      <strong>{a.providerName}</strong>
                      <div className="muted" style={{ fontSize: '0.78rem' }}>{a.specialization}</div>
                    </td>
                    <td>{a.reasonForVisit || '—'}</td>
                    <td>
                      {new Date(a.slotStartTime).toLocaleString([], {
                        month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit',
                      })}
                    </td>
                    <td>₹{Number(a.consultationFee).toFixed(0)}</td>
                    <td><StatusBadge status={a.status} /></td>
                    <td>
                      {a.status === 'BOOKED' ? (
                        <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
                          <button
                            type="button"
                            className="btn btn-outline btn-sm"
                            onClick={() => openRescheduleModal(a)}
                          >
                            Reschedule
                          </button>
                          <button
                            type="button"
                            className="btn btn-outline btn-sm"
                            title="Download calendar invite (.ics)"
                            onClick={() => downloadAppointmentIcs(a)}
                          >
                            <DownloadIcon size={13} /> .ics
                          </button>
                          <button className="btn btn-danger btn-sm" onClick={() => handleCancel(a.id)}>
                            Cancel
                          </button>
                        </div>
                      ) : a.status === 'COMPLETED' ? (
                        reviewedIds.includes(a.id) ? (
                          <span className="badge badge-success">Reviewed ★</span>
                        ) : (
                          <button type="button" className="btn btn-primary btn-sm" onClick={() => openReviewModal(a)}>
                            Rate Visit
                          </button>
                        )
                      ) : (
                        <span className="muted">{a.cancellationReason || '—'}</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {data.totalPages > 1 && (
          <div className="pagination">
            <button className="btn btn-outline btn-sm" disabled={data.first} onClick={() => setPage((p) => p - 1)}>Prev</button>
            <span className="muted">Page {data.page + 1} of {data.totalPages}</span>
            <button className="btn btn-outline btn-sm" disabled={data.last} onClick={() => setPage((p) => p + 1)}>Next</button>
          </div>
        )}
      </div>

      {/* Active Waitlist Section */}
      {waitlist.length > 0 && (
        <div className="card" style={{ marginTop: '1.25rem' }}>
          <h2 style={{ fontSize: '1.15rem', marginBottom: '0.3rem' }}>My Waitlist Alerts</h2>
          <p className="muted" style={{ fontSize: '0.86rem', marginBottom: '0.85rem' }}>
            You are automatically notified via RabbitMQ & live toast when someone cancels a slot with these providers.
          </p>
          <div className="grid" style={{ gap: '0.65rem' }}>
            {waitlist.map((w) => (
              <div
                key={w.id}
                style={{
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  gap: '0.75rem',
                  flexWrap: 'wrap',
                  padding: '0.75rem 1rem',
                  borderRadius: '10px',
                  border: '1px solid var(--border)',
                  background: 'var(--surface-muted)',
                }}
              >
                <div>
                  <strong>{w.providerName}</strong>{' '}
                  <span className="muted" style={{ fontSize: '0.82rem' }}>({w.specialization})</span>
                  <div style={{ marginTop: '0.2rem' }}>
                    <span className={`badge ${w.status === 'NOTIFIED' ? 'badge-success' : 'badge-warning'}`}>
                      {w.status === 'NOTIFIED' ? 'Slot Opened — Notified!' : 'Waiting for cancellation'}
                    </span>
                  </div>
                </div>
                <div style={{ display: 'flex', gap: '0.45rem' }}>
                  <Link to={`/providers/${w.providerId}`} className="btn btn-primary btn-sm">
                    {w.status === 'NOTIFIED' ? 'Book Now' : 'View Provider'}
                  </Link>
                  <button type="button" className="btn btn-outline btn-sm" onClick={() => handleLeaveWaitlist(w.id)}>
                    Leave
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Review Modal */}
      {reviewTarget && (
        <div className="modal-backdrop" onClick={() => !submittingReview && setReviewTarget(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <div>
                <h2 style={{ fontSize: '1.25rem' }}>Rate Your Visit</h2>
                <p className="muted" style={{ fontSize: '0.86rem' }}>
                  {reviewTarget.providerName} ({reviewTarget.specialization})
                </p>
              </div>
              <button className="modal-close" onClick={() => !submittingReview && setReviewTarget(null)} aria-label="Close">×</button>
            </div>

            {reviewError && <div className="alert alert-error">{reviewError}</div>}

            <form onSubmit={handleSubmitReview}>
              <div className="form-group">
                <label className="form-label">Rating</label>
                <div style={{ display: 'flex', gap: '0.4rem' }}>
                  {[1, 2, 3, 4, 5].map((star) => (
                    <button
                      key={star}
                      type="button"
                      className="btn btn-outline btn-sm"
                      style={{
                        fontSize: '1.25rem',
                        padding: '0.35rem 0.65rem',
                        color: star <= rating ? 'var(--warning)' : 'var(--text-muted)',
                        borderColor: star <= rating ? 'var(--warning)' : 'var(--border)',
                      }}
                      onClick={() => setRating(star)}
                      aria-label={`Rate ${star} star${star === 1 ? '' : 's'}`}
                    >
                      ★
                    </button>
                  ))}
                </div>
              </div>

              <div className="form-group">
                <label className="form-label">Comment (optional)</label>
                <textarea
                  className="form-control"
                  rows={3}
                  maxLength={1000}
                  placeholder="Share how your consultation went..."
                  value={reviewComment}
                  onChange={(e) => setReviewComment(e.target.value)}
                />
              </div>

              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.6rem' }}>
                <button type="button" className="btn btn-outline" onClick={() => setReviewTarget(null)} disabled={submittingReview}>
                  Cancel
                </button>
                <button type="submit" className="btn btn-primary" disabled={submittingReview}>
                  {submittingReview ? 'Submitting...' : 'Submit Review'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {rescheduleTarget && (
        <div className="modal-backdrop" onClick={() => !rescheduling && setRescheduleTarget(null)}>
          <div className="modal" onClick={(e) => e.stopPropagation()}>
            <div className="modal-header">
              <div>
                <h2 style={{ fontSize: '1.25rem' }}>Reschedule Appointment</h2>
                <p className="muted" style={{ fontSize: '0.86rem' }}>
                  {rescheduleTarget.providerName} · Currently{' '}
                  {new Date(rescheduleTarget.slotStartTime).toLocaleString([], {
                    weekday: 'short', month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit',
                  })}
                </p>
              </div>
              <button className="modal-close" onClick={() => !rescheduling && setRescheduleTarget(null)} aria-label="Close">×</button>
            </div>

            {modalError && <div className="alert alert-error">{modalError}</div>}

            {loadingSlots ? (
              <p className="muted">Loading available slots...</p>
            ) : availableSlots.length === 0 ? (
              <div className="empty-state">
                <strong>No other slots available</strong>
                <p>This provider currently has no other open slots to move your visit to.</p>
              </div>
            ) : (
              <div className="time-chip-grid" style={{ maxHeight: 280, overflowY: 'auto', marginBottom: '1rem' }}>
                {availableSlots.map((s) => (
                  <button
                    key={s.id}
                    type="button"
                    className="time-chip"
                    style={
                      selectedNewSlotId === s.id
                        ? { borderColor: 'var(--primary)', background: 'var(--primary-soft)', color: 'var(--primary)' }
                        : undefined
                    }
                    onClick={() => setSelectedNewSlotId(s.id)}
                  >
                    <span>
                      {new Date(s.startTime).toLocaleDateString(undefined, { weekday: 'short', month: 'short', day: 'numeric' })}
                    </span>
                    <small>
                      {new Date(s.startTime).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                    </small>
                  </button>
                ))}
              </div>
            )}

            <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '0.6rem' }}>
              <button type="button" className="btn btn-outline" onClick={() => setRescheduleTarget(null)} disabled={rescheduling}>
                Cancel
              </button>
              <button
                type="button"
                className="btn btn-primary"
                disabled={!selectedNewSlotId || rescheduling}
                onClick={handleConfirmReschedule}
              >
                {rescheduling ? 'Rescheduling...' : 'Confirm Reschedule'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
