import React from 'react';
import { NotificationProvider } from '../contexts/NotificationContext';

// Tách riêng để thư viện WebSocket (stompjs, sockjs) chỉ tải khi vào khu Booking hoặc Office,
// không làm nặng bundle chính mà người dùng HR phải tải.
export default function NotificationShell({ children }) {
  return <NotificationProvider>{children}</NotificationProvider>;
}
