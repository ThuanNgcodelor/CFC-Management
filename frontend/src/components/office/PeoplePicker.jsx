import React, { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { X } from 'lucide-react';
import { officeApi } from '../../api/officeApi';
import { inputClass } from '../../utils/office';

const SEARCH_DELAY_MS = 300;

// Chọn người đã được cấp Office. `single` = chỉ một người.
export default function PeoplePicker({ value, onChange, single = false, placeholder = 'Gõ tên hoặc email để tìm', label }) {
  const [text, setText] = useState('');
  const [keyword, setKeyword] = useState('');
  const [open, setOpen] = useState(false);

  useEffect(() => {
    const timer = setTimeout(() => setKeyword(text.trim()), SEARCH_DELAY_MS);
    return () => clearTimeout(timer);
  }, [text]);

  const search = useQuery({
    queryKey: ['office', 'users', keyword],
    queryFn: ({ signal }) => officeApi.users(keyword, { signal }),
    enabled: open,
  });
  const chosen = new Set(value.map((person) => person.id));
  const options = (search.data || []).filter((person) => !chosen.has(person.id));

  const add = (person) => {
    onChange(single ? [person] : [...value, person]);
    setText('');
    setOpen(false);
  };

  return (
    <div className="relative" onBlur={(event) => { if (!event.currentTarget.contains(event.relatedTarget)) setOpen(false); }}>
      {value.length > 0 && (
        <div className="mb-2 flex flex-wrap gap-1.5">
          {value.map((person) => (
            <span key={person.id} className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-1 text-xs font-semibold text-[var(--cfc-emerald-dark)]">
              {person.fullName}
              <button type="button" aria-label={`Bỏ ${person.fullName}`} onClick={() => onChange(value.filter((item) => item.id !== person.id))}>
                <X className="h-3.5 w-3.5" />
              </button>
            </span>
          ))}
        </div>
      )}
      {!(single && value.length > 0) && (
        <input
          className={inputClass}
          aria-label={label}
          value={text}
          placeholder={placeholder}
          onFocus={() => setOpen(true)}
          onChange={(event) => { setText(event.target.value); setOpen(true); }}
        />
      )}
      {open && !(single && value.length > 0) && (
        <ul className="absolute z-30 mt-1 max-h-60 w-full overflow-y-auto rounded-lg border border-[var(--cfc-border)] bg-white py-1 shadow-lg">
          {search.isLoading && <li className="px-3 py-2 text-xs text-[var(--cfc-muted)]">Đang tìm...</li>}
          {search.isError && <li className="px-3 py-2 text-xs text-red-600">Không tìm được người dùng.</li>}
          {search.isSuccess && options.length === 0 && <li className="px-3 py-2 text-xs text-[var(--cfc-muted)]">Không có ai phù hợp đã được cấp Office.</li>}
          {options.map((person) => <PersonOption key={person.id} person={person} onPick={add} />)}
        </ul>
      )}
    </div>
  );
}

export function PersonOption({ person, onPick }) {
  return (
    <li>
      <button type="button" className="block w-full px-3 py-2 text-left hover:bg-slate-50" onMouseDown={(event) => event.preventDefault()} onClick={() => onPick(person)}>
        <span className="block text-sm font-medium text-[var(--cfc-ink)]">{person.fullName}</span>
        <span className="block text-xs text-[var(--cfc-muted)]">{[person.jobPosition, person.email].filter(Boolean).join(' · ')}</span>
      </button>
    </li>
  );
}
