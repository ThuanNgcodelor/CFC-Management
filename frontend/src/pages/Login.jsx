import React, { useState, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { authApi } from '../api/authApi';
import { Eye, EyeOff, LogIn, Loader2, Lock, Mail } from 'lucide-react';
import { Button } from '../components/ui/Button';
import SEOHead from '../components/SEOHead';
import { getRoleLandingPath } from '../utils/roleNavigation';
import { ocrLoginTarget } from '../utils/hrOcrCapture';
import { AppFooter } from '../layouts/app-shell/AppFooter';
import { DigitalField } from './home/DigitalField';

const REMEMBER_KEY = 'cfc_remember_email';
const CONTAINER = 'mx-auto w-full max-w-[1360px] px-4 sm:px-6';

function greeting() {
  const h = new Date().getHours();
  if (h < 11) return 'Chào buổi sáng';
  if (h < 13) return 'Chào buổi trưa';
  if (h < 18) return 'Chào buổi chiều';
  return 'Chào buổi tối';
}

export default function Login() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [rememberMe, setRememberMe] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  // Đọc email đã lưu khi mở trang
  useEffect(() => {
    const saved = localStorage.getItem(REMEMBER_KEY);
    if (saved) {
      setEmail(saved);
      setRememberMe(true);
    }
  }, []);

  const saveAuthData = (data) => {
    authApi.setAuthData(data);
    navigate(ocrLoginTarget(window.location.search) || getRoleLandingPath(data?.user?.role || authApi.getRole()), { replace: true });
  };

  const handleStandardLogin = async (e) => {
    e.preventDefault();
    setError('');
    setLoading(true);

    // Xử lý remember me
    if (rememberMe) {
      localStorage.setItem(REMEMBER_KEY, email);
    } else {
      localStorage.removeItem(REMEMBER_KEY);
    }

    try {
      const data = await authApi.login(email, password);
      saveAuthData(data);
    } catch (err) {
      setError(err.response?.data?.message || 'Lỗi đăng nhập. Vui lòng kiểm tra lại email/mật khẩu.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-[100dvh] flex-col bg-[var(--cfc-canvas)] text-[var(--cfc-ink)]">
      <SEOHead
        title="CFC Base | Đăng nhập"
        description="Đăng nhập vào CFC Base — hệ thống quản lý đặt phòng họp và xe công nội bộ của CFC. Nhanh chóng, tiện lợi, bảo mật."
        url="https://cfcbooking.io.vn/login"
      />

      <header className="border-b border-[var(--cfc-border-strong)]">
        <div className={`${CONTAINER} flex h-20 items-center gap-3`}>
          <img src="/logo2.png" alt="CFC Logo" className="h-12 w-14 shrink-0 object-contain" />
          <span className="min-w-0 leading-tight">
            <span className="block truncate text-lg font-extrabold tracking-tight">CFC BASE</span>
            <span className="hidden text-2xs uppercase tracking-[0.14em] text-[var(--cfc-muted)] sm:block">Phân bón & Hóa chất Cần Thơ</span>
          </span>
        </div>
      </header>

      <main className="cfc-home-glow flex flex-1 items-center">
        <div className={`${CONTAINER} grid items-center gap-10 py-10 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.05fr)] lg:gap-14 lg:py-14 2xl:py-20`}>
          <DigitalField caption="Bảo mật × Minh bạch" />

          <section className="min-w-0">
            <span className="inline-flex items-center gap-1.5 rounded-full bg-[image:var(--cfc-brand-gradient)] px-3 py-1 text-xs font-semibold text-white">
              <LogIn size={12} /> ĐĂNG NHẬP
            </span>
            <p className="mt-3 text-base text-[var(--cfc-muted)]">{greeting()}, <b className="text-[var(--cfc-ink)]">chào mừng trở lại</b></p>
            <h1 className="mt-1 text-4xl font-extrabold leading-[1.12] tracking-[-0.035em] sm:text-5xl 2xl:text-6xl">
              Một hệ thống.
              <span className="cfc-home-title block">Mọi việc vận hành.</span>
            </h1>
            <p className="mt-4 max-w-md text-base text-[var(--cfc-muted)]">
              Đặt phòng họp, xe công, công văn và nhân sự — đăng nhập để tiếp tục công việc của bạn.
            </p>

            <div className="relative mt-8 max-w-md overflow-hidden rounded-2xl border border-[var(--cfc-border)] bg-white p-7 pt-8 shadow-[var(--cfc-shadow-panel)]">
              <span className="absolute inset-x-0 top-0 h-1 bg-[image:var(--cfc-brand-gradient)]" />
              {error && (
                <div className="mb-4 rounded-lg border border-red-100 bg-red-50 p-3 text-sm text-red-600">
                  {error}
                </div>
              )}

              <form onSubmit={handleStandardLogin} className="space-y-4">
                <label className="block">
                  <span className="mb-1.5 block text-sm font-medium text-[var(--cfc-ink)]">Email công ty</span>
                  <div className="group relative">
                    <Mail className="pointer-events-none absolute left-4 top-1/2 h-5 w-5 -translate-y-1/2 text-[var(--cfc-muted)] transition-all duration-200 group-focus-within:scale-110 group-focus-within:text-[var(--cfc-emerald)]" />
                    <input
                      type="email"
                      placeholder="vd: admin1@booking.base.vn"
                      value={email}
                      onChange={(e) => setEmail(e.target.value)}
                      required
                      className="h-12 w-full rounded-xl border border-[var(--cfc-border-strong)] bg-white pl-12 pr-4 text-sm focus:border-[var(--cfc-emerald)] focus:outline-none focus:ring-4 focus:ring-emerald-100"
                    />
                  </div>
                </label>

                <label className="block">
                  <span className="mb-1.5 block text-sm font-medium text-[var(--cfc-ink)]">Mật khẩu</span>
                  <div className="group relative">
                    <Lock className="pointer-events-none absolute left-4 top-1/2 h-5 w-5 -translate-y-1/2 text-[var(--cfc-muted)] transition-all duration-200 group-focus-within:scale-110 group-focus-within:text-[var(--cfc-emerald)]" />
                    <input
                      type={showPassword ? 'text' : 'password'}
                      placeholder="••••••••"
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      required
                      className="h-12 w-full rounded-xl border border-[var(--cfc-border-strong)] bg-white pl-12 pr-11 text-sm focus:border-[var(--cfc-emerald)] focus:outline-none focus:ring-4 focus:ring-emerald-100"
                    />
                    <button
                      type="button"
                      onClick={() => setShowPassword(!showPassword)}
                      className="absolute right-3.5 top-1/2 -translate-y-1/2 text-[var(--cfc-muted)] transition-colors hover:text-[var(--cfc-ink)]"
                      tabIndex={-1}
                      aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                    >
                      {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                    </button>
                  </div>
                </label>

                <div className="flex items-center justify-between gap-3">
                  <label className="flex items-center gap-2 text-sm text-[var(--cfc-muted)]">
                    <input
                      type="checkbox"
                      checked={rememberMe}
                      onChange={(e) => setRememberMe(e.target.checked)}
                      className="h-4 w-4 cursor-pointer rounded border-[var(--cfc-border-strong)] accent-[var(--cfc-emerald)]"
                    />
                    Nhớ email
                  </label>
                  <Link to="/forgot-password" className="text-sm font-semibold text-[var(--cfc-cobalt)] hover:text-[var(--cfc-cobalt-dark)]">
                    Quên mật khẩu?
                  </Link>
                </div>

                <Button type="submit" size="lg" className="w-full" disabled={loading}>
                  {loading ? (
                    <>
                      <Loader2 size={16} className="animate-spin" /> Đang xử lý...
                    </>
                  ) : 'Đăng nhập'}
                </Button>
              </form>

              <p className="mt-5 text-center text-sm text-[var(--cfc-muted)]">
                Tài khoản do quản trị viên cấp. Liên hệ quản trị viên nếu bạn chưa có tài khoản.
              </p>
            </div>
          </section>
        </div>
      </main>

      <AppFooter />
    </div>
  );
}
