# CFCBase — Master Context hiện hành

> **Ngày tổng hợp:** 30/11/2026 (bản dev); bằng chứng production 23/11/2026 (Asia/Ho_Chi_Minh); trạng thái source và production được phân biệt bên dưới.
> **Mục đích:** bản đồ duy nhất để hiểu, vận hành và tiếp tục phát triển repository CFCBase.
> **Nguyên tắc:** code, migration và cấu hình hiện tại là nguồn sự thật; tài liệu cũ hoặc ảnh giao diện chỉ dùng để đối chiếu.

[Tổng hợp dự án](PROJECT_SUMMARY.md) · [Chuẩn giao diện](UI_GUIDE.md) · [Mục lục toàn bộ tài liệu](README.md) · [Tổng hợp sức khỏe](EMPLOYEE_HEALTH_IMPLEMENTATION_SUMMARY.md) · [Vận hành CI/CD](DEPLOYMENT_CICD_PLAN.md)

## Trạng thái được xác nhận ngày 23/11/2026

Nguồn bằng chứng: log Fedora và ảnh giao diện do người dùng gửi trong phiên; lần tổng hợp này không đăng nhập hoặc ghi production.

| Hạng mục | Đã xác nhận | Giới hạn |
| --- | --- | --- |
| Production | Release `04a663be4bd8e4a670a2a3da0fb7653c9fb5e52a`, backend/tunnel active, MySQL/Redis chạy | Trùng main tại lần kiểm tra 07:41 ngày23/11, không phải cam kết luôn là HEAD mới nhất |
| CI/CD | Deploy `success`; timer đã kiểm tra và bỏ qua build/restart khi SHA không đổi | CI/migration gate và khóa chống chạy đồng thời vẫn áp dụng |
| Backup | Backup trước kích hoạt thành công, gzip18MB, đang giữ24bản theo log | Không phải bằng chứng đã thử restore trên production |
| Sổ sức khỏe | Quản trị nội bộ đã lên server; đã kích hoạt gói lịch sử:83 dòng nhập,936 dòng nguồn chờ | Số dòng nguồn có lặp giữa sheet, không phải số người; chưa có bằng chứng công bố thật |
| Lịch sử2023/2024 | Có lô Tổng hợp lần lượt208/256 dòng chờ | Ghép người/xung đột cần rà soát; không xác nhận toàn bộ bằng tên |
| Kết quả2025 | Lô Gián tiếp83 dòng đã nhập,2 dòng chờ | Dữ liệu còn lại nằm các lô lịch sử; không phải mất dữ liệu |
| Khám2026/cổng cá nhân | Chưa có file khám2026; cổng cá nhân mặc địnhOFF trong source | Deploy quản trị không tự công bố/cấp mã/bật cổng |
| Hạ tầng mạng | Đã có source nền tảng, màn nhập credential MikroTik | Chưa có bằng chứng mới kết nối router/Ruijie/syslog/Wi-Fi/camera thật |

**Bước nghiệp vụ tiếp theo:** Hồ sơ sức khỏe để xem83 dòng đã nhập; Nhập dữ liệu →2025 Gián tiếp để xử lý2 dòng chờ; sau đó2024 Tổng hợp và2023 Tổng hợp. Các sheet con dùng đối chiếu/bổ sung. Không cần upload lại khóa khi đã thấy số dòng.

> Các phần ghi ngày cũ và bàn giao dev bên dưới là bằng chứng theo thời điểm; trạng thái23/11 ở trên được ưu tiên khi có mô tả “chưa deploy”, gate nội bộOFF hoặc số test cũ.

## 1. Phạm vi sản phẩm

CFCBase là hệ thống web nội bộ của CFC gồm Trang chủ, HR, Booking, Office và Quản trị. Từ 27/07/2026 chỉ phát triển HR; ngày 30/11/2026 người dùng mở lại Booking và mở Office theo quyền từng ứng dụng.

| Khu vực | Trạng thái source hiện tại | Ghi chú |
|---|---|---|
| HR core | Đang phát triển | Hồ sơ, biến động, roster, danh mục, hợp đồng, tài liệu, thử việc, LĐPT và import nâng lương theo ngày hiệu lực |
| OCR hồ sơ | Đã có | Gemini/Groq cấu hình trong `hr_system_settings`, key lấy từ DB hoặc env |
| Payroll Telegram | Đã có | Import Excel → campaign → gửi/retry qua bot; nhân viên dùng Telegram, không dùng React HR |
| Attendance | Hành chính đã có; ca sản xuất Phase 1–6 hoàn tất local | Hành chính giữ luồng cũ; Công nhân/KCS đã có import, matcher, review, sự cố, miễn chấm, UI riêng và xuất bảng công ngang |
| Tổng hợp đi trễ/TONGHOP Attendance | Đã có bản CFCBase | Chỉ tính batch đã xác nhận, có KPI/lọc/xuất Excel; Apps Script vẫn là nguồn đối chiếu nghiệp vụ |
| Google Apps Script ngày phép | API đọc đã có | `/api/v1/hr/sync/leave-roster` hiện được permit trong Security; cần bổ sung cơ chế secret/API key khi harden |
| Booking phòng/xe | Mở lại 30/11/2026 (dev) | Quyền theo ứng dụng: Đặt lịch / Quản trị phòng họp / Quản trị xe do ADMIN cấp; giữ URL cũ `/rooms`, `/cars`, `/admin/approvals`; chưa deploy |
| Office (công văn) | MVP trên dev 30/11/2026, chưa deploy | Soạn, duyệt (TGĐ mặc định, ủy quyền), ban hành, gắn người, thảo luận, công việc; xem mục Office |

Đã có xác nhận release và nhập lịch sử sức khỏe như bảng23/11 ở trên. Những con số nhân sự trong migration/Excel và kết quả dev bên dưới không tự trở thành số liệu production.

Kế hoạch ngày 04/11/2026: [hoàn thiện Tổng quan, tra cứu, điều hướng và hai báo cáo nhân sự](HR_REPORTING_UX_PLAN.md). **Phase 0–3 đã triển khai local**: Tổng quan đếm riêng ứng viên `IN_PROBATION`, Tổng hồ sơ vẫn chỉ đếm employee; các nhãn Chờ tiếp nhận/Chờ xác nhận/Đã nghỉ việc phân biệt đúng ngữ cảnh. Thẻ thử việc chỉ dẫn vào phân hệ khi vai trò được phép.

Theo yêu cầu 05/11/2026, [kế hoạch Quản lý hạ tầng mạng và camera](NETWORK_AND_CAMERA_INTEGRATION_PLAN.md) có nền tảng Phase 1–6: ADMIN inventory/audit, collector RouterOS một router (tắt mặc định), overlay Alloy→Loki, đồng bộ DHCP/ARP theo yêu cầu, topology và tài sản nhập thủ công. V31–V33 chứa schema hạ tầng. Rà soát MCP 06/11 xác nhận UI/API đã lên production nhưng inventory active rỗng và router UNKNOWN/checkedAt null; chưa có bằng chứng kết nối router, syslog hoặc switch/AP thật. Sau rà soát đã bổ sung local màn ADMIN Kết nối MikroTik: nhập URL/tài khoản/mật khẩu, test chỉ đọc, lưu AES-256-GCM trong DB với khóa tệp ngoài checkout; cấu hình WEB ưu tiên env fallback và dùng chung health/IPAM. Parser hỗ trợ resource mảng/object và alias env có mặc định đóng gói. Chưa deploy V33 hoặc nghiệm thu kết nối router thật. Wi-Fi clients/CAPsMAN, discovery Ruijie, neighbor, WAN probe, correlation/alert và camera chưa hoàn thành. Chi tiết khoảng trống và thứ tự nghiệm thu ở mục 17 của plan; không thêm Kafka/RabbitMQ.

Phase 4 bổ sung trạng thái employee `INTAKE_STOPPED` (“Dừng tiếp nhận”) cho hồ sơ `DRAFT` không tiếp tục tuyển. Hồ sơ vẫn thuộc tổng nhân sự nhưng không được tính đang làm/đã nghỉ. ADMIN/MANAGER có thể dừng và khôi phục; dừng sẽ hủy các Tăng `DRAFT` trong cùng transaction, giữ nguyên liên kết và audit, khôi phục chỉ đưa hồ sơ về `DRAFT`. Chẩn đoán tham chiếu là API chỉ đọc và giới hạn theo role quản lý.

Phase 5 có bản đầu ở `/manager/hr/reports`: biểu đồ/bảng quân số theo tháng, danh sách nghỉ việc, lọc theo năm/tháng/nhóm/hợp đồng/đơn vị/lý do, drill-down movement và xuất Excel. Quy tắc đã chốt: số cuối kỳ theo hiệu lực ngày cuối kỳ, người nghỉ và lượt nghỉ tách riêng, hợp đồng xét tại ngày báo cáo; nhóm dùng nhóm hiện tại vì chưa có lịch sử snapshot. HR_STAFF chỉ có GET đọc/xuất. Còn đối chiếu fixture, test quyền API và test giao diện; truy vấn projection còn nạp timeline movement lớn. Chưa deploy. Chi tiết: [Phase 5](HR_REPORTING_UX_PHASES.md#7-phase-5--báo-cáo-quân-số-và-nghỉ-việc).

Phase 6 lưu trạng thái lọc/kỳ/phân trang lên URL ở Chấm công hành chính, Thưởng ca đêm, Nhập dữ liệu, Nâng lương, Danh mục, Nhật ký, Chấm công sản xuất và Telegram. File upload, form và preview không đưa lên URL. Đã build/lint local; chưa kiểm tra mọi hành trình từng màn với API thật.

Nhân sự, Thử việc, LĐ phổ thông, Danh sách tháng và Tăng/Giảm giữ điều kiện đã áp dụng trên URL, nguồn quay lại nội bộ và vị trí cuộn trong phiên. Tăng/Giảm lọc/sort tại DB trước phân trang, tách người xử lý/thời điểm xử lý và loại bản điều chỉnh. Bộ nhập chứng từ chỉ gợi ý đuôi cho Tăng, người dùng sửa được mọi phần; số lưu là chuỗi đầy đủ, không tự cấp số và không sửa cơ chế sinh số hợp đồng. Excel Tăng dùng số chứng từ của biến động khi có, giữ nguồn số hợp đồng làm fallback cho lịch sử thiếu số chứng từ.

Checklist, bằng chứng và giới hạn local: [các phase triển khai HR và báo cáo](HR_REPORTING_UX_PHASES.md). Phase 0–4 và 6 đã triển khai local; Phase 5 có bản đầu nhưng còn hạng mục nghiệm thu. Không có xác nhận deploy.

## 2. Kiến trúc hiện hành

Kế hoạch [Sổ sức khỏe nhân viên](EMPLOYEE_HEALTH_PLAN.md) có Phase 0–9. Phase 1–2 đã triển khai/test dev trong package `health`: V34 nền danh mục/quyền, V35 staging/profile/lịch sử đính chính; UI nhập Excel chọn sheet/tiêu đề/ánh xạ, ghép người, preview phân trang, KEEP/REPLACE có lý do và xác nhận từng phần. Parser/hash ngoài transaction, ghi batch; nguồn/SID và phiên bản preview chống nhập trùng/ghi đè cũ. Kết quả chỉ ở vòng rà soát, không tự công bố, không sửa HR hoặc dùng tài liệu/feed HR chung. Backend/UI opt-in mặc định tắt; không deploy/import thật. Full backend offline H2 307 test (5 skipped cũ) khi opt-in khảo sát ba workbook; 18 integration Phase 2, 13 nhóm UI Phase 2 và 7 regression Phase 1 đạt. [Bàn giao Phase 2/dev](EMPLOYEE_HEALTH_PHASE2_DEV.md). Baseline lịch sử, so sánh/xuất/công bố/tra cứu thuộc phase sau. CCCD/mã nhân viên được chọn để định danh tra cứu, cơ chế xác minh/retention còn cần review trước mở dữ liệu thật. Năm 2026 chưa khám; không suy kết luận cá nhân từ việc thiếu file.

Phase 3 sức khỏe (11/11/2026): người dùng cho phép đọc API HR cfcbooking và sao chép tối thiểu vào dev, chọn Tổng hợp làm nguồn ban đầu. Snapshot riêng có 398 ID/mã/tên, bổ sung ngày sinh cho 249 hồ sơ liên quan; không sao chép CCCD/liên hệ/lương. Parser kiểm kê 1.019 dòng nguồn, 549 SID và 23 dòng công việc; H2 riêng có 10 lô, 83 lượt đã nhập/2.216 kết quả, 936 dòng nguồn còn chờ, không công bố hoặc tạo dữ liệu 2026. Công cụ test-only từ chối MySQL/TCP; backup/restore DB dev khớp, retry không tạo trùng. Phân loại I–V được kiểm tra, có đính chính pending kèm nguồn/lý do/lịch sử riêng. Người dùng đã xác nhận năm 2023/2024 theo SID; có thao tác xác nhận năm trên dòng chờ hiện có, giữ ID/lịch sử và các lỗi khác. Không suy ngày khám hoặc tự ghép chỉ theo tên. Chưa nghiệm thu toàn bộ baseline; timeline/so sánh được bổ sung ở Phase 4 bên dưới. Báo cáo xuất chính thức/cổng cá nhân và deploy chưa triển khai. [Bàn giao Phase 3](EMPLOYEE_HEALTH_PHASE3_DEV.md).

Phase 4 sức khỏe (11/11/2026) bổ sung tab Hồ sơ sức khỏe trong khung hiện có: tìm/lọc/sort/paging tại DB, URL giữ ngữ cảnh khi mở người rồi Back/Forward; timeline tối đa 10 năm, nhiều lượt cùng năm, phân loại raw, kết quả/provenance phân trang; so sánh 2–6 lượt cùng người, phân trang theo chỉ tiêu/đơn vị/phương pháp. Thiếu dữ liệu không thành 0; chỉ NUMBER đủ metadata/số chính xác/thứ tự thời gian mới có chênh lệch/biểu đồ trung tính. API health riêng chỉ ADMIN/MANAGER/no-store, projections và query theo tập, không thêm schema/cache/dependency. Import review thêm lọc trạng thái tại DB và raw ngày/năm sinh nguồn để ghép. Bản dev đọc được 83 hồ sơ đã nhập 2025; lịch sử thật 2023–2024 còn chờ quản trị xác minh liên kết ở Phase 3, không bịa dữ liệu để demo. Chưa có tệp PDF/ảnh cá nhân trong nguồn, chưa tạo kho upload hoặc nối tài liệu HR chung. Báo cáo xuất có ở Phase 5 bên dưới; công bố/cổng cá nhân thuộc phase sau. [Bàn giao Phase 4](EMPLOYEE_HEALTH_PHASE4_DEV.md).

Phase 5 sức khỏe (11/11/2026) thêm thống kê theo phạm vi và xuất Excel cá nhân/tập thể, PDF cá nhân; giữ nhiều lượt/năm, raw/nguồn/ô thiếu, dùng chung quy tắc so sánh Phase 4 và tách người với lượt/mẫu số. Snapshot read-only theo tập, tạo file ngoài transaction; ADMIN/MANAGER/no-store, không tự công bố. Excel streaming với spool private dọn sau xuất; giới hạn phạm vi/dung lượng và một export/instance để giữ RAM. Dữ liệu đơn vị lịch sử chưa có nên báo rõ chưa thống kê được, không suy gói khám đầy đủ. API dev thật tải được file; benchmark giả 20.000 kết quả đạt với JVM heap 256 MiB. Chưa nghiệm thu Excel/LibreOffice desktop/MySQL hoặc duyệt mẫu xuất. [Bàn giao Phase 5](EMPLOYEE_HEALTH_PHASE5_DEV.md).

Phase 6 sức khỏe (12/11/2026) đã có hàng đợi theo đợt, xem trước ID/token cố định, duyệt nội dung hiện tại, công bố/thu hồi hàng loạt theo transaction từng người và khóa/mở đợt độc lập. Snapshot theo revision bất biến; bản cao nhất phải PUBLISHED mới được xem/tải, thu hồi không lùi sang bản cũ. Import/metadata đổi yêu cầu rà soát/công bố lại, không đổi bản đã phát hành. V36 bổ sung hash/lý do/review và LONGTEXT, không đưa vào auto-deploy. API ADMIN/MANAGER/no-store; Phase 7 anonymous chưa mở. Full H2 352 test (5 skip cũ) đạt; UI dev thật thấy 83 người năm 2025 đang chờ rà soát, 0 publication, không phát hành dữ liệu thật. [Bàn giao Phase 6](EMPLOYEE_HEALTH_PHASE6_DEV.md).

```mermaid
flowchart TB
    Browser[React + Vite PWA] -->|HTTPS| Tunnel[Cloudflare Tunnel / reverse proxy]
    Tunnel --> Backend[Spring Boot 4.0 / Java 21]
    Backend --> Security[JWT filter + Spring Security RBAC]
    Security --> HR[HR REST controllers/services]
    Security --> Legacy[Legacy booking/auth/notification controllers]
    HR --> MySQL[(MySQL 8 booking_db)]
    HR --> Redis[(Redis 7 token + OTP/session data)]
    Backend --> Flyway[Flyway V1..V40]
    HR --> Gemini[Google Gemini REST]
    HR --> Groq[Groq OpenAI-compatible REST]
    HR --> Telegram[Telegram Bot API/webhook]
    Backend --> RouterOS[RouterOS REST HTTPS read-only, optional]
    RouterOS --> Alloy[Alloy UDP syslog receiver, optional]
    Alloy --> Loki[(Loki, 168h retention, optional)]
    AppScript[Apps Script QuanLyNgayPhep] -->|GET leave-roster| Backend
    Browser -->|WSS/SockJS| Backend
```

### Runtime và công nghệ

- Backend: Spring Boot **4.0.0**, Java **21**, Spring MVC, JPA/Hibernate, Security, WebSocket/STOMP, Redis, Mail, Actuator.
- Database: MySQL 8; các đối tượng HR do Flyway sở hữu. `LegacySchemaFilterProvider` ngăn Hibernate tự tạo/sửa/xóa bảng `hr_*`, `plt_*`, `ofc_*`.
- Migration trong source hiện có: **V1 đến V50** (V29, V37, V43 là Java). Con số55 bảng `hr_*` là mốc HR trước các module hạ tầng/sức khỏe, không phải tổng schema hiện tại. V27 thêm lịch sử nâng lương, snapshot bậc/ngạch/chu kỳ/ngày hiệu lực và import type `SALARY_RAISE`; V28 thêm trạng thái rà soát, ngày theo dõi lại và index danh sách tới hạn. V29 mở rộng role HR_STAFF trên bảng users legacy. Màn hình Mẫu Word và ONLYOFFICE đã tắt: menu/route không truy cập được, API editor không đăng ký khi flag tắt, script triển khai không khởi động Document Server và dừng container cũ. Việc xuất/xem/tải hợp đồng DOCX và dữ liệu mẫu đã có vẫn hoạt động. [Ghi chú vận hành](HR_WORD_EDITOR_SETUP.md).
- File Excel/DOCX: Apache POI 5.4.1; hợp đồng DOCX dùng mẫu classpath mặc định hoặc phiên bản active trong kho DB. `HrDocxEngine` thay biến xuyên qua các Word run. Hướng dẫn cài đặt Document Server: [ONLYOFFICE Setup](HR_WORD_EDITOR_SETUP.md).
- Frontend: React **19.2**, React Router **7**, Vite **8**, Tailwind CSS **4**, Axios, `react-datepicker`, `xlsx`, Lucide, PWA Workbox.
- Token: access JWT ngắn hạn, refresh JWT lưu cookie/Redis; API HR phân quyền theo ADMIN/MANAGER và phạm vi giới hạn của HR_STAFF (mục 6), trừ các route được permit riêng.

## 3. Cây thư mục source (đã loại `.git`, `target`, `node_modules`, `dist`, `.DS_Store`)

```text
CFCBase/
├── .cursorrules
├── .gitignore
├── AGENTS.md
├── docker-compose.yml
├── Danh sách nhân sự 2026.xlsx
├── HUONG_DAN_CAI_TELEGRAM_NHAN_PHIEU_LUONG.md
├── backend/
│   ├── pom.xml, mvnw, mvnw.cmd
│   └── src/
│       ├── main/java/com/cfc/system/
│       │   ├── BookingSystemApplication.java
│       │   ├── config/ (AsyncConfig, DataSeeder, EmployeeDataSeeder, FlywayConfig,
│       │   │   HrProbationJobTemplateSeeder, LegacySchemaFilterProvider,
│       │   │   SecurityConfig, WebConfig, WebPushConfig, WebSocketConfig)
│       │   ├── auth/ (từ 30/11/2026 gom theo chức năng)
│       │   │   ├── controller/AuthController, dto/ (login, refresh, logout, OTP, Google)
│       │   │   ├── security/ (JwtAuthFilter, JwtUtils)
│       │   │   └── service/ (AuthService, OtpService, OtpMailService)
│       │   ├── notification/
│       │   │   ├── controller/ (NotificationController, PushSubscriptionController), dto/
│       │   │   ├── entity/ (Notification, PushSubscription), enums/ (NotificationType, NotificationPriority)
│       │   │   ├── event/ (NotificationEvent, NotificationEventListener), repository/
│       │   │   └── service/ (NotificationService, PushService, PushSubscriptionService,
│       │   │       EmailService, EmailTemplateService)
│       │   ├── booking/
│       │   │   ├── controller/ (BookingRoom, BookingCar, Approval, Resource, Dashboard)
│       │   │   ├── dto/, entity/ (BookingRoom, BookingCar, ApprovalStep, Room, Vehicle,
│       │   │   │   VehicleType), enums/ (BookingStatus, ApprovalStatus, RoomStatus), repository/
│       │   │   └── service/ (BookingRoomService, BookingCarService, ApprovalService, DashboardService)
│       │   ├── account/ (User, Department, RoleEnum, UserStatus, ProfileUpdateRequest; UserController,
│       │   │   DepartmentController, ProfileUpdateRequestController; UserAdminService, UserProfileService,
│       │   │   AccountRegistrationService, ProfileUpdateRequestService)
│       │   ├── office/ (api, entity, repository, service: công văn)
│       │   ├── platform/ (files: kho tệp; outbox: thông báo bền vững)
│       │   ├── controller/SpaForwardController (vỏ SPA), dto/ApiResponse (dùng chung mọi module)
│       │   └── hr/
│       │       ├── api/ (HrManagementController, HrActivityController,
│       │       │   HrWorkforceController, HrImportController, HrAttendanceController,
│       │       │   HrProbationController, HrOnboardingController, HrEmployeeDocumentController,
│       │       │   HrEmploymentContractController, HrOcrController, HrPayrollController,
│       │       │   HrTelegramController, HrLeaveSyncController, TelegramWebhookController,
│       │       │   HrActorResolver, HrActivityQueryService, HrApiException* )
│       │       ├── api/dto/ (attendance, audit, employee documents, contracts, imports,
│       │       │   leave, movements, OCR, onboarding, payroll, probation, roster, Telegram DTOs)
│       │       ├── dto/HrApiDtos.java
│       │       ├── entity/ (31 HR entities/support classes: employee, employment, identity,
│       │       │   insurance, contacts, leave, movements, roster, imports, catalogs,
│       │       │   probation, contracts, documents, payroll, Telegram, audit, settings)
│       │       ├── enums/ (attendance, employee, employment, import, movement, roster,
│       │       │   probation, payroll, Telegram, document và catalog enums)
│       │       ├── importer/ (baseline/workforce parsers, persistence, preview, payload
│       │       │   retention, actor, issue và contract classes)
│       │       ├── repository/ (Spring Data repository cho từng HR aggregate)
│       │       └── service/ (HrManagementService, HrWorkforceService, HrRosterProjectionService,
│       │           HrImport*, HrAttendanceService, HrProbationService, HrOnboardingService,
│       │           HrEmploymentContractService, HrEmploymentContractDocumentService,
│       │           HrEmployeeDocumentService, HrExcelExportService, HrLeave*, HrOcrService,
│       │           HrPayroll*, HrTelegram*, HrSystem/Telegram client)
│       ├── main/resources/
│       │   ├── application.yml
│       │   ├── db/migration/V1__...sql đến V50__...sql (V29, V37, V43 là Java ở db/migration)
│       │   └── hr/templates/ (employment-contract-general-labor-template.docx,
│       │       employment-contract-office-template.docx, labor-book-template.xlsx,
│       │       probation-contract-template.docx, workforce-export-template.xlsx)
│       └── test/java/com/cfc/system/ (unit, API, schema, migration và integration tests)
├── deployserver/
│   ├── linux/ (build-prod.sh, run.sh, stop-prod.sh, backup-database.sh,
│   │   restore-database.sh, capture-legacy-table-counts.sh, verify-hr-phase1.sh,
│   │   install-backup-timer.sh, desktop files, systemd service/timer)
│   └── window/ (build-prod.bat, run.bat, start-tunnel.bat, stop-prod.bat)
├── documents/
│   ├── PROJECT_SUMMARY.md              # tổng hợp dự án, đọc đầu tiên
│   ├── UI_GUIDE.md                     # chuẩn font, màu, khuôn trang
│   ├── PROJECT_MASTER_CONTEXT.md       # file master này
│   ├── TECH_DEBT.md                    # nợ kỹ thuật thực tế sau audit
│   ├── DECISIONS.md                    # nhật ký quyết định kiến trúc
│   ├── CONFIG_AND_CACHE.md             # sổ theo dõi config & cache
│   ├── DATABASE_BACKUP.md              # quy trình backup & restore DB
│   ├── WORKER_ATTENDANCE_USAGE_GUIDE.md# cẩm nang sử dụng ca sản xuất
│   ├── HR_WORD_EDITOR_SETUP.md         # hướng dẫn ONLYOFFICE document server
│   └── HR_GENERAL_LABOR_OCR_CAPTURE.md # đặc tả OCR chụp CCCD qua điện thoại
├── frontend/
│   ├── package.json, package-lock.json, vite.config.js, index.html
│   ├── public/ (logo, OG image, robots, sitemap, offline, PWA icons)
│   └── src/
│       ├── App.jsx, App.css, index.css, main.jsx, sw.js
│       ├── api/ (base/auth/storage, user, profile, approval, booking, dashboard,
│       │   notification, push/resource và toàn bộ hr*Api.js)
│       ├── components/ (ui, admin, booking, calendar, HR và PWA/push components)
│       ├── contexts/NotificationContext*, hooks/usePushNotifications.js
│       ├── layouts/ (DashboardLayout + app-shell sidebar/topbar/mobile/footer/menu)
│       ├── pages/ (home, office, booking, admin, Login/Profile/ForgotPassword, Admin*, Booking*,
│       │   và pages/hr: Overview, Employees, Forms, Probation, GeneralLabor,
│       │   Catalogs, Imports, Movements, Rosters, Audit, Telegram, Payroll, Attendance)
│       ├── styles/ (cfc-fonts.css, cfc-design-system.css, hr-responsive.css)
│       └── utils/ (roleNavigation, hr, documents, onboarding, datetime, downloads,
│           notification, appBadge)
└── scripts/ (database/Excel/template inspection, HR schema verification,
    Apps Script/document helpers và compiled fixture data)
```

Danh sách file đầy đủ hơn theo package nằm trực tiếp trong các thư mục source; không đưa các artifact build/cache vào bản đồ vì chúng được sinh lại.

## 4. Backend HR — luồng nghiệp vụ

### 4.1 Hồ sơ và danh mục

`HrManagementController` + `HrManagementService` cung cấp overview, tìm kiếm/phân trang nhân sự, CRUD hồ sơ và CRUD ba danh mục: phòng ban, chức vụ, điều kiện lao động. `HrActorResolver` lấy actor từ principal JWT; audit lưu trong `hr_audit_events`.

Phase 3 bổ sung tab Lịch sử trong hồ sơ: biến động theo nhân sự và nhật ký sửa `HR_EMPLOYEE`, có phân trang và trạng thái điều chỉnh. Tab thông tin nhắc các ô hồ sơ cơ bản còn thiếu. Phase 4 bổ sung tab Hợp đồng, nhắc thời hạn 30 ngày, danh sách/tải lại các bản Word bất biến và tạo bản Word mới. API do `HrEmployeeProfileController`/`HrEmployeeProfileQueryService` cung cấp, dùng schema V16 hiện có. Tài liệu `HR_PHASE_3_4_GUIDE.md` cũ không có trong checkout; tra cứu flow hiện hành ở mục4 này và [kế hoạch UX nhân sự](HR_REPORTING_UX_PLAN.md).

### 4.2 Import baseline/workforce và biến động

- `HrImportController` nhận workbook baseline/workforce, tạo batch, preview, validate, confirm và rollback.
- `HrSalaryRaiseController`/`HrSalaryRaiseService` nhận file nâng lương, ghép theo `MS`, chặn mismatch DB/file, hỗ trợ mức tương lai, rollback và lịch sử lương. `HrSalaryReviewService` phân nhóm nhân viên quá hạn/30/60/90 ngày, lưu kết quả rà soát hoặc ngày hoãn và ghi audit; ngày tới hạn không tự nâng lương.
- `HrBaselineWorkbookParser`/`HrWorkforceSnapshotImportService` chuẩn hóa dữ liệu Excel và kiểm tra checksum hợp đồng fixture.
- `HrWorkforceService` quản lý tăng/giảm, adjustment, confirm/cancel hàng loạt và optimistic row version.
- `HrRosterProjectionService` dựng quân số theo kỳ từ baseline + movement đã confirm; roster có vòng đời draft/open/closed/reopen.
- Dữ liệu import thô có retention job; không log payload PII.

### 4.3 Thử việc, onboarding và hợp đồng

`HrProbationService` quản lý ứng viên, template công việc, trạng thái start/pass/fail, sinh HĐTV DOCX và chuyển thành draft nhân sự. `HrOnboardingService` tiếp nhận LĐ phổ thông. `HrEmploymentContractService` và `HrEmploymentContractDocumentService` sinh/lưu tài liệu HĐLĐ bất biến từ template; `HrEmployeeDocumentService` lưu tài liệu đính kèm và hỗ trợ view/download/delete.

### 4.4 OCR

**Bổ sung 10/09/2026 — chỉ Thêm LĐ phổ thông:** phiên chụp điện thoại cùng tài khoản, QR gắn riêng từng form, ảnh/kết quả qua DB + WebSocket invalidation và đối soát API. Có review chống ghi đè trường nhập tay, hủy/hoàn tất/TTL, Flyway **V20** thêm `hr_ocr_capture_sessions` và `hr_ocr_capture_images`. Chưa nghiệm thu hai thiết bị/production. [Cách dùng và triển khai](HR_GENERAL_LABOR_OCR_CAPTURE.md). Các thống kê V19/34 bảng phía trên là snapshot cũ, sau V20 là 36 bảng HR.

`HrOcrService` nhận nhiều ảnh multipart và trả JSON hồ sơ để form React tự điền. Provider/model/key được lưu ở `hr_system_settings`, có thể fallback sang `GEMINI_API_KEY`/`GROQ_API_KEY` từ environment.

- Mặc định source hiện tại: Gemini `gemini-3.6-flash`, Groq `qwen/qwen3.6-27b`.
- Các tên model cũ được normalize trước khi gọi; lỗi 401/403/404 được chuyển thành mã lỗi OCR rõ ràng.
- Groq thử JSON mode, nếu `json_validate_failed` thì retry prompt-only rồi parser JSON nội bộ kiểm tra tiếp.
- API key không được trả nguyên văn trong DTO/UI; không commit key thật.

### 4.5 Payroll và Telegram

`HrPayrollService`/`HrPayrollWorkbookParser` import file lương; `HrPayrollCampaignService` tạo campaign, start, xem delivery và retry. `HrTelegramService` quản lý bot settings, QR/common link, registrations, verify/reject, revoke binding, summary và export. `TelegramWebhookController` nhận callback từ Telegram. Nhân viên chỉ dùng bot; HR/Admin thao tác trên React.

### 4.6 Ngày phép

`HrLeaveSyncService` xuất roster active hoặc cả nhân sự đã giảm theo kỳ tháng cho Apps Script. CFCBase giữ hạn mức/phép gốc và trạng thái nhân sự; giao dịch `used_days` của ứng dụng ngoài không nằm trong module này.

### 4.7 Gửi tài khoản Sổ sức khỏe (heal.cfc.io.vn)

`HrHealthPortalImportService`/`HrHealthPortalWorkbookParser` đọc file Excel danh sách tài khoản đã được tạo sẵn ở hệ thống ngoài `heal.cfc.io.vn` (ứng dụng `suc-khoe-cfc`, tạo tài khoản hàng loạt ngay trong app đó rồi xuất file PIN tạm — xem một lần, tối đa 400 người/lượt; mã nhân viên, tên đăng nhập, PIN tạm, địa chỉ web, có thể kèm cột **Email** tùy chọn); CFCBase chỉ gửi email thông báo (`EmailService.sendHealthPortalAccountEmail`) — không gọi API hay tạo/đồng bộ tài khoản sang hệ thống đó. Nguồn email: ưu tiên cột Email trong chính file; nếu dòng không có mới tra `HrEmployeeContact.workEmail`/`personalEmail` theo mã nhân viên như dự phòng. Một API duy nhất `/api/v1/hr/health-portal/import?dryRun=&rowNumbers=` gọi hai lần: xem trước (không gửi, không lưu; mỗi dòng kèm `previouslySentAt` nếu mã NV đã từng được gửi thành công ở batch trước) rồi xác nhận — HR tick chọn từng dòng muốn gửi (`rowNumbers`; mặc định tick dòng khớp và CHƯA từng gửi, bỏ tick sẵn dòng đã gửi để tránh gửi trùng khi tải lại file đã sửa), dòng khớp nhưng không chọn lưu `emailStatus=SKIPPED`. Chặn gửi trùng file y nguyên bằng SHA256. PIN chỉ tồn tại trong bộ nhớ lúc xử lý request; bảng `hr_health_portal_batches`/`hr_health_portal_rows` (V44, mở rộng `email_status` ở V45) không có cột PIN.

## 5. Attendance hiện hành trong CFCBase

Nguồn đối chiếu lịch sử là dự án Attendance/Apps Script ngoài checkout này; không giả định có các tài liệu đó trong repository. Luồng CFCBase được mô tả bên dưới:

1. UI `/manager/hr/attendance` tải cấu hình và lịch sử import; cấu hình có dòng tiêu đề, cột mã/tên/ngày, cột giờ G/H/I/J, khung check-in/out, giờ chuẩn, grace và danh sách mã miễn chấm.
2. Có thể chọn nhiều `.xlsx/.xls/.xlsm` qua `/imports/batch`; SHA-256 chống import trùng.
3. Backend Apache POI đọc ngày Excel numeric hoặc chuỗi `yyyy-MM-dd`, `d/M/uuuu`, `d-MMM-yy` (ví dụ `01-Jul-26`) và các biến thể đã khai báo.
4. Lấy check-in sớm nhất trong 04:00–09:00 và check-out muộn nhất trong 15:00–20:00 (theo config).
5. Chỉ có một phía: tự điền phía còn thiếu bằng default; nếu default bỏ trống thì dùng giờ chuẩn, cuối cùng là **07:30/16:30**. Gắn trạng thái `AUTO_FILLED` và lý do.
6. Không có lượt chấm: giữ nguyên dòng với `NO_PUNCH`; không coi là lỗi để không làm mất ngày nghỉ, cuối tuần hoặc ngày máy không ghi nhận.
7. Mã miễn chấm: lưu `EXCLUDED`, công bằng 0. File format vẫn xuất toàn bộ dòng; file `CONG_...` quy đổi excluded/no-punch = 0.
8. `/export` sinh file sạch 8 cột (STT, mã, tên, phòng ban, ngày, thứ, lần 1, lần 2); `/cong-export` sinh bảng pivot nhân viên × ngày; `DELETE /imports/{id}` xóa batch và record liên quan.
9. Batch phải được xác nhận trước khi vào tổng hợp tháng. `/summary` và `/summary/export` chỉ đọc batch `CONFIRMED`, khử trùng mã nhân viên/ngày và tính KPI đi trễ, về sớm, đúng giờ.

Phần tổng hợp cốt lõi của Apps Script **Lateness → TONGHOP** đã có trong CFCBase; các dashboard biểu đồ chuyên sâu vẫn là phần mở rộng. Tài liệu `ATTENDANCE_MIGRATION_PLAN.md` cũ không có trong checkout; dùng mô tả hiện hành tại đây và [audit tìm kiếm](ATTENDANCE_SEARCH_AUDIT.md). Script `verify-hr-phase1.sh` đã được cập nhật để kiểm tra schema đầy đủ đến V28/55 bảng.

### 5.1 Chấm công ca sản xuất — Phase 1–7 local

V21 bổ sung pipeline độc lập cho Công nhân/KCS, không thay đổi luồng hành chính V15/V16:

- Giữ bất biến mọi dòng ngày và lượt chấm gốc G–J; không tự tạo giờ chấm giả.
- Policy `OFFICE`, `PRODUCTION_WORKER`, `KCS`; miễn chấm là ngoại lệ có thời hạn riêng.
- Matcher ghép ca cùng ngày, qua ngày và đầu tháng kế tiếp; import tháng mới tự tính lại batch `PREVIEWED` tháng trước có cùng mã nhân viên, đồng thời ngăn dùng trùng lượt ra đầu tháng giữa hai batch. Kết quả chỉ nhận 0/1/1,5/2 công.
- Ca đêm `CN_18_5` nhận 1,5 công và 50.000 đồng; trường hợp thiếu/mơ hồ đi vào `NEEDS_REVIEW`.
- Có tính lại theo revision, quyết định có lý do, history trước/sau, sự cố máy draft/analyze/confirm/cancel và miễn chấm tạo/hủy.
- Tab **Ca sản xuất** nằm cạnh tab **Hành chính**, có KPI, bộ lọc Công nhân/KCS/cần kiểm tra/sự cố/đã xác nhận, bảng review responsive, cấu hình ca/ngưỡng công/chính sách nhân viên/miễn chấm và chi tiết read-only sau khi chốt.
- Tổng hợp chỉ đọc import `CONFIRMED`; file Excel có sheet **Bảng công** đủ ngày 1–31 và sheet **Đối soát**. ADMIN/MANAGER/HR_STAFF có thể mở khóa chấm công với lý do; việc mở khóa vẫn kiểm tra phiên bản dữ liệu và đánh dấu kết quả thưởng liên quan cần tính lại.
- Tổng quan nhân viên được phân trang/tìm kiếm tại database; tháng đang chọn được nhớ trên trình duyệt. Trạng thái tháng/tìm kiếm/bộ lọc được giữ trên URL; bản sửa tìm kiếm09/11 đã bỏ polling30giây, tải lại theo tháng và thao tác refresh/mutate (xem audit). Chỉ số **Ca đêm + tăng ca** bằng số ca đêm cộng số ca có mức 2 công và cũng được ghi vào file Excel xuất.
- Thưởng ca đêm chốt theo nhân viên thuộc file đã xác nhận; file chờ cùng tháng chỉ chặn khi có MS trùng trong nhóm xét thưởng. File chờ khác MS được báo phạm vi và chốt tiếp sau. Tiến độ 12/24 trên màn hình là số tháng đã chốt thưởng, không phải số ca hợp lệ của tháng đang xem.
- Modal đối soát Excel ca đêm đọc bảng xí nghiệp có `MS` hoặc `MV`, `Họ và tên`, `Công ca đêm` trong 30 dòng đầu; nếu cùng dòng có cả `MS` và `MV`, ưu tiên bảng `MS` bên trái. `Tích 12/24` là cột tùy chọn. Đây là đối soát trên trình duyệt, không import/chốt dữ liệu thưởng vào DB. Đóng modal bằng ESC hoặc nút đóng rồi mở lại trong cùng tháng vẫn giữ file và kết quả; thay tháng hoặc chọn file khác thì bắt đầu đối soát mới. Ở tab Thử nghiệm, kết quả đối soát tự tính lại khi quyết định chấm công thử thay đổi. Nút xuất tạo file `.xlsx` và giữ liên kết tải lại trong modal; khi dữ liệu đối soát đổi thì liên kết cũ hết hiệu lực. Trên màn nhỏ, modal dùng toàn màn hình và thẻ đối chiếu theo nhân viên; desktop giữ bảng nhiều cột.
- Màn Thưởng ca đêm lấy lịch sử chốt và quyền lợi nháp theo lô cho các nhân viên của tháng, tránh truy vấn riêng từng người khi xem trước; bảng nhân viên chỉ render lại khi danh sách từ API đổi. Cách xem/lọc theo tháng và phân trang giao diện được mô tả ở mục tiếp; vẫn cần đo API/render trên dữ liệu production nếu còn chậm.
- Trang Thưởng ca đêm có hai cách xem: Theo tháng tìm mã/tên, lọc trạng thái và phân trang 50 người trong dữ liệu tháng đã tải; Theo nhân viên tìm trên danh sách nhân sự toàn hệ thống rồi xem 12 hoặc 24 tháng gần nhất, tổng công/ca đêm từ file ca sản xuất `CONFIRMED`, kết quả đã chốt thưởng, nhãn tích lũy 12/24 sau từng tháng và chi tiết từng ngày. Tháng chưa có file đã chốt khác với tháng có file nhưng không có ngày công của người đó. Tổng công chỉ để xem số thực tế, không tự gắn nhãn “đủ công/chuyên cần”; nhãn tích lũy chỉ đếm tháng đã chốt đạt điều kiện thưởng. Tra cứu này chỉ đọc, không ghi vào công hay thưởng.
- Đã kiểm thử local B124: đủ 31 ngày, tổng 45 công, đúng 5 ca đêm ngày 04–08 và phụ cấp 250.000 đồng. Ngày 18 là ca ngày thiếu lượt vào do mất điện; quyết định thủ công giữ lượt vào trống, dùng lượt ra 17:24 và tự ghép lại chuỗi ngày sau mà không ghi đè các mốc thủ công.
- Phase 7 đã bổ sung feature flag, chế độ SHADOW có cảnh báo/watermark Excel, gate local một lệnh, healthcheck V21/schema/seed/API trong deploy Linux và rollback không xóa dữ liệu.

API backend nằm dưới `/api/v1/hr/attendance/production`. Source và gate local Phase 7 đã hoàn tất; deploy SHADOW và nghiệm thu production vẫn chưa thực hiện. Tài liệu kế hoạch/rollout Phase7 cũ không có trong checkout. Dùng [hướng sử dụng](WORKER_ATTENDANCE_USAGE_GUIDE.md) và [runbook triển khai hiện hành](DEPLOYMENT_CICD_PLAN.md). Log23/11 đã xác nhận verifierV21 đạt và flag enabled/shadow=false; đây không thay nghiệm thu toàn bộ nghiệp vụ chấm công.

## 6. Phân quyền và đăng nhập

**Mô hình từ 30/11/2026 (dev): quyền theo ứng dụng, ADMIN toàn quyền cấp.** Sau đăng nhập mọi tài khoản về trang Home `/` (giống home.base.vn), chỉ thấy ô ứng dụng được cấp.

| Ứng dụng | Quyền do ADMIN cấp | Lưu ở đâu |
|---|---|---|
| HR | Vai trò `users.role`: MANAGER (Quản lý nhân sự) hoặc HR_STAFF (Nhân viên nhân sự); quy tắc HR giữ nguyên | `users.role` |
| Booking | `BOOKING_USER` (đặt/hủy lịch của mình), `BOOKING_ROOM_ADMIN` (duyệt/từ chối/hủy lịch phòng, thêm/sửa phòng), `BOOKING_CAR_ADMIN` (duyệt/từ chối/hủy lịch xe, thêm/sửa xe và loại xe); tick độc lập | `plt_user_app_permissions` (V41) |
| Office | `OFFICE_USER` (xem, thảo luận, nhận việc, có thể là người duyệt), `OFFICE_CLERK` (văn thư: soạn/gửi duyệt/gắn người trong kho có MANAGE), `OFFICE_ADMIN` (cấu hình; xem mọi văn bản kể cả bảo mật) | `/api/v1/office/**` cần `APP_OFFICE`; quyền từng văn bản ở `OfficeDocumentQueries` |
| Toàn hệ thống | `users.role = ADMIN`: mọi quyền mọi app, quản trị tài khoản và phân quyền | `users.role` |

- **Đăng nhập** khi tài khoản ACTIVE **và** có ít nhất một ứng dụng (vai trò HR hoặc một quyền Booking). EMPLOYEE không có quyền nào vẫn bị chặn ở login, Google login, refresh và WebSocket CONNECT.
- `AppAccessService` là nơi duy nhất tính ứng dụng/quyền. `JwtAuthFilter` đọc lại DB mỗi request và gắn authority `ROLE_<role>`, `APP_<app>` và tên quyền; thu hồi quyền có hiệu lực ngay (request kế tiếp nhận 401), không cần đăng xuất.
- Lời gọi API của người đã đăng nhập nhưng thiếu quyền trả **403 JSON** `ApiResponse` (`ApiSecurityResponse`), không đi qua servlet error dispatch (trước đây thành 401 nhầm "hết phiên").
- Mọi lần tạo tài khoản, cấp/thu quyền, đổi vai trò/trạng thái ghi vào `plt_permission_audit_events` (chỉ ghi thêm); ADMIN xem ở tab **Nhật ký phân quyền**.
- MANAGER không còn tự có quyền duyệt Booking (trước đây code gộp quyền HR với duyệt). Khi chuyển đổi không tự cấp quyền Booking cho ai; ADMIN tick sau.
- Tự đăng ký tài khoản (OTP) đã gỡ: chỉ ADMIN tạo tài khoản. Hồ sơ chờ duyệt cũ, nếu có, khi duyệt thành EMPLOYEE chưa có quyền. Quên mật khẩu giữ nguyên.

Webhook Telegram và `/api/v1/hr/sync/**` giữ nguyên cơ chế hiện tại.

HR_STAFF thấy Tổng quan, Nhân sự, Chấm công và Thưởng ca đêm. Tab **Thử nghiệm** nằm trong thanh tab của Chấm công; mục thử độc lập ở thanh bên đã bỏ. Mục Nhân sự cho xem danh sách, chi tiết, lịch sử, ngày phép, hợp đồng và xem/tải các tài liệu đã có; không thêm/sửa/xóa nhân sự, chỉnh ngày phép, tải lên/sửa/xóa tài liệu, tạo bản Word hoặc sửa Word. API nhân sự chỉ cho GET đối với role này; đọc danh mục phục vụ bộ lọc, không cho sửa danh mục. URL trực tiếp của các màn hình ngoài phạm vi hoặc form nhân sự bị chặn, đồng thời backend kiểm tra độc lập.

Tab Thử nghiệm đọc file Excel trong request, dùng parser và matcher ca sản xuất, cấu hình ca/công, chính sách nhân viên và miễn chấm hiện hành để trả kết quả tạm tính. Backend tra cứu mã nhân viên như luồng chính: ngày tự ghép của mã không có hồ sơ chuyển thành `NEEDS_REVIEW`; ngày `NO_PUNCH` vẫn là `NO_PUNCH`. Bảng tổng quan và form quyết định ca dùng chung với Chấm công ca sản xuất; tổng hợp công/ca đêm/tăng ca/cần xử lý theo cùng quy tắc. Mỗi quyết định thử gửi lại file gốc và các quyết định trong phiên để ghép lại chuỗi ca liên quan, không tạo import hoặc ghi bảng công. Đối soát dùng modal thưởng ca đêm hiện có và đọc cột `MS` của file xí nghiệp, hiển thị cả người chỉ có ở một bên. Không tạo qualification, entitlement hay audit event. Xem [hướng dẫn thử nghiệm](HR_ATTENDANCE_SANDBOX.md).

HR_STAFF được xử lý/chốt/mở khóa chấm công và chốt/mở khóa/duyệt/từ chối/hủy ngoại lệ thưởng ca đêm. Quyền ADMIN/MANAGER cũ giữ nguyên; MANAGER không được cấp thêm quyền duyệt thưởng ca đêm. Các quy tắc tính công, ngưỡng và số tiền thưởng không thay đổi. Hồ sơ cá nhân, thông báo và push vẫn dùng hạ tầng chung; không cấp quyền quản trị tài khoản, payroll, nâng lương, thử việc, tăng/giảm hoặc Booking cho HR_STAFF.

V29 là Java Flyway migration mở rộng enum `users.role` trên MySQL, giữ các giá trị cũ, nullability và default. Nếu bảng users chưa có, dùng VARCHAR, hoặc enum đã có HR_STAFF thì không ALTER; bảng users mới vẫn do Hibernate tạo theo mô hình legacy. Sau cập nhật backend, Admin tạo hoặc đổi vai trò tài khoản thành **Nhân viên nhân sự** tại Tài khoản. Tài khoản mới phải ACTIVE.

Admin có thể phân trang/tìm kiếm user, lọc role/status, tạo/cập nhật user kèm quyền ứng dụng, reset password và thu hồi toàn bộ session; không thể tự hạ quyền hoặc tự khóa tài khoản ADMIN đang đăng nhập.

Frontend `App.jsx`: `/` là trang Home chọn ứng dụng; `ProtectedRoute` yêu cầu ít nhất một ứng dụng; `HrRoute`, `BookingRoute`, `BookingAdminRoute`, `AdminRoute` chặn theo `utils/appAccess.js` (chỉ để hiển thị, backend kiểm tra độc lập). Menu bên trái chỉ hiện nhóm của ứng dụng đang mở (HR / Booking / Quản trị); nút lưới trên thanh trên quay về Home. Booking dùng lại URL cũ `/rooms`, `/cars`, `/admin/approvals/:id`, `/notifications`, thêm `/booking` và `/booking/resources`. Thông báo realtime (WebSocket, `NotificationShell` lazy) nạp cho **mọi trang** (bọc cả route Home và nhóm route `DashboardLayout` ở `App.jsx`, 03/12/2026) — không còn giới hạn theo khu Booking/Office; `/login` vẫn không tải `stompjs`/`sockjs` vì nằm ngoài hai route group đó. Trang Thông báo (`/notifications`) hỗ trợ sort (mới nhất/cũ nhất/chưa đọc trước/theo loại) và lọc theo nhóm (Công văn/Đặt chỗ/Tài khoản/Hệ thống) — cả hai resolve **ở backend** từ danh sách cố định (`NotificationController.resolveSort`/`resolveCategory`), không nhận field/direction thô từ client. Sidebar HR/Office gom các mục ít dùng vào nhóm con thu/mở được (`navigation.js` field `group`, `AppSidebar.jsx` `NavigationGroup`) để đỡ dài mà không mất mục nào; chế độ sidebar thu nhỏ bỏ qua nhóm, hiển thị phẳng.

Kiểm tra local 02/11/2026: 45 kiểm thử tập trung vào auth/role/migration/chấm công/thưởng đạt; bộ backend tổng thể còn hai lỗi thiếu fixture `CongXn.xlsx` (đã ghi TECH_DEBT), chưa chạy MySQL live hoặc deploy production. Frontend build đạt, lint 0 lỗi/10 cảnh báo nền; kiểm tra trình duyệt với API giả lập xác nhận menu desktop/mobile, hồ sơ chỉ đọc và chặn URL ngoài quyền. Bundle Thưởng ca đêm vẫn khoảng 914,62 kB (nợ kỹ thuật có sẵn), không thêm thư viện nặng.

## 7. API catalog hiện tại

### Auth và tài khoản

`POST /api/v1/auth/login|google|refresh|logout`, `POST /api/v1/auth/forgot-password/request-otp|forgot-password/reset` (tự đăng ký đã gỡ 30/11/2026); user/profile: `GET /api/v1/users`, `/me` (kèm `apps`, `permissions`), `/approvers`, registration approvals; `POST/PATCH /api/v1/users...` cho Admin kèm `permissions`; `GET /api/v1/users/permission-audit` (ADMIN).

### HR management/workforce

- `/api/v1/hr/overview`, `/employees`, `/employees/{id}`, `/catalogs/{type}`: GET/POST/PATCH.
- `/api/v1/hr/movements`, `/movements/{id}/adjustments|confirm|cancel`, bulk-confirm/bulk-cancel, delete draft; `/employees/{id}` delete draft.
- `/api/v1/hr/rosters`, `/rosters/{id}|/items`, open/close/reopen/delete; reconciliation.
- `/api/v1/hr/audit`, `/exports/month|year|labor-book/month|labor-book/year`.

### Import, hồ sơ, hợp đồng, OCR

- `/api/v1/hr/imports`: list, baseline/workforce multipart, preview, validate, confirm, rollback.
- `/api/v1/hr/health-portal/import?dryRun=`: xem trước/gửi email tài khoản Sổ sức khỏe (ADMIN/MANAGER); `/batches`, `/batches/{id}/rows` xem lịch sử (không có PIN).
- `/api/v1/hr/salary-raises/imports`: list/upload, preview, validate, confirm/rollback cho ADMIN hoặc MANAGER; lịch sử theo nhân viên nằm tại `/api/v1/hr/employees/{id}/salary-history`.
- `/api/v1/hr/salary-raises/reviews`: dashboard phân nhóm hạn rà soát; `PATCH /reviews/{employeeId}` cập nhật trạng thái/hoãn và yêu cầu ADMIN hoặc MANAGER.
- `/api/v1/hr/employees/{id}/documents` GET/POST/batch; `/employee-documents/{id}` GET/PATCH/DELETE, `/view`, `/download`.
- `/api/v1/hr/employment-contracts/{id}/documents` POST; `/employment-contract-documents/{id}/download` GET.
- `PATCH /api/v1/hr/employees/{employeeId}/employment-contract`: sửa số hợp đồng lao động chỉ khi hợp đồng còn `READY` (chưa qua Tăng nhân sự); ADMIN/MANAGER, khóa `rowVersion`, chặn trùng số, đồng bộ `HrEmployeeEmployment.contractNumber` (DECISIONS 03/12/2026). Luồng đạt thử việc → Tăng nhân sự truyền sẵn `decisionNumber`/`decisionDate` qua query param.
- `/api/v1/hr/employees/{id}/movements|profile-audit|contracts` GET có phân trang; `/employees/{id}/contracts/{contractId}/documents` GET metadata các bản Word.
- `/api/v1/hr/ocr/settings` GET/POST; `/ocr/extract-profile` multipart POST.
- `/api/v1/hr/probation/...` candidates, contracts/download, state transitions, job templates; `/onboarding/general-labor` POST.

### Payroll, Telegram, Attendance, sync

- Payroll: `/api/v1/hr/payroll/imports` GET/POST, preview, campaigns POST, campaign GET/start/deliveries/retry.
- Telegram: `/api/v1/hr/telegram/settings` GET/PUT, test-connection, common-link, registrations, employees, summary, verify/reject/revoke, export; webhook `/api/v1/integrations/telegram/payroll/webhook`.
- Attendance: `/api/v1/hr/attendance/settings` GET/PUT; `/imports` POST, `/imports/batch` POST, list, preview, confirm, export, cong-export, delete; `/summary` và `/summary/export`.
- Attendance ca sản xuất: `/api/v1/hr/attendance/production` gồm shift-policies, work-credit-rules, employee-policies, exemptions, imports/recalculate/confirm/reopen/punches, shifts/decision/adjustments/bulk-confirm, incidents/analyze/confirm/cancel và summary/export.
- Leave sync: `GET /api/v1/hr/sync/leave-roster?period=&activeOnly=`.

### Office (công văn, MVP 30/11/2026; Phase 1 lưu trữ/xuất/nhập 02/12/2026; Phase 2 cây thư mục/Gửi bởi/lưu trữ-xóa tạm 03/12/2026; Phase 3 đánh số/xuất zip/quét điện thoại 03/12/2026; Lịch công văn 03/12/2026; nhắc đến hạn/quá hạn 03/12/2026, dev)

Package `office/` (api, entity, repository, service) và `platform/` (kho file, outbox). Frontend `pages/office`, `components/office`, đường dẫn `/office/**`.

- Trạng thái: DRAFT → PENDING_APPROVAL → ISSUED → REVOKED; REJECTED hoặc rút lại thì sửa và gửi lại. ISSUED không sửa nội dung/tệp.
- Người duyệt: ưu tiên kho+loại, kho, loại, mặc định chung; đã cấu hình thì bắt buộc. Chưa cấu hình thì văn thư chọn người khác mình.
- Ủy quyền theo khoảng ngày (giờ Việt Nam), không chồng, không dây chuyền, kiểm lúc bấm duyệt; lịch sử ghi `on_behalf_of`. Người duyệt gốc vẫn duyệt được.
- Mọi thay đổi quy trình khóa dòng văn bản và kiểm `rowVersion`; duyệt đồng thời chỉ một người thắng, người kia 409.
- @ trong ý kiến duyệt thành người nhận. @ trong thảo luận không cấp thêm quyền xem. Chỉ gắn người đã có Office.
- Xem: người soạn/duyệt từ đầu; người nhận/theo dõi/được giao việc sau ban hành; thành viên kho (kể cả kho cha) xem bản ban hành không bảo mật; văn thư MANAGE xem mọi trạng thái không bảo mật. Không có quyền trả 404. Danh sách và mở chi tiết dùng chung một điều kiện cho phần quyền xem (`OfficeDocumentQueries.visible()`); riêng `canView()` bỏ qua lớp lọc hàng đợi (archived/trashed) để ADMIN/văn thư vẫn mở được văn bản trong Cất giữ/Thùng rác để khôi phục.
- Tên văn bản bảo mật không đưa vào thông báo/email.
- Thông báo ghi `plt_notification_outbox` cùng transaction, dispatcher gửi lại khi lỗi (tối đa 8 lần rồi DEAD). Booking/HR vẫn dùng listener sau commit, chung `NotificationDelivery`.
- File theo SHA-256 trên ổ gốc có thể đổi (`plt_file_storage_config`, V46 + `PlatformStorageRootService`/`PlatformStorageMigrationService`, ADMIN đổi tại `/admin/storage`), không lưu BLOB; kiểm đuôi và magic bytes.
- Xuất Excel (`OfficeExportService`, tối đa 5000 dòng) và nhập hàng loạt văn bản cũ đã scan (`OfficeImportService.preview`/`confirm`, Excel 8 cột + file PDF/ảnh kèm theo, tạo thẳng ISSUED, theo dõi qua `ofc_import_batches`/`ofc_import_batch_rows` V47).
- **Cây thư mục `CONTENT_GROUP`**: `OfficeCatalog` có `parentId` tự tham chiếu (giống `OfficeStorage`) và cờ `restricted`; thư mục `restricted` chỉ hiện với thành viên trong `OfficeCatalogMember` (ADMIN luôn thấy). Phạm vi toàn cục, không gắn theo kho.
- **"Gửi bởi" (`SENDER_GROUP`)**: danh mục `OfficeCatalog` quản lý riêng, không phải phòng ban nền tảng/HR; `OfficeDocument.senderGroupId` là tag tuỳ chọn song song với `senderUnit`/`senderDepartment` (text tự do), lọc được ở danh sách/xuất Excel.
- **Hết hạn/Cất giữ/Đã tạm xóa**: cờ lớp trên `Status`, không phải trạng thái mới. Hết hạn = `status=ISSUED && expiryDate < hôm nay` (`Queue.EXPIRED`). Cất giữ = `archived`/`archivedAt`/`archivedBy` (V48, `Queue.ARCHIVED`). Đã tạm xóa = `deletedAt`/`deletedBy` (`Queue.TRASH`), khôi phục bằng `OfficeLifecycleService.restore`. Chỉ văn bản **DRAFT** mới xóa cứng (dọn kèm participants/attachments/comments/tasks/views/favorites); ISSUED/REVOKED/PENDING_APPROVAL/REJECTED chỉ soft-delete, không bao giờ purge.
- **Đánh số tự động (Phase 3, V49)**: `OfficeCatalog.numberingTemplate` chỉ có ý nghĩa với `DOCUMENT_TYPE`, **mặc định tắt cho mọi loại cũ và mới** (cột không có giá trị mặc định, không backfill) — văn thư vẫn nhập `documentNumber` tay như trước trừ khi ADMIN chủ động điền mẫu (`{counter}`/`{bookcounter}`/`{day}`/`{month}`/`{year}`/`{publisher}`) cho một loại cụ thể. Bộ đếm sống trên "sổ văn bản" (`OfficeDocumentBook`, gắn kho + tuỳ chọn loại) qua `OfficeDocumentBookRepository.increment()` (một câu `UPDATE counter=counter+1`, khóa dòng ngầm trong transaction thay cho optimistic-retry). `OfficeNumberingService.generate()` chỉ được gọi khi tạo mới và template không rỗng; sửa văn bản không bao giờ sinh lại số. `manualOverrideAllowed` (mặc định `true`) cho văn thư giữ số tự gõ trong khi sổ vẫn tăng. `OfficeStorage.issuingUnitCode` cấp giá trị `{publisher}`. Cấu hình ở tab "Sổ văn bản" và trường mẫu số trong tab Danh mục (`OfficeSettingsSections.jsx`).
- **Xuất kèm file (zip, Phase 3)**: `OfficeExportService.export()` nhận thêm `Mode` (`EXCEL`/`ZIP`); chế độ zip gói `danh-sach-van-ban.xlsx` cùng toàn bộ tệp đính kèm của các văn bản được chọn (một thư mục/văn bản). Gom dữ liệu DB và đọc byte từ `FileStorage` tách rời đúng luật I/O-ngoài-transaction.
- **Quét trực tiếp bằng điện thoại (Phase 3, software-only)**: `OfficeCaptureService`/`OfficeCaptureController` (`/api/v1/office/captures`), bảng `ofc_capture_sessions`/`ofc_capture_images` (V49), mô hình giống `HrOcrCaptureService` nhưng bỏ OCR — ảnh chụp chỉ để số hoá thành tệp đính kèm thật qua `OfficeCaptureService.confirm()` (tái dùng `OfficeAttachmentService.upload()`). Phiên luôn gắn một văn bản đã tồn tại và còn sửa được. **Chưa có frontend** (nút mở mã QR, trang điện thoại, polling/WebSocket) — chỉ có API backend; xem TECH_DEBT.md. Không tích hợp máy quét vật lý (TWAIN/WIA).
- **Lịch công văn** (`/office/calendar`): xem văn bản theo tháng/tuần/ngày, dùng chung hạ tầng lịch của Booking (`react-big-calendar`, `useResponsiveCalendarView`, `CustomDateHeader`) nhưng CSS/class riêng `officeCalendar.css`/`.office-calendar` (03/12/2026) — Booking ẩn `.rbc-allday-cell` vì sự kiện có giờ, còn Office 100% sự kiện là `allDay` nên dùng chung CSS với Booking làm lưới trống hẳn (ẩn mất `.rbc-allday-cell`); Office ẩn `.rbc-time-content` (luôn trống) và giữ `.rbc-allday-cell`. Mỗi sự kiện hiển thị theo `issueDate`, nếu trống thì `expiryDate`, nếu cũng trống thì ngày tạo; tô màu bình thường/sắp đến hạn (≤7 ngày)/quá hạn theo đúng điều kiện của `Queue.EXPIRED`. `GET /api/v1/office/documents` nhận thêm `from`/`to` (ngày, tuỳ chọn) lọc theo đúng ngày hiển thị đó, qua cùng predicate hiển thị/hàng đợi của `OfficeDocumentQueries` — không có endpoint lịch riêng.
- **Nhắc đến hạn/quá hạn hiệu lực** (`OfficeExpiryReminderJob`, chạy theo lịch `app.office.expiry-reminder.cron`/`warn-days-before` trong `application.yml`, mặc định 7h sáng/báo trước 3 ngày): quét văn bản ISSUED còn hiệu lực (chưa cất giữ/chưa xóa tạm) có `expiryDate`, gửi `NotificationType.OFFICE_EXPIRING_SOON`/`OFFICE_EXPIRED` tới toàn bộ participant hiện tại qua `OfficeNotifier.document(...)` (email theo đúng `notifyEmail` của văn bản, không có đường gửi email riêng). Chặn lặp bằng hai cột `expiry_warned_at`/`expiry_overdue_notified_at` (V50) — mỗi cột chỉ set một lần nên job chạy lại hàng ngày không xử lý lại văn bản đã báo; `document.getId()` làm `sourceId` cho dedup phụ sẵn có của `NotificationService`. Chưa có endpoint ADMIN xem/kích job thủ công.

### Booking (mở lại 30/11/2026, dev)

Cần quyền ứng dụng Booking (`APP_BOOKING`): `/api/v1/bookings/rooms|cars`, `/api/v1/approvals/**` (duyệt/từ chối theo quyền quản trị phòng/xe, chỉ yêu cầu PENDING), `/api/v1/dashboard/client`, `/api/v1/resources/rooms|cars|vehicle-types` (GET cho người dùng Booking; POST/PUT phòng cho quản trị phòng, xe và loại xe cho quản trị xe; không xóa, dùng trạng thái). Xe bảo trì/ngưng sử dụng không nhận lịch mới (giống phòng). `/api/v1/dashboard/admin` chỉ ADMIN. Notifications, push subscriptions dùng chung; `GET /api/v1/departments` cho mọi tài khoản đã đăng nhập.

Trang chi tiết dùng loại yêu cầu `ROOM` hoặc `CAR` để hiển thị đúng người phụ trách trong mục Lịch sử xử lý khi yêu cầu đang chờ duyệt.

## 8. Database và migrations

### 8.1 Mốc lịch sử55 bảng HR trong V1–V28

`hr_excel_template_versions`, `hr_excel_import_batches`, `hr_excel_import_rows`, `hr_departments`, `hr_positions`, `hr_working_conditions`, `hr_employees`, `hr_employee_employment`, `hr_employee_identity`, `hr_employee_insurance`, `hr_employee_contacts`, `hr_employee_movements`, `hr_monthly_rosters`, `hr_monthly_roster_items`, `hr_audit_events`, `hr_probation_job_templates`, `hr_probation_candidates`, `hr_probation_contracts`, `hr_employee_leave_entitlements`, `hr_employment_contracts`, `hr_employment_contract_documents`, `hr_employee_documents`, `hr_system_settings`, `hr_telegram_registrations`, `hr_employee_telegram_bindings`, `hr_payroll_imports`, `hr_payroll_import_rows`, `hr_payroll_campaigns`, `hr_payroll_deliveries`, `hr_attendance_imports`, `hr_attendance_records`.

V17–V21 bổ sung 15 bảng, đưa tổng hiện tại lên 46: kho phiên bản mẫu Word, phiên ONLYOFFICE, OCR capture và 10 bảng chấm công ca sản xuất (`hr_attendance_shift_policies`, `hr_attendance_work_credit_rules`, `hr_employee_attendance_policies`, `hr_production_attendance_imports`, `hr_attendance_source_days`, `hr_attendance_punches`, `hr_attendance_incidents`, `hr_attendance_shifts`, `hr_attendance_shift_adjustments`, `hr_attendance_exemptions`).

V22–V27 bổ sung tối ưu phân trang, override công ngày, snapshot PDF payroll, năm bảng thưởng ca đêm và `hr_employee_salary_changes`, đưa tổng schema lên 55 bảng. V28 mở rộng snapshot employment để theo dõi quy trình rà soát nâng lương, không thêm bảng mới.

### 8.2 Lịch sử migration

| Version | Nội dung source |
|---|---|
| V1 | Tạo schema HR Phase 1: catalog, employee, employment, identity, insurance, contacts, movements, roster, import, audit |
| V2 | Payload retention/purge metadata cho import |
| V3 | Ứng viên thử việc, template công việc, hợp đồng thử việc |
| V4 | Liên kết movement điều chỉnh với movement gốc |
| V5 | Hạn mức phép năm và entitlement |
| V6 | Metadata onboarding/workforce group và hợp đồng lao động |
| V7 | Tài liệu hợp đồng lao động bất biến |
| V8 | Kho tài liệu đính kèm nhân sự |
| V9–V11 | Đồng bộ/khôi phục dữ liệu nhân sự 2026 và mã nhân viên theo SQL fixture |
| V12 | `hr_system_settings` cho OCR/provider/model |
| V13 | Đăng ký và binding Telegram |
| V14 | Import payroll, campaign, delivery |
| V15 | Import/record/configuration Attendance |
| V16 | Xác nhận batch Attendance, bộ đếm trạng thái, cấu hình tự điền và index tổng hợp tháng |
| V17 | Kho revision mẫu Word |
| V18 | Snapshot nội dung phiếu lương Telegram |
| V19 | Phiên chỉnh sửa Word qua ONLYOFFICE |
| V20 | Phiên OCR realtime hai thiết bị cho LĐ phổ thông |
| V21 | Chấm công ca sản xuất: raw day/punch, policy, matcher result, incident, exemption và adjustment |
| V22 | Index tối ưu tổng quan nhân viên chấm công sản xuất |
| V23 | Override mức công theo ngày/nhân viên |
| V24 | Bổ sung workflow gửi phiếu lương |
| V25 | Snapshot PDF phiếu lương |
| V26 | Chương trình và lịch sử thưởng ca đêm |
| V27 | Import nâng lương, lịch sử hiệu lực và snapshot bậc/ngạch/ngày tới hạn |
| V28 | Theo dõi trạng thái rà soát/hoãn nâng lương và index ngày tới hạn |
| V41 | `plt_user_app_permissions` (quyền ứng dụng) và `plt_permission_audit_events` (nhật ký phân quyền, chỉ ghi thêm); bảng mới, không sửa bảng cũ, không FK sang `users` vì DB mới do Hibernate tạo `users` sau Flyway |
| V42 | `plt_files`, `plt_notification_outbox` và 13 bảng `ofc_*` của Office; chỉ thêm bảng |
| V43 | Java: đổi `notifications.type` từ MySQL ENUM sang VARCHAR(64), giữ nguyên dữ liệu |
| V44 | `hr_health_portal_batches`, `hr_health_portal_rows` cho luồng gửi tài khoản Sổ sức khỏe; không có cột PIN |
| V45 | Mở rộng CHECK `email_status` của `hr_health_portal_rows` thêm `SKIPPED` (chọn từng dòng để gửi) |
| V46 | `plt_file_storage_config` (ổ gốc lưu file hiện tại, đổi được) |
| V47 | `ofc_import_batches`, `ofc_import_batch_rows` (nhập hàng loạt văn bản cũ, chỉ để audit) |
| V48 | `ofc_catalogs` thêm `parent_id`/`restricted`; `ofc_catalog_members`; `ofc_documents` thêm `sender_group_id`, `archived`/`archived_at`/`archived_by`, `deleted_at`/`deleted_by` |
| V49 | `ofc_catalogs` thêm `numbering_template`; `ofc_document_books`; `ofc_capture_sessions`, `ofc_capture_images` (đánh số tự động + quét trực tiếp bằng điện thoại) |
| V50 | `ofc_documents` thêm `expiry_warned_at`, `expiry_overdue_notified_at` (chặn lặp nhắc đến hạn/quá hạn hiệu lực), hai câu `ALTER TABLE` tách riêng (H2 chế độ MySQL không nhận nhiều cột trong một câu) |

Flyway cấu hình `baseline-on-migrate` mặc định false, `clean-disabled=true`, `out-of-order=false`. Database legacy chỉ được baseline sau backup đã kiểm tra; không chạy `clean` trên dữ liệu thật.

## 9. Frontend hiện hành

- `DashboardLayout` lấy section từ `navigation.js`; desktop sidebar và mobile bottom sheet dùng cùng metadata.
- HR pages lazy-load dưới `/manager/hr/*`; Admin pages dưới `/admin/*`.
- `baseApi.js` gắn Bearer JWT, tự refresh access token và đưa 401 về login; `authStorage.js` chỉ lưu snapshot user nhỏ trong cookie.
- UI Attendance dùng `react-datepicker` locale Việt cho month picker, chọn nhiều file, preview phân trang, xác nhận dữ liệu, KPI/tổng hợp tháng, export sạch/CONG/TONGHOP và delete.
- UI OCR gồm `HrOcrModal` và `HrOcrSettingsModal`; UI tài liệu có PDF/image inline, Word/Excel hiển thị thẻ tải xuống.
- PWA dùng `vite-plugin-pwa`/`src/sw.js`, web push qua `PushSubscriptionController`; không cache API động nếu chưa có invalidation.

## 10. Cấu hình, secrets và triển khai

`backend/src/main/resources/application.yml` hiện chứa các mặc định an toàn cho Flyway, retention payload và multipart (50 MB/file, 100 MB/request). Những cấu hình khác lấy từ environment/profile, gồm nhóm `spring.datasource.*`, `spring.data.redis.*`, `app.cors.allowed-origins`, `jwt.*`, `spring.mail.*`, `app.webpush.*`, `GEMINI_API_KEY`, `GROQ_API_KEY`, `cfc.telegram.bot-token`, `cfc.telegram.webhook-secret` và Google OAuth client id.

`docker-compose.yml` chạy MySQL 8 (`booking_db`) và Redis 7 (`booking_redis`) với volume bền vững. File compose hiện có giá trị mặc định dành cho local; **không dùng nguyên xi ở production và phải thay/rotate credentials**. `DataSeeder`/`EmployeeDataSeeder` cũng còn tài khoản/mật khẩu mẫu trong source, là rủi ro P0 cần loại khỏi production hoặc bắt đổi ngay lần đầu.

Quy trình Linux được chia thành:

1. `deployserver/linux/build-prod.sh`: `npm ci` + frontend build, Maven package bỏ qua test, smoke test Web Push, kích hoạt JAR.
2. `deployserver/linux/run.sh`: nạp `.env` cục bộ nếu có, start DB/Redis, backend systemd và Cloudflare Tunnel; có cờ `--initialize-hr-schema` cho baseline một lần.
3. `backup-database.sh`/`restore-database.sh`: backup gzip có lock, giữ số bản cấu hình được, restore thủ công có kiểm soát.
4. systemd timer chạy backup; các script Windows tương đương phục vụ môi trường Windows.

Kế hoạch CI/CD ở [DEPLOYMENT_CICD_PLAN.md](DEPLOYMENT_CICD_PLAN.md). Repo Public; CI chạy trên GitHub-hosted runners. Người dùng gửi log Chặng 4 deploy `833d18d` thành công trên Fedora, backend/tunnel active, checkout sạch và runner user service đã disable. Chặng 5 đã cài/bật user timer theo log người dùng ngày 06/11/2026: fetch main qua public HTTPS, kiểm tra CI đúng SHA rồi deploy; bỏ qua release đã chạy, bản ban đầu chặn mọi migration mới ở auto. Bản bổ sung local 06/11 cho phép SQL mới đã review tương thích ngược/đúng SHA256 (V33 đã khai báo): build/smoke → backup DB → kích hoạt; lỗi start/health thử rollback JAR, preflight lỗi khôi phục artifact. Migration sửa/xóa/Java/chưa khai báo vẫn manual, không tự restore DB. Vẫn dừng mọi auto-deploy sau lỗi/gián đoạn tới khi retry thủ công thành công. Máy mới cần bootstrap baseline bằng deploy thủ công. Fedora đã có baseline cần pull nâng agent bổ sung một lần; sau đó timer tự xử lý release được phép, xem hướng dẫn trong kế hoạch. State/lock nằm trong .git, installer chỉ lưu tool PATH/JAVA_HOME; không có secret production đưa lên GitHub. Release `cbaebce` đã deploy thủ công thành công; timer đã enable và lượt service đầu fetch HTTPS, bỏ qua cùng release rồi kết thúc thành công. Chưa chứng minh tự deploy commit mới, chạy sau reboot, rollback có chủ đích hoặc API có đăng nhập.

Không ghi token Cloudflare, Telegram, JWT, SMTP, VAPID hay database password vào master này.

## 11. Kiểm thử và trạng thái xác nhận

- Backend có test unit/API/schema/migration cho auth, dashboard, HR import/workforce/probation/document/OCR/leave và legacy service.
- Frontend có lệnh `npm run lint` và `npm run build`; baseline gần nhất build/lint đạt, còn một số cảnh báo unused hiện hữu.
- Ngày 07/09/2026: `./mvnw test` đạt 139 test, 0 failure/error, 1 skipped; schema fixture đến V16. Mockito/Byte Buddy self-attach bị chặn trong sandbox; chạy ngoài sandbox đã đạt. Frontend build/lint và test JavaScript nhắc hạn đạt, còn 11 cảnh báo unused hiện hữu. Chưa nghiệm thu UI trực quan vì Browser chưa kết nối.
- Ngày 11/09/2026: Phase 1–6 chấm công ca sản xuất đã qua full test local đến V21. Backend 188 test: 187 pass, 0 failure/error, 1 fixture tùy chọn skipped; frontend build/lint đạt với 10 cảnh báo unused hiện hữu ngoài trang ca sản xuất. Chưa shadow hoặc nghiệm thu production.
- Ngày 14/09/2026: Phase 7 chấm công ca sản xuất hoàn tất ở source/local. Gate một lệnh đạt 191 test backend: 190 pass, 0 failure/error, 1 fixture tùy chọn skipped; frontend lint và build SHADOW đạt, còn 10 cảnh báo unused hiện hữu ngoài trang ca sản xuất. Mockito được nạp bằng Java agent rõ ràng để tránh lỗi self-attach trên JDK 21. Chưa deploy SHADOW hoặc ký nghiệm thu HR trên production.
- Ngày 02/10/2026: import nâng lương hoàn tất local đến V27. Test parser/service/export xác nhận A339 tháng 6 = 8.539.000 và từ tháng 7 = 8.938.000; mismatch chặn toàn batch, future-effective và rollback đạt. Flyway/Hibernate đạt trên MySQL 8; frontend lint/build đạt với 10 cảnh báo unused cũ. Full backend chạy 207 test, 0 failure, 2 error và 1 skipped; hai error duy nhất do fixture `CongXn.xlsx` đang bị xóa khỏi worktree, không thuộc module nâng lương. Chưa deploy production.
- Các kiểm tra trên là static/unit; chưa chứng minh Cloudflare, Telegram, Gemini/Groq, Google Drive/Apps Script hay database production đang reachable.

## 12. Khoảng trống và roadmap ưu tiên

### P0 — an toàn và dữ liệu

1. Loại bỏ/rotate credential mẫu trong seeder và compose; bắt buộc env secret ở production.
2. Bảo vệ `/api/v1/hr/sync/**` bằng API key/HMAC hoặc gateway allow-list; thêm rate limit cho OCR, import và login.
3. Duy trì `verify-hr-phase1.sh` theo migration mới; thực hiện backup/restore rehearsal trước production.
4. Bổ sung test RBAC 401/403, test token bị thu hồi và test upload/duplicate/delete Attendance.
5. Rà soát `WebSocketConfig`: CONNECT hiện kiểm tra JWT và user tồn tại nhưng chưa kiểm tra đầy đủ ACTIVE + role quản trị như `JwtAuthFilter`.

### P1 — hoàn thiện Attendance migration

1. Port Lateness và TONGHOP vào service/database với quy tắc rõ: `CONG` thiếu một lượt = 0.5; Lateness/Dashboard thiếu lượt = 0.
2. Thêm bước quản trị loại nhân sự đi thị trường/công tác, ngày lễ/nghỉ phép và xác nhận dữ liệu trước khi chốt.
3. Sinh `TONGHOP_...xlsx`, Dashboard KPI/top phòng ban/nhân viên và audit toàn bộ lần export.
4. Hiển thị chênh lệch `VALID/AUTO_FILLED/NO_PUNCH/EXCLUDED/ERROR` nhất quán giữa backend và UI.
5. Ghi audit actor khi xóa attendance import; method hiện nhận actor nhưng thao tác xóa chưa ghi sự kiện audit.

### P1 — HR vận hành

- Thêm phân quyền chi tiết hơn MANAGER/ADMIN nếu nghiệp vụ yêu cầu; hiện MANAGER có quyền HR rộng.
- Hoàn thiện trạng thái/monitoring Telegram, đổi bot an toàn (token + webhook + re-verify binding).
- Cải thiện viewer Office nếu cần preview inline; hiện Word/Excel chủ động tải xuống, PDF/ảnh xem trực tiếp.
- Rollout import **Nâng lương** lên môi trường kiểm thử/production sau backup và smoke test dữ liệu thật. Source local đã hoàn thành; tài liệu kế hoạch nâng lương cũ không có trong checkout; cần nghiệm thu theo API/flow và dữ liệu thật trước mở rộng, không suy từ việc deploy module khác.

### P2 — chất lượng và trải nghiệm

- Tách bundle frontend lớn, bổ sung E2E cho các flow HR quan trọng, keyboard/mobile accessibility.
- Chuẩn hóa error code/message và correlation id; không đưa PII/raw OCR vào log.
- Viết runbook rollback theo từng migration và dashboard observability cho queue Telegram/OCR/import.

## 13. Quy tắc bất biến khi tiếp tục phát triển

1. Mở rộng HR, Booking, Office theo yêu cầu người dùng; không tự thêm tính năng Booking ngoài yêu cầu.
2. Không xóa bảng/code legacy để “dọn” repository nếu chưa có kế hoạch migration dữ liệu.
3. Actor/approver/canceller phải lấy từ authenticated principal, không tin id do client gửi.
4. Dữ liệu import/preview phải có pagination, retention và lý do lỗi; không làm mất dòng gốc chỉ vì thiếu giờ.
5. Migration forward-only, backup trước khi baseline/restore, index tạo bằng migration.
6. Không commit secret hoặc log Authorization header, OTP, payload PII.
7. Trước deploy: chạy `npm.cmd run lint`, `npm.cmd run build`, `./mvnw test` (hoặc ghi rõ blocker môi trường), `git diff --check` và smoke/healthcheck tương ứng.

## 14. Tài liệu liên quan

- [AGENTS.md](../AGENTS.md) — luật repository và checklist bảo mật.
- [TECH_DEBT.md](TECH_DEBT.md) — danh mục nợ kỹ thuật thực tế sau audit.
- [DECISIONS.md](DECISIONS.md) — nhật ký quyết định kiến trúc và công nghệ.
- [CONFIG_AND_CACHE.md](CONFIG_AND_CACHE.md) — sổ đăng ký cấu hình và caching.
- [DATABASE_BACKUP.md](DATABASE_BACKUP.md) — backup/restore database.
- [WORKER_ATTENDANCE_USAGE_GUIDE.md](WORKER_ATTENDANCE_USAGE_GUIDE.md) — cẩm nang sử dụng Chấm công ca sản xuất.
- [HR_WORD_EDITOR_SETUP.md](HR_WORD_EDITOR_SETUP.md) — hướng dẫn ONLYOFFICE Document Server trên Linux.
- [HR_GENERAL_LABOR_OCR_CAPTURE.md](HR_GENERAL_LABOR_OCR_CAPTURE.md) — đặc tả chụp ảnh CCCD qua điện thoại cho LĐ phổ thông.
- Hướng dẫn worker Telegram cũ chưa có trong checkout. Luồng payroll/Telegram hiện hành ở mục4.5; chưa tái tạo hướng dẫn chi tiết từ tài liệu thiếu.

## 15. Lịch sử cập nhật master

| Ngày | Thay đổi |
|---|---|
| 23/11/2026 | Tổng hợp mục lục, sửa9liên kết thiếu; ghi bằng chứng release04a663be, timer success, backup và lịch sử sức khỏe83/936 từ log/ảnh người dùng. Không chạy lại test hoặc truy cập server trong lần tài liệu này. |
| 02/10/2026 | Hoàn tất source/local import nâng lương theo MS: V27, preview/confirm/rollback, lịch sử theo ngày hiệu lực, future-effective, ngày tới hạn theo file, chặn mismatch toàn batch và export đúng kỳ. Chưa deploy production. |
| 09/10/2026 | Bổ sung V28 và dashboard theo dõi tới hạn nâng lương: quá hạn/30/60/90 ngày, trạng thái rà soát/hoãn/kết thúc, audit và optimistic locking. Parser nhận file nghiệp vụ 78 MS, coi phụ cấp trống là 0, tự tính tổng trống và hỗ trợ `Hết` không có kỳ tiếp theo. Backend H2, MySQL 8.0.46, schema verifier V28 và frontend lint/build đạt; chưa deploy production. |
| 07/09/2026 | Phase 3–4: lịch sử riêng theo nhân sự, nhắc hồ sơ thiếu, kho hợp đồng và lịch sử bản Word; hướng dẫn sử dụng. Không thay đổi schema V16. |
| 04/09/2026 | Hoàn thiện Attendance Phase 2: V16, xác nhận batch, phân loại dòng, tổng hợp đi trễ/về sớm, KPI và xuất TONGHOP. |
| 04/09/2026 | Viết lại toàn bộ master theo source hiện hành: Spring Boot 4/Java 21, React 19, V1–V15/31 bảng, RBAC thực tế, API HR, Attendance MVP, tree và roadmap. |

## 16. Source anchors để tra cứu nhanh

### Backend

- [pom.xml](../backend/pom.xml) — phiên bản Java/Spring và dependency.
- [SecurityConfig.java](../backend/src/main/java/com/cfc/system/config/SecurityConfig.java), [JwtAuthFilter.java](../backend/src/main/java/com/cfc/system/auth/security/JwtAuthFilter.java) — auth/RBAC ở HTTP.
- [AuthService.java](../backend/src/main/java/com/cfc/system/auth/service/AuthService.java), [UserAdminService.java](../backend/src/main/java/com/cfc/system/account/service/UserAdminService.java) — login, role, quản trị tài khoản.
- [HrAttendanceController.java](../backend/src/main/java/com/cfc/system/hr/api/HrAttendanceController.java), [HrAttendanceService.java](../backend/src/main/java/com/cfc/system/hr/service/HrAttendanceService.java) — Attendance MVP.
- [HrOcrService.java](../backend/src/main/java/com/cfc/system/hr/service/HrOcrService.java), [HrTelegramService.java](../backend/src/main/java/com/cfc/system/hr/service/HrTelegramService.java) — tích hợp AI/Telegram.
- [application.yml](../backend/src/main/resources/application.yml) và [db/migration](../backend/src/main/resources/db/migration/) — runtime defaults và schema.

### Frontend

- [App.jsx](../frontend/src/App.jsx), [navigation.js](../frontend/src/layouts/app-shell/navigation.js) — route/protected route/menu.
- [HrAttendance.jsx](../frontend/src/pages/hr/HrAttendance.jsx), [hrAttendanceApi.js](../frontend/src/api/hrAttendanceApi.js) — màn hình/API Attendance.
- [HrOcrModal.jsx](../frontend/src/components/hr/HrOcrModal.jsx), [HrOcrSettingsModal.jsx](../frontend/src/components/hr/HrOcrSettingsModal.jsx) — OCR UI/cấu hình.
- [DashboardLayout.jsx](../frontend/src/layouts/DashboardLayout.jsx), [index.css](../frontend/src/index.css) — shell và design system dùng chung.
## 17. Trạng thái module hạ tầng (2026-11-05)

Giám sát hạ tầng chỉ dành cho ADMIN tại `/admin/infrastructure`. Tab Kết nối MikroTik quản lý một router, có kiểm tra không lưu và lưu rồi kiểm tra; mật khẩu không trả về client. Lưu cấu hình tạo/kích hoạt catalog router theo IP, reset số liệu cũ; nếu IP thuộc loại thiết bị khác thì từ chối. Khóa mã hóa phải backup riêng cùng DB; việc lưu/test không đổi cấu hình RouterOS. Pilot lưu danh mục router MikroTik đã biết và chỉ đọc sức khỏe/nhật ký khi được cấu hình. IPAM đọc DHCP lease và ARP qua RouterOS HTTPS, lưu lần thấy đầu/cuối và đưa các trường hợp nhiều MAC cùng IP vào hàng đợi xác minh; không tự chặn máy. Liên kết topology được nhập thủ công và đánh dấu chưa xác minh/đã kiểm tra thủ công; tự khám phá switch/AP chưa bật. Tài sản đầu cuối nhập thủ công với MAC/IP, phòng ban/vị trí/người phụ trách và lịch sử phân công. Không suy đoán nhân viên từ hostname. Giám sát camera để giai đoạn sau.

### Cập nhật tìm/lọc chấm công — 09/11/2026

Bản sửa local ngăn response import/base cũ ghi lùi từ khóa, bộ lọc hoặc tháng. Shared URL writer hợp nhất patch trên search mới nhất và bỏ no-op; debounce phân biệt acknowledgement với điều hướng Back/Forward. Tìm nhân viên tổng quan chỉ tải employee-summaries, lọc ca chỉ tải shifts; dữ liệu nền tải theo tháng hoặc thao tác refresh/mutate. Giữ guard sequence hiện hữu và không thêm polling/cache. Deep link/page/filter được giữ khi điều hướng; fallback/chọn file vẫn đặt workflow phù hợp. Có 13 nhóm regression MCP với response đảo thứ tự; chưa deploy/nghiệm thu production sau sửa. Chi tiết tại [audit](ATTENDANCE_SEARCH_AUDIT.md).

### Sổ sức khỏe Phase 7 — cập nhật dev 12/11/2026

Trang `/health-lookup` độc lập menu quản trị, CCCD + mã nhân viên + mã riêng đã được người dùng duyệt. ADMIN/MANAGER cấp lại/thu hồi trong hồ sơ sức khỏe; mã chỉ hiện một lần, DB giữ hash/generation/hạn; không gửi Telegram/SMS. Phiên riêng 15 phút RAM/header, không cookie/JWT quản trị hoặc persistence; owner do server xác minh, mọi nội dung/PDF chỉ snapshot revision cao nhất PUBLISHED, không expose bản biên tập/audit. Có lịch sử tối đa10 năm, so sánh2–6 lượt, chi tiết/tìm/paging và PDF cá nhân; thiếu dữ liệu không suy bệnh/không khám. V37 thêm quyền tra cứu và frozen report_year; gate cổng riêng mặc định OFF. Chỉ fixture dev, không cấp mã/công bố dữ liệu thật, không kết nối production. Handover/checks/giới hạn: [Phase 7](EMPLOYEE_HEALTH_PHASE7_DEV.md). Phase 8/MySQL/proxy/pilot và dữ liệu lịch sử Phase 3 vẫn cần nghiệm thu.

Cập nhật tiếp Phase7 ngày12/11: người dùng duyệt hai cách tra cứu. UI chọn CCCD+mã nhân viên hoặc thêm mã riêng; backend chỉ cho hai trường khi ADMIN/MANAGER bật `allow_identity_only` trên grant còn hiệu lực. V38 mặc địnhFALSE, không tự đổi hồ sơ cũ; thao tác policy có lý do/generation, kết thúc phiên cũ; cấp lại mã resetFALSE và thu hồi chặn cả hai. Cổng vẫn dev-only/defaultOFF, không ghi baseline thật/server. Tổng hợp trạng thái và giới hạn: [bản tổng hợp triển khai sức khỏe](EMPLOYEE_HEALTH_IMPLEMENTATION_SUMMARY.md).

Hiệu chỉnh Phase7 cùng ngày12/11 theo lời làm rõ: hai phương thức độc lập, **CCCD+mã nhân viên** hoặc **chỉ mã tra cứu riêng**. ACCESS_CODE resolve grant theo hash mã qua unique indexV39, không yêu cầu/không chọn owner bằng hai định danh; DTO validate theo mode, UI chỉ gửi trường của mode được chọn. Cách hai trường vẫn cần quản trị cho phép. Không đổi gate/mã/phiên/công bố thật hoặc deploy.

### Sổ sức khỏe Phase 8 — nghiệm thu kỹ thuật dev 12/11/2026

Đã kiểm thử MySQL8.0.46 riêng, upgrade V33→V39/backfill giữ snapshot, API quyền/phiên/công bố và backup/restore79 bảng khớp count/checksum. HTTP loopback qua UI thật đạt14nhóm gồm mobile/PDF/revoke/IDOR/CORS/rate-limit. Thêm job CI MySQL cách ly; test launcher nằm test-source, không đóng gói production. Gate vẫn OFF; V34–V39 không auto-approve, JavaV37 vẫn chặn tự deploy theo chính sách hiện hữu. Chưa nghiệm thu Fedora/Cloudflare/pilot hoặc công bố thật. [Bàn giao Phase8](EMPLOYEE_HEALTH_PHASE8_DEV.md).

### Sổ sức khỏe — chuẩn bị2026 và nghiệm thu dev18/11/2026

Người dùng xác nhận chưa có file2026. Đã hoàn thiện review ánh xạ toàn cột/chỉ tiêu thiếu/bỏ qua và demo riêng trong shell CFCBase,6test nhập–so sánh2024/2025/2026–xuất–công bố–bổ sung trên H2/MySQL. Test launcher chỉ test-source, không ghi baseline/server. Phản hồi401/403 nội bộ health được ghi JSON trực tiếp để giữ403 qua servlet error dispatch; không đổi fallback các phân hệ khác. Full433test/0lỗi,38MySQL riêng và114nhómMCP đạt. Dữ liệu thật Phase3/pilot Phase8/file2026 Phase9 còn nghiệm thu. [Bàn giaoPhase9](EMPLOYEE_HEALTH_PHASE9_DEV.md).

### Sổ sức khỏe — bật quản trị nội bộ mặc định20/11/2026

Theo yêu cầu người dùng, code đóng gói bật sẵn backend và menu/route Sổ sức khỏe cho ADMIN/MANAGER; không cần tạo.env khi build/deploy bản mới. Các mô tả opt-in OFF trước đây là trạng thái lịch sử và được thay thế cho phần nội bộ. Khai báo false rõ ràng vẫn tắt được. HR_STAFF không được mở API/menu health; cổng cá nhân HEALTH_SELF_SERVICE_ENABLED vẫn mặc địnhfalse, không tự công bố/cấp mã/nhập dữ liệu.

### Tự nhập lịch sử sức khỏe theo release —20/11/2026

Theo yêu cầu giảm thao tác import, release kèm gói mã hóa 1.019 dòng nguồn 2023–2025; ADMIN/MANAGER cấp khóa private một lần qua web, sau đó ApplicationReady tự xử lý nền và dùng receipt/hash cùng staging chống nhập trùng. Đây là ngoại lệ có chủ đích thay ghi chú cũ “không tự import” cho đúng gói lịch sử này; không tự nhập file tùy ý, không sửa HR, không công bố hay bật cổng cá nhân. Nguồn Tổng hợp/2025 chỉ tự xác nhận khi khớp mã/tên/thông tin sinh; sheet phụ, thiếu định danh, SID nguồn khác, xung đột và ánh xạ thủ công khác giữ/chặn rà soát. Không có khám2026. Khóa ngoài Git/JAR, chỉ ciphertext vào repo public; backup trước đổi gói kể cả wrapper cũ nhờ kiểm tra JAR trước kích hoạt. [Hướng dẫn và giới hạn](EMPLOYEE_HEALTH_AUTO_IMPORT.md).

### Lương lãnh đạo — triển khai dev25/11/2026

Thêm lựa chọn Nhập file lương lãnh đạo trong trang Gửi phiếu lương, đọc mẫu Ban điều hành riêng với lương cơ bản/bù đầu năm/thuế và các khoản thu, không yêu cầu Công/Số tài khoản. Tái sử dụng ghép mã nhân sự, liên kết Telegram, preview và snapshot gửi hiện hành; không gửi khi import. Công thức chỉ đọc cached result, không đọc nguồn ngoài; dòng lỗiINVALID không được refresh thànhREADY hoặc render/gửi thử. V40 additive phân loạiSTANDARD/LEADERSHIP, giữ file và snapshot cũ. Parse/hash ngoài transaction, ghi batch theo tập. Đã bổ sung kiểm thử dev và MCP giả; chưa deploy/ghi production/gửi thật. [Hướng dẫn](HR_LEADERSHIP_PAYROLL_IMPORT.md).

### PDF lãnh đạo bảng ngang —26/11/2026

Theo mẫu người dùng, phiếu PDF loạiLEADERSHIP có15cột ngang và một hàng số liệu của người nhận, headerxanh, không kèm dữ liệu lãnh đạo khác. MẫuSTANDARD vẫnA4dọc; loại phiếu, số tiền/nguồn và luồng gửi không thay đổi. Snapshot cũ giữ bất biến, chỉ phiếu mới tạo dùng mẫu mới. [Ảnh mẫu và hướng dẫn](HR_LEADERSHIP_PAYROLL_IMPORT.md#mẫu-pdf-bảng-ngang-26112026). Chưa deploy/gửi thật trong tác vụ này.
