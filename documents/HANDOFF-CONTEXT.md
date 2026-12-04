# Bàn giao ngữ cảnh phiên làm việc trước

Tài liệu này dùng làm ngữ cảnh mở đầu cho một phiên Claude mới khi tiếp tục lập kế hoạch mở rộng CFCBase.

## 1. Trạng thái hiện tại

### 1.1 Giai đoạn công việc

> **Cập nhật 04/12/2026:** phần lập kế hoạch dưới đây là lịch sử. Nền tảng (SSO nội bộ theo quyền ứng dụng, Home), Booking mở lại và Office (MVP + Phase 1–3) **đã được triển khai trên nhánh dev** (chưa deploy). Chưa làm: chuyển sang nhiều subdomain/SSO cookie liên miền (Phase 1 gốc), Office giai đoạn sau (máy quét vật lý, chữ ký số, UI chụp QR trên máy tính, báo cáo email tổng hợp), tách máy (Phase 5). Trạng thái hiện hành: [PROJECT_SUMMARY](PROJECT_SUMMARY.md), quyết định: [DECISIONS](DECISIONS.md), việc tồn: [TECH_DEBT](TECH_DEBT.md).

- Giai đoạn lập kế hoạch ban đầu: mở rộng CFCBase thành nền tảng đa ứng dụng kiểu Base, gồm **Home · HR · Booking · Office**. Plan được viết khi chưa có code; mỗi Phase chỉ bắt đầu khi người dùng yêu cầu rõ ràng.
- File plan nguồn:
  `/home/kali/.claude/plans/h-y-bi-n-th-nh-techlead-sunny-rossum-of-281fa211-cb4b-43d2-8ea9-9d3ef85ec2eb.md`

### 1.2 Các quyết định kiến trúc chính trong plan

#### Modular monolith, không dùng microservices

- Chọn **modular monolith** vì đội phát triển chỉ khoảng 1–2 người, tải dự kiến nhỏ và các domain dùng chung người dùng, phòng ban, thông báo và dữ liệu nền tảng.
- Toàn hệ thống tiếp tục là **một repo, một pipeline và một JAR Spring Boot** để triển khai, nhưng tách ranh giới module rõ trong code để có thể tách máy sau này nếu thật sự cần.
- Dự kiến có module nền tảng dùng chung và module Office mới; HR, Health và Booking hiện có được giữ theo phạm vi của chúng.
- Dùng kiểm thử kiến trúc để giữ ranh giới phụ thuộc giữa module.
- Không đưa vào kiến trúc hiện tại các thành phần không cần thiết như Keycloak, Kafka/RabbitMQ, Kubernetes, Elasticsearch hoặc database riêng cho từng module.

#### Topology đích

- Các ứng dụng dùng các subdomain riêng:
  - `home.cfc.io.vn`: đăng nhập tập trung, Home launcher và quản trị quyền ứng dụng.
  - `hr.cfc.io.vn`: HR và các chức năng hiện hành liên quan.
  - `booking.cfc.io.vn`: Booking.
  - `office.cfc.io.vn`: Office.
- Cloudflare Tunnel định tuyến cả bốn hostname về **cùng một JAR Spring Boot**. Backend nhận diện `Host` để phục vụ đúng SPA.
- Mỗi app gọi API qua chính origin của mình; frontend là một codebase nhưng có nhiều build target riêng cho Home, HR, Booking và Office.
- Domain cũ `cfcbooking.io.vn` dự kiến được giữ chuyển tiếp trong khoảng 1–3 tháng để không làm gãy API và tích hợp cũ, sau đó mới bỏ.
- HR phải giữ nguyên các route hiện có như `/manager/hr/*` để tránh gãy deep link, test và bộ lọc dựa trên URL.

#### SSO giữa các subdomain

- Chỉ có một điểm đăng nhập tại `home.cfc.io.vn/login`; Google login cũng đặt tại đây.
- Refresh token dự kiến nằm trong cookie dùng chung cho domain:
  `HttpOnly; Secure; SameSite=Lax; Domain=cfc.io.vn; Path=/api/v1/auth`.
- Access token chỉ giữ trong bộ nhớ JavaScript. Khi khởi động, mỗi app gọi endpoint refresh để nhận phiên từ cookie chung.
- App chưa có phiên chuyển về Home kèm `returnTo`; chỉ chấp nhận hostname thuộc allowlist để tránh open redirect.
- Logout phải xóa phiên Redis và cookie toàn domain, tức đăng xuất một app là đăng xuất tất cả app.
- Các endpoint dùng cookie phải kiểm tra `Origin` theo allowlist. Giai đoạn chuyển tiếp vẫn nhận refresh token trong body để giữ tương thích ngược.
- Cần kiểm tra `io.vn` trong Public Suffix List trước khi triển khai thực tế; việc kiểm tra `Origin` vẫn bắt buộc dù kết quả ra sao.

#### Quyền theo ứng dụng

- Plan đề xuất bảng mới `plt_app_access(user_id, app_code, app_role)` để lưu quyền theo app.
- `users.role = ADMIN` có toàn quyền hệ thống và là vai trò duy nhất được quản trị/cấp hoặc thu quyền ứng dụng.
- Quyền HR tiếp tục lấy từ `users.role` hiện có (`MANAGER`, `HR_STAFF`) và phải được giữ nguyên 100%.
- Booking dự kiến có vai trò `USER` và `APPROVER`; Office dự kiến có `MEMBER`, `CLERK` và `ADMIN`.
- Chỉ cho đăng nhập khi tài khoản đang hoạt động và người dùng có vai trò hệ thống được phép hoặc có ít nhất một quyền app. Tài khoản `EMPLOYEE` chưa được cấp app vẫn bị chặn.
- Quyền phải được kiểm tra từ dữ liệu phía server ở mỗi request; không tin trường quyền do client gửi lên. WebSocket CONNECT phải áp dụng cùng điều kiện đăng nhập.

### 1.3 Lộ trình Phase 0–5

| Phase | Nội dung dự kiến | Lưu ý |
| --- | --- | --- |
| 0 | Chuẩn bị domain/DNS, kiểm tra Public Suffix List và khả năng tương thích thư viện; ghi nhận quyết định kiến trúc | Không sửa code |
| 1 | Nền tảng SSO, quyền theo app, Home launcher, nhiều subdomain và kế hoạch chuyển domain | Là nền móng phải làm trước |
| 2 | Mở lại Booking tại `booking.cfc.io.vn` | Khôi phục chức năng hiện có, không tự mở rộng tính năng |
| 3 | Office MVP | Văn bản, duyệt TGĐ, ủy quyền, gắn người, thảo luận, giao việc và thông báo bền vững |
| 4 | Office nâng cao | Sổ/cấp số, phiên bản, liên kết, nhắc hạn, xuất/quét, OCR và tìm kiếm full-text |
| 5 | Tách module sang máy khác trong LAN | Chỉ thực hiện khi có nhu cầu vận hành thực tế |

### 1.4 Các rủi ro chính đã nêu trong plan

| Rủi ro | Hướng giảm thiểu trong plan |
| --- | --- |
| Cấu hình cookie SSO sai làm người dùng không đăng nhập được | Có cờ bật/tắt cookie, tiếp tục nhận token trong body; thử host-only trên domain cũ trước khi bật cookie dùng chung domain |
| Cho `EMPLOYEE` đăng nhập có thể làm lộ API legacy | Giữ fallback mặc định từ chối; kiểm thử ma trận 401/403; không làm thay đổi kết quả kiểm thử bảo mật HR |
| Cột MySQL `ENUM` trong bảng legacy gây khó khi thêm loại thông báo | Dùng Java migration theo mẫu migration hiện có trước khi thêm giá trị mới |
| Chuyển domain làm gãy Telegram, Apps Script, Web Push hoặc OAuth | Thực hiện theo checklist chuyển domain và giữ API trên host cũ trong thời gian chuyển tiếp |
| Lộ công văn mật do quy tắc xem không đồng nhất | Chỉ có một policy quyền xem và kiểm thử để điều kiện xem trực tiếp trùng với kết quả truy vấn danh sách |
| Mất thông báo nếu tiến trình dừng sau khi commit nghiệp vụ | Dùng transactional outbox, retry và cơ chế chống gửi trùng |
| Mất file Office | Backup kho file cùng database và phải thử quy trình restore |
| Phình phạm vi theo mô hình Base có quá nhiều ứng dụng | Giữ phạm vi MVP chặt và yêu cầu duyệt riêng từng Phase |

### 1.5 Bốn quyết định người dùng đã chốt

1. Người duyệt công văn mặc định là **TGĐ**, cấu hình này được phép để trống cho tới khi có tài khoản TGĐ; TGĐ có thể ủy quyền cho người khác.
2. Sau khi duyệt, cả **TGĐ** (thông qua `@tag` trong ý kiến duyệt) và **văn thư** đều có thể gắn người nhận hoặc người xử lý.
3. Chỉ người được **Admin cấp quyền** mới được đăng nhập.
4. Thứ tự triển khai là **nền tảng SSO + Home → Booking → Office**.

## 2. Việc KHÔNG liên quan tới nhiệm vụ chính (bỏ qua)

Nhánh việc tại subproject `suc-khoe-cfc` đã hoàn tất: đã sửa giao diện và lỗi Telegram `fetch failed` do Node.js Happy Eyeballs/`autoSelectFamily` bằng `net.setDefaultAutoSelectFamily(false)` cùng `dns.setDefaultResultOrder('ipv4first')` trong `server/index.mjs`; việc này không liên quan tới CFCBase và không cần làm tiếp.

## 3. Việc cần làm tiếp theo

Đây chỉ là gợi ý bàn giao, không thay cho quyết định của người dùng:

1. Đọc [PROJECT_SUMMARY](PROJECT_SUMMARY.md) để biết hiện trạng (mục này mô tả kế hoạch ban đầu, nhiều phần đã triển khai).
2. Chỉ bắt đầu phần chưa làm (xem ghi chú cập nhật đầu mục 1) khi người dùng yêu cầu rõ ràng.
3. Trước khi sửa code, đọc lại `AGENTS.md` ở gốc repo và các tài liệu được file đó chỉ dẫn.
4. Không refactor ngoài phạm vi được giao và không tự mở rộng business flow.
5. HR là domain đang chạy chính; mọi thay đổi liên quan phải giữ nguyên 100% hành vi, route và kiểm thử bảo mật hiện có.
6. Booking chỉ được mở lại trong phạm vi đã duyệt; Office là domain mới nên cần triển khai thận trọng theo từng Phase, giữ các bất biến nghiệp vụ và bảo mật đã thống nhất.

