import React, { memo, useCallback, useMemo, useState } from 'react';
import { Calendar, dateFnsLocalizer } from 'react-big-calendar';
import {
  addDays, addMonths, addWeeks, endOfMonth, endOfWeek, format, getDay, parse,
  startOfMonth, startOfWeek, subDays, subMonths, subWeeks,
} from 'date-fns';
import { vi } from 'date-fns/locale/vi';
import 'react-big-calendar/lib/css/react-big-calendar.css';
import { useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { CalendarDays, ChevronLeft, ChevronRight, Filter, Search } from 'lucide-react';
import { officeApi } from '../../api/officeApi';
import SEOHead from '../../components/SEOHead';
import { BookingPageHeader } from '../../components/booking/BookingPageHeader';
import { HrError, HrLoading } from '../../components/hr/HrUi';
import { OfficeScreen } from '../../components/office/OfficeUi';
import { Button } from '../../components/ui/Button';
import CustomDateHeader from '../../components/calendar/CustomDateHeader';
import '../../components/calendar/officeCalendar.css';
import { useResponsiveCalendarView } from '../../hooks/useResponsiveCalendarView';
import { useDebouncedHrSearchValue } from '../../hooks/useDebouncedHrSearchValue';
import { KIND_OPTIONS, officeError, storageOptionLabel, storageTree, todayVn } from '../../utils/office';

const locales = { vi };
const localizer = dateFnsLocalizer({
  format, parse, startOfWeek: () => startOfWeek(new Date(), { weekStartsOn: 1 }), getDay, locales,
});

const messages = {
  today: 'Hôm nay', previous: 'Trước', next: 'Tiếp', month: 'Tháng', week: 'Tuần',
  day: 'Ngày', agenda: 'Lịch trình', date: 'Ngày', time: 'Thời gian', event: 'Văn bản',
  noEventsInRange: 'Không có văn bản nào trong khoảng thời gian này.',
  showMore: (total) => `+ Xem thêm (${total})`,
};

function getCalendarRange(currentDate, currentView) {
  if (currentView === 'month') {
    return {
      start: startOfWeek(startOfMonth(currentDate), { weekStartsOn: 1 }),
      end: endOfWeek(endOfMonth(currentDate), { weekStartsOn: 1 }),
    };
  }
  if (currentView === 'day') {
    return { start: currentDate, end: currentDate };
  }
  return {
    start: startOfWeek(currentDate, { weekStartsOn: 1 }),
    end: endOfWeek(currentDate, { weekStartsOn: 1 }),
  };
}

// Ngày hiển thị trên lịch: ưu tiên ngày ban hành, rồi đến hạn dùng, cuối cùng là ngày tạo.
function plotDate(row) {
  const raw = row.issueDate || row.expiryDate || row.createdAt;
  return raw ? raw.slice(0, 10) : null;
}

function documentState(row, today) {
  if (row.status === 'ISSUED' && row.expiryDate) {
    if (row.expiryDate < today) return 'overdue';
    const daysLeft = (new Date(row.expiryDate) - new Date(today)) / 86400000;
    if (daysLeft <= 7) return 'dueSoon';
  }
  return 'normal';
}

const STATE_VISUAL = {
  overdue: { label: 'Quá hạn', dot: 'bg-red-500', pill: 'border-red-300 bg-red-50 text-red-800' },
  dueSoon: { label: 'Sắp đến hạn', dot: 'bg-amber-500', pill: 'border-amber-300 bg-amber-50 text-amber-900' },
  normal: { label: 'Bình thường', dot: 'bg-[var(--cfc-emerald)]', pill: 'border-[var(--cfc-border)] bg-emerald-50/60 text-[var(--cfc-ink)]' },
};

function OfficeCalendarEvent({ event }) {
  const visual = STATE_VISUAL[event.state] || STATE_VISUAL.normal;
  return (
    <div
      title={`${event.title} · ${visual.label}`}
      className={`flex h-[20px] w-full items-center gap-1 overflow-hidden rounded border px-1.5 shadow-sm transition-all hover:brightness-95 sm:h-5 ${visual.pill}`}
    >
      <span className={`h-1.5 w-1.5 shrink-0 rounded-full ${visual.dot}`} />
      <span className="min-w-0 truncate text-2xs font-semibold leading-none">{event.title}</span>
    </div>
  );
}

function OfficeCalendarToolbar({ date, view, onNavigate, onView, storages, storageId, onStorageChange, kind, onKindChange, searchValue, onSearchChange, loading }) {
  const goToBack = () => {
    if (view === 'month') onNavigate(subMonths(date, 1));
    else if (view === 'week') onNavigate(subWeeks(date, 1));
    else onNavigate(subDays(date, 1));
  };
  const goToNext = () => {
    if (view === 'month') onNavigate(addMonths(date, 1));
    else if (view === 'week') onNavigate(addWeeks(date, 1));
    else onNavigate(addDays(date, 1));
  };
  const label = () => {
    if (view === 'month') return format(date, 'MM/yyyy', { locale: vi });
    if (view === 'day') return format(date, 'EEEE, dd/MM', { locale: vi });
    const start = startOfWeek(date, { weekStartsOn: 1 });
    const end = endOfWeek(date, { weekStartsOn: 1 });
    return `${format(start, 'dd/MM')} – ${format(end, 'dd/MM/yyyy')}`;
  };

  return (
    <section className="mb-4 overflow-hidden rounded-xl border border-[var(--cfc-border)] bg-white shadow-[var(--cfc-shadow-sm)]">
      <div className="grid gap-3 p-3 sm:p-4 xl:grid-cols-[minmax(180px,1fr)_190px_minmax(220px,1.15fr)_auto] xl:items-center">
        <label className="relative min-w-0">
          <span className="sr-only">Kho văn bản</span>
          <Filter className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--cfc-emerald)]" />
          <select
            value={storageId}
            onChange={(event) => onStorageChange(event.target.value)}
            className="h-11 w-full appearance-none rounded-lg border border-[var(--cfc-border)] bg-white pl-10 pr-8 text-sm font-medium text-[var(--cfc-ink)] outline-none focus:border-[var(--cfc-cobalt)] focus:ring-2 focus:ring-emerald-100"
          >
            <option value="">Mọi kho</option>
            {storages.map((storage) => (
              <option key={storage.id} value={storage.id}>{storageOptionLabel(storage)}</option>
            ))}
          </select>
        </label>

        <label className="relative">
          <span className="sr-only">Kiểu văn bản</span>
          <select
            value={kind}
            onChange={(event) => onKindChange(event.target.value)}
            className="h-11 w-full appearance-none rounded-lg border border-[var(--cfc-border)] bg-white px-3 text-sm text-[var(--cfc-ink)] outline-none focus:border-[var(--cfc-cobalt)] focus:ring-2 focus:ring-emerald-100"
          >
            <option value="">Mọi kiểu văn bản</option>
            {KIND_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
          </select>
        </label>

        <label className="relative">
          <span className="sr-only">Tìm trong lịch</span>
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--cfc-muted)]" />
          <input
            type="search"
            value={searchValue}
            onChange={(event) => onSearchChange(event.target.value)}
            placeholder="Tìm tiêu đề, mã số, đơn vị gửi..."
            className="h-11 w-full rounded-lg border border-[var(--cfc-border)] bg-white pl-10 pr-3 text-sm text-[var(--cfc-ink)] outline-none placeholder:text-slate-400 focus:border-[var(--cfc-cobalt)] focus:ring-2 focus:ring-emerald-100"
          />
        </label>

        <ViewSwitcher view={view} onView={onView} />
      </div>

      <div className="flex flex-col gap-3 border-t border-[var(--cfc-border)] px-3 py-3 sm:flex-row sm:items-center sm:justify-between sm:px-4">
        <div className="flex min-w-0 items-center gap-2">
          <Button type="button" variant="secondary" size="icon" onClick={goToBack} aria-label="Kỳ trước">
            <ChevronLeft className="h-4 w-4" />
          </Button>
          <button
            type="button"
            onClick={() => onNavigate(new Date())}
            className="flex h-11 min-w-0 flex-1 items-center justify-center gap-2 rounded-lg border border-[var(--cfc-border)] bg-white px-3 text-sm font-semibold text-[var(--cfc-ink)] hover:bg-[var(--cfc-surface-muted)] sm:min-w-52 sm:flex-none"
          >
            <CalendarDays className="h-4 w-4 shrink-0 text-[var(--cfc-emerald-dark)]" />
            <span className="truncate capitalize">{label()}</span>
          </button>
          <Button type="button" variant="secondary" size="icon" onClick={goToNext} aria-label="Kỳ tiếp theo">
            <ChevronRight className="h-4 w-4" />
          </Button>
        </div>

        <div className="flex flex-wrap items-center gap-x-4 gap-y-2 px-1 text-xs text-[var(--cfc-muted)]">
          {loading && <span className="font-medium text-[var(--cfc-cobalt)]">Đang đồng bộ lịch...</span>}
          <Legend tone={STATE_VISUAL.normal} />
          <Legend tone={STATE_VISUAL.dueSoon} />
          <Legend tone={STATE_VISUAL.overdue} />
        </div>
      </div>
    </section>
  );
}

function ViewSwitcher({ view, onView }) {
  return (
    <div className="grid h-11 grid-cols-3 overflow-hidden rounded-lg border border-[var(--cfc-border)] bg-white">
      {[['day', 'Ngày'], ['week', 'Tuần'], ['month', 'Tháng']].map(([value, label]) => (
        <button
          key={value}
          type="button"
          aria-pressed={view === value}
          onClick={() => onView(value)}
          className={`min-w-16 border-r border-[var(--cfc-border)] px-3 text-sm font-semibold last:border-r-0 ${
            view === value
              ? 'bg-emerald-50 text-[var(--cfc-emerald-dark)] shadow-[inset_0_-2px_var(--cfc-emerald)]'
              : 'text-[var(--cfc-muted)] hover:bg-slate-50 hover:text-[var(--cfc-ink)]'
          }`}
        >
          {label}
        </button>
      ))}
    </div>
  );
}

function Legend({ tone }) {
  return (
    <span className="inline-flex items-center gap-1.5">
      <span className={`h-2 w-2 rounded-full ${tone.dot}`} />
      {tone.label}
    </span>
  );
}

function CalendarScreen() {
  const navigate = useNavigate();
  const { view, setView, layoutRevision } = useResponsiveCalendarView();
  const [date, setDate] = useState(new Date());
  const [storageId, setStorageId] = useState('');
  const [kind, setKind] = useState('');
  const [searchValue, setSearchValue] = useState('');
  const [draft, setDraft] = useDebouncedHrSearchValue(searchValue, setSearchValue);

  const config = useQuery({ queryKey: ['office', 'config'], queryFn: ({ signal }) => officeApi.config({ signal }) });

  const range = useMemo(() => getCalendarRange(date, view === 'day' ? 'day' : view), [date, view]);
  const request = useMemo(() => {
    const params = {
      queue: 'ALL', size: 100,
      from: format(range.start, 'yyyy-MM-dd'),
      to: format(range.end, 'yyyy-MM-dd'),
    };
    if (storageId) params.storageId = storageId;
    if (kind) params.kind = kind;
    if (searchValue) params.q = searchValue;
    return params;
  }, [range, storageId, kind, searchValue]);

  const list = useQuery({
    queryKey: ['office', 'calendar', request],
    queryFn: ({ signal }) => officeApi.documents(request, { signal }),
  });

  const today = todayVn();
  const events = useMemo(() => (list.data?.content || [])
    .map((row) => {
      const date = plotDate(row);
      if (!date) return null;
      return {
        id: row.id,
        title: row.title,
        start: new Date(`${date}T00:00:00`),
        end: new Date(`${date}T00:00:00`),
        allDay: true,
        state: documentState(row, today),
      };
    })
    .filter(Boolean), [list.data, today]);

  const calendarComponents = useMemo(() => ({
    event: OfficeCalendarEvent,
    header: CustomDateHeader,
  }), []);

  const handleSelectEvent = useCallback((event) => navigate(`/office/documents/${event.id}`), [navigate]);

  return (
    <div className="space-y-5">
      <SEOHead title="CFC Office | Lịch công văn" />
      <BookingPageHeader eyebrow="Công văn" title="Lịch công văn" description="Theo dõi văn bản theo tháng/tuần — ngày ban hành hoặc hạn dùng, màu báo sắp đến hạn và quá hạn." />

      <OfficeCalendarToolbar
        date={date}
        view={view}
        onNavigate={setDate}
        onView={setView}
        storages={storageTree(config.data?.storages)}
        storageId={storageId}
        onStorageChange={setStorageId}
        kind={kind}
        onKindChange={setKind}
        searchValue={draft}
        onSearchChange={setDraft}
        loading={list.isFetching}
      />

      {list.isError && <HrError message={officeError(list.error, 'Không tải được lịch văn bản.')} onRetry={() => list.refetch()} />}
      {list.isLoading && <HrLoading label="Đang tải lịch văn bản..." />}

      {!list.isLoading && !list.isError && (
        <section className="min-h-[620px] flex-1 overflow-hidden rounded-xl border border-[var(--cfc-border)] bg-white shadow-[var(--cfc-shadow-sm)] sm:min-h-[680px]">
          <Calendar
            key={`office-calendar-${layoutRevision}`}
            localizer={localizer}
            events={events}
            messages={messages}
            defaultView="month"
            views={['month', 'week', 'day']}
            view={view}
            onView={setView}
            date={date}
            onNavigate={setDate}
            selectable={false}
            popup
            showAllEvents={false}
            allDayMaxRows={4}
            dayLayoutAlgorithm="no-overlap"
            onSelectEvent={handleSelectEvent}
            toolbar={false}
            components={calendarComponents}
            className={`office-calendar office-calendar--${view} h-full font-sans text-sm`}
          />
        </section>
      )}
    </div>
  );
}

function OfficeCalendar() {
  return <OfficeScreen><CalendarScreen /></OfficeScreen>;
}

export default memo(OfficeCalendar);
