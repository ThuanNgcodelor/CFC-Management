import { healthFeatureEnabled } from './utils/healthFeature';
import { Routes, Route, Navigate, useLocation } from 'react-router-dom';
import { Toaster } from 'react-hot-toast';
import { lazy, Suspense, useState, useEffect } from 'react';
import Login from './pages/Login';
import ForgotPassword from './pages/ForgotPassword';
import DashboardLayout from './layouts/DashboardLayout';
import AdminProfileApprovals from './pages/AdminProfileApprovals';
import AdminProfileApprovalDetail from './pages/AdminProfileApprovalDetail';
import AdminUsers from './pages/AdminUsers';
import Profile from './pages/Profile';
import ServiceWorkerNavigateListener from './components/ServiceWorkerNavigateListener';
import Cookies from 'js-cookie';
import { authApi } from './api/authApi';
import { getRoleLandingPath } from './utils/roleNavigation';
import { canAccessHrPath } from './utils/hrPermissions';
import { APP_BOOKING, APP_HR, APP_OFFICE, OFFICE_ADMIN, hasAnyApp, hasApp, hasPermission, isBookingAdmin } from './utils/appAccess';
import { ocrLoginPath, ocrLoginTarget } from './utils/hrOcrCapture';

const NotificationShell = lazy(() => import('./layouts/NotificationShell'));

const NotificationShellSuspense = ({ children }) => (
  <Suspense fallback={<div className="flex h-[100dvh] items-center justify-center text-sm text-gray-500">Đang tải...</div>}>
    <NotificationShell>{children}</NotificationShell>
  </Suspense>
);

const HrOverview = lazy(() => import('./pages/hr/HrOverview'));
const HrReports = lazy(() => import('./pages/hr/HrReports'));
const HrEmployees = lazy(() => import('./pages/hr/HrEmployees'));
const HrEmployeeDetail = lazy(() => import('./pages/hr/HrEmployeeDetail'));
const HrEmployeeForm = lazy(() => import('./pages/hr/HrEmployeeForm'));
const HrProbationCandidates = lazy(() => import('./pages/hr/HrProbationCandidates'));
const HrProbationCandidateForm = lazy(() => import('./pages/hr/HrProbationCandidateForm'));
const HrProbationJobTemplateForm = lazy(() => import('./pages/hr/HrProbationJobTemplateForm'));
const HrGeneralLabor = lazy(() => import('./pages/hr/HrGeneralLabor'));
const HrGeneralLaborOnboarding = lazy(() => import('./pages/hr/HrGeneralLaborOnboarding'));
const HrGeneralLaborCapturePhone = lazy(() => import('./pages/hr/HrGeneralLaborCapturePhone'));
const HrCatalogs = lazy(() => import('./pages/hr/HrCatalogs'));
const HrImports = lazy(() => import('./pages/hr/HrImports'));
const HrHealthPortalImport = lazy(() => import('./pages/hr/HrHealthPortalImport'));
const HrSalaryRaises = lazy(() => import('./pages/hr/HrSalaryRaises'));
const HrMovements = lazy(() => import('./pages/hr/HrMovements'));
const HrRosters = lazy(() => import('./pages/hr/HrRosters'));
const HrRosterDetail = lazy(() => import('./pages/hr/HrRosterDetail'));
const HrAudit = lazy(() => import('./pages/hr/HrAudit'));
const HrTelegramEmployees = lazy(() => import('./pages/hr/HrTelegramEmployees'));
const HrPayroll = lazy(() => import('./pages/hr/HrPayroll'));
const HrAttendance = lazy(() => import('./pages/hr/HrAttendance'));
const HrProductionAttendance = lazy(() => import('./pages/hr/HrProductionAttendance'));
const HrAttendanceSandbox = lazy(() => import('./pages/hr/HrAttendanceSandbox'));
const HrNightRewards = lazy(() => import('./pages/hr/HrNightRewards'));
const Infrastructure = lazy(() => import('./pages/Infrastructure'));
const AdminUserEdit = lazy(() => import('./pages/admin/AdminUserEdit'));
const AppHome = lazy(() => import('./pages/home/AppHome'));
// Booking mở lại: tải theo yêu cầu để không làm nặng bundle của HR.
const BookingDashboard = lazy(() => import('./pages/Dashboard'));
const RoomBooking = lazy(() => import('./pages/RoomBooking'));
const CreateRoomBooking = lazy(() => import('./pages/CreateRoomBooking'));
const CarBooking = lazy(() => import('./pages/CarBooking'));
const CreateCarBooking = lazy(() => import('./pages/CreateCarBooking'));
const BookingDetail = lazy(() => import('./pages/BookingDetail'));
const AdminApprovals = lazy(() => import('./pages/AdminApprovals'));
const Notifications = lazy(() => import('./pages/Notifications'));
const BookingResources = lazy(() => import('./pages/booking/BookingResources'));

const OfficeDocuments = lazy(() => import('./pages/office/OfficeDocuments'));
const OfficeDocumentForm = lazy(() => import('./pages/office/OfficeDocumentForm'));
const OfficeDocumentDetail = lazy(() => import('./pages/office/OfficeDocumentDetail'));
const OfficeDelegations = lazy(() => import('./pages/office/OfficeDelegations'));
const OfficeTaskReport = lazy(() => import('./pages/office/OfficeTaskReport'));
const OfficeSettings = lazy(() => import('./pages/office/OfficeSettings'));
const OfficeImport = lazy(() => import('./pages/office/OfficeImport'));
const OfficeCalendar = lazy(() => import('./pages/office/OfficeCalendar'));
const AdminStorage = lazy(() => import('./pages/admin/AdminStorage'));

const SessionCheckScreen = ({ unavailable = false }) => (
  <div style={{ minHeight: '100vh', display: 'flex', flexDirection: 'column', gap: '12px', alignItems: 'center', justifyContent: 'center' }}>
    <span style={{ color: '#6b7280', fontSize: '14px' }}>
      {unavailable ? 'Chưa thể kết nối để kiểm tra phiên đăng nhập.' : 'Đang kiểm tra phiên đăng nhập...'}
    </span>
    {unavailable && <button type="button" onClick={() => window.location.reload()}>Thử lại</button>}
  </div>
);

// Được vào hệ thống khi có ít nhất một ứng dụng (HR hoặc Booking) do Admin cấp.
function hasSessionAccess() {
  return hasAnyApp(authApi.getUser());
}

// Trang login cũng phải khôi phục phiên bằng refresh token, đặc biệt khi iOS mở PWA lại.
const LoginRoute = ({ children }) => {
  const accessToken = Cookies.get('accessToken');
  const refreshToken = Cookies.get('refreshToken');
  const [status, setStatus] = useState(accessToken ? 'authenticated' : refreshToken ? 'refreshing' : 'guest');

  useEffect(() => {
    if (status !== 'refreshing') return;
    authApi.silentRefresh()
      .then((ok) => setStatus(ok ? 'authenticated' : 'guest'))
      .catch(() => setStatus('unavailable'));
  }, [status]);

  if (status === 'refreshing') return <SessionCheckScreen />;
  if (status === 'unavailable') return <SessionCheckScreen unavailable />;
  if (status === 'authenticated' && hasSessionAccess()) {
    return <Navigate to={ocrLoginTarget(window.location.search) || getRoleLandingPath(authApi.getRole())} replace />;
  }
  if (status === 'authenticated') {
    authApi.discardSession();
  }
  return children;
};

// Component bảo vệ Route Chung (Đã đăng nhập mới vào được)
// Nếu accessToken hết hạn nhưng còn refreshToken → tự lấy token mới (silent refresh)
const ProtectedRoute = ({ children }) => {
  const location = useLocation();
  const accessToken = Cookies.get('accessToken');
  const refreshToken = Cookies.get('refreshToken');
  const [status, setStatus] = useState(accessToken ? 'ok' : refreshToken ? 'refreshing' : 'denied');

  useEffect(() => {
    if (status !== 'refreshing') return;
    authApi.silentRefresh()
      .then((ok) => setStatus(ok ? 'ok' : 'denied'))
      .catch(() => setStatus('unavailable'));
  }, [status]);

  if (status === 'refreshing') {
    // Hiện màn hình chờ nhẹ trong khi refresh
    return <SessionCheckScreen />;
  }
  if (status === 'unavailable') return <SessionCheckScreen unavailable />;
  if (status === 'denied') {
    return <Navigate to={ocrLoginPath(location.pathname)} replace />;
  }
  if (!hasSessionAccess()) {
    authApi.discardSession();
    return <Navigate to={ocrLoginPath(location.pathname)} replace />;
  }
  return children;
};

// Component bảo vệ Route chỉ dành riêng cho Admin.
const AdminRoute = ({ children }) => {
  const role = authApi.getRole();
  if (role !== 'ADMIN') {
    return <Navigate to="/" replace />;
  }
  return children;
};

const HrPageAccess = ({ children }) => {
  const location = useLocation();
  const user = authApi.getUser();
  // Không có quyền HR thì về Home, tránh vòng lặp chuyển hướng /manager/hr -> /manager/hr.
  if (!hasApp(user, APP_HR)) return <Navigate to="/" replace />;
  return canAccessHrPath(user?.role, location.pathname)
    ? children : <Navigate to="/manager/hr" replace />;
};

const PageSuspense = ({ children }) => (
  <Suspense fallback={<div className="py-12 text-center text-sm text-gray-500">Đang tải...</div>}>
    {children}
  </Suspense>
);

const BookingRoute = ({ children }) => (
  hasApp(authApi.getUser(), APP_BOOKING) ? <PageSuspense>{children}</PageSuspense> : <Navigate to="/" replace />
);

// Duyệt yêu cầu và quản lý phòng/xe: quản trị phòng họp hoặc quản trị xe.
const BookingAdminRoute = ({ children }) => (
  isBookingAdmin(authApi.getUser()) ? <PageSuspense>{children}</PageSuspense> : <Navigate to="/booking" replace />
);

const OfficeRoute = ({ children }) => (
  hasApp(authApi.getUser(), APP_OFFICE) ? <PageSuspense>{children}</PageSuspense> : <Navigate to="/" replace />
);

const OfficeAdminRoute = ({ children }) => (
  hasPermission(authApi.getUser(), OFFICE_ADMIN) ? <PageSuspense>{children}</PageSuspense> : <Navigate to="/office" replace />
);

const ManagerRoute = ({ children }) => <ProtectedRoute><HrPageAccess>{children}</HrPageAccess></ProtectedRoute>;

const HrRoute = ({ children }) => (
  <ManagerRoute>
    <Suspense fallback={<div className="py-12 text-center text-sm text-gray-500">Đang tải phân hệ nhân sự...</div>}>
      {children}
    </Suspense>
  </ManagerRoute>
);

const HrHealth = lazy(() => import('./pages/health/HrHealth'));
const HealthSelfPortal = lazy(() => import('./pages/health/HealthSelfPortal'));
const OfficePublicView = lazy(() => import('./pages/office/OfficePublicView'));

function App() {

  return (
    <>
      <ServiceWorkerNavigateListener />
      <Toaster position="top-right" />
      <Routes>
      <Route path="/health-lookup" element={healthFeatureEnabled ? <HealthSelfPortal /> : <Navigate to="/" replace />} />
      {/* No-login "Mở văn bản" email link (OfficeViewLinkTokens) — must stay outside ProtectedRoute/DashboardLayout. */}
      <Route path="/o/view/:token" element={
        <Suspense fallback={<div className="flex h-[100dvh] items-center justify-center text-sm text-gray-500">Đang tải...</div>}>
          <OfficePublicView />
        </Suspense>
      } />
      <Route path="/login" element={
        <LoginRoute>
          <Login />
        </LoginRoute>
      } />
      <Route path="/forgot-password" element={
        <LoginRoute>
          <ForgotPassword />
        </LoginRoute>
      } />

      {/* Phone capture is HR-only, without the desktop dashboard shell. */}
      <Route path="/manager/hr/general-labor/ocr-capture/:id" element={<HrRoute><HrGeneralLaborCapturePhone /></HrRoute>} />
      {/* Protected Routes */}
      {/* Trang Home chọn ứng dụng (giống home.base.vn), không dùng khung menu bên trái. */}
      <Route path="/" element={<ProtectedRoute><NotificationShellSuspense><PageSuspense><AppHome /></PageSuspense></NotificationShellSuspense></ProtectedRoute>} />
      <Route element={
        <ProtectedRoute>
          <NotificationShellSuspense><DashboardLayout /></NotificationShellSuspense>
        </ProtectedRoute>
      }>
        <Route path="profile" element={<Profile />} />
        <Route path="admin/infrastructure" element={<AdminRoute><Infrastructure /></AdminRoute>} />

        {/* Phân hệ HR dành cho ADMIN và MANAGER. */}
        <Route path="manager/hr" element={<HrRoute><HrOverview /></HrRoute>} />
        <Route path="manager/hr/health" element={healthFeatureEnabled ? <HrRoute><HrHealth /></HrRoute> : <Navigate to="/manager/hr" replace />} />
        <Route path="manager/hr/reports" element={<HrRoute><HrReports /></HrRoute>} />
        <Route path="manager/hr/employees" element={<HrRoute><HrEmployees /></HrRoute>} />
        <Route path="manager/hr/employees/new" element={<HrRoute><HrEmployeeForm /></HrRoute>} />
        <Route path="manager/hr/employees/:id" element={<HrRoute><HrEmployeeDetail /></HrRoute>} />
        <Route path="manager/hr/employees/:id/edit" element={<HrRoute><HrEmployeeForm /></HrRoute>} />
        <Route path="manager/hr/probation" element={<HrRoute><HrProbationCandidates /></HrRoute>} />
        <Route path="manager/hr/probation/candidates/new" element={<HrRoute><HrProbationCandidateForm /></HrRoute>} />
        <Route path="manager/hr/probation/candidates/:id/edit" element={<HrRoute><HrProbationCandidateForm /></HrRoute>} />
        <Route path="manager/hr/probation/templates/new" element={<HrRoute><HrProbationJobTemplateForm /></HrRoute>} />
        <Route path="manager/hr/probation/templates/:id/edit" element={<HrRoute><HrProbationJobTemplateForm /></HrRoute>} />
        <Route path="manager/hr/general-labor" element={<HrRoute><HrGeneralLabor /></HrRoute>} />
        <Route path="manager/hr/general-labor/new" element={<HrRoute><HrGeneralLaborOnboarding /></HrRoute>} />
        <Route path="manager/hr/catalogs" element={<HrRoute><HrCatalogs /></HrRoute>} />
        <Route path="manager/hr/imports" element={<HrRoute><HrImports /></HrRoute>} />
        <Route path="manager/hr/health-portal" element={<HrRoute><HrHealthPortalImport /></HrRoute>} />
        <Route path="manager/hr/salary-raises" element={<HrRoute><HrSalaryRaises /></HrRoute>} />
        <Route path="manager/hr/movements" element={<HrRoute><HrMovements /></HrRoute>} />
        <Route path="manager/hr/rosters" element={<HrRoute><HrRosters /></HrRoute>} />
        <Route path="manager/hr/rosters/:id" element={<HrRoute><HrRosterDetail /></HrRoute>} />
        <Route path="manager/hr/audit" element={<HrRoute><HrAudit /></HrRoute>} />
        <Route path="manager/hr/telegram" element={<HrRoute><HrTelegramEmployees /></HrRoute>} />
        <Route path="manager/hr/payroll" element={<HrRoute><HrPayroll /></HrRoute>} />
        <Route path="manager/hr/document-templates" element={<Navigate to="/manager/hr" replace />} />
        <Route path="manager/hr/word-editor/:id" element={<Navigate to="/manager/hr" replace />} />
        <Route path="manager/hr/attendance" element={<HrRoute><HrAttendance /></HrRoute>} />
        <Route path="manager/hr/attendance/production" element={<HrRoute><HrProductionAttendance /></HrRoute>} />
        <Route path="manager/hr/attendance/sandbox" element={<HrRoute><HrAttendanceSandbox /></HrRoute>} />
        <Route path="manager/hr/attendance/night-rewards" element={<HrRoute><HrNightRewards /></HrRoute>} />

        {/* Quản trị tài khoản */}
        <Route path="admin">
          <Route path="profile-approvals" element={
            <AdminRoute>
              <AdminProfileApprovals />
            </AdminRoute>
          } />
          <Route path="profile-approvals/:id" element={
            <AdminRoute>
              <AdminProfileApprovalDetail />
            </AdminRoute>
          } />
          <Route path="users/:id" element={<AdminRoute><PageSuspense><AdminUserEdit /></PageSuspense></AdminRoute>} />
          <Route path="users" element={
            <AdminRoute>
              <AdminUsers />
            </AdminRoute>
          } />
          <Route path="storage" element={<AdminRoute><PageSuspense><AdminStorage /></PageSuspense></AdminRoute>} />
        </Route>

        {/* Booking: giữ đường dẫn cũ để link trong email/push vẫn mở được. */}
        <Route path="booking" element={<BookingRoute><BookingDashboard /></BookingRoute>} />
        <Route path="booking/resources" element={<BookingAdminRoute><BookingResources /></BookingAdminRoute>} />
        <Route path="rooms" element={<BookingRoute><RoomBooking /></BookingRoute>} />
        <Route path="rooms/create" element={<BookingRoute><CreateRoomBooking /></BookingRoute>} />
        <Route path="cars" element={<BookingRoute><CarBooking /></BookingRoute>} />
        <Route path="cars/create" element={<BookingRoute><CreateCarBooking /></BookingRoute>} />
        <Route path="admin/approvals" element={<BookingAdminRoute><AdminApprovals /></BookingAdminRoute>} />
        <Route path="admin/approvals/:id" element={<BookingRoute><BookingDetail /></BookingRoute>} />
        {/* Office (công văn). */}
        {['office', 'office/awaiting', 'office/received', 'office/following', 'office/created', 'office/favorites', 'office/expired', 'office/archived', 'office/trash'].map((path) => (
          <Route key={path} path={path} element={<OfficeRoute><OfficeDocuments /></OfficeRoute>} />
        ))}
        <Route path="office/documents/new" element={<OfficeRoute><OfficeDocumentForm /></OfficeRoute>} />
        <Route path="office/documents/:id" element={<OfficeRoute><OfficeDocumentDetail /></OfficeRoute>} />
        <Route path="office/documents/:id/edit" element={<OfficeRoute><OfficeDocumentForm /></OfficeRoute>} />
        <Route path="office/delegations" element={<OfficeRoute><OfficeDelegations /></OfficeRoute>} />
        <Route path="office/reports/tasks" element={<OfficeRoute><OfficeTaskReport /></OfficeRoute>} />
        <Route path="office/import" element={<OfficeRoute><OfficeImport /></OfficeRoute>} />
        <Route path="office/calendar" element={<OfficeRoute><OfficeCalendar /></OfficeRoute>} />
        <Route path="office/settings" element={<OfficeAdminRoute><OfficeSettings /></OfficeAdminRoute>} />
        <Route path="notifications" element={<PageSuspense><Notifications /></PageSuspense>} />
      </Route>
    </Routes>
    </>
  );
}

export default App;
