# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Start here

**[AGENTS.md](AGENTS.md) is the primary rulebook** — hard rules, domain map, security checklist, performance rules, and documentation-maintenance obligations. Read it before changing any code; this file only adds commands and a big-picture map that AGENTS.md doesn't restate.

For business/product context, start with `documents/PROJECT_SUMMARY.md`, then `documents/PROJECT_MASTER_CONTEXT.md` (canonical). `documents/README.md` indexes every other doc by task.

## Commands

Run from the matching subdirectory.

```bash
# Backend (needs JAVA_HOME)
cd backend && ./mvnw test                                   # full suite
cd backend && ./mvnw test -Dtest=ClassName                  # single test class
cd backend && ./mvnw test -Dtest=ClassName#methodName        # single test method

# Frontend
cd frontend && npm run dev       # vite dev server
cd frontend && npm run build     # production build
cd frontend && npm run lint      # oxlint, must be 0 errors (baseline: 10 warnings)

# Frontend plain-Node utility tests (not part of npm scripts)
node --test frontend/src/utils/*.test.js frontend/src/api/*.test.js
node --test frontend/src/utils/someFile.test.js              # single file
```

Windows uses `mvnw.cmd` / `npm.cmd`. If `JAVA_HOME` isn't set or Maven needs network access to resolve dependencies, say so rather than skipping/faking test results.

## Architecture

**One deployable, many domains.** This is a modular monolith: a single Spring Boot 4 / Java 21 JAR serves the built React SPA, backed by MySQL (Flyway-migrated) and Redis (login sessions + OTP only — not a general cache). Cloudflare Tunnel sits in front; nothing here runs as separate services.

Backend package boundaries (`backend/src/main/java/com/cfc/system`), each owning its own entities/repositories/services:

| Package | Responsibility |
| --- | --- |
| `auth` | Login, JWT issuance/refresh, OTP |
| `account` | Platform users, platform departments, per-app permissions, permission audit log |
| `booking` | Room/car booking, approval, resources, dashboard |
| `office` | Công văn (document) workflow — drafting, approval/delegation, issuance, mentions |
| `platform` | File storage for Office, durable notification outbox |
| `notification` | In-app, WebSocket (STOMP), push, email delivery |
| `hr` | HR domain (attendance, workforce, payroll, probation, salary raises, OCR, Telegram, Excel import/export) — see AGENTS.md §9–10 for the detailed module map |
| `health` | Employee health record ("sổ sức khỏe") import/lookup/reporting |
| `infrastructure` | Internal network/device inventory |

Two independent **access models** coexist by design — don't try to unify them: HR authorization is driven by `users.role` (`ADMIN`/`MANAGER`/`HR_STAFF`); every other app (`booking`, `office`, platform admin) is driven by per-app grants in `plt_user_app_permissions`, checked by `AppAccessService` on every request (never trust client-sent role/permission fields). `ADMIN` is the only role that can grant app permissions.

**Schema**: legacy tables are Hibernate-managed; everything new is Flyway (`db/migration/`, `hr_*`, `plt_*`, `ofc_*` prefixes plus platform infra — V1 through V43 as of 2026-11-30, with V29/V37/V43 as Java migrations because of legacy MySQL `ENUM` columns). Current schema = entities + migrations, not any standalone SQL dump file.

**Frontend** (`frontend/src/`) is one React 19 + Vite codebase serving all apps from one build: `pages/{admin,booking,health,home,hr,office}` per app-area, `components/{admin,booking,calendar,hr,office,ui}` for shared widgets, `contexts/` + hooks for state (no Redux/Zustand). Shared chrome (`PageHeader`, loading/empty/error states, pagination, drawers) lives in `HrUi.jsx` and `components/ui` — reuse it instead of hand-rolling per-page states.

**Knowledge graph tooling**: `.codegraph/` (CodeGraph, exact source/call-graph — see global CodeGraph instructions) and `graphify-out/graph.json` (Graphify, broader architecture/doc relationships, static snapshot — see `documents/KNOWLEDGE_GRAPH.md`). After relevant changes, refresh with `bash scripts/update-knowledge-graph.sh`.

## Things that aren't obvious from reading one file

- Don't reach for pnpm workspaces, Turborepo, or Prisma — this project moved away from that monorepo tooling; backend (Maven) and frontend (npm/Vite) are deliberately separate.
- Don't touch `application.yml`, `vite.config.js`, or `SecurityConfig.java` as a side effect of an unrelated task — only when the task explicitly calls for it.
- Commit messages and PR descriptions are Vietnamese; identifiers stay English (see AGENTS.md §5 for the full language split between code, DB, UI text, and comments).
