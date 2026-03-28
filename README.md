# Personal Finance Tracker

A full-stack personal finance application for tracking income, expenses, budgets, goals, recurring transactions, and account balances.

This repository contains:
- `frontend`: React + TypeScript + Vite web app
- `backend`: Spring Boot REST API with JWT auth
- `postgres`: database managed via Docker/Podman compose

## What This App Does

- Auth: register, login, refresh token, forgot/reset password
- Dashboard: monthly income/expense snapshot and net balance
- Transactions: create, update, delete, filter, transfer between accounts
- Categories: income/expense categories with colors
- Budgets: monthly budgets with usage status
- Goals: savings goals with contribute/withdraw flows
- Recurring: scheduled recurring entries with active/paused states
- Reports: category spend, income vs expense trend, account balance trend
- Export: filtered transaction CSV export

## Tech Stack

- Frontend: React 18, TypeScript, React Router 6, Vite 5
- Backend: Java 17, Spring Boot 3.2, Spring Security, Spring Data JPA, Flyway
- Database: PostgreSQL 16
- API Documentation: springdoc OpenAPI + Swagger UI
- Testing: JUnit + Spring Boot Test + H2 + Testcontainers

## Architecture Overview

- Frontend calls `/api/*` endpoints.
- In local Vite dev mode, `/api` is proxied to `VITE_DEV_API_TARGET`.
- Backend secures API routes with JWT bearer tokens.
- Flyway applies SQL migrations on backend startup.
- Data is persisted in PostgreSQL.
- Recurring task processing runs on a configurable cron schedule.

## Repository Structure

```text
.
|-- backend
|   |-- src/main/java/com/amiti/finance
|   |   |-- controller
|   |   |-- service
|   |   |-- dao
|   |   |-- entity
|   |   |-- security
|   |-- src/main/resources
|   |   |-- application.yml
|   |   |-- db/migration
|   |-- compose.yml
|   |-- pom.xml
|-- frontend
|   |-- src
|   |   |-- pages
|   |   |-- components
|   |   |-- services
|   |   |-- context
|   |-- package.json
|-- README.md
```

## Prerequisites

- Java 17
- Node.js 18+ and npm
- Docker or Podman (for local database and containerized runs)

## Quick Start (Local, Recommended)

### Step 1: Start PostgreSQL

Run from `backend`:

```powershell
docker compose up -d postgres
```

### Step 2: Run backend

Run from `backend`:

```powershell
$env:SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5432/finance_db"
$env:SPRING_DATASOURCE_USERNAME="postgres"
$env:SPRING_DATASOURCE_PASSWORD="root"
.\mvnw.cmd spring-boot:run
```

Backend URL: `http://localhost:8080`

### Step 3: Run frontend

Run from `frontend`:

```powershell
npm install
$env:VITE_DEV_API_TARGET="http://localhost:8080"
npm run dev
```

Frontend URL: `http://localhost:5173`

## Full Container Run

Run from `backend`:

```powershell
docker compose up --build
```

Service URLs:
- Frontend: `http://localhost:3000`
- Backend: `http://localhost:8080`
- PostgreSQL: `localhost:5432`

## API Modules

- `/api/auth`: register, login, refresh, forgot-password, reset-password
- `/api/dashboard`: overview metrics and summaries
- `/api/transactions`: paginated list, get by id, create, update, delete
- `/api/categories`: list/create/update/delete categories
- `/api/accounts`: list/create/update and fund transfer
- `/api/budgets`: list/create/update/delete monthly budgets
- `/api/goals`: list/create/update plus contribute/withdraw
- `/api/recurring`: list/create/update/delete recurring entries
- `/api/reports`: analytics endpoints + CSV export

## Authentication and Security

- Public routes are `POST /api/auth/**`, `/swagger-ui/**`, `/v3/api-docs/**`, and `/actuator/health`.
- All other API routes require `Authorization: Bearer <access_token>`.
- Access token and refresh token are returned by auth endpoints.
- Frontend automatically attempts token refresh on 401 responses.
- Login endpoint is rate-limited by backend config.

Password rules (register/reset):
- Minimum 8 characters
- Must include upper-case, lower-case, and a digit

## Configuration Reference

Backend (`backend/src/main/resources/application.yml`):
- `SPRING_DATASOURCE_URL`: default `jdbc:postgresql://localhost:5432/personalfinancetracker`
- `SPRING_DATASOURCE_USERNAME`: default `postgres`
- `SPRING_DATASOURCE_PASSWORD`: default `root`
- `APP_SECURITY_JWT_SECRET`: default development secret
- `APP_CORS_ALLOWED_ORIGINS`: default includes `http://localhost:5173`
- `APP_CORS_ALLOWED_ORIGIN_PATTERNS`: local network patterns allowed
- `app.security.jwt.access-token-minutes`: default `15`
- `app.security.jwt.refresh-token-days`: default `7`
- `app.security.jwt.password-reset-minutes`: default `30`
- `app.login-rate-limit.window-seconds`: default `60`
- `app.login-rate-limit.max-attempts`: default `10`
- `app.recurring.cron`: default `0 0 * * * *` (hourly)

Frontend:
- `VITE_DEV_API_TARGET`: Vite proxy target for `/api` (default `http://localhost:8081`)
- `VITE_API_BASE_URL`: optional absolute backend base URL for direct API requests

## API Documentation and Health

- Swagger UI: `http://localhost:8080/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`
- Health endpoint: `http://localhost:8080/actuator/health`

## Database Notes

- Schema is managed via Flyway SQL migrations in `backend/src/main/resources/db/migration`.
- Initial migration creates core tables: `users`, `refresh_tokens`, `password_reset_tokens`, `accounts`, `categories`, `transactions`, `transaction_tags`, `budgets`, `goals`, `goal_entries`, `recurring_transactions`.
- Initial migration also seeds a set of default system categories.

## Testing

From `backend`:

```powershell
.\mvnw.cmd test
```

Integration profile (PostgreSQL Testcontainers):

```powershell
.\mvnw.cmd -Dspring.profiles.active=integration test
```

Test profile behavior:
- `test` profile uses in-memory H2 for fast local runs
- `integration` profile uses PostgreSQL Testcontainers

## Build Commands

Backend from `backend`:

```powershell
.\mvnw.cmd -DskipTests package
```

Frontend from `frontend`:

```powershell
npm run build
```

## Common Troubleshooting

- Frontend cannot reach backend in dev mode: set `VITE_DEV_API_TARGET=http://localhost:8080` before `npm run dev`.
- CORS errors in browser: verify `APP_CORS_ALLOWED_ORIGINS` includes your frontend URL.
- Database connection failed on startup: compose uses database `finance_db`, while backend default datasource URL points to `personalfinancetracker`; set `SPRING_DATASOURCE_URL` explicitly.
- Forgot password email not received: local setup logs reset tokens via `LoggingEmailSender`; use backend logs to retrieve the token.

## Suggested Local Workflow

1. Start postgres using compose.
2. Start backend with explicit datasource env vars.
3. Start frontend with `VITE_DEV_API_TARGET=http://localhost:8080`.
4. Register a user and begin creating accounts, categories, and transactions.
