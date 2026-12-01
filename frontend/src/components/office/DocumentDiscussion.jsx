import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { officeApi } from '../../api/officeApi';
import { formatDate, formatDateTime, inputClass, officeError } from '../../utils/office';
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

export function DocumentTasks({ document, act, busy }) {
  const [task, setTask] = useState({ title: '', assignee: [], dueDate: '' });
  const { id, tasks, actions } = document;
  if (!actions.tag && tasks.length === 0) return null;
  const set = (field, value) => setTask((current) => ({ ...current, [field]: value }));
  const add = () => act(
    () => officeApi.addTask({ id, title: task.title.trim(), assigneeUserId: task.assignee[0].id, dueDate: task.dueDate || null }),
    'Đã giao việc',
    () => setTask({ title: '', assignee: [], dueDate: '' }),
  );
  return (
    <Panel title={`Công việc (${tasks.filter((row) => row.done).length}/${tasks.length})`}>
      <ul className="space-y-2">
        {tasks.map((row) => (
          <li key={row.id}>
            <label className="flex items-start gap-2 text-sm">
              <input type="checkbox" className="mt-1 h-4 w-4" checked={row.done} disabled={busy || !row.canToggle} onChange={(event) => act(() => officeApi.setTask({ id, taskId: row.id, done: event.target.checked }))} />
              <span><span className={row.done ? 'text-[var(--cfc-muted)] line-through' : ''}>{row.title}</span>
                <span className="block text-xs text-[var(--cfc-muted)]">{row.assignee?.fullName}{row.dueDate && ` · hạn ${formatDate(row.dueDate)}`}</span></span>
            </label>
          </li>
        ))}
      </ul>
      {actions.tag && (
        <div className="mt-4 space-y-2 border-t border-[var(--cfc-border)] pt-4">
          <input className={inputClass} aria-label="Tên công việc" placeholder="Giao việc mới" maxLength={500} value={task.title} onChange={(event) => set('title', event.target.value)} />
          <PeoplePicker single label="Người thực hiện" placeholder="Người thực hiện" value={task.assignee} onChange={(value) => set('assignee', value)} />
          <input type="date" className={inputClass} aria-label="Hạn hoàn thành" value={task.dueDate} onChange={(event) => set('dueDate', event.target.value)} />
          <Button size="sm" disabled={busy || !task.title.trim() || task.assignee.length === 0} onClick={add}>Giao việc</Button>
        </div>
      )}
    </Panel>
  );
}
