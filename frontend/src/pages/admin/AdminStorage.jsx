import React, { useState } from 'react';
import { QueryClient, QueryClientProvider, useQuery, useQueryClient } from '@tanstack/react-query';
import { HardDrive } from 'lucide-react';
import toast from 'react-hot-toast';
import { platformStorageApi } from '../../api/platformStorageApi';
import SEOHead from '../../components/SEOHead';
import { PageHeader } from '../../components/ui/PageHeader';
import { Button } from '../../components/ui/Button';
import { HrError, HrLoading } from '../../components/hr/HrUi';

const JOB_LABELS = { RUNNING: 'Đang chuyển', DONE: 'Hoàn tất', FAILED: 'Lỗi' };

function formatBytes(value) {
  if (!value) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  let size = value;
  let unit = 0;
  while (size >= 1024 && unit < units.length - 1) {
    size /= 1024;
    unit += 1;
  }
  return `${size.toFixed(size >= 10 ? 0 : 1)} ${units[unit]}`;
}

export default function AdminStorage() {
  const [client] = useState(() => new QueryClient({ defaultOptions: { queries: { refetchOnWindowFocus: false, retry: 1 } } }));
  return <QueryClientProvider client={client}><StorageScreen /></QueryClientProvider>;
}

function StorageScreen() {
  const queryClient = useQueryClient();
  const [newRoot, setNewRoot] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const status = useQuery({
    queryKey: ['admin', 'storage', 'status'],
    queryFn: ({ signal }) => platformStorageApi.status({ signal }),
    refetchInterval: (query) => (query.state.data?.jobs?.some((job) => job.status === 'RUNNING') ? 3000 : false),
  });

  const handleChangeRoot = async (event) => {
    event.preventDefault();
    if (!newRoot.trim()) return;
    setSubmitting(true);
    try {
      await platformStorageApi.changeRoot(newRoot.trim());
      toast.success('Đã bắt đầu chuyển ổ lưu trữ. Theo dõi tiến trình bên dưới.');
      setNewRoot('');
      queryClient.invalidateQueries({ queryKey: ['admin', 'storage', 'status'] });
    } catch (error) {
      toast.error(error?.response?.data?.message || 'Không đổi được ổ lưu trữ.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-5">
      <SEOHead title="CFC Admin | Ổ lưu trữ" />
      <PageHeader eyebrow="Quản trị hệ thống" title="Ổ lưu trữ tệp" leading={<HardDrive className="h-6 w-6 text-[var(--cfc-emerald-dark)]" />} />

      {status.isLoading && <HrLoading label="Đang tải trạng thái ổ lưu trữ..." />}
      {status.isError && <HrError message="Không tải được trạng thái ổ lưu trữ." onRetry={() => status.refetch()} />}

      {status.isSuccess && (
        <>
          <div className="rounded-xl border border-[var(--cfc-border)] bg-white p-5">
            <h2 className="text-sm font-semibold text-[var(--cfc-ink)]">Ổ hiện tại</h2>
            <p className="mt-1 break-all text-sm text-[var(--cfc-muted)]">{status.data.rootPath}</p>
            <dl className="mt-3 grid gap-3 sm:grid-cols-3">
              <div>
                <dt className="text-xs text-[var(--cfc-muted)]">Dung lượng đã dùng</dt>
                <dd className="text-sm font-semibold">{formatBytes(status.data.usedBytes)} ({status.data.fileCount} tệp)</dd>
              </div>
              <div>
                <dt className="text-xs text-[var(--cfc-muted)]">Còn trống trên đĩa</dt>
                <dd className="text-sm font-semibold">{formatBytes(status.data.diskUsableBytes)}</dd>
              </div>
              <div>
                <dt className="text-xs text-[var(--cfc-muted)]">Tổng dung lượng đĩa</dt>
                <dd className="text-sm font-semibold">{formatBytes(status.data.diskTotalBytes)}</dd>
              </div>
            </dl>
          </div>

          <form onSubmit={handleChangeRoot} className="rounded-xl border border-[var(--cfc-border)] bg-white p-5">
            <h2 className="text-sm font-semibold text-[var(--cfc-ink)]">Đổi ổ lưu trữ</h2>
            <p className="mt-1 text-sm text-[var(--cfc-muted)]">
              Toàn bộ tệp sẽ được sao chép sang đường dẫn mới trong nền. Ổ cũ vẫn được dùng cho đến khi sao chép xong.
            </p>
            <div className="mt-3 flex flex-col gap-2 sm:flex-row">
              <input
                type="text"
                className="flex-1 rounded-lg border border-[var(--cfc-border)] px-3 py-2 text-sm"
                placeholder="/duong/dan/o-moi"
                value={newRoot}
                onChange={(event) => setNewRoot(event.target.value)}
                disabled={status.data.jobs.some((job) => job.status === 'RUNNING')}
              />
              <Button type="submit" disabled={submitting || !newRoot.trim() || status.data.jobs.some((job) => job.status === 'RUNNING')}>
                {submitting ? 'Đang gửi...' : 'Đổi ổ'}
              </Button>
            </div>
          </form>

          <div className="rounded-xl border border-[var(--cfc-border)] bg-white p-5">
            <h2 className="text-sm font-semibold text-[var(--cfc-ink)]">Lịch sử chuyển ổ</h2>
            {status.data.jobs.length === 0 && <p className="mt-2 text-sm text-[var(--cfc-muted)]">Chưa có lần chuyển ổ nào.</p>}
            <ul className="mt-3 divide-y divide-[var(--cfc-border)] text-sm">
              {status.data.jobs.map((job) => (
                <li key={job.id} className="py-2">
                  <p className="flex items-center justify-between font-medium">
                    <span>{job.fromRoot} → {job.toRoot}</span>
                    <span>{JOB_LABELS[job.status] || job.status}</span>
                  </p>
                  <p className="text-xs text-[var(--cfc-muted)]">
                    {job.copiedFiles}/{job.totalFiles} tệp đã sao chép{job.failedFiles > 0 ? `, ${job.failedFiles} lỗi` : ''}
                  </p>
                  {job.errorMessage && <p className="text-xs text-red-600">{job.errorMessage}</p>}
                </li>
              ))}
            </ul>
          </div>
        </>
      )}
    </div>
  );
}
