import React, { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowRight,
  Search,
} from 'lucide-react';
import { authApi } from '../../api/authApi';
import { userApi } from '../../api/userApi';
import SEOHead from '../../components/SEOHead';
import { AppFooter } from '../../layouts/app-shell/AppFooter';

import { NotificationMenu } from '../../layouts/app-shell/NotificationMenu';
import { UserMenu } from '../../layouts/app-shell/UserMenu';
import { APP_BOOKING, APP_HR, APP_OFFICE, hasApp } from '../../utils/appAccess';
import { CalendarIcon, DocumentIcon, PeopleIcon, ShieldIcon } from './AppIcons';
import { DigitalField } from './DigitalField';

const CATEGORIES = [
  { key: 'ALL', label: 'Tất cả ứng dụng' },
  { key: 'WORK', label: 'Công việc' },
  { key: 'HRM', label: 'Nhân sự' },
  { key: 'PLATFORM', label: 'Quản trị' },
];

// Danh mục ô ứng dụng. `visible` quyết định ai thấy ô; backend vẫn chặn API nếu không có quyền.
const LAUNCHER_APPS = [
  {
    key: APP_HR,
    name: 'CFC Nhân sự',
    subtitle: 'Hồ sơ, chấm công, lương',
    path: '/manager/hr',
    category: 'HRM',
    icon: PeopleIcon,
    visible: (user) => hasApp(user, APP_HR),
  },
  {
    key: APP_BOOKING,
    name: 'CFC Booking',
    subtitle: 'Đặt phòng họp và xe',
    path: '/booking',
    category: 'WORK',
    icon: CalendarIcon,
    visible: (user) => hasApp(user, APP_BOOKING),
  },
  {
    key: APP_OFFICE,
    name: 'CFC Office',
    subtitle: 'Công văn và văn bản',
    path: '/office',
    category: 'WORK',
    icon: DocumentIcon,
    visible: (user) => hasApp(user, APP_OFFICE),
  },
  {
    key: 'ADMIN',
    name: 'Quản trị hệ thống',
    subtitle: 'Tài khoản và phân quyền',
    path: '/admin/users',
    category: 'PLATFORM',
    icon: ShieldIcon,
    visible: (user) => user?.role === 'ADMIN',
  },
];

const CONTAINER = 'mx-auto w-full max-w-[1360px] px-4 sm:px-6';

const GRID = 'col-start-1 row-start-1 grid content-start gap-4 sm:grid-cols-2';

function today() {
  return new Intl.DateTimeFormat('vi-VN', { weekday: 'long', day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date());
}

function normalize(text) {
  return text.normalize('NFD').replace(/[̀-ͯ]/g, '').replace(/đ/g, 'd').toLowerCase();
}

export default function AppHome() {
  const navigate = useNavigate();
  const [user, setUser] = useState(() => authApi.getUser() || {});
  const [query, setQuery] = useState('');
  const [category, setCategory] = useState('ALL');

  // Quyền có thể vừa được Admin đổi: luôn lấy bản mới nhất khi mở Home.
  useEffect(() => {
    let active = true;
    userApi.getMe()
      .then((current) => {
        if (!active || !current) return;
        authApi.updateUser(current);
        setUser(current);
      })
      .catch((error) => console.error('Không thể đồng bộ quyền ứng dụng:', error));
    return () => {
      active = false;
    };
  }, []);

  const visibleApps = useMemo(() => LAUNCHER_APPS.filter((app) => app.visible(user)), [user]);
  const apps = useMemo(() => {
    const keyword = normalize(query.trim());
    return visibleApps
      .filter((app) => category === 'ALL' || app.category === category)
      .filter((app) => !keyword || normalize(`${app.name} ${app.subtitle}`).includes(keyword));
  }, [visibleApps, query, category]);

  const handleLogout = async () => {
    await authApi.logout();
    navigate('/login');
  };

  return (
    <div className="flex min-h-[100dvh] flex-col bg-[var(--cfc-canvas)] text-[var(--cfc-ink)]">
      <SEOHead title="CFC Base | Trang chủ ứng dụng" />
      <p className="cfc-safe-top hidden bg-[var(--cfc-mist)] text-xs text-[var(--cfc-muted)] sm:block">
        <span className={`${CONTAINER} flex h-10 items-center justify-between`}><span>CFC Cò Bay · Hệ thống làm việc nội bộ</span><span>{today()}</span></span>
      </p>
      <header className="border-b border-[var(--cfc-border-strong)]">
        <div className={`${CONTAINER} flex h-20 items-center justify-between gap-3`}>
          <span className="flex min-w-0 items-center gap-3">
            <img src="/logo2.png" alt="" className="h-12 w-14 shrink-0 object-contain" />
            <span className="min-w-0 leading-tight">
              <span className="block truncate text-lg font-extrabold tracking-tight">CFC BASE</span>
              <span className="hidden text-2xs uppercase tracking-[0.14em] text-[var(--cfc-muted)] sm:block">Phân bón & Hóa chất Cần Thơ</span>
            </span>
          </span>
          <span className="hidden items-center gap-2 sm:flex">
            <NotificationMenu navigate={navigate} />
            <UserMenu user={user} navigate={navigate} onLogout={handleLogout} />
          </span>
          <span className="flex items-center gap-1 sm:hidden">
            <NotificationMenu navigate={navigate} />
            <UserMenu user={user} navigate={navigate} onLogout={handleLogout} mobile />
          </span>
        </div>
      </header>

      <main className="cfc-home-glow flex flex-1 items-center">
        <div className={`${CONTAINER} grid items-center gap-10 py-10 lg:grid-cols-[minmax(0,1.15fr)_minmax(0,1fr)] lg:gap-14 lg:py-14 2xl:py-20`}>
          <section className="min-w-0">
            <p className="text-base text-[var(--cfc-muted)]">Xin chào, <b className="text-[var(--cfc-ink)]">{user.fullName || 'bạn'}</b></p>
            <h1 className="mt-3 text-4xl font-extrabold leading-[1.12] tracking-[-0.035em] sm:text-5xl 2xl:text-6xl">
              Mọi công việc.
              <span className="cfc-home-title block">Một nơi bắt đầu.</span>
            </h1>
            <label className="relative mt-7 block">
              <span className="sr-only">Tìm kiếm ứng dụng</span>
              <Search className="pointer-events-none absolute left-4 top-1/2 h-5 w-5 -translate-y-1/2 text-[var(--cfc-muted)]" />
              <input
                type="search"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Tìm kiếm ứng dụng"
                className="h-14 w-full rounded-xl border border-[var(--cfc-border-strong)] bg-white pl-12 pr-4 text-base focus:border-[var(--cfc-emerald)] focus:outline-none focus:ring-4 focus:ring-emerald-100"
              />
            </label>
            <nav className="mt-4 flex flex-wrap gap-2" aria-label="Nhóm ứng dụng">
              {CATEGORIES.map((item) => (
                <button
                  key={item.key}
                  type="button"
                  aria-pressed={category === item.key}
                  onClick={() => setCategory(item.key)}
                  className={`min-h-9 shrink-0 rounded-full border px-4 text-sm font-semibold transition ${category === item.key ? 'border-transparent bg-[image:var(--cfc-brand-gradient)] text-white' : 'border-[var(--cfc-border-strong)] text-[var(--cfc-muted)] hover:bg-[var(--cfc-mist)]'}`}
                >
                  {item.label}
                </button>
              ))}
            </nav>
            {/* Lớp ẩn chứa đủ ứng dụng giữ nguyên chiều cao, nên lọc/tìm không làm giao diện nhảy. */}
            <div className="mt-6 grid">
              <ul className={`invisible ${GRID}`} aria-hidden="true">
                {visibleApps.map((app) => <li key={app.key}><AppTile app={app} /></li>)}
              </ul>
              {apps.length === 0 ? (
                <p className="col-start-1 row-start-1 pt-4 text-sm text-[var(--cfc-muted)]">{query ? 'Không tìm thấy ứng dụng phù hợp.' : 'Chưa có ứng dụng nào trong nhóm này.'}</p>
              ) : (
                <ul className={GRID}>
                  {apps.map((app) => <li key={app.key}><AppTile app={app} onOpen={() => navigate(app.path)} /></li>)}
                </ul>
              )}
            </div>
          </section>
          <DigitalField />
        </div>
      </main>
      <AppFooter />
    </div>
  );
}

function AppTile({ app, onOpen }) {
  const Icon = app.icon;
  return (
    <button
      type="button"
      onClick={onOpen}
      className="group flex h-full w-full items-center gap-4 rounded-2xl border border-[var(--cfc-border)] bg-white p-4 text-left transition duration-300 xl:p-5 hover:border-[var(--cfc-emerald)] hover:shadow-[var(--cfc-shadow-sm)]"
    >
      <span className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-[var(--cfc-mist)] text-[var(--cfc-emerald-dark)] transition-colors duration-200 group-hover:bg-emerald-100">
        <Icon />
      </span>
      <span className="min-w-0 flex-1">
        <span className="block text-base font-semibold tracking-tight">{app.name}</span>
        <span className="mt-1 block text-sm leading-5 text-[var(--cfc-muted)]">{app.subtitle}</span>
      </span>
      <ArrowRight className="h-4 w-4 shrink-0 text-[var(--cfc-border-strong)] transition group-hover:translate-x-1 group-hover:text-[var(--cfc-emerald)]" />
    </button>
  );
}
