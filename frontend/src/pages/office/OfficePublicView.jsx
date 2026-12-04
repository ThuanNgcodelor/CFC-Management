import { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { officeViewApi } from '../../api/officeViewApi';
import { HrEmpty, HrLoading } from '../../components/hr/HrUi';
import { formatFileSize } from '../../utils/hrDocuments';
import { formatDate, officeError } from '../../utils/office';

function PublicDocument({ token }) {
  const [state, setState] = useState({ status: 'loading', data: null, error: '' });

  useEffect(() => {
    const controller = new AbortController();
    officeViewApi.view(token, controller.signal)
      .then((data) => setState({ status: 'ready', data, error: '' }))
      .catch((error) => {
        if (controller.signal.aborted) return;
        setState({ status: 'error', data: null, error: officeError(error, 'Liên kết không hợp lệ hoặc đã hết hạn.') });
      });
    return () => controller.abort();
  }, [token]);

  if (state.status === 'loading') return <HrLoading label="Đang mở văn bản..." />;
  if (state.status === 'error') {
    return <HrEmpty title="Không mở được văn bản" description={state.error} />;
  }

  const doc = state.data;
  return (
    <section className="w-full max-w-2xl space-y-5 rounded-2xl border border-emerald-100 bg-white p-5 shadow-sm sm:p-8">
      <header>
        <p className="text-xs font-semibold tracking-widest text-emerald-700">CFC OFFICE · XEM VĂN BẢN</p>
        <h1 className="mt-3 text-2xl font-bold">{doc.title}</h1>
        <div className="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-sm text-slate-600">
          {doc.documentNumber && <span>Số: {doc.documentNumber}</span>}
          {doc.typeName && <span>Loại: {doc.typeName}</span>}
        </div>
      </header>

      <dl className="grid grid-cols-1 gap-3 text-sm sm:grid-cols-2">
        {doc.senderUnit && (
          <div>
            <dt className="text-slate-500">Nơi gửi</dt>
            <dd className="font-medium">{doc.senderUnit}{doc.senderDepartment ? ` — ${doc.senderDepartment}` : ''}</dd>
          </div>
        )}
        {doc.senderDate && <div><dt className="text-slate-500">Ngày gửi</dt><dd className="font-medium">{formatDate(doc.senderDate)}</dd></div>}
        {doc.issueDate && <div><dt className="text-slate-500">Ngày ban hành</dt><dd className="font-medium">{formatDate(doc.issueDate)}</dd></div>}
        {doc.effectiveDate && <div><dt className="text-slate-500">Ngày tổ chức / tham gia hội nghị</dt><dd className="font-medium">{formatDate(doc.effectiveDate)}</dd></div>}
        {doc.expiryDate && <div><dt className="text-slate-500">Ngày hết hiệu lực – hết hạn đăng ký</dt><dd className="font-medium">{formatDate(doc.expiryDate)}</dd></div>}
      </dl>

      {doc.content && (
        <div>
          <h2 className="text-sm font-semibold text-slate-700">Nội dung</h2>
          <p className="mt-1 whitespace-pre-wrap text-sm text-slate-700">{doc.content}</p>
        </div>
      )}
      {doc.note && (
        <div>
          <h2 className="text-sm font-semibold text-slate-700">Ghi chú</h2>
          <p className="mt-1 whitespace-pre-wrap text-sm text-slate-700">{doc.note}</p>
        </div>
      )}

      {doc.attachments.length > 0 && (
        <div>
          <h2 className="text-sm font-semibold text-slate-700">Tệp đính kèm</h2>
          <ul className="mt-2 space-y-1">
            {doc.attachments.map((file) => (
              <li key={file.id}>
                <a className="text-sm text-emerald-700 underline" href={officeViewApi.attachmentUrl(token, file.id)}
                  target="_blank" rel="noreferrer">
                  {file.fileName}
                </a>
                <span className="ml-2 text-xs text-slate-400">{formatFileSize(file.sizeBytes)}</span>
              </li>
            ))}
          </ul>
        </div>
      )}

      <p className="text-xs leading-relaxed text-slate-500">
        Liên kết này chỉ dùng để xem văn bản, không cần đăng nhập CFC Base và có thể hết hạn sau một thời gian.
      </p>
    </section>
  );
}

export default function OfficePublicView() {
  const { token } = useParams();
  return (
    <main className="flex min-h-screen items-center justify-center bg-slate-50 px-4 py-8">
      {token ? <PublicDocument token={token} /> : <HrEmpty title="Thiếu liên kết" />}
    </main>
  );
}
