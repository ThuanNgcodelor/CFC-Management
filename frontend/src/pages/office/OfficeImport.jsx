import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Upload } from 'lucide-react';
import { officeApi } from '../../api/officeApi';
import SEOHead from '../../components/SEOHead';
import { BookingPageHeader } from '../../components/booking/BookingPageHeader';
import { OfficeScreen, Panel } from '../../components/office/OfficeUi';
import { Button } from '../../components/ui/Button';
import { officeError } from '../../utils/office';

export default function OfficeImport() {
  return <OfficeScreen><ImportScreen /></OfficeScreen>;
}

function ImportScreen() {
  const navigate = useNavigate();
  const [workbook, setWorkbook] = useState(null);
  const [files, setFiles] = useState([]);
  const [preview, setPreview] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  const canPreview = workbook && files.length > 0;

  const handlePreview = async () => {
    setBusy(true);
    setError('');
    try {
      setPreview(await officeApi.importPreview(workbook, files));
    } catch (requestError) {
      setError(officeError(requestError, 'Không đọc được file danh sách.'));
      setPreview(null);
    } finally {
      setBusy(false);
    }
  };

  const handleConfirm = async () => {
    setBusy(true);
    setError('');
    try {
      const result = await officeApi.importConfirm(workbook, files);
      navigate(`/office?imported=${result.importedRows}`);
    } catch (requestError) {
      setError(officeError(requestError, 'Không nhập được văn bản.'));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="space-y-5">
      <SEOHead title="CFC Office | Nhập văn bản cũ" />
      <BookingPageHeader eyebrow="Công văn" title="Nhập văn bản cũ hàng loạt" />
      <Panel title="1. Chọn tệp">
        <p className="mb-3 text-sm text-[var(--cfc-muted)]">
          Chuẩn bị một file Excel liệt kê các văn bản (cột: Tên tệp, Mã số văn bản, Tên văn bản, Kiểu văn bản,
          Loại văn bản, Kho lưu trữ, Ngày ban hành, Đơn vị gửi) và các tệp PDF/ảnh tương ứng. Cột "Tên tệp" phải
          khớp đúng tên tệp đã chọn bên dưới.
        </p>
        <div className="grid gap-3 sm:grid-cols-2">
          <label className="block space-y-1.5">
            <span className="text-sm font-medium text-[var(--cfc-ink)]">File Excel danh sách</span>
            <input type="file" accept=".xlsx" onChange={(event) => { setWorkbook(event.target.files[0] || null); setPreview(null); }} />
          </label>
          <label className="block space-y-1.5">
            <span className="text-sm font-medium text-[var(--cfc-ink)]">Các tệp văn bản (PDF, ảnh...)</span>
            <input type="file" multiple onChange={(event) => { setFiles(Array.from(event.target.files || [])); setPreview(null); }} />
          </label>
        </div>
        <div className="mt-4">
          <Button onClick={handlePreview} disabled={!canPreview || busy}>
            <Upload className="h-4 w-4" /> {busy ? 'Đang xử lý...' : 'Xem trước'}
          </Button>
        </div>
        {error && <p className="mt-3 text-sm text-red-600">{error}</p>}
      </Panel>

      {preview && (
        <Panel title={`2. Kiểm tra (${preview.validCount} hợp lệ, ${preview.errorCount} lỗi)`}>
          <div className="cfc-scrollbar overflow-x-auto rounded-xl border border-[var(--cfc-border)]">
            <table className="w-full min-w-[700px] divide-y divide-[var(--cfc-border)] text-sm">
              <thead className="bg-gray-50 text-left text-xs font-semibold uppercase tracking-wider text-gray-500">
                <tr>
                  <th className="px-4 py-2">Dòng</th>
                  <th className="px-4 py-2">Tệp</th>
                  <th className="px-4 py-2">Tên văn bản</th>
                  <th className="px-4 py-2">Lỗi</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-100">
                {preview.rows.map((row) => (
                  <tr key={row.rowNumber} className={row.error ? 'bg-red-50/60' : ''}>
                    <td className="px-4 py-2">{row.rowNumber}</td>
                    <td className="px-4 py-2">{row.fileName}</td>
                    <td className="px-4 py-2">{row.title}</td>
                    <td className="px-4 py-2 text-red-600">{row.error || ''}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="mt-4">
            <Button onClick={handleConfirm} disabled={busy || preview.errorCount > 0 || preview.validCount === 0}>
              {busy ? 'Đang nhập...' : `Xác nhận nhập ${preview.validCount} văn bản`}
            </Button>
            {preview.errorCount > 0 && (
              <p className="mt-2 text-sm text-[var(--cfc-muted)]">Sửa các dòng lỗi trong file Excel rồi tải lại trước khi xác nhận.</p>
            )}
          </div>
        </Panel>
      )}
    </div>
  );
}
