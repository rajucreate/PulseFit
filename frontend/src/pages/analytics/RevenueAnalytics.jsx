import { useEffect, useState } from 'react';
import { api, errorText } from '../../api';
import { Alert, Spinner } from '../../components/ui';
import { formatMoney, formatDate } from '../../format';
import AnalyticsFilters, { getPresetDates } from './AnalyticsFilters';
import AnalyticsKpiCard from './AnalyticsKpiCard';
import {
  ChartCard,
  RevenueBarChart,
  TrendAreaChart,
  DistributionDonutChart,
  HorizontalRankingBar,
} from './AnalyticsCharts';

export default function RevenueAnalytics() {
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
      const resp = await api(`/api/reports/analytics/revenue?${params.toString()}`);
      if (resp && resp.available === false) {
        setError(resp.error || 'Payment and revenue reporting service is unavailable.');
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
      {loading && !report ? <Spinner label="Loading revenue analytics..." /> : null}

      {report ? (
        <>
          {/* Revenue KPIs */}
          <section className="kpi-grid">
            <AnalyticsKpiCard
              title="Period Revenue"
              value={formatMoney(kpis?.periodRevenue?.value || 0)}
              comparison={kpis?.periodRevenue}
              hint="vs previous period"
            />
            <AnalyticsKpiCard
              title="All-Time Revenue"
              value={formatMoney(kpis?.totalRevenueAllTime || 0)}
              hint="Cumulative verified ledger"
            />
            <AnalyticsKpiCard
              title="Successful Transactions"
              value={kpis?.successfulPayments?.toLocaleString()}
              hint="Completed settlements"
            />
            <AnalyticsKpiCard
              title="Failed / Refunded"
              value={`${kpis?.failedPayments || 0} / ${kpis?.refundedPayments || 0}`}
              hint="Failed / Refunded volume"
            />
            <AnalyticsKpiCard
              title="Avg Transaction Value"
              value={formatMoney(kpis?.averageTransactionValue || 0)}
              hint="Per successful payment"
            />
          </section>

          {/* Revenue Over Time Charts */}
          <section className="chart-grid-2">
            <ChartCard
              title="Revenue Trend (Daily)"
              subtitle="Daily transaction settlement volume"
              empty={!report.dailyRevenue?.length}
            >
              <TrendAreaChart
                data={report.dailyRevenue}
                xKey="date"
                yKey="amount"
                name="Settled Revenue"
                isMoney
                color="#e85d04"
              />
            </ChartCard>

            <ChartCard
              title="Monthly Revenue Performance"
              subtitle="Monthly comparison over the preceding 12 months"
              empty={!report.monthlyRevenue?.length}
            >
              <RevenueBarChart data={report.monthlyRevenue} xKey="month" yKey="amount" />
            </ChartCard>
          </section>

          {/* Payment Method & Status Distribution */}
          <section className="chart-grid-2">
            <ChartCard
              title="Payment Method Breakdown"
              subtitle="Revenue contribution by channel"
              empty={!report.byPaymentMethod?.length}
            >
              <DistributionDonutChart
                data={report.byPaymentMethod}
                nameKey="method"
                valueKey="amount"
                isMoney
              />
            </ChartCard>

            <ChartCard
              title="Payment Status Distribution"
              subtitle="Settlement vs failed/refunded ratios"
              empty={!report.byPaymentStatus?.length}
            >
              <DistributionDonutChart
                data={report.byPaymentStatus}
                nameKey="status"
                valueKey="count"
              />
            </ChartCard>
          </section>

          {/* Revenue by Plan */}
          {report.byPlan?.length ? (
            <ChartCard
              title="Revenue Generated by Membership Plan"
              subtitle="Gross income attributed to each subscription tier"
            >
              <HorizontalRankingBar
                data={report.byPlan.map((p) => ({ name: p.planName, count: Number(p.amount) }))}
                labelKey="name"
                valueKey="count"
                suffix=""
              />
            </ChartCard>
          ) : null}

          {/* Supporting Transactions Table */}
          <section className="panel" style={{ marginTop: '20px' }}>
            <div className="panel-head">
              <h2>Recent Transaction Ledger</h2>
              <span className="muted">Latest settled payments in scope</span>
            </div>
            {!report.recentTransactions?.length ? (
              <p className="muted">No transactions found in this range.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Transaction ID</th>
                      <th>Amount</th>
                      <th>Method</th>
                      <th>Status</th>
                      <th>Date</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.recentTransactions.map((tx) => (
                      <tr key={tx.id || tx.transactionId}>
                        <td>
                          <code>{tx.transactionId}</code>
                        </td>
                        <td>
                          <strong>{formatMoney(tx.amount)}</strong>
                        </td>
                        <td>{tx.paymentMethod}</td>
                        <td>
                          <span
                            className={`badge ${
                              tx.status === 'SUCCESS'
                                ? 'badge-good'
                                : tx.status === 'REFUNDED'
                                ? 'badge-warn'
                                : 'badge-bad'
                            }`}
                          >
                            {tx.status}
                          </span>
                        </td>
                        <td>{formatDate(tx.paymentDate)}</td>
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
