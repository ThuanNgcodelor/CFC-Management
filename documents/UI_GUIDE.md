# Chuẩn giao diện CFC Base

Áp dụng cho mọi trang từ 30/11/2026. Giá trị gốc nằm trong `frontend/src/index.css` và `frontend/src/styles/`.

## Chữ

- **Một font duy nhất: Inter**, nhúng sẵn (`styles/cfc-fonts.css`, `assets/fonts`, giấy phép OFL). Không gọi Google Fonts, không thêm font khác, không dùng `font-mono`.
- Bậc cỡ: `text-2xs` 11 · `text-xs` 12 · `text-sm` 14 (mặc định nội dung) · `text-base` 16 · `text-lg` 18 · `text-2xl` 24 (tiêu đề trang) · cỡ lớn hơn chỉ cho số liệu và Trang chủ.
- Không viết cỡ tùy ý kiểu `text-[13px]`.

## Khuôn trang

- Mọi trang trong khung menu mở đầu bằng `PageHeader` (`components/ui`). HR dùng `HrPageHeader`, Booking/Office dùng `BookingPageHeader`; cả hai gọi chung `PageHeader`.
- Lề và bề rộng do `DashboardLayout` đặt. Trang không tự thêm padding ngoài hoặc `max-w` riêng.
- Nội dung đặt trong `Surface`/thẻ trắng viền mảnh; bảng có đầu bảng chữ nhỏ in hoa.
- Trạng thái tải/lỗi/trống: `HrLoading`, `HrError`, `HrEmpty`. Phân trang: `HrPagination`. Nút: `Button`.
- Form dài hoặc chi tiết dùng **trang riêng**, không dùng popup. Popup chỉ cho xác nhận ngắn.

## Màu

| Token | Dùng cho |
| --- | --- |
| `--cfc-canvas`, `--cfc-mist` | Nền trang, nền ô icon |
| `--cfc-navy` | Menu trái (xanh lá rất đậm; tên giữ để tương thích) |
| `--cfc-emerald`, `--cfc-emerald-dark` | Mục đang chọn, nhãn nhóm, nhấn |
| `--cfc-cobalt`, `--cfc-brand-gradient` | Nút chính, liên kết |
| `--cfc-ink`, `--cfc-muted`, `--cfc-border` | Chữ, chữ phụ, viền |

`gray-*` và `slate-*` của Tailwind đã ánh xạ về cùng một bảng xám. Xanh dương, vàng, đỏ chỉ dùng khi mang nghĩa (thông tin, chờ, lỗi, loại lịch).

## Điều hướng

- Mọi trang có nút **Trang chủ**. Menu chỉ hiện chức năng của ứng dụng đang mở; trang Thông báo và Hồ sơ giữ menu của ứng dụng vừa rời.
- Bộ lọc danh sách đặt trên URL để quay lại không mất.
- Chuyển động tôn trọng `prefers-reduced-motion`; đổi bộ lọc không được làm nhảy bố cục.
