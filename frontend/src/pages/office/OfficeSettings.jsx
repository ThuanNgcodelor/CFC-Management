import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { officeApi } from '../../api/officeApi';
import SEOHead from '../../components/SEOHead';
import { BookingPageHeader } from '../../components/booking/BookingPageHeader';
import { HrError, HrLoading } from '../../components/hr/HrUi';
import { BookSettings, CatalogSettings, PolicySettings, StorageSettings } from '../../components/office/OfficeSettingsSections';
import { OfficeScreen } from '../../components/office/OfficeUi';
import { officeError } from '../../utils/office';

const TABS = [['STORAGE', 'Kho và thành viên'], ['CATALOG', 'Danh mục'], ['BOOK', 'Sổ văn bản'], ['POLICY', 'Người duyệt mặc định']];

export default function OfficeSettings() {
  return <OfficeScreen><SettingsScreen /></OfficeScreen>;
}

function SettingsScreen() {
  const [tab, setTab] = useState('STORAGE');
  const config = useQuery({ queryKey: ['office', 'config'], queryFn: ({ signal }) => officeApi.config({ signal }) });
  return (
    <div className="space-y-5">
      <SEOHead title="CFC Office | Cấu hình" />
      <BookingPageHeader eyebrow="Công văn" title="Cấu hình Office" description="Không xóa để giữ lịch sử; bỏ tick “Đang dùng” khi không dùng nữa." />
      <div className="flex gap-2 overflow-x-auto" role="tablist">
        {TABS.map(([key, label]) => (
          <button key={key} type="button" role="tab" aria-selected={tab === key} onClick={() => setTab(key)} className={`shrink-0 rounded-lg border px-4 py-2 text-sm font-semibold ${tab === key ? 'border-[var(--cfc-emerald)] bg-emerald-50 text-[var(--cfc-emerald-dark)]' : 'border-[var(--cfc-border)] bg-white text-[var(--cfc-muted)]'}`}>{label}</button>
        ))}
      </div>
      {config.isLoading && <HrLoading />}
      {config.isError && <HrError message={officeError(config.error, 'Không tải được cấu hình.')} onRetry={() => config.refetch()} />}
      {config.isSuccess && tab === 'STORAGE' && <StorageSettings storages={config.data.storages} />}
      {config.isSuccess && tab === 'CATALOG' && <CatalogSettings catalogs={config.data.catalogs} />}
      {config.isSuccess && tab === 'BOOK' && <BookSettings config={config.data} />}
      {config.isSuccess && tab === 'POLICY' && <PolicySettings config={config.data} />}
    </div>
  );
}
