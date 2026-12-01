import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { QueryClient, QueryClientProvider, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Home, MailCheck, RefreshCw, ShieldCheck, Upload } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import toast from 'react-hot-toast';
import SEOHead from '../../components/SEOHead';
import { Button } from '../../components/ui/Button';
import { Surface } from '../../components/ui/Surface';
import {
  HrEmpty,
  HrError,
  HrLoading,
  HrPageHeader,
  HrPageShell,
  HrPagination,
  HrStatusBadge,
} from '../../components/hr/HrUi';
import { hrHealthPortalApi } from '../../api/hrHealthPortalApi';
import { normalizePage } from '../../api/hrApiUtils';
import { useHrListState, useHrPageBounds } from '../../hooks/useHrListState';
import { apiErrorMessage, formatHrDateTime, nonEmpty } from '../../utils/hr';

const MAX_FILE_SIZE = 10 * 1024 * 1024;
const PREVIEW_PAGE_SIZE = 50;
const LIST_DEFAULTS = { page: 0, batchId: '', rowPage: 0 };
const EMPTY_ROWS = [];

const MATCH_STATUS = {
  MATCHED: { label: 'Đã khớp', badgeStatus: 'VALID' },
  EMPLOYEE_NOT_FOUND: { label: 'Không tìm thấy nhân viên', badgeStatus: 'INVALID' },
  NO_EMAIL: { label: 'Nhân viên chưa có email', badgeStatus: 'WARNING' },
  DUPLICATE_IN_FILE: { label: 'Trùng mã trong file', badgeStatus: 'WARNING' },
};

const EMAIL_STATUS = {
  SENT: { label: 'Đã gửi', badgeStatus: 'VALID' },
  FAILED: { label: 'Gửi thất bại', badgeStatus: 'FAILED' },
  PENDING: { label: 'Không gửi', badgeStatus: 'PENDING' },
  SKIPPED: { label: 'Đã bỏ qua', badgeStatus: 'PENDING' },
};

function PortalStatusBadge({ status, type = 'match' }) {
  const metadata = (type === 'email' ? EMAIL_STATUS : MATCH_STATUS)[status];
  return <HrStatusBadge status={metadata?.badgeStatus || status} label={metadata?.label || status} />;
}

function SummaryCard({ label, value, tone = 'gray' }) {
  const tones = {
    gray: 'bg-gray-50 text-gray-800',
    green: 'bg-emerald-50 text-emerald-800',
    amber: 'bg-amber-50 text-amber-800',
    red: 'bg-red-50 text-red-800',
    blue: 'bg-blue-50 text-blue-800',
  };
  return (
    <div className={`rounded-lg px-4 py-3 ${tones[tone]}`}>
      <p className="text-xs opacity-75">{label}</p>
      <p className="mt-1 text-xl font-semibold">{value ?? 0}</p>
    </div>
  );
}

function PreviewTable({ preview, page, onPageChange, selectedRows, onToggleRow }) {
  const rows = preview?.rows || EMPTY_ROWS;
  const totalPages = Math.ceil(rows.length / PREVIEW_PAGE_SIZE);
  const visibleRows = useMemo(
    () => rows.slice(page * PREVIEW_PAGE_SIZE, (page + 1) * PREVIEW_PAGE_SIZE),
    [page, rows],
  );
  return (
    <div className="space-y-3">
      <div className="overflow-x-auto rounded-xl border border-gray-200 bg-white">
        <table className="w-full min-w-[1420px] text-left text-sm">
          <thead className="bg-gray-50 text-xs uppercase text-gray-500">
            <tr>
              <th className="px-3 py-3">Gửi</th><th className="px-3 py-3">Dòng</th><th className="px-3 py-3">Mã nhân viên</th>
              <th className="px-3 py-3">Họ tên</th><th className="px-3 py-3">Phòng ban</th>
              <th className="px-3 py-3">Tên đăng nhập</th><th className="px-3 py-3">PIN tạm</th>
              <th className="px-3 py-3">Email nhận</th><th className="px-3 py-3">Địa chỉ Web</th>
              <th className="px-3 py-3">Kết quả</th><th className="px-3 py-3">Lần gửi trước</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-gray-100">
            {visibleRows.map((row) => (
              <tr key={`${row.rowNumber}-${row.employeeCode}`}>
                <td className="px-3 py-3">
                  {row.matchStatus === 'MATCHED' && (
                    <input
                      type="checkbox"
                      className="h-4 w-4"
                      checked={selectedRows.has(row.rowNumber)}
                      onChange={() => onToggleRow(row.rowNumber)}
                    />
                  )}
                </td>
                <td className="px-3 py-3 text-gray-500">{row.rowNumber}</td>
                <td className="px-3 py-3 font-semibold text-gray-900">{nonEmpty(row.employeeCode)}</td>
                <td className="px-3 py-3">{nonEmpty(row.fullName)}</td>
                <td className="px-3 py-3">{nonEmpty(row.department)}</td>
                <td className="px-3 py-3">{nonEmpty(row.username)}</td>
                <td className="px-3 py-3 font-semibold text-gray-900">{nonEmpty(row.pin)}</td>
                <td className="px-3 py-3">{nonEmpty(row.resolvedEmail)}</td>
                <td className="max-w-56 break-all px-3 py-3">{nonEmpty(row.webUrl)}</td>
                <td className="px-3 py-3"><PortalStatusBadge status={row.matchStatus} /></td>
                <td className="px-3 py-3 text-xs text-gray-500">
                  {row.previouslySentAt ? formatHrDateTime(row.previouslySentAt) : '—'}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <HrPagination page={page} totalPages={totalPages} totalElements={rows.length} onPageChange={onPageChange} />
    </div>
  );
}

function PreviewSection({
  file, previewQuery, previewPage, setPreviewPage, confirming, onConfirm,
  selectedRows, onToggleRow, onSelectAll, onSelectNone,
}) {
  if (!file) {
    return <HrEmpty title="Chưa chọn file Excel" description="Chọn file .xlsx để hệ thống đối chiếu mã nhân viên và email trước khi gửi." />;
  }
  if (previewQuery.isPending || previewQuery.isFetching) return <HrLoading label="Đang đọc và đối chiếu file Sổ sức khỏe..." />;
  if (previewQuery.isError) {
    return <HrError message={apiErrorMessage(previewQuery.error, 'Không thể đọc file Sổ sức khỏe.')} onRetry={previewQuery.refetch} />;
  }
  const preview = previewQuery.data;
  const alreadySentCount = preview.rows.filter((row) => row.matchStatus === 'MATCHED' && row.previouslySentAt).length;
  return (
    <div className="space-y-4">
      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-5">
        <SummaryCard label="Tổng số dòng" value={preview.totalRows} />
        <SummaryCard label="Có thể gửi" value={preview.matchedCount} tone="green" />
        <SummaryCard label="Không tìm thấy NV" value={preview.employeeNotFoundCount} tone="red" />
        <SummaryCard label="Chưa có email" value={preview.noEmailCount} tone="amber" />
        <SummaryCard label="Trùng trong file" value={preview.duplicateCount} tone="amber" />
      </div>
      {alreadySentCount > 0 && (
        <div className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          {alreadySentCount} người đã từng nhận email này ở lần gửi trước — mặc định bỏ chọn để tránh gửi trùng. Tick lại nếu bạn muốn gửi lại (ví dụ PIN đã đổi).
        </div>
      )}
      <div className="flex flex-wrap items-center gap-3 text-sm">
        <button type="button" className="font-medium text-[var(--cfc-emerald-dark)] underline" onClick={onSelectAll}>Chọn tất cả dòng khớp</button>
        <button type="button" className="font-medium text-gray-500 underline" onClick={onSelectNone}>Bỏ chọn tất cả</button>
      </div>
      <PreviewTable preview={preview} page={previewPage} onPageChange={setPreviewPage} selectedRows={selectedRows} onToggleRow={onToggleRow} />
      <div className="flex flex-col items-start justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4 sm:flex-row sm:items-center">
        <p className="text-sm text-emerald-900">
          Chỉ các dòng “Đã khớp” và đang được tick mới được gửi. File sẽ được kiểm tra lại khi xác nhận.
        </p>
        <Button type="button" disabled={confirming || selectedRows.size === 0} onClick={onConfirm}>
          <MailCheck className="h-4 w-4" />
          {confirming ? 'Đang gửi email...' : `Gửi email cho ${selectedRows.size} người`}
        </Button>
      </div>
    </div>
  );
}

function ConfirmResult({ result }) {
  if (!result?.batch) return null;
  const batch = result.batch;
  return (
    <Surface className="border-emerald-200 bg-emerald-50 p-5">
      <div className="flex items-start gap-3">
        <ShieldCheck className="mt-0.5 h-5 w-5 shrink-0 text-emerald-700" />
        <div>
          <h2 className="font-semibold text-emerald-900">Đã hoàn tất gửi tài khoản</h2>
          <p className="mt-1 text-sm text-emerald-800">
            {batch.fileName}: gửi thành công {batch.sentCount || 0}/{batch.matchedCount || 0} email,
            {' '}thất bại {batch.failedCount || 0}. Chi tiết đã được mở trong lịch sử bên dưới.
          </p>
        </div>
      </div>
    </Surface>
  );
}

function BatchTable({ page, selectedId, onSelect }) {
  return (
    <div className="overflow-x-auto rounded-xl border border-gray-200 bg-white">
      <table className="w-full min-w-[900px] text-left text-sm">
        <thead className="bg-gray-50 text-xs uppercase text-gray-500">
          <tr><th className="px-4 py-3">File</th><th className="px-4 py-3">Thời gian</th><th className="px-4 py-3">Kết quả</th><th className="px-4 py-3">Trạng thái</th><th className="px-4 py-3 text-right">Thao tác</th></tr>
        </thead>
        <tbody className="divide-y divide-gray-100">
          {page.content.map((batch) => (
            <tr key={batch.id} className={selectedId === batch.id ? 'bg-emerald-50/60' : ''}>
              <td className="px-4 py-3"><p className="font-semibold text-gray-900">{batch.fileName}</p><p className="mt-1 text-xs text-gray-500">Người gửi: {nonEmpty(batch.uploadedBy)}</p></td>
              <td className="px-4 py-3">{formatHrDateTime(batch.uploadedAt)}</td>
              <td className="px-4 py-3">{batch.totalRows || 0} dòng · {batch.sentCount || 0} đã gửi · {batch.failedCount || 0} lỗi</td>
              <td className="px-4 py-3"><HrStatusBadge status={batch.status} /></td>
              <td className="px-4 py-3 text-right"><Button type="button" size="sm" variant="secondary" onClick={() => onSelect(batch.id)}>{selectedId === batch.id ? 'Đang xem' : 'Xem chi tiết'}</Button></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function RowTable({ page }) {
  return (
    <div className="overflow-x-auto rounded-xl border border-gray-200 bg-white">
      <table className="w-full min-w-[1180px] text-left text-sm">
        <thead className="bg-gray-50 text-xs uppercase text-gray-500">
          <tr><th className="px-3 py-3">Dòng</th><th className="px-3 py-3">Nhân viên</th><th className="px-3 py-3">Phòng ban</th><th className="px-3 py-3">Tên đăng nhập</th><th className="px-3 py-3">Email</th><th className="px-3 py-3">Đối chiếu</th><th className="px-3 py-3">Gửi email</th><th className="px-3 py-3">Chi tiết</th></tr>
        </thead>
        <tbody className="divide-y divide-gray-100">
          {page.content.map((row) => (
            <tr key={row.id}>
              <td className="px-3 py-3 text-gray-500">{row.rowNumber}</td>
              <td className="px-3 py-3"><p className="font-semibold text-gray-900">{nonEmpty(row.employeeCode)}</p><p className="mt-1 text-xs text-gray-500">{nonEmpty(row.fullNameInFile)}</p></td>
              <td className="px-3 py-3">{nonEmpty(row.departmentInFile)}</td>
              <td className="px-3 py-3">{nonEmpty(row.username)}</td>
              <td className="px-3 py-3">{nonEmpty(row.resolvedEmail)}</td>
              <td className="px-3 py-3"><PortalStatusBadge status={row.matchStatus} /></td>
              <td className="px-3 py-3"><PortalStatusBadge status={row.emailStatus} type="email" /></td>
              <td className="max-w-64 px-3 py-3 text-xs text-gray-500">{row.emailError || (row.sentAt ? `Gửi lúc ${formatHrDateTime(row.sentAt)}` : '—')}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function HistorySection({ batchPage, batchesQuery, selectedId, onSelect, onBatchPage, rowsQuery, onRowPage }) {
  return (
    <Surface className="space-y-4 p-5">
      <div><h2 className="font-semibold text-gray-900">Lịch sử gửi tài khoản</h2><p className="mt-1 text-sm text-gray-500">Lịch sử không lưu và không hiển thị PIN tạm.</p></div>
      {batchesQuery.isPending ? <HrLoading label="Đang tải lịch sử gửi..." /> : batchesQuery.isError
        ? <HrError message={apiErrorMessage(batchesQuery.error, 'Không thể tải lịch sử gửi tài khoản.')} onRetry={batchesQuery.refetch} />
        : batchPage.content.length === 0 ? <HrEmpty title="Chưa có lịch sử gửi tài khoản" /> : <>
          <BatchTable page={batchPage} selectedId={selectedId} onSelect={onSelect} />
          <HrPagination page={batchPage.number} totalPages={batchPage.totalPages} totalElements={batchPage.totalElements} loading={batchesQuery.isFetching} onPageChange={onBatchPage} />
        </>}
      {selectedId && <div className="space-y-3 border-t border-gray-200 pt-4">
        <h3 className="text-sm font-semibold text-gray-900">Chi tiết từng dòng</h3>
        {rowsQuery.isPending ? <HrLoading label="Đang tải chi tiết lô gửi..." /> : rowsQuery.isError
          ? <HrError message={apiErrorMessage(rowsQuery.error, 'Không thể tải chi tiết lô gửi.')} onRetry={rowsQuery.refetch} />
          : normalizePage(rowsQuery.data).content.length === 0 ? <HrEmpty title="Lô gửi chưa có dữ liệu chi tiết" /> : <>
            <RowTable page={normalizePage(rowsQuery.data)} />
            <HrPagination page={normalizePage(rowsQuery.data).number} totalPages={normalizePage(rowsQuery.data).totalPages} totalElements={normalizePage(rowsQuery.data).totalElements} loading={rowsQuery.isFetching} onPageChange={onRowPage} />
          </>}
      </div>}
    </Surface>
  );
}

function HealthPortalWorkspace() {
  const navigate = useNavigate();
  const inputRef = useRef(null);
  const queryClient = useQueryClient();
  const [selection, setSelection] = useState(null);
  const [previewPage, setPreviewPage] = useState(0);
  const [selectedRows, setSelectedRows] = useState(() => new Set());
  const { values, setValues } = useHrListState(LIST_DEFAULTS);
  const setBatchPage = useCallback(
    (page) => setValues({ page, batchId: '', rowPage: 0 }, { resetPage: false }),
    [setValues],
  );
  const setRowPage = useCallback((rowPage) => setValues({ rowPage }, { resetPage: false }), [setValues]);
  const batchesQuery = useQuery({
    queryKey: ['hr-health-portal', 'batches', values.page],
    queryFn: ({ signal }) => hrHealthPortalApi.getBatches({ page: values.page, size: 20 }, { signal }),
  });
  const batchPage = normalizePage(batchesQuery.data);
  useHrPageBounds(batchPage, batchesQuery.isPending || batchesQuery.isFetching, values.page, setBatchPage);
  const rowsQuery = useQuery({
    queryKey: ['hr-health-portal', 'rows', values.batchId, values.rowPage],
    enabled: Boolean(values.batchId),
    queryFn: ({ signal }) => hrHealthPortalApi.getBatchRows(values.batchId, { page: values.rowPage, size: 50 }, { signal }),
  });
  const rowResult = normalizePage(rowsQuery.data);
  useHrPageBounds(rowResult, !values.batchId || rowsQuery.isPending || rowsQuery.isFetching, values.rowPage, setRowPage);
  const previewQuery = useQuery({
    queryKey: ['hr-health-portal', 'preview', selection?.key],
    enabled: Boolean(selection?.file),
    staleTime: Infinity,
    gcTime: 0,
    refetchOnWindowFocus: false,
    refetchOnReconnect: false,
    queryFn: ({ signal }) => hrHealthPortalApi.preview(selection.file, { signal }),
  });
  useEffect(() => {
    const preview = previewQuery.data;
    if (!preview) { setSelectedRows(new Set()); return; }
    setSelectedRows(new Set(
      preview.rows.filter((row) => row.matchStatus === 'MATCHED' && !row.previouslySentAt).map((row) => row.rowNumber),
    ));
  }, [previewQuery.data]);
  const toggleRow = useCallback((rowNumber) => {
    setSelectedRows((previous) => {
      const next = new Set(previous);
      if (next.has(rowNumber)) next.delete(rowNumber); else next.add(rowNumber);
      return next;
    });
  }, []);
  const selectAllMatched = useCallback(() => {
    const preview = previewQuery.data;
    if (!preview) return;
    setSelectedRows(new Set(preview.rows.filter((row) => row.matchStatus === 'MATCHED').map((row) => row.rowNumber)));
  }, [previewQuery.data]);
  const selectNone = useCallback(() => setSelectedRows(new Set()), []);
  const confirmMutation = useMutation({
    mutationFn: ({ file, rowNumbers }) => hrHealthPortalApi.confirm(file, rowNumbers),
    onSuccess: async (result) => {
      queryClient.removeQueries({ queryKey: ['hr-health-portal', 'preview'] });
      setSelection(null);
      setPreviewPage(0);
      setSelectedRows(new Set());
      if (inputRef.current) inputRef.current.value = '';
      const batchId = result?.batch?.id;
      if (batchId) setValues({ page: 0, batchId, rowPage: 0 }, { resetPage: false });
      await queryClient.invalidateQueries({ queryKey: ['hr-health-portal', 'batches'] });
      toast.success('Đã gửi email thông báo tài khoản Sổ sức khỏe.');
    },
    onError: (error) => toast.error(apiErrorMessage(error, 'Không thể gửi email thông báo tài khoản.')),
  });

  useEffect(() => {
    if (!values.batchId && batchPage.content[0]?.id) {
      setValues({ batchId: batchPage.content[0].id, rowPage: 0 }, { resetPage: false, replace: true });
    }
  }, [batchPage.content, setValues, values.batchId]);

  const chooseFile = (event) => {
    const file = event.target.files?.[0];
    queryClient.removeQueries({ queryKey: ['hr-health-portal', 'preview'] });
    confirmMutation.reset();
    setPreviewPage(0);
    if (!file) { setSelection(null); return; }
    if (!file.name.toLowerCase().endsWith('.xlsx')) {
      setSelection(null); event.target.value = ''; toast.error('Chỉ chấp nhận file Excel .xlsx'); return;
    }
    if (file.size > MAX_FILE_SIZE) {
      setSelection(null); event.target.value = ''; toast.error('File không được vượt quá 10 MB'); return;
    }
    setSelection({ file, key: `${file.name}:${file.size}:${file.lastModified}` });
  };

  return (
    <HrPageShell className="space-y-5">
      <SEOHead title="CFC Base | Gửi tài khoản Sổ sức khỏe" url="https://cfcbooking.io.vn/manager/hr/health-portal" />
      <HrPageHeader title="Gửi tài khoản Sổ sức khỏe" description="Đối chiếu danh sách tài khoản đã có trên heal.cfc.io.vn và gửi email thông báo cho nhân viên."
        actions={<Button type="button" variant="secondary" onClick={() => navigate('/')}><Home className="h-4 w-4" />Trang chủ</Button>} />
      <Surface className="space-y-4 p-5">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
          <div><h2 className="font-semibold text-gray-900">Chọn file tài khoản</h2><p className="mt-1 text-sm text-gray-500">File cần có mã nhân viên, tên đăng nhập, PIN tạm và địa chỉ Web.</p></div>
          <label className={`inline-flex min-h-11 items-center justify-center gap-2 rounded-lg border border-[var(--cfc-border)] bg-white px-4 py-2 text-sm font-semibold text-[var(--cfc-ink)] shadow-sm ${confirmMutation.isPending ? 'cursor-not-allowed opacity-50' : 'cursor-pointer hover:bg-[var(--cfc-surface-muted)]'}`}>
            <Upload className="h-4 w-4" />{selection?.file ? 'Chọn file khác' : 'Chọn file .xlsx'}
            <input ref={inputRef} type="file" disabled={confirmMutation.isPending} accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" className="sr-only" onChange={chooseFile} />
          </label>
        </div>
        {selection?.file && <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-gray-50 px-4 py-3 text-sm"><span className="font-medium text-gray-900">{selection.file.name}</span><span className="text-gray-500">{Math.max(1, Math.ceil(selection.file.size / 1024))} KB</span></div>}
        <div className="rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm leading-6 text-amber-900">
          PIN tạm chỉ xuất hiện trong bản xem trước để kiểm tra và không được lưu vào lịch sử. Muốn gửi lại, bạn phải tải lại file gốc.
        </div>
        <PreviewSection file={selection?.file} previewQuery={previewQuery} previewPage={previewPage} setPreviewPage={setPreviewPage}
          confirming={confirmMutation.isPending}
          onConfirm={() => confirmMutation.mutate({ file: selection.file, rowNumbers: Array.from(selectedRows) })}
          selectedRows={selectedRows} onToggleRow={toggleRow} onSelectAll={selectAllMatched} onSelectNone={selectNone} />
        {confirmMutation.isError && <HrError message={apiErrorMessage(confirmMutation.error, 'Không thể gửi email thông báo tài khoản.')}
          onRetry={confirmMutation.error?.response?.status === 409 ? undefined
            : () => confirmMutation.mutate({ file: selection.file, rowNumbers: Array.from(selectedRows) })} />}
      </Surface>
      <ConfirmResult result={confirmMutation.data} />
      <HistorySection batchPage={batchPage} batchesQuery={batchesQuery} selectedId={values.batchId}
        onSelect={(batchId) => setValues({ batchId, rowPage: 0 }, { resetPage: false })} onBatchPage={setBatchPage}
        rowsQuery={rowsQuery} onRowPage={setRowPage} />
      {batchesQuery.isFetching && !batchesQuery.isPending && <p className="flex items-center gap-2 text-xs text-gray-500"><RefreshCw className="h-3.5 w-3.5 animate-spin" />Đang cập nhật lịch sử...</p>}
    </HrPageShell>
  );
}

export default function HrHealthPortalImport() {
  const [client] = useState(() => new QueryClient({
    defaultOptions: {
      queries: { retry: false, refetchOnWindowFocus: false, refetchOnReconnect: false },
      mutations: { retry: false },
    },
  }));
  useEffect(() => () => client.clear(), [client]);
  return <QueryClientProvider client={client}><HealthPortalWorkspace /></QueryClientProvider>;
}
