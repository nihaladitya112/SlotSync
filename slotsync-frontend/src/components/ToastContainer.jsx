import { useNavigate } from 'react-router-dom';
import { useRealtime } from '../context/RealtimeContext';

export default function ToastContainer() {
  const { toasts, dismissToast } = useRealtime();
  const navigate = useNavigate();

  if (toasts.length === 0) return null;

  return (
    <div className="toast-stack" role="status" aria-live="polite">
      {toasts.map((t) => (
        <div
          key={t.id}
          className={`toast toast-${t.type}`}
          onClick={() => {
            if (t.href) navigate(t.href);
            dismissToast(t.id);
          }}
        >
          <div className="toast-body">
            <strong>{t.title}</strong>
            {t.message && <p>{t.message}</p>}
          </div>
          <button
            type="button"
            className="toast-close"
            aria-label="Dismiss notification"
            onClick={(e) => {
              e.stopPropagation();
              dismissToast(t.id);
            }}
          >
            ×
          </button>
        </div>
      ))}
    </div>
  );
}
