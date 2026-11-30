import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Plus } from 'lucide-react';
import toast from 'react-hot-toast';
import { officeApi } from '../../api/officeApi';
import { inputClass, officeError, storageOptionLabel, storageTree } from '../../utils/office';
import { HrDrawer, HrEmpty, HrError, HrLoading } from '../hr/HrUi';
import { Button } from '../ui/Button';
import { Field, Panel } from './OfficeUi';
import PeoplePicker from './PeoplePicker';

const CATEGORIES = [['DOCUMENT_TYPE', 'Loại văn bản'], ['CONTENT_GROUP', 'Nhóm nội dung']];

function useSave(mutationFn, key, onDone) {
  const client = useQueryClient();
  return useMutation({
    mutationFn,
    onSuccess: async () => {
      toast.success('Đã lưu');
      await client.invalidateQueries({ queryKey: ['office', key] });
      onDone?.();
    },
    onError: (error) => toast.error(officeError(error, 'Không lưu được.')),
  });
}

function ActiveBox({ checked, onChange }) {
  return <label className="flex items-center gap-2 text-sm"><input type="checkbox" className="h-4 w-4" checked={checked} onChange={(event) => onChange(event.target.checked)} /> Đang dùng</label>;
}

export function StorageSettings({ storages }) {
  // { mode: 'EDIT' | 'MEMBERS', item }
  const [open, setOpen] = useState(null);
  const close = () => setOpen(null);
  return (
    <Panel title="Kho văn bản" actions={<Button size="sm" onClick={() => setOpen({ mode: 'EDIT', item: null })}><Plus className="h-4 w-4" /> Thêm kho</Button>}>
      {storages.length === 0 && <HrEmpty title="Chưa có kho" description="VD: VP CFC, bên trong có Phòng Tổ chức." />}
      <ul className="divide-y divide-[var(--cfc-border)]">
        {storageTree(storages).map((storage) => (
          <li key={storage.id} className="flex items-center justify-between gap-2 py-2 text-sm">
            <span>{storageOptionLabel(storage)}</span>
            <span className="flex gap-1">
              <Button size="sm" variant="ghost" onClick={() => setOpen({ mode: 'MEMBERS', item: storage })}>Thành viên</Button>
              <Button size="sm" variant="ghost" onClick={() => setOpen({ mode: 'EDIT', item: storage })}>Sửa</Button>
            </span>
          </li>
        ))}
      </ul>
      <HrDrawer isOpen={open !== null} onClose={close} title={open?.mode === 'MEMBERS' ? `Thành viên: ${open.item.name}` : open?.item ? 'Sửa kho' : 'Thêm kho'}>
        {open?.mode === 'EDIT' && <StorageForm storage={open.item} storages={storages} onDone={close} />}
        {open?.mode === 'MEMBERS' && <MemberLoader storageId={open.item.id} onDone={close} />}
      </HrDrawer>
    </Panel>
  );
}

function StorageForm({ storage, storages, onDone }) {
  const [form, setForm] = useState({ name: storage?.name || '', parentId: storage?.parentId || '', active: storage?.active ?? true });
  const save = useSave(officeApi.saveStorage, 'config', onDone);
  const set = (field, value) => setForm((current) => ({ ...current, [field]: value }));
  return (
    <form className="space-y-4 p-5" onSubmit={(event) => { event.preventDefault(); save.mutate({ id: storage?.id, rowVersion: storage?.rowVersion, ...form }); }}>
      <Field label="Tên kho *"><input required maxLength={160} className={inputClass} value={form.name} onChange={(event) => set('name', event.target.value)} /></Field>
      <Field label="Thuộc kho">
        <select className={inputClass} value={form.parentId} onChange={(event) => set('parentId', event.target.value)}>
          <option value="">Kho gốc</option>
          {storageTree(storages).filter((item) => item.id !== storage?.id).map((item) => <option key={item.id} value={item.id}>{storageOptionLabel(item)}</option>)}
        </select>
      </Field>
      <ActiveBox checked={form.active} onChange={(value) => set('active', value)} />
      <Button type="submit" disabled={save.isPending}>Lưu kho</Button>
    </form>
  );
}

function MemberLoader({ storageId, onDone }) {
  const members = useQuery({ queryKey: ['office', 'members', storageId], queryFn: ({ signal }) => officeApi.members(storageId, { signal }), gcTime: 0, staleTime: Infinity });
  if (members.isLoading) return <HrLoading />;
  if (members.isError) return <HrError message={officeError(members.error)} onRetry={() => members.refetch()} />;
  return <MemberForm storageId={storageId} initial={members.data} onDone={onDone} />;
}

function MemberForm({ storageId, initial, onDone }) {
  const people = (level) => initial.filter((row) => row.accessLevel === level).map((row) => row.person);
  const [manage, setManage] = useState(() => people('MANAGE'));
  const [view, setView] = useState(() => people('VIEW'));
  const save = useSave(officeApi.saveMembers, 'members', onDone);
  const submit = () => {
    const managers = new Set(manage.map((person) => person.id));
    save.mutate({
      id: storageId,
      members: [
        ...manage.map((person) => ({ userId: person.id, accessLevel: 'MANAGE' })),
        ...view.filter((person) => !managers.has(person.id)).map((person) => ({ userId: person.id, accessLevel: 'VIEW' })),
      ],
    });
  };
  return (
    <div className="space-y-5 p-5">
      <p className="text-xs text-[var(--cfc-muted)]">Quyền áp dụng cho cả kho con. Người quản lý kho cần thêm quyền Văn thư trong Tài khoản & phân quyền mới soạn được.</p>
      <div className="space-y-1.5"><p className="text-sm font-medium">Quản lý (văn thư)</p><PeoplePicker label="Quản lý kho" value={manage} onChange={setManage} /></div>
      <div className="space-y-1.5"><p className="text-sm font-medium">Chỉ xem</p><PeoplePicker label="Người xem kho" value={view} onChange={setView} /></div>
      <Button disabled={save.isPending} onClick={submit}>Lưu thành viên</Button>
    </div>
  );
}

export function CatalogSettings({ catalogs }) {
  return <div className="grid gap-5 lg:grid-cols-2">{CATEGORIES.map(([category, title]) => <CatalogList key={category} category={category} title={title} items={catalogs.filter((item) => item.category === category)} />)}</div>;
}

function CatalogList({ category, title, items }) {
  const [name, setName] = useState('');
  const save = useSave(officeApi.saveCatalog, 'config');
  const add = (event) => {
    event.preventDefault();
    save.mutate({ category, name: name.trim(), active: true }, { onSuccess: () => setName('') });
  };
  // { item, name } của dòng đang đổi tên.
  const [editing, setEditing] = useState(null);
  const rename = (event) => {
    event.preventDefault();
    save.mutate({ ...editing.item, name: editing.name.trim() }, { onSuccess: () => setEditing(null) });
  };
  return (
    <Panel title={title}>
      <form className="mb-3 flex gap-2" onSubmit={add}>
        <input className={inputClass} aria-label={`Tên ${title}`} maxLength={160} placeholder={category === 'DOCUMENT_TYPE' ? 'VD: Công văn, Quyết định' : 'VD: Nhân sự, Tài chính'} value={name} onChange={(event) => setName(event.target.value)} />
        <Button type="submit" disabled={save.isPending || !name.trim()}>Thêm</Button>
      </form>
      <ul className="divide-y divide-[var(--cfc-border)]">
        {items.map((item) => (
          <li key={item.id} className="flex items-center justify-between gap-2 py-2 text-sm">
            {editing?.item.id === item.id ? (
              <form className="flex flex-1 gap-2" onSubmit={rename}>
                <input autoFocus className={inputClass} aria-label="Tên mới" maxLength={160} value={editing.name} onChange={(event) => setEditing({ item, name: event.target.value })} />
                <Button type="submit" size="sm" disabled={save.isPending || !editing.name.trim()}>Lưu</Button>
                <Button size="sm" type="button" variant="ghost" onClick={() => setEditing(null)}>Hủy</Button>
              </form>
            ) : (
              <>
                <span className={item.active ? '' : 'text-[var(--cfc-muted)] line-through'}>{item.name}</span>
                <span className="flex items-center gap-2">
                  <Button size="sm" variant="ghost" onClick={() => setEditing({ item, name: item.name })}>Đổi tên</Button>
                  <ActiveBox checked={item.active} onChange={(active) => save.mutate({ ...item, active })} />
                </span>
              </>
            )}
          </li>
        ))}
      </ul>
    </Panel>
  );
}

export function PolicySettings({ config }) {
  const policies = useQuery({ queryKey: ['office', 'policies'], queryFn: ({ signal }) => officeApi.policies({ signal }) });
  const initial = { storageId: '', typeId: '', approver: [] };
  const [form, setForm] = useState(initial);
  const save = useSave(officeApi.savePolicy, 'policies', () => setForm(initial));
  const set = (field, value) => setForm((current) => ({ ...current, [field]: value }));
  const types = config.catalogs.filter((item) => item.category === 'DOCUMENT_TYPE');
  const name = (items, id) => items.find((item) => item.id === id)?.name;
  return (
    <Panel title="Người duyệt mặc định">
      <p className="mb-4 text-sm text-[var(--cfc-muted)]">
        Chọn Tổng giám đốc ở dòng “Mọi kho, mọi loại” khi đã có tài khoản. Chưa cấu hình thì văn thư phải tự chọn người duyệt. Quy tắc cụ thể hơn được ưu tiên: kho + loại, kho, loại, rồi mặc định chung.
      </p>
      <div className="grid gap-3 md:grid-cols-[1fr_1fr_1.4fr_auto]">
        <select className={inputClass} aria-label="Kho áp dụng" value={form.storageId} onChange={(event) => set('storageId', event.target.value)}>
          <option value="">Mọi kho</option>
          {storageTree(config.storages).map((item) => <option key={item.id} value={item.id}>{storageOptionLabel(item)}</option>)}
        </select>
        <select className={inputClass} aria-label="Loại áp dụng" value={form.typeId} onChange={(event) => set('typeId', event.target.value)}>
          <option value="">Mọi loại</option>
          {types.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
        </select>
        <PeoplePicker single label="Người duyệt mặc định" placeholder="Người duyệt" value={form.approver} onChange={(value) => set('approver', value)} />
        <Button disabled={save.isPending || form.approver.length === 0} onClick={() => save.mutate({ storageId: form.storageId || null, typeId: form.typeId || null, approverUserId: form.approver[0].id })}>Lưu</Button>
      </div>
      {policies.isLoading && <HrLoading />}
      {policies.isError && <HrError message={officeError(policies.error)} onRetry={() => policies.refetch()} />}
      <ul className="mt-4 divide-y divide-[var(--cfc-border)]">
        {(policies.data || []).map((row) => (
          <li key={row.id} className="flex items-center justify-between gap-2 py-2 text-sm">
            <span>{name(config.storages, row.storageId) || 'Mọi kho'} · {name(types, row.typeId) || 'Mọi loại'} → <b>{row.approver?.fullName || 'Tài khoản đã xóa'}</b></span>
            <Button size="sm" variant="ghost" disabled={save.isPending} onClick={() => save.mutate({ storageId: row.storageId, typeId: row.typeId, approverUserId: null })}>Bỏ</Button>
          </li>
        ))}
      </ul>
    </Panel>
  );
}
