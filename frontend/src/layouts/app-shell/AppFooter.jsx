import React from 'react';
import { MapPin, Phone, Mail } from 'lucide-react';

export function AppFooter() {
  return (
    <footer className="mt-auto hidden border-t border-[var(--cfc-border)] bg-[var(--cfc-mist)] md:block">
      <div className="mx-auto max-w-[1664px] px-6 xl:px-8">
        <div className="flex items-center justify-between gap-4 py-5">
          <div className="flex min-w-0 items-center gap-3">
            <img src="/logo2.png" alt="" className="h-9 w-11 shrink-0 object-contain" />
            <div className="min-w-0">
              <p className="truncate text-xs font-semibold text-[var(--cfc-ink)]">CFC Cò Bay</p>
              <p className="mt-0.5 truncate text-2xs text-[var(--cfc-muted)]">Phân bón & Hóa chất Cần Thơ</p>
            </div>
          </div>
          <div className="hidden items-center gap-5 text-2xs text-[var(--cfc-muted)] lg:flex">
            <span className="inline-flex items-center gap-1.5"><MapPin className="h-3 w-3 text-[var(--cfc-emerald-dark)]" /> TP. Cần Thơ</span>
            <span className="inline-flex items-center gap-1.5"><Phone className="h-3 w-3 text-[var(--cfc-emerald-dark)]" /> 1900 5307</span>
            <span className="inline-flex items-center gap-1.5"><Mail className="h-3 w-3 text-[var(--cfc-emerald-dark)]" /> info@cfccobay.com</span>
          </div>
        </div>
        <div className="flex items-center justify-between border-t border-[var(--cfc-border)] py-3 text-2xs text-[var(--cfc-muted)]">
          <span>© {new Date().getFullYear()} CFC Cò Bay. Hệ thống vận hành nội bộ.</span>
          <span className="hidden sm:block">Phát triển bởi Nguyễn Trung Thuận</span>
        </div>
      </div>
    </footer>
  );
}
