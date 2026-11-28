import { useEffect, useState } from 'react';
import { api, errorText } from '../../api';
import { Alert, Spinner } from '../../components/ui';
import AnalyticsFilters, { getPresetDates } from './AnalyticsFilters';
import AnalyticsKpiCard from './AnalyticsKpiCard';
import {
  ChartCard,
  MultiAreaChart,
  RevenueBarChart,
  DistributionDonutChart,
  AttendanceHeatmap,
  HorizontalRankingBar,
} from './AnalyticsCharts';

export default function AttendanceAnalytics() {
  const [filters, setFilters] = useState(() => getPresetDates('30d'));
  const [facilities, setFacilities] = useState([]);
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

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
      const resp = await api(`/api/reports/analytics/attendance?${params.toString()}`);
      if (resp && resp.available === false) {
        setError(resp.error || 'Attendance reporting service is unavailable.');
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
        showFacility={true}
        onChange={handleFilterChange}
        loading={loading}
      />

      <Alert>{error}</Alert>
      {loading && !report ? <Spinner label="Loading attendance analytics..." /> : null}

      {report ? (
        <>
          {/* Attendance KPIs */}
          <section className="kpi-grid">
            <AnalyticsKpiCard
              title="Total Check-ins"
              value={kpis?.totalCheckIns?.toLocaleString()}
              hint="Access attempts in period"
            />
            <AnalyticsKpiCard
              title="Today's Check-ins"
              value={kpis?.todayCheckIns?.toLocaleString()}
              hint="Club visits recorded today"
            />
            <AnalyticsKpiCard
              title="Granted Access"
              value={kpis?.grantedCheckIns?.toLocaleString()}
              hint={`${kpis?.grantRate || 0}% success rate`}
            />
            <AnalyticsKpiCard
              title="Denied Access"
              value={kpis?.deniedCheckIns?.toLocaleString()}
              hint="Access control blocks"
            />
            <AnalyticsKpiCard
              title="Floor Grant Ratio"
              value={`${kpis?.grantRate || 0}%`}
              hint="Valid subscription passes"
            />
          </section>

          {/* Daily Attendance Trend (Granted vs Denied) */}
          <ChartCard
            title="Daily Attendance & Access Ratio"
            subtitle="Granted vs Denied check-ins over the selected date range"
            empty={!report.dailyTrend?.length}
          >
            <MultiAreaChart
              data={report.dailyTrend}
              xKey="date"
              series={[
                { key: 'granted', name: 'Granted', color: '#157347' },
                { key: 'denied', name: 'Denied', color: '#b42318' },
              ]}
            />
          </ChartCard>

          {/* Hourly & Weekday Distribution */}
          <section className="chart-grid-2">
            <ChartCard
              title="Peak Check-in Hours (24h Distribution)"
              subtitle="Aggregated floor traffic by hour of the day"
              empty={!report.hourlyDistribution?.some((h) => h.total > 0)}
            >
              <RevenueBarChart data={report.hourlyDistribution} xKey="hourLabel" yKey="total" />
            </ChartCard>

            <ChartCard
              title="Traffic by Day of the Week"
              subtitle="Weekly pattern of member check-in frequency"
              empty={!report.weekdayDistribution?.some((w) => w.total > 0)}
            >
              <RevenueBarChart data={report.weekdayDistribution} xKey="dayShort" yKey="total" />
            </ChartCard>
          </section>

          {/* 7x24 Attendance Heatmap */}
          <ChartCard
            title="7 × 24 Attendance Heatmap Matrix"
            subtitle="Hourly traffic density across days of the week (Hover to view cell check-in counts)"
            empty={!report.heatmap?.length}
          >
            <AttendanceHeatmap cells={report.heatmap} />
          </ChartCard>

          {/* Denial Reasons & Facility Breakdown */}
          <section className="chart-grid-2">
            <ChartCard
              title="Access Denial Reasons"
              subtitle="Categorization of denied check-in attempts"
              empty={!report.denialReasons?.length}
            >
              <DistributionDonutChart
                data={report.denialReasons}
                nameKey="reason"
                valueKey="count"
              />
            </ChartCard>

            <ChartCard
              title="Attendance by Facility Location"
              subtitle="Comparative check-in traffic per gym branch"
              empty={!report.byFacility?.length}
            >
              <HorizontalRankingBar
                data={report.byFacility}
                labelKey="facilityName"
                valueKey="total"
                suffix=" visits"
              />
            </ChartCard>
          </section>
        </>
      ) : null}
    </div>
  );
}
