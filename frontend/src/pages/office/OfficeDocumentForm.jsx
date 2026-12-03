import React, { useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import toast from 'react-hot-toast';
import { officeApi } from '../../api/officeApi';
import SEOHead from '../../components/SEOHead';
import { BookingPageHeader } from '../../components/booking/BookingPageHeader';
import { HrError, HrLoading } from '../../components/hr/HrUi';
import { Field, OfficeScreen, Panel } from '../../components/office/OfficeUi';
import PeoplePicker from '../../components/office/PeoplePicker';
import { Button } from '../../components/ui/Button';
import { ACCEPTED_FILES, KIND_OPTIONS, areaClass, catalogOptionLabel, catalogTree, inputClass, officeError, storageOptionLabel, storageTree } from '../../utils/office';

const TEXT_FIELDS = ['title', 'documentNumber', 'bookId', 'senderUnit', 'senderDepartment', 'senderGroupId', 'senderDate', 'senderPhone', 'senderEmail', 'senderAddress', 'sourceNumber', 'note', 'content', 'issueDate', 'effectiveDate', 'expiryDate', 'typeId', 'storageId', 'groupId'];
const DATE_FIELDS = new Set(['senderDate', 'issueDate', 'effectiveDate', 'expiryDate']);

export default function OfficeDocumentForm() {
  const { id } = useParams();
  return <OfficeScreen><FormLoader key={id || 'new'} id={id} /></OfficeScreen>;
}

function FormLoader({ id }) {
  const config = useQuery({ queryKey: ['office', 'config'], queryFn: ({ signal }) => officeApi.config({ signal }) });
  const detail = useQuery({
    queryKey: ['office', 'document', id],
    queryFn: ({ signal }) => officeApi.detail(id, { signal }),
    enabled: Boolean(id),
    // Không tự tải lại khi đang sửa: phiên bản cũ sẽ được backend báo xung đột.
    staleTime: Infinity,
  });
  const failed = config.isError ? config : detail.isError ? detail : null;
  if (failed) return <HrError message={officeError(failed.error, 'Không tải được dữ liệu.')} onRetry={() => failed.refetch()} />;
  if (config.isLoading || (id && detail.isLoading)) return <HrLoading />;
  if (id && !detail.data.actions.edit) return <HrError message="Văn bản này không còn sửa được." />;
  return <DocumentForm config={config.data} document={detail.data} />;
}

function initialForm(document) {
  const people = (role) => (document?.participants || []).filter((row) => row.role === role && row.person).map((row) => row.person);
  return {
    ...Object.fromEntries(TEXT_FIELDS.map((field) => [field, document?.[field] || ''])),
    kind: document?.kind || 'INCOMING',
    urgent: document?.urgent || false,
    confidential: document?.confidential || false,
    notifyEmail: document?.notifyEmail ?? true,
    approver: document?.approver ? [document.approver] : [],
    recipients: people('RECIPIENT'),
    followers: people('FOLLOWER'),
  };
}

function toRequest(form, document) {
  const { approver, recipients, followers, ...rest } = form;
  const body = Object.fromEntries(Object.entries(rest).map(([key, value]) => [key, (DATE_FIELDS.has(key) || key === 'senderEmail') && !value ? null : value]));
  return {
    ...body,
    id: document?.id,
    rowVersion: document?.rowVersion,
    approverUserId: approver[0]?.id || null,
    recipientIds: recipients.map((person) => person.id),
    followerIds: followers.map((person) => person.id),
  };
}

function DocumentForm({ config, document }) {
  const navigate = useNavigate();
  const [form, setForm] = useState(() => initialForm(document));
  const [files, setFiles] = useState([]);
  const set = (field) => (value) => setForm((current) => ({ ...current, [field]: value }));
  const onInput = (field) => (event) => set(field)(event.target.type === 'checkbox' ? event.target.checked : event.target.value);
  const text = (field, props = {}) => <input className={inputClass} value={form[field]} onChange={onInput(field)} {...props} />;
  const date = (field) => text(field, { type: 'date' });

  const storages = storageTree(config.storages).filter((storage) => storage.manageable && (storage.active || storage.id === form.storageId));
  const catalog = (category, current) => config.catalogs.filter((item) => item.category === category && (item.active || item.id === current));
  const selectedType = config.catalogs.find((item) => item.id === form.typeId);
  // Mặc định tắt: chỉ loại có mẫu số mới hiện ô chọn sổ; còn lại giữ ô nhập tay như trước.
  const hasTemplate = Boolean(selectedType?.numberingTemplate) && !document;
  const books = (config.books || []).filter((book) => book.active && book.storageId === form.storageId
    && (!book.typeId || book.typeId === form.typeId));
  const forced = useQuery({
    queryKey: ['office', 'default-approver', form.storageId, form.typeId],
    queryFn: ({ signal }) => officeApi.defaultApprover({ storageId: form.storageId, typeId: form.typeId }, { signal }),
    enabled: Boolean(form.storageId && form.typeId),
  });

  const save = useMutation({
    mutationFn: async () => {
      const id = await officeApi.saveDocument(toRequest(form, document));
      let uploadError = null;
      if (files.length > 0) {
        try {
          await officeApi.upload(id, files);
        } catch (error) {
          // Bản nháp đã lưu: mở trang chi tiết để tải lại tệp thay vì tạo thêm bản nháp thứ hai.
          uploadError = officeError(error, 'Đã lưu văn bản nhưng không tải được tệp.');
        }
      }
      return { id, uploadError };
    },
    onSuccess: ({ id, uploadError }) => {
      if (uploadError) toast.error(`Đã lưu văn bản nhưng: ${uploadError}`); else toast.success('Đã lưu bản nháp');
      navigate(`/office/documents/${id}`, { replace: true });
    },
    onError: (error) => toast.error(officeError(error, 'Không lưu được văn bản.')),
  });

  return (
    <form className="w-full space-y-5" onSubmit={(event) => { event.preventDefault(); save.mutate(); }}>
      <SEOHead title="CFC Office | Soạn văn bản" />
      <BookingPageHeader eyebrow="Công văn" title={document ? 'Sửa văn bản' : 'Tạo văn bản'} description="Lưu bản nháp trước, kiểm tra lại rồi gửi duyệt ở trang chi tiết." />

      <Panel title="1. Phân loại">
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Kiểu văn bản *">
            <select className={inputClass} value={form.kind} onChange={onInput('kind')}>
              {KIND_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
            </select>
          </Field>
          <Field label="Loại văn bản *">
            <select className={inputClass} required value={form.typeId} onChange={onInput('typeId')}>
              <option value="">Chọn loại</option>
              {catalog('DOCUMENT_TYPE', form.typeId).map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
          </Field>
          <Field label="Kho văn bản *" hint={storages.length === 0 ? 'Bạn chưa được giao quản lý kho nào. Liên hệ quản trị Office.' : undefined}>
            <select className={inputClass} required value={form.storageId} onChange={onInput('storageId')}>
              <option value="">Chọn kho</option>
              {storages.map((storage) => <option key={storage.id} value={storage.id}>{storageOptionLabel(storage)}</option>)}
            </select>
          </Field>
          <Field label="Nhóm nội dung">
            <select className={inputClass} value={form.groupId} onChange={onInput('groupId')}>
              <option value="">Không chọn</option>
              {catalogTree(config.catalogs, 'CONTENT_GROUP').filter((item) => item.active || item.id === form.groupId)
                .map((item) => <option key={item.id} value={item.id}>{catalogOptionLabel(item)}</option>)}
            </select>
          </Field>
        </div>
      </Panel>

      <Panel title="2. Nội dung">
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Tiêu đề *" className="sm:col-span-2">{text('title', { required: true, maxLength: 500 })}</Field>
          {hasTemplate ? (
            <>
              <Field label="Sổ văn bản *" hint="Loại này đã bật đánh số tự động.">
                <select className={inputClass} required value={form.bookId} onChange={onInput('bookId')}>
                  <option value="">Chọn sổ</option>
                  {books.map((book) => <option key={book.id} value={book.id}>{book.name}</option>)}
                </select>
              </Field>
              {selectedType?.manualOverrideAllowed && (
                <Field label="Mã số tự chọn (tuỳ chọn)" hint="Để trống sẽ dùng số sinh ra từ sổ.">
                  {text('documentNumber', { maxLength: 100 })}
                </Field>
              )}
            </>
          ) : (
            <Field label="Mã số văn bản">{text('documentNumber', { maxLength: 100, placeholder: 'VD: 12/CV-TCHC' })}</Field>
          )}
          <Field label="Ngày ban hành" hint="Để trống sẽ lấy ngày được duyệt.">{date('issueDate')}</Field>
          <Field label="Ngày hiệu lực">{date('effectiveDate')}</Field>
          <Field label="Ngày hết hiệu lực">{date('expiryDate')}</Field>
          <Field label="Nội dung" className="sm:col-span-2"><textarea className={areaClass} rows={6} maxLength={15000} value={form.content} onChange={onInput('content')} /></Field>
          <Field label="Ghi chú" className="sm:col-span-2"><textarea className={areaClass} rows={2} maxLength={2000} value={form.note} onChange={onInput('note')} /></Field>
          <Field label="Tệp đính kèm" className="sm:col-span-2" hint="PDF, Word, Excel, PowerPoint, PNG, JPG. Tối đa 20 tệp, mỗi tệp 25 MB, tổng mỗi lần tải 100 MB.">
            <input type="file" multiple accept={ACCEPTED_FILES} className="block w-full text-sm" onChange={(event) => setFiles([...event.target.files])} />
          </Field>
          {document?.attachments.length > 0 && <p className="text-xs text-[var(--cfc-muted)] sm:col-span-2">Đã có {document.attachments.length} tệp. Gỡ tệp ở trang chi tiết.</p>}
        </div>
      </Panel>

      <Panel title="3. Được gửi từ">
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Đơn vị gửi">{text('senderUnit', { maxLength: 255 })}</Field>
          <Field label="Phòng ban">{text('senderDepartment', { maxLength: 255 })}</Field>
          <Field label="Gửi bởi" hint="Tag quản lý được, tuỳ chọn song song với ô Đơn vị gửi.">
            <select className={inputClass} value={form.senderGroupId} onChange={onInput('senderGroupId')}>
              <option value="">Không chọn</option>
              {catalog('SENDER_GROUP', form.senderGroupId).map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
          </Field>
          <Field label="Ngày gửi">{date('senderDate')}</Field>
          <Field label="Mã văn bản nguồn">{text('sourceNumber', { maxLength: 100 })}</Field>
          <Field label="Điện thoại">{text('senderPhone', { maxLength: 32, type: 'tel' })}</Field>
          <Field label="Email">{text('senderEmail', { maxLength: 255, type: 'email' })}</Field>
          <Field label="Địa chỉ" className="sm:col-span-2">{text('senderAddress', { maxLength: 500 })}</Field>
        </div>
      </Panel>

      <Panel title="4. Duyệt và người liên quan">
        <div className="space-y-4">
          <div className="space-y-1.5">
            <p className="text-sm font-medium">Người duyệt *</p>
            {forced.data?.approver ? (
              <p className="rounded-lg bg-slate-50 px-3 py-2.5 text-sm"><b>{forced.data.approver.fullName}</b> (người duyệt mặc định, không thay đổi được)</p>
            ) : (
              <PeoplePicker single label="Người duyệt" value={form.approver} onChange={set('approver')} placeholder="Chưa có người duyệt mặc định, hãy chọn" />
            )}
          </div>
          <div className="space-y-1.5"><p className="text-sm font-medium">Người nhận</p><PeoplePicker label="Người nhận" value={form.recipients} onChange={set('recipients')} /></div>
          <div className="space-y-1.5"><p className="text-sm font-medium">Người theo dõi</p><PeoplePicker label="Người theo dõi" value={form.followers} onChange={set('followers')} /></div>
          <p className="text-xs text-[var(--cfc-muted)]">Người nhận và người theo dõi chỉ thấy văn bản sau khi được duyệt ban hành.</p>
          <div className="flex flex-wrap gap-x-6 gap-y-3 text-sm">
            {[['urgent', 'Khẩn'], ['confidential', 'Bảo mật (chỉ người liên quan xem được)'], ['notifyEmail', 'Gửi thêm email']].map(([field, label]) => (
              <label key={field} className="inline-flex items-center gap-2"><input type="checkbox" className="h-4 w-4" checked={form[field]} onChange={onInput(field)} /> {label}</label>
            ))}
          </div>
        </div>
      </Panel>

      <div className="flex justify-end gap-2 pb-6">
        <Button type="button" variant="secondary" onClick={() => navigate(-1)}>Hủy</Button>
        <Button type="submit" disabled={save.isPending}>{save.isPending ? 'Đang lưu...' : 'Lưu bản nháp'}</Button>
      </div>
    </form>
  );
}
