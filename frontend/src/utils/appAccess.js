// Quyền theo ứng dụng do backend trả về trong user.apps / user.permissions.
// Frontend chỉ dùng để ẩn/hiện; backend vẫn kiểm tra quyền ở mỗi request.
import { LOGIN_ROLES } from './hrPermissions';

export const APP_HR = 'HR';
export const APP_BOOKING = 'BOOKING';
export const APP_OFFICE = 'OFFICE';

export const BOOKING_USER = 'BOOKING_USER';
export const BOOKING_ROOM_ADMIN = 'BOOKING_ROOM_ADMIN';
export const BOOKING_CAR_ADMIN = 'BOOKING_CAR_ADMIN';

export const BOOKING_PERMISSIONS = [
  {
    code: BOOKING_USER,
    label: 'Đặt lịch',
    description: 'Đặt và hủy lịch phòng họp, xe của chính mình.',
  },
  {
    code: BOOKING_ROOM_ADMIN,
    label: 'Quản trị phòng họp',
    description: 'Duyệt lịch phòng họp, thêm/sửa phòng.',
  },
  {
    code: BOOKING_CAR_ADMIN,
    label: 'Quản trị xe',
    description: 'Duyệt lịch xe, thêm/sửa xe và loại xe.',
  },
];

export const OFFICE_USER = 'OFFICE_USER';
export const OFFICE_CLERK = 'OFFICE_CLERK';
export const OFFICE_ADMIN = 'OFFICE_ADMIN';

export const OFFICE_PERMISSIONS = [
  {
    code: OFFICE_USER,
    label: 'Dùng Office',
    description: 'Xem văn bản được cấp, thảo luận, nhận việc; có thể được chọn làm người duyệt.',
  },
  {
    code: OFFICE_CLERK,
    label: 'Văn thư',
    description: 'Soạn, gửi duyệt và gắn người trong các kho được giao quản lý.',
  },
  {
    code: OFFICE_ADMIN,
    label: 'Quản trị Office',
    description: 'Cấu hình kho, loại văn bản, người duyệt mặc định; xem mọi văn bản kể cả bảo mật.',
  },
];

export const HR_ROLE_OPTIONS = [
  { value: 'ADMIN', label: 'Quản trị viên (toàn quyền)' },
  { value: 'MANAGER', label: 'HR: Quản lý nhân sự' },
  { value: 'HR_STAFF', label: 'HR: Nhân viên nhân sự' },
  { value: 'EMPLOYEE', label: 'Không dùng HR' },
];

export function roleLabel(role) {
  return HR_ROLE_OPTIONS.find((option) => option.value === role)?.label || role || '';
}

export function permissionLabel(code) {
  return [...BOOKING_PERMISSIONS, ...OFFICE_PERMISSIONS].find((permission) => permission.code === code)?.label || code;
}

export function userApps(user) {
  if (!user) return [];
  if (Array.isArray(user.apps)) return user.apps;
  // Phiên đăng nhập cũ chưa có danh sách app: suy ra từ vai trò HR như trước.
  return LOGIN_ROLES.has(user.role) ? [APP_HR] : [];
}

export function hasApp(user, app) {
  return userApps(user).includes(app);
}

export function hasAnyApp(user) {
  return userApps(user).length > 0;
}

export function hasPermission(user, permission) {
  if (!user) return false;
  if (user.role === 'ADMIN') return true;
  return Array.isArray(user.permissions) && user.permissions.includes(permission);
}

export function canAdministerRooms(user) {
  return hasPermission(user, BOOKING_ROOM_ADMIN);
}

export function canAdministerCars(user) {
  return hasPermission(user, BOOKING_CAR_ADMIN);
}

export function isBookingAdmin(user) {
  return canAdministerRooms(user) || canAdministerCars(user);
}

// Khu vực ứng dụng theo đường dẫn: quyết định menu bên trái và nhãn thanh trên.
export function getAppArea(pathname) {
  if (pathname.startsWith('/manager/hr')) return APP_HR;
  if (/^\/(booking|rooms|cars|admin\/approvals)(\/|$)/.test(pathname)) return APP_BOOKING;
  if (/^\/office(\/|$)/.test(pathname)) return APP_OFFICE;
  if (/^\/admin(\/|$)/.test(pathname)) return 'ADMIN';
  return null;
}

// Trang dùng chung (thông báo, hồ sơ) giữ menu của ứng dụng vừa mở, không trộn menu mọi ứng dụng.
const LAST_AREA_KEY = 'cfc-last-app-area';

export function resolveAppArea(pathname) {
  return getAppArea(pathname) || window.sessionStorage.getItem(LAST_AREA_KEY);
}

export function rememberAppArea(pathname) {
  const area = getAppArea(pathname);
  if (area) window.sessionStorage.setItem(LAST_AREA_KEY, area);
}

export const AREA_TITLES = {
  [APP_HR]: 'CFC Nhân sự',
  [APP_BOOKING]: 'CFC Booking',
  [APP_OFFICE]: 'CFC Office',
  ADMIN: 'Quản trị hệ thống',
};
