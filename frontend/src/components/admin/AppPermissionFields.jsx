import React from 'react';
import { BOOKING_PERMISSIONS, BOOKING_USER, OFFICE_PERMISSIONS, OFFICE_USER } from '../../utils/appAccess';

// Khối "Quyền ứng dụng" dùng chung cho form tạo và sửa tài khoản.
export default function AppPermissionFields({ role, permissions, onChange }) {
  const isAdmin = role === 'ADMIN';
  const selected = new Set(permissions || []);

  const toggle = (code, baseCode) => {
    const next = new Set(selected);
    if (next.has(code)) {
      next.delete(code);
    } else {
      next.add(code);
      // Người quản trị phòng/xe cũng cần đặt lịch; văn thư cũng cần dùng Office.
      next.add(baseCode);
    }
    onChange([...next]);
  };

  return (
    <fieldset className="space-y-3 rounded-lg border border-gray-200 p-4">
      <legend className="px-1 text-sm font-semibold text-gray-800">Quyền ứng dụng</legend>
      {isAdmin && (
        <p className="rounded-md bg-indigo-50 px-3 py-2 text-xs text-indigo-700">
          Quản trị viên có toàn quyền mọi ứng dụng, không cần tick thêm.
        </p>
      )}

      <div>
        <p className="text-xs font-semibold uppercase tracking-wide text-gray-500">Nhân sự (HR)</p>
        <p className="mt-1 text-xs text-gray-500">Theo vai trò ở trên: Quản lý nhân sự hoặc Nhân viên nhân sự.</p>
      </div>

      <PermissionGroup title="Booking" options={BOOKING_PERMISSIONS} baseCode={BOOKING_USER} isAdmin={isAdmin} selected={selected} onToggle={toggle} />
      <PermissionGroup title="Office (công văn)" options={OFFICE_PERMISSIONS} baseCode={OFFICE_USER} isAdmin={isAdmin} selected={selected} onToggle={toggle} />
    </fieldset>
  );
}

function PermissionGroup({ title, options, baseCode, isAdmin, selected, onToggle }) {
  return (
    <div>
      <p className="text-xs font-semibold uppercase tracking-wide text-gray-500">{title}</p>
      <div className="mt-2 grid gap-2 lg:grid-cols-3">
        {options.map((permission) => (
          <label key={permission.code} className={`flex items-start gap-3 rounded-lg border px-4 py-3 ${isAdmin ? 'border-gray-100 bg-gray-50' : selected.has(permission.code) ? 'cursor-pointer border-[var(--cfc-emerald)] bg-emerald-50/60' : 'cursor-pointer border-gray-200 hover:bg-gray-50'}`}>
            <input
              type="checkbox"
              className="mt-0.5 h-4 w-4 shrink-0"
              checked={isAdmin || selected.has(permission.code)}
              disabled={isAdmin}
              onChange={() => onToggle(permission.code, baseCode)}
            />
            <span>
              <span className="block text-sm font-medium text-gray-800">{permission.label}</span>
              <span className="block text-xs text-gray-500">{permission.description}</span>
            </span>
          </label>
        ))}
      </div>
    </div>
  );
}
