// Module Sổ sức khỏe cũ đang bị ẩn ở giao diện (2026-12-04). Bật lại bằng VITE_HEALTH_ENABLED=true khi build.
export function resolveHealthFeatureEnabled(value = 'false') {
  return value === 'true';
}

export const healthFeatureEnabled = resolveHealthFeatureEnabled(import.meta.env?.VITE_HEALTH_ENABLED);
