import React, { useEffect, useState } from 'react';
import { History } from 'lucide-react';
import { userApi } from '../../api/userApi';
import { formatViDateTime } from '../../utils/dateTime';
import { permissionLabel, roleLabel } from '../../utils/appAccess';
import { HrEmpty, HrError, HrLoading, HrPagination } from '../hr/HrUi';

const ACTION_LABELS = {
  GRANT: { label: 'Cấp quyền', tone: 'border-emerald-200 bg-emerald-50 text-emerald-700' },
  REVOKE: { label: 'Thu hồi quyền', tone: 'border-red-200 bg-red-50 text-red-700' },
  ROLE_CHANGE: { label: 'Đổi vai trò', tone: 'border-indigo-200 bg-indigo-50 text-indigo-700' },
  STATUS_CHANGE: { label: 'Đổi trạng thái', tone: 'border-amber-200 bg-amber-50 text-amber-700' },
  ACCOUNT_CREATED: { label: 'Tạo tài khoản', tone: 'border-sky-200 bg-sky-50 text-sky-700' },
};

const STATUS_LABELS = {
  ACTIVE: 'Đang hoạt động',
  INACTIVE: 'Đã khóa',
  PENDING_APPROVAL: 'Chờ phê duyệt',
  REJECTED: 'Đã từ chối',
};

function describe(event) {
  if (event.action === 'GRANT' || event.action === 'REVOKE') return permissionLabel(event.detail);
  if (event.action === 'ROLE_CHANGE' || event.action === 'STATUS_CHANGE') {
    const labels = event.action === 'ROLE_CHANGE' ? roleLabel : (value) => STATUS_LABELS[value] || value;
    const [from, to] = String(event.detail || '').split(' -> ');
    return `${labels(from)} → ${labels(to)}`;
  }
  if (event.action === 'ACCOUNT_CREATED') return roleLabel(String(event.detail || '').replace('role=', ''));
  return event.detail || '';
}

export default function AdminPermissionAudit() {
  const [page, setPage] = useState(0);
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const [reloadKey, setReloadKey] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    setError('');
    userApi.getPermissionAudit({ page, size: 20 }, { signal: controller.signal })
      .then((data) => setResult(data))
      .catch((requestError) => {
        if (!controller.signal.aborted) {
          setError(requestError.response?.data?.message || 'Không tải được nhật ký phân quyền.');
        }
      });
    return () => controller.abort();
  }, [page, reloadKey]);

  if (error) return <HrError message={error} onRetry={() => setReloadKey((key) => key + 1)} />;
  if (!result) return <HrLoading label="Đang tải nhật ký phân quyền..." />;
  if (result.content.length === 0) {
    return <HrEmpty title="Chưa có thay đổi quyền nào" description="Mỗi lần cấp, thu hồi quyền hoặc đổi vai trò sẽ được ghi lại tại đây." />;
  }

  return (
    <div className="space-y-4">
      <div className="flex items-center gap-2 rounded-xl border border-emerald-100 bg-emerald-50 p-4 text-sm text-emerald-900">
        <History className="h-4 w-4 shrink-0" />
        Nhật ký chỉ ghi thêm, không sửa hoặc xóa được.
      </div>
      <div className="overflow-hidden rounded-xl border border-gray-200 bg-white shadow-sm">
        <div className="overflow-x-auto">
          <table className="w-full min-w-[760px] divide-y divide-gray-200">
            <thead className="bg-gray-50 text-left text-xs font-semibold uppercase tracking-wide text-gray-500">
              <tr>
                <th className="px-5 py-3">Thời gian</th>
                <th className="px-5 py-3">Người thực hiện</th>
                <th className="px-5 py-3">Tài khoản</th>
                <th className="px-5 py-3">Thao tác</th>
                <th className="px-5 py-3">Nội dung</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100 text-sm">
              {result.content.map((event) => {
                const action = ACTION_LABELS[event.action] || { label: event.action, tone: 'border-gray-200 bg-gray-50 text-gray-600' };
                return (
                  <tr key={event.id}>
                    <td className="px-5 py-3 text-gray-500">{formatViDateTime(event.createdAt)}</td>
                    <td className="px-5 py-3 text-gray-800">{event.actorName || event.actorId}</td>
                    <td className="px-5 py-3">
                      <div className="text-gray-900">{event.targetName || event.targetId}</div>
                      {event.targetEmail && <div className="text-xs text-gray-500">{event.targetEmail}</div>}
                    </td>
                    <td className="px-5 py-3">
                      <span className={`inline-flex rounded-full border px-2.5 py-0.5 text-xs font-medium ${action.tone}`}>{action.label}</span>
                    </td>
                    <td className="px-5 py-3 text-gray-700">{describe(event)}</td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>
      <HrPagination
        page={result.number ?? page}
        totalPages={result.totalPages}
        totalElements={result.totalElements}
        loading={false}
        onPageChange={setPage}
      />
    </div>
  );
}
