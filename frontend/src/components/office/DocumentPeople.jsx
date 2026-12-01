import React, { useState } from 'react';
import { officeApi } from '../../api/officeApi';
import { EVENT_LABELS, ROLE_LABELS, formatDateTime, inputClass } from '../../utils/office';
import { Button } from '../ui/Button';
import PeoplePicker from './PeoplePicker';
import { Panel } from './OfficeUi';

const SOURCE_NOTES = { APPROVAL_MENTION: 'giao khi duyệt', TASK: 'giao việc' };

export function DocumentPeople({ document, act, busy }) {
  const [people, setPeople] = useState([]);
  const [role, setRole] = useState('RECIPIENT');
  const groups = Object.keys(ROLE_LABELS)
    .map((key) => [key, document.participants.filter((row) => row.role === key && row.person)])
    .filter(([, rows]) => rows.length > 0);
  const add = () => act(
    () => officeApi.addPeople({ id: document.id, role, userIds: people.map((person) => person.id) }),
    'Đã gắn người',
    () => setPeople([]),
  );
  return (
    <Panel title="Người liên quan">
      <dl className="space-y-3">
        {groups.map(([key, rows]) => (
          <div key={key}>
            <dt className="text-xs text-[var(--cfc-muted)]">{ROLE_LABELS[key]}</dt>
            <dd className="text-sm">{rows.map((row) => row.person.fullName + (SOURCE_NOTES[row.source] ? ` (${SOURCE_NOTES[row.source]})` : '')).join(', ')}</dd>
          </div>
        ))}
      </dl>
      {document.actions.tag && (
        <div className="mt-4 space-y-2 border-t border-[var(--cfc-border)] pt-4">
          <select className={inputClass} aria-label="Vai trò" value={role} onChange={(event) => setRole(event.target.value)}>
            <option value="RECIPIENT">Thêm người nhận</option>
            <option value="FOLLOWER">Thêm người theo dõi</option>
          </select>
          <PeoplePicker label="Người cần gắn" value={people} onChange={setPeople} />
          <Button size="sm" disabled={busy || people.length === 0} onClick={add}>Gắn vào văn bản</Button>
        </div>
      )}
    </Panel>
  );
}

export function DocumentHistory({ document }) {
  const [tab, setTab] = useState('EVENTS');
  return (
    <Panel>
      <div className="mb-3 flex gap-4 text-sm font-semibold" role="tablist">
        {[['EVENTS', 'Lịch sử'], ['VIEWS', `Đã xem (${document.viewers.length})`]].map(([key, label]) => (
          <button key={key} type="button" role="tab" aria-selected={tab === key} className={tab === key ? 'text-[var(--cfc-emerald-dark)]' : 'text-[var(--cfc-muted)]'} onClick={() => setTab(key)}>{label}</button>
        ))}
      </div>
      <ul className="max-h-96 space-y-3 overflow-y-auto text-sm">
        {tab === 'EVENTS' && document.events.map((event, index) => (
          <li key={`${event.createdAt}-${event.action}-${index}`}>
            <p>
              <b>{event.actor?.fullName || 'Tài khoản đã xóa'}</b> {EVENT_LABELS[event.action] || event.action}
              {event.onBehalfOf && <> <span className="font-semibold text-violet-700">thay {event.onBehalfOf.fullName}</span></>}
            </p>
            {event.detail && <p className="whitespace-pre-wrap break-words text-[var(--cfc-muted)]">{event.detail}</p>}
            <p className="text-xs text-[var(--cfc-muted)]">{formatDateTime(event.createdAt)}</p>
          </li>
        ))}
        {tab === 'VIEWS' && document.viewers.map((view) => (
          <li key={view.person?.id || view.firstViewedAt} className="flex justify-between gap-3">
            <span>{view.person?.fullName || 'Tài khoản đã xóa'}</span>
            <span className="text-xs text-[var(--cfc-muted)]">{formatDateTime(view.lastViewedAt)}</span>
          </li>
        ))}
      </ul>
    </Panel>
  );
}
