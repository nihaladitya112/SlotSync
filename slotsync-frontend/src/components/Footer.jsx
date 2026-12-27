import { Link } from 'react-router-dom';

export default function Footer() {
  return (
    <footer className="site-footer no-print">
      <div className="site-footer-inner">
        <div>
          <Link to="/" className="brand" style={{ fontSize: '1.05rem' }}>
            <span className="brand-dot" style={{ width: 26, height: 26, fontSize: '0.78rem' }}>S</span>
            SlotSync
          </Link>
          <p className="muted" style={{ fontSize: '0.82rem', marginTop: '0.35rem' }}>
            Concurrency-safe healthcare appointment booking with live real-time updates.
          </p>
        </div>

        <div className="footer-badges">
          <span className="footer-badge">Java 21</span>
          <span className="footer-badge">Spring Boot 3.4</span>
          <span className="footer-badge">MySQL 8 InnoDB</span>
          <span className="footer-badge">RabbitMQ</span>
          <span className="footer-badge">Live SSE</span>
          <span className="footer-badge">React + Vite</span>
        </div>
      </div>
    </footer>
  );
}
