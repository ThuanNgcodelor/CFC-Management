// Trạng thái dùng chung cho phòng họp và xe (backend enum RoomStatus).
export const RESOURCE_STATUS_OPTIONS = [
  { value: 'ACTIVE', label: 'Đang hoạt động' },
  { value: 'MAINTENANCE', label: 'Bảo trì' },
  { value: 'INACTIVE', label: 'Ngưng sử dụng' },
];

export function resourceStatusLabel(status) {
  return RESOURCE_STATUS_OPTIONS.find((option) => option.value === status)?.label || status;
}
