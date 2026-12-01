import React from 'react';

// Nét mảnh màu thương hiệu, mảng tô nhạt tạo chiều sâu; nền ô do AppTile quyết định.
function IconBase({ soft, children }) {
  return (
    <svg viewBox="0 0 32 32" className="h-8 w-8" fill="none" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <g fill="currentColor" stroke="none" opacity=".14">{soft}</g>
      {children}
    </svg>
  );
}

export function PeopleIcon() {
  return (
    <IconBase soft={<><circle cx="13" cy="10.500" r="4.500" /><path d="M4 26c0-5.500 3.800-8.500 9-8.500s9 3 9 8.500Z" /></>}>
      <circle cx="13" cy="10.500" r="4.500" />
      <path d="M4 26c0-5.500 3.800-8.500 9-8.500s9 3 9 8.500" />
      <path d="M20.500 6.500a4.200 4.200 0 0 1 0 8M23.500 18.500c2.800.9 4.500 3.500 4.500 7" />
    </IconBase>
  );
}

export function CalendarIcon() {
  return (
    <IconBase soft={<path d="M5 11a4 4 0 0 1 4-4h14a4 4 0 0 1 4 4v2H5Z" />}>
      <rect x="5" y="7" width="22" height="20" rx="4" />
      <path d="M11 4v5.500M21 4v5.500M5 13h22M12.500 20l2.700 2.700 5-5" />
    </IconBase>
  );
}

export function DocumentIcon() {
  return (
    <IconBase soft={<path d="M19 4v4a3 3 0 0 0 3 3h4Z" />}>
      <path d="M19 4H9.500A3.500 3.500 0 0 0 6 7.500v17A3.500 3.500 0 0 0 9.500 28h13a3.500 3.500 0 0 0 3.500-3.500V11Z" />
      <path d="M19 4v4a3 3 0 0 0 3 3h4M11 16.500h10M11 21.500h6.500" />
    </IconBase>
  );
}

export function ShieldIcon() {
  return (
    <IconBase soft={<path d="M16 4c3.400 2.300 6.500 3.400 10.500 3.700V15c0 6.200-3.900 10.500-10.500 13Z" />}>
      <path d="M16 4c3.400 2.300 6.500 3.400 10.500 3.700V15c0 6.200-3.900 10.500-10.500 13C9.400 25.500 5.500 21.200 5.500 15V7.700C9.500 7.400 12.600 6.300 16 4Z" />
      <path d="m11.500 15.500 3.300 3.300 5.700-6" />
    </IconBase>
  );
}
