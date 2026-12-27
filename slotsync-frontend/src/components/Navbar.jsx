import { useEffect, useRef, useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { useRealtime } from '../context/RealtimeContext';
import { useTheme } from '../context/ThemeContext';
import { BellIcon, ChevronDownIcon, LogOutIcon, MoonIcon, SunIcon, UserIcon } from './Icons';
import { getAvatarGradient, getInitials } from '../utils/calendar';

export default function Navbar() {
  const { user, isAuthenticated, logout } = useAuth();
  const { unreadCount, connected } = useRealtime();
  const { isDark, toggleTheme } = useTheme();
  const navigate = useNavigate();

  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef(null);

  useEffect(() => {
    const onDocClick = (e) => {
      if (menuRef.current && !menuRef.current.contains(e.target)) {
        setMenuOpen(false);
      }
    };
    const onKey = (e) => {
      if (e.key === 'Escape') setMenuOpen(false);
    };
    document.addEventListener('mousedown', onDocClick);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onDocClick);
      document.removeEventListener('keydown', onKey);
    };
  }, []);

  const handleLogout = () => {
    setMenuOpen(false);
    logout();
    navigate('/login');
  };

  const dashboardPath =
    user?.role === 'ADMIN'
      ? '/admin/dashboard'
      : user?.role === 'SERVICE_PROVIDER'
      ? '/provider/dashboard'
      : '/patient/dashboard';

  return (
    <header className="navbar">
      <div className="navbar-inner">
        <Link to="/" className="brand">
          <span className="brand-dot">S</span>
          SlotSync
        </Link>

        <nav className="nav-links">
          {(!isAuthenticated || user?.role === 'USER') && (
            <NavLink to="/providers" className="nav-link">Providers</NavLink>
          )}

          {user?.role === 'USER' && (
            <NavLink to="/patient/dashboard" className="nav-link">My Appointments</NavLink>
          )}
          {user?.role === 'SERVICE_PROVIDER' && (
            <NavLink to="/provider/dashboard" className="nav-link">Provider Portal</NavLink>
          )}
          {user?.role === 'ADMIN' && (
            <NavLink to="/admin/dashboard" className="nav-link">Admin</NavLink>
          )}
          {isAuthenticated && (
            <NavLink to="/notifications" className="nav-link">
              <span
                className={`live-dot ${connected ? 'live-dot-on' : ''}`}
                title={connected ? 'Live updates connected' : 'Reconnecting live updates...'}
              />
              Notifications
              {unreadCount > 0 && <span className="count-pill">{unreadCount}</span>}
            </NavLink>
          )}
        </nav>

        <div className="nav-user">
          <button
            type="button"
            className="icon-btn"
            onClick={toggleTheme}
            title={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
            aria-label={isDark ? 'Switch to light mode' : 'Switch to dark mode'}
          >
            {isDark ? <SunIcon size={16} /> : <MoonIcon size={16} />}
          </button>

          {isAuthenticated ? (
            <div className="account-menu-wrap" ref={menuRef}>
              <button
                type="button"
                className="account-trigger"
                aria-haspopup="menu"
                aria-expanded={menuOpen}
                onClick={() => setMenuOpen((o) => !o)}
              >
                <span className="avatar avatar-sm" style={{ background: getAvatarGradient(user?.id) }}>
                  {getInitials(user?.name)}
                </span>
                <span className="account-trigger-name">{user?.name}</span>
                <ChevronDownIcon size={14} />
              </button>

              {menuOpen && (
                <div className="account-dropdown" role="menu">
                  <div className="account-dropdown-header">
                    <strong>{user?.name}</strong>
                    <span className="muted">{user?.email}</span>
                    <span className="badge badge-info" style={{ marginTop: '0.35rem', width: 'fit-content' }}>
                      {user?.role}
                    </span>
                  </div>
                  <div className="account-dropdown-divider" />
                  <Link to="/profile" className="account-dropdown-item" role="menuitem" onClick={() => setMenuOpen(false)}>
                    <UserIcon size={15} /> Profile & Settings
                  </Link>
                  <Link to={dashboardPath} className="account-dropdown-item" role="menuitem" onClick={() => setMenuOpen(false)}>
                    <BellIcon size={15} /> My Dashboard
                  </Link>
                  <Link to="/notifications" className="account-dropdown-item" role="menuitem" onClick={() => setMenuOpen(false)}>
                    <BellIcon size={15} /> Notifications
                    {unreadCount > 0 && <span className="count-pill" style={{ marginLeft: 'auto' }}>{unreadCount}</span>}
                  </Link>
                  <div className="account-dropdown-divider" />
                  <button type="button" className="account-dropdown-item danger" role="menuitem" onClick={handleLogout}>
                    <LogOutIcon size={15} /> Sign Out
                  </button>
                </div>
              )}
            </div>
          ) : (
            <>
              <Link to="/login" className="btn btn-outline btn-sm">Login</Link>
              <Link to="/register" className="btn btn-primary btn-sm">Register</Link>
            </>
          )}
        </div>
      </div>
    </header>
  );
}
