# Technical Debt (BookingBase / HR)

Source: codebase audit on 2026-10-16; cập nhật 2026-12-04 (migration V41–V50, V47 `row_index`, cấu hình server ngoài git; suite mới nhất backend 566/0/59). Documentation reconciliation23/11/2026: old unverified test statements below are historical; latest recorded20/11 suite460/0errors/55skip and50 MySQL tests passed separately, not rerun23/11. Documentation-link item17d resolved (9 broken links corrected). Other source debts are not re-audited or implicitly closed by this docs task. Read this file only when a task touches an item below. Do not fix unrelated items while working on another task. Line numbers may have moved; search by file and symbol.

## Group 1: Do first (small, low risk)

| # | Issue | Where | Fix |
| --- | --- | --- | --- |
| 1 | Controllers missing from exception advice: errors return Spring default JSON instead of `ApiResponse.error()` | `HrApiExceptionHandler.java` `assignableTypes`; missing `HrNightRewardController`, `HrAttendanceController`, `HrLeaveSyncController`, `HrEmployeeDocumentController`, `HrDocumentTemplateController`, `HrWordEditorController` | Remove `assignableTypes` (apply to the whole `hr.api` package) or add all controllers |
| 4 | Missing index for night-shift scan | `hr_attendance_shifts` | New migration: index `(import_id, counts_toward_night_reward)` |
| 5 | Missing index for ledger lookup | `hr_night_reward_ledger` | New migration: index `(qualification_id, track_code, entry_type)` |
| 6 | Missing index for cross-file duplicate check | `hr_attendance_source_days` | New migration: index `(employee_code, work_date)` |
| 7 | `.save()` in loops | `HrAttendanceService.java:222`, `HrProductionAttendanceService.java:727` | Collect into a list and `saveAll(...)` |
| 8 | Swallowed exceptions when parsing date/time | `HrAttendanceService.java:683, 693` (11 empty catches in total) | `log.warn` with row context |

## Group 2: Do next

| # | Issue | Where | Fix |
| --- | --- | --- | --- |
| 9 | N+1 queries when finalizing night rewards (SELECT + INSERT per employee per track) | `HrNightRewardService.java:420-436` | `findByQualificationIdIn(...)` + `saveAll(...)` |
| 10 | Long transaction around Excel parsing and SHA256 | `HrProductionAttendanceService.upload` (:219), `HrAttendanceService` (:171) | Parse outside the transaction; open `@Transactional` only for persistence |
| 11 | Per-file `existsByImportIdAndEmployeeCodeIn` loop | `HrProductionAttendanceService.java:302` | One query across active imports of the month |
| 12 | `existsActiveAfter` called per row | `HrSalaryRaiseService.java:337` | Batch query |
| 13 | Entitlement generation at 12/24 months still lacks direct tests | `HrNightRewardServiceTest.java` | Threshold 9/10, accrued months after NOT_QUALIFIED (FAILED), ADMIN/HR_STAFF finalize and reopen to STALE covered on 2026-11-02; add entitlement boundary tests |
| 14 | God components: `HrProductionAttendance.jsx` (41 `useState` + 8 `useEffect`, 641 lines), `HrMovements.jsx` (840 lines, 19 `useState`), `HrPayroll.jsx` (32 hooks) | those files | Split drawers/forms into child components; `useReducer` for the adjustment form |
| 14b | Large shift list filtered inline in JSX on every render | `HrProductionAttendance.jsx:490-530` | Move the filter into `useMemo` (or into a child component) |
| 14c | No central handling of HTTP 403 (only 401 refresh) | `baseApi.js` | Add a response interceptor for 403 with a Vietnamese toast |
| 15 | Some HR search/list screens still lack debounce or virtualization; production attendance search debounce/race fixed locally 09/11, existing shift sequence guards retained | `HrProductionAttendance.jsx`, `HrNightRewards.jsx`, HR search inputs | `useDebounce`; `@tanstack/react-virtual`; `AbortController` or TanStack Query |
| 15b | Administrative attendance reload/preview/summary reads have no stale-response guard when selections change | `HrAttendance.jsx` reload/openPreview/loadSummary | Source audit only, not reproduced with production delay; add context guards in a separate scoped fix. See ATTENDANCE_SEARCH_AUDIT.md. |
| 16 | Unpaginated list endpoints (17 found) | `HrProductionAttendanceController` `/exemptions` and `/shifts/{shiftId}/punches`, `HrNightRewardController` `/exceptions`, `HrEmployeeDocumentController`, `HrLeaveSyncController` | Add pagination or range filter and a max `size` |
| 17 | 6 POST/PUT endpoints without `@Valid` | `HrOcrController:38`, `HrWordEditorController:18, 31`, others | Add `@Valid` and DTO constraints |

| 17b | Two attendance tests depend on missing local `CongXn.xlsx`; full suite cannot pass on this checkout | `HrProductionAttendanceServiceTest`, `HrProductionShiftMatcherTest` | Supply a sanitized, versioned fixture or generate representative workbook data; do not commit real employee data |
| 17c | Styled Excel library is loaded on demand but its `xlsx.min` chunk is still about 863 kB, above the 500 kB target | `utils/nightRewardReconcile.js` parse/export | Evaluate a smaller reader and a styled export path that preserves the current workbook formatting |
| 17e | Pending employee records with draft movements cannot be deleted, and the generic reference error provides no resolution workflow | `HrWorkforceService.deleteDraftEmployee`, employee detail/delete UI | Add precise reference diagnostics and an approved stop-reception/archive workflow that preserves audit and confirmed history; planned in `HR_REPORTING_UX_PLAN.md`, not implemented |
| 17f | Full backend suite has a reproducible unused Mockito stub in `previewLoadsQualificationAndEntitlementDetailsInBatches` | `HrNightRewardServiceTest.setUp`, entitlement repository stub at line 122 in the 04/11/2026 checkout | Scope the stub to tests that consume it; reproduced in isolation during HR UX Phase 0–3. Outside this change's business scope; full suite is not green even with the two attendance fixtures supplied. |
| 17g | Workforce report projection and correction filtering load the full confirmed movement timeline before filtering | `HrReportService`, `HrRosterProjectionService.projectedItemsForPeriods` | Add date-bounded movement queries plus a correction lookup that still removes replacements outside the requested year; measure on MySQL before sign-off. |

| 17i | Health staging/revision retention và MySQL production chưa nghiệm thu | `health` import Phase 2 | Đến23/11, quản trị và lịch sử83/936 đã lên server theo bằng chứng người dùng. Vẫn cần chốt TTL/purge, backup khóa và kiểm tra EXPLAIN/tải dữ liệu production; MySQL QA riêng đã có nghiệm thu, không coi là chưa test dialect. Phase 3 đã được phép nhập thật vào H2 dev riêng, có backup/restore nhưng /tmp không là lưu trữ dài hạn. Cancel xóa pending payload; không tự purge imported/history. Xem EMPLOYEE_HEALTH_PHASE3_DEV.md. |

## Group 3: Needs an owner decision (do not change on your own)

| # | Issue | Why it needs a decision |
| --- | --- | --- |
| 18 | Timezone: JDBC uses `serverTimezone=UTC` while the business runs in Vietnam (+07:00) | Wrong change can shift already-finalized shift dates; verify against real data first |
| 19 | Hard-coded cycle months (12/24) and reward amounts (500k, 1M, 6M, 24M) at `HrNightRewardService.java:32-37` | Moving them into `HrNightRewardProgram` changes how money rules are configured |
| 20 | Redis is used for refresh-token sessions and OTP (`AuthService`, `OtpService`), not for caching; earlier notes calling it unused were wrong | Keep for sessions; decide separately whether any cache should ever use it |
| 21 | Committed secret defaults and client-trusted identity (P0 in AGENTS.md) | Needs a dedicated security task |

## Not verified in the audit

- Backend `./mvnw test` could not run (no `JAVA_HOME`).
- No `EXPLAIN ANALYZE` on production-size data for the cross-file duplicate query.

- Health Phase 5 trước rollout: nghiệm thu Excel/LibreOffice desktop và MySQL/EXPLAIN, duyệt mẫu xuất; bổ sung snapshot đơn vị lịch sử khi có nguồn. Spool export private được dọn khi close nhưng kill/mất điện có thể để lại cfc-health-export-*; cần quy trình dọn khi app dừng, không áp dụng purge rộng có thể xóa export còn chạy. Xem EMPLOYEE_HEALTH_PHASE5_DEV.md.

- Health Phase 6 trước rollout: nghiệm thu V36, snapshot LONGTEXT/locking và truy vấn latest revision trên MySQL thật; chạy EXPLAIN với dữ liệu lớn trước quyết định thêm index. Cần backup/retention cho snapshot công bố, rà soát baseline thật trước phát hành. Phase 7 đã được duyệt mã tra cứu riêng và có cổng dev; chưa công bố thật hoặc mở production. Xem EMPLOYEE_HEALTH_PHASE6_DEV.md.

- Health Phase 7 trước rollout: nghiệm thu V37/backfill frozen year và locking/EXPLAIN trên MySQL; kiểm tra remoteAddr thực sau Cloudflare/reverse proxy vì limiter chỉ RAM một instance (20/IP và10/mã trong15phút), restart reset và cùng proxy có thể dùng chung hạn mức. Chốt backup/retention cho grant/session và giám sát an toàn không log request body/token; không tự bật cổng hoặc thêm Redis. Xem EMPLOYEE_HEALTH_PHASE7_DEV.md.

- Health cập nhật18/11/2026: MySQL8.0.46 QA đã đạt38test, V33→V39 và restore79bảng; các mục nghiệm thu MySQL ở trên còn áp dụng cho cấu hình/dữ liệu production, không phải thiếu kiểm tra dialect trên dev. Còn retention, proxy/IPthật, khóa/tệp backup vận hành và pilot.
- 30/11/2026: đã sửa cho mọi `/api/**` (`ApiSecurityResponse`, regression HTTP thật). Trang không phải API vẫn dùng `sendError` như cũ.
- Booking legacy (mở lại 30/11/2026): `BookingDetail` tải toàn bộ lịch phòng và xe rồi tìm theo id; `/api/v1/bookings/rooms|cars` trả cả danh sách khi không truyền khoảng ngày (vi phạm quy tắc phân trang). Cần endpoint chi tiết theo id và bắt buộc khoảng ngày trước khi dữ liệu lớn.
- `/api/v1/users/approvers` còn trả ADMIN/MANAGER theo mô hình cũ, không trang nào dùng; gỡ hoặc chuyển sang người giữ quyền quản trị phòng/xe khi cần.
- Migration V41–V50 chưa khai báo trong `deployserver/linux/auto-migrations.json`: timer tự deploy sẽ dừng; deploy lần đầu thủ công kèm backup. V41/V42 và V44–V50 chỉ thêm bảng/cột/chỉ mục; V43 đổi kiểu cột `notifications.type` (khóa bảng ngắn).
- Backup hiện chỉ có DB: phải thêm `CFC_FILES_ROOT` vào backup/restore trước khi dùng Office thật.
- Tệp Office mồ côi (upload rồi transaction lỗi, hoặc gỡ tệp) chưa có job dọn.
- Outbox DEAD chưa có màn hình theo dõi; xem bằng log/DB.
- Office tìm kiếm dùng LIKE `%...%`: đo lại với vài nghìn văn bản trước khi thêm FULLTEXT.

- Payroll25/11: đường upload đã tách parse/hash khỏi transaction và ghi saveAll; refresh cũng saveAll. Các save-loop/transaction ở campaign gửi và các service khác chưa được xử lý trong tính năng lãnh đạo. Luồng số/parserSTANDARD vẫn có quy tắc cũ; không suy rằng đã harden toàn bộ payroll.

- Office (02/12/2026, Phase 1 đã triển khai: đổi ổ lưu trữ, xuất Excel, nhập văn bản cũ hàng loạt; 03/12/2026, Phase 2 đã triển khai: cây thư mục `OfficeCatalog` CONTENT_GROUP có `parentId`/`restricted`/thành viên, danh mục "Gửi bởi" `SENDER_GROUP` quản lý riêng, trạng thái Hết hạn/Cất giữ/Đã tạm xóa; 03/12/2026, Phase 3 đã triển khai: bộ đánh số văn bản tự động theo mẫu (opt-in từng loại, **mặc định tắt** — xem DECISIONS.md mục 03/12/2026), xuất hàng loạt kèm file đính kèm (zip) — xem DECISIONS.md mục 03/12/2026). Cố ý **chưa làm** theo kế hoạch đã duyệt, liệt kê để không lặp lại nhầm là thiếu sót:
  - Quét bằng máy quét vật lý (TWAIN/WIA) — không tích hợp driver máy scan thật, vẫn còn thiếu nếu người dùng cần quét hàng loạt bằng máy scan để trên bàn.
  - Quét bằng điện thoại qua mã QR: **chỉ xong phần backend** (`OfficeCaptureService`/`OfficeCaptureController`, bảng `ofc_capture_sessions`/`ofc_capture_images` ở V49) — xem DECISIONS.md mục 03/12/2026. Chưa có nút mở mã QR trên máy tính, trang điện thoại `/office/captures/:id`, hay hook polling/WebSocket kiểu `useHrOcrCapture` ở frontend; cần làm trước khi người dùng thật dùng được tính năng này.
  - Chưa có job dọn `plt_files` mồ côi sau khi đổi ổ lưu trữ nhiều lần (ổ cũ không tự xóa; cần quy trình dọn thủ công có xác nhận trước khi xóa ổ cũ).
  - `PlatformStorageMigrationService` không tự rollback khi `FAILED`; ADMIN phải tự thử lại (`changeRoot` lại cùng đường dẫn mới) — chưa có nút "hủy, giữ ổ cũ" riêng.
  - Nhập hàng loạt chưa giới hạn tổng kích thước request (chỉ giới hạn số dòng `MAX_ROWS=300` và 25MB/tệp qua `OfficeFileRules`); cần đo thực tế trước khi đổi `spring.servlet.multipart.max-file-size` nếu lô lớn bị từ chối ở tầng Spring.
  - Nhắc đến hạn/quá hạn hiệu lực (03/12/2026, `OfficeExpiryReminderJob`) chưa có endpoint ADMIN xem lịch sử gửi hay kích job thủ công ngoài giờ đã lập — chỉ xem được qua log/DB; bổ sung nếu cần kiểm tra/khắc phục nhanh khi job lỗi hoặc cần chạy lại ngay.
  - **Chưa làm, đã được người dùng yêu cầu 03/12/2026**: báo cáo định kỳ (theo mẫu Google Sheet "THEO DÕI BÁO CÁO CÔNG VĂN"/"BÁO CÁO NHẮC NHỞ HỒ SƠ ĐẾN HẠN" người dùng gửi) tổng hợp văn bản quá hạn/sắp đến hạn, gửi email cho chính ADMIN (toàn bộ công văn) và cho từng trưởng phòng (phạm vi riêng, danh sách người nhận cấu hình được) theo lịch. Khác với `OfficeExpiryReminderJob` hiện có (gửi từng thông báo riêng theo participant của mỗi văn bản) — đây là một email tổng hợp nhiều văn bản/kỳ, cần: danh mục người nhận + phạm vi xem (map tới kho/loại nào), mẫu nội dung tổng hợp, và cấu hình lịch gửi riêng. Cần chốt phạm vi với người dùng trước khi code (trưởng phòng map theo kho Office nào, tần suất, mẫu email) — chưa đủ thông tin để tự quyết.

- 2026-12-03 | V47 từng bị MySQL 8.4 từ chối vì tên cột `row_number` là từ khóa dành riêng. Source hiện đã đổi thành `row_index` (migration `ofc_import_batch_rows` + `OfficeImportBatchRow.rowNumber` ánh xạ `row_index`) và chạy được trên H2; **chưa kiểm chứng trên MySQL 8.4 thật**. Với schema đã chạy V47 bản cũ (lỗi hoặc tạo dở), phải kiểm tra bảng tạo dở và lịch sử Flyway (`flyway_schema_history`) trước khi chạy lại.

- 2026-12-04 | `application.yml` thật trên server production không nằm trong git và có thể còn tên gói cũ `com.booking.*` (ví dụ `schema_filter_provider`) sau đợt đổi gói sang `com.cfc.*`. Hậu quả: `ClassNotFoundException: com.booking.system.config.LegacySchemaFilterProvider` khi khởi động. Cần rà toàn bộ file cấu hình ngoài git trước mỗi lần deploy sau refactor gói; chưa có bước kiểm tra tự động trong quy trình deploy.

- 2026-12-03 | Thông báo: sort/lọc theo loại đã chuyển xuống backend (`NotificationRepository.search`, xem DECISIONS.md), nhưng trang Thông báo (`Notifications.jsx`) lọc theo từ khoá tìm kiếm (`searchQuery`) vẫn làm ở frontend trên đúng một trang hiện tại (không phải trên toàn bộ dữ liệu phía server) — tìm kiếm chỉ đúng trong 10 thông báo đang hiển thị, không tìm xuyên trang. Cần chuyển `searchQuery` thành tham số backend nếu người dùng cần tìm toàn bộ lịch sử thông báo.
