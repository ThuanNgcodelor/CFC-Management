# Tổng hợp dự án CFC Base

Cập nhật 04/12/2026. Trang này mô tả **hệ thống đang có trong source** để người mới nắm nhanh. Chi tiết nghiệp vụ ở [Master Context](PROJECT_MASTER_CONTEXT.md); khi khác nhau, code và schema là nguồn đúng.

## 1. Hệ thống gồm những gì

Một ứng dụng web nội bộ, đăng nhập một lần rồi chọn ứng dụng ở **Trang chủ** (`/`). Mỗi người chỉ thấy ứng dụng ADMIN đã cấp.

| Ứng dụng | Đường dẫn | Dùng để | Trạng thái |
| --- | --- | --- | --- |
| Trang chủ | `/` | Chọn ứng dụng | Dev |
| Nhân sự (HR) | `/manager/hr` | Hồ sơ, thử việc, LĐ phổ thông, tăng/giảm, nâng lương, chấm công, thưởng ca đêm, phiếu lương Telegram, sổ sức khỏe, báo cáo | Production (bản trước 30/11) |
| Booking | `/booking`, `/rooms`, `/cars` | Đặt phòng họp, xe; duyệt; quản lý phòng và xe | Mở lại, dev |
| Office | `/office` | Công văn: soạn, duyệt, ủy quyền, ban hành, gắn người, thảo luận, giao việc, lịch công văn, nhắc hạn email, xuất/nhập hàng loạt | MVP, dev |
| Quản trị hệ thống | `/admin/users` | Tài khoản, phân quyền, nhật ký phân quyền, duyệt hồ sơ, hạ tầng mạng | Dev (phân quyền mới) |

**Chưa deploy (dev, 04/12/2026):** Trang chủ, phân quyền theo ứng dụng, Booking mở lại, Office (gồm đổi ổ lưu tệp, nhập/xuất hàng loạt, đánh số, nhắc hạn), gửi tài khoản Sổ sức khỏe, sửa số hợp đồng ở trạng thái READY, đổi gói `com.booking` → `com.cfc`. Trạng thái production đã xác nhận gần nhất (23/11) ghi ở [mục lục](README.md).

## 2. Ai được làm gì

| Quyền | Được làm |
| --- | --- |
| ADMIN | Toàn quyền mọi ứng dụng; người duy nhất tạo tài khoản và cấp quyền |
| MANAGER / HR_STAFF | Vào HR theo phạm vi vai trò. Không tự có quyền Booking hay Office |
| Đặt lịch | Đặt và hủy lịch của mình |
| Quản trị phòng họp / Quản trị xe | Duyệt, thêm và sửa đúng loại tài nguyên đó |
| Dùng Office | Xem văn bản được cấp, thảo luận, nhận việc; có thể được chọn làm người duyệt |
| Văn thư | Soạn, gửi duyệt, gắn người trong kho được giao quản lý |
| Quản trị Office | Cấu hình kho, loại, người duyệt mặc định; xem mọi văn bản kể cả bảo mật |

- Đăng nhập cần tài khoản đang hoạt động và ít nhất một ứng dụng. Không có tự đăng ký.
- Quyền kiểm tra ở mỗi request: thu hồi là mất hiệu lực ngay.
- **Phòng ban và phân quyền của nền tảng tách riêng với phòng ban HR**; không đồng bộ hai danh sách.

## 3. Kiến trúc

```mermaid
flowchart LR
  U[Trình duyệt / PWA] -->|HTTPS| T[Cloudflare Tunnel]
  T --> J[Một JAR Spring Boot 4 / Java 21 kèm React SPA]
  J --> D[(MySQL 8 + Flyway)]
  J --> R[(Redis: phiên đăng nhập, OTP)]
  J --> F[(Kho tệp Office: CFC_FILES_ROOT)]
```

Modular monolith: một bản deploy, chia module theo package.

| Package backend | Phụ trách |
| --- | --- |
| `auth` | Đăng nhập, JWT, OTP |
| `account` | Người dùng, phòng ban nền tảng, quyền ứng dụng, nhật ký phân quyền |
| `booking` | Phòng, xe, lịch, duyệt |
| `office` | Công văn |
| `platform` | Kho tệp, hàng đợi thông báo bền vững (outbox) |
| `notification` | Thông báo trong app, push, email |
| `hr`, `health` | Nhân sự và sổ sức khỏe |
| `infrastructure` | Hạ tầng mạng |

Schema: Hibernate giữ bảng legacy; Flyway giữ `hr_*`, `plt_*`, `ofc_*` và hạ tầng (V1–V50).

## 4. Luồng chính

- **Booking:** người dùng đặt → chờ duyệt → quản trị đúng loại duyệt hoặc từ chối. Chỉ duyệt yêu cầu đang chờ; phòng/xe bảo trì không nhận lịch.
- **Công văn:** văn thư soạn → người duyệt (TGĐ mặc định, có thể ủy quyền) duyệt kèm @người xử lý → ban hành. Văn bản đã ban hành không sửa được, chỉ thu hồi.
- **HR:** nhập Excel → xem trước → kiểm tra → xác nhận; dữ liệu đã chốt không sửa trực tiếp. Chi tiết từng phân hệ trong Master Context.

## 5. Chạy và kiểm tra

| Việc | Lệnh |
| --- | --- |
| Test backend | `cd backend && ./mvnw test` (cần `JAVA_HOME`) |
| Kiểm tra frontend | `cd frontend && npm run lint && npm run build` |
| Test tiện ích frontend | `node --test frontend/src/utils/*.test.js frontend/src/api/*.test.js` |

Lần chạy gần nhất (dev, 04/12/2026): backend 566 test, 0 lỗi, 59 bỏ qua; test tiện ích frontend (`node --test`) 26 đạt; lint 0 lỗi, 10 cảnh báo cũ.

## 6. Trước khi deploy bản mới (30/11 – 03/12)

1. Backup DB, deploy **thủ công** lần đầu: V41–V50 chưa có trong `auto-migrations.json`. V43 đổi kiểu cột `notifications.type`; V44–V45 thêm luồng gửi tài khoản Sổ sức khỏe; V46–V50 thêm ổ lưu tệp đổi được, nhập hàng loạt, cây thư mục, đánh số, chụp QR và nhắc hạn của Office.
2. Đặt `CFC_FILES_ROOT` ngoài thư mục release và **đưa vào backup** trước khi dùng Office thật.
3. Cấp quyền Booking/Office cho từng người: hệ thống không tự cấp cho MANAGER.
4. Cấu hình Office: kho, loại văn bản, văn thư, người duyệt mặc định.
5. Gửi email và Web Push chưa kiểm chứng trên dev.
6. **`application.yml` thật trên server không nằm trong git**: sau khi đổi gói `com.booking` → `com.cfc` phải sửa `schema_filter_provider` thành `com.cfc.system.config.LegacySchemaFilterProvider`, nếu không app dừng với `ClassNotFoundException` (đã gặp trên Fedora).

## 7. Việc còn lại

- Chuyển sang `home|hr|booking|office.cfc.io.vn` (cần domain nằm trên Cloudflare), rồi bỏ `cfcbooking.io.vn`.
- Office giai đoạn sau: tích hợp máy quét vật lý (TWAIN/WIA — chụp qua điện thoại mới có backend: **chưa có giao diện frontend** — xem TECH_DEBT), chữ ký số, giao diện máy tính cho phiên chụp QR.
- Báo cáo nhắc nhở công văn quá hạn/sắp đến hạn gửi qua **email** cho nhiều người nhận có cấu hình (ADMIN nhận toàn bộ, từng trưởng phòng nhận theo phạm vi riêng) — chưa làm; hạ tầng `OfficeExpiryReminderJob`/`OfficeNotifier` hiện tại gửi email theo participant của từng văn bản, chưa có báo cáo tổng hợp định kỳ kiểu sheet theo nhóm người nhận cấu hình được.
- Nợ kỹ thuật và bảo mật: [TECH_DEBT](TECH_DEBT.md). Quyết định đã chốt: [DECISIONS](DECISIONS.md).
