import React from 'react';
import { Grid2X2, House } from 'lucide-react';
import { NotificationMenu } from './NotificationMenu';
import { UserMenu } from './UserMenu';

export function AppTopBar({
  appTitle,
  showNotifications = false,
  pageTitle,
  user,
  navigate,
  onLogout,
  onOpenMore,
  hasMoreItems,
}) {
  return (
    <>
      <header className="hidden h-[var(--cfc-topbar-height)] shrink-0 items-center justify-between border-b border-[var(--cfc-border)] bg-white px-6 md:flex xl:px-8">
        <div className="flex min-w-0 items-center gap-3">
          <button
            type="button"
            onClick={() => navigate('/')}
            className="inline-flex h-10 shrink-0 items-center gap-2 rounded-lg border border-[var(--cfc-border)] bg-white px-3 text-sm font-semibold text-[var(--cfc-ink)] transition hover:border-[var(--cfc-emerald)] hover:text-[var(--cfc-emerald-dark)]"
            aria-label="Về trang chủ ứng dụng"
          >
            <House className="h-4 w-4" /> Trang chủ
          </button>
          <div className="min-w-0">
            <p className="text-2xs font-bold uppercase tracking-[0.16em] text-[var(--cfc-emerald-dark)]">{appTitle}</p>
            <p className="mt-1 truncate text-sm font-semibold text-[var(--cfc-ink)]">{pageTitle}</p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          {showNotifications && <NotificationMenu navigate={navigate} />}
          <UserMenu user={user} navigate={navigate} onLogout={onLogout} />
        </div>
      </header>

      <header className="cfc-safe-top shrink-0 bg-[var(--cfc-navy)] text-white md:hidden">
        <div className="flex h-[var(--cfc-mobile-bar-height)] items-center gap-2 px-3">
          <button type="button" onClick={() => navigate('/')} aria-label="Về trang chủ ứng dụng" className="flex h-11 w-11 shrink-0 items-center justify-center rounded-lg bg-white/10 text-white">
            <House className="h-5 w-5" />
          </button>
          <h1 className="min-w-0 flex-1 truncate text-base font-bold">{pageTitle}</h1>
          {showNotifications && <NotificationMenu navigate={navigate} dark />}
          {hasMoreItems && (
            <button
              type="button"
              onClick={onOpenMore}
              className="flex h-11 w-11 items-center justify-center rounded-lg text-white/80 hover:bg-white/10 hover:text-white"
              aria-label="Mở thêm chức năng"
            >
              <Grid2X2 className="h-5 w-5" />
            </button>
          )}
          <UserMenu user={user} navigate={navigate} onLogout={onLogout} mobile dark />
        </div>
      </header>
    </>
  );
}
