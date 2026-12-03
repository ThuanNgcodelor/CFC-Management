import React, { useState } from 'react';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { Download, Eye, Plus, Star } from 'lucide-react';
import { officeApi } from '../../api/officeApi';
import SEOHead from '../../components/SEOHead';
import { BookingPageHeader } from '../../components/booking/BookingPageHeader';
import { HrEmpty, HrError, HrLoading, HrPagination } from '../../components/hr/HrUi';
import { Flag, OfficeScreen, Panel, StatusPill } from '../../components/office/OfficeUi';
import { Button } from '../../components/ui/Button';
import { useDebouncedHrSearchValue } from '../../hooks/useDebouncedHrSearchValue';
import { downloadResponseBlob } from '../../utils/downloadResponseBlob';
import { KIND_OPTIONS, STATUS_OPTIONS, catalogOptionLabel, catalogTree, formatDate, inputClass, isExpired, kindLabel, officeError, storageOptionLabel, storageTree } from '../../utils/office';

const PAGE_SIZE = 20;
const QUEUES = {
  '/office': { queue: 'ALL', title: 'Văn bản' },
  '/office/awaiting': { queue: 'AWAITING_ME', title: 'Chờ tôi duyệt' },
  '/office/received': { queue: 'RECEIVED', title: 'Gửi đến tôi' },
  '/office/following': { queue: 'FOLLOWING', title: 'Đang theo dõi' },
  '/office/created': { queue: 'CREATED_BY_ME', title: 'Tạo bởi tôi' },
  '/office/favorites': { queue: 'FAVORITES', title: 'Yêu thích' },
  '/office/expired': { queue: 'EXPIRED', title: 'Hết hiệu lực' },
  '/office/archived': { queue: 'ARCHIVED', title: 'Cất giữ' },
  '/office/trash': { queue: 'TRASH', title: 'Thùng rác' },
};

export default function OfficeDocuments() {
  return <OfficeScreen><DocumentsScreen /></OfficeScreen>;
}

function DocumentsScreen() {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const { queue, title } = QUEUES[pathname.replace(/\/$/, '')] || QUEUES['/office'];
  const filter = (name) => params.get(name) || '';
  const page = Math.max(0, Number(params.get('page')) || 0);
  const setFilter = (name, value) => setParams((current) => {
    const next = new URLSearchParams(current);
    if (value) next.set(name, value); else next.delete(name);
    if (name !== 'page') next.delete('page');
    return next;
  }, { replace: true });
  const [draft, setDraft] = useDebouncedHrSearchValue(filter('q'), (value) => setFilter('q', value));
  const [selectedIds, setSelectedIds] = useState([]);
  const [selectAllByFilter, setSelectAllByFilter] = useState(false);
  const [exporting, setExporting] = useState(false);

  const request = { queue, page, size: PAGE_SIZE };
  ['storageId', 'kind', 'status', 'groupId', 'senderGroupId', 'q'].forEach((name) => { if (filter(name)) request[name] = filter(name); });
  const config = useQuery({ queryKey: ['office', 'config'], queryFn: ({ signal }) => officeApi.config({ signal }) });
  const list = useQuery({
    queryKey: ['office', 'documents', request],
    queryFn: ({ signal }) => officeApi.documents(request, { signal }),
    placeholderData: keepPreviousData,
  });

  const toggleRow = (id) => setSelectedIds((current) => (
    current.includes(id) ? current.filter((value) => value !== id) : [...current, id]
  ));
  const toggleAllOnPage = (rows) => setSelectedIds((current) => (
    rows.every((row) => current.includes(row.id))
      ? current.filter((id) => !rows.some((row) => row.id === id))
      : [...new Set([...current, ...rows.map((row) => row.id)])]
  ));
  const handleExport = async (mode) => {
    setExporting(true);
    try {
      const body = selectAllByFilter
        ? { queue, storageId: filter('storageId') || undefined, kind: filter('kind') || undefined, status: filter('status') || undefined, groupId: filter('groupId') || undefined, senderGroupId: filter('senderGroupId') || undefined, q: filter('q') || undefined, mode }
        : { documentIds: selectedIds, mode };
      const ext = mode === 'ZIP' ? 'zip' : 'xlsx';
      downloadResponseBlob(await officeApi.exportDocuments(body), `van-ban-${new Date().toISOString().slice(0, 10)}.${ext}`);
    } catch (error) {
      window.alert(officeError(error, 'Không xuất được danh sách văn bản.'));
    } finally {
      setExporting(false);
    }
  };
  const canExport = selectAllByFilter || selectedIds.length > 0;

  return (
    <div className="space-y-5">
      <SEOHead title={`CFC Office | ${title}`} />
      <BookingPageHeader
        eyebrow="Công văn"
        title={title}
        actions={(
          <div className="flex items-center gap-2">
            <Button variant="secondary" disabled={!canExport || exporting} onClick={() => handleExport('EXCEL')}>
              <Download className="h-4 w-4" /> {exporting ? 'Đang xuất...' : 'Xuất Excel'}
            </Button>
            <Button variant="secondary" disabled={!canExport || exporting} onClick={() => handleExport('ZIP')}>
              <Download className="h-4 w-4" /> Xuất kèm file (zip)
            </Button>
            {config.data?.canDraft && <Button onClick={() => navigate('/office/documents/new')}><Plus className="h-4 w-4" /> Tạo văn bản</Button>}
          </div>
        )}
      />
      {config.data?.canConfigure && config.data.storages.length === 0 && (
        <p className="rounded-lg bg-emerald-50 px-4 py-3 text-sm text-emerald-900">
          Chưa có kho văn bản. <Link className="font-semibold underline" to="/office/settings">Mở Cấu hình Office</Link> để tạo kho, loại văn bản và gán văn thư.
        </p>
      )}
      <Panel>
        <div className="mb-4 flex gap-2 overflow-x-auto pb-2" role="tablist" aria-label="Kiểu văn bản">
          {[{ value: '', label: 'Tất cả' }, ...KIND_OPTIONS].map((option) => (
            <button
              key={option.value}
              type="button"
              role="tab"
              aria-selected={filter('kind') === option.value}
              onClick={() => setFilter('kind', option.value)}
              className={`shrink-0 rounded-lg border px-3 py-2 text-sm font-semibold ${filter('kind') === option.value ? 'border-[var(--cfc-emerald)] bg-emerald-50 text-[var(--cfc-emerald-dark)]' : 'border-[var(--cfc-border)] text-[var(--cfc-muted)]'}`}
            >
              {option.label}
            </button>
          ))}
        </div>
        <div className="mb-4 grid gap-3 md:grid-cols-3 lg:grid-cols-5">
          <input type="search" className={inputClass} aria-label="Tìm văn bản" placeholder="Tìm tiêu đề, mã số, đơn vị gửi" value={draft} onChange={(event) => setDraft(event.target.value)} />
          <select className={inputClass} aria-label="Kho văn bản" value={filter('storageId')} onChange={(event) => setFilter('storageId', event.target.value)}>
            <option value="">Mọi kho</option>
            {storageTree(config.data?.storages).map((storage) => <option key={storage.id} value={storage.id}>{storageOptionLabel(storage)}</option>)}
          </select>
          <select className={inputClass} aria-label="Trạng thái" value={filter('status')} onChange={(event) => setFilter('status', event.target.value)}>
            <option value="">Mọi trạng thái</option>
            {STATUS_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
          </select>
          <select className={inputClass} aria-label="Nhóm nội dung" value={filter('groupId')} onChange={(event) => setFilter('groupId', event.target.value)}>
            <option value="">Mọi nhóm nội dung</option>
            {catalogTree(config.data?.catalogs, 'CONTENT_GROUP').map((item) => <option key={item.id} value={item.id}>{catalogOptionLabel(item)}</option>)}
          </select>
          <select className={inputClass} aria-label="Gửi bởi" value={filter('senderGroupId')} onChange={(event) => setFilter('senderGroupId', event.target.value)}>
            <option value="">Mọi nơi gửi</option>
            {catalogTree(config.data?.catalogs, 'SENDER_GROUP').map((item) => <option key={item.id} value={item.id}>{catalogOptionLabel(item)}</option>)}
          </select>
        </div>
        {list.isLoading && <HrLoading label="Đang tải văn bản..." />}
        {list.isError && <HrError message={officeError(list.error, 'Không tải được danh sách.')} onRetry={() => list.refetch()} />}
        {list.isSuccess && list.data.content.length === 0 && <HrEmpty title="Không có văn bản nào" description="Bạn chỉ thấy văn bản mình tham gia hoặc thuộc kho được cấp." />}
        {list.isSuccess && list.data.content.length > 0 && (
          <div className={list.isPlaceholderData ? 'opacity-60' : ''}>
            <label className="mb-2 flex items-center gap-2 text-xs text-[var(--cfc-muted)]">
              <input
                type="checkbox"
                checked={selectAllByFilter}
                onChange={(event) => { setSelectAllByFilter(event.target.checked); setSelectedIds([]); }}
              />
              Chọn tất cả văn bản theo bộ lọc hiện tại (để xuất)
            </label>
            <div className="cfc-scrollbar hidden overflow-x-auto rounded-xl border border-[var(--cfc-border)] md:block">
              <table className="w-full min-w-[900px] divide-y divide-[var(--cfc-border)]">
                <thead className="bg-gray-50 text-left text-xs font-semibold uppercase tracking-wider text-gray-500">
                  <tr>
                    <th className="px-4 py-3">
                      <input
                        type="checkbox"
                        disabled={selectAllByFilter}
                        checked={!selectAllByFilter && list.data.content.every((row) => selectedIds.includes(row.id))}
                        onChange={() => toggleAllOnPage(list.data.content)}
                      />
                    </th>
                    <th className="px-4 py-3">Văn bản</th>
                    <th className="px-4 py-3">Kiểu / loại</th>
                    <th className="px-4 py-3">Kho</th>
                    <th className="px-4 py-3">Người duyệt</th>
                    <th className="px-4 py-3">Ngày</th>
                    <th className="px-4 py-3">Trạng thái</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-100 text-sm">
                  {list.data.content.map((row) => (
                    <DocumentTableRow
                      key={row.id}
                      row={row}
                      selected={selectAllByFilter || selectedIds.includes(row.id)}
                      selectDisabled={selectAllByFilter}
                      onToggle={() => toggleRow(row.id)}
                    />
                  ))}
                </tbody>
              </table>
            </div>
            <ul className="divide-y divide-[var(--cfc-border)] md:hidden">
              {list.data.content.map((row) => <DocumentCard key={row.id} row={row} />)}
            </ul>
            <div className="mt-4">
              <HrPagination page={page} totalPages={list.data.totalPages} totalElements={list.data.totalElements} loading={list.isFetching} onPageChange={(next) => setFilter('page', next ? String(next) : '')} />
            </div>
          </div>
        )}
      </Panel>
    </div>
  );
}

function TitleLine({ row }) {
  return (
    <span className="flex flex-wrap items-center gap-1.5">
      {row.favorite && <Star className="h-3.5 w-3.5 fill-amber-400 text-amber-400" aria-label="Yêu thích" />}
      {row.urgent && <Flag>KHẨN</Flag>}
      {row.confidential && <Flag tone="bg-violet-50 text-violet-700">BẢO MẬT</Flag>}
      {isExpired(row) && <Flag tone="bg-slate-200 text-slate-700">HẾT HIỆU LỰC</Flag>}
      <span className="break-words font-semibold text-[var(--cfc-ink)]">{row.title}</span>
    </span>
  );
}

function DocumentTableRow({ row, selected, selectDisabled, onToggle }) {
  return (
    <tr className="hover:bg-gray-50/70">
      <td className="px-4 py-3">
        <input type="checkbox" disabled={selectDisabled} checked={selected} onChange={onToggle} />
      </td>
      <td className="max-w-md px-4 py-3">
        <Link to={`/office/documents/${row.id}`} className="block hover:underline"><TitleLine row={row} /></Link>
        <p className="mt-1 flex items-center gap-2 text-xs text-[var(--cfc-muted)]">
          <span>{[row.documentNumber, row.senderUnit].filter(Boolean).join(' · ') || 'Chưa có mã số'}</span>
          <span className="inline-flex items-center gap-1" title="Số người đã xem"><Eye className="h-3.5 w-3.5" /> {row.viewCount}</span>
        </p>
      </td>
      <td className="px-4 py-3"><p>{kindLabel(row.kind)}</p><p className="text-xs text-[var(--cfc-muted)]">{row.typeName}</p></td>
      <td className="px-4 py-3">{row.storageName}</td>
      <td className="px-4 py-3">{row.approver?.fullName || '—'}</td>
      <td className="whitespace-nowrap px-4 py-3">{formatDate(row.issueDate || row.createdAt)}</td>
      <td className="px-4 py-3"><StatusPill status={row.status} /></td>
    </tr>
  );
}

function DocumentCard({ row }) {
  return (
    <li>
      <Link to={`/office/documents/${row.id}`} className="block space-y-1.5 py-3 text-sm">
        <TitleLine row={row} />
        <p className="text-xs text-[var(--cfc-muted)]">{[row.documentNumber, kindLabel(row.kind), row.storageName].filter(Boolean).join(' · ')}</p>
        <p className="flex items-center justify-between text-xs text-[var(--cfc-muted)]"><span>{formatDate(row.issueDate || row.createdAt)}</span><StatusPill status={row.status} /></p>
      </Link>
    </li>
  );
}
