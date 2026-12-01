import React, { useState } from 'react';
import { QueryClient, QueryClientProvider, useQuery } from '@tanstack/react-query';
import { Building2, Car, Pencil, Plus } from 'lucide-react';
import { authApi } from '../../api/authApi';
import { resourceApi } from '../../api/resourceApi';
import SEOHead from '../../components/SEOHead';
import { BookingPageHeader } from '../../components/booking/BookingPageHeader';
import { RoomForm, VehicleForm } from '../../components/booking/BookingResourceForms';
import { resourceStatusLabel } from '../../utils/bookingResources';
import { HrDrawer, HrEmpty, HrError, HrLoading } from '../../components/hr/HrUi';
import { Button } from '../../components/ui/Button';
import { Surface } from '../../components/ui/Surface';
import { canAdministerCars, canAdministerRooms } from '../../utils/appAccess';

const STATUS_TONE = {
  ACTIVE: 'bg-emerald-50 text-emerald-700 border-emerald-100',
  MAINTENANCE: 'bg-amber-50 text-amber-700 border-amber-100',
  INACTIVE: 'bg-slate-100 text-slate-600 border-slate-200',
};

export default function BookingResources() {
  const [client] = useState(() => new QueryClient({
    defaultOptions: { queries: { refetchOnWindowFocus: false, retry: 1 } },
  }));
  return (
    <QueryClientProvider client={client}>
      <ResourcesScreen />
    </QueryClientProvider>
  );
}

function ResourcesScreen() {
  const user = authApi.getUser();
  const manageRooms = canAdministerRooms(user);
  const manageCars = canAdministerCars(user);
  const [tab, setTab] = useState(manageRooms ? 'ROOM' : 'CAR');
  // { kind: 'ROOM' | 'CAR', item: null (thêm mới) | bản ghi đang sửa }
  const [editing, setEditing] = useState(null);

  const rooms = useQuery({
    queryKey: ['booking', 'rooms'],
    queryFn: ({ signal }) => resourceApi.getRooms({ signal }),
    enabled: manageRooms,
  });
  const cars = useQuery({
    queryKey: ['booking', 'cars'],
    queryFn: ({ signal }) => resourceApi.getCars({ signal }),
    enabled: manageCars,
  });

  const closeDrawer = () => setEditing(null);
  const isRoomTab = tab === 'ROOM';
  const active = isRoomTab ? rooms : cars;

  return (
    <div className="space-y-5">
      <SEOHead title="CFC Base | Quản lý phòng họp và xe" />
      <BookingPageHeader
        eyebrow="Quản trị Booking"
        title={manageRooms && manageCars ? 'Phòng họp & xe' : manageRooms ? 'Phòng họp' : 'Xe công tác'}
        description="Thêm mới hoặc cập nhật tài nguyên. Không xóa để giữ lịch sử đặt chỗ; chuyển sang “Ngưng sử dụng” khi không dùng nữa."
        actions={(
          <Button onClick={() => setEditing({ kind: tab, item: null })}>
            <Plus className="h-4 w-4" /> {isRoomTab ? 'Thêm phòng' : 'Thêm xe'}
          </Button>
        )}
      />

      {manageRooms && manageCars && (
        <div className="flex gap-2" role="tablist">
          <TabButton active={isRoomTab} onClick={() => setTab('ROOM')} icon={Building2} label="Phòng họp" />
          <TabButton active={!isRoomTab} onClick={() => setTab('CAR')} icon={Car} label="Xe công tác" />
        </div>
      )}

      <Surface className="overflow-hidden rounded-2xl border border-[var(--cfc-border)] bg-white">
        {active.isLoading && <HrLoading label="Đang tải danh sách..." />}
        {active.isError && (
          <HrError
            message={active.error?.response?.data?.message || 'Không tải được danh sách.'}
            onRetry={() => active.refetch()}
          />
        )}
        {active.isSuccess && (active.data || []).length === 0 && (
          <HrEmpty title={isRoomTab ? 'Chưa có phòng họp' : 'Chưa có xe'} description="Bấm nút Thêm để tạo mới." />
        )}
        {active.isSuccess && (active.data || []).length > 0 && (
          isRoomTab
            ? <RoomTable rooms={active.data} onEdit={(item) => setEditing({ kind: 'ROOM', item })} />
            : <VehicleTable vehicles={active.data} onEdit={(item) => setEditing({ kind: 'CAR', item })} />
        )}
      </Surface>

      <HrDrawer
        isOpen={editing !== null}
        onClose={closeDrawer}
        title={editing?.kind === 'ROOM'
          ? (editing?.item ? 'Sửa phòng họp' : 'Thêm phòng họp')
          : (editing?.item ? 'Sửa xe' : 'Thêm xe')}
      >
        {editing?.kind === 'ROOM' && <RoomForm key={editing.item?.id || 'new-room'} room={editing.item} onDone={closeDrawer} />}
        {editing?.kind === 'CAR' && <VehicleForm key={editing.item?.id || 'new-car'} vehicle={editing.item} onDone={closeDrawer} />}
      </HrDrawer>
    </div>
  );
}

function TabButton({ active, onClick, icon: Icon, label }) {
  return (
    <button
      type="button"
      role="tab"
      aria-selected={active}
      onClick={onClick}
      className={`inline-flex items-center gap-2 rounded-lg border px-4 py-2 text-sm font-semibold transition ${
        active
          ? 'border-[var(--cfc-emerald)] bg-emerald-50 text-[var(--cfc-emerald-dark)]'
          : 'border-[var(--cfc-border)] bg-white text-[var(--cfc-muted)] hover:text-[var(--cfc-ink)]'
      }`}
    >
      <Icon className="h-4 w-4" /> {label}
    </button>
  );
}

function StatusBadge({ status }) {
  return (
    <span className={`inline-flex rounded-full border px-2.5 py-0.5 text-xs font-semibold ${STATUS_TONE[status] || STATUS_TONE.INACTIVE}`}>
      {resourceStatusLabel(status)}
    </span>
  );
}

function EditButton({ onClick }) {
  return (
    <Button variant="ghost" size="sm" onClick={onClick}>
      <Pencil className="h-3.5 w-3.5" /> Sửa
    </Button>
  );
}

const th = 'px-4 py-3 text-left text-xs font-semibold uppercase tracking-wide text-[var(--cfc-muted)]';
const td = 'px-4 py-3 text-sm text-[var(--cfc-ink)]';

function RoomTable({ rooms, onEdit }) {
  return (
    <div className="overflow-x-auto">
      <table className="min-w-full divide-y divide-[var(--cfc-border)]">
        <thead className="bg-slate-50">
          <tr>
            <th className={th}>Tên phòng</th>
            <th className={th}>Vị trí</th>
            <th className={th}>Sức chứa</th>
            <th className={th}>Thiết bị</th>
            <th className={th}>Trạng thái</th>
            <th className={th}><span className="sr-only">Thao tác</span></th>
          </tr>
        </thead>
        <tbody className="divide-y divide-[var(--cfc-border)]">
          {rooms.map((room) => (
            <tr key={room.id}>
              <td className={`${td} font-semibold`}>{room.name}</td>
              <td className={td}>{room.location || '—'}</td>
              <td className={td}>{room.capacity} người</td>
              <td className={td}>{room.equipment || '—'}</td>
              <td className={td}><StatusBadge status={room.status} /></td>
              <td className={`${td} text-right`}><EditButton onClick={() => onEdit(room)} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function VehicleTable({ vehicles, onEdit }) {
  return (
    <div className="overflow-x-auto">
      <table className="min-w-full divide-y divide-[var(--cfc-border)]">
        <thead className="bg-slate-50">
          <tr>
            <th className={th}>Biển số</th>
            <th className={th}>Loại xe</th>
            <th className={th}>Số chỗ</th>
            <th className={th}>Trạng thái</th>
            <th className={th}><span className="sr-only">Thao tác</span></th>
          </tr>
        </thead>
        <tbody className="divide-y divide-[var(--cfc-border)]">
          {vehicles.map((vehicle) => (
            <tr key={vehicle.id}>
              <td className={`${td} font-semibold`}>{vehicle.licensePlate}</td>
              <td className={td}>{vehicle.vehicleType?.name || '—'}</td>
              <td className={td}>{vehicle.seatCount} chỗ</td>
              <td className={td}><StatusBadge status={vehicle.status} /></td>
              <td className={`${td} text-right`}><EditButton onClick={() => onEdit(vehicle)} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
