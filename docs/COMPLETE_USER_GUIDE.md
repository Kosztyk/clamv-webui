# ClamAV Web UI 2.1.1 — Complete User, Administrator & Deployment Guide

**Documentation edition:** 13 December 2026

**Source edition:** [ClamAV Web UI 2.1.1](releases/v2.1.1.md), including `clamctl` and its MCP server

**Example registry image:** `kosztyk/clamav-web-client:v2`  
**Current local build tag:** `clamav-web-client:2.1.1-local`

This is the **single, consolidated how-to** for people deploying, administering or using ClamAV Web UI. It covers all available browser pages and fields, deployment alternatives, environment variables and persisted settings, authentication, database and scan modes, native ClamdTop, the *separate* REST bridge, machine APIs, CLI, MCP, monitoring, upgrade and troubleshooting. Where the source explicitly leaves a feature unsupported, the limitation is documented rather than presented as an option.

> **Image provenance:** The current source includes Spring Boot 4.2.0, PostgreSQL JDBC 42.7.15, the non-root runtime, opt-in reverse-proxy HTTPS recognition and webhook resilience. Updating this repository does not publish a Docker Hub image. Verify the image digest before assuming the example `v2` tag includes these changes, or build the current source normally with `docker build --pull -t clamav-web-client:2.1.1-local .`.

**What changed in 2.1.1.** The Web UI still runs on Java 21. The ClamAV client 2.3.0 integration keeps time limits for TCP and Unix sockets and rejects malformed or incomplete scan replies. Check any OIDC provider's issuer and subject before rollout using the [OIDC compatibility guide](OIDC_CONFIGURATION_COMPATIBILITY.md). The root Compose file pins the scanner to ClamAV 1.5.5 unless `CLAMAV_BASE_IMAGE` overrides it. The native `clamdtop` monitor in the Web UI image is a separate component.

**Configuration Center:** `/admin/configuration-center` provides categorized, conditional fields with deployment locks, review and live/restart tracking. Fresh installs and failed startup use protected `/setup/` before the database initializes. Direct HTTP setup works on the published application port; confirm HTTP configuration on the page before submitting credentials. A reverse proxy is optional. Start with [Configuration Center and minimal Compose](CONFIGURATION_CENTER.md); use the [full field reference](CONFIGURATION_REFERENCE.md). Existing Compose configuration remains supported.

For the current upgrade procedure and expected runtime test results, including
LAN access with a self-signed certificate, see [Update and verify](UPDATE_AND_VERIFY.md).
The [release notes](releases/v2.1.1.md) summarize defaults and compatibility;
[field validation](FIELD_VALIDATION.md) distinguishes reported deployments from
automated test coverage.

**Database Test connection:** see [the corrected database probe](DATABASE_CONNECTION_TESTS.md) for PostgreSQL/MySQL/MariaDB timeout budgets, safe diagnostics and the informational first-run H2 result. Testing remains separate from saving or migrations.

## Two supported configuration methods

- **GUI-managed setup:** use [the minimum Compose example](../docker-compose.minimal.yaml). It requires no application environment variables. Follow [README: Configuration Center](../README.md#configure-the-app-with-configuration-center).
- **Compose-managed or hybrid setup:** declare the selected fields in `environment`, using your own private connection values. They remain authoritative/read-only in the GUI; omitted settings stay editable there. See [README: docker-compose.yaml](../README.md#configure-the-app-with-docker-composeyaml) and [the complete environment example](../docker-compose.environment.yaml).

Both use the same built-in application code and standard Docker build. First-run `/setup/` uses this separately generated owner credential:

```bash
docker exec clamav-web-client sh -c 'cat /app/conf/configuration-recovery-token; echo'
```

Run it on the Docker host for the correct container. The name matches the minimum example; substitute an existing container name or use `docker compose exec -T clamav-web-client` for a differently named container. Complete review/apply and select **Start application** before trying `/login`. The generated `/app/data/bootstrap-admin-password` is a different credential, created only when initializing a new application's local administrator.

## Table of contents

<!-- TOC START -->
1. [Table of contents](#table-of-contents)
2. [1. Architecture, capabilities and limitations](#1-architecture-capabilities-and-limitations)
3. [2. Installation choices and prerequisites](#2-installation-choices-and-prerequisites)
4. [3. Complete Compose A — new install, H2 and bundled ClamD](#3-complete-compose-a-new-install-h2-and-bundled-clamd)
5. [4. Complete Compose B — remote ClamD + existing PostgreSQL + optional REST bridge](#4-complete-compose-b-remote-clamd-existing-postgresql-optional-rest-bridge)
6. [5. Native path scans, uploads, ClamdTop filenames and watched folders](#5-native-path-scans-uploads-clamdtop-filenames-and-watched-folders)
7. [6. Build, verify or publish the current source](#6-build-verify-or-publish-the-current-source)
8. [7. First login, session and local user management](#7-first-login-session-and-local-user-management)
9. [8. Dashboard, Main and native ClamdTop](#8-dashboard-main-and-native-clamdtop)
10. [9. Scan page — every field and job behavior](#9-scan-page-every-field-and-job-behavior)
11. [10. Jobs, history, verdicts, retention and quarantine](#10-jobs-history-verdicts-retention-and-quarantine)
12. [11. Configuration Center — scan policy and notification fields](#11-configuration-center-scan-policy-and-notification-fields)
13. [12. Administration → Endpoints — field-by-field](#12-administration-endpoints-field-by-field)
14. [13. API Scan and API Reports — optional **external** REST scanner](#13-api-scan-and-api-reports-optional-external-rest-scanner)
15. [14. Watch Directories — setup, controls and operating limits](#14-watch-directories-setup-controls-and-operating-limits)
16. [15. Authentication Management — provider tests, saves and recovery](#15-authentication-management-provider-tests-saves-and-recovery)
17. [16. API Tokens, `/api/v1`, legacy API, scope and curl examples](#16-api-tokens-apiv1-legacy-api-scope-and-curl-examples)
18. [17. Audit Log and accountability](#17-audit-log-and-accountability)
19. [18. Monitoring & clients — Prometheus, Grafana, alerting, downloads](#18-monitoring-clients-prometheus-grafana-alerting-downloads)
20. [19. Configuration — mounted clamd.conf / freshclam.conf inspection & inheritance](#19-configuration-mounted-clamdconf-freshclamconf-inspection-inheritance)
21. [20. Exhaustive deployment & configuration variable reference](#20-exhaustive-deployment-configuration-variable-reference)
22. [21. SQL migrations, upgrading, data integrity and PostgreSQL legacy OID](#21-sql-migrations-upgrading-data-integrity-and-postgresql-legacy-oid)
23. [22. Reverse proxy, certificates, secrets and network security](#22-reverse-proxy-certificates-secrets-and-network-security)
24. [23. `clamctl` CLI — installation, commands and exit codes](#23-clamctl-cli-installation-commands-and-exit-codes)
25. [24. MCP — assistant-facing tools, resources and deployment](#24-mcp-assistant-facing-tools-resources-and-deployment)
26. [25. End-to-end verification and EICAR detection](#25-end-to-end-verification-and-eicar-detection)
27. [26. Troubleshooting by symptom](#26-troubleshooting-by-symptom)
28. [27. Operational security checklist](#27-operational-security-checklist)
29. [28. Further reference inside the repository](#28-further-reference-inside-the-repository)
<!-- TOC END -->

---

## 1. Architecture, capabilities and limitations

ClamAV Web UI is a **Spring Boot/Thymeleaf Java application**. It controls one or more ClamAV `clamd` daemons (TCP or supported Unix socket), stores users/jobs/audit and endpoint records in SQL, and persists application policies and secrets in `conf`. An independent `clamctl` executable implements command-line and MCP workflows. Optional Grafana/Prometheus services are external. Optional **API Scan / API Reports** talk to a *different* compatible REST scanning service, not to the built-in `/api/v1` endpoints.

```text
Browser / HTTPS proxy  ---->  ClamAV Web UI :8080
                                  |  |  |\
                                  |  |  | +-- REST bridge -> optional external REST scanner
                                  |  |  +----> SQL (H2 file / PostgreSQL / MySQL / MariaDB)
                                  |  +------> conf + data mounts (policy, key, uploads, quarantine)
                                  +---------> clamd :3310 (private TCP or Unix socket)
                                              ^
                                              | same absolute file paths REQUIRED for native path scans
clamctl or MCP client ---- HTTPS + scoped token -> Web UI /api/v1
Prometheus ----------- Bearer scrape token --> /actuator/prometheus
Grafana -------------- queries Prometheus (not the Web UI directly)
```

**Supported:** browser UI and local roles; direct ClamD scans; asynchronous job lifecycle; native ClamdTop; allowed-root path scanning; configurable watcher; quarantine on the server; direct completion webhooks; audit; API tokens; external REST adapter; LDAP/AD and OIDC; vendor SQL migrations; metrics; daemon configuration observation; six languages; separate CLI/MCP binaries.

**Not offered:** an embedded ClamD daemon in the Web UI image; a browser-side local antivirus agent; scanning arbitrary client-machine directories via a server-path form; independent ClamD scan history import; multi-replica high availability; automatic H2-to-Postgres data transfer; browser quarantine restore; SMTP/email notification UI; a native MCP server inside the Java process; direct `clamd.conf` writing or daemon reload; an embedded Grafana/Prometheus server. A mail dependency may be present without a user-facing SMTP workflow.

### 1.1 Roles and menus

| Page/route | Role | Main functions |
|---|---|---|
| `/login` | Unauthenticated | Local username/password, LDAP sign-in (when enabled), SSO button (when configured) |
| `/dashboard` | VIEWER+ | Endpoint health and recent managed jobs; optional REST summary |
| `/main` | VIEWER+ | Select daemon and inspect PING, VERSION and STATS |
| `/clamdtop` | VIEWER+ | True interactive ClamdTop via WebSocket and PTY |
| `/scan` | OPERATOR+ | Multi-file upload and approved server-path scan |
| `/jobs`, `/jobs/{id}` | OPERATOR+ | Job list, status, verdict and details |
| `/api-scan`, `/api-reports` | OPERATOR+ | Separate upstream REST scanner upload, live jobs, analytics/export |
| `/admin/configuration-center` | ADMIN | Sole global settings editor; validated review, encrypted secrets and live/restart activation |
| `/admin/settings` | ADMIN | Compatibility redirect to Configuration Center → Scanning |
| `/admin/endpoints` | ADMIN | Additional named ClamD engines; the default engine links to Configuration Center |
| `/admin/users` | ADMIN | Local user create/delete/password reset/role |
| `/admin/watch` | ADMIN | Watched directories and endpoint assignment |
| `/admin/api-tokens` | ADMIN | Scoped machine token issue/list/revoke |
| `/admin/settings/authentication` | ADMIN | Compatibility redirect to Configuration Center → Identity & API |
| `/admin/integrations` | ADMIN | Read-only Prometheus status, monitoring files and CLI/MCP instructions |
| `/admin/configuration` | ADMIN | clamd/freshclam observer and effective policy; live samples |
| `/admin/audit` | ADMIN | Security and administration audit events |

`ADMIN` includes `OPERATOR` and `VIEWER`; `OPERATOR` includes `VIEWER`. URLs are server-authorized, not merely hidden from the sidebar. The login/header language selector supports **English, Ukrainian, Romanian, French, Spanish and German**; selection persists via `clamav_lang` cookie. Appearance control provides light/dark mode.

## 2. Installation choices and prerequisites

Required: Docker Engine with Compose plugin (or Java 17+/Maven for source compilation); a reachable and properly configured ClamD daemon; persistent writable directories for `conf` and `data`; a browser. ClamD needs current signature data. Reserve at least the space required by uploaded files, quarantine, databases and signature downloads. Direct HTTP GUI setup and administration work on a trusted network with explicit on-page confirmation before configuration credentials are sent. HTTPS is optional for the GUI and required separately for API Bearer authentication; no reverse proxy is required for setup.

The container runs as **UID/GID `10001:10001`**. Prepare bind-mount ownership before first boot or upgrading a root-owned installation. See [non-root deployment and permission migration](NON_ROOT_CONTAINER.md) for Linux, Docker Desktop/named volumes, Kubernetes and native path/socket permissions.

**Choose one setup:**

1. **First installation:** bundled ClamD + local H2, **INSTREAM** scanning (Section 3).
2. **Home lab/production:** existing remote ClamD + external PostgreSQL, **INSTREAM** unless both containers share an identical absolute upload path (Section 4).
3. **Native file paths and directory watch:** share identical mount paths between UI and ClamD, add allowed roots and enable native path mode (Section 5).
4. **Custom security.1 build:** build a local image from the supplied source (Section 6). Do not confuse building locally with pulling the mutable `v2` image.

Never expose ClamD TCP 3310 on the public internet: its protocol does not provide web login or the application's API-token authorization. Create dedicated credentials for SQL and directory services. Avoid putting secrets in screenshots or public issue reports.

### 2.1 Which settings live where?

| Kind | Where to configure | Data location | When changes take effect |
|---|---|---|---|
| Container/image/host ports/mounts/`TZ` | Compose / deployment | Host Compose, environment, secrets | Recreate container |
| JDBC, proxy, context path, Java trust, central identity/REST clients | Configuration Center or deployment overrides | Encrypted central settings and matching key under `conf`; deployment remains authoritative | Restart; deployment changes require recreation |
| Default endpoint, upload mode | Configuration Center or `CLAMAV_HOST`/`PORT`, `CLAMAV_UPLOAD_PATH_SCAN_*` | Central settings / authoritative deployment fields | Central endpoint/policy live; deployment changes require recreation |
| Scan roots/size/storage/workers/quarantine/watch/webhook | Configuration Center only; deployment overrides remain supported | Central `./conf` file, with legacy settings as fallback | Policies live; workers/storage and webhook transport policy restart |
| Users, roles, endpoints, job history, audit, watches, API tokens | Respective Admin pages | SQL (H2 or external DB) | Live; persists across reboots |
| LDAP/OIDC providers | Configuration Center or authoritative deployment properties | Central encrypted file or legacy SQL settings with their matching keys | Restart; legacy saved provider values are preserved on upgrade |
| Metrics enable/token | Configuration Center / authoritative deployment | Central encrypted token or legacy `./conf/integrations.properties` hash | Gate/token live; moving listener port requires restart |
| Daemon config observation/inheritance | Configuration Center controls + read-only file mounts; status on Daemon status & files | Docker mounts + persisted observer preferences | File paths require restart; mode/polling live |
| CLI/MCP settings | `clamctl` config or its environment | On client machine | Separate process; unaffected by Java container restarts |

**Back up SQL + `conf` + `data` together.** Retain both `conf/configuration-center.key` and `conf/auth-settings.key` (or their explicit matching keys), central settings, recovery credential and database selection records. Lost keys make their corresponding saved credentials unreadable.

## 3. Complete Compose A — new install, H2 and bundled ClamD

Save the following as **`docker-compose.yaml`** in a *new, empty directory*. The same file is shipped as [`examples/compose/standalone-h2.yaml`](../examples/compose/standalone-h2.yaml).

```yaml
services:
  clamav-web-client:
    image: kosztyk/clamav-web-client:v2
    container_name: clamav-web-client
    security_opt:
      - no-new-privileges:true
    cap_drop:
      - ALL
    ports:
      - "127.0.0.1:8080:8080"
    environment:
      TZ: UTC
      CLAMAV_HOST: clamav-server
      CLAMAV_PORT: "3310"
      CLAMAV_UPLOAD_PATH_SCAN_ENABLED: "false"
      CLAMAV_UPLOAD_PATH_SCAN_FALLBACK_TO_INSTREAM: "false"
    volumes:
      - ./conf:/app/conf
      - ./data:/app/data
    depends_on:
      - clamav-server
    restart: unless-stopped

  clamav-server:
    image: clamav/clamav:1.5.5@sha256:cc5dfc094ba3afcec914ce00a860e9263d24ac6625131fc69c943cdd2bae5f56
    container_name: clamav-server
    volumes:
      - clamav-signatures:/var/lib/clamav
    restart: unless-stopped

volumes:
  clamav-signatures:
```

On the Docker host:

```bash
mkdir -p conf data
sudo chown -R 10001:10001 conf data
sudo chmod -R u+rwX conf data
docker compose config --quiet
docker compose pull
docker compose up -d
docker compose ps
docker compose logs --tail=100 clamav-web-client
docker compose logs --tail=100 clamav-server
```

Wait for ClamD to acquire usable signatures and become ready; daemon startup order alone does **not** guarantee readiness. Open `http://127.0.0.1:8080/setup/` on that host. Obtain the owner credential, unlock setup, review the database and ClamD connection, apply, and select **Start application**:

```bash
docker exec clamav-web-client sh -c 'cat /app/conf/configuration-recovery-token; echo'
```

After the main application initializes, open `/login` and obtain the generated administrator password for the new database:

```bash
docker compose exec -T clamav-web-client cat /app/data/bootstrap-admin-password
```

Username: `admin`. Go to **Administration → Users**, set a strong new password, verify it works, and remove `./data/bootstrap-admin-password` from the host with proper permissions. You may instead supply `CLAMAV_BOOTSTRAP_ADMIN_PASSWORD` (minimum 12 characters) **only on first creation of an empty database**; it does not reset an existing administrator. Do not place credentials in a public repository.

The example's loopback binding is intentionally **not externally accessible**. When an HTTPS Nginx proxy is on a different LAN host, replace `127.0.0.1` with the Docker host's specific trusted LAN IP and firewall it. For localhost-only access via SSH forwarding, retain loopback. Do not publish `3310` in this Compose.

## 4. Complete Compose B — remote ClamD + existing PostgreSQL + optional REST bridge

Use this when ClamD already runs on another server, including a home-lab setup with remote SQL. There is **no bundled ClamD service**. File uploads default to INSTREAM because the remote ClamD probably cannot see the Web UI's upload path. [`examples/compose/remote-clamd-postgres.yaml`](../examples/compose/remote-clamd-postgres.yaml) is the ready-to-copy form.

**`docker-compose.yaml`:**

```yaml
services:
  clamav-web-client:
    image: kosztyk/clamav-web-client:v2
    container_name: clamav-web-client
    security_opt:
      - no-new-privileges:true
    cap_drop:
      - ALL
    ports:
      - "${CLAMAV_WEB_BIND:-127.0.0.1}:8082:8080"
    environment:
      TZ: UTC
      CLAMAV_HOST: "${CLAMAV_HOST:?Set CLAMAV_HOST in .env}"
      CLAMAV_PORT: "${CLAMAV_PORT:-3310}"
      CLAMAV_UPLOAD_PATH_SCAN_ENABLED: "false"
      CLAMAV_UPLOAD_PATH_SCAN_FALLBACK_TO_INSTREAM: "false"
      SPRING_DATASOURCE_URL: "${SPRING_DATASOURCE_URL:?Set JDBC URL in .env}"
      SPRING_DATASOURCE_USERNAME: "${SPRING_DATASOURCE_USERNAME:?Set DB user in .env}"
      SPRING_DATASOURCE_PASSWORD: "${SPRING_DATASOURCE_PASSWORD:?Set DB password in .env}"
      SPRING_JPA_HIBERNATE_DDL_AUTO: validate
      SPRING_FLYWAY_ENABLED: "true"
      SPRING_FLYWAY_BASELINE_ON_MIGRATE: "false"
      CLAMAV_REST_URL: "${CLAMAV_REST_URL:-}"
      CLAMAV_REST_API_KEY: "${CLAMAV_REST_API_KEY:-}"
      CLAMAV_REST_FORM_KEY: FILES
      CLAMAV_REST_TIMEOUT_SECONDS: "10"
      CLAMAV_REST_UPLOAD_TIMEOUT_SECONDS: "3600"
      CLAMAV_REST_REPORT_MAX_JOBS: "5000"
      SERVER_FORWARD_HEADERS_STRATEGY: "${SERVER_FORWARD_HEADERS_STRATEGY:-none}"
    volumes:
      - ./conf:/app/conf
      - ./data:/app/data
    restart: unless-stopped
```

**Private `.env` file** alongside the Compose (do not commit):

```dotenv
CLAMAV_WEB_BIND=127.0.0.1
CLAMAV_HOST=scanner.example.internal
CLAMAV_PORT=3310
SPRING_DATASOURCE_URL=jdbc:postgresql://database.example.internal:5432/clamav
SPRING_DATASOURCE_USERNAME=clamav
SPRING_DATASOURCE_PASSWORD=YOUR_PRIVATE_PASSWORD
CLAMAV_REST_URL=
CLAMAV_REST_API_KEY=
SERVER_FORWARD_HEADERS_STRATEGY=none
```

These IP addresses illustrate a **private** LAN layout; substitute addresses actually reachable *from inside the Web UI container*. Create database `clamav` and a dedicated SQL account with appropriate schema DDL permissions **before** deploying. Use SQL TLS and protect DB port 5432. For an upstream compatible REST scanner, set `CLAMAV_REST_URL=http://REST_HOST:3000` and corresponding API key (or leave blank if none). Do **not** point `CLAMAV_REST_URL` at this GUI or its `/api/v1` endpoint.

```bash
mkdir -p conf data
sudo chown -R 10001:10001 conf data
sudo chmod -R u+rwX conf data
chmod 600 .env
docker compose config --quiet  # safe syntax validation; don't post the full rendered config
docker compose pull clamav-web-client
docker compose up -d
docker compose logs --tail=200 clamav-web-client
```

**For an existing, populated PostgreSQL database**, do **not** start with this new-install flow until reviewing Section 21 (Flyway history, schema, legacy OID columns and backups). A JDBC URL change does not migrate H2 data into PostgreSQL. `SPRING_JPA_PROPERTIES_HIBERNATE_JDBC_LOB_NON_CONTEXTUAL_CREATION=true` is not normally needed in this revision: `spring.jpa.properties.hibernate.jdbc.lob.non_contextual_creation=true` is already set in `application.properties`. The safe default is **`SPRING_FLYWAY_BASELINE_ON_MIGRATE=false`**, never blindly enable it just to suppress startup errors.

For MySQL or MariaDB replace the JDBC URL and SQL credentials: `jdbc:mysql://DBHOST:3306/clamav?connectionTimeZone=UTC` or `jdbc:mariadb://DBHOST:3306/clamav`. Built-in migration folders exist for H2, PostgreSQL, MySQL and MariaDB, but confirm migrations and driver behavior with your own database version before production rollout.

## 5. Native path scans, uploads, ClamdTop filenames and watched folders

These modes are easy to confuse:

| Operation | What it sends to ClamD | Needs same filesystem path on both sides? | Filename shown by `clamdtop`? |
|---|---|---|---|
| **INSTREAM upload** | File bytes across ClamD protocol | **No** | Often reports a stream/connection, **not the upload's path** |
| **Native uploaded-path scan** | Path of saved upload under `/app/data/uploads` | **Yes**, at the same absolute path | Normally an absolute file path |
| **Server-path scan** | User-supplied path already on the server | **Yes** | Usually the server path |
| **Watcher-triggered path** | Path found by polling an allowed directory | **Yes** | Usually the watched path |

To use native uploaded-path scans with **bundled** ClamD, use the UID-aligned scanner build and read-only upload mount. Private uploads require the daemon to run as UID 10001; [migration details](UPLOAD_RETENTION.md):

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_UPLOAD_DIR: "/app/data/uploads"
      CLAMAV_UPLOAD_PATH_SCAN_ENABLED: "true"
      CLAMAV_UPLOAD_PATH_SCAN_FALLBACK_TO_INSTREAM: "false"
    volumes:
      - ./data:/app/data
      - ./scandir:/scandir:ro
  clamav-server:
    image: clamav-server:1.5.5-uid10001-local
    pull_policy: build
    build:
      context: .
      dockerfile: Dockerfile.clamd
    volumes:
      - type: bind
        source: ./data/uploads
        target: /app/data/uploads
        read_only: true
        bind:
          create_host_path: false
      - ./scandir:/scandir:ro
```

The equivalent working override is shipped as [`shared-paths.override.yaml`](../examples/compose/shared-paths.override.yaml). To apply it to Compose A, create `./scandir` and run:

```bash
mkdir -p scandir
sudo install -d -o 10001 -g 10001 -m 0700 data/uploads
docker compose -f docker-compose.yaml -f examples/compose/shared-paths.override.yaml config --quiet
docker compose -f docker-compose.yaml -f examples/compose/shared-paths.override.yaml up -d --build
```

When composing volumes, inspect the merged configuration carefully; Compose merges mounts by target and multiple files can override existing entries. Prefer a single fully assembled Compose file for production. Path scans require `/scandir` to be an **allowed scan root**, configured under **Configuration Center → Scanning → `app.allowedScanRoots`** (default `/scandir`). Both **physical mount visibility** and **policy permission** are required. A file accessible only in the user's browser or only on the host will not be scannable by the Java container. If ClamD is remote, arrange compatible shared storage or use INSTREAM.

**Quarantine write implications:** `:ro` `/scandir` permits scans but prevents moving original server files into quarantine. An infected **uploaded copy** can be quarantined in the Web UI's writable `/app/data`. If you deliberately want infected original PATH/WATCH files moved, permit the necessary controlled writes on the source and quarantine filesystem and test permissions. Keep quarantine **outside all watched roots**. Do not silently grant broad host filesystem write access to achieve this.

**ClamdTop diagnostic:** If filenames show in development but not production, compare (1) upload mode env variables, (2) identical **upload-subdirectory** mounts in Web UI and ClamD (never the whole private data directory), (3) both containers' actual storage paths and the daemon UID, (4) whether a fallback to INSTREAM happened, and (5) whether the endpoint is a remote daemon without shared storage. `CLAMAV_UPLOAD_PATH_SCAN_FALLBACK_TO_INSTREAM=true` allows fallback when configured but can make ClamdTop show streams. It does **not** make arbitrary server paths remotely visible.

## 6. Build, verify or publish the current source

Run in the extracted application source folder or Git checkout (containing `pom.xml`, `src/`, `dashboards/` and `Dockerfile`):

```bash
mvn -B -ntp verify  # optional when host has Maven and JDK installed
docker build --pull -t clamav-web-client:2.1.1-local .
# Optional: scan local image if Docker Scout is installed:
docker scout cves local://clamav-web-client:2.1.1-local
```

The Dockerfile builds the application using Maven 3.10.0 and JDK 26 targeting Java 21, runs Maven verification, and places native `clamdtop`, `script` and ncurses runtime components in a Java 21 runtime image. To deploy **this locally built image** use:

```yaml
services:
  clamav-web-client:
    image: clamav-web-client:2.1.1-local
    pull_policy: never
    # Keep all the rest of your production ports/env/volumes as they were.
```

If you later publish your verified image as `kosztyk/clamav-web-client:v2`, that is a separate `docker login`, `docker tag` and `docker push` operation with permission to publish. Updating documentation on GitHub does **not** build or update Docker Hub images. The source security revision adjusts Spring Boot 4 and dependencies; see [`docs/SECURITY_DEPENDENCY_UPDATE.md`](SECURITY_DEPENDENCY_UPDATE.md) for the precise dependency list, limitations and verification report. Test against your database, LDAP/OIDC and ClamD before replacing a working deployment.

The full-source archive includes `publish-clamav-webui.sh` and `SOURCE_MANIFEST.sha256`. Use [the publishing guide](PUBLISHING.md) to validate and push this snapshot from macOS or Linux. It uses an isolated checkout, preserves Git history, disables pagers and supports protected-branch pull requests. It does not publish a container image.

## 7. First login, session and local user management

For a fresh installation, complete `/setup/` and select **Start application** first. Recover the setup owner credential with the command above; it is not the local `admin` password. Existing configured installations can proceed directly to `/login`.


1. Open `/login` through the appropriate origin, preferably HTTPS (e.g. `https://clamav.example.com/login`). Login form fields are **Username** and **Password**.
2. On the first empty database, retrieve `/app/data/bootstrap-admin-password` as in Section 3; sign in as `admin`.
3. In **Admin → Users** change the initial admin password. For each additional account, the **Add user** form has **Username**, **Password (12+ characters)**, **Role** (`VIEWER`, `OPERATOR`, `ADMIN`) and **Enabled**. Click **Create user**.
4. Existing user rows expose **Change access → Role / Account → Save access**, **New password → Reset password**, **Revoke sessions** and **Delete**. Deletion, disabling, role changes and password resets revoke all existing sessions for the account after commit. A failed/rolled-back change leaves sessions intact. The last enabled local administrator is protected.
5. Log out and verify the new credentials, then remove the bootstrap password file. `CLAMAV_BOOTSTRAP_ADMIN_PASSWORD` is not a post-install password reset mechanism.

Roles govern routes and API operations. The UI applies CSRF protection on browser forms. The next request from a revoked session receives `401 session_expired` for APIs or redirects to `/login?expired` for browser navigation. Local account state is also rechecked on each authenticated browser request. Sessions expire after 30 minutes idle or one hour since login by default; background refreshes cannot extend the absolute age. Edit both durations under **Configuration Center → Network → Reverse proxy & session security → Advanced** and recreate the application.

For an external user, remove access at the LDAP/OIDC provider, then select **External user sessions → Revoke sessions** on this page. Remote group memberships refresh on sign-in and are otherwise bounded by the absolute lifetime. Active provider configuration changes invalidate external sessions; Configuration Center changes require their displayed restart. Revocation and the session registry are per instance. See [session behavior, settings, limitations and tests](SESSION_REVOCATION.md).

## 8. Dashboard, Main and native ClamdTop

**Dashboard:** Open `/dashboard` for recent jobs, detections, ClamD status and optional REST scanner summary. The data in *Jobs* is from scans submitted through the Web UI, its API, CLI or MCP; it is **not** a universal history of every other system's direct ClamD operations.

**Main:** At `/main`, select the endpoint then **Refresh** to fetch daemon PING, VERSION and parsed/raw STATS. Connection failures can be network issues, disabled endpoint, missing signature database or a wrong TCP/socket target.

Each health snapshot shares a five-second network budget across these commands, including a three-second DNS/connect limit. A stalled endpoint returns a visible error while the scheduler's other threads continue their work. Scans have a separate long timeout; both TCP and Unix transports enforce deadlines and a 4 MiB reply limit. See [deployment settings and failure behavior](CLAMD_TIMEOUTS.md).

**ClamdTop:** At `/clamdtop` choose **Endpoint**, then **Connect** for an interactive native `clamdtop` terminal; **Disconnect** closes it. The terminal uses WebSocket path `/ws/clamdtop` and a PTY helper. Proxies must allow HTTP/1.1 upgrades. It samples the actual daemon, so activity from independent ClamD clients may be visible even though that activity isn't imported into Web UI jobs. ClamdTop's daemon filename display depends on scan command mode (Section 5). Terminal layout is designed to fit the panel's full width.

**ClamdTop session security (issue #38):** Every monitor starts a separate `script`/`clamdtop` native process with a four-key sanitized environment and without inherited JVM API, LDAP or OIDC secrets. At most **two** terminals per logged-in username and **eight** terminals across the Web UI instance can run simultaneously. Further attempts show a limit error; closing a tab/disconnecting releases its slot. A visible tab remains open through 30-second heartbeats even without typing; a hidden or abandoned tab expires after **180 seconds** plus up to 30 seconds scheduling delay. Reconnect manually when returning to an expired tab. Set **Native ClamdTop idle timeout (seconds)** under **Configuration Center → Monitoring → Native ClamdTop sessions** (1–86400 seconds; default 180) and restart. The optional Docker environment variable `CLAMAV_CLAMDTOP_IDLE_TIMEOUT_SECONDS` takes precedence and locks this field in the GUI. Refer to [security details and verification](ISSUE38_NATIVE_CLAMDTOP_SECURITY.md).

## 9. Scan page — every field and job behavior

At `/scan` two independent forms are available:

| Form | Field | Meaning and action |
|---|---|---|
| **Upload file(s)** | **Files** | Select one or more files from the browser; the UI uploads them into server-managed storage |
|  | **Clamd endpoint** | Select the daemon that will scan these files |
|  | **Queue upload scan** | Creates asynchronous upload scan job(s); visit Jobs for results |
| **Server path** | **Absolute path within allowed roots** | E.g. `/scandir/folder/file.txt`, a path **inside both server containers** (not a Windows/Mac client path) |
|  | **Clamd endpoint** | Select backend; it must have path access |
|  | **Queue path scan** | Adds an asynchronous server-path job |
| **Recent jobs** | List/link | Open a submitted job, including result and error details |

Uploads are limited by the minimum of proxy body-size, Spring servlet multipart limit, `app.upload.maxBytes`, and ClamD stream/file size limits. Default application maximum is **2 GiB** but that is not proof your proxy, memory/disk or `clamd.conf` can actually scan a 2 GiB file. Input paths are screened lexically against trusted configured/canonical roots before target resolution, then checked canonically to block `..`/symlink escape. Missing and denied paths show one generic error without exposing private path existence. Configured root aliases and in-root aliases work; arbitrary aliases outside every allowed root are rejected. See [path validation privacy](SCAN_PATH_PRIVACY.md). ClamD exclusion rules may further restrict files if observed and inherited.

Long submitted filenames, including 400-character names, are supported as job labels; storage uses a bounded ASCII name. Copying and SHA-256 hashing happen together before a short database transaction inserts the complete batch, so slow file copies do not reserve application database connections. Failed batches retain the cleanup guarantees described in [upload retention](UPLOAD_RETENTION.md). See [filename bounds and transaction tests](UPLOAD_FILENAMES.md).

**Results:** Accepted requests enter `QUEUED`, then `RUNNING`, then `FINISHED` with a verdict such as `OK`, `VIRUS_FOUND`, or `ERROR`. A queued job may show no final duration. Job progress is **state polling**, not per-byte percent complete. Closing the browser does not cancel the accepted server job. When a client times out, look up the original job ID before resubmitting.

## 10. Jobs, history, verdicts, retention and quarantine

**Uploaded copies:** clean files are deleted after completion by default, and infected copies are quarantined or deleted. Hourly retention expires managed orphan/completed copies after 24 hours while protecting active work. Job/audit history pruning is independently opt-in. See [all retention settings and native scanner migration](UPLOAD_RETENTION.md).

At `/jobs` browse the managed job history. The table refreshes automatically every two seconds while listed jobs are queued/running and every five seconds otherwise. Final statuses/verdicts appear without navigation; the last table is retained during transient errors. Polling pauses in background tabs and stops when leaving the page. Returning through the sidebar fetches a fresh page. Open `/jobs/{id}` to see the type (`UPLOAD`, `PATH`, `WATCH`), requested target, selected endpoint, submitter, submission/start/finish timestamps, status, verdict, detections and error details. A positive signature is different from an actual quarantine move. The app persists data in SQL; there is no claim of indefinite automated purging or a built-in legal hold/archive workflow.

**Quarantine setup:** Go to **Configuration Center → Scanning → Quarantine**. Set `app.quarantine.enabled=true` and `app.storage.quarantineDir=./data/quarantine` (or another **writable persisted path**), review and apply; restart when indicated. Protect host access to this folder. The operation may move a saved upload or writable server-side source on positive detection. An original file sitting on the uploading user's Mac is **not** moved. Read-only server path mounts cannot move their original files. No supported browser quarantine restore/download screen is provided; any restore must follow an operator-controlled filesystem/forensics procedure.

In the job APIs/MCP diagnostics, quarantine evidence may be `PENDING`, `RECORDED`, `FAILED`, `NOT_RECORDED`, `NOT_APPLICABLE` or `UNKNOWN`. `RECORDED` means a path was recorded in job evidence, **not** that the file was independently reverified as present. `FAILED` includes error code `QUARANTINE_FAILED` and a safe public message; the job detail page also shows a warning. The verdict remains `VIRUS_FOUND` so clients still recognize the detection. Older PATH/WATCH jobs can have incomplete evidence. A `VIRUS_FOUND` verdict does **not** guarantee successful quarantine. New quarantine filenames are short opaque IDs, independent of the source filename; the original upload label remains on its job.

## 11. Configuration Center — scan policy and notification fields

Use **Administration → Configuration center**. Scan policy, storage, workers, quarantine and watcher policy are under Scanning; direct webhooks are under Notifications. This is their sole editor. Changes use masked review, encrypted secret persistence and live/restart status in `conf/configuration-center.properties`; older properties remain a read-only compatibility source. `/admin/settings` redirects here.
| Exact settings key / UI field | Default | Purpose / guidance |
|---|---|---|
| `app.allowedScanRoots` | `/scandir` | Comma-separated absolute server roots allowed for PATH/WATCH scans. Docker mounts must independently expose them |
| `app.upload.maxBytes` | `2147483648` | Application max input in bytes, not a guarantee ClamD accepts the size |
| `app.concurrentScans` | `2` | Scan worker concurrency; **restart** to resize active pool |
| `app.storage.uploadDir` | `./data/uploads` | Temporary uploaded copies; private POSIX directory/files (`0700`/`0600`) |
| `app.uploads.deleteClean` | `true` | Remove clean copies after completion |
| `app.uploads.retentionHours` | `24` | Expire managed orphans/completed copies; active uploads protected |
| `app.history.jobsRetentionDays` | `0` | Optional completed job history pruning; 0 keeps history |
| `app.history.auditRetentionDays` | `0` | Optional SQL audit history pruning; 0 keeps history |
| `app.storage.quarantineDir` | `./data/quarantine` | Destination for infected server files; writable and outside watched input roots |
| `app.quarantine.enabled` | `false` | Whether an eligible positive scan triggers a quarantine attempt |
| `app.watch.enabled` | `false` | Global switch for watched-directory polling |
| `app.watch.pollSeconds` | `30` | Requested polling interval, with a one-second scheduler tick |
| `app.webhook.enabled` | `false` | Direct managed scan completion notification on/off |
| `app.webhook.url` / **Webhook URL** | Empty | Write-only receiver URL; blank edit retains previously saved value |
| `app.webhook.signing-secret` / **Webhook signing secret** | Empty (required when enabled) | Write-only ≥32 UTF-8 byte HMAC key; unsigned deliveries are blocked |
| `app.webhook.include-paths` | `false` | Allow scan target, quarantine path, and original foundViruses JSON path keys in webhook |
| `app.webhook.include-error-details` | `false` | Allow raw exception/error text in webhook |
| `app.webhook.include-identity` | `false` | Allow endpoint names and submitting usernames in webhook |
| **Clear the saved credential** | Unchecked | Explicitly clears the webhook URL and disables delivery after review/apply |
| `app.upload.pathScan.enabled` | `true` application default | Native upload path scanning; Docker `CLAMAV_UPLOAD_PATH_SCAN_ENABLED` overrides on startup |
| `app.upload.pathScan.fallbackToInstream` | `false` | Optional upload fallback; Docker `CLAMAV_UPLOAD_PATH_SCAN_FALLBACK_TO_INSTREAM` overrides |
| `clamav.service.host` / `port` / `platform` | `localhost` / `3310` / `UNIX` | Default engine under Connections; central changes apply live to its existing record |

Use **Review changes**, inspect the masked summary and apply. New credentials and sensitive configuration require local administrator verification. On HTTP, confirm trusted-network credential submission first. Blank secret inputs retain saved credentials; explicit clearing is reviewed. Enabling a webhook without a valid receiver is rejected. All connection, DNS, private-address and metadata safeguards remain enforced.
### 11.1 Direct webhooks

Direct scan notifications may include job ID, type, target, endpoint, submitter, final verdict, found signatures, error and available quarantine path. Compatible generic endpoints receive JSON; Discord endpoints receive adapted content with mentions disabled. Delivery failures do not erase scan results. There is **no durable local retry queue or delivery-history UI**. Upstream REST service webhooks (Section 13) are configured on the **external** REST scanner; these are distinct from direct managed job notifications.

Delivery now uses two dedicated background workers with a queue of 100 pending
notifications. Defaults are 5-second connect, 10-second read, 5-second DNS and
20-second total delivery deadlines. A hung receiver or full webhook queue cannot
occupy the scan workers; a full queue drops the new notification with a sanitized
warning. Payloads are snapshotted before dispatch; failures do not change results.

Private/local destinations are blocked by default and checked against the DNS
addresses actually used for each new connection. Redirects and retries are
disabled, and receiver bodies are ignored. To deliberately use an internal
receiver, set `CLAMAV_WEBHOOK_ALLOW_PRIVATE_ADDRESSES: "true"` in the Web UI
container's deployment environment and recreate it. Metadata/link-local and
other prohibited destinations remain blocked. The UI cannot relax this server
policy. All behavior is built into normal Docker/JAR builds; no helper is needed.

Full configuration table, Compose/Kubernetes guidance, payload behavior and
best-effort delivery limits: [Webhook resilience](WEBHOOK_RESILIENCE.md).

### 11.2 Recovery and legacy files

If the normal UI is unavailable, use the protected `/setup/` recovery page with its separate owner credential. It does not depend on the application database. Prefer reviewed configuration over hand-editing encrypted central files.

The older `conf/clamav-web-client.properties` is retained as a compatibility fallback. Before editing it, stop the app and back up the complete `conf` directory; deployment and centrally saved values still take precedence. Never replace existing runtime files with archive examples or edit encrypted credentials without their matching key. Use Configuration Center or protected recovery to change centrally managed values.

## 12. Administration → Endpoints — field-by-field

The default engine has one editor: **Configuration Center → Connections**. Its row here is read-only and links there. The forms below manage **additional named engines**, which are separate scan resources. Their names cannot take the reserved `default` name. Existing records remain in SQL; no engine or connection is recreated merely because the global fields moved.

At `/admin/endpoints` **Add additional endpoint** asks for:

| Field | Meaning |
|---|---|
| **Name** | Unique descriptive additional-engine name, e.g. `av-secondary` or `av-office`; `default` is reserved |
| **Host or socket** | TCP hostname/IP reachable from UI container, or supported Unix socket *absolute path* |
| **Port** | TCP port (usually `3310`); `0` for supported Unix socket endpoints |
| **Platform** | `UNIX` or `WINDOWS` path convention, **not** a TLS selection |
| **Enabled** | Whether endpoint can be selected for scans |

Click **Create**; additional-engine rows expose **Update**, **Delete** and **Enabled**. The app stores endpoint records in SQL. Explicit `CLAMAV_HOST`/`CLAMAV_PORT` now control the default endpoint across restarts. Configuration Center can manage it when the deployment fields are absent; additional endpoints remain editable in Endpoints. Configuration inheritance (Section 19) can optionally synchronize `default`, but explicit host/port deployment overrides prevent connection replacement. A container's `localhost` means itself; use a Docker service name or remote reachable IP for ClamD in another container.

A Unix socket requires mounting the containing directory at the same path and granting read/write socket access to the Java process. Socket configuration discovery and actual Unix operations depend on the runtime/Linux host. Avoid public/native ClamD TCP access and firewall between services.

## 13. API Scan and API Reports — optional **external** REST scanner

These two pages become meaningful when a **separate compatible REST scanning service** exists and `CLAMAV_REST_URL` is configured. They are **not** alternate views of local `/api/v1` managed jobs. Their backend processes jobs, statistics and webhook delivery independently.

**To enable:** configure the upstream host and credentials in **Configuration Center → Connections → External REST scanner**, review/apply and restart when indicated. Authoritative deployment overrides remain an alternative (Section 20.5). Then open:

- **API Scan** `/api-scan`: **Files** multi-upload, **Webhook** (choose upstream default/available hook), **Queue API scan**; view **API service status**, **Most recent external API jobs**, Prev/Next pagination and individual live progress/results.
- **API Reports** `/api-reports`: **API activity**, **Jobs & history**; select **All jobs (live)** vs **Finished history**, **Status** (All/queued/running/completed/failed), **Mode** (All/Sync/Async), **Detection** (All/Detected/Clean), **From**, **To**, **Request ID** (correlation), **Apply filters**, **Previous/Next**, **Generate analytics**, **Export CSV**, **Export JSON**. Upstream webhook status/retry is displayed if supported by that external server.

Most integrations use `CLAMAV_REST_FORM_KEY=FILES`, API key header mode `x-api-key`, configurable endpoint paths and server-side requests. The REST URL is resolved **from within the Java container**, not from the user's browser. Credentials remain server-side. The upstream may implement a different contract than `/api/v1`; ensure compatibility. An unconfigured bridge remains unconfigured even when the UI navigation is visible. Do not expect upstream job history to appear in the built-in `/jobs` table or the reverse.

## 14. Watch Directories — setup, controls and operating limits

Use when incoming files already land **inside the Web UI's server-side filesystem**. First mount an approved path at the same absolute location in both UI and ClamD (Section 5), then set `app.allowedScanRoots`, and in **Configuration Center → Scanning** enable **`app.watch.enabled`**. Go to **Admin → Watch Directories** `/admin/watch`:

| Control | Action |
|---|---|
| **Watch new directory** path | Enter an approved absolute directory, e.g. `/scandir/inbox` |
| **Clamd endpoint** | Select the backend capable of scanning that path |
| **Add directory** | Save watched path and its endpoint in SQL |
| **Toggle** | Enable/disable an existing watched record without deleting it |
| **Delete** | Remove the watch registration; not a command to delete source files |

The implementation uses periodic file inspection (not OS inotify). A one-second scheduler tick honors `app.watch.pollSeconds` (30–3600 seconds). Each traversal cycle eventually covers the complete watched tree, with no total file-count or depth cap. Work is spread over one-second scheduler ticks, inspecting at most 256 filesystem entries per tick (approximately 750 ms cooperative budget) and resuming unfinished trees on the next tick. The configured interval applies after a complete cycle; overlapping polls are prevented. Directory symlinks are not followed; file symlinks must resolve inside allowed roots. Current allowed-root, endpoint and inherited `ExcludePath` policy still apply.

Persisted size/mtime fingerprints are fetched in indexed equality batches of at most 128 paths; the watcher never loads every historical marker for an entire tree. A `WATCH` job and its submitted fingerprint commit in the same per-file transaction; failed creation or marker writes leave the file eligible for retry without another file change. A queue failure after commit leaves a durable QUEUED job for the existing queue reconciler. WARN logs identify failing/skipped paths, and each completed directory traversal logs submission and failure counts. Hourly cleanup removes fingerprints for paths confirmed absent, using database batches without a fixed total limit. A fingerprint records submitted work; the Scan Jobs verdict is the scan result. See [watcher reliability and recovery](WATCHER_RELIABILITY.md), including how to request a full rescan of legacy cached files. Quarantine original files requires explicit write access and storage planning.

## 15. Authentication Management — provider tests, saves and recovery

Open **Configuration Center → Identity & API**. The former Authentication page redirects here and no longer has a separate writer. **Test connection** checks an unsaved draft; it never saves. **Review changes → Apply** saves configuration, followed by restart to activate provider changes. Explicit deployment values remain authoritative and locked. Keep an enabled local recovery administrator; local authentication is independent of external provider availability.

New central identity credentials use `conf/configuration-center.key` and encrypted central storage. Existing encrypted SQL provider rows are preserved and read with their matching `conf/auth-settings.key` (or configured legacy key). An untouched bind/client secret is retained when the destination and bind/client identity are unchanged. Changing LDAP URL, StartTLS, base DN, manager DN or referrals, or OIDC issuer or client ID, requires re-entering the credential before Test or Save, including for disabled providers and setup/recovery. See [provider secret protection](PROVIDER_SECRET_BINDING.md) for file-backed credentials and encryption compatibility. Back up both keys and the database; no credential migration or rotation is required merely to upgrade. All provider options use the same runtime validation.

### 15.1 LDAP / Active Directory — every UI field

| Configuration Center → LDAP field | Example / meaning |
|---|---|
| **Enable LDAP login** | Toggle to show/allow directory sign-in |
| **LDAP URL** | `ldaps://ldap.example.com:636`; or `ldap://...` with StartTLS enabled |
| **Stable LDAP directory ID** (Advanced) | Optional: custom ID only **before first setup** (e.g., `corporate-ldap`); blank pins the exact historical issuer once to keep principals stable after hostname/base DN changes. Existing installations must start the upgraded version with the *old* URL/base DN first. |
| **Base DN** | `dc=example,dc=com` |
| **Bind / manager DN** | `cn=svc-clamav,ou=services,dc=example,dc=com` |
| **User search base** | `ou=users` (relative to base) |
| **User search filter** | `(uid={0})` OpenLDAP, often `(sAMAccountName={0})` for AD |
| **Group search base** | `ou=groups` |
| **Group search filter** | Optional; e.g. `(member={0})`, with documented placeholders |
| **Group member attribute** | `member`, or directory-specific value such as `uniqueMember` |
| **Group name attribute** | `cn` |
| **Viewer groups** | Comma-separated allowed directory group names |
| **Operator groups** | Comma-separated names granting scan operations |
| **Admin groups** | Comma-separated **explicitly trusted** directory groups granting admin |
| **Maximum nested-group depth** | Bounded nested lookup, normally `3`, UI 1–8 |
| **Connect timeout (ms)** | Normally `5000`, UI 1000–30000 |
| **Read timeout (ms)** | Normally `5000`, UI 1000–30000 |
| **LDAP referrals** | Ignore / Follow / Throw; directory-specific |
| **Bind password** | Write-only; blank preserves saved value only when LDAP destination and bind identity are unchanged |
| **StartTLS** | Required when using plain `ldap://` URL without LDAPS |
| **Search nested groups** | Use if roles are inherited through nested memberships |
| **Pool LDAP connections** | Optional; restrict to appropriate LDAPS configuration |
| **Test connection** | Validate the current draft and LDAP transport/manager bind without saving; verify real user/group access separately |
| **Review changes → Apply** | Persist reviewed settings and restart to activate |
| **Bind password file** (Advanced) | Use an already mounted readable secret file instead of an inline bind credential |

**Identity preservation:** After upgrading, the database stores the effective stable directory ID in `ldap_directory_identity` (Flyway V8, available for H2/PostgreSQL/MySQL/MariaDB). Back it up along with `external_identities`. Changing connection URL or base DN no longer changes the issuer, provided the directory still returns the same absolute subject DN. Existing installations should leave `CLAMAV_IDENTITY_LDAP_DIRECTORY_ID` unset and let the first upgrade startup pin the historical issuer. Use the Configuration Center **Stable LDAP directory ID** field only on new installations before initial LDAP use. See [issue #44 upgrade procedures](ISSUE44_LDAP_STABLE_DIRECTORY_ID.md).

**LDAP security:** Java's truststore must trust the LDAPS/StartTLS certificate **and its hostname must match**. Trusting a CA does not fix a mismatched SAN. The application rejects insecure plain LDAP without TLS. Login is by a distinct **Sign in with LDAP** form; successful bind alone is not proof group mapping is correct. Test a member of each role and a member of no role before deploying broadly. Explicit role mapping and nested-group resolution are essential. Existing local accounts remain independent from directory principals.

#### LDAP Docker Compose bootstrap alternative

When you prefer environment configuration rather than the form, add **to your existing Web UI service**, merging rather than replacing other settings:

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_IDENTITY_LDAP_ENABLED: "true"
      CLAMAV_IDENTITY_LDAP_URL: "ldaps://ldap.example.com:636"
      CLAMAV_IDENTITY_LDAP_BASE_DN: "dc=example,dc=com"
      CLAMAV_IDENTITY_LDAP_MANAGER_DN: "cn=svc-clamav,ou=services,dc=example,dc=com"
      CLAMAV_IDENTITY_LDAP_MANAGER_PASSWORD_FILE: "/run/secrets/clamav_ldap_bind"
      CLAMAV_IDENTITY_LDAP_USER_SEARCH_BASE: "ou=users"
      CLAMAV_IDENTITY_LDAP_USER_SEARCH_FILTER: "(uid={0})"
      CLAMAV_IDENTITY_LDAP_GROUP_SEARCH_BASE: "ou=groups"
      CLAMAV_IDENTITY_LDAP_GROUP_MEMBER_ATTRIBUTE: "member"
      CLAMAV_IDENTITY_LDAP_GROUP_NAME_ATTRIBUTE: "cn"
      CLAMAV_IDENTITY_LDAP_GROUPS_VIEWER: "ClamAV Viewers"
      CLAMAV_IDENTITY_LDAP_GROUPS_OPERATOR: "ClamAV Operators"
      CLAMAV_IDENTITY_LDAP_GROUPS_ADMIN: "ClamAV Administrators"
      JAVA_TOOL_OPTIONS: >-
        -Djavax.net.ssl.trustStore=/app/trust/ldap-truststore.p12
        -Djavax.net.ssl.trustStorePassword=changeit
        -Djavax.net.ssl.trustStoreType=PKCS12
    secrets:
      - clamav_ldap_bind
    volumes:
      - ./trust/ldap-truststore.p12:/app/trust/ldap-truststore.p12:ro
secrets:
  clamav_ldap_bind:
    file: ./secrets/ldap-bind-password.txt
```

This illustrates **Compose secret mounting** for the application's explicit LDAP `*_PASSWORD_FILE` reader. Prepare `./secrets/ldap-bind-password.txt` privately and include it in backups but not Git. The `changeit` truststore example password is for a certificate truststore, not an LDAP credential; replace as required. If using Active Directory, adapt search filter, group membership and referrals. **Never set both an inline manager password and `MANAGER_PASSWORD_FILE`**. Compatibility environment names `SECURITY_LDAP_*` also exist, but prefer `CLAMAV_IDENTITY_LDAP_*` (higher bootstrap precedence). If your environment already sets `JAVA_TOOL_OPTIONS`, merge the existing flags instead of overwriting them.

### 15.2 OIDC / Authentik / Keycloak — every UI field

Register an **OIDC confidential authorization-code** application in your identity provider. Set the callback/redirect URI to the exact public HTTPS origin followed by `/login/oauth2/code/clamav` (for example `https://clamav.example.com/login/oauth2/code/clamav`). The issuer is the actual provider's **issuer URL**, not its administrative webpage. The user must reach the same HTTPS public origin during the redirect.

| Configuration Center → OIDC field | Purpose |
|---|---|
| **Enable OIDC login** | Display/enable the SSO option |
| **HTTPS issuer URL** | E.g. `https://auth.example.com/application/o/clamav/` (provider-specific) |
| **Client ID** | Confidential client identifier from IdP |
| **Client secret** | Write-only; blank retains encrypted prior value only when issuer and client ID are unchanged |
| **Requested scopes** | Comma-separated, normally `openid,profile,email,groups` |
| **Group claim path** | JWT/userinfo claim containing groups, normally `groups` |
| **Viewer groups** | Claim values mapped to VIEWER |
| **Operator groups** | Claim values mapped to OPERATOR |
| **Admin groups** | Claim values mapped to ADMIN; keep tightly controlled |
| **Login button label** | E.g. `Sign in with Authentik` |
| **Logout behavior** | Local application logout or IdP provider logout (if supported) |
| **Test connection** | Test issuer metadata/client setup draft, no save |
| **Review changes → Apply** | Save reviewed settings; restart to activate |

**OIDC Compose bootstrap** using standard Spring security registration support:

```yaml
services:
  clamav-web-client:
    environment:
      SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI: "https://auth.example.com/application/o/clamav/"
      SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_ID: "clamav-webui"
      SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_SECRET: "${OIDC_CLIENT_SECRET:?Set in private .env}"
      SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_SCOPE: "openid,profile,email,groups"
      SERVER_FORWARD_HEADERS_STRATEGY: native
      SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES: "${CLAMAV_TRUSTED_PROXY_CIDRS:?Set exact proxy IP/CIDR}"
```

Or use application namespace `CLAMAV_IDENTITY_OIDC_*` including `CLIENT_SECRET_FILE`, issuer, scopes, group roles, claim and logout controls. Do not configure two conflicting secret sources. The standard Spring registration name `oidc` is bridged internally to the actual callback registration name `clamav`. **Behind a reverse proxy**, explicitly select `native` and allowlist the actual proxy peer using `SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES`; the default `none` ignores forwarded headers. Ensure the trusted proxy **overwrites** any externally supplied Forwarded / X-Forwarded-* headers and direct backend access is restricted. Wrong forwarded scheme/host causes invalid callback redirects or HTTP/HTTPS loops. Claims must actually include the mapped group names—requesting the `groups` scope does not magically create a group claim in every IdP (especially Google). Test with a low-privilege account before mapping administrators.

### 15.3 Provider precedence, identity separation, recovery

- Deployment identity fields take precedence over Configuration Center, then legacy saved authentication settings. All central identity changes are staged for restart; legacy saved rows remain a compatibility source and no longer have a separate UI writer. **Test connection** never saves.
- Explicit `CLAMAV_IDENTITY_LDAP_*` bootstrap variables override `SECURITY_LDAP_*` compatibility aliases. The OIDC compatibility bridge supports standard Spring client settings.
- A successful LDAP bind/OIDC discovery is **not** an authorization-mapping validation; login and group claims must still be exercised end-to-end.
- The system keeps local accounts for break-glass access and stores external identities separately; it does not store LDAP/OIDC passwords as local password hashes.
- Local form and HTTP Basic share an account-wide counter across IPs: five failed passwords within 15 minutes cause a 15-minute lockout. Basic requests return `429 login_locked` with `Retry-After`, including with a correct password during lockout. Successful authentication before lockout resets the counter. LDAP has an independent account budget. [See details and regression tests](BASIC_AUTH_LOCKOUT.md).
- Login lockout and browser sessions are per application instance; there is no supported distributed identity/session cluster.

## 16. API Tokens, `/api/v1`, legacy API, scope and curl examples

Under **Admin → API Tokens** `/admin/api-tokens` use:

| Create API token field | Meaning |
|---|---|
| **Label** | Human-friendly purpose: `ci-runner`, `monitor`, `mcp-lab` |
| **Expires in hours** | TTL, UI range **1–8760** |
| **Scopes** | Choose minimum capabilities from the six v1 scopes below |
| **Allowed endpoint IDs** | Comma-separated numeric IDs, optional; empty means any endpoint allowed by policy |
| **Existing server directory roots** | Comma-separated existing absolute directories within global scan roots; aliases resolve to canonical roots; **required for `scan:path`** |
| **Create API token** | Issues one-time secret; copy securely, it will not be displayed again |
| **Issued credentials / Revoke** | Review metadata and explicitly invalidate a leaked/obsolete credential |

Only the token **hash** persists. Use the returned secret as `Authorization: Bearer TOKEN` over HTTPS. A scoped token cannot log into Admin pages or mint new tokens, even if it can scan or read jobs. Endpoint/path restrictions intersect with global policy.

With nonempty roots, `jobs:read` shows PATH/WATCH jobs whose recorded canonical targets are inside those roots, plus uploads submitted by that same token. Lists, details, progress and pagination totals all apply this rule. `audit:read` is limited to events linked to visible jobs; unlinked administrative or missing-job events are hidden. Without roots, path submissions remain denied, while history reads retain endpoint-wide visibility. Administrator/session access is unchanged. See [the full policy and upgrade behavior](TOKEN_PATH_SCOPES.md), including reissuing older credentials whose roots were stored as unresolved aliases. The token table displays effective stored roots.

| Scope | Grants |
|---|---|
| `health:read` | Web liveness, DB readiness, ClamD health and safe daemon metric snapshot |
| `endpoints:read` | Endpoint list and versioned OpenAPI file |
| `scan:upload` | File upload scans |
| `scan:path` | Approved server path scans (with token path-root restriction) |
| `jobs:read` | List, inspect, poll jobs |
| `audit:read` | Authorized audit records |

**Versioned REST endpoints**:

| Verb and path | Function |
|---|---|
| `GET /api/v1/auth` | Authentication identity/capability helper |
| `GET /api/v1/csrf` | Session/Basic CSRF helper |
| `GET /api/v1/health/live` | App process liveness |
| `GET /api/v1/health/ready` | Database readiness (returns 503 when down) |
| `GET /api/v1/health/clamd?endpointId=N` | Daemon connectivity/signature freshness (503 for down/stale) |
| `GET /api/v1/metrics/clamd?endpointId=N` | Safe, parsed daemon STATS; no filenames/raw queue strings |
| `GET /api/v1/endpoints` | Available daemon endpoints |
| `GET /api/v1/jobs?page=0&size=25` | Paged job list; optional `endpointId`, `status`, `verdict` |
| `GET /api/v1/jobs/{id}` | Persisted job details |
| `GET /api/v1/jobs/{id}/progress` | Current status/completion and verdict |
| `POST /api/v1/scans/uploads` | Multipart `files`, optional `endpointId`; returns 202 with job IDs |
| `POST /api/v1/scans/paths` | JSON `{"path":"/scandir/file.txt","endpointId":1}`; returns accepted job ID |
| `GET /api/v1/audit` | Authorized audit events |
| `GET /api/v1/openapi.yaml` | Download versioned OpenAPI contract (`endpoints:read`) |
| `/api/v1/tokens` admin endpoints | Token issue/list/revoke require ADMIN/HTTPS/CSRF as applicable, not ordinary scoped token admin |

**Example with an issued token:**

```bash
export WEBUI="https://clamav.example.com"
# Prefer a private secret manager; this shell variable is illustrative.
export CLAMAV_API_TOKEN="REPLACE_WITH_TOKEN"
curl --fail-with-body -H "Authorization: Bearer $CLAMAV_API_TOKEN" "$WEBUI/api/v1/health/ready"
curl --fail-with-body -H "Authorization: Bearer $CLAMAV_API_TOKEN" "$WEBUI/api/v1/endpoints"
curl --fail-with-body -H "Authorization: Bearer $CLAMAV_API_TOKEN" \
  -F 'files=@./sample.txt' "$WEBUI/api/v1/scans/uploads"
curl --fail-with-body -H "Authorization: Bearer $CLAMAV_API_TOKEN" \
  -H 'Content-Type: application/json' -d '{"path":"/scandir/sample.txt","endpointId":1}' \
  "$WEBUI/api/v1/scans/paths"
curl --fail-with-body -H "Authorization: Bearer $CLAMAV_API_TOKEN" "$WEBUI/api/v1/jobs?page=0&size=25"
```

Tokens are **not** a CSRF bypass for browser sessions. Legacy routes under `/api` remain for compatibility: `GET /api/health`, `/api/endpoints`, `/api/clamdtop`, `/api/jobs`, `/api/jobs/{id}`, and legacy `POST /api/scan/upload` / `/api/scan/path`. Legacy Basic credentials need appropriate TLS and CSRF handling; the supported `clamctl` manages this flow when used without a token. Prefer `/api/v1` and scoped tokens for new automations. **The legacy routes are deprecated with
planned retirement on 2027-12-31 (no earlier than a major release).** New integrations should
migrate now; unknown legacy endpoint IDs return JSON 404, disabled engines return JSON 400,
and validation failures return generic error JSON. Legacy successful response shapes remain
unchanged. See [Issue 43 API migration](ISSUE43_LEGACY_API_PARITY.md).
OpenAPI source is `src/main/resources/openapi/clamav-v1.yaml`.

### 16.1 API behavior and safety

`api.v1.scan-rate-limit-per-minute` defaults **30 per authenticated subject per 60-second window, per instance**; `api.v1.max-page-size` defaults **100**. Database health is independent of ClamD health; `health/live` is not proof the daemon works. ClamD health reports signature freshness based on configured database timezone/age threshold; invalid timestamps are UNKNOWN, not fabricated fresh. Expired/revoked tokens cease to authenticate. Login and scan limiter stores are bounded and expire idle state. Scan buckets use token/account identity after authentication and IP only for anonymous requests; local browser and Basic scans share one account budget. At capacity, live budgets remain and new keys are rejected until space is released. See [bounded throttling](BOUNDED_LIMITERS.md) for settings, overload behavior and tests. API return values and error codes should be checked explicitly rather than assuming HTTP 200 on queued scan submission.

## 17. Audit Log and accountability

At `/admin/audit` review time-stamped scan, endpoint, token, user, authentication, settings, watch and administrative actions. The audit data is in **SQL**, separate from Prometheus counters. Audit text omits stored secret values, but can include operational identifiers/paths; restrict database and log access. There is no supported standalone archive/retention scheduler or full SIEM-export interface. Plan SQL retention and off-host backups according to your environment. The versioned `/api/v1/audit` needs `audit:read` or appropriate browser role.

## 18. Monitoring & clients — Prometheus, Grafana, alerting, downloads

Open **Admin → Monitoring & clients** `/admin/integrations`:

| UI control | Purpose |
|---|---|
| **Enable Prometheus scraping** (Configuration Center → Monitoring) | Live gate independent from browser/API auth |
| **Scrape token** (Configuration Center) | Write-only replacement; blank retains the existing token |
| **Generate scrape token** (Configuration Center) | Generate a local draft token; copy it, then review/apply to activate |
| **Review changes → Apply** (Configuration Center) | Apply enabled/token values live after required verification |
| **Stage application defaults** (Configuration Center) | Stage built-in defaults and credential clearing for review; retain deployment locks |
| **Grafana dashboard** download | Retrieve packaged `grafana-clamav-webui.json` |
| **Alert rules** download | Retrieve packaged `clamav-alerts.yml` |
| **Home-lab testing guide** download | Retrieve packaged lab markdown |
| **Command line · clamctl** and **AI assistants · MCP** | Instructions/examples for independent client binaries |

You may bootstrap with `CLAMAV_METRICS_SCRAPE_TOKEN` of at least **24 characters**, or generate in UI (replacement UI tokens accept 32–4096 printable non-space characters). `GET /actuator/prometheus` requires its **separate Bearer scrape token**, not a login cookie or API token. A missing/invalid/disabled token returns **403**. The management listener shares `8080` by default; optionally isolate it on internal `9091`:

```yaml
services:
  clamav-web-client:
    environment:
      MANAGEMENT_SERVER_PORT: "9091"
      MANAGEMENT_SERVER_ADDRESS: "0.0.0.0"
      # Optional bootstrap; the UI can generate a token and manage it instead.
      CLAMAV_METRICS_SCRAPE_TOKEN: "${CLAMAV_METRICS_SCRAPE_TOKEN:-}"
    # For a *host-local* Prometheus only:
    ports:
      - "127.0.0.1:9091:9091"
```

For **Prometheus in another container**, do **not publish** `9091` publicly. Put both on a restricted Docker network, point scrape target to `clamav-web-client:9091`, and store the Bearer credential in a private file. **Important:** if the UI already has its own port mapping, merge this snippet with the existing ports; do not accidentally remove the Web UI port or bind the management listener to a public interface. `MANAGEMENT_SERVER_PORT` changes need recreation; enable/disable/rotation in the UI are live.

**Prometheus example** (an external Prometheus instance):

```yaml
scrape_configs:
  - job_name: clamav-webui
    scheme: http
    metrics_path: /actuator/prometheus
    static_configs:
      - targets: ['clamav-web-client:9091']
    authorization:
      type: Bearer
      credentials_file: /etc/prometheus/secrets/clamav_metrics_token
```

The target must be network-reachable from the Prometheus container, and the credentials file must contain the exact UI-generated token. If scraping over an untrusted network, use a TLS proxy and restrict it by address/identity. To verify from inside a trusted network:

```bash
curl -i http://127.0.0.1:9091/actuator/prometheus
# Expected without a token: 403
curl -i -H "Authorization: Bearer YOUR_PRIVATE_SCRAPE_TOKEN" \
  http://127.0.0.1:9091/actuator/prometheus
# Expected with valid token: 200 Prometheus exposition
```

**Key metrics:**

| Metric | Meaning / interpretation |
|---|---|
| `clamav_scans_total{type,verdict}` | Managed completed scans by upload/path/watch and ok/virus_found/error; resets on app restart |
| `clamav_scan_duration_seconds` | Execution histogram **excluding queue waiting** |
| `clamav_viruses_detected_total{signature}` | Unique file/signature detections, not simply count of positive jobs |
| `clamav_scan_database_available` | Whether SQL database is accessible (0 on outage) |
| `clamav_queue_items` | Current daemon queue depth, not queue capacity |
| `clamav_threads_live`, `_idle`, `_busy`, `_max` | Daemon worker utilization |
| `clamav_pools_used_bytes`, `_total_bytes` | Daemon pool memory |
| `clamav_database_version`, `clamav_database_timestamp` | Signature database version/epoch timestamp |

Daemon metrics poll up to **12 enabled endpoints** by stable-capacity but position-dependent `slot` labels; map slot to backend via **Administration → Configuration**. Unavailable readings may be unknown/NaN rather than zero. Prometheus counters do **not replay SQL history** after restart. Import `dashboards/grafana-clamav-webui.json` into Grafana after connecting a Prometheus datasource (the dashboard is roughly 18 panels). Add `dashboards/clamav-alerts.yml` to Prometheus rule files and configure Alertmanager separately; the UI does not deploy Prometheus, Grafana or Alertmanager. Example alerts include daemon/signature freshness, backlog, saturation, memory and positive scan activity; tune thresholds. Separate lab files are under `examples/home-lab/`.

## 19. Configuration — mounted clamd.conf / freshclam.conf inspection & inheritance

At **Admin → Configuration** `/admin/configuration` you can inspect read-only daemon files and live daemon samples. This is most useful when the UI has access to the real configuration directory; for a remote daemon with no shared config, leave paths blank and manage endpoints directly.

**Docker setup:**

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_CONFIG_PATH: /app/config-observer/clamd.conf
      FRESHCLAM_CONFIG_PATH: /app/config-observer/freshclam.conf
      CLAMAV_CONFIG_DISCOVERY_ENABLED: "false"  # inspection only, safest initial choice
      CLAMAV_CONFIG_POLL_MS: "30000"
    volumes:
      - ./clamd-config:/app/config-observer:ro
```

Mount the *directory*, not just a single file, so bounded relative `Include` files can be read. Omit `FRESHCLAM_CONFIG_PATH` if absent. The UI does **not** edit files or reload ClamD/FreshClam; it reports the disk configuration and the sampled running state as **different sources**.

**Configuration Center → Monitoring → Mounted daemon configuration controls; read-only diagnostics remain on Daemon status & files:**

| Field/control | Purpose |
|---|---|
| **Observe mounted configuration files** | Enable or pause observation |
| **Inherit daemon connection, scan limits and exclusions** | Synchronize eligible `default` endpoint and inherited policy when valid files mounted |
| **Observation interval (ms)** | Central catalogue range is displayed beside the field; mode and polling apply live |
| **clamd.conf path** | Select an already mounted readable file in Configuration Center; restart required |
| **freshclam.conf path** | Optional already mounted readable file; restart required |
| **Review changes → Apply** | Persist controls and refresh the active observation snapshot, without editing file content |
| **Stage application defaults** | Stage defaults for review; deployment values retain precedence |
| **Connections used for scans / Application connection defaults** | Effective connection and precedence |
| **Effective daemon scan policy** | Effective `StreamMaxLength`, `MaxScanSize`, `MaxFileSize`, exclusions |
| **Live ClamD telemetry · Cached snapshot** | VERSION/STATS sample with age and last status |
| **clamd.conf · Desired configuration** | Parsed disk directives/errors and redactions |
| **freshclam.conf · Desired configuration** | Parsed optional definitions |
| **Discovery and precedence** | Explanation of who owns default endpoint and scan restrictions |

**Key precedence:** `CLAMAV_CONFIG_PATH` must exist and be valid to activate observation. `CLAMAV_CONFIG_DISCOVERY_ENABLED=false` leaves this in **inspection-only** mode and is read-only while the deployment override exists. Enabling inheritance updates only the endpoint named `default`, preserving the endpoint record ID and enabled state; other endpoint records remain untouched. If `CLAMAV_HOST` or `CLAMAV_PORT` is explicitly set, file-driven **connection** replacement is blocked, although inherited restrictive daemon policy may still apply. When a `LocalSocket` directive is discovered it takes precedence over TCP settings, but a socket must truly exist at the accessible path inside the Java container. Explicit Docker endpoints are generally simpler when ClamD is remote.

**Scope of inheritance:** size constraints `StreamMaxLength`, `MaxScanSize`, `MaxFileSize` and `ExcludePath` can further **restrict** scan/watch/upload targets; they cannot expand allowed scan roots or relax application limits. Changed disk files do not imply the ClamD process has actually reloaded them. Parser errors retain last valid observation in memory and surface a warning; invalid first configuration can block managed scans through `default` until valid. The observer refuses unbounded include traversal outside the mounted configuration directory, and sensitive directives are redacted. The live snapshot may be temporarily older than on-disk settings; use timestamps when investigating apparent mismatches.

## 20. Exhaustive deployment & configuration variable reference

The reference below distinguishes Docker environment variables from property keys, JVM settings and client-specific options. Configuration Center now exposes the supported application catalogue with additional documented aliases; see [all central fields](CONFIGURATION_REFERENCE.md). Deployment values remain authoritative and read-only in the GUI.

### 20.1 Core server, upload and storage

| Variable | Default / recommended usage |
|---|---|
| `CLAMAV_HOST` | `localhost` fallback; authoritative default endpoint host when explicitly deployed |
| `CLAMAV_PORT` | `3310`; authoritative default endpoint TCP port when explicitly deployed |
| `CLAMAV_UPLOAD_PATH_SCAN_ENABLED` | `true` default; set `false` for INSTREAM, `true` only when ClamD sees saved uploads by same absolute path |
| `CLAMAV_UPLOAD_PATH_SCAN_FALLBACK_TO_INSTREAM` | `false`; optional fallback for upload path mode |
| `CLAMAV_BOOTSTRAP_ADMIN_PASSWORD` | Unset generates password file; first-run-only, minimum 12 chars |
| `TZ` | Container timezone; examples `Europe/Bucharest`; independently check daemon signature timestamp timezone |
| `SERVER_PORT` | `8080` application listener; host `ports:` mapping controls external port |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `none` by default; `native` requires an explicit actual-proxy allowlist; legacy `framework` trusts every sender and needs migration |
| `SPRING_SERVLET_MULTIPART_LOCATION` | Optional temporary directory; Docker image defaults to `/app/data/tmp/multipart` through a non-locking fallback. Configure from Configuration Center (restart required), or set Compose environment to lock it. |
| `SPRING_SERVLET_MULTIPART_MAX_FILE_SIZE` | `2047MB` default (1 MB multipart headroom) |
| `SPRING_SERVLET_MULTIPART_MAX_REQUEST_SIZE` | `2048MB` default |
| `SERVER_TOMCAT_MAX_SWALLOW_SIZE` | `2048MB` default |
| `JAVA_TOOL_OPTIONS` | JVM flags such as Java CA truststore or advanced `-D...` properties; preserve other flags |

Configuration Center saves application settings into `conf/configuration-center.properties`; credential-bearing fields are encrypted using its matching key. Existing settings in `conf/clamav-web-client.properties` remain fallbacks until explicitly changed. Startup webhook policy can be configured centrally or with `CLAMAV_WEBHOOK_*`; see [Webhook resilience](WEBHOOK_RESILIENCE.md). If you set `/scandir` but the Web UI container has no matching mount, scanning will fail. Docker service `image:`, `pull_policy:`, `ports:`, `volumes:`, `depends_on:` are Compose instructions, **not Java environment settings**.

### 20.2 SQL and Flyway

| Variable | Default / guidance |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:h2:file:./data/clamav-web-client;MODE=PostgreSQL;DB_CLOSE_DELAY=0` if omitted |
| `SPRING_DATASOURCE_USERNAME` | `sa` for H2; SQL username for external databases |
| `SPRING_DATASOURCE_PASSWORD` | Empty for H2; use secure external SQL password |
| `SPRING_DATASOURCE_DRIVER_CLASS_NAME` | Driver auto-inferred; optional if correct for URL |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | `validate`; do not use `update`/`create` as a migration workaround |
| `SPRING_FLYWAY_ENABLED` | `true` |
| `SPRING_FLYWAY_LOCATIONS` | `classpath:db/migration/{vendor}` (H2, PostgreSQL, MariaDB, MySQL) |
| `SPRING_FLYWAY_BASELINE_ON_MIGRATE` | `false`; manually controlled one-time legacy-clone process only |
| `SPRING_FLYWAY_BASELINE_VERSION` | `1` |
| `SPRING_FLYWAY_VALIDATE_ON_MIGRATE` | `true`; keep validation on |
| `APP_DB_POSTGRES_LOB_AUTO_MIGRATE` | `false`; historical OID conversion is high risk, opt-in only after DBA review |
| `SPRING_JPA_PROPERTIES_HIBERNATE_JDBC_LOB_NON_CONTEXTUAL_CREATION` | Already `true` from packaged application settings; ordinarily **do not need** to duplicate in Compose |
| `SPRING_H2_CONSOLE_ENABLED` | `false`; keep off in production |

**No built-in `SPRING_DATASOURCE_PASSWORD_FILE` resolver** is implemented by the app. Do not assume a fictional Docker secrets path works automatically for JDBC. Use supported Spring config-tree injection or securely supply an environment value. Avoid publishing DB credentials in Compose examples or stdout. DB schema versioning uses Flyway; an existing SQL database requires separate baseline planning (Section 21).

### 20.3 LDAP, OIDC and encryption

Bootstrap LDAP variables (all prefixed as shown):

`CLAMAV_IDENTITY_LDAP_ENABLED`, `CLAMAV_IDENTITY_LDAP_URL`, `CLAMAV_IDENTITY_LDAP_BASE_DN`, `CLAMAV_IDENTITY_LDAP_USER_SEARCH_BASE`, `CLAMAV_IDENTITY_LDAP_USER_SEARCH_FILTER`, `CLAMAV_IDENTITY_LDAP_GROUP_SEARCH_BASE`, `CLAMAV_IDENTITY_LDAP_GROUP_SEARCH_FILTER`, `CLAMAV_IDENTITY_LDAP_MANAGER_DN`, `CLAMAV_IDENTITY_LDAP_MANAGER_PASSWORD`, `CLAMAV_IDENTITY_LDAP_MANAGER_PASSWORD_FILE`, `CLAMAV_IDENTITY_LDAP_GROUP_MEMBER_ATTRIBUTE`, `CLAMAV_IDENTITY_LDAP_GROUP_NAME_ATTRIBUTE`, `CLAMAV_IDENTITY_LDAP_GROUPS_VIEWER`, `CLAMAV_IDENTITY_LDAP_GROUPS_OPERATOR`, `CLAMAV_IDENTITY_LDAP_GROUPS_ADMIN`, `CLAMAV_IDENTITY_LDAP_NESTED_GROUPS`, `CLAMAV_IDENTITY_LDAP_MAX_NESTED_DEPTH`, `CLAMAV_IDENTITY_LDAP_START_TLS`, `CLAMAV_IDENTITY_LDAP_POOLED`, `CLAMAV_IDENTITY_LDAP_REFERRALS`, `CLAMAV_IDENTITY_LDAP_CONNECT_TIMEOUT_MILLIS`, `CLAMAV_IDENTITY_LDAP_READ_TIMEOUT_MILLIS`.

LDAP defaults: disabled, `(uid={0})` user filter, `member` member attribute, `cn` group name, nested groups off, max depth 3, StartTLS off, pooled off, referrals ignored, timeout 5000ms. The `SECURITY_LDAP_ENABLED`, `SECURITY_LDAP_URL`, `SECURITY_LDAP_BASE_DN`, `SECURITY_LDAP_BIND_DN`, `SECURITY_LDAP_BIND_PASSWORD`, `SECURITY_LDAP_USER_SEARCH_BASE`, `SECURITY_LDAP_USER_SEARCH_FILTER`, `SECURITY_LDAP_GROUP_SEARCH_BASE`, `SECURITY_LDAP_GROUP_SEARCH_FILTER` compatibility names are aliases at bootstrap with lower precedence.

OIDC variables: `CLAMAV_IDENTITY_OIDC_ENABLED`, `CLAMAV_IDENTITY_OIDC_ISSUER`, `CLAMAV_IDENTITY_OIDC_CLIENT_ID`, `CLAMAV_IDENTITY_OIDC_CLIENT_SECRET`, `CLAMAV_IDENTITY_OIDC_CLIENT_SECRET_FILE`, `CLAMAV_IDENTITY_OIDC_SCOPES`, `CLAMAV_IDENTITY_OIDC_GROUPS_CLAIM`, `CLAMAV_IDENTITY_OIDC_GROUPS_VIEWER`, `CLAMAV_IDENTITY_OIDC_GROUPS_OPERATOR`, `CLAMAV_IDENTITY_OIDC_GROUPS_ADMIN`, `CLAMAV_IDENTITY_OIDC_BUTTON_LABEL`, `CLAMAV_IDENTITY_OIDC_LOGOUT_MODE`. Standard Spring aliases: `SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI`, `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_ID`, `_CLIENT_SECRET`, `_SCOPE` with their complete full prefix. The callback remains `/login/oauth2/code/clamav`.

Secret encryption bootstrap: `CLAMAV_AUTH_SETTINGS_KEY_FILE` (persistent raw key path) **or** `CLAMAV_AUTH_SETTINGS_KEY` (base64 of exactly 32 bytes). The app otherwise keeps `conf/auth-settings.key`. Deployment fields now override saved provider settings. Configuration Center credentials use the separate persistent `configuration-center.key`; retain both keys and their matching stored configuration. See [precedence and backups](CONFIGURATION_CENTER.md).

### 20.4 Metrics, Actuator, API behavior, daemon observer

| Environment/Spring property | Default / effect |
|---|---|
| `CLAMAV_METRICS_SCRAPE_TOKEN` | Empty; bootstrap token >=24 characters for scraping |
| `MANAGEMENT_SERVER_PORT` | Unset, shares UI listener 8080; set 9091 for isolated management context |
| `MANAGEMENT_SERVER_ADDRESS` | Bind address for management listener (e.g. `0.0.0.0` inside container with network isolation) |
| `MANAGEMENT_ENDPOINTS_WEB_EXPOSURE_INCLUDE` | `health,info,metrics,prometheus`; auth gates still apply |
| `clamav.metrics.enabled` | Derived from token unless explicitly set or overridden by UI |
| `clamav.metrics.clamd-poll-ms` | `30000` ms |
| `clamav.metrics.clamd-max-endpoints` | `12` (clamped to 1–12) |
| `clamav.metrics.clamd-initial-delay-ms` | `5000` ms |
| `api.v1.scan-rate-limit-per-minute` | `30` per subject per 60-second window, per instance |
| `api.v1.scan-rate-limit-max-entries` | `10000`; new subjects throttled at capacity |
| `clamav.security.login.max-entries` | `10000`; new accounts throttled at capacity |
| `api.v1.max-page-size` | `100` |
| `api.v1.clamd.database-timezone` | `UTC` by default; change if daemon VERSION timestamp is from another timezone |
| `api.v1.clamd.max-database-age-hours` | `168` |
| `CLAMAV_CONFIG_PATH` | Empty; explicit `clamd.conf` path, with read-only mount |
| `FRESHCLAM_CONFIG_PATH` | Empty; optional `freshclam.conf` path |
| `CLAMAV_CONFIG_DISCOVERY_ENABLED` | `true` with a configured ClamD path; UI can switch to inspection-only |
| `CLAMAV_CONFIG_POLL_MS` | `30000` ms |
| `clamav.config.initial-delay-ms` | `1000` ms |
| `clamav.integrations.settings-file` | `conf/integrations.properties` |

For keys shown as **lowercase dotted Spring properties**, use exact JVM system properties when environment binding is ambiguous:

```yaml
services:
  clamav-web-client:
    environment:
      JAVA_TOOL_OPTIONS: >-
        -Dapi.v1.clamd.database-timezone=Europe/Bucharest
        -Dapi.v1.scan-rate-limit-per-minute=30
        -Dclamav.metrics.clamd-poll-ms=30000
```

Do not blindly replace `JAVA_TOOL_OPTIONS` if it already contains LDAP CA truststore settings. Use one merged string. `TZ=Europe/Bucharest` controls the container process timezone; `api.v1.clamd.database-timezone` separately controls parsing a ClamD VERSION timestamp which may be UTC on another machine.

### 20.5 External REST scanner adapter — full set

| Environment variable | Default | Purpose |
|---|---|---|
| `CLAMAV_REST_URL` | Empty | Origin of **external compatible** REST scanner, e.g. `http://rest-scanner.example.internal:3000` |
| `CLAMAV_REST_API_KEY` | Empty | Upstream secret (when used) |
| `CLAMAV_REST_AUTH_MODE` | `x-api-key` | Upstream auth mode |
| `CLAMAV_REST_FORM_KEY` | `FILES` | Multipart field for REST uploads |
| `CLAMAV_REST_TIMEOUT_SECONDS` | `10` | Regular upstream request timeout |
| `CLAMAV_REST_UPLOAD_TIMEOUT_SECONDS` | `3600` | Long-running upload timeout |
| `CLAMAV_REST_REPORT_MAX_JOBS` | `5000` | Upper bound when aggregating reports |
| `CLAMAV_REST_STATS_PATH` | `/api/v1/stats` | Upstream stats endpoint |
| `CLAMAV_REST_JOBS_PATH` | `/api/v1/jobs` | Upstream live job endpoint |
| `CLAMAV_REST_HISTORY_PATH` | `/api/v1/history` | Upstream history |
| `CLAMAV_REST_SCAN_HISTORY_PATH` | `/api/v1/scan-history` | Upstream scan history |
| `CLAMAV_REST_WEBHOOKS_PATH` | `/api/v1/webhooks` | Available upstream webhook definitions |
| `CLAMAV_REST_SCAN_PATH` | `/api/v1/asyncscan` | Upstream scan submission path |
| `CLAMAV_REST_WEBHOOK_FIELD` | `webhookId` | Field name for upstream webhook choice |

The URL must not contain userinfo, query or fragment; paths are validated and redirects are not blindly followed. Startup changes require app recreation. This adapter does **not** control native ClamD scan mode, local quarantine or local API credentials. If the upstream has no suitable endpoint, the corresponding UI action will not work; inspect its own API spec.

### 20.6 `clamctl` and MCP client-side environment (not Java Compose)

| Name | Role |
|---|---|
| `CLAMAV_SERVER` | HTTPS server base URL for `clamctl` |
| `CLAMAV_API_TOKEN` | Preferred Bearer token |
| `CLAMAV_API_KEY` | Alias after API_TOKEN |
| `CLAMAV_USERNAME` / `CLAMAV_PASSWORD` | Basic credentials fallback, subject to CSRF for writes |
| `CLAMAV_CONFIG` | Client's private JSON config path |
| `CLAMAV_CA_FILE` | Client CA bundle for internal TLS certificate |
| `CLAMAV_MCP_HTTP_TOKEN` | Separate HTTP MCP bridge token |

The Java Web UI does **not** read these CLI environment variables as an embedded MCP server. They belong to the process that launches `clamctl`.

## 21. SQL migrations, upgrading, data integrity and PostgreSQL legacy OID

**New empty DB:** Flyway applies vendor-specific V1, Java V2 reconciliation, V3 external identity and V4 authentication settings migrations; Hibernate uses **`ddl-auto=validate`**. **Populated old DB:** inventory and clone first; the migration cannot safely guess an arbitrary pre-Flyway schema.

Recommended upgrade checklist:

1. Record running image tag and **digest**, current Compose and application version, JDBC URL/DB engine, mount paths and known healthy login.
2. Stop writers for consistent H2 backup; copy entire `./data` and `./conf` including `auth-settings.key` and any `integrations.properties`. For PostgreSQL take a consistent **`pg_dump -Fc`** of app DB in addition to mounts. Protect backups from exposure.
3. Restore a staging clone and test the exact new image/migration there. Inventory `app_users`, `app_user_roles`, `clamd_endpoints`, `scan_jobs`, `audit_events`, `watched_directories`, `processed_files`, and later `api_credentials`, `external_identities`, authentication settings.
4. Check for `flyway_schema_history` before any baseline. If **legacy populated** schema has no Flyway history and you have verified it matches V1, follow the guarded [Phase 2 database migration guide](PHASE2_DATABASE_PORTABILITY.md). Only on a **restored clone** consider one-time `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true`, then return it to `false`. Do not apply indiscriminately to unrecognized schemas.
5. For legacy PostgreSQL `scan_jobs.found_viruses_json` and `scan_jobs.error_message` columns, check whether they are `oid` Large Objects rather than `text`:

```sql
SELECT column_name, data_type
FROM information_schema.columns
WHERE table_schema = current_schema()
  AND table_name = 'scan_jobs'
  AND column_name IN ('found_viruses_json','error_message');
```

6. Historical OID columns require a separate verified conversion with DBA planning and backups. The application intentionally does **not** silently rewrite them. Avoid enabling `APP_DB_POSTGRES_LOB_AUTO_MIGRATE=true` in production without first studying exactly what the opt-in migration does and its locking/rollback consequences. `SPRING_JPA_PROPERTIES_HIBERNATE_JDBC_LOB_NON_CONTEXTUAL_CREATION=true` alone does not convert historical OID data.
7. Update image **without changing SQL/conf/data mounts**. Validate `docker compose config --quiet`, pull or select tested local image, then recreate **only** the Web UI:

```bash
docker compose pull clamav-web-client            # when using the registry image
docker compose up -d --no-deps --no-build clamav-web-client
docker compose logs --tail=200 clamav-web-client
```

8. Verify startup, absence of Flyway mismatch errors, SQL job/user counts, local admin recovery, any LDAP/OIDC provider, endpoint reachability, scan results and audit, persistence after restart, metrics and REST bridge if enabled. Hard-refresh browser assets if necessary.
9. Roll back **application image and matching SQL/data/conf snapshot together** if migration made irreversible changes. Restoring only an older image may be incompatible with a newer schema. Never delete `flyway_schema_history` or call `flyway repair` as a generic fix.

**Database limitations:** a standalone H2 database cannot be shared among running replicas. Even with PostgreSQL, queue ownership, watches, uploads and per-instance rate limits are not coordinated as a supported multi-replica HA product. Do **not** scale the Web UI service beyond one active instance against the same DB. A SQL outage may need an application restart/reconciliation to recover interrupted jobs; inspect jobs before resubmitting.

## 22. Reverse proxy, certificates, secrets and network security

### 22.1 Safe HTTPS recognition behind a proxy

The packaged default is `server.forward-headers-strategy=none` (issue #13).
Direct clients cannot forge their socket IP or HTTPS status with forwarded
headers. For TLS termination select `native` and set
`SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES` to the actual proxy address/CIDR seen
by the application. Both internal and additional trusted peers default to
`(?!)`, which trusts nobody. Native mode alone therefore ignores all peers.

The proxy must overwrite incoming forwarded headers and be the only permitted
backend entry point. Use `X-Forwarded-Proto` and `X-Forwarded-For`; RFC `Forwarded`
alone is not interpreted in native mode. Replace old explicit `framework`
overrides in Compose, external Spring configuration or saved GUI settings.
Use the external HTTPS URL in `clamctl`, MCP and API clients. See
[the complete proxy settings, migration and examples](REVERSE_PROXY_TLS.md).

A `403 tls_required` behind a TLS proxy means native forwarding is not enabled,
the actual socket peer is not allowlisted, or the proxy is not sending an HTTPS
scheme. Token validity, scopes and revocation remain enforced.

### 22.2 Nginx and network configuration

Run the Web UI behind HTTPS on a trusted hostname; don't publish username/password or machine Bearer tokens over plain HTTP. A minimal Nginx configuration (adjust certificate paths, DNS, host proxy reachability and body limit) is:

```nginx
map $http_upgrade $clamav_ws_connection {
    default upgrade;
    ''      close;
}
server {
    listen 443 ssl;
    server_name clamav.example.com;
    ssl_certificate /etc/nginx/certs/clamav.crt;
    ssl_certificate_key /etc/nginx/certs/clamav.key;
    client_max_body_size 2048m;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header Forwarded "";
        proxy_set_header X-Forwarded-Proto https;
        proxy_set_header X-Forwarded-Host $host;
        proxy_set_header X-Forwarded-Port 443;
        proxy_set_header X-Forwarded-For $remote_addr;
        proxy_set_header X-Forwarded-Prefix "";
        proxy_set_header X-Forwarded-Ssl "";
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection $clamav_ws_connection;
        proxy_read_timeout 3600s;
    }
}
```

`proxy_pass` addresses **the Docker host reachable from Nginx**, not blindly `localhost` when proxy and UI run on different machines. Native proxy mode requires an explicit proxy allowlist, an exclusive proxy path and replacement of untrusted forwarded headers. This Nginx example assumes it is the TLS edge; configure an explicit trust chain for multiple proxies. The proxy must support `/ws/clamdtop` upgrades. Set upload limit appropriately for real capacity, not just the application's 2 GiB default.

**Network hardening:** restrict `clamd:3310` to trusted internal clients only; restrict SQL 5432/3306 and management 9091 similarly. When using remote ClamD, verify firewall/ACL, correct host and storage policy. Make `./conf`, `.env`, LDAP bind secret files, OIDC client secrets and token files owner-readable only. Back up `conf/auth-settings.key` safely. Trust private CAs in the **Java JVM** when it connects to LDAPS/OIDC/HTTPS REST, and separately trust the Web UI certificate CA in `clamctl`/MCP clients. A trusted CA alone is not sufficient: hostname/SAN verification must also succeed. Avoid global `verify=false` or insecure HTTP redirects.

**Security revision:** the uploaded source changed Java dependencies to address findings observed in an earlier container scan. It has a documented local Maven/HTTP smoke check, but not a universal production sign-off or proof that the published `v2` tag already contains it. Scan your **actual** running image, including OS/JRE layers, and pin deployment by verified digest where appropriate.

## 23. `clamctl` CLI — installation, commands and exit codes

Download the executable for your platform from [v2.1.1](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.1) and [verify the signed CLI checksums](ISSUE54_CLI_QUALITY_SIGNED_RELEASE.md) before installation. Linux, macOS and Windows builds are available for AMD64 and ARM64.

The full-source ZIP includes the Go source. To build your own executable for macOS on Apple Silicon, start in the extracted project root with [Go installed](../cli/README.md).

```bash
(cd cli && go run ./tools/build.go -targets darwin/arm64)
(cd cli/dist && shasum -a 256 -c SHA256SUMS)
./cli/dist/darwin_arm64/clamctl --version
sudo install -m 0755 cli/dist/darwin_arm64/clamctl /usr/local/bin/clamctl
```

**Configure the HTTPS server, CA and credentials** (one-time):

```bash
clamctl config set-server https://clamav.example.com --ca-file /secure/web-ca.pem
clamctl login --token-stdin < /secure/clamav-api-token
clamctl status --json
clamctl endpoints list
clamctl scan upload ./sample.txt --wait --json
clamctl scan path /scandir/incoming/sample.txt --wait
clamctl jobs list --status RUNNING
clamctl jobs get YOUR_JOB_ID
clamctl jobs watch YOUR_JOB_ID
clamctl audit list --limit 20
clamctl logout
```

You need corresponding API scopes (`health:read`, `endpoints:read`, `scan:upload`, `scan:path` with permitted roots, `jobs:read`, `audit:read`). Waiting for completion also needs `jobs:read`. Output defaults to readable tables; `--json` is machine-friendly, job watches emit NDJSON. File upload with `clamctl` sends bytes from the **CLI host**; server path scans operate on the **server filesystem**, not on the CLI machine. HTTPS certificate verification is mandatory; do not expect an insecure-verify flag.

| Exit status | Interpretation |
|---|---|
| `0` | Success / accepted / clean result |
| `1` | Error / daemon unavailable / operation failed |
| `2` | Usage or configuration error |
| `3` | Malware-positive scan verdict |
| `4` | Wait timeout |
| `130` | Locally interrupted operation |

Interrupting a wait does **not** retract an already accepted server job. Default saved client config contains sensitive credentials; protect the file (POSIX mode `0600`) and use environment/secret managers in CI. The CLI can also authenticate with local Basic credentials but the official client handles the necessary CSRF flow.

## 24. MCP — assistant-facing tools, resources and deployment

MCP is provided by the **separate `clamctl` executable**, not by a listening endpoint automatically enabled in the Java Web UI. Install/configure the CLI's HTTPS server and a least-privilege `/api/v1` Bearer token, then configure an MCP client to launch **stdio**:

```bash
clamctl mcp serve --upload-root /srv/artifacts
```

Use absolute allowlisted **MCP-host** upload roots; they restrict which files the assistant may send. MCP server-path tools are different: their input path is a **Web UI/ClamD server** path subject to Admin allowed roots and token path-root restrictions.

**Five exposed tools:** `clamav_scan_file` (MCP-host upload), `clamav_scan_path` (server-side scan), `clamav_get_job` (inspect result/progress), `clamav_check_health` (reachability/readiness), `clamav_list_endpoints`. **Three resources:** `clamav://stats`, `clamav://jobs/recent`, `clamav://audit/recent`. Token scopes determine which each can access. Example client JSON configurations are in `examples/mcp/stdio.json` and `examples/mcp/vscode.json`; update binary location, server CA, root and token credentials.

**Optional Streamable HTTP:** launch `clamctl mcp serve --transport http ...` (see `docs/MCP.md` for exact flags) with a separate 32+ character bridge token, **loopback-only listener** and Origin restrictions. Use a same-host TLS gateway if remote assistants must reach that bridge; do **not** bind to public `0.0.0.0`. The HTTP bridge token is distinct from the API Bearer token used to contact Web UI. Default local upload limit is about 100 MiB and operations have bounded waits/timeouts; adjust safely. There is no embedded OAuth MCP authorization server, old SSE transport or subscription feed. Closing an assistant connection does not automatically cancel an accepted server scan.

**Safe MCP rollout:** limit token scopes and endpoint IDs, limit path roots and upload roots, start read-only health/list endpoints tests, then test scan on harmless files, and audit every machine action. See [`docs/MCP.md`](MCP.md) for full stdio/HTTP configs, tool arguments, return fields and diagnostics.

## 25. End-to-end verification and EICAR detection

For the non-root, reverse-proxy HTTPS and webhook changes, start with
[the dedicated upgrade verification guide](UPDATE_AND_VERIFY.md). It includes
expected HTTP statuses, local CA handling and focused timeout/address-policy tests.

Run through the checks after install or upgrade:

1. **Containers:** `docker compose ps`; `docker compose logs --tail=100 clamav-web-client`; verify `clamav-server` is started, reachable and has current signatures.
2. **Login:** generated admin password is usable; rotate it; test local recovery plus one low-privilege account.
3. **Daemon:** Main PING/VERSION/STATS, ClamdTop Connect and endpoint selection all function. For a remote ClamD test network reachability from **inside the Java container**.
4. **Simple scan:** Upload a small harmless file; verify accepted job, `FINISHED` + `OK`, timestamps, one audit entry.
5. **EICAR:** Use the standard **harmless EICAR antivirus test string** to validate detection; never execute it as code. Follow [`scripts/smoke-eicar.sh`](../scripts/smoke-eicar.sh) or [`docs/HOME_LAB_TESTING.md`](HOME_LAB_TESTING.md) in a test environment. Expect `VIRUS_FOUND`, signature, audit and optional webhook. Avoid putting EICAR in watched production directories accidentally.
6. **Path mode:** Verify `/scandir` mount on **both** app and ClamD, Admin allowed root and correct native upload setting; ensure ClamdTop displays a filename when the native path command is used.
7. **Watch:** Enable a narrow root, add one file, look for a single WATCH job; test unchanged-file suppression.
8. **Quarantine:** Use a controlled test destination and verify file existence separately from the recorded job verdict/evidence; check source permissions.
9. **REST:** If enabled, check upstream status and reports with its own service online; do not conflate external and local jobs.
10. **Database:** Restart only Web UI, confirm users/job history/endpoint records persist, no Flyway/LOB validation exceptions. Use a restored clone for schema changes.
11. **Identity:** Test local and configured LDAP/OIDC with user/group examples; verify viewer cannot access Administration routes. Test OIDC issuer and callback through real HTTPS hostname.
12. **Monitoring:** Unknown/no token returns 403, saved token returns metrics 200 on the appropriate listener; Grafana graphs real samples and not assumed zero data.
13. **CLI/MCP:** `clamctl status --json`; upload a safe fixture; confirm job and token scope restrictions; MCP health and safe file scan.
14. **Settings and backup:** Verify `conf` and `data` ownership, saved UI options after restart, decryptable LDAP/OIDC secrets and a recoverable complete database + mount backup.

The provided source has tests and security verification notes, but a test report **does not establish** that your particular LDAP/AD servers, proxy, ClamD storage, PostgreSQL schema and Docker Hub tag are working. Perform these live checks before production rollout.

## 26. Troubleshooting by symptom

| Symptom | Most likely investigation / fix |
|---|---|
| Nginx `502` and `conf/integrations.properties: Operation not permitted` | Backend startup failed while setting owner-only permissions; migrate existing `conf`/`data` ownership to UID/GID 10001. `writable=true` alone does not prove ownership. See `NON_ROOT_CONTAINER.md` |
| curl error 60 with a local/self-signed HTTPS certificate | Trust the correct local CA/server certificate using `--cacert` and match the URL to its SAN; public DNS is not required. See `UPDATE_AND_VERIFY.md` |
| Login page loops or SSO redirect wrong | Check HTTPS hostname, trusted proxy headers (`SERVER_FORWARD_HEADERS_STRATEGY`), exact OIDC `/login/oauth2/code/clamav` callback |
| `403 tls_required` for Bearer tokens behind HTTPS proxy | Explicitly select `native`, allowlist the actual proxy peer, and verify the proxy sends HTTPS scheme and blocks direct backend access; see Section 22.1 |
| Cannot log in as `admin` | Check persistent H2/SQL database, use actual bootstrap file for *new DB only*, local account status. Do not delete database to reinitialize |
| Web UI starts but cannot scan | Check endpoint Enabled, ClamD host/port **from inside container**, daemon signatures, SQL readiness and policy |
| ClamdTop black/blank or Connect fails | WebSocket `/ws/clamdtop` upgrade, proxy timeouts, native binary availability in image, daemon network/socket permissions |
| ClamdTop shows stream instead of path | INSTREAM mode or fallback; for filenames use native path command plus **identical absolute mounts** across UI and ClamD |
| `Can't access file`/path rejected | `/scandir` not mounted on UI or ClamD, mount is different absolute path, `app.allowedScanRoots`, permissions/symlink, inherited `ExcludePath` |
| File too large | Proxy limit, Spring multipart ceiling, `app.upload.maxBytes`, ClamD `StreamMaxLength`/`MaxFileSize`/`MaxScanSize`, available disk |
| Jobs persist after client timeout | Expected asynchronous behavior; query job ID before retry, `--wait` needs jobs:read |
| Watch sends no jobs | `app.watch.enabled`, watched row/endpoint Enabled, allowed mount, unchanged mtime/size, configured poll interval, watcher WARN logs and QUEUED job reconciliation; see [watcher recovery](WATCHER_RELIABILITY.md) |
| `VIRUS_FOUND` but no quarantine file | Disabled quarantine, read-only original source, directory permission, recorded evidence not proof of filesystem move |
| REST monitor unconfigured/unavailable | `CLAMAV_REST_URL` points to missing/non-compatible external scanner, wrong API key/path, upstream connectivity |
| Webhook doesn't arrive | Direct vs upstream REST webhook, address policy/private receiver opt-in, timeout or queue-drop warnings, receiver status; see `WEBHOOK_RESILIENCE.md`; no durable retry queue |
| LDAP TLS bind fails | Java trusts CA, certificate SAN matches LDAP hostname, correct LDAPS/StartTLS choice, bind DN/filter/group schema |
| LDAP logs in but wrong role | Group search base/filter/member attribute, nested group depth, explicit VIEWER/OPERATOR/ADMIN mappings |
| OIDC logs in but no privilege | IdP must actually emit groups claim; confirm path/values, do not rely only on requested scope |
| `Authentication` settings lost after restart | Check `./conf` persistence, SQL persistence, unchanged auth-settings encryption key, Save (not only Test) |
| PostgreSQL Flyway validation error | Inspect existing schema/history, migrations and Hibernate validation; never force `baseline=true` on unknown production DB |
| PostgreSQL `oid`/large object mismatch | Inspect `scan_jobs` data type, follow guarded migration on a restored clone; JDBC LOB flag is not schema conversion |
| SQL driver error | Match JDBC prefix, credentials and driver; remove stale H2-only URL/driver/dialect overrides |
| Prometheus always 403 | No/incorrect separate scrape Bearer token, disabled UI setting, wrong management listener port |
| Metrics empty or NaN | ClamD unreachable/unsupported sample or old timestamp; unknown values are not zeros; inspect Configuration mapping |
| UI shows `clamd.conf` but daemon ignores changes | Observer reads disk; it does not reload ClamD; check daemon own active configuration and service restart/reload |
| CLI certificate error | Correct hostname/SAN and trusted client `--ca-file`, TLS origin; no insecure TLS switch |
| API 401/403 | Token expired/revoked/missing scope or endpoint/path restriction; legacy Basic+CSRF restrictions; HTTPS needed |
| API Scan jobs not in Jobs | External REST bridge and managed `/api/v1` store **separate** job histories |
| Upload/Clamd service healthy but first scans fail | Wait for FreshClam signature availability and ClamD readiness; `depends_on: service_started` alone is not health check |

Useful diagnostics (**redact secrets**):

```bash
docker compose ps
docker compose logs --tail=250 clamav-web-client
docker compose exec -T clamav-web-client sh -lc 'ls -ld /app/conf /app/data; env | grep -E "^(CLAMAV_HOST|CLAMAV_PORT|TZ|SPRING_DATASOURCE_URL)="'
docker compose exec -T clamav-web-client sh -lc 'command -v clamdtop; command -v script'
# With API token:
curl -H 'Authorization: Bearer YOUR_TOKEN' https://clamav.example.com/api/v1/health/clamd
```

**Don't run `docker compose config` into public issue comments** without checking interpolation and redacting sensitive values. Never share original complete server logs if they contain credentials, filenames, cookies or database error details that identify systems.

## 27. Operational security checklist

- [ ] TLS reverse proxy for public login/API; WebSocket upgrade and correct trusted forwarded headers.
- [ ] Local administrator rotated; break-glass account working, accounts minimum privilege.
- [ ] ClamD TCP/private socket and database/management ports unreachable from untrusted clients.
- [ ] Single active Web UI instance; consistent SQL + `conf` + `data` off-host backups, recovery test.
- [ ] File roots restricted; native path mode **only** when shared storage is correct, quarantine outside watches.
- [ ] LDAP/AD uses trusted LDAPS/StartTLS; OIDC issuer/callback/claims and roles verified.
- [ ] API tokens scoped, expiring, restricted to endpoints/roots, revoked after use.
- [ ] Webhook receivers use trusted protocols/permissions and do not unintentionally leak sensitive target paths.
- [ ] Metrics token separate from API/admin tokens; monitor labels/signatures and restrict 9091.
- [ ] Real ClamD signatures fresh; positive EICAR smoke test on safe fixtures; ClamdTop operational.
- [ ] Image tag/digest and security revision verified; current runtime image scanned, not just source dependency versions.
- [ ] Flyway baseline disabled by default; migration tested on restored clone; no ad hoc Hibernate update.

## 28. Further reference inside the repository

This guide deliberately consolidates the complete deployment and user workflow. Source details and validation transcripts for advanced audits still exist:

| File | Topic |
|---|---|
| [`docs/SECURITY_DEPENDENCY_UPDATE.md`](SECURITY_DEPENDENCY_UPDATE.md) | Security.1 Spring Boot 4 upgrade, vulnerability and verification notes |
| [`docs/PHASE1_API_SECURITY.md`](PHASE1_API_SECURITY.md) | Token authorization, API contract and security tests |
| [`docs/PHASE2_DATABASE_PORTABILITY.md`](PHASE2_DATABASE_PORTABILITY.md) | Flyway baseline, legacy PostgreSQL OID handling and rollback |
| [`docs/PHASE3_ENTERPRISE_IDENTITY.md`](PHASE3_ENTERPRISE_IDENTITY.md) | LDAP/OIDC design and validation matrix |
| [`docs/PHASE31_AUTH_MANAGEMENT.md`](PHASE31_AUTH_MANAGEMENT.md) | UI-managed auth persistence and controls |
| [`docs/DAEMON_CONFIGURATION_SYNC.md`](DAEMON_CONFIGURATION_SYNC.md) | Detailed clamd/freshclam inheritance and precedence |
| [`docs/PHASE4_OPERATIONS.md`](PHASE4_OPERATIONS.md) | Daemon metrics and config observer architecture |
| [`docs/HOME_LAB_TESTING.md`](HOME_LAB_TESTING.md) | Operator acceptance checklist and lab scenarios |
| [`docs/MCP.md`](MCP.md) | MCP implementation, tools, resources, Streamable HTTP setup |
| [`cli/README.md`](../cli/README.md) | Every CLI command, flag, installation and exit behavior |
| [`dashboards/`](../dashboards/) | Grafana JSON, Prometheus job example, alert YAML |
| [`examples/mcp/`](../examples/mcp/) | MCP client JSON configurations |
| [`examples/home-lab/`](../examples/home-lab/) | Prometheus/Grafana lab Compose |
| [`src/main/resources/openapi/clamav-v1.yaml`](../src/main/resources/openapi/clamav-v1.yaml) | Machine-readable REST API specification |
| [`conf/clamav-web-client.properties.example`](../conf/clamav-web-client.properties.example) | Initial persisted application setting keys |

**Maintenance rule:** If the code changes, validate the feature and update this guide (plus the relevant example) in the same commit. Do not present staged or unverified runtime behavior as completed deployment validation.


For VIEWER privacy, the native ClamdTop terminal and scan path details now require OPERATOR/ADMIN. VIEWER sees a sanitized health summary on `/clamdtop`, `/main` and `/api/clamdtop`. See `docs/ISSUE39_VIEWER_WEBHOOK_SECURITY.md` for all settings, signature verification, the fail-closed webhook migration, and examples.
