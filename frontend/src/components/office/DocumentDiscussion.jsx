import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { officeApi } from '../../api/officeApi';
import {
  TASK_PRIORITY_OPTIONS, TASK_STATUS_LABELS, areaClass, formatDate, formatDateTime, inputClass, officeError,
  taskPriorityLabel,
} from '../../utils/office';
import { HrError, HrLoading, HrPagination } from '../hr/HrUi';
import { Button } from '../ui/Button';
import MentionBox from './MentionBox';
import PeoplePicker from './PeoplePicker';
import { Panel } from './OfficeUi';

const PAGE_SIZE = 20;
const EMPTY = { text: '', people: [] };

export function DocumentComments({ documentId }) {
  const client = useQueryClient();
  const [page, setPage] = useState(0);
  const [draft, setDraft] = useState(EMPTY);
  const key = ['office', 'comments', documentId];
  const list = useQuery({
    queryKey: [...key, page],
    queryFn: ({ signal }) => officeApi.comments(documentId, { page, size: PAGE_SIZE }, { signal }),
  });
  const add = useMutation({
    mutationFn: () => officeApi.addComment({ id: documentId, body: draft.text.trim(), mentionUserIds: draft.people.map((person) => person.id) }),
    onSuccess: async () => {
      setDraft(EMPTY);
      setPage(0);
      await client.invalidateQueries({ queryKey: key });
    },
    onError: (error) => toast.error(officeError(error)),
  });
  return (
    <Panel title={`Thảo luận${list.data ? ` (${list.data.totalElements})` : ''}`}>
      <MentionBox label="Thảo luận" text={draft.text} people={draft.people} onChange={setDraft} rows={2} maxLength={4000} placeholder="Viết thảo luận, gõ @tên để nhắc người đã được xem văn bản" />
      <div className="mt-2 flex justify-end"><Button size="sm" disabled={add.isPending || !draft.text.trim()} onClick={() => add.mutate()}>Gửi</Button></div>
      {list.isLoading && <HrLoading label="Đang tải thảo luận..." />}
      {list.isError && <HrError message={officeError(list.error, 'Không tải được thảo luận.')} onRetry={() => list.refetch()} />}
      <ul className="mt-3 space-y-4">
        {(list.data?.content || []).map((comment) => (
          <li key={comment.id}>
            <p className="text-sm"><b>{comment.author?.fullName || 'Tài khoản đã xóa'}</b> <span className="ml-1 text-xs text-[var(--cfc-muted)]">{formatDateTime(comment.createdAt)}</span></p>
            <p className="whitespace-pre-wrap break-words text-sm leading-6">{comment.body}</p>
          </li>
        ))}
      </ul>
      {list.data?.totalPages > 1 && <div className="mt-4"><HrPagination page={page} totalPages={list.data.totalPages} totalElements={list.data.totalElements} loading={list.isFetching} onPageChange={setPage} /></div>}
    </Panel>
  );
}

// title = null nghĩa là chưa tự nhập: dùng tiêu đề (hoặc mã số) của văn bản làm tên công việc mặc định.
const EMPTY_TASK = { title: null, assignee: [], dueDate: '', priority: 'MEDIUM', departmentId: '', startDate: '', progressPercent: '0', note: '' };

function TaskRow({ id, row, act, busy, departments }) {
  const [editing, setEditing] = useState(null);
  const options = departments.filter((item) => item.active || item.id === row.departmentId);
  const startEdit = () => setEditing({ priority: row.priority, departmentId: row.departmentId || '', startDate: row.startDate || '', dueDate: row.dueDate || '', progressPercent: String(row.progressPercent), note: row.note || '' });
  const save = () => act(
    () => officeApi.updateTask({ id, taskId: row.id, rowVersion: row.rowVersion, priority: editing.priority,
      departmentId: editing.departmentId || null, startDate: editing.startDate || null, dueDate: editing.dueDate || null,
      progressPercent: Number(editing.progressPercent) || 0, note: editing.note.trim() || null }),
    'Đã cập nhật công việc',
    () => setEditing(null),
  );
  return (
    <li className="space-y-1.5">
      <label className="flex items-start gap-2 text-sm">
        <input type="checkbox" className="mt-1 h-4 w-4" checked={row.done} disabled={busy || !row.canToggle} onChange={(event) => act(() => officeApi.setTask({ id, taskId: row.id, done: event.target.checked }))} />
        <span className="min-w-0 flex-1">
          <span className={row.done ? 'text-[var(--cfc-muted)] line-through' : ''}>{row.title}</span>
          <span className="block text-xs text-[var(--cfc-muted)]">
            {row.assignee?.fullName}{row.departmentName && ` · ${row.departmentName}`}{row.dueDate && ` · hạn ${formatDate(row.dueDate)}`}
            {' · '}{taskPriorityLabel(row.priority)} · {TASK_STATUS_LABELS[row.status] || row.status} ({row.progressPercent}%)
          </span>
          {row.note && <span className="block text-xs text-[var(--cfc-muted)]">Ghi chú: {row.note}</span>}
        </span>
        {row.canToggle && !editing && <Button size="sm" variant="ghost" onClick={startEdit}>Sửa</Button>}
      </label>
      {editing && (
        <div className="ml-6 space-y-2 rounded-lg border border-[var(--cfc-border)] p-3">
          <div className="grid grid-cols-2 gap-2">
            <select className={inputClass} aria-label="Mức ưu tiên" value={editing.priority} onChange={(event) => setEditing({ ...editing, priority: event.target.value })}>
              {TASK_PRIORITY_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
            </select>
            <select className={inputClass} aria-label="Phòng ban phụ trách" value={editing.departmentId} onChange={(event) => setEditing({ ...editing, departmentId: event.target.value })}>
              <option value="">Không gắn phòng ban</option>
              {options.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
            <input type="date" className={inputClass} aria-label="Ngày bắt đầu" value={editing.startDate} onChange={(event) => setEditing({ ...editing, startDate: event.target.value })} />
            <input type="date" className={inputClass} aria-label="Hạn hoàn thành" value={editing.dueDate} onChange={(event) => setEditing({ ...editing, dueDate: event.target.value })} />
            <label className="col-span-2 flex items-center gap-2 text-xs text-[var(--cfc-muted)]">Tiến độ
              <input type="number" min={0} max={100} className={`${inputClass} w-24`} aria-label="Tiến độ %" value={editing.progressPercent} onChange={(event) => setEditing({ ...editing, progressPercent: event.target.value })} />%
            </label>
          </div>
          <textarea className={areaClass} rows={2} maxLength={2000} aria-label="Ghi chú" placeholder="Ghi chú" value={editing.note} onChange={(event) => setEditing({ ...editing, note: event.target.value })} />
          <div className="flex justify-end gap-2">
            <Button size="sm" variant="ghost" type="button" onClick={() => setEditing(null)}>Hủy</Button>
            <Button size="sm" disabled={busy} onClick={save}>Lưu</Button>
          </div>
        </div>
      )}
    </li>
  );
}

export function DocumentTasks({ document, act, busy }) {
  const [task, setTask] = useState(EMPTY_TASK);
  const { id, tasks, actions } = document;
  const departments = useQuery({ queryKey: ['office', 'config'], queryFn: ({ signal }) => officeApi.config({ signal }) });
  if (!actions.tag && tasks.length === 0) return null;
  const set = (field, value) => setTask((current) => ({ ...current, [field]: value }));
  const add = () => act(
    () => officeApi.addTask({ id, title: title.trim(), assigneeUserId: task.assignee[0].id, dueDate: task.dueDate || null,
      priority: task.priority, departmentId: task.departmentId || null, startDate: task.startDate || null,
      progressPercent: Number(task.progressPercent) || 0, note: task.note.trim() || null }),
    'Đã giao việc',
    () => setTask(EMPTY_TASK),
  );
  const allDepartments = (departments.data?.catalogs || []).filter((item) => item.category === 'DEPARTMENT_IN_CHARGE');
  const departmentOptions = allDepartments.filter((item) => item.active);
  const title = task.title ?? (document.title || document.documentNumber || '').slice(0, 500);
  // Chọn người là trưởng của một phòng ban phụ trách thì tự gắn phòng ban đó (nếu chưa chọn phòng khác).
  const pickAssignee = (value) => setTask((current) => {
    const own = !current.departmentId && value[0] ? departmentOptions.find((item) => item.head?.id === value[0].id) : null;
    return { ...current, assignee: value, departmentId: own ? own.id : current.departmentId };
  });
  return (
    <Panel title={`Công việc (${tasks.filter((row) => row.done).length}/${tasks.length})`}>
      <ul className="space-y-2">
        {tasks.map((row) => <TaskRow key={row.id} id={id} row={row} act={act} busy={busy} departments={allDepartments} />)}
      </ul>
      {actions.tag && (
        <div className="mt-4 space-y-2 border-t border-[var(--cfc-border)] pt-4">
          <input className={inputClass} aria-label="Tên công việc" placeholder="Giao việc mới" maxLength={500} value={title} onChange={(event) => set('title', event.target.value)} />
          <PeoplePicker single label="Người thực hiện" placeholder="Người thực hiện" value={task.assignee} onChange={pickAssignee} />
          <div className="grid grid-cols-2 gap-2">
            <select className={inputClass} aria-label="Mức ưu tiên" value={task.priority} onChange={(event) => set('priority', event.target.value)}>
              {TASK_PRIORITY_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
            </select>
            <select className={inputClass} aria-label="Phòng ban phụ trách" value={task.departmentId} onChange={(event) => set('departmentId', event.target.value)}>
              <option value="">Không gắn phòng ban</option>
              {departmentOptions.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
            </select>
            <input type="date" className={inputClass} aria-label="Ngày bắt đầu" value={task.startDate} onChange={(event) => set('startDate', event.target.value)} />
            <input type="date" className={inputClass} aria-label="Hạn hoàn thành" value={task.dueDate} onChange={(event) => set('dueDate', event.target.value)} />
          </div>
          <Button size="sm" disabled={busy || !title.trim() || task.assignee.length === 0} onClick={add}>Giao việc</Button>
          {task.assignee.length === 0 && <p className="text-xs text-[var(--cfc-muted)]">Chọn người thực hiện để giao việc.</p>}
        </div>
      )}
    </Panel>
  );
}
