import React, { useState } from 'react';
import { Check, Send, Undo2, X } from 'lucide-react';
import { officeApi } from '../../api/officeApi';
import { Button } from '../ui/Button';
import { Panel } from './OfficeUi';

const COMMENT_LIMIT = 1500;

// Gửi duyệt, duyệt/từ chối (ý kiến duyệt chỉ là bình luận, không gắn người), rút lại và thu hồi.
export default function DecisionPanel({ document, act, busy }) {
  const { actions, id, rowVersion } = document;
  const [comment, setComment] = useState('');
  const [revoking, setRevoking] = useState(false);
  if (!actions.submit && !actions.withdraw && !actions.decide && !actions.revoke) return null;

  const send = (action, message, body = {}) => act(
    () => officeApi.act({ id, action, rowVersion, ...body }),
    message,
    () => { setComment(''); setRevoking(false); },
  );
  const reason = comment.trim();
  return (
    <Panel title={actions.decide ? 'Văn bản đang chờ bạn duyệt' : 'Thao tác'}>
      {(actions.decide || revoking) && (
        <div className="mb-3">
          <CommentBox
            value={comment}
            onChange={setComment}
            label={actions.decide ? 'Ý kiến duyệt' : 'Lý do thu hồi'}
            placeholder={actions.decide ? 'Ý kiến duyệt (hiển thị trong thảo luận; bắt buộc nhập lý do nếu từ chối)' : 'Lý do thu hồi'}
          />
        </div>
      )}
      <div className="flex flex-wrap gap-2">
        {actions.submit && <Button disabled={busy} onClick={() => send('submit', 'Đã gửi duyệt')}><Send className="h-4 w-4" /> Gửi duyệt</Button>}
        {actions.decide && (
          <>
            <Button variant="success" disabled={busy} onClick={() => send('approve', 'Đã duyệt và ban hành', { comment: reason })}><Check className="h-4 w-4" /> Duyệt và ban hành</Button>
            <Button variant="danger" disabled={busy || !reason} onClick={() => send('reject', 'Đã từ chối', { comment: reason })}><X className="h-4 w-4" /> Từ chối</Button>
          </>
        )}
        {actions.withdraw && <Button variant="secondary" disabled={busy} onClick={() => send('withdraw', 'Đã rút lại')}><Undo2 className="h-4 w-4" /> Rút lại để sửa</Button>}
        {actions.revoke && !revoking && <Button variant="secondary" disabled={busy} onClick={() => setRevoking(true)}>Thu hồi văn bản</Button>}
        {actions.revoke && revoking && (
          <>
            <Button variant="danger" disabled={busy || !reason} onClick={() => send('revoke', 'Đã thu hồi', { comment: reason })}>Xác nhận thu hồi</Button>
            <Button variant="ghost" onClick={() => setRevoking(false)}>Hủy</Button>
          </>
        )}
      </div>
    </Panel>
  );
}

function CommentBox({ value, onChange, label, placeholder }) {
  return <textarea className="w-full rounded-lg border border-[var(--cfc-border)] px-3 py-2 text-sm" rows={3} maxLength={COMMENT_LIMIT} aria-label={label} placeholder={placeholder} value={value} onChange={(event) => onChange(event.target.value)} />;
}
