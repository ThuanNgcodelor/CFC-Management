import React, { Suspense, lazy, useEffect, useMemo, useState } from 'react';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import { authApi } from '../api/authApi';
import { userApi } from '../api/userApi';
import { AppFooter } from './app-shell/AppFooter';
import { AppSidebar } from './app-shell/AppSidebar';
import { AppTopBar } from './app-shell/AppTopBar';
import { MobileBottomNav } from './app-shell/MobileBottomNav';
import { MobileMoreSheet } from './app-shell/MobileMoreSheet';
import {
  buildMobileNavigation,
  buildNavigation,
  getPageTitle,
  isNavigationItemActive,
  shouldHideMobileBottomNavigation,
} from './app-shell/navigation';
import { APP_BOOKING, APP_OFFICE, AREA_TITLES, rememberAppArea, resolveAppArea } from '../utils/appAccess';

const NotificationShell = lazy(() => import('./NotificationShell'));

export default function DashboardLayout() {
  const location = useLocation();
  // Thông báo realtime (WebSocket) chỉ cần cho Booking và Office: người duyệt nhận yêu cầu mới.
  // HR giữ nguyên như trước, không mở thêm kết nối.
  const area = resolveAppArea(location.pathname);
  useEffect(() => rememberAppArea(location.pathname), [location.pathname]);
  const withNotifications = area === APP_BOOKING || area === APP_OFFICE || location.pathname === '/notifications';
  const content = <DashboardLayoutContent area={area} showNotifications={withNotifications} />;
  if (!withNotifications) return content;
  return (
    <Suspense fallback={<div className="flex h-[100dvh] items-center justify-center text-sm text-gray-500">Đang tải...</div>}>
      <NotificationShell>{content}</NotificationShell>
    </Suspense>
  );
}

function DashboardLayoutContent({ area, showNotifications }) {
  const navigate = useNavigate();
  const location = useLocation();
  const [sidebarExpanded, setSidebarExpanded] = useState(
    () => window.localStorage.getItem('cfc-sidebar-collapsed') !== 'true',
  );
  const [mobileMoreOpen, setMobileMoreOpen] = useState(false);
  const [user, setUser] = useState(() => authApi.getUser() || {});
  const [pendingRegistrationCount, setPendingRegistrationCount] = useState(0);

  const isAdmin = user.role === 'ADMIN';

  useEffect(() => {
    let active = true;

    userApi.getMe()
      .then((currentUser) => {
        if (!active || !currentUser) return;
        setUser(currentUser);
        authApi.updateUser(currentUser);
      })
      .catch((error) => {
        console.error('Không thể đồng bộ thông tin người dùng:', error);
      });

    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!isAdmin) return;
    userApi.getPendingRegistrationCount()
      .then((count) => setPendingRegistrationCount(Number(count) || 0))
      .catch(() => {});
  }, [isAdmin, location.pathname]);

  useEffect(() => {
    setMobileMoreOpen(false);
  }, [location.pathname]);

  const navigation = useMemo(
    () => buildNavigation({ user, area, pendingRegistrationCount }),
    [user, area, pendingRegistrationCount],
  );
  const mobileNavigation = useMemo(
    () => buildMobileNavigation({ sections: navigation.sections }),
    [navigation],
  );

  const allNavigationItems = useMemo(
    () => navigation.sections.flatMap((section) => section.items),
    [navigation.sections],
  );
  const pageTitle = getPageTitle(location.pathname, allNavigationItems);
  const hideMobileNavigation = shouldHideMobileBottomNavigation(location.pathname);
  const moreActive = mobileNavigation.moreSections
    .flatMap((section) => section.items)
    .some((item) => isNavigationItemActive(item, location.pathname));

  const handleSidebarToggle = () => {
    setSidebarExpanded((current) => {
      const next = !current;
      window.localStorage.setItem('cfc-sidebar-collapsed', String(!next));
      return next;
    });
  };

  const handleLogout = async () => {
    await authApi.logout();
    navigate('/login');
  };

  const contentPadding = 'px-4 py-5 sm:px-6 sm:py-6 xl:px-8 xl:py-7 2xl:px-10';

  return (
    <div className="relative flex h-[100dvh] overflow-hidden bg-[var(--cfc-canvas)] text-[var(--cfc-ink)]">
      <AppSidebar
        expanded={sidebarExpanded}
        onToggle={handleSidebarToggle}
        sections={navigation.sections}
        pathname={location.pathname}
      />

      <div className="flex min-w-0 flex-1 flex-col overflow-hidden">
        <AppTopBar
          appTitle={AREA_TITLES[area] || 'CFC Base'}
          showNotifications={showNotifications}
          pageTitle={pageTitle}
          user={user}
          navigate={navigate}
          onLogout={handleLogout}
          onOpenMore={() => setMobileMoreOpen(true)}
          hasMoreItems={mobileNavigation.moreSections.length > 0}
        />

        <main
          className={`cfc-scrollbar flex min-h-0 flex-1 flex-col overflow-x-hidden overflow-y-auto
            bg-[var(--cfc-canvas)]
          `}
        >
          <div className={`mx-auto flex w-full max-w-[1664px] flex-1 flex-col ${contentPadding} ${hideMobileNavigation ? '' : 'pb-[calc(var(--cfc-mobile-nav-height)+env(safe-area-inset-bottom,0px)+1rem)] md:pb-7'}`}>
            <Outlet />
          </div>
          <AppFooter />
        </main>
      </div>

      <MobileBottomNav
        items={mobileNavigation.primary}
        pathname={location.pathname}
        hidden={hideMobileNavigation}
        moreActive={moreActive}
        onOpenMore={() => setMobileMoreOpen(true)}
      />
      <MobileMoreSheet
        isOpen={mobileMoreOpen}
        onClose={() => setMobileMoreOpen(false)}
        sections={mobileNavigation.moreSections}
        pathname={location.pathname}
        navigate={navigate}
        onLogout={handleLogout}
      />
    </div>
  );
}
