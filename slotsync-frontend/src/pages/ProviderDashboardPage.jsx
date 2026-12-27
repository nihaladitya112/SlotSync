import { useEffect, useState } from 'react';
import api, { getErrorMessage } from '../api/client';
import StatusBadge from '../components/StatusBadge';
import { useRealtime } from '../context/RealtimeContext';

const ALL_DAYS = [
  { key: 'MONDAY', label: 'Mon' },
  { key: 'TUESDAY', label: 'Tue' },
  { key: 'WEDNESDAY', label: 'Wed' },
  { key: 'THURSDAY', label: 'Thu' },
  { key: 'FRIDAY', label: 'Fri' },
  { key: 'SATURDAY', label: 'Sat' },
  { key: 'SUNDAY', label: 'Sun' },
];

export default function ProviderDashboardPage() {
  const { pushToast } = useRealtime();
  const [tab, setTab] = useState('appointments');
  const [appointments, setAppointments] = useState([]);
  const [slots, setSlots] = useState([]);
  const [profile, setProfile] = useState({
    specialization: '',
    qualification: '',
    experience: 0,
    consultationFee: 0,
    description: '',
  });
  const [slotForm, setSlotForm] = useState({ startTime: '', endTime: '' });
  const [bulkForm, setBulkForm] = useState(() => {
    const start = new Date();
    start.setDate(start.getDate() + 1);
    const end = new Date(start);
    end.setDate(end.getDate() + 6);
    const fmtDate = (d) => d.toISOString().slice(0, 10);
    return {
      startDate: fmtDate(start),
      endDate: fmtDate(end),
      dailyStartTime: '09:00',
      dailyEndTime: '17:00',
      slotDurationMinutes: 30,
      breakStartTime: '13:00',
      breakEndTime: '14:00',
      daysOfWeek: ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'],
    };
  });
  const [generatingBulk, setGeneratingBulk] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const loadAll = () => {
    api.get('/provider/appointments', { params: { size: 50 } })
      .then((res) => setAppointments(res.data.content || []))
      .catch(() => {});
    api.get('/provider/slots')
      .then((res) => setSlots(res.data || []))
      .catch(() => {});
    api.get('/provider/profile')
      .then((res) => setProfile({
        specialization: res.data.specialization || '',
        qualification: res.data.qualification || '',
        experience: res.data.experience ?? 0,
        consultationFee: res.data.consultationFee ?? 0,
        description: res.data.description || '',
      }))
      .catch(() => {});
  };

  useEffect(() => {
    loadAll();
  }, []);

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      await api.put('/provider/profile', {
        ...profile,
        experience: Number(profile.experience),
        consultationFee: Number(profile.consultationFee),
      });
      setSuccess('Profile saved successfully.');
      loadAll();
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to save profile'));
    }
  };

  const handleCreateSlot = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      await api.post('/provider/slots', {
        startTime: slotForm.startTime,
        endTime: slotForm.endTime,
      });
      setSuccess('Slot created successfully.');
      setSlotForm({ startTime: '', endTime: '' });
      loadAll();
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to create slot'));
    }
  };

  const toggleBulkDay = (dayKey) => {
    setBulkForm((prev) => {
      const exists = prev.daysOfWeek.includes(dayKey);
      return {
        ...prev,
        daysOfWeek: exists
          ? prev.daysOfWeek.filter((d) => d !== dayKey)
          : [...prev.daysOfWeek, dayKey],
      };
    });
  };

  const handleGenerateBulk = async (e) => {
    e.preventDefault();
    if (bulkForm.daysOfWeek.length === 0) {
      setError('Select at least one day of the week.');
      return;
    }
    setGeneratingBulk(true);
    setError('');
    setSuccess('');
    try {
      const { data } = await api.post('/provider/slots/bulk', {
        startDate: bulkForm.startDate,
        endDate: bulkForm.endDate,
        dailyStartTime: bulkForm.dailyStartTime,
        dailyEndTime: bulkForm.dailyEndTime,
        slotDurationMinutes: Number(bulkForm.slotDurationMinutes),
        daysOfWeek: bulkForm.daysOfWeek,
        breakStartTime: bulkForm.breakStartTime || null,
        breakEndTime: bulkForm.breakEndTime || null,
      });
      const msg = `Generated ${data.createdCount} new slot${data.createdCount === 1 ? '' : 's'} (${data.skippedCount} skipped due to overlaps/breaks/past).`;
      setSuccess(msg);
      pushToast({ type: 'success', title: 'Schedule generated', message: msg });
      loadAll();
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to generate bulk slots'));
    } finally {
      setGeneratingBulk(false);
    }
  };

  const handleToggleSlot = async (slot) => {
    setError('');
    setSuccess('');
    const nextStatus = slot.status === 'BLOCKED' ? 'AVAILABLE' : 'BLOCKED';
    try {
      await api.put(`/provider/slots/${slot.id}`, { status: nextStatus });
      setSuccess(`Slot #${slot.id} marked ${nextStatus}.`);
      loadAll();
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to update slot'));
    }
  };

  const handleAppointmentAction = async (id, action) => {
    setError('');
    setSuccess('');
    try {
      if (action === 'complete') {
        await api.patch(`/appointments/${id}/complete`);
        setSuccess(`Appointment #${id} marked COMPLETED.`);
      } else {
        const reason = window.prompt('Cancellation reason:');
        if (reason === null) return;
        await api.patch(`/appointments/${id}/cancel`, { reason });
        setSuccess(`Appointment #${id} cancelled.`);
      }
      loadAll();
    } catch (err) {
      setError(getErrorMessage(err, 'Action failed'));
    }
  };

  return (
    <div className="container">
      <div className="page-header">
        <div>
          <h1>Provider Portal</h1>
          <p>Manage your appointments, availability slots, and public profile.</p>
        </div>
      </div>

      <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '1rem', flexWrap: 'wrap' }}>
        {['appointments', 'slots', 'profile'].map((t) => (
          <button key={t} className={`btn btn-sm ${tab === t ? 'btn-primary' : 'btn-outline'}`} onClick={() => setTab(t)}>
            {t.charAt(0).toUpperCase() + t.slice(1)}
          </button>
        ))}
      </div>

      {error && <div className="alert alert-error">{error}</div>}
      {success && <div className="alert alert-success">{success}</div>}

      {tab === 'appointments' && (
        <div className="card">
          <h2 style={{ fontSize: '1.15rem', marginBottom: '0.85rem' }}>Scheduled Appointments</h2>
          {appointments.length === 0 ? (
            <p className="muted">No appointments booked yet.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Reference</th>
                    <th>Patient</th>
                    <th>Reason / Notes</th>
                    <th>Slot Time</th>
                    <th>Status</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {appointments.map((a) => (
                    <tr key={a.id}>
                      <td><span style={{ fontFamily: 'monospace', fontWeight: 700, fontSize: '0.82rem' }}>{a.referenceCode || `#${a.id}`}</span></td>
                      <td>
                        <strong>{a.patientName}</strong>
                        <div className="muted" style={{ fontSize: '0.78rem' }}>{a.patientEmail}</div>
                      </td>
                      <td>
                        {a.reasonForVisit || '—'}
                        {a.notes && <div className="muted" style={{ fontSize: '0.78rem' }}>{a.notes}</div>}
                      </td>
                      <td>{new Date(a.slotStartTime).toLocaleString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })}</td>
                      <td><StatusBadge status={a.status} /></td>
                      <td>
                        {a.status === 'BOOKED' ? (
                          <div style={{ display: 'flex', gap: '0.4rem' }}>
                            <button className="btn btn-primary btn-sm" onClick={() => handleAppointmentAction(a.id, 'complete')}>Complete</button>
                            <button className="btn btn-danger btn-sm" onClick={() => handleAppointmentAction(a.id, 'cancel')}>Cancel</button>
                          </div>
                        ) : (
                          <span className="muted">—</span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {tab === 'slots' && (
        <div className="grid" style={{ gap: '1.15rem' }}>
          <div className="card">
            <h2 style={{ fontSize: '1.15rem', marginBottom: '0.25rem' }}>Recurring Bulk Slot Generator</h2>
            <p className="muted" style={{ fontSize: '0.86rem', marginBottom: '0.95rem' }}>
              Generate a full weekly schedule in one click. Overlapping slots, breaks, and past times are skipped automatically, and new slots broadcast live via SSE.
            </p>
            <form onSubmit={handleGenerateBulk}>
              <div className="form-row">
                <div className="form-group">
                  <label className="form-label">Start Date</label>
                  <input type="date" className="form-control" value={bulkForm.startDate} onChange={(e) => setBulkForm((p) => ({ ...p, startDate: e.target.value }))} required />
                </div>
                <div className="form-group">
                  <label className="form-label">End Date (max 31 days)</label>
                  <input type="date" className="form-control" value={bulkForm.endDate} onChange={(e) => setBulkForm((p) => ({ ...p, endDate: e.target.value }))} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Daily Start</label>
                  <input type="time" className="form-control" value={bulkForm.dailyStartTime} onChange={(e) => setBulkForm((p) => ({ ...p, dailyStartTime: e.target.value }))} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Daily End</label>
                  <input type="time" className="form-control" value={bulkForm.dailyEndTime} onChange={(e) => setBulkForm((p) => ({ ...p, dailyEndTime: e.target.value }))} required />
                </div>
                <div className="form-group">
                  <label className="form-label">Slot Duration</label>
                  <select className="form-control" value={bulkForm.slotDurationMinutes} onChange={(e) => setBulkForm((p) => ({ ...p, slotDurationMinutes: e.target.value }))}>
                    <option value={15}>15 minutes</option>
                    <option value={20}>20 minutes</option>
                    <option value={30}>30 minutes</option>
                    <option value={45}>45 minutes</option>
                    <option value={60}>60 minutes</option>
                  </select>
                </div>
                <div className="form-group">
                  <label className="form-label">Break Window (optional)</label>
                  <div style={{ display: 'flex', gap: '0.4rem', alignItems: 'center' }}>
                    <input type="time" className="form-control" value={bulkForm.breakStartTime} onChange={(e) => setBulkForm((p) => ({ ...p, breakStartTime: e.target.value }))} />
                    <span className="muted">–</span>
                    <input type="time" className="form-control" value={bulkForm.breakEndTime} onChange={(e) => setBulkForm((p) => ({ ...p, breakEndTime: e.target.value }))} />
                  </div>
                </div>
              </div>

              <div className="form-group">
                <label className="form-label">Days of Week</label>
                <div className="chip-row" style={{ marginTop: 0 }}>
                  {ALL_DAYS.map((d) => {
                    const active = bulkForm.daysOfWeek.includes(d.key);
                    return (
                      <button
                        key={d.key}
                        type="button"
                        className={`chip ${active ? 'chip-active' : ''}`}
                        onClick={() => toggleBulkDay(d.key)}
                      >
                        {d.label}
                      </button>
                    );
                  })}
                </div>
              </div>

              <button type="submit" className="btn btn-primary" disabled={generatingBulk}>
                {generatingBulk ? 'Generating...' : 'Generate Slots'}
              </button>
            </form>
          </div>

          <div className="grid grid-2">
          <div className="card">
            <h2 style={{ fontSize: '1.15rem', marginBottom: '0.85rem' }}>Add Single Slot</h2>
            <form onSubmit={handleCreateSlot}>
              <div className="form-group">
                <label className="form-label">Start Time</label>
                <input type="datetime-local" className="form-control" value={slotForm.startTime} onChange={(e) => setSlotForm((p) => ({ ...p, startTime: e.target.value }))} required />
              </div>
              <div className="form-group">
                <label className="form-label">End Time</label>
                <input type="datetime-local" className="form-control" value={slotForm.endTime} onChange={(e) => setSlotForm((p) => ({ ...p, endTime: e.target.value }))} required />
              </div>
              <button type="submit" className="btn btn-primary">Create Slot</button>
            </form>
          </div>

          <div className="card">
            <h2 style={{ fontSize: '1.15rem', marginBottom: '0.85rem' }}>My Slots ({slots.length})</h2>
            <div className="table-wrap" style={{ maxHeight: 420, overflowY: 'auto' }}>
              <table>
                <thead>
                  <tr>
                    <th>Time</th>
                    <th>Status</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {slots.map((s) => (
                    <tr key={s.id}>
                      <td>{new Date(s.startTime).toLocaleString([], { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' })}</td>
                      <td><StatusBadge status={s.status} /></td>
                      <td>
                        {s.status !== 'BOOKED' ? (
                          <button className="btn btn-outline btn-sm" onClick={() => handleToggleSlot(s)}>
                            {s.status === 'BLOCKED' ? 'Unblock' : 'Block'}
                          </button>
                        ) : (
                          <span className="muted">Locked</span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
          </div>
        </div>
      )}

      {tab === 'profile' && (
        <div className="card" style={{ maxWidth: 640 }}>
          <h2 style={{ fontSize: '1.15rem', marginBottom: '0.85rem' }}>Public Profile</h2>
          <form onSubmit={handleSaveProfile}>
            <div className="form-row">
              <div className="form-group">
                <label className="form-label">Specialization</label>
                <input className="form-control" value={profile.specialization} onChange={(e) => setProfile((p) => ({ ...p, specialization: e.target.value }))} required />
              </div>
              <div className="form-group">
                <label className="form-label">Qualification</label>
                <input className="form-control" value={profile.qualification} onChange={(e) => setProfile((p) => ({ ...p, qualification: e.target.value }))} required />
              </div>
            </div>
            <div className="form-row">
              <div className="form-group">
                <label className="form-label">Experience (years)</label>
                <input type="number" min={0} className="form-control" value={profile.experience} onChange={(e) => setProfile((p) => ({ ...p, experience: e.target.value }))} required />
              </div>
              <div className="form-group">
                <label className="form-label">Consultation Fee (₹)</label>
                <input type="number" min={0} step="0.01" className="form-control" value={profile.consultationFee} onChange={(e) => setProfile((p) => ({ ...p, consultationFee: e.target.value }))} required />
              </div>
            </div>
            <div className="form-group">
              <label className="form-label">Description</label>
              <textarea rows={4} className="form-control" value={profile.description} onChange={(e) => setProfile((p) => ({ ...p, description: e.target.value }))} />
            </div>
            <button type="submit" className="btn btn-primary">Save Profile</button>
          </form>
        </div>
      )}
    </div>
  );
}
