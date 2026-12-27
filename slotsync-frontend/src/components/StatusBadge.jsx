const MAP = {
  AVAILABLE: 'badge-success',
  BOOKED: 'badge-info',
  COMPLETED: 'badge-success',
  CANCELLED: 'badge-danger',
  BLOCKED: 'badge-warning',
  ACTIVE: 'badge-success',
  INACTIVE: 'badge-muted',
};

export default function StatusBadge({ status }) {
  const cls = MAP[status] || 'badge-muted';
  return <span className={`badge ${cls}`}>{status}</span>;
}
