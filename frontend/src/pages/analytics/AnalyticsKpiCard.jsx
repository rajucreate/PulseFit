export default function AnalyticsKpiCard({
  title,
  value,
  comparison,
  hint,
  icon,
  unavailable = false,
  errorText,
}) {
  if (unavailable) {
    return (
      <article className="kpi-card">
        <div className="kpi-head">
          <span>{title}</span>
          {icon && <span className="kpi-icon">{icon}</span>}
        </div>
        <div className="kpi-val" style={{ fontSize: '1.25rem', color: 'var(--muted)' }}>
          Unavailable
        </div>
        <div className="kpi-foot">
          <small>{errorText || 'Upstream service not responding'}</small>
        </div>
      </article>
    );
  }

  const hasTrend = comparison && typeof comparison.changePct === 'number';
  const trend = comparison?.trend || 'neutral';
  const changePct = comparison?.changePct || 0;

  return (
    <article className="kpi-card">
      <div className="kpi-head">
        <span>{title}</span>
        {icon && <span className="kpi-icon">{icon}</span>}
      </div>
      <div className="kpi-val">{value ?? '—'}</div>
      <div className="kpi-foot">
        {hasTrend ? (
          <span className={`trend-tag trend-${trend}`}>
            {trend === 'positive' && '↑ '}
            {trend === 'negative' && '↓ '}
            {trend === 'neutral' && '→ '}
            {Math.abs(changePct)}%
          </span>
        ) : null}
        <span>{hint || (hasTrend ? 'vs previous period' : '')}</span>
      </div>
    </article>
  );
}
