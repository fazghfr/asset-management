# Office Asset Lending

A web application for managing office assets and employee borrowing requests, from checking availability to approval and return tracking.

## Key features

- **Employee accounts:** Register, sign in, and access role-based dashboards for employees and administrators.
- **Asset management:** Administrators can create, edit, and delete assets and categories.
- **Asset discovery:** Search and filter the catalog, with availability checks for a selected borrowing period.
- **Borrowing requests:** Employees can submit requests and track their status and history.
- **Approval and returns:** Administrators can approve or reject requests with notes and record asset returns.
- **Admin overview:** Monitor pending approvals, active loans, overdue assets, and upcoming returns.
- **Responsive interface:** Paginated tables, search filters, and clear validation and error messages.

## Technology

React and Vite frontend, Spring Boot and Java backend, and MySQL with Flyway migrations. Authentication uses cookie-based sessions with CSRF protection.

See the [frontend README](frontend/README.md) and [backend README](backend/README.md) for setup and development instructions.
