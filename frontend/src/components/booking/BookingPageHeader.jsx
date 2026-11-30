import React from 'react';
import { PageHeader } from '../ui/PageHeader';

export function BookingPageHeader({ eyebrow = 'Điều phối đặt chỗ', ...props }) {
  return <PageHeader eyebrow={eyebrow} {...props} />;
}
