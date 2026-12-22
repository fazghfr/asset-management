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

## How to Run

These instructions run both services locally on a fresh machine. Keep the backend and frontend running in separate terminals. Windows examples use PowerShell; macOS/Linux alternatives are included below.

### Prerequisites

- Git.
- JDK **25**, with `JAVA_HOME` pointing to the JDK installation directory and its `bin` directory on `PATH`.
- Node.js **24** with npm.
- MySQL **8.4**, running locally on port `3306`, with the `mysql` client available on `PATH`. You can skip MySQL when using the H2 option below.
- Internet access for the first dependency download. Maven is downloaded automatically by the included wrapper.

Check your installation:

```sh
git --version
java -version
node --version
npm --version
mysql --version
```

Clone the application and enter its directory:

```sh
git clone https://github.com/fazghfr/asset-management.git
cd asset-management
```

### Backend

**1. Create the database.** Start your MySQL service, then run this command and enter your local MySQL root password when prompted:

```sh
mysql -u root -p -e "CREATE DATABASE asset_lending CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;"
```

The backend database account must have permission to create and alter tables in this database. Flyway creates the tables, applies migrations, and seeds the `ADMIN` and `USER` roles automatically; no SQL import is required.

**2. Configure and start the backend.** From the repository root, replace the password placeholders with your own values:

```powershell
cd backend
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/asset_lending'
$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = 'your-mysql-password'
$env:DEMO_ADMIN_PASSWORD = 'choose-your-own-admin-password'
$env:DEMO_USER_PASSWORD = 'choose-your-own-user-password'
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=mysql,demo'
```

For macOS/Linux, use the equivalent commands:

```sh
cd backend
chmod +x mvnw
export DB_URL='jdbc:mysql://127.0.0.1:3306/asset_lending'
export DB_USERNAME='root'
export DB_PASSWORD='your-mysql-password'
export DEMO_ADMIN_PASSWORD='choose-your-own-admin-password'
export DEMO_USER_PASSWORD='choose-your-own-user-password'
./mvnw spring-boot:run -Dspring-boot.run.profiles=mysql,demo
```

Demo passwords must contain at least 12 characters and at most 72 UTF-8 bytes. The `demo` profile creates `admin@example.com` and `user@example.com` with the passwords you supplied. Existing accounts and passwords are preserved on subsequent starts. Environment variables apply to the current terminal session; set them again in a new terminal. Keep credentials out of committed files.

The API runs at `http://localhost:8080/api`. Open [the health endpoint](http://localhost:8080/actuator/health) and confirm it reports `"status":"UP"` before starting the frontend.

**Optional: run without MySQL.** Set the two demo password variables as above, then use the following command from `backend` instead of the MySQL startup command:

```powershell
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=local,demo'
```

On macOS/Linux, use `./mvnw spring-boot:run -Dspring-boot.run.profiles=local,demo`. This uses an in-memory H2 database; its data is cleared when the backend stops. MySQL retains data between restarts.

### Frontend

Open a second terminal in the repository root:

```powershell
cd frontend
npm ci
Copy-Item .env.example .env.local
npm run dev
```

On macOS/Linux, replace `Copy-Item .env.example .env.local` with `cp .env.example .env.local`.

The copied `.env.local` contains:

```dotenv
VITE_API_BASE_URL=http://localhost:8080/api
```

Open [http://localhost:5173](http://localhost:5173). Sign in with `admin@example.com` or `user@example.com` and the corresponding password you configured. You can also register a new employee account through **Daftar**. New accounts always receive the employee role.

A fresh database contains no assets or borrowing requests. Sign in as admin, create a category under **Kelola Kategori**, then add assets under **Kelola Aset**. Sign in as an employee to browse assets and submit a request; return to the admin account to approve, reject, or record its return. The screenshots below show sample data.

### Configuration and troubleshooting

| Setting | Default | Purpose |
| --- | --- | --- |
| Backend `DB_URL` | `jdbc:mysql://127.0.0.1:3306/asset_lending` | MySQL connection URL |
| Backend `DB_USERNAME` / `DB_PASSWORD` | `root` / empty | Local database credentials |
| Backend `SERVER_PORT` | `8080` | API port |
| Backend `FRONTEND_ORIGINS` | `http://localhost:5173` | Allowed frontend origin; accepts comma-separated exact origins |
| Frontend `VITE_API_BASE_URL` | `http://localhost:8080/api` | API URL, including `/api` |

Use `localhost` consistently in browser and API URLs so session cookies work. If you change the API port, update `VITE_API_BASE_URL` and restart Vite. If you change the frontend origin, update `FRONTEND_ORIGINS` and restart the backend. The examples assume both services run on the new machine; they are local development instructions.

If Java is not found, correct `JAVA_HOME` and `PATH`, then reopen the terminal. For database connection errors, check that MySQL is running and that the database name and credentials match. If a port is occupied, stop the conflicting service or configure a different port; Vite's port can be changed with `npm run dev -- --port 5174`. If demo login fails on an existing database, use the account's original password; demo provisioning does not reset it.

Stop each service with `Ctrl+C` in its terminal.

## Database Design

The design uses six normalized entities. Current requisition status is derived from history rather than duplicated on the parent requisition.

Email addresses are stored in the unique `users.username` column; registration validates and lowercases them. First and last names are required. Assets and categories use `deleted_at` for soft deletion.

```mermaid
erDiagram
    categories {
        bigint id PK
        varchar name UK
        datetime deleted_at "Nullable"
    }
    assets {
        bigint id PK
        varchar code UK
        varchar name
        bigint category_id FK
        enum availability_status "AVAILABLE / UNAVAILABLE"
        datetime deleted_at "Nullable"
    }
    roles {
        bigint id PK
        varchar name UK "ADMIN / USER"
    }
    users {
        bigint id PK
        varchar username UK "Email address"
        varchar first_name
        varchar last_name
        varchar password_hash
        bigint role_id FK
    }
    asset_requisitions {
        bigint id PK
        datetime requested_at
        date borrow_date
        date return_due_date
        datetime returned_at "Nullable"
        text necessity_remarks
        bigint asset_id FK
        bigint requested_by FK
    }
    asset_requisition_status_history {
        bigint id PK
        bigint requisition_id FK
        enum status "PENDING / APPROVED / REJECTED / RETURNED"
        datetime changed_at
        bigint changed_by FK
        text notes "Nullable"
    }
    categories ||--o{ assets : categorizes
    roles ||--o{ users : assigned_to
    assets ||--o{ asset_requisitions : requested_in
    users ||--o{ asset_requisitions : requests
    asset_requisitions ||--|{ asset_requisition_status_history : has
    users ||--o{ asset_requisition_status_history : changes
```

## Application Preview

Screenshots of all eight page views with sample data are stored in [`_docs/screenshots`](_docs/screenshots).

### Admin Pages

**Dashboard**

![Admin dashboard with pending approvals and upcoming returns](_docs/screenshots/admin-dashboard.png)

**Asset management**

![Admin asset inventory](_docs/screenshots/admin-assets.png)

**Category management**

![Admin asset categories](_docs/screenshots/admin-categories.png)

**Approvals and returns**

![Admin borrowing requests and return actions](_docs/screenshots/admin-approvals.png)

### User Pages

**Asset catalog**

![Employee asset catalog and borrowing availability](_docs/screenshots/user-assets.png)

**Request history**

![Employee borrowing request history](_docs/screenshots/user-request-history.png)

### Login and Register Page

**Login**

![Email and password login](_docs/screenshots/login.png)

**Registration**

![Employee account registration](_docs/screenshots/register.png)

