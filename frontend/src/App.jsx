import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth';
import Layout from './components/Layout';
import Attendance from './pages/Attendance';
import Audit from './pages/Audit';
import AcceptInvite from './pages/AcceptInvite';
import Dashboard from './pages/Dashboard';
import ForgotPassword from './pages/ForgotPassword';
import Invitations from './pages/Invitations';
import MemberInvitation from './pages/MemberInvitation';
import ChangePassword from './pages/ChangePassword';
import Login from './pages/Login';
import Register from './pages/Register';
import Members from './pages/Members';
import Plans from './pages/Plans';
import ResetPassword from './pages/ResetPassword';
import Reports from './pages/Reports';
import Subscriptions from './pages/Subscriptions';
import Team from './pages/Team';
import Trainers from './pages/Trainers';
import Facilities from './pages/Facilities';
import Notifications from './pages/Notifications';
import Payments from './pages/Payments';
import Checkout from './pages/Checkout';
import CheckoutResult from './pages/CheckoutResult';
import AnalyticsLayout from './pages/analytics/AnalyticsLayout';
import AnalyticsOverview from './pages/analytics/AnalyticsOverview';
import RevenueAnalytics from './pages/analytics/RevenueAnalytics';
import MemberAnalytics from './pages/analytics/MemberAnalytics';
import SubscriptionAnalytics from './pages/analytics/SubscriptionAnalytics';
import AttendanceAnalytics from './pages/analytics/AttendanceAnalytics';
import TrainerAnalytics from './pages/analytics/TrainerAnalytics';
import FacilityAnalytics from './pages/analytics/FacilityAnalytics';

function RequireAuth({ children }) {
  const { user } = useAuth();
  const location = useLocation();
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (user.mustChangePassword && location.pathname !== '/password-change') {
    return <Navigate to="/password-change" replace />;
  }
  return children;
}

function GuestOnly({ children }) {
  const { user } = useAuth();
  if (user?.mustChangePassword) return <Navigate to="/password-change" replace />;
  if (user) return <Navigate to="/" replace />;
  return children;
}

function RequireRole({ roles, children }) {
  const { user } = useAuth();
  if (!user || !roles.includes(user.role)) return <Navigate to="/" replace />;
  return children;
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<GuestOnly><Login /></GuestOnly>} />
      <Route path="/register" element={<GuestOnly><Register /></GuestOnly>} />
      <Route path="/forgot" element={<GuestOnly><ForgotPassword /></GuestOnly>} />
      <Route path="/reset/:token" element={<ResetPassword />} />
      <Route path="/invite/:token" element={<AcceptInvite />} />
      <Route path="/claim" element={<Navigate to="/register" replace />} />
      <Route path="/password-change" element={<RequireAuth><ChangePassword /></RequireAuth>} />
      <Route
        element={
          <RequireAuth>
            <Layout />
          </RequireAuth>
        }
      >
        <Route index element={<Dashboard />} />
        <Route path="plans" element={<Plans />} />
        <Route path="checkout/result" element={<RequireRole roles={['MEMBER']}><CheckoutResult /></RequireRole>} />
        <Route path="checkout/:planId" element={<RequireRole roles={['MEMBER']}><Checkout /></RequireRole>} />
        <Route path="members" element={<Members />} />
        <Route path="subscriptions" element={<Subscriptions />} />
        <Route path="attendance" element={<Attendance />} />
        <Route path="facilities" element={<Facilities />} />
        <Route path="payments" element={<RequireRole roles={['MEMBER', 'STAFF', 'ADMIN']}><Payments /></RequireRole>} />
        <Route path="notifications" element={<RequireRole roles={['MEMBER', 'STAFF', 'ADMIN']}><Notifications /></RequireRole>} />
        <Route path="trainers" element={<RequireRole roles={['MEMBER', 'STAFF', 'ADMIN']}><Trainers /></RequireRole>} />
        <Route path="reports" element={<RequireRole roles={['STAFF', 'ADMIN']}><Reports /></RequireRole>} />
        <Route
          path="admin/analytics"
          element={
            <RequireRole roles={['ADMIN']}>
              <AnalyticsLayout />
            </RequireRole>
          }
        >
          <Route index element={<AnalyticsOverview />} />
          <Route path="revenue" element={<RevenueAnalytics />} />
          <Route path="members" element={<MemberAnalytics />} />
          <Route path="subscriptions" element={<SubscriptionAnalytics />} />
          <Route path="attendance" element={<AttendanceAnalytics />} />
          <Route path="trainers" element={<TrainerAnalytics />} />
          <Route path="facilities" element={<FacilityAnalytics />} />
        </Route>
        <Route path="invitations" element={<RequireRole roles={['ADMIN']}><Invitations /></RequireRole>} />
        <Route path="member-invitations" element={<RequireRole roles={['ADMIN']}><MemberInvitation /></RequireRole>} />
        <Route path="team" element={<RequireRole roles={['ADMIN']}><Team /></RequireRole>} />
        <Route path="audit" element={<RequireRole roles={['ADMIN']}><Audit /></RequireRole>} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
