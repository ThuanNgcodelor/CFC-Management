import React, { useEffect, useState } from 'react';
import toast from 'react-hot-toast';
import { Users } from 'lucide-react';
import { userApi } from '../api/userApi';
import { Button } from '../components/ui/Button';
import SEOHead from '../components/SEOHead';
import AdminPendingRegistrations from '../components/admin/AdminPendingRegistrations';
import AdminUserDirectory from '../components/admin/AdminUserDirectory';
import AdminPermissionAudit from '../components/admin/AdminPermissionAudit';
import AppPermissionFields from '../components/admin/AppPermissionFields';
import { BOOKING_USER, HR_ROLE_OPTIONS } from '../utils/appAccess';
import { useSearchParams } from 'react-router-dom';
import { PageHeader } from '../components/ui/PageHeader';

const initialForm = {
  email: '',
  fullName: '',
  password: '',
  // Mặc định tài khoản mới chỉ dùng Booking; Admin chọn thêm HR/quyền quản trị nếu cần.
  role: 'EMPLOYEE',
  departmentId: '',
  jobPosition: '',
  permissions: [BOOKING_USER],
};

export default function AdminUsers() {
  const [searchParams, setSearchParams] = useSearchParams();
  const [activeTab, setActiveTab] = useState(searchParams.get('tab') || 'all');
  const [pendingCount, setPendingCount] = useState(0);
  const [form, setForm] = useState(initialForm);
  const [departments, setDepartments] = useState([]);
  const [loading, setLoading] = useState(false);
  const [departmentLoading, setDepartmentLoading] = useState(true);

  useEffect(() => {
    const loadDepartments = async () => {
      try {
        const data = await userApi.getDepartments();
        setDepartments(Array.isArray(data) ? data : []);
      } catch (error) {
        toast.error(error.response?.data?.message || 'Không thể tải danh sách phòng ban');
      } finally {
        setDepartmentLoading(false);
      }
    };

    loadDepartments();
  }, []);

  useEffect(() => {
    userApi.getPendingRegistrationCount().then(setPendingCount).catch(() => { });
  }, []);

  useEffect(() => {
    const tab = searchParams.get('tab');
    setActiveTab(['pending', 'create', 'audit'].includes(tab) ? tab : 'all');
  }, [searchParams]);

  const selectTab = (tab) => {
    setActiveTab(tab);
    setSearchParams(tab === 'all' ? {} : { tab });
  };

  const updateField = (field, value) => {
    setForm((prev) => ({ ...prev, [field]: value }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();

    if (form.password.length < 6) {
      toast.error('Mật khẩu phải có ít nhất 6 ký tự');
      return;
    }
    if (form.role === 'EMPLOYEE' && form.permissions.length === 0) {
      toast.error('Hãy chọn vai trò HR hoặc ít nhất một quyền ứng dụng');
      return;
    }

    const payload = {
      email: form.email.trim(),
      fullName: form.fullName.trim(),
      password: form.password,
      role: form.role,
      departmentId: form.departmentId || null,
      jobPosition: form.jobPosition.trim() || null,
      permissions: form.permissions,
    };

    setLoading(true);
    try {
      await userApi.createUser(payload);
      toast.success('Đã tạo tài khoản mới');
      setForm(initialForm);
    } catch (error) {
      toast.error(error.response?.data?.message || 'Không thể tạo tài khoản');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="w-full">
      <SEOHead title="CFC Base | Quản lý tài khoản" />

      <PageHeader
        eyebrow="Quản trị hệ thống"
        title="Quản lý tài khoản"
        description="Tạo tài khoản, cấp quyền từng ứng dụng (HR, Booking, Office), khóa/mở và đặt lại mật khẩu. Tài khoản chỉ đăng nhập được khi có ít nhất một quyền."
        className="mb-6"
      />

      <div className="mb-5 flex w-full flex-wrap rounded-lg border border-gray-200 bg-white p-1 shadow-sm sm:w-fit">
        <button type="button" onClick={() => selectTab('all')} className={`flex items-center gap-2 rounded-md px-4 py-2 text-sm font-medium ${activeTab === 'all' ? 'bg-[var(--cfc-emerald)] text-white' : 'text-gray-600 hover:bg-gray-50'}`}><Users className="h-4 w-4" />Tất cả tài khoản</button>
        <button type="button" onClick={() => selectTab('pending')} className={`rounded-md px-4 py-2 text-sm font-medium ${activeTab === 'pending' ? 'bg-amber-500 text-white' : 'text-gray-600 hover:bg-gray-50'}`}>Chờ phê duyệt{pendingCount > 0 ? ` (${pendingCount})` : ''}</button>
        <button type="button" onClick={() => selectTab('create')} className={`rounded-md px-4 py-2 text-sm font-medium ${activeTab === 'create' ? 'bg-[var(--cfc-emerald)] text-white' : 'text-gray-600 hover:bg-gray-50'}`}>Tạo tài khoản</button>
        <button type="button" onClick={() => selectTab('audit')} className={`rounded-md px-4 py-2 text-sm font-medium ${activeTab === 'audit' ? 'bg-[var(--cfc-emerald)] text-white' : 'text-gray-600 hover:bg-gray-50'}`}>Nhật ký phân quyền</button>
      </div>

      {activeTab === 'all' ? (
        <AdminUserDirectory />
      ) : activeTab === 'pending' ? (
        <AdminPendingRegistrations onCountChange={setPendingCount} />
      ) : activeTab === 'audit' ? (
        <AdminPermissionAudit />
      ) : (
        <div className="rounded-xl border border-gray-200 bg-white p-6 shadow-sm">
          <form onSubmit={handleSubmit} className="space-y-5">
            <div className="grid gap-5 sm:grid-cols-2">
              <div className="flex flex-col gap-1.5">
                <label className="text-sm font-medium text-gray-700">Email</label>
                <input
                  type="email"
                  value={form.email}
                  onChange={(event) => updateField('email', event.target.value)}
                  required
                  className="h-11 rounded-lg border border-gray-300 bg-white px-3 text-sm focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-100"
                  placeholder="staff@company.com"
                />
              </div>

              <div className="flex flex-col gap-1.5">
                <label className="text-sm font-medium text-gray-700">Họ và tên</label>
                <input
                  value={form.fullName}
                  onChange={(event) => updateField('fullName', event.target.value)}
                  required
                  className="h-11 rounded-lg border border-gray-300 bg-white px-3 text-sm focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-100"
                  placeholder="Nguyễn Văn A"
                />
              </div>

              <div className="flex flex-col gap-1.5">
                <label className="text-sm font-medium text-gray-700">Mật khẩu ban đầu</label>
                <input
                  type="password"
                  autoComplete="new-password"
                  value={form.password}
                  onChange={(event) => updateField('password', event.target.value)}
                  required
                  minLength={6}
                  className="h-11 rounded-lg border border-gray-300 bg-white px-3 text-sm focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-100"
                  placeholder="123456"
                />
              </div>

              <div className="flex flex-col gap-1.5">
                <label className="text-sm font-medium text-gray-700">Vai trò</label>
                <select
                  value={form.role}
                  onChange={(event) => updateField('role', event.target.value)}
                  className="h-11 rounded-lg border border-gray-300 bg-white px-3 text-sm focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-100"
                >
                  {HR_ROLE_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
                </select>
              </div>

              <div className="flex flex-col gap-1.5 sm:col-span-2">
                <label className="text-sm font-medium text-gray-700">Chức vụ</label>
                <input
                  value={form.jobPosition}
                  onChange={(event) => updateField('jobPosition', event.target.value)}
                  className="h-11 rounded-lg border border-gray-300 bg-white px-3 text-sm focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-100"
                  placeholder="Ví dụ: Chuyên viên tổ chức"
                />
              </div>

              <div className="flex flex-col gap-1.5 sm:col-span-2">
                <label className="text-sm font-medium text-gray-700">Phòng ban</label>
                <select
                  value={form.departmentId}
                  onChange={(event) => updateField('departmentId', event.target.value)}
                  disabled={departmentLoading}
                  className="h-11 rounded-lg border border-gray-300 bg-white px-3 text-sm focus:border-emerald-500 focus:outline-none focus:ring-2 focus:ring-emerald-100 disabled:bg-gray-50"
                >
                  <option value="">Không chọn phòng ban</option>
                  {departments.map((department) => (
                    <option key={department.id} value={department.id}>
                      {department.name}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <AppPermissionFields
              role={form.role}
              permissions={form.permissions}
              onChange={(permissions) => updateField('permissions', permissions)}
            />

            <div className="rounded-md border border-amber-100 bg-amber-50 px-3 py-2 text-sm text-amber-700">
              Mật khẩu được mã hóa một chiều; sau khi tạo sẽ không thể xem lại, chỉ có thể đặt mật khẩu mới.
            </div>

            <div className="flex justify-end">
              <Button type="submit" disabled={loading}>
                {loading ? 'Đang tạo...' : 'Tạo tài khoản'}
              </Button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
