# Office asset borrowing frontend

React with JavaScript, Vite, React Router, plain CSS, Oxlint, and Prettier. The UI implements the approved v9 wireframe with a blue sidebar, responsive navigation, split-screen authentication, and self-hosted IBM Plex Sans / Plus Jakarta Sans typography. All workflows use the Spring Boot API.

## Run locally

Use Node.js 24 LTS and npm. Start the sibling Spring Boot backend on http://localhost:8080 using its README. Register an employee account at /register, use an existing account, or provision demo accounts through the backend's demo profile; passwords are never bundled with the frontend.

```sh
npm ci
npm run dev
```

Open http://localhost:5173. Use localhost consistently for both services so cookie sessions work. Port 5173 matches the backend's default credentialed CORS origin.

The default API base is http://localhost:8080/api. To override it, copy .env.example to .env.local and set VITE_API_BASE_URL, then restart Vite. VITE_ variables are public configuration; never put credentials in them. Configure FRONTEND_ORIGINS on the backend if the frontend origin changes.

## Features

- Registration with required first/last names, email login, password confirmation, validation, duplicate-email feedback, and return to login with the email prefilled.
- Full names in requester tables, request details/history, and the account menu; admin search matches requester names and emails.
- Login, logout, session restoration, and role-based routing. Unauthenticated users go to /login; Admin and User accounts route to /admin and /user.
- Admin overview: pending approvals, active loans, overdue counts, and upcoming returns, with direct decision/return actions. Counts include all approved pages and exclude future reservations from active loans.
- Admin: category and asset create/edit/delete, search and filters, server pagination, request details/history, approve/reject with required notes, and return confirmation with optional notes.
- User: asset search/category filters, paired date-range availability checks, borrowing submission, own request history, status filters, details, and pagination.
- Loading, empty, validation, server conflict, and connection failure states. Abortable reads prevent old filter responses replacing newer results.
- Accessible native dialogs with keyboard focus containment, Escape dismissal, focus restoration, and duplicate-submit protection. Tables scroll inside their panels on smaller screens.

Availability and lifecycle rules remain authoritative on the backend. Started loans block all new submissions and approvals until an Admin confirms return, including requests for dates after the planned due date. The employee catalog keeps borrowed and overdue assets visible as "Tidak tersedia" and disables Ajukan when `borrowingAvailable` is false. Future reservations still use date overlap checks. A stale open form receives the server's 409 error (`ASSET_NOT_RETURNED` or `ASSET_OVERDUE`); the UI never bypasses that validation.

## Session and CSRF behavior

Every API request includes credentials. The client obtains the server-provided CSRF token/header from GET /auth/csrf, includes them on every mutation, and bootstraps again after login/logout. Tokens and account state stay in memory; the browser manages the HttpOnly session cookie.

On 401, the frontend clears its authenticated state. On 403, it checks the session and refreshes CSRF for the next explicit action. Failed writes are never automatically replayed. A network failure during a write can leave its outcome uncertain; reload the list before submitting again.

The shared response envelope, pagination metadata, error codes, and fieldErrors are preserved. Dates use the Asia/Jakarta business timezone.

## Commands

| Command              | Purpose                                         |
| -------------------- | ----------------------------------------------- |
| npm run dev          | Local Vite server                               |
| npm run build        | Production build in dist/                       |
| npm run preview      | Serve the production build                      |
| npm run lint         | JavaScript/React checks                         |
| npm run format       | Format source and config                        |
| npm run format:check | Check formatting                                |
| npm test             | API client and date validation unit tests       |
| npm run test:e2e     | Real-browser tests against a disposable backend |

## Browser integration tests

First build the sibling backend JAR using Java 25 and its Maven wrapper. Set JAVA_HOME if Java is not on PATH. Install the browser once:

```sh
npx playwright install chromium
npm run test:e2e
```

The runner starts the built JAR with local,demo (in-memory H2) on port 18086 and an isolated Vite instance on port 5174. It generates temporary account passwords, checks the workflows through real browser cookies/CORS/CSRF, and stops its own processes. It does not use the working MySQL database or the backend on port 8080. Ports must be free.

Override E2E_API_PORT / E2E_FRONTEND_PORT if needed. E2E_BROWSER_EXECUTABLE optionally selects an existing compatible Chromium executable. Logs and screenshots are ignored under .integration/. Playwright output is ignored under test-results/.

The workflows cover registration, duplicate usernames, password validation/confirmation, new-account login, admin overview navigation/counts, login failures, session restoration, role routing, category/asset CRUD, duplicate and referenced-category errors, borrowing, conflicting approval/submission, rejection, return/history, pagination/search, soft-deletion history, mobile overflow, and rejected writes after session expiry. Unit tests run in CI; browser tests require the sibling backend and run explicitly.

## Structure

```text
src/
  api/          Credentialed HTTP client and server error messages
  auth/         Session provider and role helpers
  components/   Shared UI, native modal, and operation forms
  hooks/        Abortable API reads and search debounce
  lib/          Business dates and status labels
  pages/        Login/registration and role-specific dashboard
tests/          Unit tests and real-API browser workflow
scripts/        Disposable integration runner
```

Reference documents are in the sibling _docs/fe directory. Backend startup and security details are in ../backend/README.md. These sibling files are outside this standalone frontend repository.
