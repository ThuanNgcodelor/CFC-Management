export const KIND_OPTIONS = [
  { value: 'INCOMING', label: 'Văn bản đến' },
  { value: 'OUTGOING', label: 'Văn bản đi' },
  { value: 'INTERNAL', label: 'Văn bản nội bộ' },
  { value: 'ANNOUNCEMENT', label: 'Thông báo' },
];

export const STATUS_OPTIONS = [
  { value: 'DRAFT', label: 'Bản nháp', tone: 'bg-slate-100 text-slate-700' },
  { value: 'PENDING_APPROVAL', label: 'Chờ duyệt', tone: 'bg-amber-50 text-amber-700' },
  { value: 'REJECTED', label: 'Bị từ chối', tone: 'bg-red-50 text-red-700' },
  { value: 'ISSUED', label: 'Đã ban hành', tone: 'bg-emerald-50 text-emerald-700' },
  { value: 'REVOKED', label: 'Đã thu hồi', tone: 'bg-slate-200 text-slate-600' },
];

export const EVENT_LABELS = {
  CREATED: 'tạo bản nháp',
  UPDATED: 'cập nhật nội dung',
  SUBMITTED: 'gửi duyệt',
  WITHDRAWN: 'rút lại bản gửi duyệt',
  APPROVED: 'duyệt và ban hành',
  REJECTED: 'từ chối',
  REVOKED: 'thu hồi văn bản',
  PARTICIPANTS_ADDED: 'gắn thêm người',
  FILES_ADDED: 'thêm tệp đính kèm',
  FILE_REMOVED: 'gỡ tệp đính kèm',
  FILE_DOWNLOADED: 'tải tệp',
  TASK_CREATED: 'giao công việc',
  TASK_DONE: 'hoàn thành công việc',
  TASK_REOPENED: 'mở lại công việc',
};

export const ROLE_LABELS = {
  DRAFTER: 'Người soạn',
  APPROVER: 'Người duyệt',
  RECIPIENT: 'Người nhận',
  FOLLOWER: 'Người theo dõi',
  ASSIGNEE: 'Người được giao việc',
};

export const TASK_PRIORITY_OPTIONS = [
  { value: 'LOW', label: 'Thấp' },
  { value: 'MEDIUM', label: 'Trung bình' },
  { value: 'HIGH', label: 'Cao' },
];

export function taskPriorityLabel(value) {
  return TASK_PRIORITY_OPTIONS.find((option) => option.value === value)?.label || value;
}

export const TASK_STATUS_LABELS = {
  UNASSIGNED: 'Chưa giao việc',
  NOT_STARTED: 'Chưa bắt đầu',
  IN_PROGRESS: 'Đang thực hiện',
  DONE: 'Hoàn thành',
};

export const ACCEPTED_FILES = '.pdf,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.png,.jpg,.jpeg';

export const inputClass = 'h-11 w-full rounded-lg border border-[var(--cfc-border)] bg-white px-3 text-sm text-[var(--cfc-ink)] outline-none focus:border-[var(--cfc-emerald)] focus:ring-2 focus:ring-emerald-100 disabled:bg-slate-50';
export const areaClass = 'w-full rounded-lg border border-[var(--cfc-border)] bg-white px-3 py-2 text-sm leading-6 text-[var(--cfc-ink)] outline-none focus:border-[var(--cfc-emerald)] focus:ring-2 focus:ring-emerald-100';

export function kindLabel(kind) {
  return KIND_OPTIONS.find((option) => option.value === kind)?.label || kind;
}

export function officeStatus(status) {
  return STATUS_OPTIONS.find((option) => option.value === status) || { label: status, tone: 'bg-slate-100' };
}

export function officeError(error, fallback = 'Không thực hiện được thao tác.') {
  return error?.response?.data?.message || fallback;
}

export function formatDate(value) {
  return value ? value.slice(0, 10).split('-').reverse().join('/') : '—';
}

export function formatDateTime(value) {
  return value ? `${value.slice(11, 16)} ${formatDate(value)}` : '—';
}

// Ngày hiện tại theo giờ Việt Nam, dạng yyyy-MM-dd.
export function todayVn() {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date());
}

export function isExpired(document) {
  return document.status === 'ISSUED' && Boolean(document.expiryDate) && document.expiryDate < todayVn();
}

export function formatSize(bytes) {
  return bytes >= 1048576 ? `${(bytes / 1048576).toFixed(1)} MB` : `${Math.max(1, Math.round(bytes / 1024))} KB`;
}

// Xếp kho theo cây và trả kèm độ sâu. Kho có cha nằm ngoài danh sách được xem là gốc.
export function storageTree(storages = []) {
  const ids = new Set(storages.map((storage) => storage.id));
  const walk = (parentId, depth) => storages
    .filter((storage) => (ids.has(storage.parentId) ? storage.parentId : null) === parentId)
    .flatMap((storage) => [{ ...storage, depth }, ...walk(storage.id, depth + 1)]);
  return walk(null, 0);
}

export function storageOptionLabel(storage) {
  return `${'— '.repeat(storage.depth)}${storage.name}${storage.active ? '' : ' (ngưng)'}`;
}

// "Cây thư mục": chỉ CONTENT_GROUP có cây (parentId); SENDER_GROUP/DOCUMENT_TYPE phẳng.
export function catalogTree(catalogs = [], category) {
  const items = catalogs.filter((item) => item.category === category);
  const ids = new Set(items.map((item) => item.id));
  const walk = (parentId, depth) => items
    .filter((item) => (ids.has(item.parentId) ? item.parentId : null) === parentId)
    .flatMap((item) => [{ ...item, depth }, ...walk(item.id, depth + 1)]);
  return walk(null, 0);
}

export function catalogOptionLabel(catalog) {
  const restricted = catalog.restricted ? ' (hạn chế)' : '';
  return `${'— '.repeat(catalog.depth || 0)}${catalog.name}${catalog.active ? '' : ' (ngưng)'}${restricted}`;
}
