import { healthFeatureEnabled } from '../../utils/healthFeature';
import {
  Archive,
  ArrowUpDown,
  ChartNoAxesCombined,
  Clock3,
  ContactRound,
  FileCheck2,
  HardDrive,
  HardHat,
  LayoutDashboard,
  Library,
  KeyRound,
  Network,
  Upload,
  BadgeDollarSign,
  Bell,
  Eye,
  FilePen,
  Files,
  UserRoundCheck,
  CalendarRange,
  CarFront,
  CheckSquare,
  Home,
  Settings2,
  Star,
  MoreHorizontal,
  TableProperties,
  Send,
  Trash2,
  UserPlus,
  Users,
  Trophy,
} from 'lucide-react';
import { canAccessHrPath } from '../../utils/hrPermissions';
import {
  APP_BOOKING,
  APP_HR,
  APP_OFFICE,
  OFFICE_ADMIN,
  OFFICE_CLERK,
  canAdministerCars,
  canAdministerRooms,
  hasApp,
  hasPermission,
  isBookingAdmin,
} from '../../utils/appAccess';

export function buildNavigation({ user = {}, area = null, pendingRegistrationCount = 0 }) {
  const role = user.role;
  const isAdmin = role === 'ADMIN';
  const adminItems = [
    { name: 'Duyệt hồ sơ', path: '/admin/profile-approvals', icon: FileCheck2, show: isAdmin },
    {
      name: 'Tài khoản & phân quyền',
      path: '/admin/users',
      icon: Users,
      show: isAdmin,
      badge: pendingRegistrationCount,
    },
    { name: 'Hạ tầng mạng', path: '/admin/infrastructure', icon: Network, show: isAdmin },
    { name: 'Ổ lưu trữ', path: '/admin/storage', icon: HardDrive, show: isAdmin },
  ].filter((item) => item.show);

  const hrItems = hasApp(user, APP_HR) ? [
    { name: 'Tổng quan', path: '/manager/hr', icon: LayoutDashboard, exact: true },
    { name: 'Nhân sự', path: '/manager/hr/employees', icon: ContactRound },
    { name: 'Chấm công', path: '/manager/hr/attendance', icon: Clock3 },
    { name: 'Thử việc', path: '/manager/hr/probation', icon: UserPlus, group: 'Tuyển dụng' },
    { name: 'LĐ phổ thông', path: '/manager/hr/general-labor', icon: HardHat, group: 'Tuyển dụng' },
    { name: 'Tăng / Giảm', path: '/manager/hr/movements', icon: ArrowUpDown, group: 'Tuyển dụng' },
    { name: 'Nâng lương', path: '/manager/hr/salary-raises', icon: BadgeDollarSign, group: 'Lương thưởng' },
    { name: 'Gửi phiếu lương', path: '/manager/hr/payroll', icon: Send, group: 'Lương thưởng' },
    { name: 'Thưởng ca đêm', path: '/manager/hr/attendance/night-rewards', icon: Trophy, group: 'Lương thưởng' },
    { name: 'Sổ sức khỏe', path: '/manager/hr/health', icon: ContactRound, show: healthFeatureEnabled, group: 'Sổ sức khỏe' },
    { name: 'Gửi TK Sổ sức khỏe', path: '/manager/hr/health-portal', icon: KeyRound, group: 'Sổ sức khỏe' },
    { name: 'Danh sách tháng', path: '/manager/hr/rosters', icon: TableProperties, group: 'Báo cáo & danh mục' },
    { name: 'Báo cáo nhân sự', path: '/manager/hr/reports', icon: ChartNoAxesCombined, group: 'Báo cáo & danh mục' },
    { name: 'Danh mục', path: '/manager/hr/catalogs', icon: Library, group: 'Báo cáo & danh mục' },
  ].filter((item) => item.show !== false && canAccessHrPath(role, item.path)) : [];

  const bookingItems = hasApp(user, APP_BOOKING) ? [
    { name: 'Tổng quan', path: '/booking', icon: Home, exact: true },
    { name: 'Phòng họp', path: '/rooms', icon: CalendarRange },
    { name: 'Xe công tác', path: '/cars', icon: CarFront },
    { name: 'Duyệt yêu cầu', path: '/admin/approvals', icon: CheckSquare, show: isBookingAdmin(user) },
    {
      name: canAdministerRooms(user) && canAdministerCars(user) ? 'Phòng & xe'
        : canAdministerRooms(user) ? 'Quản lý phòng' : 'Quản lý xe',
      path: '/booking/resources',
      icon: Settings2,
      show: isBookingAdmin(user),
    },
    { name: 'Thông báo', path: '/notifications', icon: Bell },
  ].filter((item) => item.show !== false) : [];

  const officeItems = hasApp(user, APP_OFFICE) ? [
    { name: 'Văn bản', path: '/office', icon: Files, exact: true },
    { name: 'Chờ tôi duyệt', path: '/office/awaiting', icon: UserRoundCheck },
    { name: 'Lịch công văn', path: '/office/calendar', icon: CalendarRange },
    { name: 'Thông báo', path: '/notifications', icon: Bell },
    { name: 'Gửi đến tôi', path: '/office/received', icon: FileCheck2, group: 'Danh sách của tôi' },
    { name: 'Đang theo dõi', path: '/office/following', icon: Eye, group: 'Danh sách của tôi' },
    { name: 'Tạo bởi tôi', path: '/office/created', icon: FilePen, group: 'Danh sách của tôi' },
    { name: 'Yêu thích', path: '/office/favorites', icon: Star, group: 'Danh sách của tôi' },
    { name: 'Hết hiệu lực', path: '/office/expired', icon: Clock3, group: 'Lưu trữ' },
    { name: 'Cất giữ', path: '/office/archived', icon: Archive, group: 'Lưu trữ' },
    { name: 'Thùng rác', path: '/office/trash', icon: Trash2, group: 'Lưu trữ' },
    { name: 'Ủy quyền duyệt', path: '/office/delegations', icon: Users, group: 'Quản lý' },
    { name: 'Báo cáo công việc', path: '/office/reports/tasks', icon: ChartNoAxesCombined, group: 'Quản lý' },
    { name: 'Nhập văn bản cũ', path: '/office/import', icon: Upload, show: hasPermission(user, OFFICE_ADMIN) || hasPermission(user, OFFICE_CLERK), group: 'Quản lý' },
    { name: 'Cấu hình Office', path: '/office/settings', icon: Settings2, show: hasPermission(user, OFFICE_ADMIN), group: 'Quản lý' },
  ].filter((item) => item.show !== false) : [];

  // Giống Base: mỗi ứng dụng chỉ hiện menu của chính nó; chuyển ứng dụng qua trang Home.
  const allSections = [
    { area: APP_HR, label: 'Nhân sự', items: hrItems },
    { area: APP_BOOKING, label: 'Booking', items: bookingItems },
    { area: APP_OFFICE, label: 'Office', items: officeItems },
    { area: 'ADMIN', label: 'Quản trị hệ thống', items: adminItems },
  ].filter((section) => section.items.length > 0);
  const areaSections = allSections.filter((section) => section.area === area);
  const personalSection = {
    area: null,
    label: 'Cá nhân',
    items: [
      { name: 'Thông báo', path: '/notifications', icon: Bell },
      { name: 'Hồ sơ cá nhân', path: '/profile', icon: ContactRound },
    ],
  };
  const sections = areaSections.length > 0 ? areaSections : [personalSection];

  return { sections, adminItems, hrItems, bookingItems, officeItems };
}

export function buildMobileNavigation({ sections }) {
  const [first, ...rest] = sections;
  if (!first) return { primary: [], moreSections: [] };
  const overflow = first.items.slice(3);
  const moreSections = [
    ...(overflow.length > 0 ? [{ label: 'Thêm chức năng', items: overflow }] : []),
    ...rest,
  ];
  return {
    primary: [
      ...first.items.slice(0, 3),
      ...(moreSections.length > 0 ? [{ name: 'Thêm', action: 'more', icon: MoreHorizontal }] : []),
    ],
    moreSections,
  };
}

export function isNavigationItemActive(item, pathname) {
  if (!item?.path) return false;
  if (item.exact || item.path === '/') return pathname === item.path;
  if (item.path === '/manager/hr/attendance' &&
      pathname.startsWith('/manager/hr/attendance/night-rewards')) {
    return false;
  }
  return pathname === item.path || pathname.startsWith(`${item.path}/`);
}

export function getPageTitle(pathname, items) {
  const routeTitles = [
    ['/manager/hr/probation/templates/new', 'Thêm mẫu thử việc'],
    ['/manager/hr/probation/templates/', 'Mẫu thử việc'],
    ['/manager/hr/general-labor/new', 'Thêm lao động phổ thông'],
    ['/manager/hr/employees/new', 'Thêm hồ sơ nhân sự'],
    ['/manager/hr/employees/', 'Chi tiết nhân sự'],
    ['/manager/hr/rosters/', 'Danh sách tháng'],
    ['/manager/hr/telegram', 'Telegram nhân viên'],
    ['/manager/hr/payroll', 'Gửi phiếu lương'],
    ['/manager/hr/attendance/night-rewards', 'Thưởng ca đêm'],
    ['/manager/hr/attendance/sandbox', 'Thử nghiệm chấm công'],
    ['/manager/hr/attendance', 'Chấm công'],
    ['/admin/profile-approvals/', 'Chi tiết hồ sơ'],
    ['/admin/users/', 'Sửa tài khoản'],
    ['/profile', 'Hồ sơ cá nhân'],
    ['/notifications', 'Thông báo'],
    ['/rooms/create', 'Đặt phòng họp'],
    ['/cars/create', 'Đặt xe công tác'],
    ['/admin/approvals/', 'Chi tiết yêu cầu'],
    ['/office/documents/new', 'Soạn văn bản'],
    ['/office/documents/', 'Chi tiết văn bản'],
  ];
  const specialTitle = routeTitles.find(([prefix]) => pathname.startsWith(prefix));
  if (specialTitle) return specialTitle[1];

  return [...items]
    .filter((item) => isNavigationItemActive(item, pathname))
    .sort((left, right) => right.path.length - left.path.length)[0]?.name || 'CFC Base';
}

export function shouldHideMobileBottomNavigation(pathname) {
  return [
    '/manager/hr/employees/new',
    '/manager/hr/employees/',
    '/manager/hr/probation/templates/',
    '/manager/hr/general-labor/new',
    '/admin/profile-approvals/',
    '/rooms/create',
    '/cars/create',
    '/office/documents/',
  ].some((prefix) => pathname.startsWith(prefix));
}
