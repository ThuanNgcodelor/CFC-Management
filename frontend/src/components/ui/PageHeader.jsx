import React from 'react';

// Khuôn tiêu đề duy nhất cho mọi trang: nhãn nhóm, tiêu đề, mô tả, nút thao tác.
export function PageHeader({ eyebrow, title, description, actions, leading, className = '' }) {
  return (
    <header className={`flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between ${className}`}>
      <div className="flex min-w-0 items-start gap-3">
        {leading}
        <div className="min-w-0">
          {eyebrow && <p className="text-2xs font-bold uppercase tracking-[0.14em] text-[var(--cfc-emerald-dark)]">{eyebrow}</p>}
          <h1 className="mt-1 break-words text-2xl font-bold tracking-tight text-[var(--cfc-ink)]">{title}</h1>
          {description && <p className="mt-1.5 max-w-3xl text-sm leading-6 text-[var(--cfc-muted)]">{description}</p>}
        </div>
      </div>
      {actions && <div className="flex w-full shrink-0 flex-wrap gap-2 sm:w-auto">{actions}</div>}
    </header>
  );
}
