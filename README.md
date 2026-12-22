# Office asset lending backend

Spring Boot 4.0.11, Java 25, Maven, MySQL 8.4. Phases 0–2 provide the six-table domain, migrations, repositories, availability policy, shared HTTP infrastructure, demo provisioning, session authentication, category CRUD, and Admin inventory management. Eleven business endpoints are implemented; nine borrowing/lifecycle endpoints belong to phases 3–4.

Domain/schema decisions: [Phase 0 decision log](../_docs/be/phase-0-decisions.md). API shapes: [contract v1.1](../_docs/fe/asset-borrowing-api-contracts.md).

## Local startup

Start Laragon MySQL, then create an empty database:

```powershell
mysql -u root -p -e "CREATE DATABASE asset_lending CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;"
cd backend
$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = 'your-local-password'
.\mvnw.cmd spring-boot:run
```

The default profile is `mysql`, URL `jdbc:mysql://127.0.0.1:3306/asset_lending`, username root, password empty unless configured. Override `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `SERVER_PORT` with environment variables. Listen address defaults to 127.0.0.1:8080; health is at <http://localhost:8080/actuator/health>.

Flyway creates the schema and reference roles before Hibernate validates mappings. There is no automatic schema update or automatic baseline of existing databases. For an existing populated database, inspect and reconcile its schema before adopting migrations; do not reset it or enable automatic baselining to hide mismatches. MySQL-only V3 fixes comparison collation. Both profiles use READ COMMITTED; MySQL row-lock waits are bounded to five seconds.

To run with ephemeral H2, with the same structural migrations and Hibernate validation:

```powershell
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=local'
```

H2 uses MySQL mode and loses its data when the JVM exits. MySQL remains authoritative for collation and locking semantics.

## Demo accounts

Select `demo` explicitly alongside a database profile. Supply passwords through your shell/environment (do not commit them):

```powershell
# Set DEMO_ADMIN_PASSWORD and DEMO_USER_PASSWORD in your environment first.
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=mysql,demo'
```

This creates `admin` / ADMIN and `user` / USER when absent, with BCrypt strength 12. Existing accounts are never overwritten. Passwords require 12 or more characters and at most 72 UTF-8 bytes. Missing passwords fail demo startup; the runner never logs them. Demo provisioning is disabled by default. Only required role records are seeded by migrations; there is no registration/account API.

These database accounts authenticate through `POST /api/auth/login`. There is no generated starter account or password. Without demo provisioning, supply accounts through your existing trusted provisioning process; no public registration route exists.

## Browser authentication

Use `http://localhost:5173` for the frontend and `http://localhost:8080` for API requests. Do not mix `localhost` and `127.0.0.1`: cookies are scoped by hostname. Credentialed CORS permits exactly `http://localhost:5173` by default. Override `FRONTEND_ORIGINS` with a comma-separated list of exact origins when needed; use no wildcard. Preflight permits GET/POST/PUT/DELETE/OPTIONS and Content-Type/X-CSRF-TOKEN headers.

`GET /api/auth/csrf` is public infrastructure and returns `{"message":"Success","data":{"headerName":"X-CSRF-TOKEN","token":"..."}}`. It establishes a server session. The token uses Spring's default XOR masking and must be sent exactly as returned; it has no separate JavaScript-readable cookie. Responses use Spring Security's no-store cache policy. Keep the token in memory, and include credentials on every fetch:

```javascript
const base = 'http://localhost:8080/api';
let csrf;
async function refreshCsrf() {
  const response = await fetch(`${base}/auth/csrf`, { credentials: 'include' });
  if (!response.ok) throw new Error('CSRF bootstrap failed');
  csrf = (await response.json()).data;
}
await refreshCsrf();
const login = await fetch(`${base}/auth/login`, {
  method: 'POST', credentials: 'include',
  headers: { 'Content-Type': 'application/json', [csrf.headerName]: csrf.token },
  body: JSON.stringify({ username, password })
});
if (!login.ok) throw new Error('Login failed');
const account = (await login.json()).data; // id, username, role only
await refreshCsrf(); // successful login rotates session ID and invalidates old token
const me = await fetch(`${base}/auth/me`, { credentials: 'include' });
// Send [csrf.headerName]: csrf.token with every POST/PUT/DELETE.
const logout = await fetch(`${base}/auth/logout`, {
  method: 'POST', credentials: 'include',
  headers: { [csrf.headerName]: csrf.token }
});
if (logout.status !== 204) throw new Error('Logout failed');
await refreshCsrf(); // new anonymous session/token before a later login
```

On page reload, bootstrap CSRF and call `/auth/me` to restore account context. Sessions expire after 30 minutes of inactivity. A protected read after expiry returns 401 `UNAUTHENTICATED`; an unsafe request with a stale/missing token returns 403 `FORBIDDEN` before authentication. Restore the login screen and bootstrap a fresh token. Do not automatically replay a business mutation. Wrong-role requests also return 403; refreshing a token does not change role permissions. Valid-token invalid credentials return a generic 401; malformed/blank credentials return 400. Usernames are stripped and case/accent-sensitive; passwords are preserved exactly and limited to 72 UTF-8 bytes.

The session cookie is `JSESSIONID`, host-only, path `/`, HttpOnly, SameSite=Lax, and uses cookie-only tracking (no session IDs in URLs). Local HTTP defaults to Secure=false. For HTTPS set `SESSION_COOKIE_SECURE=true`, configure exact HTTPS frontend origins, and use the same site for frontend/backend so SameSite=Lax permits credentialed requests. TLS termination/forwarded-header trust must be configured for your deployment. Cross-site embedding is outside this setup. Logout invalidates the server session and expires the cookie with the same attributes. Sessions are stored in this JVM and do not survive restarts or span replicas.

Both roles can read categories. `/api/admin/**` requires ADMIN; asset browsing and owned requisition routes require USER. `/auth/me` and `/auth/logout` require authentication. Unknown routes are denied by default. Public routes are CSRF bootstrap, login (still CSRF-protected), and GET `/actuator/health`; unfinished business controllers are not provided by phase 1.

## Categories and Admin inventory

After login and CSRF refresh, both roles can call `GET /api/categories?search=lap`. Admin responses include `activeAssetCount`; User responses currently include it too. Category writes use `POST /api/admin/categories` and `PUT /api/admin/categories/{id}` with `{"name":"Laptop"}`. `DELETE /api/admin/categories/{id}` returns an empty 204 or 409 `CATEGORY_IN_USE`, including references from deleted assets.

Admin inventory uses `GET /api/admin/assets?search=think&categoryId=1&availabilityStatus=AVAILABLE&page=0&size=10`. All filters are optional and combine; search matches literal code/name fragments case-insensitively. Results exclude deleted assets, sort by ID ascending, and include `pagination` alongside `data`. Page defaults are 0/10; sizes must be 1–100. A nonexistent category filter returns an empty list.

Create with `POST /api/admin/assets`; edit with `PUT /api/admin/assets/{id}`. Both require the complete body:

```json
{"code":"LPT001","name":"ThinkPad","categoryId":1,"availabilityStatus":"AVAILABLE"}
```

Use the same credentialed fetch and CSRF header as the authentication example for every write. Names/codes are stripped; limits are category name 100, asset code 50, asset name 200 Unicode code points. Duplicate names/codes return their documented 409 codes. Codes remain reserved after deletion. Every Asset response includes nested category, persisted `availabilityStatus`, computed `borrowingAvailable`, and computed `borrowingStatus` for today's business date.

`DELETE /api/admin/assets/{id}` soft deletes and returns an empty 204. Latest PENDING/APPROVED requisitions block deletion. Disabling an asset with any latest APPROVED request also returns 409 `ASSET_HAS_ACTIVE_REQUISITIONS`, including future/overdue loans. Returned/rejected history remains stored after deletion; later edits/deletes of the asset return 404. Borrowing state never changes the operational flag automatically.

## Verification

```powershell
.\mvnw.cmd verify
```

This runs H2 persistence, domain/availability, inventory HTTP/transaction, HTTP/error, BCrypt provisioning, and session/CSRF/role/CORS tests, including a real HTTP cookie lifecycle. Category/inventory security checks use actual controllers; future borrowing routes use test-only handlers. MySQL tests are skipped unless explicitly enabled. They use a separate test database, never the application database. The inventory suite clears category/asset/requisition fixtures in that database between tests, so it must contain only disposable test data:

```powershell
mysql -u root -p -e "CREATE DATABASE asset_lending_phase0_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;"
$env:PHASE0_MYSQL_TEST = 'true'
$env:PHASE0_TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/asset_lending_phase0_test'
# DB_USERNAME / DB_PASSWORD also apply to this connection.
.\mvnw.cmd verify
```

The tests migrate and validate that schema, then exercise latest-status tie-breaks, owner filtering, soft deletion, restricted foreign keys, retained code uniqueness, date CHECKs, case-sensitive identity and UTC timestamps. Test mutations roll back; the dedicated database and Flyway tables remain for reuse. Lifecycle concurrency tests belong to phases 4/5.

Build output is `target/asset-lending-0.0.1-SNAPSHOT.jar`:

```powershell
java -jar .\target\asset-lending-0.0.1-SNAPSHOT.jar
```

Installed tool locations on this machine:

- JDK: `C:\Users\fauza\AppData\Local\Programs\JavaTools\jdk-25.0.2`
- Maven: `C:\Users\fauza\AppData\Local\Programs\JavaTools\apache-maven-3.9.16`
- MySQL: `C:\laragon\bin\mysql\mysql-8.4.3-winx64`

If the terminal has not inherited the configured Java PATH, set `$env:JAVA_HOME` to the JDK directory before using the wrapper. Add its `bin` directory to PATH for direct `java` commands.

Verification on 2026-12-22: `mvnw.cmd verify` passed all 24 tests with MySQL enabled (six MySQL persistence tests), with zero failures/errors/skips, and built the executable JAR.

Phase 1 verification on 2026-12-22: `mvnw.cmd verify` passed 26 tests with six MySQL checks skipped; MySQL-enabled verification then passed all 32 tests with zero failures/errors/skips, including eight new authentication/security tests. MySQL checks reused `asset_lending_phase0_verify_20261222`. Authentication is tested with H2-backed accounts, MockMvc role probes and an embedded-server HTTP cookie lifecycle. Logs are generated at `target/phase1-verify.log` and `target/phase1-mysql-verify.log`.

Phase 2 verification on 2026-12-22: default `verify` passed 34 executed tests with 14 MySQL checks skipped. Full MySQL-enabled `verify` passed all 48 tests with zero failures/errors/skips and built the executable JAR. Eight inventory tests run on H2 and repeat on MySQL 8.4.3, using the dedicated `asset_lending_phase2_verify_20261222` database. The inventory suite clears its fixtures before/after each test. Coverage includes CRUD/validation, literal search/filter combinations, deterministic pagination, database uniqueness and FK-failure mapping, soft deletion/history, current/future/overdue approval guards, and actual controller role/CSRF enforcement. Logs: `target/phase2-verify.log`, `target/phase2-mysql-verify.log`.
