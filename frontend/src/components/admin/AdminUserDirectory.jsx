import React, { useCallback, useEffect, useState } from 'react';
import { Pencil, Search } from 'lucide-react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import toast from 'react-hot-toast';
import { userApi } from '../../api/userApi';
import { formatViDateTime } from '../../utils/dateTime';
import { HrPagination } from '../hr/HrUi';
import { Button } from '../ui/Button';
import { ACCOUNT_STATUS_LABELS } from '../../utils/accountStatus';
import { HR_ROLE_OPTIONS, permissionLabel, roleLabel } from '../../utils/appAccess';

const EMPTY_RESULT = { content: [], number: 0, totalPages: 0, totalElements: 0 };

const STATUS_CLASSES = {
  ACTIVE: 'border-emerald-200 bg-emerald-50 text-emerald-700',
  INACTIVE: 'border-gray-200 bg-gray-100 text-gray-600',
  PENDING_APPROVAL: 'border-amber-200 bg-amber-50 text-amber-700',
  REJECTED: 'border-red-200 bg-red-50 text-red-700',
};

export default function AdminUserDirectory() {
  const [result, setResult] = useState(EMPTY_RESULT);
  const navigate = useNavigate();
  // Bộ lọc nằm trên URL để quay lại từ trang sửa vẫn giữ nguyên danh sách.
  const [params, setParams] = useSearchParams();
  const query = params.get('query') || '';
  const role = params.get('role') || '';
  const status = params.get('status') || '';
  const page = Math.max(0, Number(params.get('page')) || 0);
  const [filters, setFilters] = useState({ query, role, status });
  const [loading, setLoading] = useState(true);

  const showPage = (next, values = { query, role, status }) => setParams(
    Object.fromEntries(Object.entries({ ...values, page: next ? String(next) : '' }).filter(([, value]) => value)),
  );

  const loadUsers = useCallback(async () => {
    setLoading(true);
    try {
      const data = await userApi.getUsers({ page, size: 20, query, role, status });
      setResult(data || EMPTY_RESULT);
    } catch (error) {
      toast.error(error.response?.data?.message || 'Không thể tải danh sách tài khoản');
    } finally {
      setLoading(false);
    }
  }, [page, query, role, status]);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  const submitFilters = (event) => {
    event.preventDefault();
    showPage(0, { ...filters, query: filters.query.trim() });
  };

  return (
    <div className="space-y-4">
      <form onSubmit={submitFilters} className="grid gap-3 rounded-xl border border-gray-200 bg-white p-4 shadow-sm md:grid-cols-[minmax(260px,1fr)_220px_220px_auto]">
        <label className="relative">
          <span className="sr-only">Tìm tài khoản</span>
          <Search className="absolute left-3 top-3 h-4 w-4 text-gray-400" />
          <input
            value={filters.query}
            onChange={(event) => setFilters((current) => ({ ...current, query: event.target.value }))}
            className="min-h-10 w-full rounded-lg border border-gray-300 py-2 pl-9 pr-3 text-sm focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-100"
            placeholder="Tìm theo tên hoặc email"
          />
        </label>
        <select value={filters.role} onChange={(event) => setFilters((current) => ({ ...current, role: event.target.value }))} className="min-h-10 rounded-lg border border-gray-300 px-3 text-sm">
          <option value="">Tất cả vai trò</option>
          {HR_ROLE_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
        </select>
        <select value={filters.status} onChange={(event) => setFilters((current) => ({ ...current, status: event.target.value }))} className="min-h-10 rounded-lg border border-gray-300 px-3 text-sm">
          <option value="">Tất cả trạng thái</option>
          {Object.entries(ACCOUNT_STATUS_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
        </select>
        <Button type="submit" size="sm">Tìm kiếm</Button>
      </form>

      <div className="overflow-hidden rounded-xl border border-gray-200 bg-white shadow-sm">
        <div className="overflow-x-auto">
          <table className="min-w-[980px] w-full divide-y divide-gray-200">
            <thead className="bg-gray-50 text-left text-xs font-semibold uppercase tracking-wide text-gray-500">
              <tr>
                <th className="px-5 py-4">Tài khoản</th>
                <th className="px-5 py-4">Vai trò</th>
                <th className="px-5 py-4">Trạng thái</th>
                <th className="px-5 py-4">Phòng ban / Chức vụ</th>
                <th className="px-5 py-4">Ngày tạo</th>
                <th className="px-5 py-4 text-right">Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-100">
              {result.content.map((account) => (
                <tr key={account.id} className="hover:bg-gray-50/70">
                  <td className="px-5 py-4">
                    <div className="font-medium text-gray-900">{account.fullName}</div>
                    <div className="mt-0.5 text-sm text-gray-500">{account.email}</div>
                    <div className="mt-1 text-xs text-gray-400">{account.hasPassword ? 'Có mật khẩu' : 'Chưa có mật khẩu'}</div>
                  </td>
                  <td className="px-5 py-4 text-sm text-gray-700">
                    <div>{roleLabel(account.role) || 'Chưa gán'}</div>
                    <div className="mt-1 flex flex-wrap gap-1">
                      {(account.permissions || []).map((code) => (
                        <span key={code} className="rounded-full border border-emerald-200 bg-emerald-50 px-2 py-0.5 text-2xs font-medium text-emerald-800">
                          {permissionLabel(code)}
                        </span>
                      ))}
                    </div>
                  </td>
                  <td className="px-5 py-4">
                    <span className={`inline-flex rounded-full border px-2.5 py-1 text-xs font-medium ${STATUS_CLASSES[account.status] || STATUS_CLASSES.INACTIVE}`}>
                      {ACCOUNT_STATUS_LABELS[account.status] || account.status}
                    </span>
                  </td>
                  <td className="px-5 py-4 text-sm text-gray-600">
                    <div>{account.departmentName || 'Chưa chọn phòng ban'}</div>
                    <div className="mt-0.5 text-xs text-gray-400">{account.jobPosition || 'Chưa nhập chức vụ'}</div>
                  </td>
                  <td className="px-5 py-4 text-sm text-gray-500">{formatViDateTime(account.createdAt)}</td>
                  <td className="px-5 py-4">
                    <div className="flex justify-end">
                      <Button type="button" size="sm" variant="secondary" onClick={() => navigate(`/admin/users/${account.id}`, { state: { from: `/admin/users?${params}` } })}><Pencil className="h-4 w-4" />Sửa & phân quyền</Button>
                    </div>
                  </td>
                </tr>
              ))}
              {!loading && result.content.length === 0 && (
                <tr><td colSpan="6" className="px-5 py-14 text-center text-sm text-gray-500">Không tìm thấy tài khoản phù hợp.</td></tr>
              )}
              {loading && <tr><td colSpan="6" className="px-5 py-14 text-center text-sm text-gray-500">Đang tải danh sách tài khoản...</td></tr>}
            </tbody>
          </table>
        </div>
      </div>

      <HrPagination page={result.number || page} totalPages={result.totalPages} totalElements={result.totalElements} loading={loading} onPageChange={(next) => showPage(next)} />
    </div>
  );
}
