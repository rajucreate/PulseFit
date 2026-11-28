import { useEffect, useState } from 'react';
import { api, errorText } from '../../api';
import { Alert, Spinner } from '../../components/ui';
import { formatMoney, formatDateTime, formatDate } from '../../format';
import AnalyticsFilters, { getPresetDates } from './AnalyticsFilters';
import AnalyticsKpiCard from './AnalyticsKpiCard';
import {
  ChartCard,
  RevenueBarChart,
  TrendAreaChart,
  DistributionDonutChart,
  HorizontalRankingBar,
} from './AnalyticsCharts';

export default function AnalyticsOverview() {
  const [filters, setFilters] = useState(() => getPresetDates('30d'));
  const [facilities, setFacilities] = useState([]);
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Load facilities for filter dropdown
  useEffect(() => {
    api('/api/facilities')
      .then((data) => setFacilities(data || []))
      .catch(() => setFacilities([]));
  }, []);

  async function loadData(currentFilters = filters) {
    setLoading(true);
    setError('');
    const params = new URLSearchParams();
    if (currentFilters.from) params.set('from', currentFilters.from);
    if (currentFilters.to) params.set('to', currentFilters.to);
    if (currentFilters.facilityId) params.set('facilityId', currentFilters.facilityId);

    try {
      const resp = await api(`/api/reports/analytics/overview?${params.toString()}`);
      if (resp && resp.available === false) {
        setError(resp.error || 'Reporting service is currently unavailable.');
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
        facilities={facilities}
        onChange={handleFilterChange}
        loading={loading}
      />

      <Alert>{error}</Alert>
      {loading && !report ? <Spinner label="Aggregating club analytics..." /> : null}

      {report ? (
        <>
          {/* Executive KPI Cards */}
          <section className="kpi-grid">
            <AnalyticsKpiCard
              title="Total Members"
              value={kpis?.totalMembers?.toLocaleString()}
              hint={`${kpis?.activeMembers || 0} currently active`}
            />
            <AnalyticsKpiCard
              title="New Members (Period)"
              value={kpis?.newMembersInPeriod?.value?.toLocaleString()}
              comparison={kpis?.newMembersInPeriod}
              hint="vs previous equivalent period"
            />
            <AnalyticsKpiCard
              title="Active Subscriptions"
              value={kpis?.activeSubscriptions?.toLocaleString()}
              hint={`${kpis?.expiredSubscriptions || 0} expired`}
            />
            <AnalyticsKpiCard
              title="Period Revenue"
              value={formatMoney(kpis?.periodRevenue?.value || 0)}
              comparison={kpis?.periodRevenue}
              hint="vs previous period"
            />
            <AnalyticsKpiCard
              title="Total Revenue (All Time)"
              value={formatMoney(kpis?.totalRevenueAllTime || 0)}
              hint="Verified success transactions"
            />
            <AnalyticsKpiCard
              title="Period Check-ins"
              value={kpis?.periodAttendance?.value?.toLocaleString()}
              comparison={kpis?.periodAttendance}
              hint={`${kpis?.grantedCount || 0} granted · ${kpis?.deniedCount || 0} denied`}
            />
            <AnalyticsKpiCard
              title="Today's Attendance"
              value={kpis?.todayAttendance?.toLocaleString()}
              hint="Floor access attempts today"
            />
            <AnalyticsKpiCard
              title="Active Facilities & Staff"
              value={`${kpis?.activeFacilities || 0} / ${kpis?.totalFacilities || 0}`}
              hint={`${kpis?.activeTrainers || 0} active trainers`}
            />
          </section>

          {/* Revenue Overview Section */}
          <section className="chart-grid-2">
            <ChartCard
              title="Monthly Revenue Trend"
              subtitle="Aggregated successful transactions over the last 12 months"
              empty={!report.monthlyRevenue?.length}
            >
              <RevenueBarChart data={report.monthlyRevenue} xKey="month" yKey="amount" />
            </ChartCard>

            <ChartCard
              title="Revenue by Payment Method"
              subtitle="Transaction distribution by payment channel"
              empty={!report.paymentMethods?.length}
            >
              <DistributionDonutChart
                data={report.paymentMethods}
                nameKey="method"
                valueKey="amount"
                isMoney
              />
            </ChartCard>
          </section>

          {/* Membership & Attendance Trends */}
          <section className="chart-grid-2">
            <ChartCard
              title="Daily Attendance Trend"
              subtitle="Check-in volume across the selected date window"
              empty={!report.attendanceDailyTrend?.length}
            >
              <TrendAreaChart
                data={report.attendanceDailyTrend}
                xKey="date"
                yKey="total"
                name="Total Check-ins"
                color="#e85d04"
              />
            </ChartCard>

            <ChartCard
              title="Peak Attendance Hours"
              subtitle="Hourly check-in volume (24-hour distribution)"
              empty={!report.peakHours?.some((h) => h.total > 0)}
            >
              <RevenueBarChart data={report.peakHours} xKey="hourLabel" yKey="total" />
            </ChartCard>
          </section>

          {/* Plan Popularity & Facility Volume */}
          <section className="chart-grid-2">
            <ChartCard
              title="Plan Popularity Distribution"
              subtitle="Active & historical subscription plan adoption"
              empty={!report.planPopularity?.length}
            >
              <HorizontalRankingBar
                data={report.planPopularity}
                labelKey="planName"
                valueKey="count"
                suffix=" subs"
              />
            </ChartCard>

            <ChartCard
              title="Check-in Volume by Facility"
              subtitle="Total visits per gym location during selected period"
              empty={!report.attendanceByFacility?.length}
            >
              <HorizontalRankingBar
                data={report.attendanceByFacility}
                labelKey="facilityName"
                valueKey="total"
                suffix=" visits"
              />
            </ChartCard>
          </section>

          {/* Recent Operational Activity Feeds */}
          <section className="chart-grid-3" style={{ marginTop: '10px' }}>
            {/* Recent Payments */}
            <div className="panel" style={{ padding: '16px' }}>
              <div className="panel-head">
                <h3 style={{ margin: 0, fontSize: '1.05rem' }}>Recent Payments</h3>
              </div>
              {!report.recentPayments?.length ? (
                <p className="muted">No recent transactions.</p>
              ) : (
                <ul className="feed">
                  {report.recentPayments.map((p) => (
                    <li key={p.id}>
                      <div>
                        <strong>{formatMoney(p.amount)}</strong>
                        <span>{p.paymentMethod} · {p.status}</span>
                      </div>
                      <span className="muted" style={{ fontSize: '0.78rem' }}>
                        {formatDate(p.paymentDate)}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </div>

            {/* Recent Check-ins */}
            <div className="panel" style={{ padding: '16px' }}>
              <div className="panel-head">
                <h3 style={{ margin: 0, fontSize: '1.05rem' }}>Recent Check-ins</h3>
              </div>
              {!report.recentAttendance?.length ? (
                <p className="muted">No recent check-ins.</p>
              ) : (
                <ul className="feed">
                  {report.recentAttendance.map((a) => (
                    <li key={a.id}>
                      <div>
                        <strong>Member #{a.memberId}</strong>
                        <span>Facility #{a.facilityId}</span>
                      </div>
                      <span
                        className={`badge ${
                          a.accessStatus === 'GRANTED' ? 'badge-good' : 'badge-bad'
                        }`}
                      >
                        {a.accessStatus}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </div>

            {/* Recent Members */}
            <div className="panel" style={{ padding: '16px' }}>
              <div className="panel-head">
                <h3 style={{ margin: 0, fontSize: '1.05rem' }}>New Registrations</h3>
              </div>
              {!report.recentMembers?.length ? (
                <p className="muted">No recent registrations.</p>
              ) : (
                <ul className="feed">
                  {report.recentMembers.map((m) => (
                    <li key={m.id}>
                      <div>
                        <strong>{m.name}</strong>
                        <span>{m.email}</span>
                      </div>
                      <span className="badge badge-neutral">{m.status}</span>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </section>
        </>
      ) : null}
    </div>
  );
}
