import React, { useState } from 'react';
import { QueryClient, QueryClientProvider, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import toast from 'react-hot-toast';
import { userApi } from '../../api/userApi';
import SEOHead from '../../components/SEOHead';
import AppPermissionFields from '../../components/admin/AppPermissionFields';
import { HrError, HrLoading } from '../../components/hr/HrUi';
import { Avatar } from '../../components/ui/Avatar';
import { Button } from '../../components/ui/Button';
import { Surface } from '../../components/ui/Surface';
import { ACCOUNT_STATUS_LABELS } from '../../utils/accountStatus';
import { HR_ROLE_OPTIONS } from '../../utils/appAccess';

const MIN_PASSWORD = 6;
const inputClass = 'h-11 w-full rounded-lg border border-[var(--cfc-border)] bg-white px-3 text-sm outline-none focus:border-[var(--cfc-emerald)] focus:ring-2 focus:ring-emerald-100';
const errorText = (error, fallback) => error?.response?.data?.message || fallback;

export default function AdminUserEdit() {
  const { id } = useParams();
  const [client] = useState(() => new QueryClient({ defaultOptions: { queries: { refetchOnWindowFocus: false, retry: 1 } } }));
  return <QueryClientProvider client={client}><EditScreen key={id} id={id} /></QueryClientProvider>;
}

function EditScreen({ id }) {
  const navigate = useNavigate();
  const location = useLocation();
  const back = () => navigate(location.state?.from || '/admin/users');
  const account = useQuery({ queryKey: ['account', id], queryFn: ({ signal }) => userApi.getUser(id, { signal }) });
  const departments = useQuery({ queryKey: ['departments'], queryFn: () => userApi.getDepartments() });
  return (
    <div className="w-full space-y-5">
      <SEOHead title="CFC Base | Sửa tài khoản" />
      <button type="button" onClick={back} className="inline-flex items-center gap-1.5 text-sm font-semibold text-[var(--cfc-muted)] hover:text-[var(--cfc-ink)]">
        <ArrowLeft className="h-4 w-4" /> Danh sách tài khoản
      </button>
      {account.isLoading && <HrLoading label="Đang tải tài khoản..." />}
      {account.isError && <HrError message={errorText(account.error, 'Không tải được tài khoản.')} onRetry={() => account.refetch()} />}
      {account.isSuccess && (
        <>
          <header className="flex items-center gap-4">
            <Avatar name={account.data.fullName} size="lg" />
            <div className="min-w-0">
              <h1 className="truncate text-2xl font-bold tracking-tight">{account.data.fullName}</h1>
              <p className="truncate text-sm text-[var(--cfc-muted)]">{account.data.email}</p>
            </div>
          </header>
          <AccountForm account={account.data} departments={departments.data || []} onBack={back} />
          <PasswordForm id={id} />
        </>
      )}
    </div>
  );
}

function AccountForm({ account, departments, onBack }) {
  const client = useQueryClient();
  const [form, setForm] = useState(() => ({
    fullName: account.fullName || '',
    role: account.role || 'EMPLOYEE',
    status: account.status || 'ACTIVE',
    departmentId: account.departmentId || '',
    jobPosition: account.jobPosition || '',
    permissions: account.permissions || [],
  }));
  const set = (field) => (value) => setForm((current) => ({ ...current, [field]: value }));
  const onInput = (field) => (event) => set(field)(event.target.value);
  const save = useMutation({
    mutationFn: () => userApi.updateUser(account.id, {
      ...form,
      departmentId: form.departmentId || null,
      jobPosition: form.jobPosition.trim() || null,
    }),
    onSuccess: (saved) => {
      client.setQueryData(['account', account.id], saved);
      toast.success('Đã lưu tài khoản và phân quyền');
    },
    onError: (error) => toast.error(errorText(error, 'Không thể cập nhật tài khoản')),
  });
  return (
    <form className="space-y-5" onSubmit={(event) => { event.preventDefault(); save.mutate(); }}>
      <Surface className="p-5 sm:p-6">
        <h2 className="text-base font-bold">Thông tin tài khoản</h2>
        <div className="mt-4 grid gap-4 sm:grid-cols-2">
          <Field label="Họ và tên"><input required className={inputClass} value={form.fullName} onChange={onInput('fullName')} /></Field>
          <Field label="Chức vụ"><input className={inputClass} value={form.jobPosition} onChange={onInput('jobPosition')} placeholder="VD: Chuyên viên tổ chức" /></Field>
          <Field label="Phòng ban">
            <select className={inputClass} value={form.departmentId} onChange={onInput('departmentId')}>
              <option value="">Không chọn phòng ban</option>
              {departments.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
          </Field>
          <Field label="Trạng thái">
            <select className={inputClass} value={form.status} onChange={onInput('status')}>
              {Object.entries(ACCOUNT_STATUS_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
            </select>
          </Field>
          <Field label="Vai trò"><select className={inputClass} value={form.role} onChange={onInput('role')}>
            {HR_ROLE_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
          </select></Field>
        </div>
      </Surface>
      <Surface className="p-5 sm:p-6">
        <AppPermissionFields role={form.role} permissions={form.permissions} onChange={set('permissions')} />
        <p className="mt-4 text-xs leading-5 text-[var(--cfc-muted)]">Đổi quyền có hiệu lực ngay. Đổi vai trò hoặc trạng thái sẽ thu hồi các phiên đăng nhập cũ của tài khoản này.</p>
        <div className="mt-5 flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onBack}>Quay lại</Button>
          <Button type="submit" disabled={save.isPending}>{save.isPending ? 'Đang lưu...' : 'Lưu thay đổi'}</Button>
        </div>
      </Surface>
    </form>
  );
}

function PasswordForm({ id }) {
  const [password, setPassword] = useState('');
  const reset = useMutation({
    mutationFn: () => userApi.resetUserPassword(id, password),
    onSuccess: () => {
      setPassword('');
      toast.success('Đã đặt mật khẩu mới và thu hồi các phiên cũ');
    },
    onError: (error) => toast.error(errorText(error, 'Không thể đặt lại mật khẩu')),
  });
  return (
    <Surface as="form" className="p-5 sm:p-6" onSubmit={(event) => { event.preventDefault(); reset.mutate(); }}>
      <h2 className="text-base font-bold">Đặt lại mật khẩu</h2>
      <p className="mt-1 text-sm text-[var(--cfc-muted)]">Không xem được mật khẩu cũ. Người dùng sẽ phải đăng nhập lại khi phiên hiện tại hết hạn.</p>
      <div className="mt-4 flex flex-col gap-3 sm:flex-row sm:items-end">
        <Field label="Mật khẩu mới" className="sm:w-80"><input type="password" required minLength={MIN_PASSWORD} maxLength={100} autoComplete="new-password" className={inputClass} value={password} onChange={(event) => setPassword(event.target.value)} placeholder={`Tối thiểu ${MIN_PASSWORD} ký tự`} /></Field>
        <Button type="submit" variant="secondary" disabled={reset.isPending || password.length < MIN_PASSWORD}>Đặt mật khẩu mới</Button>
      </div>
    </Surface>
  );
}

function Field({ label, className = '', children }) {
  return <label className={`block space-y-1.5 ${className}`}><span className="text-sm font-medium">{label}</span>{children}</label>;
}
