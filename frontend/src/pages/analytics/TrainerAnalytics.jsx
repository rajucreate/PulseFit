import { useEffect, useState } from 'react';
import { api, errorText } from '../../api';
import { Alert, Spinner } from '../../components/ui';
import AnalyticsKpiCard from './AnalyticsKpiCard';
import {
  ChartCard,
  DistributionDonutChart,
  RevenueBarChart,
  HorizontalRankingBar,
} from './AnalyticsCharts';

export default function TrainerAnalytics() {
  const [facilities, setFacilities] = useState([]);
  const [facilityId, setFacilityId] = useState('');
  const [report, setReport] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    api('/api/facilities')
      .then((data) => setFacilities(data || []))
      .catch(() => setFacilities([]));
  }, []);

  async function loadData(targetFacilityId = facilityId) {
    setLoading(true);
    setError('');
    const params = new URLSearchParams();
    if (targetFacilityId) params.set('facilityId', targetFacilityId);

    try {
      const resp = await api(`/api/reports/analytics/trainers?${params.toString()}`);
      if (resp && resp.available === false) {
        setError(resp.error || 'Trainer reporting service is unavailable.');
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
    loadData(facilityId);
  }, []);

  function handleFacilityChange(e) {
    const val = e.target.value;
    setFacilityId(val);
    loadData(val);
  }

  const kpis = report?.kpis;

  return (
    <div>
      <div className="analytics-filter-card" style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
        <div className="field-inline">
          <span>Filter by Gym Facility:</span>
          <select value={facilityId} onChange={handleFacilityChange}>
            <option value="">All Facilities</option>
            {facilities.map((f) => (
              <option key={f.id} value={f.id}>
                {f.name}
              </option>
            ))}
          </select>
        </div>
        <button
          className="btn btn-secondary"
          type="button"
          onClick={() => { setFacilityId(''); loadData(''); }}
          style={{ padding: '6px 14px', fontSize: '0.85rem' }}
        >
          Reset Filter
        </button>
      </div>

      <Alert>{error}</Alert>
      {loading && !report ? <Spinner label="Loading trainer analytics..." /> : null}

      {report ? (
        <>
          {/* Trainer KPIs */}
          <section className="kpi-grid">
            <AnalyticsKpiCard
              title="Total Trainers"
              value={kpis?.totalTrainers?.toLocaleString()}
              hint="Registered fitness staff"
            />
            <AnalyticsKpiCard
              title="Active Trainers"
              value={kpis?.activeTrainers?.toLocaleString()}
              hint="Currently active roster"
            />
            <AnalyticsKpiCard
              title="Inactive Trainers"
              value={kpis?.inactiveTrainers?.toLocaleString()}
              hint="Deactivated profiles"
            />
            <AnalyticsKpiCard
              title="Assigned Trainees"
              value={kpis?.totalAssignedMembers?.toLocaleString()}
              hint="Active member assignments"
            />
            <AnalyticsKpiCard
              title="Avg Trainer Workload"
              value={`${kpis?.averageWorkload || 0} members`}
              hint="Average trainees per trainer"
            />
          </section>

          {/* Trainer Specialization & Facility Distribution */}
          <section className="chart-grid-2">
            <ChartCard
              title="Trainer Specializations"
              subtitle="Distribution of training disciplines across the club"
              empty={!report.specializations?.length}
            >
              <DistributionDonutChart
                data={report.specializations}
                nameKey="specialization"
                valueKey="count"
              />
            </ChartCard>

            <ChartCard
              title="Trainers by Facility"
              subtitle="Coaching staff allocation per gym location"
              empty={!report.byFacility?.length}
            >
              <HorizontalRankingBar
                data={report.byFacility}
                labelKey="facility"
                valueKey="count"
                suffix=" trainers"
              />
            </ChartCard>
          </section>

          {/* Experience Brackets */}
          <ChartCard
            title="Trainer Experience Profile"
            subtitle="Years of professional coaching experience"
            empty={!report.experienceBrackets?.some((b) => b.count > 0)}
          >
            <RevenueBarChart data={report.experienceBrackets} xKey="bracket" yKey="count" />
          </ChartCard>

          {/* Trainer Roster & Workload Summary Table */}
          <section className="panel" style={{ marginTop: '20px' }}>
            <div className="panel-head">
              <h2>Trainer Coaching Roster</h2>
              <span className="muted">Assigned member density</span>
            </div>
            {!report.trainerRoster?.length ? (
              <p className="muted">No trainers found for this facility filter.</p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Trainer Name</th>
                      <th>Specialization</th>
                      <th>Experience</th>
                      <th>Facility</th>
                      <th>Availability</th>
                      <th>Assigned Members</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {report.trainerRoster.map((t) => (
                      <tr key={t.id}>
                        <td>
                          <strong>{t.name}</strong>
                          <div className="muted">ID #{t.id}</div>
                        </td>
                        <td>{t.specialization}</td>
                        <td>{t.experienceYears} years</td>
                        <td>{t.facility}</td>
                        <td>{t.availability}</td>
                        <td>
                          <span
                            className="badge badge-neutral"
                            style={{ fontWeight: 700 }}
                          >
                            {t.assignedMembers} members
                          </span>
                        </td>
                        <td>
                          <span
                            className={`badge ${
                              t.status === 'ACTIVE' ? 'badge-good' : 'badge-bad'
                            }`}
                          >
                            {t.status}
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
