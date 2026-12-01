import React, { useEffect, useRef, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { officeApi } from '../../api/officeApi';
import { areaClass } from '../../utils/office';
import { PersonOption } from './PeoplePicker';

const SEARCH_DELAY_MS = 250;
const MENTION_AT_CARET = /@([^@\n]{0,40})$/;

// Ô nhập có gắn tên bằng @. Danh sách người lấy từ lựa chọn, không phân tích chuỗi để đoán tên.
export default function MentionBox({ text, people, onChange, placeholder, rows = 3, label, maxLength }) {
  const ref = useRef(null);
  const [query, setQuery] = useState(null);
  const [keyword, setKeyword] = useState(null);

  useEffect(() => {
    const timer = setTimeout(() => setKeyword(query), SEARCH_DELAY_MS);
    return () => clearTimeout(timer);
  }, [query]);

  const search = useQuery({
    queryKey: ['office', 'users', keyword],
    queryFn: ({ signal }) => officeApi.users(keyword, { signal }),
    enabled: query !== null && keyword !== null,
  });

  const change = (event) => {
    const next = event.target.value;
    const match = next.slice(0, event.target.selectionStart).match(MENTION_AT_CARET);
    const finished = match && people.some((person) => match[1].startsWith(`${person.fullName} `));
    setQuery(match && !finished ? match[1].trim() : null);
    onChange({ text: next, people: people.filter((person) => next.includes(`@${person.fullName}`)) });
  };

  const pick = (person) => {
    const caret = ref.current.selectionStart;
    const before = text.slice(0, caret).replace(MENTION_AT_CARET, `@${person.fullName} `);
    onChange({
      text: before + text.slice(caret),
      people: people.some((item) => item.id === person.id) ? people : [...people, person],
    });
    setQuery(null);
    ref.current.focus();
  };

  return (
    <div className="relative">
      <textarea ref={ref} aria-label={label} className={areaClass} rows={rows} value={text} maxLength={maxLength} placeholder={placeholder} onChange={change} onBlur={() => setQuery(null)} />
      {query !== null && (search.data || []).length > 0 && (
        <ul className="absolute z-30 max-h-52 w-full overflow-y-auto rounded-lg border border-[var(--cfc-border)] bg-white py-1 shadow-lg">
          {search.data.map((person) => <PersonOption key={person.id} person={person} onPick={pick} />)}
        </ul>
      )}
      {people.length > 0 && <p className="mt-1 text-xs text-[var(--cfc-emerald-dark)]">Gắn: {people.map((person) => person.fullName).join(', ')}</p>}
    </div>
  );
}
