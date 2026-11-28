import { useEffect, useState } from 'react';
import { api, errorText } from '../../api';
import { Alert, Spinner } from '../../components/ui';
import AnalyticsFilters, { getPresetDates } from './AnalyticsFilters';
import AnalyticsKpiCard from './AnalyticsKpiCard';
import {
  ChartCard,
  TrendAreaChart,
  DistributionDonutChart,
  HorizontalRankingBar,
} from './AnalyticsCharts';

export default function SubscriptionAnalytics() {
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
      const resp = await api(`/api/reports/analytics/subscriptions?${params.toString()}`);
      if (resp && resp.available === false) {
        setError(resp.error || 'Subscription reporting service is unavailable.');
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
      {loading && !report ? <Spinner label="Loading subscription analytics..." /> : null}

      {report ? (
        <>
          {/* Subscription KPIs */}
          <section className="kpi-grid">
            <AnalyticsKpiCard
              title="Total Subscriptions"
              value={kpis?.totalSubscriptions?.toLocaleString()}
              hint="All historical contracts"
            />
            <AnalyticsKpiCard
              title="Active Subscriptions"
              value={kpis?.activeSubscriptions?.toLocaleString()}
              hint={`${kpis?.activeRate || 0}% active health ratio`}
            />
            <AnalyticsKpiCard
              title="Expired"
              value={kpis?.expiredSubscriptions?.toLocaleString()}
              hint="Lapsed membership windows"
            />
            <AnalyticsKpiCard
              title="Cancelled"
              value={kpis?.cancelledSubscriptions?.toLocaleString()}
              hint="Explicitly terminated"
            />
            <AnalyticsKpiCard
              title="Pending Activation"
              value={kpis?.pendingSubscriptions?.toLocaleString()}
              hint="Awaiting demo payment"
            />
          </section>

          {/* Subscriptions Status & Popularity */}
          <section className="chart-grid-2">
            <ChartCard
              title="Subscription Status Distribution"
              subtitle="Active, Expired, Cancelled, and Pending breakdown"
              empty={!kpis?.totalSubscriptions}
            >
              <DistributionDonutChart
                data={[
                  { status: 'ACTIVE', count: kpis?.activeSubscriptions || 0 },
                  { status: 'EXPIRED', count: kpis?.expiredSubscriptions || 0 },
                  { status: 'CANCELLED', count: kpis?.cancelledSubscriptions || 0 },
                  { status: 'PENDING', count: kpis?.pendingSubscriptions || 0 },
                ]}
                nameKey="status"
                valueKey="count"
              />
            </ChartCard>

            <ChartCard
              title="Plan Popularity (Distribution)"
              subtitle="Adoption share across membership plans"
              empty={!report.planPopularity?.length}
            >
              <DistributionDonutChart
                data={report.planPopularity}
                nameKey="planName"
                valueKey="count"
              />
            </ChartCard>
          </section>

          {/* Creation Trends & Expiration Timeline */}
          <section className="chart-grid-2">
            <ChartCard
              title="New Subscription Activations"
              subtitle="Daily volume of membership windows initiated"
              empty={!report.creationTrend?.length}
            >
              <TrendAreaChart
                data={report.creationTrend}
                xKey="date"
                yKey="count"
                name="New Subscriptions"
                color="#e85d04"
              />
            </ChartCard>

            <ChartCard
              title="Upcoming Expiration Timeline"
              subtitle="Active subscriptions categorized by remaining validity days"
              empty={!report.expiryTimeline?.some((b) => b.count > 0)}
            >
              <HorizontalRankingBar
                data={report.expiryTimeline}
                labelKey="bracket"
                valueKey="count"
                suffix=" subs"
              />
            </ChartCard>
          </section>

          {/* Detailed Plan Breakdown List */}
          {report.planPopularity?.length ? (
            <section className="panel" style={{ marginTop: '20px' }}>
              <div className="panel-head">
                <h2>Membership Plan Performance</h2>
                <span className="muted">Catalog adoption summary</span>
              </div>
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Plan Name</th>
                      <th>Total Subscriptions</th>
                      <th>Adoption Share</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.planPopularity.map((p) => (
                      <tr key={p.planId}>
                        <td>
                          <strong>{p.planName}</strong>
                          <div className="muted">Plan ID #{p.planId}</div>
                        </td>
                        <td>
                          <strong>{p.count}</strong>
                        </td>
                        <td>{p.percentage}%</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>
          ) : null}
        </>
      ) : null}
    </div>
  );
}
