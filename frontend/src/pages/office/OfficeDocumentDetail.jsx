import React, { useEffect } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import { Archive, ArchiveRestore, ArrowLeft, Pencil, RotateCcw, Star, Trash2 } from 'lucide-react';
import toast from 'react-hot-toast';
import { officeApi } from '../../api/officeApi';
import SEOHead from '../../components/SEOHead';
import { HrError, HrLoading } from '../../components/hr/HrUi';
import DecisionPanel from '../../components/office/DecisionPanel';
import DocumentFiles from '../../components/office/DocumentFiles';
import { DocumentComments, DocumentTasks } from '../../components/office/DocumentDiscussion';
import { DocumentHistory, DocumentPeople } from '../../components/office/DocumentPeople';
import { Flag, OfficeScreen, Panel, StatusPill } from '../../components/office/OfficeUi';
import { Button } from '../../components/ui/Button';
import { formatDate, isExpired, kindLabel, officeError } from '../../utils/office';

export default function OfficeDocumentDetail() {
  const { id } = useParams();
  return <OfficeScreen><DetailScreen key={id} id={id} /></OfficeScreen>;
}

function DetailScreen({ id }) {
  const navigate = useNavigate();
  const client = useQueryClient();
  const detail = useQuery({ queryKey: ['office', 'document', id], queryFn: ({ signal }) => officeApi.detail(id, { signal }) });
  const loaded = detail.isSuccess;
  useEffect(() => {
    // Ghi nhận đã xem chỉ là thống kê: lỗi không được chặn việc đọc văn bản.
    if (loaded) officeApi.recordView(id).catch((error) => console.warn('Không ghi nhận được lượt xem:', error.message));
  }, [id, loaded]);

  const refresh = () => client.invalidateQueries({ queryKey: ['office', 'document', id] });
  const run = useMutation({
    mutationFn: ({ call }) => call(),
    onSuccess: (_, { message }) => { if (message) toast.success(message); },
    onError: (error) => toast.error(officeError(error)),
    // Kể cả khi lỗi 409, tải lại để thấy trạng thái mới nhất.
    onSettled: refresh,
  });
  const act = (call, message, onSuccess) => run.mutate({ call, message }, { onSuccess });

  if (detail.isLoading) return <HrLoading label="Đang tải văn bản..." />;
  if (!detail.data) return <HrError message={officeError(detail.error, 'Không tải được văn bản.')} onRetry={() => detail.refetch()} />;
  const document = detail.data;
  const props = { document, act, busy: run.isPending };
  return (
    <div className="space-y-5">
      <SEOHead title="CFC Office | Chi tiết văn bản" />
      <header className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div className="min-w-0">
          <button type="button" className="mb-2 inline-flex items-center gap-1 text-xs font-semibold text-[var(--cfc-muted)]" onClick={() => navigate('/office')}><ArrowLeft className="h-3.5 w-3.5" /> Danh sách văn bản</button>
          <div className="flex flex-wrap items-center gap-2">
            <StatusPill status={document.status} />
            {document.urgent && <Flag>KHẨN</Flag>}
            {document.confidential && <Flag tone="bg-violet-50 text-violet-700">BẢO MẬT</Flag>}
            {isExpired(document) && <Flag tone="bg-slate-200 text-slate-700">HẾT HIỆU LỰC</Flag>}
            {document.archived && <Flag tone="bg-slate-200 text-slate-700">CẤT GIỮ</Flag>}
            {document.deletedAt && <Flag tone="bg-red-50 text-red-700">ĐÃ TẠM XÓA</Flag>}
          </div>
          <h1 className="mt-2 break-words text-2xl font-bold tracking-tight text-[var(--cfc-ink)]">{document.title}</h1>
        </div>
        <div className="flex shrink-0 flex-wrap gap-2">
          <Button variant="secondary" size="sm" disabled={run.isPending} aria-pressed={document.favorite} onClick={() => act(() => officeApi.setFavorite({ id, favorite: !document.favorite }))}>
            <Star className={`h-4 w-4 ${document.favorite ? 'fill-amber-400 text-amber-400' : ''}`} /> Yêu thích
          </Button>
          {document.actions.edit && <Button variant="secondary" size="sm" onClick={() => navigate(`/office/documents/${id}/edit`)}><Pencil className="h-4 w-4" /> Sửa</Button>}
          {document.actions.archive && <Button variant="secondary" size="sm" disabled={run.isPending} onClick={() => act(() => officeApi.act({ id, action: 'archive', rowVersion: document.rowVersion }), 'Đã cất giữ văn bản')}><Archive className="h-4 w-4" /> Cất giữ</Button>}
          {document.actions.unarchive && <Button variant="secondary" size="sm" disabled={run.isPending} onClick={() => act(() => officeApi.act({ id, action: 'unarchive', rowVersion: document.rowVersion }), 'Đã bỏ cất giữ')}><ArchiveRestore className="h-4 w-4" /> Bỏ cất giữ</Button>}
          {document.actions.trash && <Button variant="secondary" size="sm" disabled={run.isPending} onClick={() => window.confirm('Chuyển văn bản này vào thùng rác?') && act(() => officeApi.act({ id, action: 'trash', rowVersion: document.rowVersion }), 'Đã chuyển vào thùng rác', () => navigate('/office'))}><Trash2 className="h-4 w-4" /> Xóa tạm</Button>}
          {document.actions.restore && <Button variant="secondary" size="sm" disabled={run.isPending} onClick={() => act(() => officeApi.act({ id, action: 'restore', rowVersion: document.rowVersion }), 'Đã khôi phục văn bản')}><RotateCcw className="h-4 w-4" /> Khôi phục</Button>}
        </div>
      </header>
      <div className="grid items-start gap-5 xl:grid-cols-[minmax(0,1fr)_380px]">
        <div className="min-w-0 space-y-5">
          <DecisionPanel {...props} />
          <DocumentInfo document={document} />
          <DocumentFiles {...props} />
          <DocumentComments documentId={id} />
        </div>
        <div className="min-w-0 space-y-5">
          <DocumentPeople {...props} />
          <DocumentTasks {...props} />
          <DocumentHistory document={document} />
        </div>
      </div>
    </div>
  );
}

function DocumentInfo({ document }) {
  const rows = [
    ['Kiểu / loại', `${kindLabel(document.kind)} · ${document.typeName}`],
    ['Kho', document.storageName],
    ['Nhóm nội dung', document.groupName],
    ['Gửi bởi', document.senderGroupName],
    ['Mã số', document.documentNumber],
    ['Người soạn', document.createdBy?.fullName],
    ['Người duyệt', document.approver?.fullName],
    ['Ngày ban hành', document.issueDate && formatDate(document.issueDate)],
    ['Ngày tổ chức / tham gia hội nghị', document.effectiveDate && formatDate(document.effectiveDate)],
    ['Ngày hết hiệu lực – hết hạn đăng ký', document.expiryDate && formatDate(document.expiryDate)],
    ['Được gửi từ', [document.senderUnit, document.senderDepartment].filter(Boolean).join(' · ')],
    ['Ngày gửi', document.senderDate && formatDate(document.senderDate)],
    ['Mã văn bản nguồn', document.sourceNumber],
    ['Liên hệ nơi gửi', [document.senderPhone, document.senderEmail, document.senderAddress].filter(Boolean).join(' · ')],
    ['Ghi chú', document.note],
  ].filter(([, value]) => value);
  return (
    <Panel title="Thông tin văn bản">
      <dl className="grid gap-x-6 gap-y-3 sm:grid-cols-2">
        {rows.map(([label, value]) => (
          <div key={label}><dt className="text-xs text-[var(--cfc-muted)]">{label}</dt><dd className="break-words text-sm text-[var(--cfc-ink)]">{value}</dd></div>
        ))}
      </dl>
      {document.content && <p className="mt-4 whitespace-pre-wrap break-words border-t border-[var(--cfc-border)] pt-4 text-sm leading-6">{document.content}</p>}
    </Panel>
  );
}
