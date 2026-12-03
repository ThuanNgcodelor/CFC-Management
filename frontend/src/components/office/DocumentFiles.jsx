import React, { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Download, Eye, Paperclip, Trash2 } from 'lucide-react';
import toast from 'react-hot-toast';
import { officeApi } from '../../api/officeApi';
import { ACCEPTED_FILES, formatSize, officeError } from '../../utils/office';
import { downloadResponseBlob } from '../../utils/downloadResponseBlob';
import { HrDrawer, HrError, HrLoading } from '../hr/HrUi';
import { Button } from '../ui/Button';
import { Panel } from './OfficeUi';

const canPreview = (file) => file.contentType === 'application/pdf' || file.contentType.startsWith('image/');

export default function DocumentFiles({ document, act, busy }) {
  const [preview, setPreview] = useState(null);
  const { id, attachments, actions } = document;
  const upload = (event) => {
    const files = [...event.target.files];
    event.target.value = '';
    if (files.length > 0) act(() => officeApi.upload(id, files), 'Đã tải tệp lên');
  };
  const download = async (file) => {
    try {
      downloadResponseBlob(await officeApi.fileContent(id, file.id, { download: true }), file.fileName);
    } catch (error) {
      toast.error(officeError(error, 'Không tải được tệp.'));
    }
  };
  return (
    <Panel
      title={`Tệp đính kèm (${attachments.length})`}
      actions={actions.edit && (
        <label className="cursor-pointer text-sm font-semibold text-[var(--cfc-emerald-dark)]">
          + Thêm tệp<input type="file" multiple accept={ACCEPTED_FILES} className="sr-only" disabled={busy} onChange={upload} />
        </label>
      )}
    >
      {attachments.length === 0 && <p className="text-sm text-[var(--cfc-muted)]">Chưa có tệp đính kèm.</p>}
      <ul className="space-y-2">
        {attachments.map((file) => {
          const previewable = canPreview(file);
          return (
            <li key={file.id} className="flex items-center gap-2 rounded-lg border border-[var(--cfc-border)] px-3 py-2">
              <button
                type="button"
                disabled={!previewable}
                onClick={() => previewable && setPreview(file)}
                className={`flex min-w-0 flex-1 items-center gap-2 text-left ${previewable ? 'cursor-pointer' : 'cursor-default'}`}
                title={previewable ? `Xem ${file.fileName}` : file.fileName}
              >
                <Paperclip className="h-4 w-4 shrink-0 text-[var(--cfc-muted)]" />
                <span className="min-w-0 flex-1 truncate text-sm">{file.fileName}</span>
                <span className="shrink-0 text-xs text-[var(--cfc-muted)]">{formatSize(file.sizeBytes)}</span>
              </button>
              {previewable && <Button variant="ghost" size="sm" aria-label={`Xem ${file.fileName}`} onClick={() => setPreview(file)}><Eye className="h-4 w-4" /></Button>}
              <Button variant="ghost" size="sm" aria-label={`Tải ${file.fileName}`} onClick={() => download(file)}><Download className="h-4 w-4" /></Button>
              {actions.edit && <Button variant="ghost" size="sm" disabled={busy} aria-label={`Gỡ ${file.fileName}`} onClick={() => window.confirm(`Gỡ tệp "${file.fileName}"?`) && act(() => officeApi.removeFile({ id, fileId: file.id }), 'Đã gỡ tệp')}><Trash2 className="h-4 w-4" /></Button>}
            </li>
          );
        })}
      </ul>
      <HrDrawer isOpen={preview !== null} onClose={() => setPreview(null)} title={preview?.fileName || ''} size="full">
        {preview && <FilePreview documentId={id} file={preview} />}
      </HrDrawer>
    </Panel>
  );
}

function FilePreview({ documentId, file }) {
  const content = useQuery({
    queryKey: ['office', 'file', file.id],
    queryFn: async ({ signal }) => (await officeApi.fileContent(documentId, file.id, { signal })).data,
    gcTime: 0,
  });
  const [url, setUrl] = useState(null);
  useEffect(() => {
    if (!content.data) return undefined;
    const next = URL.createObjectURL(content.data);
    setUrl(next);
    return () => URL.revokeObjectURL(next);
  }, [content.data]);

  if (content.isError) return <HrError message="Không mở được tệp." onRetry={() => content.refetch()} />;
  if (!url) return <HrLoading label="Đang mở tệp..." />;
  return file.contentType === 'application/pdf'
    ? <iframe title={file.fileName} src={url} className="h-full min-h-[70vh] w-full border-0" />
    : <img src={url} alt={file.fileName} className="mx-auto max-w-full" />;
}
