import React, { useState } from 'react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Surface } from '../ui/Surface';
import { officeStatus } from '../../utils/office';

// QueryClient riêng cho từng màn hình: đổi tài khoản không còn dữ liệu của người trước.
export function OfficeScreen({ children }) {
  const [client] = useState(() => new QueryClient({
    defaultOptions: { queries: { refetchOnWindowFocus: false, retry: 1 } },
  }));
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
}

export function Field({ label, hint, className = '', children }) {
  return (
    <label className={`block space-y-1.5 ${className}`}>
      <span className="text-sm font-medium text-[var(--cfc-ink)]">{label}</span>
      {children}
      {hint && <span className="block text-xs text-[var(--cfc-muted)]">{hint}</span>}
    </label>
  );
}

export function Panel({ title, actions, children }) {
  return (
    <Surface className="bg-white p-4 sm:p-5">
      {title && (
        <div className="mb-4 flex items-center justify-between gap-3">
          <h2 className="text-sm font-bold text-[var(--cfc-ink)]">{title}</h2>
          {actions}
        </div>
      )}
      {children}
    </Surface>
  );
}

export function StatusPill({ status }) {
  const { label, tone } = officeStatus(status);
  return <span className={`inline-flex whitespace-nowrap rounded-full px-2.5 py-0.5 text-xs font-semibold ${tone}`}>{label}</span>;
}

export function Flag({ tone = 'bg-red-50 text-red-700', children }) {
  return <span className={`inline-flex whitespace-nowrap rounded px-1.5 py-0.5 text-2xs font-bold ${tone}`}>{children}</span>;
}
