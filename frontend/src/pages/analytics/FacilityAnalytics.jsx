import { useEffect, useState } from 'react';
import { api, errorText } from '../../api';
import { Alert, Spinner } from '../../components/ui';
import AnalyticsFilters, { getPresetDates } from './AnalyticsFilters';
import AnalyticsKpiCard from './AnalyticsKpiCard';
import {
  ChartCard,
  HorizontalRankingBar,
  DistributionDonutChart,
  RevenueBarChart,
} from './AnalyticsCharts';

export default function FacilityAnalytics() {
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
      const resp = await api(`/api/reports/analytics/facilities?${params.toString()}`);
      if (resp && resp.available === false) {
        setError(resp.error || 'Facility reporting service is unavailable.');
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
      {loading && !report ? <Spinner label="Loading facility analytics..." /> : null}

      {report ? (
        <>
          {/* Facility KPIs */}
          <section className="kpi-grid">
            <AnalyticsKpiCard
              title="Total Facilities"
              value={kpis?.totalFacilities?.toLocaleString()}
              hint="Registered gym branches"
            />
            <AnalyticsKpiCard
              title="Active Locations"
              value={kpis?.activeFacilities?.toLocaleString()}
              hint="Currently operating clubs"
            />
            <AnalyticsKpiCard
              title="Inactive Facilities"
              value={kpis?.inactiveFacilities?.toLocaleString()}
              hint="Temporarily deactivated"
            />
            <AnalyticsKpiCard
              title="Total Period Visits"
              value={kpis?.totalPeriodVisits?.toLocaleString()}
              hint="Aggregated across all branches"
            />
          </section>

          {/* Attendance Share & Location Breakdown */}
          <section className="chart-grid-2">
            <ChartCard
              title="Attendance Share by Location"
              subtitle="Proportion of total club check-ins per facility"
              empty={!report.facilityComparison?.length}
            >
              <DistributionDonutChart
                data={report.facilityComparison}
                nameKey="name"
                valueKey="totalVisits"
              />
            </ChartCard>

            <ChartCard
              title="Facilities by District / Area"
              subtitle="Geographic branch footprint"
              empty={!report.locationDistribution?.length}
            >
              <RevenueBarChart
                data={report.locationDistribution}
                xKey="location"
                yKey="facilityCount"
              />
            </ChartCard>
          </section>

          {/* Attendance Volume per Branch */}
          <ChartCard
            title="Check-in Volume by Facility"
            subtitle="Total foot traffic recorded during the selected period"
            empty={!report.facilityComparison?.length}
          >
            <HorizontalRankingBar
              data={report.facilityComparison}
              labelKey="name"
              valueKey="totalVisits"
              suffix=" visits"
            />
          </ChartCard>

          {/* Detailed Facility Performance Table */}
          <section className="panel" style={{ marginTop: '20px' }}>
            <div className="panel-head">
              <h2>Facility Comparison & Capacity Ledger</h2>
              <span className="muted">Branch-by-branch operational metrics</span>
            </div>
            {!report.facilityComparison?.length ? (
              <p className="muted">No facility records found.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Facility</th>
                      <th>Location</th>
                      <th>Capacity</th>
                      <th>Operating Hours</th>
                      <th>Period Visits</th>
                      <th>Access Rate</th>
                      <th>Active Trainers</th>
                      <th>Foot-Traffic Share</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.facilityComparison.map((f) => (
                      <tr key={f.id}>
                        <td>
                          <strong>{f.name}</strong>
                          <div className="muted">Branch #{f.id}</div>
                        </td>
                        <td>{f.location}</td>
                        <td>{f.capacity ? `${f.capacity} members` : 'Unspecified'}</td>
                        <td>{f.operatingHours}</td>
                        <td>
                          <strong>{f.totalVisits}</strong>
                          <div className="muted" style={{ fontSize: '0.78rem' }}>
                            {f.grantedVisits} granted
                          </div>
                        </td>
                        <td>{f.grantRate}%</td>
                        <td>{f.activeTrainers} trainers</td>
                        <td>
                          <strong>{f.attendanceShare}%</strong>
                        </td>
                        <td>
                          <span
                            className={`badge ${
                              f.status === 'ACTIVE' ? 'badge-good' : 'badge-bad'
                            }`}
                          >
                            {f.status}
                          </span>
                        </td>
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
