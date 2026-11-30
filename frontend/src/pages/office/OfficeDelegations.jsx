import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { authApi } from '../../api/authApi';
import { officeApi } from '../../api/officeApi';
import SEOHead from '../../components/SEOHead';
import { BookingPageHeader } from '../../components/booking/BookingPageHeader';
import { HrEmpty, HrError, HrLoading, HrPagination } from '../../components/hr/HrUi';
import { Field, OfficeScreen, Panel } from '../../components/office/OfficeUi';
import PeoplePicker from '../../components/office/PeoplePicker';
import { Button } from '../../components/ui/Button';
import { OFFICE_ADMIN, hasPermission } from '../../utils/appAccess';
import { formatDate, inputClass, officeError, todayVn } from '../../utils/office';

const PAGE_SIZE = 20;
const KEY = ['office', 'delegations'];

export default function OfficeDelegations() {
  return <OfficeScreen><DelegationsScreen /></OfficeScreen>;
}

function DelegationsScreen() {
  const client = useQueryClient();
  const [page, setPage] = useState(0);
  const list = useQuery({ queryKey: [...KEY, page], queryFn: ({ signal }) => officeApi.delegations({ page, size: PAGE_SIZE }, { signal }) });
  const revoke = useMutation({
    mutationFn: officeApi.revokeDelegation,
    onSuccess: () => toast.success('Đã thu hồi ủy quyền'),
    onError: (error) => toast.error(officeError(error)),
    onSettled: () => client.invalidateQueries({ queryKey: KEY }),
  });
  const state = (row) => {
    if (row.revokedAt) return 'Đã thu hồi';
    if (row.endDate < todayVn()) return 'Đã hết hạn';
    return row.startDate > todayVn() ? 'Chưa bắt đầu' : 'Đang hiệu lực';
  };
  return (
    <div className="space-y-5">
      <SEOHead title="CFC Office | Ủy quyền duyệt" />
      <BookingPageHeader eyebrow="Công văn" title="Ủy quyền duyệt" description="Người được ủy quyền duyệt thay trong khoảng ngày đã chọn. Người ủy quyền vẫn duyệt được; lịch sử ghi rõ ai duyệt thay ai." />
      <DelegationForm />
      <Panel title="Danh sách ủy quyền">
        {list.isLoading && <HrLoading />}
        {list.isError && <HrError message={officeError(list.error, 'Không tải được danh sách.')} onRetry={() => list.refetch()} />}
        {list.isSuccess && list.data.content.length === 0 && <HrEmpty title="Chưa có ủy quyền" />}
        <ul className="divide-y divide-[var(--cfc-border)]">
          {(list.data?.content || []).map((row) => (
            <li key={row.id} className="flex flex-col gap-2 py-3 text-sm sm:flex-row sm:items-center sm:justify-between">
              <div>
                <p><b>{row.delegator?.fullName}</b> ủy quyền cho <b>{row.delegate?.fullName}</b></p>
                <p className="text-xs text-[var(--cfc-muted)]">{formatDate(row.startDate)} – {formatDate(row.endDate)} · {state(row)}{row.reason && ` · ${row.reason}`}</p>
              </div>
              {row.canRevoke && <Button size="sm" variant="secondary" disabled={revoke.isPending} onClick={() => revoke.mutate(row.id)}>Thu hồi</Button>}
            </li>
          ))}
        </ul>
        {list.data?.totalPages > 1 && <HrPagination page={page} totalPages={list.data.totalPages} totalElements={list.data.totalElements} loading={list.isFetching} onPageChange={setPage} />}
      </Panel>
    </div>
  );
}

function DelegationForm() {
  const client = useQueryClient();
  const isAdmin = hasPermission(authApi.getUser(), OFFICE_ADMIN);
  const initial = { delegator: [], delegate: [], startDate: todayVn(), endDate: todayVn(), reason: '' };
  const [form, setForm] = useState(initial);
  const set = (field) => (value) => setForm((current) => ({ ...current, [field]: value }));
  const create = useMutation({
    mutationFn: () => officeApi.createDelegation({
      delegatorUserId: form.delegator[0]?.id || null,
      delegateUserId: form.delegate[0].id,
      startDate: form.startDate,
      endDate: form.endDate,
      reason: form.reason,
    }),
    onSuccess: async () => {
      setForm(initial);
      toast.success('Đã tạo ủy quyền');
      await client.invalidateQueries({ queryKey: KEY });
    },
    onError: (error) => toast.error(officeError(error)),
  });
  return (
    <Panel title="Tạo ủy quyền">
      <form className="grid gap-4 sm:grid-cols-2" onSubmit={(event) => { event.preventDefault(); create.mutate(); }}>
        {isAdmin && <div className="space-y-1.5"><p className="text-sm font-medium">Người ủy quyền</p><PeoplePicker single label="Người ủy quyền" placeholder="Để trống = chính tôi" value={form.delegator} onChange={set('delegator')} /></div>}
        <div className="space-y-1.5"><p className="text-sm font-medium">Người được ủy quyền *</p><PeoplePicker single label="Người được ủy quyền" value={form.delegate} onChange={set('delegate')} /></div>
        <Field label="Từ ngày *"><input type="date" required className={inputClass} value={form.startDate} onChange={(event) => set('startDate')(event.target.value)} /></Field>
        <Field label="Đến hết ngày *"><input type="date" required min={form.startDate} className={inputClass} value={form.endDate} onChange={(event) => set('endDate')(event.target.value)} /></Field>
        <Field label="Lý do" className="sm:col-span-2"><input className={inputClass} maxLength={500} value={form.reason} onChange={(event) => set('reason')(event.target.value)} /></Field>
        <div className="sm:col-span-2"><Button type="submit" disabled={create.isPending || form.delegate.length === 0}>Ủy quyền</Button></div>
      </form>
    </Panel>
  );
}
