# Office asset borrowing frontend

React with JavaScript, Vite, React Router, plain CSS, Oxlint, and Prettier.

## Run locally

Use Node.js 24 LTS (also recorded in .nvmrc) and npm.

```sh
npm ci
npm run dev
```

Open http://localhost:5173. The port is fixed to match the backend's allowed frontend origin.

## Initial commit scope

The supplied HTML wireframe is the visual reference. This scaffold preserves its grayscale styling, Indonesian labels, login layout, and Admin/User dashboard tabs.

- /login: credential form, password visibility toggle, and an explicit preview notice on submit.
- /admin: asset inventory, categories, and requisition tables.
- /user: asset browsing and the preview employee's requisition history.
- Tabs, text search, category/status filters, and empty results work with local fixtures.
- Tables scroll horizontally on small screens; labels, keyboard focus, and a skip link are included.

The preview navigation is intentionally public. It does not authenticate users or enforce roles. Login, logout, mutations, detail dialogs, date-range availability, and API pagination are deferred; their dashboard controls are disabled. Sample data is isolated in src/data/preview.js and no credentials or tokens are persisted.

## Commands

| Command              | Purpose                      |
| -------------------- | ---------------------------- |
| npm run dev          | Local Vite server            |
| npm run build        | Production build in dist/    |
| npm run preview      | Preview the production build |
| npm run lint         | JavaScript/React checks      |
| npm run format       | Format source and config     |
| npm run format:check | Check formatting             |

## Structure

```text
src/
  components/   Shared branding, preview layout, fields, badges, tables
  data/         Illustrative wireframe fixtures
  pages/        Login and role-specific dashboard surfaces
  App.jsx       Routes
  main.jsx      React and router setup
  index.css     Wireframe styles and responsive rules
```

## Backend handoff

Reference documents live in the sibling _docs/fe directory: asset-borrowing-api-contracts.md and asset-borrowing-wireframes (1).html. Backend setup/security details are in ../backend/README.md. These sibling references are outside this standalone frontend repository.

Future integration should use http://localhost:8080/api with credentialed fetch requests and the shared response envelope. Bootstrap CSRF with GET /auth/csrf, send the returned header/token for mutations, and refresh it after login/logout. Restore sessions through /auth/me and enforce role-aware navigation after authentication. Availability and lifecycle decisions remain server-authoritative.

The frontend is a separate Git repository, matching the existing backend layout. No backend files are changed.
