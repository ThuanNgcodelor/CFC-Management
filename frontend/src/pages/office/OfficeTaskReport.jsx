import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { officeApi } from '../../api/officeApi';
import SEOHead from '../../components/SEOHead';
import { BookingPageHeader } from '../../components/booking/BookingPageHeader';
import { HrEmpty, HrError, HrLoading, HrPagination } from '../../components/hr/HrUi';
import { Field, OfficeScreen, Panel } from '../../components/office/OfficeUi';
import PeoplePicker from '../../components/office/PeoplePicker';
import { TASK_STATUS_LABELS, formatDate, inputClass, officeError, taskPriorityLabel, todayVn } from '../../utils/office';

const PAGE_SIZE = 20;
const MONTHS = Array.from({ length: 12 }, (_, index) => index + 1);

export default function OfficeTaskReport() {
  return <OfficeScreen><ReportScreen /></OfficeScreen>;
}

function ReportScreen() {
  const today = todayVn();
  const [year, setYear] = useState(Number(today.slice(0, 4)));
  const [month, setMonth] = useState(Number(today.slice(5, 7)));
  const [departmentId, setDepartmentId] = useState('');
  const [assignee, setAssignee] = useState([]);
  const [page, setPage] = useState(0);

  const config = useQuery({ queryKey: ['office', 'config'], queryFn: ({ signal }) => officeApi.config({ signal }) });
  const departments = (config.data?.catalogs || []).filter((item) => item.category === 'DEPARTMENT_IN_CHARGE');

  const params = { year, month, departmentId: departmentId || undefined, assigneeUserId: assignee[0]?.id || undefined, page, size: PAGE_SIZE };
  const report = useQuery({ queryKey: ['office', 'taskReport', params], queryFn: ({ signal }) => officeApi.taskReport(params, { signal }) });

  const setFilter = (setter) => (value) => { setter(value); setPage(0); };

  return (
    <div className="space-y-5">
      <SEOHead title="CFC Office | Báo cáo công việc" />
      <BookingPageHeader eyebrow="Công văn" title="Báo cáo công việc" description="Theo dõi công việc theo tháng, phòng ban và người phụ trách." />
      <Panel title="Bộ lọc">
        <div className="grid gap-3 sm:grid-cols-4">
          <Field label="Năm"><input type="number" className={inputClass} value={year} onChange={(event) => setFilter(setYear)(Number(event.target.value) || year)} /></Field>
          <Field label="Tháng">
            <select className={inputClass} value={month} onChange={(event) => setFilter(setMonth)(Number(event.target.value))}>
              {MONTHS.map((value) => <option key={value} value={value}>Tháng {value}</option>)}
            </select>
          </Field>
          <Field label="Phòng ban phụ trách">
            <select className={inputClass} value={departmentId} onChange={(event) => setFilter(setDepartmentId)(event.target.value)}>
              <option value="">Tất cả phòng ban</option>
              {departments.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
          </Field>
          <Field label="Người phụ trách">
            <PeoplePicker single label="Người phụ trách" placeholder="Tất cả" value={assignee} onChange={setFilter(setAssignee)} />
          </Field>
        </div>
      </Panel>
      <Panel title="Kết quả">
        {report.isLoading && <HrLoading />}
        {report.isError && <HrError message={officeError(report.error, 'Không tải được báo cáo.')} onRetry={() => report.refetch()} />}
        {report.isSuccess && report.data.content.length === 0 && <HrEmpty title="Không có văn bản nào phù hợp" />}
        {report.isSuccess && report.data.content.length > 0 && (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[960px] text-left text-sm">
              <thead className="text-xs uppercase text-[var(--cfc-muted)]">
                <tr>
                  <th className="py-2 pr-3">Văn bản</th>
                  <th className="py-2 pr-3">Công việc</th>
                  <th className="py-2 pr-3">Phòng ban</th>
                  <th className="py-2 pr-3">Phụ trách</th>
                  <th className="py-2 pr-3">Ưu tiên</th>
                  <th className="py-2 pr-3">Bắt đầu</th>
                  <th className="py-2 pr-3">Hạn</th>
                  <th className="py-2 pr-3">Tiến độ</th>
                  <th className="py-2 pr-3">Tình trạng</th>
                  <th className="py-2 pr-3">Ghi chú</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--cfc-border)]">
                {report.data.content.map((row) => (
                  <tr key={row.id || row.documentId}>
                    <td className="py-2 pr-3">
                      <Link className="text-emerald-700 underline" to={`/office/documents/${row.documentId}`}>{row.documentTitle}</Link>
                      {row.documentNumber && <span className="block text-xs text-[var(--cfc-muted)]">{row.documentNumber}</span>}
                    </td>
                    <td className="py-2 pr-3">{row.title || '—'}</td>
                    <td className="py-2 pr-3">{row.departmentName || '—'}</td>
                    <td className="py-2 pr-3">{row.assignee?.fullName || '—'}</td>
                    <td className="py-2 pr-3">{row.priority ? taskPriorityLabel(row.priority) : '—'}</td>
                    <td className="py-2 pr-3">{row.startDate ? formatDate(row.startDate) : '—'}</td>
                    <td className="py-2 pr-3">{row.dueDate ? formatDate(row.dueDate) : '—'}</td>
                    <td className="py-2 pr-3">{row.id ? `${row.progressPercent}%` : '—'}</td>
                    <td className="py-2 pr-3">{TASK_STATUS_LABELS[row.status] || row.status}</td>
                    <td className="py-2 pr-3">{row.note || '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {report.data?.totalPages > 1 && (
          <div className="mt-4">
            <HrPagination page={page} totalPages={report.data.totalPages} totalElements={report.data.totalElements} loading={report.isFetching} onPageChange={setPage} />
          </div>
        )}
      </Panel>
    </div>
  );
}
