import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import api, { getErrorMessage } from '../api/client';
import { SearchIcon } from '../components/Icons';
import { getAvatarGradient, getInitials } from '../utils/calendar';

const SPECIALTY_CHIPS = ['', 'Cardiology', 'Dermatology', 'Pediatrics', 'Orthopedics', 'Neurology'];

export default function ProvidersPage() {
  const [data, setData] = useState({ content: [], page: 0, totalPages: 0 });
  const [search, setSearch] = useState('');
  const [specialization, setSpecialization] = useState('');
  const [sortBy, setSortBy] = useState('id');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = (targetPage = page, targetSpec = specialization) => {
    setLoading(true);
    setError('');
    api.get('/providers', {
      params: {
        search: search || undefined,
        specialization: targetSpec || undefined,
        sortBy,
        direction: 'asc',
        page: targetPage,
        size: 9,
      },
    })
      .then((res) => setData(res.data))
      .catch((err) => setError(getErrorMessage(err, 'Failed to load providers')))
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    load(page, specialization);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [page, sortBy, specialization]);

  const handleFilter = (e) => {
    e.preventDefault();
    setPage(0);
    load(0, specialization);
  };

  const selectSpecialty = (spec) => {
    setPage(0);
    setSpecialization(spec);
  };

  return (
    <div className="container">
      <div className="page-header">
        <div>
          <h1>Service Providers</h1>
          <p>Discover specialists and book available slots with real-time availability.</p>
        </div>
      </div>

      <form className="card" onSubmit={handleFilter} style={{ marginBottom: '1.25rem' }}>
        <div className="grid grid-4" style={{ alignItems: 'end' }}>
          <div style={{ gridColumn: 'span 2' }}>
            <label className="form-label">Search</label>
            <div className="input-icon-wrap">
              <SearchIcon size={16} />
              <input
                className="form-control"
                placeholder="Search by name, qualification, or specialty"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
          </div>
          <div>
            <label className="form-label">Sort By</label>
            <select className="form-control" value={sortBy} onChange={(e) => setSortBy(e.target.value)}>
              <option value="id">Recommended</option>
              <option value="consultationFee">Fee (Low to High)</option>
              <option value="experience">Experience</option>
            </select>
          </div>
          <button type="submit" className="btn btn-primary">Search</button>
        </div>

        <div className="chip-row">
          {SPECIALTY_CHIPS.map((spec) => (
            <button
              key={spec || 'ALL'}
              type="button"
              className={`chip ${specialization === spec ? 'chip-active' : ''}`}
              onClick={() => selectSpecialty(spec)}
            >
              {spec || 'All Specialties'}
            </button>
          ))}
        </div>
      </form>

      {error && <div className="alert alert-error">{error}</div>}
      {loading ? (
        <div className="grid grid-3">
          {[1, 2, 3].map((i) => (
            <div key={i} className="card">
              <div style={{ display: 'flex', gap: '0.8rem', alignItems: 'center', marginBottom: '0.85rem' }}>
                <div className="skeleton" style={{ width: 48, height: 48, borderRadius: 12 }} />
                <div style={{ flex: 1 }}>
                  <div className="skeleton" style={{ height: 14, width: '65%', marginBottom: 8 }} />
                  <div className="skeleton" style={{ height: 12, width: '40%' }} />
                </div>
              </div>
              <div className="skeleton" style={{ height: 12, width: '95%', marginBottom: 6 }} />
              <div className="skeleton" style={{ height: 12, width: '75%', marginBottom: 16 }} />
              <div className="skeleton" style={{ height: 32, width: '100%' }} />
            </div>
          ))}
        </div>
      ) : data.content.length === 0 ? (
        <div className="card empty-state">
          <strong>No specialists matched your search</strong>
          <p>Try clearing your filters or selecting another specialty.</p>
          <button
            type="button"
            className="btn btn-outline btn-sm"
            style={{ marginTop: '0.85rem' }}
            onClick={() => { setSearch(''); setSpecialization(''); setPage(0); }}
          >
            Clear Filters
          </button>
        </div>
      ) : (
        <>
          <div className="grid grid-3">
            {data.content.map((p) => (
              <div key={p.id} className="card provider-card">
                <div>
                  <div className="provider-head">
                    <div className="avatar" style={{ background: getAvatarGradient(p.id) }}>
                      {getInitials(p.name)}
                    </div>
                    <div>
                      <span className="badge badge-info">{p.specialization}</span>
                      <h3 style={{ marginTop: '0.25rem', fontSize: '1.08rem' }}>{p.name}</h3>
                    </div>
                  </div>
                  <p className="muted" style={{ marginTop: '0.65rem', fontSize: '0.86rem' }}>
                    {p.qualification} · <strong>{p.experience} yrs</strong> experience
                  </p>
                  <p className="muted" style={{ marginTop: '0.45rem', fontSize: '0.88rem' }}>
                    {p.description || 'Experienced healthcare specialist offering patient-focused consultations.'}
                  </p>
                </div>
                <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', paddingTop: '0.7rem', borderTop: '1px solid var(--border)' }}>
                  <div>
                    <span className="muted" style={{ display: 'block', fontSize: '0.72rem' }}>Consultation</span>
                    <strong style={{ fontSize: '1.05rem' }}>₹{Number(p.consultationFee).toFixed(0)}</strong>
                  </div>
                  <Link to={`/providers/${p.id}`} className="btn btn-primary btn-sm">View Slots →</Link>
                </div>
              </div>
            ))}
          </div>

          {data.totalPages > 1 && (
            <div className="pagination">
              <button className="btn btn-outline btn-sm" disabled={data.first} onClick={() => setPage((p) => p - 1)}>Prev</button>
              <span className="muted">Page {data.page + 1} of {data.totalPages}</span>
              <button className="btn btn-outline btn-sm" disabled={data.last} onClick={() => setPage((p) => p + 1)}>Next</button>
            </div>
          )}
        </>
      )}
    </div>
  );
}
