# BookingBase Agent Instructions

Read this file before changing code in this repository. Rules are written in English; business descriptions stay in Vietnamese.

## Knowledge graph navigation

- For broad architecture, business-flow, or documentation relationships, use Graphify MCP `query_graph` when `graphify-out/graph.json` exists. Start with a named module/symbol, `depth: 1` or `2`, and `token_budget: 1500`; narrow the question before increasing the budget.
- For exact source, callers, or impact analysis, follow the CodeGraph-first instructions supplied by the environment. Verify Graphify findings against current source before editing; the graph is a static snapshot and may contain inferred or unresolved edges.
- Do not read the entire graph JSON, cache, or full report into context. If MCP is unavailable, use `~/.local/share/graphify/venv/bin/graphify query "<symbol or question>" --budget 1500`.
- After relevant code changes, refresh the local graph with `bash scripts/update-knowledge-graph.sh`. This uses local AST parsing and preserves the semantic layer. Documentation/image semantic changes require a Graphify skill update; do not treat an AST refresh as semantic re-extraction.

## 1. Active Product Scope

- Active domains: HR, and since 2026-11-30 (user decisions) Booking and Office behind per-app permissions. HR was the only active domain before that.
- Booking room/car and approval were reopened by the user on 2026-11-30 under per-app permissions (Home launcher, `AppAccessService`). Do not add new Booking features beyond what the user asks; keep the booking invariants in section 12.
- Office (công văn) MVP was opened by the user on 2026-11-30 (`office/`, `platform/`). Document visibility lives only in `OfficeDocumentQueries`; never add a second rule. Issued documents are immutable, workflow changes lock the document row, and mentions are explicit user ids.
- Access model: HR access comes from `users.role`; other apps use grants in `plt_user_app_permissions` checked by `AppAccessService` on every request. Never decide access from client-sent fields, and keep ADMIN as the only role that grants permissions.
- Do not delete legacy Booking code, tables, routes, or shared Auth/Notification/PWA infrastructure as part of HR work.
- Start with `documents/PROJECT_SUMMARY.md`; the canonical detail is `documents/PROJECT_MASTER_CONTEXT.md`.
- Known technical debt lives in `documents/TECH_DEBT.md`. Read it only when the task touches a listed item; do not fix unrelated items.
- Past decisions live in `documents/DECISIONS.md`; caches and configuration live in `documents/CONFIG_AND_CACHE.md`. Read them before touching caching, configuration, dependencies, or anything a past decision covers.

## 2. Source Of Truth

1. Current code and config.
2. Current schema: entities + Flyway migrations (`db/migration/`, V1 to V50 as of 2026-12-04; V29, V37 and V43 are Java migrations). `clean_database_master.sql` does not exist.
3. Master architecture and business flow: `documents/PROJECT_MASTER_CONTEXT.md`.

## 3. Stack And Commands

| Layer | Stack |
| --- | --- |
| Backend | Java 21, Spring Boot 4.0.0, Spring Security + JJWT 0.12.5, WebSocket (STOMP), MySQL + Flyway, Apache POI 5.4.1, PDFBox 3.0.4, Lombok, Bean Validation. Tests use H2. |
| Frontend | React 19, Vite 8, react-router-dom 7, Tailwind 4, Axios, lucide-react, react-hot-toast, xlsx / xlsx-js-style, vite-plugin-pwa, oxlint. No Redux/Zustand; state is React Context + hooks. |

Do not use APIs from other major versions of these libraries.

Commands (run from the matching directory):

| Task | Linux / macOS | Windows (PowerShell) |
| --- | --- | --- |
| Frontend build | `npm run build` | `npm.cmd run build` |
| Frontend lint | `npm run lint` | `npm.cmd run lint` |
| Backend test | `./mvnw test` | `.\mvnw.cmd test` |

- Backend commands need `JAVA_HOME` set. If Java is missing, say so; never claim tests passed when they did not run.
- If Maven needs network to download dependencies, ask for approval rather than skipping tests.

## 4. Hard Rules

- Do not refactor outside the selected task.
- Do not change business flow just to match older design docs.
- Do not change login/profile behavior unless the task explicitly says so.
- Do not expose or log secrets. Do not commit real JWT secrets, SMTP passwords, VAPID private keys, DB passwords, OTPs, or Authorization headers.
- Do not move mail or push into the booking transaction.
- Do not cache dynamic booking APIs in the service worker without an invalidation design.
- Do not add Redis/Kafka/queue just because it sounds like a best practice. (Redis holds refresh sessions and OTP only; do not build caching on it without an explicit decision.)
- Do not remove backward compatibility unless the task includes migration and tests.
- If unsure about payroll, reward, or attendance business rules, ask. Do not guess.

## 5. Code Quality Rules

### Language and naming
- Identifiers (class, method, variable, DB column): English. `camelCase` in code, `snake_case` in DB.
- User-facing text (UI, toast, exception message): Vietnamese with diacritics.
- Comments explain why, not what. Business-rule comments may be Vietnamese. Remove dead code; never leave commented-out code.
- Replace magic numbers/strings with enums, constants, or config. Business thresholds and amounts belong in DB/config, not hard-coded.

### Layering and size
- Controller: validate and map DTOs only. Business logic goes in Service. Data access goes in Repository.
- API contract: DTOs as Java `record`s grouped in `Hr<Domain>Dtos`, wrapped in `ApiResponse<T>`. URLs under `/api/v1/hr/...`.
- Prefer small units: methods around 40 lines or less. These limits apply to NEW code: a Service should stay under ~800 lines and a component under ~400 lines / 15 `useState`.
- Some files are already over the limit (`HrProductionAttendanceService` ~1,230 lines, `HrProductionAttendance.jsx` 41 `useState`, `HrMovements.jsx` 840 lines, `HrPayroll.jsx`). When adding a feature there, put it in a new sub-component, hook, or service class; do not add more `useState` or methods to the old file. Do not rewrite the whole old file as part of a small task.
- Reuse before writing new: search for an existing helper, hook, or component first.

### Error handling and validation
- Never swallow exceptions: no `catch (Exception ignored) {}`. At minimum `log.warn` with context (row, id), never secrets.
- Every `@RequestBody` on POST/PUT must use `@Valid`; put constraints on the DTO.
- Every new controller under `com.cfc.system.hr.api` must be covered by `HrApiExceptionHandler` (check its `assignableTypes`), so errors return `ApiResponse.error()` JSON.

## 6. Backend Performance Rules

- Keep transactions short. Parse Excel (POI), hash files, and do other I/O OUTSIDE `@Transactional`; open a transaction only when writing via repositories. Use `@Transactional(readOnly = true)` for read-only methods.
- Upload pattern: parse and hash first (no transaction), then call a separate `@Transactional` method that persists the parsed result. Put that method in another bean or use `TransactionTemplate`; a same-class call bypasses the Spring proxy and the transaction will not apply.
- No `.save()` inside loops over rows or employees. Collect and call `saveAll(...)`, or use batch queries (`findByXIn`). No repository calls inside per-employee loops (N+1).
- Fetch strategy: keep `LAZY`; use `@EntityGraph` / `JOIN FETCH` / DTO projection when a list needs related data. Check SQL log for N+1.
- Every list endpoint must paginate or filter by range, and cap `size` (suggested max 200). Do not return unbounded lists.
- Index changes go through a Flyway migration and are verified with `EXPLAIN` (paste the result in the PR).
- Config: `show-sql` must come from an env variable and default to `false`. Do not change `serverTimezone` or timezone handling without an explicit task (night shifts crossing 0h depend on it).

### Caching policy
- Default: no cache. Add caching only after a slow or hot read is measured.
- If needed: Spring Cache + Caffeine (in-process) first. Each cache needs a name, TTL, max size, and a `@CacheEvict` on every write path (create, update, delete, finalize, reopen).
- Allowed candidates (read-heavy, rarely changed): department/position/working-condition catalogs, shift policies, work credit rules, night reward program.
- Never cache: DRAFT imports/shifts, unconfirmed qualifications, notifications, booking data.
- Use `rowVersion` as ETag when adding HTTP caching to read APIs. Redis only if the app runs multiple instances and the task says so.
- Register every cache in `documents/CONFIG_AND_CACHE.md` (name, data, TTL, max size, evict points) in the same change.

## 7. Frontend Performance And Structure Rules

- Server state: new screens use TanStack Query (cache, dedupe, cancellation). Existing screens migrate only when the task touches them; do not mass-migrate.
- Existing sequence guards (`shiftsSeq`, `summariesSeq` with `useRef`) in `HrProductionAttendance` / `HrNightRewards` must be kept until that screen is migrated to Query. When adding a fetch to one of these screens, follow the same sequence-guard pattern; do not mix in `AbortController` there.
- In new screens and new files, cancel stale requests with TanStack Query or `AbortController`, not `useRef` sequences.
- Heavy libraries: never statically import `xlsx` or `xlsx-js-style` at module top. Use `await import(...)` when the user triggers the feature. A new chunk must not exceed 500 kB; the older audit measured `HrNightRewards` at 914 kB; the 2026-11-23 production build log measured it at about 32.42 kB, with the separately loaded styled Excel chunk still about 863 kB (see TECH_DEBT).
- Memoization: use `useMemo` / `useCallback` / `React.memo` only with a reason (large lists, context values, props passed to memoized children). Do not wrap trivial values. Do not recompute large filters/maps inline in JSX.
- Large lists: more than ~200 rows must use `@tanstack/react-virtual` or server pagination. Search/filter inputs must be debounced.
- UI template: follow `documents/UI_GUIDE.md` (single bundled Inter font, shared `PageHeader`, `--cfc-*` tokens, no ad-hoc `text-[..px]`, long forms as pages instead of popups).
- Shared UI: use `HrLoading`, `HrError`, `HrEmpty`, `HrPagination`, `HrDrawer` from `HrUi.jsx`. Do not hand-write inline loading/error states.
- Keep local loading states (`shiftsLoading`, `summariesLoading`, `working`, `refreshing`); do not unmount the whole page on mutate or reload.
- Measure before optimizing: note bundle size or Profiler result before/after in the PR.

## 8. Definition Of Done

- `npm run build` passes; `npm run lint` has 0 errors and no new warnings (baseline: 10).
- Backend tests pass (`./mvnw test`). If they could not run, state the reason explicitly.
- Business logic changes include tests. Required when touching `HrNightRewardService` or `HrProductionShiftMatcher`: threshold of 10 night shifts, FAILED month does not wipe accrued months, reopen moves qualifications to `STALE`, shifts crossing 0h.
- No secrets, no new `catch` that swallows errors, no new unbounded list endpoint, no `.save()` in a loop.
- Documentation is part of the change (see "Documentation Maintenance" below). A change without its matching doc update is not done.
- Workflow: read relevant files, state a short plan, make the smallest change, run checks, report what changed and what was not verified.

## 8b. Documentation Maintenance

The AI does not remember previous sessions. Context lives in these files, so keep them current in the same change:

| If you... | Update |
| --- | --- |
| Add or change a cache, config key, env variable, or timeout/pool/batch setting | `documents/CONFIG_AND_CACHE.md` (one row per cache or setting, including where it is evicted) |
| Change a business flow or architecture | `documents/PROJECT_MASTER_CONTEXT.md` |
| Make a technical decision (choose/remove a library or dependency, change a rule, pick an approach) | Append an entry to `documents/DECISIONS.md` (date, decision, reason) |
| Finish a technical-debt item | Delete it from `documents/TECH_DEBT.md` |
| Find a new problem you are not fixing now | Add it to `documents/TECH_DEBT.md` |
| Change a command, stack version, or rule in this file | Update this file |

- Before proposing a change to a decision already in `DECISIONS.md` (for example adding Redis), say so and ask the user. Do not silently reverse it.
- Do not copy into docs what can be read from code (file lists, repository names). Document flows, invariants, and reasons.
- Never put secrets in any document.

## 9. Active HR Domain Map

HR has more than the two modules detailed below. Other running modules (read their service before changing them):

| Module | Main service | Note |
| --- | --- | --- |
| Chấm công hành chính | `HrAttendanceService` | ~810 lines |
| Nhân sự và biến động | `HrWorkforceService` | ~950 lines |
| Thử việc | `HrProbationService` | ~935 lines |
| Lương | `HrPayrollService`, `HrPayrollCampaignService` | PDF payslip via PDFBox |
| Nâng lương | `HrSalaryRaiseService` | ~690 lines |
| OCR hồ sơ | `HrOcrService` | |
| Telegram bot | `HrTelegramService` | |
| Import baseline | `HrBaselineWorkbookParser`, `HrBaselineImportPersistence` | |
| Xuất Excel | `HrExcelExportService` | |

Legacy feature packages (since 2026-11-30): `auth/` (login, JWT, OTP), `notification/` (in-app, push, email), `booking/` (room/car booking, approval, resources, dashboard), `account/` (users, departments, roles, profile requests, registration); shared `dto/ApiResponse` stays at the root. Backend root: `backend/src/main/java/com/cfc/system` (`api/`, `api/dto/`, `service/`, `importer/`, `entity/`, `repository/`). Frontend: `frontend/src/` (`api/`, `components/{admin,hr,ui}/`, `contexts/`, `hooks/`, `layouts/`, `pages/{admin,hr}/`, `styles/`, `utils/`). Entities extend `HrBaseEntity` (has `rowVersion`).

## 10. Production Attendance And Night Rewards (detailed domain)

Key files: `HrProductionAttendanceController/Service`, `HrProductionShiftMatcher`, `HrProductionAttendanceReportService`, `HrProductionAttendanceWorkbookParser`, `HrNightRewardController/Service`; frontend `HrProductionAttendance.jsx`, `HrNightRewards.jsx`, `HrNightRewardReconcileModal.jsx`, `nightRewardReconcile.js`, `hrProductionAttendanceApi.js`, `hrNightRewardApi.js`.

### Production Attendance (Chấm công ca sản xuất) invariants
- **Anti-duplicate**: the parser blocks duplicate `(employeeCode, workDate)` inside one workbook. `upload` checks SHA256 to block identical re-uploads and blocks cross-file collision (two files in the same month with the same employee-day).
- **Matching** (`HrProductionShiftMatcher`): pairs In/Out punches; detects night shifts crossing midnight (18:00 to 06:00 next day); applies rounding and work-credit rules (0, 0.5, 1.0, 1.5, 2.0); statuses `AUTO_MATCHED`, `NEEDS_REVIEW`, `NO_PUNCH`.
- **Manual review**: HR can override shift, time, credit rule, and record incidents. Every action is logged in `HrAttendanceShiftAdjustment` / `HrAttendanceIncident`.
- Query endpoints (`shifts`, `employeeReviewSummaries`, `punches`) return `HrPageResponse.empty()` when `importId` is missing/deleted, instead of 404, to avoid frontend cascade errors.
- Preserve optimistic locking (`rowVersion`) on shifts, credit rules, exemptions, and imports.
- Maintain audit events for import, calculate, shift decision, bulk confirm, delete, and reopen.

### Night Rewards (Thưởng gắn bó ca đêm) invariants
- Count only shifts in `CONFIRMED` imports with `countsTowardNightReward = true`. Threshold: at least 10 night shifts per month (stored in `HrNightRewardProgram.qualifyingNightThreshold`).
- Company exceptions (`HrNightRewardException`): HR creates, manager approves (`APPROVED`), approved exceptions add credited shifts.
- Each qualified month adds 1 to the cycle. A `FAILED` month must NOT wipe previously accrued months. At 12 months: draft periodic entitlement. At 24 months: draft loyalty entitlement.
- `finalize` is blocked if any import of the month is unconfirmed or duplicate employee-days exist across files.
- `reopen` moves qualifications to `STALE` (needs recompute) without losing history or cycle data.
- Excel reconciliation (`HrNightRewardReconcileModal`, `nightRewardReconcile.js`) is client-side only: green = match, red = shift count differs, yellow = employee code not found. It must never write to the database.
- Known debt: cycle months (12/24) and reward amounts are hard-coded in `HrNightRewardService` (see TECH_DEBT). Do not change amounts or cycles without explicit approval.

## 11. Security Checklist

Before changing booking, approval, cancel, dashboard, or admin code:
- Requester, approver, and canceller must come from the authenticated principal, never from body fields (`requesterId`, `approverId`, `cancellerId`).
- Dashboard user data must come from the authenticated principal or be admin-authorized.
- Admin APIs return 403 for non-admin users. Protected APIs return 401 without a token.
- CORS allows configured domains only. WebSocket/STOMP CONNECT must validate JWT.

## 12. Legacy Areas (read only when the task mentions them)

### Booking (reopened 2026-11-30; keep these invariants)
- Preserve `startTime < endTime` validation and overlap logic: existing start < new end and existing end > new start.
- Preserve locking on room/vehicle before the overlap check unless replaced by a proven equivalent.
- Blocking statuses stay `PENDING` and `APPROVED`. Test concurrent overlap if transaction/locking changes.

### Notification
- Database notification is the source of truth; WebSocket is realtime delivery only; email is an independent fallback; Web Push goes only to active subscriptions.
- Keep event handling after commit. Mail/push failure must not roll back booking.
- Avoid duplicates by source type/source id. Do not retry permanent push failures (403, 404, 410). Log source type/id and recipient id, never secrets.

### Calendar and routing (frontend)
- Keep range-based fetch for month/week/day; test boundary events; add a stale-request guard if changing fetch; avoid large all-booking loads; test mobile portrait/landscape.
- Do not break deep links from email or push. Keep protected-route redirect behavior.

### PWA
- Verify manifest and maskable icons. Do not cache dynamic booking API responses without invalidation.
- Test notification click (app open and closed), Android install + push, iOS Add to Home Screen + push, and safe-area CSS.

## 13. Docker / Deploy Checklist

- Keep DB data persistent. Add or preserve healthchecks and restart policy.
- Use env variables for JWT, mail, VAPID, CORS, frontend URL, DB, timezone, `SHOW_SQL`.
- Ensure SPA refresh on nested React routes does not 404.
- Verify the Cloudflare tunnel points to the correct frontend/backend ports and HTTPS secure context for PWA push.

## 14. Current Known Baseline

- Development checks on 2026-11-30 (uncommitted tree): backend 528 tests, 0 failures/errors, 59 skipped; frontend lint 0 errors / 10 existing warnings; build passed. Not deployed.
- Latest recorded development checks (2026-12-04): backend 566 tests, 0 failures/errors, 59 skipped; frontend lint 0 errors / 10 existing warnings; Node utility tests 26 passed. Earlier record (2026-11-20, production release): frontend build passed; backend 460 tests, 0 failures/errors, 55 skipped, including 50 opt-in MySQL tests that passed separately. Deployment Python 52 and frontend Node 30 tests passed. These checks were not rerun during the 2026-11-23 documentation reconciliation.
- Production evidence supplied by the user on 2026-11-23: release `04a663be4bd8e4a670a2a3da0fb7653c9fb5e52a`, deploy status success, backend/tunnel active, MySQL/Redis running; health history UI shows 83 imported rows / 936 pending source rows. This is point-in-time evidence, not proof every module or the personal portal is accepted.
- Production build log measured `HrNightRewards` about 32.42 kB and the styled Excel chunk about 862.98 kB; the old 914 kB page figure is historical. Keep heavy Excel imports on demand.
- Tests and documentation entry points: `frontend/tests/README.md`, `scripts/verification/README.md`, and `documents/README.md`. Do not claim old audit blockers are current without reproducing them.
- Existing security, transaction, pagination and query debt still requires focused source review; see `documents/TECH_DEBT.md`. Do not fix unrelated items as part of another task.
