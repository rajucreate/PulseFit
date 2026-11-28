import React, { useState } from 'react';
import {
  ResponsiveContainer,
  BarChart,
  Bar,
  AreaChart,
  Area,
  PieChart,
  Pie,
  Cell,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
} from 'recharts';
import { formatMoney } from '../../format';

export const THEME_COLORS = [
  '#e85d04', // Primary Orange Accent
  '#1c1915', // Dark Ink
  '#157347', // Good Green
  '#9a6700', // Warm Amber
  '#2563eb', // Royal Blue
  '#7c3aed', // Purple
  '#db2777', // Rose
  '#0d9488', // Teal
];

export function ChartCard({ title, subtitle, error, loading, empty, action, children }) {
  return (
    <div className="chart-card">
      <div className="chart-card-head">
        <div>
          <h3>{title}</h3>
          {subtitle && <p>{subtitle}</p>}
        </div>
        {action && <div>{action}</div>}
      </div>
      <div className="chart-body">
        {loading && (
          <div className="loading" style={{ height: '240px', justifyContent: 'center' }}>
            <span className="spinner" />
            <span>Loading chart data...</span>
          </div>
        )}
        {!loading && error && (
          <div className="alert alert-error" style={{ margin: 'auto', maxWidth: '400px' }}>
            {error}
          </div>
        )}
        {!loading && !error && empty && (
          <div className="empty" style={{ margin: 'auto', textAlign: 'center', padding: '40px 20px' }}>
            <p>No data recorded for this range or filter.</p>
          </div>
        )}
        {!loading && !error && !empty && children}
      </div>
    </div>
  );
}

function CustomTooltip({ active, payload, label, isMoney = false, valuePrefix = '', valueSuffix = '' }) {
  if (active && payload && payload.length) {
    return (
      <div className="chart-tooltip">
        {label && <div className="chart-tooltip-title">{label}</div>}
        {payload.map((item, idx) => (
          <div key={idx} className="chart-tooltip-val">
            <span style={{ color: item.color || '#fff' }}>{item.name || 'Value'}:</span>
            <strong>
              {isMoney
                ? formatMoney(item.value)
                : `${valuePrefix}${item.value?.toLocaleString() || 0}${valueSuffix}`}
            </strong>
          </div>
        ))}
      </div>
    );
  }
  return null;
}

export function RevenueBarChart({ data = [], xKey = 'month', yKey = 'amount', height = 280 }) {
  if (!data || !data.length) return null;
  return (
    <ResponsiveContainer width="100%" height={height}>
      <BarChart data={data} margin={{ top: 10, right: 10, left: -10, bottom: 0 }}>
        <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e4ddd2" />
        <XAxis
          dataKey={xKey}
          stroke="#6f675e"
          fontSize={12}
          tickLine={false}
          axisLine={{ stroke: '#e4ddd2' }}
        />
        <YAxis
          stroke="#6f675e"
          fontSize={12}
          tickLine={false}
          axisLine={{ stroke: '#e4ddd2' }}
          tickFormatter={(v) => `$${v >= 1000 ? (v / 1000).toFixed(1) + 'k' : v}`}
        />
        <Tooltip content={<CustomTooltip isMoney />} />
        <Bar dataKey={yKey} name="Revenue" fill="#e85d04" radius={[6, 6, 0, 0]} maxBarSize={45} />
      </BarChart>
    </ResponsiveContainer>
  );
}

export function TrendAreaChart({
  data = [],
  xKey = 'date',
  yKey = 'total',
  name = 'Check-ins',
  color = '#e85d04',
  isMoney = false,
  height = 280,
}) {
  if (!data || !data.length) return null;
  const gradientId = `grad-${color.replace('#', '')}`;

  return (
    <ResponsiveContainer width="100%" height={height}>
      <AreaChart data={data} margin={{ top: 10, right: 10, left: -10, bottom: 0 }}>
        <defs>
          <linearGradient id={gradientId} x1="0" y1="0" x2="0" y2="1">
            <stop offset="5%" stopColor={color} stopOpacity={0.4} />
            <stop offset="95%" stopColor={color} stopOpacity={0.0} />
          </linearGradient>
        </defs>
        <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e4ddd2" />
        <XAxis
          dataKey={xKey}
          stroke="#6f675e"
          fontSize={12}
          tickLine={false}
          axisLine={{ stroke: '#e4ddd2' }}
        />
        <YAxis
          stroke="#6f675e"
          fontSize={12}
          tickLine={false}
          axisLine={{ stroke: '#e4ddd2' }}
          tickFormatter={(v) => (isMoney ? `$${v}` : v)}
        />
        <Tooltip content={<CustomTooltip isMoney={isMoney} />} />
        <Area
          type="monotone"
          dataKey={yKey}
          name={name}
          stroke={color}
          strokeWidth={2.5}
          fillOpacity={1}
          fill={`url(#${gradientId})`}
        />
      </AreaChart>
    </ResponsiveContainer>
  );
}

export function MultiAreaChart({
  data = [],
  xKey = 'date',
  series = [
    { key: 'granted', name: 'Granted', color: '#157347' },
    { key: 'denied', name: 'Denied', color: '#b42318' },
  ],
  height = 280,
}) {
  if (!data || !data.length) return null;

  return (
    <ResponsiveContainer width="100%" height={height}>
      <AreaChart data={data} margin={{ top: 10, right: 10, left: -10, bottom: 0 }}>
        <CartesianGrid strokeDasharray="3 3" vertical={false} stroke="#e4ddd2" />
        <XAxis
          dataKey={xKey}
          stroke="#6f675e"
          fontSize={12}
          tickLine={false}
          axisLine={{ stroke: '#e4ddd2' }}
        />
        <YAxis stroke="#6f675e" fontSize={12} tickLine={false} axisLine={{ stroke: '#e4ddd2' }} />
        <Tooltip content={<CustomTooltip />} />
        <Legend />
        {series.map((s) => (
          <Area
            key={s.key}
            type="monotone"
            dataKey={s.key}
            name={s.name}
            stroke={s.color}
            strokeWidth={2}
            fill={s.color}
            fillOpacity={0.15}
          />
        ))}
      </AreaChart>
    </ResponsiveContainer>
  );
}

export function DistributionDonutChart({
  data = [],
  nameKey = 'method',
  valueKey = 'count',
  isMoney = false,
  height = 280,
}) {
  if (!data || !data.length) return null;

  const validData = data.filter((d) => Number(d[valueKey]) > 0);
  if (!validData.length) return <p className="muted" style={{ textAlign: 'center', padding: '40px 0' }}>No distribution data available</p>;

  return (
    <ResponsiveContainer width="100%" height={height}>
      <PieChart>
        <Pie
          data={validData}
          dataKey={valueKey}
          nameKey={nameKey}
          cx="50%"
          cy="50%"
          innerRadius={55}
          outerRadius={85}
          paddingAngle={3}
        >
          {validData.map((_, index) => (
            <Cell key={`cell-${index}`} fill={THEME_COLORS[index % THEME_COLORS.length]} />
          ))}
        </Pie>
        <Tooltip content={<CustomTooltip isMoney={isMoney} />} />
        <Legend
          verticalAlign="bottom"
          height={36}
          formatter={(value, entry) => (
            <span style={{ color: '#1c1915', fontSize: '0.82rem', fontWeight: 500 }}>
              {value} ({entry.payload.percentage ? `${entry.payload.percentage}%` : entry.payload[valueKey]})
            </span>
          )}
        />
      </PieChart>
    </ResponsiveContainer>
  );
}

export function AttendanceHeatmap({ cells = [] }) {
  const [activeCell, setActiveCell] = useState(null);

  if (!cells || !cells.length) return null;

  // Group cells by dayIndex (1..7)
  const days = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
  const maxCount = Math.max(...cells.map((c) => c.count || 0), 1);

  const getLevel = (count) => {
    if (!count || count === 0) return 0;
    const ratio = count / maxCount;
    if (ratio < 0.25) return 1;
    if (ratio < 0.5) return 2;
    if (ratio < 0.75) return 3;
    return 4;
  };

  return (
    <div>
      <div className="heatmap-wrap">
        <table className="heatmap-table">
          <thead>
            <tr>
              <th className="heatmap-th" style={{ width: '45px' }}></th>
              {Array.from({ length: 24 }).map((_, h) => (
                <th key={h} className="heatmap-th">
                  {h % 3 === 0 ? String(h).padStart(2, '0') : ''}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {days.map((dayName, dayIdx) => {
              const dayIndex = dayIdx + 1;
              const rowCells = cells.filter((c) => c.dayIndex === dayIndex);
              return (
                <tr key={dayName}>
                  <td className="heatmap-day-label">{dayName}</td>
                  {Array.from({ length: 24 }).map((_, h) => {
                    const cell = rowCells.find((c) => c.hour === h) || { count: 0, day: dayName, hour: h };
                    const lvl = getLevel(cell.count);
                    return (
                      <td key={h} style={{ padding: '2px' }}>
                        <div
                          className={`heatmap-cell heatmap-lvl-${lvl}`}
                          title={`${dayName} at ${String(h).padStart(2, '0')}:00 — ${cell.count} check-ins`}
                          onMouseEnter={() => setActiveCell(cell)}
                          onMouseLeave={() => setActiveCell(null)}
                        />
                      </td>
                    );
                  })}
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: '12px' }}>
        <div style={{ fontSize: '0.82rem', color: 'var(--muted)', minHeight: '20px' }}>
          {activeCell ? (
            <span>
              <strong>{activeCell.day}</strong> at <strong>{String(activeCell.hour).padStart(2, '0')}:00</strong>: {activeCell.count} check-in{activeCell.count === 1 ? '' : 's'}
            </span>
          ) : (
            <span>Hover over any hour cell to inspect check-in intensity</span>
          )}
        </div>
        <div className="heatmap-legend">
          <span>Less</span>
          <div className="heatmap-legend-scale">
            <span className="heatmap-legend-swatch heatmap-lvl-0" />
            <span className="heatmap-legend-swatch heatmap-lvl-1" />
            <span className="heatmap-legend-swatch heatmap-lvl-2" />
            <span className="heatmap-legend-swatch heatmap-lvl-3" />
            <span className="heatmap-legend-swatch heatmap-lvl-4" />
          </div>
          <span>More</span>
        </div>
      </div>
    </div>
  );
}

export function HorizontalRankingBar({ data = [], labelKey = 'name', valueKey = 'count', maxVal, suffix = '' }) {
  if (!data || !data.length) return null;
  const max = maxVal || Math.max(...data.map((d) => Number(d[valueKey]) || 0), 1);

  return (
    <div className="bars" style={{ gap: '10px' }}>
      {data.map((item, idx) => {
        const val = Number(item[valueKey]) || 0;
        const pct = Math.min((val / max) * 100, 100);
        return (
          <div className="bar-row" key={idx} style={{ gridTemplateColumns: '150px 1fr 60px' }}>
            <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }} title={item[labelKey]}>
              {item[labelKey]}
            </span>
            <div className="bar-track">
              <div className="bar-fill" style={{ width: `${pct}%`, background: THEME_COLORS[idx % THEME_COLORS.length] }} />
            </div>
            <span style={{ textAlign: 'right', fontWeight: 600 }}>
              {val.toLocaleString()}{suffix}
            </span>
          </div>
        );
      })}
    </div>
  );
}
