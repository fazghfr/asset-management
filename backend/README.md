# Office asset lending backend

Spring Boot 4.0.11, Java 25, Maven, MySQL 8.4. Phases 0–4 provide the six-table domain, migrations, repositories, availability policy, shared HTTP infrastructure, demo provisioning, session authentication, category CRUD, Admin inventory management, User borrowing, and Admin requisition lifecycle. All twenty business endpoints are implemented.

Domain/schema decisions: [Phase 0 decision log](../_docs/be/phase-0-decisions.md). API shapes: [contract v1.2](../_docs/fe/asset-borrowing-api-contracts.md).

Account registration extends the original twenty-endpoint scope with `POST /api/auth/register` (21 business endpoints total). Public registration always creates a USER account; Admin provisioning remains trusted/local only.

Phase 5 handoff: [endpoint audit and acceptance record](../_docs/be/phase-5-acceptance-record.md). Browser integration remains unverified: the supplied HTML is a simulated wireframe.

Final phase 5 verification (2026-12-22): default `mvnw.cmd verify` passed 57 executed tests, 46 MySQL skips; MySQL-enabled verification passed all 103 tests with zero failures/errors/skips and built the executable JAR. MySQL 8.4.3 test schema: `asset_lending_phase5_verify_20261222`. `python scripts/local_acceptance.py` passed all twenty endpoints and fresh migration/restart assertions using separate schema `asset_lending_phase5_http_final_20261222`, profile `mysql,demo`, port 18085. Logs: `target/phase5-h2-verify.log`, `target/phase5-mysql-verify.log`, `target/phase5-http-acceptance.log`, `target/phase5-http-start.log`, `target/phase5-http-restart.log`. The runner stopped its processes; normal application data was not modified.

## Phase 5 acceptance

Run these layers sequentially from `backend`, with Java 25 configured. Python 3.9+ is required only for the standard-library HTTP scripts (no pip packages). Use your local MySQL credentials through `DB_USERNAME` / `DB_PASSWORD`; commands below use the README's local root default.

```powershell
# Fast layer. Disable the opt-in flag if inherited from an earlier terminal run.
Remove-Item Env:PHASE0_MYSQL_TEST -ErrorAction SilentlyContinue
.\mvnw.cmd verify
if ($LASTEXITCODE -ne 0) { throw 'Verification failed' }

# Disposable test database only: feature tests delete their fixtures.
mysql -u root -p -e "CREATE DATABASE asset_lending_acceptance_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;"
$env:PHASE0_MYSQL_TEST = 'true'
$env:PHASE0_TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/asset_lending_acceptance_test'
.\mvnw.cmd verify
if ($LASTEXITCODE -ne 0) { throw 'MySQL verification failed' }

# Separate initially empty database for real HTTP and restart checks.
mysql -u root -p -e "CREATE DATABASE asset_lending_acceptance_http CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;"
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/asset_lending_acceptance_http'
# Supply DEMO_ADMIN_PASSWORD / DEMO_USER_PASSWORD as described in Demo accounts.
python scripts/local_acceptance.py
if ($LASTEXITCODE -ne 0) { throw 'HTTP acceptance failed' }
```

The runner starts the built JAR with `mysql,demo` on port 18085 (override `SERVER_PORT`), waits for health, runs every business endpoint, restarts its process and checks retained accounts/history/soft deletion and invalidated sessions. It stops its own child process even on failure. Internal HTTP calls consistently use 127.0.0.1; Origin remains localhost:5173. Keep the build and runner sequential on Windows because the running JVM holds the JAR open.

If demo passwords are absent, this runner generates temporary passwords for a **fresh database only**. For repeat runs on the same schema, supply the original account passwords through the environment: provisioning never overwrites existing accounts. The walkthrough is rerunnable with known credentials; it retains uniquely named soft-deleted assets and their histories. It does not clean or drop the schema. Startup/restart logs are `target/phase5-http-start.log` and `target/phase5-http-restart.log`.

To test an already running disposable instance, set the demo passwords and run `python scripts/acceptance.py`. Override `ACCEPTANCE_BASE_URL` if needed; default is http://localhost:8080. It uses separate cookie jars, obtains real masked CSRF tokens, logs in with environment credentials, and refreshes tokens after login. It checks session rotation/restoration/logout, all 20 endpoints, errors, history, pagination totals, identity injection, empty 204 bodies and credentialed CORS headers. It prints fixture names, never credentials/tokens.

The Login page maps to login/me; Admin inventory/categories/requests map to their respective endpoints; User browsing/submission/history map to assets/requisitions/me. Both dashboards use logout/me. Use the fetch flow below to connect those pages. No frontend build is present, so actual browser rendering, cookie enforcement and navigation are not claimed as tested.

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

This creates `admin@example.com` / ADMIN (Admin Account) and `user@example.com` / USER (User Account) when absent, with BCrypt strength 12. Existing accounts are never overwritten. Passwords require 12 or more characters and at most 72 UTF-8 bytes. Missing passwords fail demo startup; the runner never logs them. Demo provisioning is disabled by default. Only required role records are seeded by migrations.

These database accounts authenticate through `POST /api/auth/login`. There is no generated starter account or password. New Users can self-register as described below; Admin accounts require trusted provisioning.

## Account registration

Bootstrap `GET /api/auth/csrf`, retain its session cookie, then send `POST /api/auth/register` with that token's `X-CSRF-TOKEN` header and JSON:

```json
{"username":"new-user@example.com","firstName":"New","lastName":"User","password":"a-long-personal-password"}
```

Success is HTTP 201 with `{"message":"Success","data":{"id":3,"username":"new-user@example.com","firstName":"New","lastName":"User","name":"New User","role":"USER"}}`. The server always assigns USER: client fields such as `role`, `roleId`, `id`, or `passwordHash` cannot grant Admin access or override generated data. Account responses return id, username, firstName, lastName, name, and role; credentials are never returned. Registration does not authenticate the session; next call the normal login endpoint, then refresh CSRF as described below. An existing authenticated session is preserved if it registers another account.

The `username` field is a valid email address (including a dotted domain), trimmed and normalized to lowercase, with a maximum of 100 Unicode code points. Login uses the same normalization. Email uniqueness is therefore case insensitive through normalized storage. First and last names are required, trimmed, and limited to 100 Unicode code points each. `name` is computed as first name + a space + last name. Passwords are preserved exactly, nonblank, at least 12 Unicode characters and at most 72 UTF-8 bytes; they use BCrypt strength 12. Invalid input returns 400 `VALIDATION_ERROR`; missing/invalid CSRF returns 403 `FORBIDDEN`; duplicate emails return 409 `DUPLICATE_USERNAME`, including concurrent registrations.

Flyway V5 adds non-null `first_name` and `last_name` columns. Existing rows receive their original username as first name and `Account` as last name. It preserves existing credentials and account/history IDs. Requisition requester and history actor summaries also include firstName, lastName, and name.

### Update the three existing local accounts

After V5 has run, this explicit local-only utility maps `admin`, `user`, and `Akun testing` to `admin@example.com` (Admin Account), `user@example.com` (User Account), and `user1@example.com` (Akun Testing), preserving IDs and roles. It resets these three passwords to `passwordtest` using BCrypt strength 12. It accepts only the local `asset_lending` URL and rolls back all updates if account mappings conflict. This is separate from automatic migrations and demo provisioning.

```powershell
.\mvnw.cmd dependency:build-classpath '-Dmdep.outputFile=target/account-update-classpath.txt'
$accountClasspath = (Get-Content target/account-update-classpath.txt -Raw).Trim()
& "$env:JAVA_HOME/bin/java.exe" --class-path $accountClasspath scripts/UpdateLocalAccounts.java 'jdbc:mysql://127.0.0.1:3306/asset_lending'
```

Restart the backend to load the new API and invalidate old sessions; sign in with email afterward.

The local-only native Bruno collection at `api/bruno` includes folder **7. Account registration**, after the original sanity flow. It initializes a unique username, checks CSRF/validation/duplicate handling, attempts Admin role injection, registers and logs in a USER, checks `/auth/me`, verifies User/Admin access restrictions and logs out. It uses your private environment's `userPassword` for the test account (must meet the registration password limits); runtime credentials/IDs are not written into environment files. The created test account remains because there is no account deletion API. The collection and private credentials stay excluded from Git.

Registration verification on 2026-12-22: MySQL-enabled `mvnw.cmd verify` passed all 117 tests with zero failures/errors/skips and built the JAR. This includes seven registration tests on H2 and the same seven on MySQL, covering public CSRF registration/login, immutable USER assignment, password hashing/limits, invalid requests, case-sensitive duplicates and concurrent duplicate HTTP responses. It used `PHASE0_MYSQL_TEST=true` and `PHASE0_TEST_DB_URL=jdbc:mysql://127.0.0.1:3306/asset_lending_registration_verify_20261222` with the existing local root defaults. Bruno CLI 4.4.0 then passed all 98 requests and 432 script tests twice against the packaged app and dedicated database `asset_lending_registration_http_20261222`, `mysql,demo`, port 18087. Logs: `target/registration-mysql-verify.log`, `target/registration-bruno-verify.log`. Verification servers were stopped; normal local accounts were not changed by these tests. Restart your usual backend process to load the new route.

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
const account = (await login.json()).data; // id, username (email), firstName, lastName, name, role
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

On page reload, bootstrap CSRF and call `/auth/me` to restore account context. Sessions expire after 30 minutes of inactivity. A protected read after expiry returns 401 `UNAUTHENTICATED`; an unsafe request with a stale/missing token returns 403 `FORBIDDEN` before authentication. Restore the login screen and bootstrap a fresh token. Do not automatically replay a business mutation. Wrong-role requests also return 403; refreshing a token does not change role permissions. Valid-token invalid credentials return a generic 401; malformed/blank credentials return 400. Email usernames are trimmed and normalized to lowercase; passwords are preserved exactly and limited to 72 UTF-8 bytes.

The session cookie is `JSESSIONID`, host-only, path `/`, HttpOnly, SameSite=Lax, and uses cookie-only tracking (no session IDs in URLs). Local HTTP defaults to Secure=false. For HTTPS set `SESSION_COOKIE_SECURE=true`, configure exact HTTPS frontend origins, and use the same site for frontend/backend so SameSite=Lax permits credentialed requests. TLS termination/forwarded-header trust must be configured for your deployment. Cross-site embedding is outside this setup. Logout invalidates the server session and expires the cookie with the same attributes. Sessions are stored in this JVM and do not survive restarts or span replicas.

Both roles can read categories. `/api/admin/**` requires ADMIN; asset browsing and owned requisition routes require USER. `/auth/me` and `/auth/logout` require authentication. Unknown routes are denied by default. Public routes are CSRF bootstrap, login and registration (both CSRF-protected), and GET `/actuator/health`.

## Categories and Admin inventory

After login and CSRF refresh, both roles can call `GET /api/categories?search=lap`. Admin responses include `activeAssetCount`; User responses currently include it too. Category writes use `POST /api/admin/categories` and `PUT /api/admin/categories/{id}` with `{"name":"Laptop"}`. `DELETE /api/admin/categories/{id}` returns an empty 204 when no active assets use the category, or 409 `CATEGORY_IN_USE` otherwise. Categories referenced only by deleted assets are soft-deleted and hidden from lists/selectors; their history and unique names remain reserved. Unreferenced categories are hard-deleted. Writes to or assignments using deleted categories return 404. Category deletion and asset assignment share a category lock.

Admin inventory uses `GET /api/admin/assets?search=think&categoryId=1&availabilityStatus=AVAILABLE&page=0&size=10`. All filters are optional and combine; search matches literal code/name fragments case-insensitively. Results exclude deleted assets, sort by ID ascending, and include `pagination` alongside `data`. Page defaults are 0/10; sizes must be 1–100. A nonexistent category filter returns an empty list.

Create with `POST /api/admin/assets`; edit with `PUT /api/admin/assets/{id}`. Both require the complete body:

```json
{"code":"LPT001","name":"ThinkPad","categoryId":1,"availabilityStatus":"AVAILABLE"}
```

Use the same credentialed fetch and CSRF header as the authentication example for every write. Names/codes are stripped; limits are category name 100, asset code 50, asset name 200 Unicode code points. Duplicate names/codes return their documented 409 codes. Codes remain reserved after deletion. Every Asset response includes nested category, persisted `availabilityStatus`, computed `borrowingAvailable`, and computed `borrowingStatus` for today's business date.

`DELETE /api/admin/assets/{id}` soft deletes and returns an empty 204. Latest PENDING/APPROVED requisitions block deletion. Disabling an asset with any latest APPROVED request also returns 409 `ASSET_HAS_ACTIVE_REQUISITIONS`, including future/overdue loans. Returned/rejected history remains stored after deletion; later edits/deletes of the asset return 404. Borrowing state never changes the operational flag automatically.

Confirmed returns immediately release availability, including the same business day and the remaining planned period. Admin inventory and employee browsing show `AVAILABLE` after return unless another outstanding approval or operational restriction applies. New requests and approvals may reuse the asset today; completed loan history remains intact.

## User borrowing

All four routes require a User session. Browse with `GET /api/assets?search=think&categoryId=1&borrowDate=2026-12-23&returnDueDate=2026-12-25&page=0&size=10`. Dates are optional as a complete pair; omitted dates evaluate business today. Only operational, non-deleted assets appear, including reservations with computed availability for the selected interval.

Submit `POST /api/requisitions` with `{"assetId":1,"borrowDate":"2026-12-23","returnDueDate":"2026-12-25","necessityRemarks":"Team presentation"}` and the CSRF header. Dates must start today or later, due date must be on/after borrow date, and stripped purpose must contain 1–2000 Unicode code points. The 201 response includes the full detail with one server-generated PENDING history entry. Pending requests do not reserve dates. After input validation, missing/deleted assets return 404; operational unavailability, unresolved overdue, active unreturned borrowing, and future reservation overlap return 409 with `ASSET_UNAVAILABLE`, `ASSET_OVERDUE`, `ASSET_NOT_RETURNED`, and `ASSET_DATE_CONFLICT`, in that order.

An APPROVED loan with no recorded return blocks all users and all requested periods from the start of its borrow date in Asia/Jakarta, even periods after its planned due date. `GET /api/assets` keeps these assets visible with `borrowingAvailable: false` and `borrowingStatus: BORROWED` or `OVERDUE`. Future approvals that have not started only block overlapping dates. Only an Admin-confirmed return releases a started loan; existing approvals are preserved. The same policy applies to new submissions and approval of previously pending requests, under the shared asset lock. No schema migration is required.

Read owned requests with `GET /api/requisitions/me?search=think&status=PENDING&page=0&size=10`, sorted by request timestamp then ID descending. `GET /api/requisitions/me/{id}` adds chronological status history. Non-owned details return 404. Historical asset summaries remain readable after asset deletion. See [phase 3](../_docs/be/phase-3-user-borrowing.md) for implementation and verification details.

## Admin requisitions

Admin sessions can list all requests through `GET /api/admin/requisitions?search=think&status=PENDING&page=0&size=10`. Search matches literal fragments of asset code/name or requester email or full name. Results use request timestamp then ID descending; `GET /api/admin/requisitions/{id}` includes ordered history, including requests for soft-deleted assets.

Use `POST /api/admin/requisitions/{id}/approve` or `/reject` with `{"notes":"Reviewed"}` and the CSRF header. Both require PENDING and stripped notes containing 1–2000 Unicode code points. Approval rechecks dates (borrow date must not have passed), asset eligibility, overdue and active unreturned loans, and inclusive conflicts, using the same 409 codes as submission. `POST /api/admin/requisitions/{id}/return` requires APPROVED and the borrow date to have arrived. It accepts no body or `{"notes":"Received"}`; blank optional notes become null. Return records the actual server timestamp and one history entry atomically. All transitions return updated details; repeated/invalid transitions return 409 `INVALID_STATUS_TRANSITION`.

Lifecycle writes resolve only the immutable asset ID before locking the asset. Their READ COMMITTED transactions re-read the request/status and availability after acquiring the lock. Submission, decisions, returns, disabling, and deletion serialize on that same asset lock. Operational availability is preserved; current history determines borrowing availability. Lock timeouts/deadlocks map to 409 `CONCURRENT_MODIFICATION`. See [phase 4](../_docs/be/phase-4-admin-requisitions.md) for concurrency evidence.

## Verification

```powershell
.\mvnw.cmd verify
```

This runs H2 persistence, domain/availability, inventory and requisition HTTP/transaction tests, HTTP/error, BCrypt provisioning, and session/CSRF/role/CORS tests, including a real HTTP cookie lifecycle. Security checks use actual controllers. MySQL tests are skipped unless explicitly enabled. They use a separate test database, never the application database. Feature suites clear category/asset/requisition fixtures in that database between tests, so it must contain only disposable test data:

```powershell
mysql -u root -p -e "CREATE DATABASE asset_lending_phase0_test CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_as_cs;"
$env:PHASE0_MYSQL_TEST = 'true'
$env:PHASE0_TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/asset_lending_phase0_test'
# DB_USERNAME / DB_PASSWORD also apply to this connection.
.\mvnw.cmd verify
```

The tests migrate and validate that schema, then exercise latest-status tie-breaks, owner filtering, soft deletion, restricted foreign keys, retained code uniqueness, date CHECKs, case-sensitive identity and UTC timestamps. Persistence test mutations roll back; feature fixtures are cleared before/after tests. The dedicated database and Flyway tables remain for reuse. MySQL lifecycle tests use separate transactions/connections and bounded coordinated workers to verify overlapping/adjacent approvals, approve/reject races, duplicate returns, fresh reads after a pre-lock lookup, disabling/deletion races, and the real five-second lock timeout envelope.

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

Phase 4 verification on 2026-12-22: MySQL-enabled `mvnw.cmd verify` passed all 97 tests with zero failures/errors/skips and built the executable JAR. Ten Admin lifecycle tests run on H2 and repeat on MySQL 8.4.3, with nine additional MySQL concurrency/timeout tests. The dedicated database is `asset_lending_phase4_verify_20261222`; generated log: `target/phase4-mysql-verify.log`.


Email/name update verification (2026-12-22): all 120 H2/MySQL tests passed with zero failures, errors, or skips using the isolated `asset_lending_email_names_verify_20261222` schema. The populated-schema migration test preserves account/history links. Frontend verification passed 10 unit tests, all five Playwright integration tests, lint, and production build. The local `asset_lending` accounts were updated separately and all three email logins and restored names were verified; the four requisitions and ten history entries retained their IDs and user references. The separate HTTP acceptance run passed all 20 endpoints and restart/persistence checks using `asset_lending_email_names_http_20261222`; logs are in `target/email-name-http-acceptance.log`.
