import { NavLink, Outlet } from 'react-router-dom';
import { PageHeader } from '../../components/ui';

const TABS = [
  { to: '/admin/analytics', label: 'Overview', end: true },
  { to: '/admin/analytics/revenue', label: 'Revenue' },
  { to: '/admin/analytics/members', label: 'Members' },
  { to: '/admin/analytics/subscriptions', label: 'Subscriptions' },
  { to: '/admin/analytics/attendance', label: 'Attendance' },
  { to: '/admin/analytics/trainers', label: 'Trainers' },
  { to: '/admin/analytics/facilities', label: 'Facilities' },
];

export default function AnalyticsLayout() {
  return (
    <div>
      <PageHeader
        eyebrow="Admin Analytics"
        title="Club Intelligence"
        text="Comprehensive business intelligence and operational metrics aggregated across PulseFit microservices."
      />

      <nav className="analytics-nav" aria-label="Analytics Sections">
        {TABS.map((tab) => (
          <NavLink
            key={tab.to}
            to={tab.to}
            end={tab.end}
            className={({ isActive }) => `analytics-tab ${isActive ? 'active' : ''}`}
          >
            {tab.label}
          </NavLink>
        ))}
      </nav>

      <Outlet />
    </div>
  );
}
