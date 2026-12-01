import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import toast from 'react-hot-toast';
import { resourceApi } from '../../api/resourceApi';
import { Button } from '../ui/Button';
import { RESOURCE_STATUS_OPTIONS } from '../../utils/bookingResources';

const inputClass = 'h-11 w-full rounded-lg border border-[var(--cfc-border)] bg-white px-3 text-sm text-[var(--cfc-ink)] outline-none focus:border-[var(--cfc-cobalt)] focus:ring-2 focus:ring-emerald-100';

function errorMessage(error, fallback) {
  return error?.response?.data?.message || fallback;
}

function Field({ label, children, hint }) {
  return (
    <label className="block space-y-1.5">
      <span className="text-sm font-medium text-[var(--cfc-ink)]">{label}</span>
      {children}
      {hint && <span className="block text-xs text-[var(--cfc-muted)]">{hint}</span>}
    </label>
  );
}

function StatusSelect({ value, onChange }) {
  return (
    <select className={inputClass} value={value} onChange={(event) => onChange(event.target.value)}>
      {RESOURCE_STATUS_OPTIONS.map((option) => (
        <option key={option.value} value={option.value}>{option.label}</option>
      ))}
    </select>
  );
}

export function RoomForm({ room, onDone }) {
  const client = useQueryClient();
  const [form, setForm] = useState(() => ({
    name: room?.name || '',
    location: room?.location || '',
    capacity: room?.capacity ?? 10,
    equipment: room?.equipment || '',
    status: room?.status || 'ACTIVE',
  }));
  const mutation = useMutation({
    mutationFn: resourceApi.saveRoom,
    onSuccess: async () => {
      await client.invalidateQueries({ queryKey: ['booking', 'rooms'] });
      toast.success(room ? 'Đã cập nhật phòng họp' : 'Đã thêm phòng họp');
      onDone();
    },
    onError: (error) => toast.error(errorMessage(error, 'Không lưu được phòng họp')),
  });
  const update = (field) => (value) => setForm((current) => ({ ...current, [field]: value }));

  const submit = (event) => {
    event.preventDefault();
    mutation.mutate({ id: room?.id, ...form, capacity: Number(form.capacity) });
  };

  return (
    <form onSubmit={submit} className="space-y-4 px-5 py-5 sm:px-7">
      <Field label="Tên phòng *">
        <input className={inputClass} required maxLength={255} value={form.name} onChange={(e) => update('name')(e.target.value)} />
      </Field>
      <Field label="Vị trí">
        <input className={inputClass} maxLength={255} value={form.location} onChange={(e) => update('location')(e.target.value)} placeholder="VD: Tầng 2, nhà điều hành" />
      </Field>
      <Field label="Sức chứa (người) *">
        <input className={inputClass} type="number" min={1} max={1000} required value={form.capacity} onChange={(e) => update('capacity')(e.target.value)} />
      </Field>
      <Field label="Thiết bị">
        <input className={inputClass} maxLength={255} value={form.equipment} onChange={(e) => update('equipment')(e.target.value)} placeholder="VD: Máy chiếu, TV, loa" />
      </Field>
      <Field label="Trạng thái" hint="Phòng bảo trì hoặc ngưng sử dụng sẽ không đặt được.">
        <StatusSelect value={form.status} onChange={update('status')} />
      </Field>
      <div className="flex justify-end gap-2 pt-2">
        <Button type="button" variant="secondary" onClick={onDone}>Hủy</Button>
        <Button type="submit" disabled={mutation.isPending}>{mutation.isPending ? 'Đang lưu...' : 'Lưu phòng'}</Button>
      </div>
    </form>
  );
}

export function VehicleForm({ vehicle, onDone }) {
  const client = useQueryClient();
  const types = useQuery({
    queryKey: ['booking', 'vehicle-types'],
    queryFn: ({ signal }) => resourceApi.getVehicleTypes({ signal }),
  });
  const [form, setForm] = useState(() => ({
    licensePlate: vehicle?.licensePlate || '',
    vehicleTypeId: vehicle?.vehicleType?.id || '',
    seatCount: vehicle?.seatCount ?? 4,
    status: vehicle?.status || 'ACTIVE',
  }));
  const [newType, setNewType] = useState('');
  const update = (field) => (value) => setForm((current) => ({ ...current, [field]: value }));

  const saveVehicle = useMutation({
    mutationFn: resourceApi.saveCar,
    onSuccess: async () => {
      await client.invalidateQueries({ queryKey: ['booking', 'cars'] });
      toast.success(vehicle ? 'Đã cập nhật xe' : 'Đã thêm xe');
      onDone();
    },
    onError: (error) => toast.error(errorMessage(error, 'Không lưu được xe')),
  });
  const addType = useMutation({
    mutationFn: resourceApi.createVehicleType,
    onSuccess: async (created) => {
      await client.invalidateQueries({ queryKey: ['booking', 'vehicle-types'] });
      setForm((current) => ({ ...current, vehicleTypeId: created.id }));
      setNewType('');
      toast.success('Đã thêm loại xe');
    },
    onError: (error) => toast.error(errorMessage(error, 'Không thêm được loại xe')),
  });

  const submit = (event) => {
    event.preventDefault();
    saveVehicle.mutate({ id: vehicle?.id, ...form, seatCount: Number(form.seatCount) });
  };

  return (
    <form onSubmit={submit} className="space-y-4 px-5 py-5 sm:px-7">
      <Field label="Biển số *" hint="Tự chuyển thành chữ in hoa, không trùng với xe khác.">
        <input className={inputClass} required maxLength={32} value={form.licensePlate} onChange={(e) => update('licensePlate')(e.target.value)} placeholder="VD: 65A-123.45" />
      </Field>
      <Field label="Loại xe *">
        <select className={inputClass} required value={form.vehicleTypeId} onChange={(e) => update('vehicleTypeId')(e.target.value)} disabled={types.isLoading}>
          <option value="">{types.isLoading ? 'Đang tải loại xe...' : 'Chọn loại xe'}</option>
          {(types.data || []).map((type) => <option key={type.id} value={type.id}>{type.name}</option>)}
        </select>
      </Field>
      <div className="flex gap-2">
        <input className={inputClass} maxLength={100} value={newType} onChange={(e) => setNewType(e.target.value)} placeholder="Chưa có loại xe? Nhập tên loại mới" />
        <Button type="button" variant="secondary" disabled={!newType.trim() || addType.isPending} onClick={() => addType.mutate({ name: newType.trim() })}>
          Thêm loại
        </Button>
      </div>
      <Field label="Số chỗ *">
        <input className={inputClass} type="number" min={1} max={100} required value={form.seatCount} onChange={(e) => update('seatCount')(e.target.value)} />
      </Field>
      <Field label="Trạng thái" hint="Xe bảo trì hoặc ngưng sử dụng sẽ không đặt được.">
        <StatusSelect value={form.status} onChange={update('status')} />
      </Field>
      <div className="flex justify-end gap-2 pt-2">
        <Button type="button" variant="secondary" onClick={onDone}>Hủy</Button>
        <Button type="submit" disabled={saveVehicle.isPending}>{saveVehicle.isPending ? 'Đang lưu...' : 'Lưu xe'}</Button>
      </div>
    </form>
  );
}
