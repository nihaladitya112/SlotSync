import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { getErrorMessage } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { useRealtime } from '../context/RealtimeContext';
import { LockIcon, MoonIcon, SunIcon, UserIcon } from '../components/Icons';
import { getAvatarGradient, getInitials } from '../utils/calendar';

export default function ProfilePage() {
  const { user, updateUser } = useAuth();
  const { isDark, toggleTheme } = useTheme();
  const { connected, pushToast } = useRealtime();

  const [name, setName] = useState(user?.name || '');
  const [savingProfile, setSavingProfile] = useState(false);
  const [profileMsg, setProfileMsg] = useState({ type: '', text: '' });

  // Provider-specific fields
  const [provForm, setProvForm] = useState({
    specialization: '',
    qualification: '',
    experience: 0,
    consultationFee: '',
    description: '',
  });
  const [savingProv, setSavingProv] = useState(false);
  const [provMsg, setProvMsg] = useState({ type: '', text: '' });

  // Password change
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [savingPw, setSavingPw] = useState(false);
  const [pwMsg, setPwMsg] = useState({ type: '', text: '' });

  useEffect(() => {
    setName(user?.name || '');
  }, [user?.name]);

  useEffect(() => {
    if (user?.role !== 'SERVICE_PROVIDER') return;
    api.get('/provider/profile')
      .then((res) => {
        const p = res.data;
        setProvForm({
          specialization: p.specialization || '',
          qualification: p.qualification || '',
          experience: p.experience ?? 0,
          consultationFee: p.consultationFee ?? '',
          description: p.description || '',
        });
      })
      .catch(() => {});
  }, [user?.role]);

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    setSavingProfile(true);
    setProfileMsg({ type: '', text: '' });
    try {
      const { data } = await api.put('/auth/me', { name: name.trim() });
      updateUser(data);
      setProfileMsg({ type: 'success', text: 'Profile updated successfully.' });
      pushToast({ type: 'success', title: 'Profile saved', message: 'Your display name has been updated.' });
    } catch (err) {
      setProfileMsg({ type: 'error', text: getErrorMessage(err, 'Failed to update profile') });
    } finally {
      setSavingProfile(false);
    }
  };

  const handleSaveProvider = async (e) => {
    e.preventDefault();
    setSavingProv(true);
    setProvMsg({ type: '', text: '' });
    try {
      await api.put('/provider/profile', {
        ...provForm,
        experience: Number(provForm.experience) || 0,
        consultationFee: Number(provForm.consultationFee) || 0,
      });
      setProvMsg({ type: 'success', text: 'Professional profile saved.' });
      pushToast({ type: 'success', title: 'Provider profile saved', message: 'Public listing details updated.' });
    } catch (err) {
      setProvMsg({ type: 'error', text: getErrorMessage(err, 'Failed to update provider profile') });
    } finally {
      setSavingProv(false);
    }
  };

  const handleChangePassword = async (e) => {
    e.preventDefault();
    setPwMsg({ type: '', text: '' });
    if (newPassword.length < 6) {
      setPwMsg({ type: 'error', text: 'New password must be at least 6 characters.' });
      return;
    }
    if (newPassword !== confirmPassword) {
      setPwMsg({ type: 'error', text: 'New password and confirmation do not match.' });
      return;
    }
    setSavingPw(true);
    try {
      await api.patch('/auth/me/password', { currentPassword, newPassword });
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setPwMsg({ type: 'success', text: 'Password changed successfully.' });
      pushToast({ type: 'success', title: 'Password updated', message: 'Your account password has been changed.' });
    } catch (err) {
      setPwMsg({ type: 'error', text: getErrorMessage(err, 'Failed to change password') });
    } finally {
      setSavingPw(false);
    }
  };

  const roleLabel =
    user?.role === 'SERVICE_PROVIDER'
      ? 'Service Provider'
      : user?.role === 'ADMIN'
      ? 'Administrator'
      : 'Patient';

  const dashboardPath =
    user?.role === 'ADMIN'
      ? '/admin/dashboard'
      : user?.role === 'SERVICE_PROVIDER'
      ? '/provider/dashboard'
      : '/patient/dashboard';

  return (
    <div className="container">
      {/* Profile Hero Card */}
      <div className="card profile-hero" style={{ marginBottom: '1.25rem' }}>
        <div className="avatar avatar-lg" style={{ background: getAvatarGradient(user?.id) }}>
          {getInitials(user?.name)}
        </div>
        <div style={{ flex: 1, minWidth: 220 }}>
          <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap', marginBottom: '0.25rem' }}>
            <span className="badge badge-info">{roleLabel}</span>
            <span className={`badge ${user?.enabled !== false ? 'badge-success' : 'badge-danger'}`}>
              {user?.enabled !== false ? 'Active Account' : 'Disabled'}
            </span>
          </div>
          <h1 style={{ fontSize: '1.6rem', fontWeight: 800 }}>{user?.name}</h1>
          <p className="muted" style={{ fontSize: '0.92rem' }}>
            {user?.email}
            {user?.createdAt && (
              <> · Member since {new Date(user.createdAt).toLocaleDateString(undefined, { month: 'short', year: 'numeric' })}</>
            )}
          </p>
        </div>
        <Link to={dashboardPath} className="btn btn-outline btn-sm">Open Dashboard</Link>
      </div>

      <div className="grid grid-2" style={{ alignItems: 'start' }}>
        {/* Personal Details */}
        <div className="card">
          <h2 className="section-title"><UserIcon size={17} /> Personal Details</h2>
          <p className="muted" style={{ fontSize: '0.86rem', marginBottom: '1rem' }}>
            Update how your name appears across bookings, receipts, and notifications.
          </p>
          {profileMsg.text && (
            <div className={`alert ${profileMsg.type === 'success' ? 'alert-success' : 'alert-error'}`}>
              {profileMsg.text}
            </div>
          )}
          <form onSubmit={handleSaveProfile}>
            <div className="form-group">
              <label className="form-label">Full Name</label>
              <input
                className="form-control"
                value={name}
                onChange={(e) => setName(e.target.value)}
                required
                minLength={2}
                maxLength={100}
              />
            </div>
            <div className="form-group">
              <label className="form-label">Email Address</label>
              <input className="form-control" value={user?.email || ''} disabled />
            </div>
            <div className="form-group">
              <label className="form-label">Account Role</label>
              <input className="form-control" value={roleLabel} disabled />
            </div>
            <button type="submit" className="btn btn-primary" disabled={savingProfile}>
              {savingProfile ? 'Saving...' : 'Save Changes'}
            </button>
          </form>
        </div>

        {/* Security / Change Password */}
        <div className="card">
          <h2 className="section-title"><LockIcon size={17} /> Security & Password</h2>
          <p className="muted" style={{ fontSize: '0.86rem', marginBottom: '1rem' }}>
            Keep your account secure by using a strong, unique password.
          </p>
          {pwMsg.text && (
            <div className={`alert ${pwMsg.type === 'success' ? 'alert-success' : 'alert-error'}`}>
              {pwMsg.text}
            </div>
          )}
          <form onSubmit={handleChangePassword}>
            <div className="form-group">
              <label className="form-label">Current Password</label>
              <input
                type="password"
                className="form-control"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
                required
              />
            </div>
            <div className="form-row">
              <div className="form-group">
                <label className="form-label">New Password</label>
                <input
                  type="password"
                  className="form-control"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  required
                  minLength={6}
                />
              </div>
              <div className="form-group">
                <label className="form-label">Confirm Password</label>
                <input
                  type="password"
                  className="form-control"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  required
                  minLength={6}
                />
              </div>
            </div>
            <button type="submit" className="btn btn-primary" disabled={savingPw}>
              {savingPw ? 'Updating...' : 'Update Password'}
            </button>
          </form>
        </div>

        {/* Provider Professional Profile (only for SERVICE_PROVIDER) */}
        {user?.role === 'SERVICE_PROVIDER' && (
          <div className="card" style={{ gridColumn: '1 / -1' }}>
            <h2 className="section-title">Professional Provider Profile</h2>
            <p className="muted" style={{ fontSize: '0.86rem', marginBottom: '1rem' }}>
              These details are shown publicly in the SlotSync provider directory and booking receipts.
            </p>
            {provMsg.text && (
              <div className={`alert ${provMsg.type === 'success' ? 'alert-success' : 'alert-error'}`}>
                {provMsg.text}
              </div>
            )}
            <form onSubmit={handleSaveProvider}>
              <div className="form-row">
                <div className="form-group">
                  <label className="form-label">Specialization</label>
                  <input
                    className="form-control"
                    value={provForm.specialization}
                    onChange={(e) => setProvForm((p) => ({ ...p, specialization: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label">Qualification</label>
                  <input
                    className="form-control"
                    value={provForm.qualification}
                    onChange={(e) => setProvForm((p) => ({ ...p, qualification: e.target.value }))}
                    required
                  />
                </div>
                <div className="form-group">
                  <label className="form-label">Experience (years)</label>
                  <input
                    type="number"
                    min="0"
                    className="form-control"
                    value={provForm.experience}
                    onChange={(e) => setProvForm((p) => ({ ...p, experience: e.target.value }))}
                  />
                </div>
                <div className="form-group">
                  <label className="form-label">Consultation Fee (₹)</label>
                  <input
                    type="number"
                    min="0"
                    step="0.01"
                    className="form-control"
                    value={provForm.consultationFee}
                    onChange={(e) => setProvForm((p) => ({ ...p, consultationFee: e.target.value }))}
                  />
                </div>
              </div>
              <div className="form-group">
                <label className="form-label">Biography / Clinic Details</label>
                <textarea
                  className="form-control"
                  rows={3}
                  value={provForm.description}
                  onChange={(e) => setProvForm((p) => ({ ...p, description: e.target.value }))}
                />
              </div>
              <button type="submit" className="btn btn-primary" disabled={savingProv}>
                {savingProv ? 'Saving...' : 'Save Professional Profile'}
              </button>
            </form>
          </div>
        )}

        {/* Preferences Card */}
        <div className="card" style={{ gridColumn: '1 / -1' }}>
          <h2 className="section-title">Preferences & Live Status</h2>
          <div className="pref-row">
            <div>
              <strong>Appearance</strong>
              <p className="muted" style={{ fontSize: '0.84rem' }}>
                Currently using <strong>{isDark ? 'Dark' : 'Light'} mode</strong> across all portals.
              </p>
            </div>
            <button type="button" className="btn btn-outline btn-sm" onClick={toggleTheme}>
              {isDark ? <><SunIcon size={15} /> Switch to Light</> : <><MoonIcon size={15} /> Switch to Dark</>}
            </button>
          </div>
          <div className="pref-row" style={{ borderBottom: 'none', paddingBottom: 0 }}>
            <div>
              <strong>Real-time SSE Notifications</strong>
              <p className="muted" style={{ fontSize: '0.84rem' }}>
                Live stream receiving confirmations, cancellations, and reminders from RabbitMQ.
              </p>
            </div>
            <span className={`live-pill ${connected ? 'live-pill-on' : ''}`}>
              <span className={`live-dot ${connected ? 'live-dot-on' : ''}`} />
              {connected ? 'Connected' : 'Reconnecting'}
            </span>
          </div>
        </div>
      </div>
    </div>
  );
}
