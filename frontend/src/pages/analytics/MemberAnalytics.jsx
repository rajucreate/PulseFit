import { useEffect, useState } from 'react';
import { api, errorText } from '../../api';
import { Alert, Spinner } from '../../components/ui';
import { formatDate } from '../../format';
import AnalyticsFilters, { getPresetDates } from './AnalyticsFilters';
import AnalyticsKpiCard from './AnalyticsKpiCard';
import {
  ChartCard,
  TrendAreaChart,
  DistributionDonutChart,
  HorizontalRankingBar,
} from './AnalyticsCharts';

export default function MemberAnalytics() {
  const [filters, setFilters] = useState(() => getPresetDates('30d'));
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  async function loadData(currentFilters = filters) {
    setLoading(true);
    setError('');
    const params = new URLSearchParams();
    if (currentFilters.from) params.set('from', currentFilters.from);
    if (currentFilters.to) params.set('to', currentFilters.to);

    try {
      const resp = await api(`/api/reports/analytics/members?${params.toString()}`);
      if (resp && resp.available === false) {
        setError(resp.error || 'Member reporting service is unavailable.');
        setReport(null);
      } else {
        setReport(resp?.data || null);
      }
    } catch (err) {
      setError(errorText(err));
      setReport(null);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadData(filters);
  }, []);

  function handleFilterChange(nextFilters) {
    setFilters(nextFilters);
    loadData(nextFilters);
  }

  const kpis = report?.kpis;

  return (
    <div>
      <AnalyticsFilters
        filters={filters}
        showFacility={false}
        onChange={handleFilterChange}
        loading={loading}
      />

      <Alert>{error}</Alert>
      {loading && !report ? <Spinner label="Loading member analytics..." /> : null}

      {report ? (
        <>
          {/* Member KPIs */}
          <section className="kpi-grid">
            <AnalyticsKpiCard
              title="Total Members"
              value={kpis?.totalMembers?.toLocaleString()}
              hint="All registered members"
            />
            <AnalyticsKpiCard
              title="Active Members"
              value={kpis?.activeMembers?.toLocaleString()}
              hint={`${kpis?.activeRatio || 0}% active engagement`}
            />
            <AnalyticsKpiCard
              title="Inactive Members"
              value={kpis?.inactiveMembers?.toLocaleString()}
              hint="Lapsed or pending claim"
            />
            <AnalyticsKpiCard
              title="New Registrations"
              value={kpis?.newMembers?.value?.toLocaleString()}
              comparison={kpis?.newMembers}
              hint="vs previous period"
            />
            <AnalyticsKpiCard
              title="Membership Growth Rate"
              value={`${kpis?.growthRate || 0}%`}
              hint="Net expansion rate in period"
            />
          </section>

          {/* Member Registration Trends & Status Distribution */}
          <section className="chart-grid-2">
            <ChartCard
              title="Member Registration Trend"
              subtitle="Daily influx of newly registered club profiles"
              empty={!report.registrationTrend?.length}
            >
              <TrendAreaChart
                data={report.registrationTrend}
                xKey="date"
                yKey="count"
                name="New Members"
                color="#e85d04"
              />
            </ChartCard>

            <ChartCard
              title="Member Status Distribution"
              subtitle="Ratio of active vs inactive club members"
              empty={!kpis?.totalMembers}
            >
              <DistributionDonutChart
                data={[
                  { status: 'Active Members', count: kpis?.activeMembers || 0 },
                  { status: 'Inactive Members', count: kpis?.inactiveMembers || 0 },
                ]}
                nameKey="status"
                valueKey="count"
              />
            </ChartCard>
          </section>

          {/* Age Demographics Breakdown */}
          <ChartCard
            title="Member Age Demographics"
            subtitle="Calculated from recorded member date of birth data"
            empty={!report.ageDemographics?.length}
          >
            <HorizontalRankingBar
              data={report.ageDemographics}
              labelKey="bracket"
              valueKey="count"
              suffix=" members"
            />
          </ChartCard>

          {/* Recent Registrations Table */}
          <section className="panel" style={{ marginTop: '20px' }}>
            <div className="panel-head">
              <h2>Recent Member Registrations</h2>
              <span className="muted">Latest joined members</span>
            </div>
            {!report.recentMembers?.length ? (
              <p className="muted">No members recorded.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Member</th>
                      <th>Email</th>
                      <th>Status</th>
                      <th>Joined Date</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.recentMembers.map((m) => (
                      <tr key={m.id}>
                        <td>
                          <strong>{m.name}</strong>
                          <div className="muted">ID #{m.id}</div>
                        </td>
                        <td>{m.email}</td>
                        <td>
                          <span
                            className={`badge ${
                              m.status === 'ACTIVE' ? 'badge-good' : 'badge-neutral'
                            }`}
                          >
                            {m.status}
                          </span>
                        </td>
                        <td>{formatDate(m.createdAt)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </>
      ) : null}
    </div>
  );
}
