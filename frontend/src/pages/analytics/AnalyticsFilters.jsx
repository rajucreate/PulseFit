import { useState, useEffect } from 'react';

export const PRESETS = [
  { id: '7d', label: 'Last 7 Days', days: 7 },
  { id: '30d', label: 'Last 30 Days', days: 30 },
  { id: 'this_month', label: 'This Month' },
  { id: 'last_month', label: 'Last Month' },
  { id: '6m', label: 'Last 6 Months', days: 180 },
  { id: 'year', label: 'This Year' },
  { id: 'today', label: 'Today', days: 0 },
  { id: 'custom', label: 'Custom' },
];

export function getPresetDates(presetId) {
  const now = new Date();
  const format = (d) => d.toISOString().slice(0, 10);

  if (presetId === 'today') {
    const today = format(now);
    return { from: today, to: today };
  }
  if (presetId === '7d') {
    const past = new Date(now);
    past.setDate(past.getDate() - 6);
    return { from: format(past), to: format(now) };
  }
  if (presetId === '30d') {
    const past = new Date(now);
    past.setDate(past.getDate() - 29);
    return { from: format(past), to: format(now) };
  }
  if (presetId === 'this_month') {
    const start = new Date(now.getFullYear(), now.getMonth(), 1);
    return { from: format(start), to: format(now) };
  }
  if (presetId === 'last_month') {
    const start = new Date(now.getFullYear(), now.getMonth() - 1, 1);
    const end = new Date(now.getFullYear(), now.getMonth(), 0);
    return { from: format(start), to: format(end) };
  }
  if (presetId === '6m') {
    const past = new Date(now);
    past.setDate(past.getDate() - 180);
    return { from: format(past), to: format(now) };
  }
  if (presetId === 'year') {
    const start = new Date(now.getFullYear(), 0, 1);
    return { from: format(start), to: format(now) };
  }
  return { from: '', to: '' };
}

export default function AnalyticsFilters({
  filters,
  onChange,
  facilities = [],
  showFacility = true,
  loading = false,
}) {
  const [activePreset, setActivePreset] = useState('30d');
  const [from, setFrom] = useState(filters.from || '');
  const [to, setTo] = useState(filters.to || '');
  const [facilityId, setFacilityId] = useState(filters.facilityId || '');

  useEffect(() => {
    setFrom(filters.from || '');
    setTo(filters.to || '');
    setFacilityId(filters.facilityId || '');
  }, [filters]);

  function handlePresetClick(preset) {
    setActivePreset(preset.id);
    if (preset.id === 'custom') return;

    const dates = getPresetDates(preset.id);
    setFrom(dates.from);
    setTo(dates.to);
    onChange({ from: dates.from, to: dates.to, facilityId });
  }

  function handleApply(e) {
    e.preventDefault();
    onChange({ from, to, facilityId });
  }

  function handleReset() {
    const def = getPresetDates('30d');
    setActivePreset('30d');
    setFrom(def.from);
    setTo(def.to);
    setFacilityId('');
    onChange({ from: def.from, to: def.to, facilityId: '' });
  }

  return (
    <div className="analytics-filter-card">
      <div className="filter-presets">
        {PRESETS.map((p) => (
          <button
            key={p.id}
            type="button"
            className={`preset-btn ${activePreset === p.id ? 'active' : ''}`}
            onClick={() => handlePresetClick(p)}
          >
            {p.label}
          </button>
        ))}
      </div>
      <form className="filter-controls" onSubmit={handleApply}>
        <div className="field-inline">
          <span>From:</span>
          <input
            type="date"
            value={from}
            onChange={(e) => {
              setFrom(e.target.value);
              setActivePreset('custom');
            }}
          />
        </div>
        <div className="field-inline">
          <span>To:</span>
          <input
            type="date"
            value={to}
            onChange={(e) => {
              setTo(e.target.value);
              setActivePreset('custom');
            }}
          />
        </div>
        {showFacility && (
          <div className="field-inline">
            <span>Facility:</span>
            <select
              value={facilityId}
              onChange={(e) => {
                setFacilityId(e.target.value);
              }}
            >
              <option value="">All Facilities</option>
              {facilities.map((f) => (
                <option key={f.id} value={f.id}>
                  {f.name}
                </option>
              ))}
            </select>
          </div>
        )}
        <button className="btn btn-primary" type="submit" disabled={loading} style={{ padding: '6px 16px', fontSize: '0.85rem' }}>
          {loading ? 'Filtering...' : 'Apply'}
        </button>
        <button
          className="btn btn-secondary"
          type="button"
          onClick={handleReset}
          style={{ padding: '6px 14px', fontSize: '0.85rem' }}
        >
          Reset
        </button>
      </form>
    </div>
  );
}
