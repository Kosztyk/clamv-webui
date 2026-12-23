# ClamAV Web UI documentation

[Quick start](README.md) · [Deploy](#doc-server-deployment) · [Upgrade](#doc-docs-update-and-verify) · [Troubleshooting](#doc-docs-complete-user-guide-26-troubleshooting-by-symptom) · [Security policy](#doc-security) · [Release notes](#doc-docs-releases-v2-1-1)

## Contents

1. [Using the Web UI](#topic-using-the-web-ui)
2. [Installation and upgrades](#topic-installation-and-upgrades)
3. [Configuration and databases](#topic-configuration-and-databases)
4. [Scanning and file handling](#topic-scanning-and-file-handling)
5. [Security and sign-in](#topic-security-and-sign-in)
6. [API and integrations](#topic-api-and-integrations)
7. [Monitoring and performance](#topic-monitoring-and-performance)
8. [Contributing and releasing](#topic-contributing-and-releasing)
9. [Release history](#topic-release-history)
10. [Earlier changes and investigations](#topic-earlier-changes-and-investigations)
11. [Validation records and change lists](#topic-validation-records-and-change-lists)

Use the current deployment and upgrade instructions for a new installation. Release notes, investigation reports and validation results describe the versions tested at the time.

<a id="topic-using-the-web-ui"></a>

## Using the Web UI

- [User and administrator guide](#doc-docs-complete-user-guide)
- [Home-lab setup and acceptance tests](#doc-docs-home-lab-testing)
- [Home-lab download](#doc-src-main-resources-admin-home-lab-testing)

<a id="doc-docs-complete-user-guide"></a>
<!-- BEGIN: docs/COMPLETE_USER_GUIDE.md -->
### ClamAV Web UI 2.1.1 — Complete User, Administrator & Deployment Guide

**Documentation edition:** 13 December 2026

**Source edition:** [ClamAV Web UI 2.1.1](#doc-docs-releases-v2-1-1), including `clamctl` and its MCP server

**Example registry image:** `kosztyk/clamav-web-client:v2`
**Current local build tag:** `clamav-web-client:2.1.1-local`

This is the **single, consolidated how-to** for people deploying, administering or using ClamAV Web UI. It covers all available browser pages and fields, deployment alternatives, environment variables and persisted settings, authentication, database and scan modes, native ClamdTop, the *separate* REST bridge, machine APIs, CLI, MCP, monitoring, upgrade and troubleshooting. Where the source explicitly leaves a feature unsupported, the limitation is documented rather than presented as an option.

> **Image provenance:** The current source includes Spring Boot 4.2.0, PostgreSQL JDBC 42.7.15, the non-root runtime, opt-in reverse-proxy HTTPS recognition and webhook resilience. Updating this repository does not publish a Docker Hub image. Verify the image digest before assuming the example `v2` tag includes these changes, or build the current source normally with `docker build --pull -t clamav-web-client:2.1.1-local .`.

**What changed in 2.1.1.** The Web UI still runs on Java 21. The ClamAV client 2.3.0 integration keeps time limits for TCP and Unix sockets and rejects malformed or incomplete scan replies. Check any OIDC provider's issuer and subject before rollout using the [OIDC compatibility guide](#doc-docs-oidc-configuration-compatibility). The root Compose file pins the scanner to ClamAV 1.5.5 unless `CLAMAV_BASE_IMAGE` overrides it. The native `clamdtop` monitor in the Web UI image is a separate component.

**Configuration Center:** `/admin/configuration-center` provides categorized, conditional fields with deployment locks, review and live/restart tracking. Fresh installs and failed startup use protected `/setup/` before the database initializes. Direct HTTP setup works on the published application port; confirm HTTP configuration on the page before submitting credentials. A reverse proxy is optional. Start with [Configuration Center and minimal Compose](#doc-docs-configuration-center); use the [full field reference](#doc-docs-configuration-reference). Existing Compose configuration remains supported.

For the current upgrade procedure and expected runtime test results, including
LAN access with a self-signed certificate, see [Update and verify](#doc-docs-update-and-verify).
The [release notes](#doc-docs-releases-v2-1-1) summarize defaults and compatibility;
[field validation](#doc-docs-field-validation) distinguishes reported deployments from
automated test coverage.

**Database Test connection:** see [the corrected database probe](#doc-docs-database-connection-tests) for PostgreSQL/MySQL/MariaDB timeout budgets, safe diagnostics and the informational first-run H2 result. Testing remains separate from saving or migrations.

#### Two supported configuration methods

- **GUI-managed setup:** use [the minimum Compose example](docker-compose.minimal.yaml). It requires no application environment variables. Follow [README: Configuration Center](README.md#configure-the-app-with-configuration-center).
- **Compose-managed or hybrid setup:** declare the selected fields in `environment`, using your own private connection values. They remain authoritative/read-only in the GUI; omitted settings stay editable there. See [README: docker-compose.yaml](README.md#configure-the-app-with-docker-composeyaml) and [the complete environment example](docker-compose.environment.yaml).

Both use the same built-in application code and standard Docker build. First-run `/setup/` uses this separately generated owner credential:

```bash
docker exec clamav-web-client sh -c 'cat /app/conf/configuration-recovery-token; echo'
```

Run it on the Docker host for the correct container. The name matches the minimum example; substitute an existing container name or use `docker compose exec -T clamav-web-client` for a differently named container. Complete review/apply and select **Start application** before trying `/login`. The generated `/app/data/bootstrap-admin-password` is a different credential, created only when initializing a new application's local administrator.

<a id="doc-docs-complete-user-guide-table-of-contents"></a>

#### Table of contents

<!-- TOC START -->
1. [Table of contents](#doc-docs-complete-user-guide-table-of-contents)
2. [1. Architecture, capabilities and limitations](#doc-docs-complete-user-guide-1-architecture-capabilities-and-limitations)
3. [2. Installation choices and prerequisites](#doc-docs-complete-user-guide-2-installation-choices-and-prerequisites)
4. [3. Complete Compose A — new install, H2 and bundled ClamD](#doc-docs-complete-user-guide-3-complete-compose-a-new-install-h2-and-bundled-clamd)
5. [4. Complete Compose B — remote ClamD + existing PostgreSQL + optional REST bridge](#doc-docs-complete-user-guide-4-complete-compose-b-remote-clamd-existing-postgresql-optional-rest-bridge)
6. [5. Native path scans, uploads, ClamdTop filenames and watched folders](#doc-docs-complete-user-guide-5-native-path-scans-uploads-clamdtop-filenames-and-watched-folders)
7. [6. Build, verify or publish the current source](#doc-docs-complete-user-guide-6-build-verify-or-publish-the-current-source)
8. [7. First login, session and local user management](#doc-docs-complete-user-guide-7-first-login-session-and-local-user-management)
9. [8. Dashboard, Main and native ClamdTop](#doc-docs-complete-user-guide-8-dashboard-main-and-native-clamdtop)
10. [9. Scan page — every field and job behavior](#doc-docs-complete-user-guide-9-scan-page-every-field-and-job-behavior)
11. [10. Jobs, history, verdicts, retention and quarantine](#doc-docs-complete-user-guide-10-jobs-history-verdicts-retention-and-quarantine)
12. [11. Configuration Center — scan policy and notification fields](#doc-docs-complete-user-guide-11-configuration-center-scan-policy-and-notification-fields)
13. [12. Administration → Endpoints — field-by-field](#doc-docs-complete-user-guide-12-administration-endpoints-field-by-field)
14. [13. API Scan and API Reports — optional **external** REST scanner](#doc-docs-complete-user-guide-13-api-scan-and-api-reports-optional-external-rest-scanner)
15. [14. Watch Directories — setup, controls and operating limits](#doc-docs-complete-user-guide-14-watch-directories-setup-controls-and-operating-limits)
16. [15. Authentication Management — provider tests, saves and recovery](#doc-docs-complete-user-guide-15-authentication-management-provider-tests-saves-and-recovery)
17. [16. API Tokens, `/api/v1`, legacy API, scope and curl examples](#doc-docs-complete-user-guide-16-api-tokens-apiv1-legacy-api-scope-and-curl-examples)
18. [17. Audit Log and accountability](#doc-docs-complete-user-guide-17-audit-log-and-accountability)
19. [18. Monitoring & clients — Prometheus, Grafana, alerting, downloads](#doc-docs-complete-user-guide-18-monitoring-clients-prometheus-grafana-alerting-downloads)
20. [19. Configuration — mounted clamd.conf / freshclam.conf inspection & inheritance](#doc-docs-complete-user-guide-19-configuration-mounted-clamdconf-freshclamconf-inspection-inheritance)
21. [20. Exhaustive deployment & configuration variable reference](#doc-docs-complete-user-guide-20-exhaustive-deployment-configuration-variable-reference)
22. [21. SQL migrations, upgrading, data integrity and PostgreSQL legacy OID](#doc-docs-complete-user-guide-21-sql-migrations-upgrading-data-integrity-and-postgresql-legacy-oid)
23. [22. Reverse proxy, certificates, secrets and network security](#doc-docs-complete-user-guide-22-reverse-proxy-certificates-secrets-and-network-security)
24. [23. `clamctl` CLI — installation, commands and exit codes](#doc-docs-complete-user-guide-23-clamctl-cli-installation-commands-and-exit-codes)
25. [24. MCP — assistant-facing tools, resources and deployment](#doc-docs-complete-user-guide-24-mcp-assistant-facing-tools-resources-and-deployment)
26. [25. End-to-end verification and EICAR detection](#doc-docs-complete-user-guide-25-end-to-end-verification-and-eicar-detection)
27. [26. Troubleshooting by symptom](#doc-docs-complete-user-guide-26-troubleshooting-by-symptom)
28. [27. Operational security checklist](#doc-docs-complete-user-guide-27-operational-security-checklist)
29. [28. Further reference inside the repository](#doc-docs-complete-user-guide-28-further-reference-inside-the-repository)
<!-- TOC END -->

---

<a id="doc-docs-complete-user-guide-1-architecture-capabilities-and-limitations"></a>

#### 1. Architecture, capabilities and limitations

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

##### 1.1 Roles and menus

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

<a id="doc-docs-complete-user-guide-2-installation-choices-and-prerequisites"></a>

#### 2. Installation choices and prerequisites

Required: Docker Engine with Compose plugin (or Java 17+/Maven for source compilation); a reachable and properly configured ClamD daemon; persistent writable directories for `conf` and `data`; a browser. ClamD needs current signature data. Reserve at least the space required by uploaded files, quarantine, databases and signature downloads. Direct HTTP GUI setup and administration work on a trusted network with explicit on-page confirmation before configuration credentials are sent. HTTPS is optional for the GUI and required separately for API Bearer authentication; no reverse proxy is required for setup.

The container runs as **UID/GID `10001:10001`**. Prepare bind-mount ownership before first boot or upgrading a root-owned installation. See [non-root deployment and permission migration](#doc-docs-non-root-container) for Linux, Docker Desktop/named volumes, Kubernetes and native path/socket permissions.

**Choose one setup:**

1. **First installation:** bundled ClamD + local H2, **INSTREAM** scanning (Section 3).
2. **Home lab/production:** existing remote ClamD + external PostgreSQL, **INSTREAM** unless both containers share an identical absolute upload path (Section 4).
3. **Native file paths and directory watch:** share identical mount paths between UI and ClamD, add allowed roots and enable native path mode (Section 5).
4. **Custom security.1 build:** build a local image from the supplied source (Section 6). Do not confuse building locally with pulling the mutable `v2` image.

Never expose ClamD TCP 3310 on the public internet: its protocol does not provide web login or the application's API-token authorization. Create dedicated credentials for SQL and directory services. Avoid putting secrets in screenshots or public issue reports.

##### 2.1 Which settings live where?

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

<a id="doc-docs-complete-user-guide-3-complete-compose-a-new-install-h2-and-bundled-clamd"></a>

#### 3. Complete Compose A — new install, H2 and bundled ClamD

Save the following as **`docker-compose.yaml`** in a *new, empty directory*. The same file is shipped as [`examples/compose/standalone-h2.yaml`](examples/compose/standalone-h2.yaml).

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
    image: clamav/clamav:1.5.5@sha256:46eb6eaa5c37f92e472b9347090a5bb09f6d2ed57a0fce36af0843ddea98eddd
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

<a id="doc-docs-complete-user-guide-4-complete-compose-b-remote-clamd-existing-postgresql-optional-rest-bridge"></a>

#### 4. Complete Compose B — remote ClamD + existing PostgreSQL + optional REST bridge

Use this when ClamD already runs on another server, including a home-lab setup with remote SQL. There is **no bundled ClamD service**. File uploads default to INSTREAM because the remote ClamD probably cannot see the Web UI's upload path. [`examples/compose/remote-clamd-postgres.yaml`](examples/compose/remote-clamd-postgres.yaml) is the ready-to-copy form.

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

<a id="doc-docs-complete-user-guide-5-native-path-scans-uploads-clamdtop-filenames-and-watched-folders"></a>

#### 5. Native path scans, uploads, ClamdTop filenames and watched folders

These modes are easy to confuse:

| Operation | What it sends to ClamD | Needs same filesystem path on both sides? | Filename shown by `clamdtop`? |
|---|---|---|---|
| **INSTREAM upload** | File bytes across ClamD protocol | **No** | Often reports a stream/connection, **not the upload's path** |
| **Native uploaded-path scan** | Path of saved upload under `/app/data/uploads` | **Yes**, at the same absolute path | Normally an absolute file path |
| **Server-path scan** | User-supplied path already on the server | **Yes** | Usually the server path |
| **Watcher-triggered path** | Path found by polling an allowed directory | **Yes** | Usually the watched path |

To use native uploaded-path scans with **bundled** ClamD, use the UID-aligned scanner build and read-only upload mount. Private uploads require the daemon to run as UID 10001; [migration details](#doc-docs-upload-retention):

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

The equivalent working override is shipped as [`shared-paths.override.yaml`](examples/compose/shared-paths.override.yaml). To apply it to Compose A, create `./scandir` and run:

```bash
mkdir -p scandir
sudo install -d -o 10001 -g 10001 -m 0700 data/uploads
docker compose -f docker-compose.yaml -f examples/compose/shared-paths.override.yaml config --quiet
docker compose -f docker-compose.yaml -f examples/compose/shared-paths.override.yaml up -d --build
```

When composing volumes, inspect the merged configuration carefully; Compose merges mounts by target and multiple files can override existing entries. Prefer a single fully assembled Compose file for production. Path scans require `/scandir` to be an **allowed scan root**, configured under **Configuration Center → Scanning → `app.allowedScanRoots`** (default `/scandir`). Both **physical mount visibility** and **policy permission** are required. A file accessible only in the user's browser or only on the host will not be scannable by the Java container. If ClamD is remote, arrange compatible shared storage or use INSTREAM.

**Quarantine write implications:** `:ro` `/scandir` permits scans but prevents moving original server files into quarantine. An infected **uploaded copy** can be quarantined in the Web UI's writable `/app/data`. If you deliberately want infected original PATH/WATCH files moved, permit the necessary controlled writes on the source and quarantine filesystem and test permissions. Keep quarantine **outside all watched roots**. Do not silently grant broad host filesystem write access to achieve this.

**ClamdTop diagnostic:** If filenames show in development but not production, compare (1) upload mode env variables, (2) identical **upload-subdirectory** mounts in Web UI and ClamD (never the whole private data directory), (3) both containers' actual storage paths and the daemon UID, (4) whether a fallback to INSTREAM happened, and (5) whether the endpoint is a remote daemon without shared storage. `CLAMAV_UPLOAD_PATH_SCAN_FALLBACK_TO_INSTREAM=true` allows fallback when configured but can make ClamdTop show streams. It does **not** make arbitrary server paths remotely visible.

<a id="doc-docs-complete-user-guide-6-build-verify-or-publish-the-current-source"></a>

#### 6. Build, verify or publish the current source

Run in the extracted application source folder or Git checkout (containing `pom.xml`, `src/`, `dashboards/` and `Dockerfile`):

```bash
mvn -B -ntp verify  # optional when host has Maven and JDK installed
docker build --pull -t clamav-web-client:2.1.1-local .
# Optional: scan local image if Docker Scout is installed:
docker scout cves local://clamav-web-client:2.1.1-local
```

The Dockerfile builds the application using Maven 3.10.2 and JDK 25 LTS targeting Java 21, runs Maven verification, and places native `clamdtop`, `script` and ncurses runtime components in a Java 21 runtime image. To deploy **this locally built image** use:

```yaml
services:
  clamav-web-client:
    image: clamav-web-client:2.1.1-local
    pull_policy: never
    # Keep all the rest of your production ports/env/volumes as they were.
```

If you later publish your verified image as `kosztyk/clamav-web-client:v2`, that is a separate `docker login`, `docker tag` and `docker push` operation with permission to publish. Updating documentation on GitHub does **not** build or update Docker Hub images. The source security revision adjusts Spring Boot 4 and dependencies; see [Dependency security revision 1 — 30 October 2026](#doc-docs-security-dependency-update) for the precise dependency list, limitations and verification report. Test against your database, LDAP/OIDC and ClamD before replacing a working deployment.

The full-source archive includes `publish-clamav-webui.sh` and `SOURCE_MANIFEST.sha256`. Use [the publishing guide](#doc-docs-publishing) to validate and push this snapshot from macOS or Linux. It uses an isolated checkout, preserves Git history, disables pagers and supports protected-branch pull requests. It does not publish a container image.

<a id="doc-docs-complete-user-guide-7-first-login-session-and-local-user-management"></a>

#### 7. First login, session and local user management

For a fresh installation, complete `/setup/` and select **Start application** first. Recover the setup owner credential with the command above; it is not the local `admin` password. Existing configured installations can proceed directly to `/login`.


1. Open `/login` through the appropriate origin, preferably HTTPS (e.g. `https://clamav.example.com/login`). Login form fields are **Username** and **Password**.
2. On the first empty database, retrieve `/app/data/bootstrap-admin-password` as in Section 3; sign in as `admin`.
3. In **Admin → Users** change the initial admin password. For each additional account, the **Add user** form has **Username**, **Password (12+ characters)**, **Role** (`VIEWER`, `OPERATOR`, `ADMIN`) and **Enabled**. Click **Create user**.
4. Existing user rows expose **Change access → Role / Account → Save access**, **New password → Reset password**, **Revoke sessions** and **Delete**. Deletion, disabling, role changes and password resets revoke all existing sessions for the account after commit. A failed/rolled-back change leaves sessions intact. The last enabled local administrator is protected.
5. Log out and verify the new credentials, then remove the bootstrap password file. `CLAMAV_BOOTSTRAP_ADMIN_PASSWORD` is not a post-install password reset mechanism.

Roles govern routes and API operations. The UI applies CSRF protection on browser forms. The next request from a revoked session receives `401 session_expired` for APIs or redirects to `/login?expired` for browser navigation. Local account state is also rechecked on each authenticated browser request. Sessions expire after 30 minutes idle or one hour since login by default; background refreshes cannot extend the absolute age. Edit both durations under **Configuration Center → Network → Reverse proxy & session security → Advanced** and recreate the application.

For an external user, remove access at the LDAP/OIDC provider, then select **External user sessions → Revoke sessions** on this page. Remote group memberships refresh on sign-in and are otherwise bounded by the absolute lifetime. Active provider configuration changes invalidate external sessions; Configuration Center changes require their displayed restart. Revocation and the session registry are per instance. See [session behavior, settings, limitations and tests](#doc-docs-session-revocation).

<a id="doc-docs-complete-user-guide-8-dashboard-main-and-native-clamdtop"></a>

#### 8. Dashboard, Main and native ClamdTop

**Dashboard:** Open `/dashboard` for recent jobs, detections, ClamD status and optional REST scanner summary. The data in *Jobs* is from scans submitted through the Web UI, its API, CLI or MCP; it is **not** a universal history of every other system's direct ClamD operations.

**Main:** At `/main`, select the endpoint then **Refresh** to fetch daemon PING, VERSION and parsed/raw STATS. Connection failures can be network issues, disabled endpoint, missing signature database or a wrong TCP/socket target.

Each health snapshot shares a five-second network budget across these commands, including a three-second DNS/connect limit. A stalled endpoint returns a visible error while the scheduler's other threads continue their work. Scans have a separate long timeout; both TCP and Unix transports enforce deadlines and a 4 MiB reply limit. See [deployment settings and failure behavior](#doc-docs-clamd-timeouts).

**ClamdTop:** At `/clamdtop` choose **Endpoint**, then **Connect** for an interactive native `clamdtop` terminal; **Disconnect** closes it. The terminal uses WebSocket path `/ws/clamdtop` and a PTY helper. Proxies must allow HTTP/1.1 upgrades. It samples the actual daemon, so activity from independent ClamD clients may be visible even though that activity isn't imported into Web UI jobs. ClamdTop's daemon filename display depends on scan command mode (Section 5). Terminal layout is designed to fit the panel's full width.

**ClamdTop session security (issue #38):** Every monitor starts a separate `script`/`clamdtop` native process with a four-key sanitized environment and without inherited JVM API, LDAP or OIDC secrets. At most **two** terminals per logged-in username and **eight** terminals across the Web UI instance can run simultaneously. Further attempts show a limit error; closing a tab/disconnecting releases its slot. A visible tab remains open through 30-second heartbeats even without typing; a hidden or abandoned tab expires after **180 seconds** plus up to 30 seconds scheduling delay. Reconnect manually when returning to an expired tab. Set **Native ClamdTop idle timeout (seconds)** under **Configuration Center → Monitoring → Native ClamdTop sessions** (1–86400 seconds; default 180) and restart. The optional Docker environment variable `CLAMAV_CLAMDTOP_IDLE_TIMEOUT_SECONDS` takes precedence and locks this field in the GUI. Refer to [security details and verification](#doc-docs-issue38-native-clamdtop-security).

<a id="doc-docs-complete-user-guide-9-scan-page-every-field-and-job-behavior"></a>

#### 9. Scan page — every field and job behavior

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

Uploads are limited by the minimum of proxy body-size, Spring servlet multipart limit, `app.upload.maxBytes`, and ClamD stream/file size limits. Default application maximum is **2 GiB** but that is not proof your proxy, memory/disk or `clamd.conf` can actually scan a 2 GiB file. Input paths are screened lexically against trusted configured/canonical roots before target resolution, then checked canonically to block `..`/symlink escape. Missing and denied paths show one generic error without exposing private path existence. Configured root aliases and in-root aliases work; arbitrary aliases outside every allowed root are rejected. See [path validation privacy](#doc-docs-scan-path-privacy). ClamD exclusion rules may further restrict files if observed and inherited.

Long submitted filenames, including 400-character names, are supported as job labels; storage uses a bounded ASCII name. Copying and SHA-256 hashing happen together before a short database transaction inserts the complete batch, so slow file copies do not reserve application database connections. Failed batches retain the cleanup guarantees described in [upload retention](#doc-docs-upload-retention). See [filename bounds and transaction tests](#doc-docs-upload-filenames).

**Results:** Accepted requests enter `QUEUED`, then `RUNNING`, then `FINISHED` with a verdict such as `OK`, `VIRUS_FOUND`, or `ERROR`. A queued job may show no final duration. Job progress is **state polling**, not per-byte percent complete. Closing the browser does not cancel the accepted server job. When a client times out, look up the original job ID before resubmitting.

<a id="doc-docs-complete-user-guide-10-jobs-history-verdicts-retention-and-quarantine"></a>

#### 10. Jobs, history, verdicts, retention and quarantine

**Uploaded copies:** clean files are deleted after completion by default, and infected copies are quarantined or deleted. Hourly retention expires managed orphan/completed copies after 24 hours while protecting active work. Job/audit history pruning is independently opt-in. See [all retention settings and native scanner migration](#doc-docs-upload-retention).

At `/jobs` browse the managed job history. The table refreshes automatically every two seconds while listed jobs are queued/running and every five seconds otherwise. Final statuses/verdicts appear without navigation; the last table is retained during transient errors. Polling pauses in background tabs and stops when leaving the page. Returning through the sidebar fetches a fresh page. Open `/jobs/{id}` to see the type (`UPLOAD`, `PATH`, `WATCH`), requested target, selected endpoint, submitter, submission/start/finish timestamps, status, verdict, detections and error details. A positive signature is different from an actual quarantine move. The app persists data in SQL; there is no claim of indefinite automated purging or a built-in legal hold/archive workflow.

**Quarantine setup:** Go to **Configuration Center → Scanning → Quarantine**. Set `app.quarantine.enabled=true` and `app.storage.quarantineDir=./data/quarantine` (or another **writable persisted path**), review and apply; restart when indicated. Protect host access to this folder. The operation may move a saved upload or writable server-side source on positive detection. An original file sitting on the uploading user's Mac is **not** moved. Read-only server path mounts cannot move their original files. No supported browser quarantine restore/download screen is provided; any restore must follow an operator-controlled filesystem/forensics procedure.

In the job APIs/MCP diagnostics, quarantine evidence may be `PENDING`, `RECORDED`, `FAILED`, `NOT_RECORDED`, `NOT_APPLICABLE` or `UNKNOWN`. `RECORDED` means a path was recorded in job evidence, **not** that the file was independently reverified as present. `FAILED` includes error code `QUARANTINE_FAILED` and a safe public message; the job detail page also shows a warning. The verdict remains `VIRUS_FOUND` so clients still recognize the detection. Older PATH/WATCH jobs can have incomplete evidence. A `VIRUS_FOUND` verdict does **not** guarantee successful quarantine. New quarantine filenames are short opaque IDs, independent of the source filename; the original upload label remains on its job.

<a id="doc-docs-complete-user-guide-11-configuration-center-scan-policy-and-notification-fields"></a>

#### 11. Configuration Center — scan policy and notification fields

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
##### 11.1 Direct webhooks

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
best-effort delivery limits: [Webhook resilience](#doc-docs-webhook-resilience).

##### 11.2 Recovery and legacy files

If the normal UI is unavailable, use the protected `/setup/` recovery page with its separate owner credential. It does not depend on the application database. Prefer reviewed configuration over hand-editing encrypted central files.

The older `conf/clamav-web-client.properties` is retained as a compatibility fallback. Before editing it, stop the app and back up the complete `conf` directory; deployment and centrally saved values still take precedence. Never replace existing runtime files with archive examples or edit encrypted credentials without their matching key. Use Configuration Center or protected recovery to change centrally managed values.

<a id="doc-docs-complete-user-guide-12-administration-endpoints-field-by-field"></a>

#### 12. Administration → Endpoints — field-by-field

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

<a id="doc-docs-complete-user-guide-13-api-scan-and-api-reports-optional-external-rest-scanner"></a>

#### 13. API Scan and API Reports — optional **external** REST scanner

These two pages become meaningful when a **separate compatible REST scanning service** exists and `CLAMAV_REST_URL` is configured. They are **not** alternate views of local `/api/v1` managed jobs. Their backend processes jobs, statistics and webhook delivery independently.

**To enable:** configure the upstream host and credentials in **Configuration Center → Connections → External REST scanner**, review/apply and restart when indicated. Authoritative deployment overrides remain an alternative (Section 20.5). Then open:

- **API Scan** `/api-scan`: **Files** multi-upload, **Webhook** (choose upstream default/available hook), **Queue API scan**; view **API service status**, **Most recent external API jobs**, Prev/Next pagination and individual live progress/results.
- **API Reports** `/api-reports`: **API activity**, **Jobs & history**; select **All jobs (live)** vs **Finished history**, **Status** (All/queued/running/completed/failed), **Mode** (All/Sync/Async), **Detection** (All/Detected/Clean), **From**, **To**, **Request ID** (correlation), **Apply filters**, **Previous/Next**, **Generate analytics**, **Export CSV**, **Export JSON**. Upstream webhook status/retry is displayed if supported by that external server.

Most integrations use `CLAMAV_REST_FORM_KEY=FILES`, API key header mode `x-api-key`, configurable endpoint paths and server-side requests. The REST URL is resolved **from within the Java container**, not from the user's browser. Credentials remain server-side. The upstream may implement a different contract than `/api/v1`; ensure compatibility. An unconfigured bridge remains unconfigured even when the UI navigation is visible. Do not expect upstream job history to appear in the built-in `/jobs` table or the reverse.

<a id="doc-docs-complete-user-guide-14-watch-directories-setup-controls-and-operating-limits"></a>

#### 14. Watch Directories — setup, controls and operating limits

Use when incoming files already land **inside the Web UI's server-side filesystem**. First mount an approved path at the same absolute location in both UI and ClamD (Section 5), then set `app.allowedScanRoots`, and in **Configuration Center → Scanning** enable **`app.watch.enabled`**. Go to **Admin → Watch Directories** `/admin/watch`:

| Control | Action |
|---|---|
| **Watch new directory** path | Enter an approved absolute directory, e.g. `/scandir/inbox` |
| **Clamd endpoint** | Select the backend capable of scanning that path |
| **Add directory** | Save watched path and its endpoint in SQL |
| **Toggle** | Enable/disable an existing watched record without deleting it |
| **Delete** | Remove the watch registration; not a command to delete source files |

The implementation uses periodic file inspection (not OS inotify). A one-second scheduler tick honors `app.watch.pollSeconds` (30–3600 seconds). Each traversal cycle eventually covers the complete watched tree, with no total file-count or depth cap. Work is spread over one-second scheduler ticks, inspecting at most 256 filesystem entries per tick (approximately 750 ms cooperative budget) and resuming unfinished trees on the next tick. The configured interval applies after a complete cycle; overlapping polls are prevented. Directory symlinks are not followed; file symlinks must resolve inside allowed roots. Current allowed-root, endpoint and inherited `ExcludePath` policy still apply.

Persisted size/mtime fingerprints are fetched in indexed equality batches of at most 128 paths; the watcher never loads every historical marker for an entire tree. A `WATCH` job and its submitted fingerprint commit in the same per-file transaction; failed creation or marker writes leave the file eligible for retry without another file change. A queue failure after commit leaves a durable QUEUED job for the existing queue reconciler. WARN logs identify failing/skipped paths, and each completed directory traversal logs submission and failure counts. Hourly cleanup removes fingerprints for paths confirmed absent, using database batches without a fixed total limit. A fingerprint records submitted work; the Scan Jobs verdict is the scan result. See [watcher reliability and recovery](#doc-docs-watcher-reliability), including how to request a full rescan of legacy cached files. Quarantine original files requires explicit write access and storage planning.

<a id="doc-docs-complete-user-guide-15-authentication-management-provider-tests-saves-and-recovery"></a>

#### 15. Authentication Management — provider tests, saves and recovery

Open **Configuration Center → Identity & API**. The former Authentication page redirects here and no longer has a separate writer. **Test connection** checks an unsaved draft; it never saves. **Review changes → Apply** saves configuration, followed by restart to activate provider changes. Explicit deployment values remain authoritative and locked. Keep an enabled local recovery administrator; local authentication is independent of external provider availability.

New central identity credentials use `conf/configuration-center.key` and encrypted central storage. Existing encrypted SQL provider rows are preserved and read with their matching `conf/auth-settings.key` (or configured legacy key). An untouched bind/client secret is retained when the destination and bind/client identity are unchanged. Changing LDAP URL, StartTLS, base DN, manager DN or referrals, or OIDC issuer or client ID, requires re-entering the credential before Test or Save, including for disabled providers and setup/recovery. See [provider secret protection](#doc-docs-provider-secret-binding) for file-backed credentials and encryption compatibility. Back up both keys and the database; no credential migration or rotation is required merely to upgrade. All provider options use the same runtime validation.

##### 15.1 LDAP / Active Directory — every UI field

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

**Identity preservation:** After upgrading, the database stores the effective stable directory ID in `ldap_directory_identity` (Flyway V8, available for H2/PostgreSQL/MySQL/MariaDB). Back it up along with `external_identities`. Changing connection URL or base DN no longer changes the issuer, provided the directory still returns the same absolute subject DN. Existing installations should leave `CLAMAV_IDENTITY_LDAP_DIRECTORY_ID` unset and let the first upgrade startup pin the historical issuer. Use the Configuration Center **Stable LDAP directory ID** field only on new installations before initial LDAP use. See [issue #44 upgrade procedures](#doc-docs-issue44-ldap-stable-directory-id).

**LDAP security:** Java's truststore must trust the LDAPS/StartTLS certificate **and its hostname must match**. Trusting a CA does not fix a mismatched SAN. The application rejects insecure plain LDAP without TLS. Login is by a distinct **Sign in with LDAP** form; successful bind alone is not proof group mapping is correct. Test a member of each role and a member of no role before deploying broadly. Explicit role mapping and nested-group resolution are essential. Existing local accounts remain independent from directory principals.

###### LDAP Docker Compose bootstrap alternative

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

##### 15.2 OIDC / Authentik / Keycloak — every UI field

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

##### 15.3 Provider precedence, identity separation, recovery

- Deployment identity fields take precedence over Configuration Center, then legacy saved authentication settings. All central identity changes are staged for restart; legacy saved rows remain a compatibility source and no longer have a separate UI writer. **Test connection** never saves.
- Explicit `CLAMAV_IDENTITY_LDAP_*` bootstrap variables override `SECURITY_LDAP_*` compatibility aliases. The OIDC compatibility bridge supports standard Spring client settings.
- A successful LDAP bind/OIDC discovery is **not** an authorization-mapping validation; login and group claims must still be exercised end-to-end.
- The system keeps local accounts for break-glass access and stores external identities separately; it does not store LDAP/OIDC passwords as local password hashes.
- Local form and HTTP Basic share an account-wide counter across IPs: five failed passwords within 15 minutes cause a 15-minute lockout. Basic requests return `429 login_locked` with `Retry-After`, including with a correct password during lockout. Successful authentication before lockout resets the counter. LDAP has an independent account budget. [See details and regression tests](#doc-docs-basic-auth-lockout).
- Login lockout and browser sessions are per application instance; there is no supported distributed identity/session cluster.

<a id="doc-docs-complete-user-guide-16-api-tokens-apiv1-legacy-api-scope-and-curl-examples"></a>

#### 16. API Tokens, `/api/v1`, legacy API, scope and curl examples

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

With nonempty roots, `jobs:read` shows PATH/WATCH jobs whose recorded canonical targets are inside those roots, plus uploads submitted by that same token. Lists, details, progress and pagination totals all apply this rule. `audit:read` is limited to events linked to visible jobs; unlinked administrative or missing-job events are hidden. Without roots, path submissions remain denied, while history reads retain endpoint-wide visibility. Administrator/session access is unchanged. See [the full policy and upgrade behavior](#doc-docs-token-path-scopes), including reissuing older credentials whose roots were stored as unresolved aliases. The token table displays effective stored roots.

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
unchanged. See [Issue 43 API migration](#doc-docs-issue43-legacy-api-parity).
OpenAPI source is `src/main/resources/openapi/clamav-v1.yaml`.

##### 16.1 API behavior and safety

`api.v1.scan-rate-limit-per-minute` defaults **30 per authenticated subject per 60-second window, per instance**; `api.v1.max-page-size` defaults **100**. Database health is independent of ClamD health; `health/live` is not proof the daemon works. ClamD health reports signature freshness based on configured database timezone/age threshold; invalid timestamps are UNKNOWN, not fabricated fresh. Expired/revoked tokens cease to authenticate. Login and scan limiter stores are bounded and expire idle state. Scan buckets use token/account identity after authentication and IP only for anonymous requests; local browser and Basic scans share one account budget. At capacity, live budgets remain and new keys are rejected until space is released. See [bounded throttling](#doc-docs-bounded-limiters) for settings, overload behavior and tests. API return values and error codes should be checked explicitly rather than assuming HTTP 200 on queued scan submission.

<a id="doc-docs-complete-user-guide-17-audit-log-and-accountability"></a>

#### 17. Audit Log and accountability

At `/admin/audit` review time-stamped scan, endpoint, token, user, authentication, settings, watch and administrative actions. The audit data is in **SQL**, separate from Prometheus counters. Audit text omits stored secret values, but can include operational identifiers/paths; restrict database and log access. There is no supported standalone archive/retention scheduler or full SIEM-export interface. Plan SQL retention and off-host backups according to your environment. The versioned `/api/v1/audit` needs `audit:read` or appropriate browser role.

<a id="doc-docs-complete-user-guide-18-monitoring-clients-prometheus-grafana-alerting-downloads"></a>

#### 18. Monitoring & clients — Prometheus, Grafana, alerting, downloads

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

<a id="doc-docs-complete-user-guide-19-configuration-mounted-clamdconf-freshclamconf-inspection-inheritance"></a>

#### 19. Configuration — mounted clamd.conf / freshclam.conf inspection & inheritance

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

<a id="doc-docs-complete-user-guide-20-exhaustive-deployment-configuration-variable-reference"></a>

#### 20. Exhaustive deployment & configuration variable reference

The reference below distinguishes Docker environment variables from property keys, JVM settings and client-specific options. Configuration Center now exposes the supported application catalogue with additional documented aliases; see [all central fields](#doc-docs-configuration-reference). Deployment values remain authoritative and read-only in the GUI.

##### 20.1 Core server, upload and storage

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

Configuration Center saves application settings into `conf/configuration-center.properties`; credential-bearing fields are encrypted using its matching key. Existing settings in `conf/clamav-web-client.properties` remain fallbacks until explicitly changed. Startup webhook policy can be configured centrally or with `CLAMAV_WEBHOOK_*`; see [Webhook resilience](#doc-docs-webhook-resilience). If you set `/scandir` but the Web UI container has no matching mount, scanning will fail. Docker service `image:`, `pull_policy:`, `ports:`, `volumes:`, `depends_on:` are Compose instructions, **not Java environment settings**.

##### 20.2 SQL and Flyway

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

##### 20.3 LDAP, OIDC and encryption

Bootstrap LDAP variables (all prefixed as shown):

`CLAMAV_IDENTITY_LDAP_ENABLED`, `CLAMAV_IDENTITY_LDAP_URL`, `CLAMAV_IDENTITY_LDAP_BASE_DN`, `CLAMAV_IDENTITY_LDAP_USER_SEARCH_BASE`, `CLAMAV_IDENTITY_LDAP_USER_SEARCH_FILTER`, `CLAMAV_IDENTITY_LDAP_GROUP_SEARCH_BASE`, `CLAMAV_IDENTITY_LDAP_GROUP_SEARCH_FILTER`, `CLAMAV_IDENTITY_LDAP_MANAGER_DN`, `CLAMAV_IDENTITY_LDAP_MANAGER_PASSWORD`, `CLAMAV_IDENTITY_LDAP_MANAGER_PASSWORD_FILE`, `CLAMAV_IDENTITY_LDAP_GROUP_MEMBER_ATTRIBUTE`, `CLAMAV_IDENTITY_LDAP_GROUP_NAME_ATTRIBUTE`, `CLAMAV_IDENTITY_LDAP_GROUPS_VIEWER`, `CLAMAV_IDENTITY_LDAP_GROUPS_OPERATOR`, `CLAMAV_IDENTITY_LDAP_GROUPS_ADMIN`, `CLAMAV_IDENTITY_LDAP_NESTED_GROUPS`, `CLAMAV_IDENTITY_LDAP_MAX_NESTED_DEPTH`, `CLAMAV_IDENTITY_LDAP_START_TLS`, `CLAMAV_IDENTITY_LDAP_POOLED`, `CLAMAV_IDENTITY_LDAP_REFERRALS`, `CLAMAV_IDENTITY_LDAP_CONNECT_TIMEOUT_MILLIS`, `CLAMAV_IDENTITY_LDAP_READ_TIMEOUT_MILLIS`.

LDAP defaults: disabled, `(uid={0})` user filter, `member` member attribute, `cn` group name, nested groups off, max depth 3, StartTLS off, pooled off, referrals ignored, timeout 5000ms. The `SECURITY_LDAP_ENABLED`, `SECURITY_LDAP_URL`, `SECURITY_LDAP_BASE_DN`, `SECURITY_LDAP_BIND_DN`, `SECURITY_LDAP_BIND_PASSWORD`, `SECURITY_LDAP_USER_SEARCH_BASE`, `SECURITY_LDAP_USER_SEARCH_FILTER`, `SECURITY_LDAP_GROUP_SEARCH_BASE`, `SECURITY_LDAP_GROUP_SEARCH_FILTER` compatibility names are aliases at bootstrap with lower precedence.

OIDC variables: `CLAMAV_IDENTITY_OIDC_ENABLED`, `CLAMAV_IDENTITY_OIDC_ISSUER`, `CLAMAV_IDENTITY_OIDC_CLIENT_ID`, `CLAMAV_IDENTITY_OIDC_CLIENT_SECRET`, `CLAMAV_IDENTITY_OIDC_CLIENT_SECRET_FILE`, `CLAMAV_IDENTITY_OIDC_SCOPES`, `CLAMAV_IDENTITY_OIDC_GROUPS_CLAIM`, `CLAMAV_IDENTITY_OIDC_GROUPS_VIEWER`, `CLAMAV_IDENTITY_OIDC_GROUPS_OPERATOR`, `CLAMAV_IDENTITY_OIDC_GROUPS_ADMIN`, `CLAMAV_IDENTITY_OIDC_BUTTON_LABEL`, `CLAMAV_IDENTITY_OIDC_LOGOUT_MODE`. Standard Spring aliases: `SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI`, `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_ID`, `_CLIENT_SECRET`, `_SCOPE` with their complete full prefix. The callback remains `/login/oauth2/code/clamav`.

Secret encryption bootstrap: `CLAMAV_AUTH_SETTINGS_KEY_FILE` (persistent raw key path) **or** `CLAMAV_AUTH_SETTINGS_KEY` (base64 of exactly 32 bytes). The app otherwise keeps `conf/auth-settings.key`. Deployment fields now override saved provider settings. Configuration Center credentials use the separate persistent `configuration-center.key`; retain both keys and their matching stored configuration. See [precedence and backups](#doc-docs-configuration-center).

##### 20.4 Metrics, Actuator, API behavior, daemon observer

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

##### 20.5 External REST scanner adapter — full set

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

##### 20.6 `clamctl` and MCP client-side environment (not Java Compose)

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

<a id="doc-docs-complete-user-guide-21-sql-migrations-upgrading-data-integrity-and-postgresql-legacy-oid"></a>

#### 21. SQL migrations, upgrading, data integrity and PostgreSQL legacy OID

**New empty DB:** Flyway applies vendor-specific V1, Java V2 reconciliation, V3 external identity and V4 authentication settings migrations; Hibernate uses **`ddl-auto=validate`**. **Populated old DB:** inventory and clone first; the migration cannot safely guess an arbitrary pre-Flyway schema.

Recommended upgrade checklist:

1. Record running image tag and **digest**, current Compose and application version, JDBC URL/DB engine, mount paths and known healthy login.
2. Stop writers for consistent H2 backup; copy entire `./data` and `./conf` including `auth-settings.key` and any `integrations.properties`. For PostgreSQL take a consistent **`pg_dump -Fc`** of app DB in addition to mounts. Protect backups from exposure.
3. Restore a staging clone and test the exact new image/migration there. Inventory `app_users`, `app_user_roles`, `clamd_endpoints`, `scan_jobs`, `audit_events`, `watched_directories`, `processed_files`, and later `api_credentials`, `external_identities`, authentication settings.
4. Check for `flyway_schema_history` before any baseline. If **legacy populated** schema has no Flyway history and you have verified it matches V1, follow the guarded [Phase 2 database migration guide](#doc-docs-phase2-database-portability). Only on a **restored clone** consider one-time `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true`, then return it to `false`. Do not apply indiscriminately to unrecognized schemas.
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

<a id="doc-docs-complete-user-guide-22-reverse-proxy-certificates-secrets-and-network-security"></a>

#### 22. Reverse proxy, certificates, secrets and network security

##### 22.1 Safe HTTPS recognition behind a proxy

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
[the complete proxy settings, migration and examples](#doc-docs-reverse-proxy-tls).

A `403 tls_required` behind a TLS proxy means native forwarding is not enabled,
the actual socket peer is not allowlisted, or the proxy is not sending an HTTPS
scheme. Token validity, scopes and revocation remain enforced.

##### 22.2 Nginx and network configuration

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

<a id="doc-docs-complete-user-guide-23-clamctl-cli-installation-commands-and-exit-codes"></a>

#### 23. `clamctl` CLI — installation, commands and exit codes

Download the executable for your platform from [v2.1.1](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.1) and [verify the signed CLI checksums](#doc-docs-issue54-cli-quality-signed-release) before installation. Linux, macOS and Windows builds are available for AMD64 and ARM64.

The full-source ZIP includes the Go source. To build your own executable for macOS on Apple Silicon, start in the extracted project root with [Go installed](#doc-cli-readme).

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

<a id="doc-docs-complete-user-guide-24-mcp-assistant-facing-tools-resources-and-deployment"></a>

#### 24. MCP — assistant-facing tools, resources and deployment

MCP is provided by the **separate `clamctl` executable**, not by a listening endpoint automatically enabled in the Java Web UI. Install/configure the CLI's HTTPS server and a least-privilege `/api/v1` Bearer token, then configure an MCP client to launch **stdio**:

```bash
clamctl mcp serve --upload-root /srv/artifacts
```

Use absolute allowlisted **MCP-host** upload roots; they restrict which files the assistant may send. MCP server-path tools are different: their input path is a **Web UI/ClamD server** path subject to Admin allowed roots and token path-root restrictions.

**Five exposed tools:** `clamav_scan_file` (MCP-host upload), `clamav_scan_path` (server-side scan), `clamav_get_job` (inspect result/progress), `clamav_check_health` (reachability/readiness), `clamav_list_endpoints`. **Three resources:** `clamav://stats`, `clamav://jobs/recent`, `clamav://audit/recent`. Token scopes determine which each can access. Example client JSON configurations are in `examples/mcp/stdio.json` and `examples/mcp/vscode.json`; update binary location, server CA, root and token credentials.

**Optional Streamable HTTP:** launch `clamctl mcp serve --transport http ...` (see [ClamAV Web UI MCP server](#doc-docs-mcp) for exact flags) with a separate 32+ character bridge token, **loopback-only listener** and Origin restrictions. Use a same-host TLS gateway if remote assistants must reach that bridge; do **not** bind to public `0.0.0.0`. The HTTP bridge token is distinct from the API Bearer token used to contact Web UI. Default local upload limit is about 100 MiB and operations have bounded waits/timeouts; adjust safely. There is no embedded OAuth MCP authorization server, old SSE transport or subscription feed. Closing an assistant connection does not automatically cancel an accepted server scan.

**Safe MCP rollout:** limit token scopes and endpoint IDs, limit path roots and upload roots, start read-only health/list endpoints tests, then test scan on harmless files, and audit every machine action. See [ClamAV Web UI MCP server](#doc-docs-mcp) for full stdio/HTTP configs, tool arguments, return fields and diagnostics.

<a id="doc-docs-complete-user-guide-25-end-to-end-verification-and-eicar-detection"></a>

#### 25. End-to-end verification and EICAR detection

For the non-root, reverse-proxy HTTPS and webhook changes, start with
[the dedicated upgrade verification guide](#doc-docs-update-and-verify). It includes
expected HTTP statuses, local CA handling and focused timeout/address-policy tests.

Run through the checks after install or upgrade:

1. **Containers:** `docker compose ps`; `docker compose logs --tail=100 clamav-web-client`; verify `clamav-server` is started, reachable and has current signatures.
2. **Login:** generated admin password is usable; rotate it; test local recovery plus one low-privilege account.
3. **Daemon:** Main PING/VERSION/STATS, ClamdTop Connect and endpoint selection all function. For a remote ClamD test network reachability from **inside the Java container**.
4. **Simple scan:** Upload a small harmless file; verify accepted job, `FINISHED` + `OK`, timestamps, one audit entry.
5. **EICAR:** Use the standard **harmless EICAR antivirus test string** to validate detection; never execute it as code. Follow [`scripts/smoke-eicar.sh`](scripts/smoke-eicar.sh) or [Home-lab setup and acceptance tests](#doc-docs-home-lab-testing) in a test environment. Expect `VIRUS_FOUND`, signature, audit and optional webhook. Avoid putting EICAR in watched production directories accidentally.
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

<a id="doc-docs-complete-user-guide-26-troubleshooting-by-symptom"></a>

#### 26. Troubleshooting by symptom

| Symptom | Most likely investigation / fix |
|---|---|
| Nginx `502` and `conf/integrations.properties: Operation not permitted` | Backend startup failed while setting owner-only permissions; migrate existing `conf`/`data` ownership to UID/GID 10001. `writable=true` alone does not prove ownership. See [Non-root container runtime](#doc-docs-non-root-container) |
| curl error 60 with a local/self-signed HTTPS certificate | Trust the correct local CA/server certificate using `--cacert` and match the URL to its SAN; public DNS is not required. See [Update to ClamAV Web UI 2.1.1 and verify the deployment](#doc-docs-update-and-verify) |
| Login page loops or SSO redirect wrong | Check HTTPS hostname, trusted proxy headers (`SERVER_FORWARD_HEADERS_STRATEGY`), exact OIDC `/login/oauth2/code/clamav` callback |
| `403 tls_required` for Bearer tokens behind HTTPS proxy | Explicitly select `native`, allowlist the actual proxy peer, and verify the proxy sends HTTPS scheme and blocks direct backend access; see Section 22.1 |
| Cannot log in as `admin` | Check persistent H2/SQL database, use actual bootstrap file for *new DB only*, local account status. Do not delete database to reinitialize |
| Web UI starts but cannot scan | Check endpoint Enabled, ClamD host/port **from inside container**, daemon signatures, SQL readiness and policy |
| ClamdTop black/blank or Connect fails | WebSocket `/ws/clamdtop` upgrade, proxy timeouts, native binary availability in image, daemon network/socket permissions |
| ClamdTop shows stream instead of path | INSTREAM mode or fallback; for filenames use native path command plus **identical absolute mounts** across UI and ClamD |
| `Can't access file`/path rejected | `/scandir` not mounted on UI or ClamD, mount is different absolute path, `app.allowedScanRoots`, permissions/symlink, inherited `ExcludePath` |
| File too large | Proxy limit, Spring multipart ceiling, `app.upload.maxBytes`, ClamD `StreamMaxLength`/`MaxFileSize`/`MaxScanSize`, available disk |
| Jobs persist after client timeout | Expected asynchronous behavior; query job ID before retry, `--wait` needs jobs:read |
| Watch sends no jobs | `app.watch.enabled`, watched row/endpoint Enabled, allowed mount, unchanged mtime/size, configured poll interval, watcher WARN logs and QUEUED job reconciliation; see [watcher recovery](#doc-docs-watcher-reliability) |
| `VIRUS_FOUND` but no quarantine file | Disabled quarantine, read-only original source, directory permission, recorded evidence not proof of filesystem move |
| REST monitor unconfigured/unavailable | `CLAMAV_REST_URL` points to missing/non-compatible external scanner, wrong API key/path, upstream connectivity |
| Webhook doesn't arrive | Direct vs upstream REST webhook, address policy/private receiver opt-in, timeout or queue-drop warnings, receiver status; see [Webhook delivery resilience and address policy — issue #12](#doc-docs-webhook-resilience); no durable retry queue |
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

<a id="doc-docs-complete-user-guide-27-operational-security-checklist"></a>

#### 27. Operational security checklist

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

<a id="doc-docs-complete-user-guide-28-further-reference-inside-the-repository"></a>

#### 28. Further reference inside the repository

This guide deliberately consolidates the complete deployment and user workflow. Source details and validation transcripts for advanced audits still exist:

| File | Topic |
|---|---|
| [Dependency security revision 1 — 30 October 2026](#doc-docs-security-dependency-update) | Security.1 Spring Boot 4 upgrade, vulnerability and verification notes |
| [Phase 1: Stable, secure /api/v1 + scoped API tokens](#doc-docs-phase1-api-security) | Token authorization, API contract and security tests |
| [Phase 2: Database portability (feature request #5)](#doc-docs-phase2-database-portability) | Flyway baseline, legacy PostgreSQL OID handling and rollback |
| [Phase 3 — LDAP / Active Directory and OIDC authentication](#doc-docs-phase3-enterprise-identity) | LDAP/OIDC design and validation matrix |
| [ClamAV Web UI 2.0.0 — Phase 3.1 Authentication Management](#doc-docs-phase31-auth-management) | UI-managed auth persistence and controls |
| [Mounted ClamAV configuration synchronization — v2.1.1](#doc-docs-daemon-configuration-sync) | Detailed clamd/freshclam inheritance and precedence |
| [Phase 4 — Operations: Prometheus, Grafana and ClamD configuration observer](#doc-docs-phase4-operations) | Daemon metrics and config observer architecture |
| [Home-lab setup and acceptance tests](#doc-docs-home-lab-testing) | Operator acceptance checklist and lab scenarios |
| [ClamAV Web UI MCP server](#doc-docs-mcp) | MCP implementation, tools, resources, Streamable HTTP setup |
| [clamctl — ClamAV Web UI CLI (version inherited from root pom.xml)](#doc-cli-readme) | Every CLI command, flag, installation and exit behavior |
| [`dashboards/`](dashboards/) | Grafana JSON, Prometheus job example, alert YAML |
| [`examples/mcp/`](examples/mcp/) | MCP client JSON configurations |
| [`examples/home-lab/`](examples/home-lab/) | Prometheus/Grafana lab Compose |
| [`src/main/resources/openapi/clamav-v1.yaml`](src/main/resources/openapi/clamav-v1.yaml) | Machine-readable REST API specification |
| [`conf/clamav-web-client.properties.example`](conf/clamav-web-client.properties.example) | Initial persisted application setting keys |

**Maintenance rule:** If the code changes, validate the feature and update this guide (plus the relevant example) in the same commit. Do not present staged or unverified runtime behavior as completed deployment validation.


For VIEWER privacy, the native ClamdTop terminal and scan path details now require OPERATOR/ADMIN. VIEWER sees a sanitized health summary on `/clamdtop`, `/main` and `/api/clamdtop`. See [Issue #39 — Viewer privacy and authenticated webhooks](#doc-docs-issue39-viewer-webhook-security) for all settings, signature verification, the fail-closed webhook migration, and examples.
<!-- END: docs/COMPLETE_USER_GUIDE.md -->

<a id="doc-docs-home-lab-testing"></a>
<!-- BEGIN: docs/HOME_LAB_TESTING.md -->
### ClamAV Web UI: home-lab setup and acceptance tests

> **Current v2.1.1 configuration:** global application fields are edited only in Configuration Center. Former Settings/Authentication bookmarks redirect there; old provider, metrics and observer write routes are retired. Use Test connection, Review changes and Apply; restart provider changes when indicated. Diagnostic/client pages remain read-only. Earlier form behavior described below is historical. See [the consolidation audit](https://github.com/Kosztyk/clamv-webui/blob/main/DOCUMENTATION.md#doc-docs-configuration-consolidation) and [current setup](https://github.com/Kosztyk/clamv-webui/blob/main/DOCUMENTATION.md#doc-docs-configuration-center).

These tests use your existing LDAP login and PostgreSQL deployment. They do not
replace the database, change Flyway history, delete volumes or require real
malware. Keep your working Compose file and the existing `conf` and `data`
mounts. Perform configuration-policy experiments on a lab endpoint or during a
maintenance window, because inheritance can change the default endpoint's limits.

#### 1. What is configured where?

| Feature | Where to configure it | When it applies |
|---|---|---|
| LDAP / OIDC | Administration → Authentication | New sign-ins after Save; test before enabling |
| PostgreSQL | Your deployment's `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | Recreate the Web UI container; keep the same DB and volumes |
| Scan roots, upload limits, quarantine, webhooks | Administration → Settings | Scan policy is read for new work; storage/concurrency changes can require restart |
| ClamD addresses and enabled state | Administration → Endpoints | New requests/jobs use the selected endpoint |
| Prometheus export and scrape token | Administration → Monitoring & clients | Immediately after Save; no restart |
| Grafana dashboard / Prometheus server | Separate Grafana and Prometheus services | Import the provided JSON; configure a scrape job |
| File observation, inspection/inheritance mode, poll interval | Administration → Configuration | After Save; no daemon restart is performed |
| Paths to clamd.conf / freshclam.conf | Read-only container mounts plus `CLAMAV_CONFIG_PATH` / `FRESHCLAM_CONFIG_PATH` | Recreate the Web UI container after changing mounts/environment |
| CLI | Install `clamctl` on your Mac/Linux/Windows machine; configure its server and API token | Each command |
| MCP | Start `clamctl mcp serve` on the host with the artifacts | While that separate process runs; revoke its API token to block API access |
| API token scopes / expiry / revocation | Administration → API Tokens | Checked on API requests |
| Watch directories | Administration → Watch Directories plus the global switch in Settings | Next watcher cycle |

A browser cannot create a Docker mount, restart a process on your laptop or
replace a running datasource pool. Those settings are identified as deployment
or client setup, rather than controls that pretend to apply immediately.
UI-managed monitoring and observation settings are per Web UI instance, saved
in `conf/integrations.properties`. They survive container recreation when the
conf volume is retained. Use the page's **Use container defaults** button to
remove that feature's UI override. Prometheus stores only a hash of a token
saved through this UI. Keep the conf volume private and backed up.

#### 2. Establish a baseline before changing anything

1. Sign in with your existing LDAP administrator. Open Dashboard and Endpoint
   Health. Record the endpoint ID/name, ClamD version, definition time and
   connectivity. The web application and database should be UP, and ClamD should
   be UP with a plausible definition timestamp.
2. Verify that a known local recovery administrator still signs in from a
   separate private browser window. LDAP need not be disabled to test this.
3. Check PostgreSQL persistence: submit one harmless clean scan and note its job
   ID. Recreate **only the Web UI service**, using your current Compose:

   ```bash
   docker compose up -d --no-deps --force-recreate clamav-web-client
   ```

   Sign in again and find that same job ID. Its continued presence verifies
   persistence from the application's point of view. For a direct database
   check, connect to your existing `appdb` database with your usual PostgreSQL
   client and run only these read-only queries:

   ```sql
   SELECT current_database(), current_user;
   SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;
   SELECT id, status, verdict FROM scan_jobs ORDER BY submitted_at DESC LIMIT 5;
   ```

   Do not run `clean`, `DROP`, or turn on `baseline-on-migrate` as a test.
4. Visit every administration link in light and dark mode. Each should have the
   same icon space, title treatment and selected-state indicator. Open
   Configuration, type a different polling interval, then wait 35 seconds: the
   unsaved form value should remain. Read-only telemetry can refresh independently.

#### 3. Prepare a scoped API token and trusted URL

After signing in with LDAP/OIDC, use Administration → API Tokens. Create a
temporary token labelled `home-lab-test`, expiry one or two hours, with:

```text
health:read  endpoints:read  jobs:read  scan:upload  scan:path  audit:read
```

Restrict endpoint IDs to the actual lab endpoint. For `scan:path`, set an
explicit allowed root, for example `/scandir/clamav-lab`; it must also be allowed
in the application settings and be readable by the daemon. Do not grant a broad
root such as `/`. Copy the token to a private file on your test machine:

```bash
umask 077
mkdir -p "$HOME/clamav-lab"
cd "$HOME/clamav-lab"
read -r -s -p 'Paste the temporary API token: ' CLAMAV_LAB_TOKEN
printf '\n'
printf '%s' "$CLAMAV_LAB_TOKEN" > api.token
unset CLAMAV_LAB_TOKEN
```

These examples use Bash. Choose your actual trusted HTTPS UI URL:

```bash
export CLAMAV_SERVER='https://YOUR_WEB_UI_HOST'
```

For a private CA, copy its **public CA certificate**, not its private key, and
set `CLAMAV_CA_FILE=/absolute/path/lab-ca.crt`. The hostname must match the server
certificate. If the OS already trusts the issuing CA, omit that variable.
Do not bypass certificate checks. A 401 from Nginx can mean the proxy is
requiring another login before the request reaches the application; check its
route configuration and preserve the Bearer Authorization header.

The API token, Prometheus scrape token and optional MCP HTTP token are three
different credentials. LDAP/OIDC passwords are not needed for these tests.

#### 4. Install and test the CLI

Choose your OS and CPU from the [v2.1.1 release](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.1) and [verify the CLI signature and checksums](https://github.com/Kosztyk/clamv-webui/blob/main/DOCUMENTATION.md#doc-docs-issue54-cli-quality-signed-release). Alternatively, from the extracted source root run `(cd cli && go run ./tools/build.go)` with the [Go toolchain](https://github.com/Kosztyk/clamv-webui/blob/main/DOCUMENTATION.md#doc-cli-readme) to create the `cli/dist` binaries and local `SHA256SUMS`. For Linux or macOS, use the path to your chosen executable below.

```bash
chmod +x /PATH/TO/clamctl
export PATH='/PATH/TO/EXECUTABLE_DIRECTORY:'"$PATH"
clamctl --version
clamctl config set-server "$CLAMAV_SERVER"
clamctl login --token-stdin < "$HOME/clamav-lab/api.token"
clamctl status --json
clamctl endpoints list
clamctl jobs list --limit 5 --json
clamctl audit list --limit 5
```

Expected: version 2.1.1, the authorized endpoint list, connectivity UP, definition
timestamp/version, thread counts, queue and pool memory when supported by your
daemon. Unknown values are not evidence of zero use. CLI Basic authentication is
local account authentication; LDAP/OIDC browser users should use an API token.

Create and scan a harmless text file:

```bash
printf 'ClamAV clean home-lab check\n' > "$HOME/clamav-lab/clean.txt"
clamctl scan upload "$HOME/clamav-lab/clean.txt" --wait --json
```

Expected: `status: FINISHED`, `verdict: OK`, a job ID and execution duration.
Then use that actual ID:

```bash
clamctl jobs get JOB_ID --json
clamctl jobs watch JOB_ID --json
```

The watcher reports job state, not raw ClamD logs or a byte-level progress
percentage. `scan upload --wait` returns exit 0 for clean, 3 for malware found,
1 for a scan/API error, 4 for timeout. An accepted scan continues after the CLI
or MCP wait is cancelled.

If an upload finishes with ERROR and the administrator's server log says that a
path-based upload scan failed, check whether ClamD can read the Web UI's upload
directory at the same absolute path. For a remote ClamD without shared upload
storage, set `CLAMAV_UPLOAD_PATH_SCAN_ENABLED=false` in your deployment and
recreate the Web UI to use INSTREAM instead. Keep path scanning only where the
daemon actually sees the selected server path.

#### 5. Harmless positive detection with EICAR

Use the official anti-malware test file, never execute it:

```bash
cd "$HOME/clamav-lab"
curl --fail --location --output eicar.txt https://secure.eicar.org/eicar.com.txt
CLAMAV_LAB_RESULT=0
clamctl scan upload ./eicar.txt --wait --json || CLAMAV_LAB_RESULT=$?
printf 'CLI exit code: %s\n' "$CLAMAV_LAB_RESULT"
```

Expected: exit 3, verdict VIRUS_FOUND, a signature containing EICAR, and a
duration. Check the same job in the Web UI. Local endpoint protection may block
the download before ClamAV sees it; that is a local detection, not proof that
the Web UI scan ran. Do not disable endpoint protection to force the download.
Download the file only into the isolated lab directory on a suitable test host.

For quarantine, enable it under Settings only if you intend to retain detected
lab files. Upload scans affect the server's uploaded copy; the local original
on your Mac is not removed by the CLI. `RECORDED` means a quarantine location
was recorded. `NOT_RECORDED` can mean quarantine was disabled. `UNKNOWN` for
some PATH/WATCH history does not prove that no file was quarantined.

#### 6. Prometheus: enable, authenticate and verify counters

Open Monitoring & clients. Select **Generate new token & enable**, copy the
one-time scrape token to a private `metrics.token` file, and keep the API token
file separate. Set its value in the test shell without printing it:

```bash
export CLAMAV_METRICS_TOKEN="$(cat "$HOME/clamav-lab/metrics.token")"
curl --fail --cacert /path/to/lab-ca.crt \
  -H "Authorization: Bearer $CLAMAV_METRICS_TOKEN" \
  "$CLAMAV_SERVER/actuator/prometheus" > "$HOME/clamav-lab/metrics.txt"
rg 'clamav_(scans_total|viruses_detected_total|queue_items|threads_live|database_timestamp)' \
  "$HOME/clamav-lab/metrics.txt"
```

Omit `--cacert` only when your system already trusts the CA. Without `rg`, use
`grep -E`. Expect Prometheus text and canonical names. Scan counters are created
after their first corresponding scan and reset when the application restarts.
Run a clean and EICAR scan while scraping and compare subsequent samples. Expect
`type="upload"`, `verdict="ok"` / `verdict="virus_found"` and an EICAR signature.
Histogram metrics use suffixes `_bucket`, `_count`, `_sum`.

Negative checks:

- An unsigned request, an API token, and a browser login without the scrape token
  should not grant scraping. The application responds 403 to a bad scrape token.
- Turn **Allow Prometheus scrapes** off and Save. The same scrape token must now
  fail immediately. Turn it on with the replacement field blank: it should work.
- Generate a replacement token. The old token must fail and the new token work.
- Recreate the Web UI container with the existing conf volume. The saved control
  and token remain active. Existing API tokens should still work independently.

If the proxy returns 404, ensure that it routes this exact endpoint. If using a
separate management port, protect and route that listener too. Do not broadly
expose all `/actuator/**` routes. A 403 after reaching the application is distinct
from a reverse proxy's 401.

#### 7. Optional lab Prometheus and Grafana

Copy `examples/home-lab/monitoring.compose.yml` and `prometheus.yml` into a new
lab directory on a Docker host. Create its private `metrics.token`, copy the
public issuing CA to `lab-ca.crt`, and edit the Prometheus target to your real
HTTPS hostname and port. That hostname must resolve from the Prometheus
container and match the certificate. For a publicly trusted CA, remove the
`tls_config.ca_file` entry and CA mount rather than disabling TLS verification.

Prometheus runs as its own container user: make the mounted token file readable
to that user using a specific group/ACL or a root-owned secrets directory. The
example mounts the token read-only and runs the lab Prometheus
process as your current UID/GID. Do not make real credentials world-readable.

```bash
export CLAMAV_LAB_UID="$(id -u)"
export CLAMAV_LAB_GID="$(id -g)"
read -r -s -p 'Choose a lab Grafana admin password: ' GRAFANA_ADMIN_PASSWORD
printf '\n'
export GRAFANA_ADMIN_PASSWORD
docker compose -f monitoring.compose.yml config --quiet
docker compose -f monitoring.compose.yml up -d
```

The lab example binds Prometheus at `127.0.0.1:9090` and Grafana at
`127.0.0.1:3001`. From your Mac, tunnel these ports if Docker is on your server:

```bash
ssh -L 9090:127.0.0.1:9090 -L 3001:127.0.0.1:3001 YOUR_SSH_USER@YOUR_SERVER
```

Open http://127.0.0.1:9090/targets: the `clamav-webui` target should be UP. Query:

```promql
up{job="clamav-webui"}
sum(rate(clamav_scans_total[5m]))
sum by (verdict) (increase(clamav_scans_total[15m]))
sum by (signature) (increase(clamav_viruses_detected_total[15m]))
clamav_queue_items
clamav_threads_busy / clamav_threads_max
time() - clamav_database_timestamp
```

For `increase`/`rate`, scrape at least twice before generating test scans and
leave it running for several minutes. An instant value of one counter is not
the same as an increase observed over a time window.

Open Grafana at http://127.0.0.1:3001, sign in as `admin` with your chosen lab
password. Add a Prometheus data source with URL `http://prometheus:9090`. Download
the dashboard from Monitoring & clients, import its JSON and select that data
source and job. Expect scan-rate/verdict panels, signatures after a positive
scan, thread/queue panels and database freshness. `slot` 0–11 identifies a
bounded telemetry slot; Configuration maps slots to endpoint names.

The provided alert rules are examples, not automatic notifications. To evaluate
them, copy `dashboards/clamav-alerts.yml` as `clamav-alerts.yml` alongside the lab
Compose file, mount it read-only into Prometheus and add its path to `rule_files`.
Alertmanager/receivers must be configured separately for actual notifications.
Do not stop the production daemon to create an alert. Use a separate disabled or
unreachable lab endpoint and confirm unavailable telemetry is not shown as zero.

#### 8. Test MCP with your assistant or the supplied protocol checker

Use the same private CLI configuration/API token. For Claude Desktop/Cursor,
adapt `examples/mcp/stdio.json`: set the real absolute `clamctl` path, private CLI
configuration path and upload root. Start/reload that server in the MCP client.
Expect five tools and three resources. Try these tool calls with real paths/IDs:

| Call | Expected |
|---|---|
| `clamav_check_health` with `{}` | ClamD status, definition timestamp, threads and queue |
| `clamav_list_endpoints` with `{}` | Only authorized endpoints |
| `clamav_scan_file` with `{"file_path":"/ABSOLUTE/clamav-lab/clean.txt"}` | FINISHED / OK, signature list empty, duration |
| `clamav_scan_file` with the EICAR file path | VIRUS_FOUND, EICAR signature, duration |
| `clamav_get_job` with `{"job_id":"ACTUAL_ID"}` | Same verdict, recorded quarantine status, safe error details if ERROR |
| `clamav_scan_path` with `{"path":"/scandir/clamav-lab"}` | Job ID and ACCEPTED; then poll get_job |
| Read `clamav://stats` | Safe live statistics |
| Read `clamav://jobs/recent` | Up to 20 authorized recent jobs |
| Read `clamav://audit/recent` | Up to 20 authorized security events |

`scan_file` reads a file on the MCP process host. `scan_path` reads the
Web UI/ClamD host. These are different machines unless deliberately co-located.
Never ask the assistant to execute EICAR or a suspicious artifact.

For a reproducible stdio protocol test without an AI subscription, run the
provided Python 3 checker from the full source root:

```bash
python3 scripts/home-lab-mcp-test.py \
  --clamctl /absolute/path/clamctl \
  --upload-root "$HOME/clamav-lab"
```

It checks initialization, discovery, health, endpoints, a clean streamed upload,
get_job, all resources and rejection of an outside-root file. To include a
positive detection and an authorized server path scan, explicitly add:

```bash
python3 scripts/home-lab-mcp-test.py \
  --clamctl /absolute/path/clamctl --upload-root "$HOME/clamav-lab" \
  --eicar-file "$HOME/clamav-lab/eicar.txt" \
  --server-path /scandir/clamav-lab
```

Optional HTTP MCP: start with `--transport http`, a literal loopback listener and
`--http-token-file` containing a different random token. Verify unauthenticated
HTTP requests fail and a client with that HTTP token can discover/call tools.
Put a TLS proxy in front for remote access. Static Bearer headers are supported;
hosted clients requiring OAuth need a compatible gateway. See [ClamAV Web UI MCP server](https://github.com/Kosztyk/clamv-webui/blob/main/DOCUMENTATION.md#doc-docs-mcp).

#### 9. Understand and test the Configuration page

The page now has three levels:

1. **Live overview:** what ClamD actually reported. Available Yes, a recent
   sample, definitions that continue updating, queue returning toward zero,
   and busy threads below max most of the time are healthy signs. Brief queue
   spikes are normal. Unknown means unavailable, not zero.
2. **Effective daemon scan policy:** extra limits/exclusions that the Web UI
   inherited for the endpoint named `default`. Limits are in bytes. This does
   not prove that ClamD itself reloaded its configuration.
3. **Advanced sections:** raw daemon output, file directives and precedence for
   troubleshooting. Credentials such as freshclam proxy passwords are redacted.

For a remote daemon without shared files, **Not mounted** is normal. Endpoint
Health, scanning, CLI, MCP and Prometheus do not require mounted configuration.

For a controlled inheritance test, mount a dedicated lab configuration directory
read-only into the Web UI. Start in inspection-only mode. First use a copy of
your real clamd.conf so you do not accidentally redirect the default connection.
In your existing Web UI Compose service add, adjusting the host directory:

```yaml
environment:
  CLAMAV_CONFIG_PATH: /daemon-config/clamd.conf
  FRESHCLAM_CONFIG_PATH: /daemon-config/freshclam.conf
  CLAMAV_CONFIG_DISCOVERY_ENABLED: 'false'
volumes:
  - /YOUR/LAB/CONFIG:/daemon-config:ro
```

Recreate only the Web UI service and inspect Configuration. Verify LOADED and
the paths. Change a harmless directive in the copied file, wait one polling
interval and verify the new value appears. This changes the observed file only,
not the running daemon. Included files must remain within the mounted directory.

To test policy inheritance, use a lab default endpoint and enable inheritance in
the UI. Keep its TCP settings pointed at the correct lab daemon. If CLAMAV_HOST
or CLAMAV_PORT is explicitly set in Compose, it keeps control of the connection;
file-based size limits/exclusions can still apply. Otherwise file discovery can
change the default endpoint address. LocalSocket takes priority over TCP and
requires an actual mounted socket; do not select one reachable only on another
host.

Set `StreamMaxLength 1M` in the copied lab clamd.conf. Upload a 2 MiB harmless
file:

```bash
python3 - <<'PY'
from pathlib import Path
Path.home().joinpath('clamav-lab/two-mib.txt').write_bytes(b'A' * (2 * 1024 * 1024))
PY
clamctl scan upload "$HOME/clamav-lab/two-mib.txt" --wait --json
```

Expected: the application rejects it under the inherited limit. The effective
policy shows 1,048,576 bytes. Disable inheritance: the normal application upload
limit applies again, but the real ClamD can still enforce its own stream limit.
Do not conclude that disabling a Web UI limit disables the daemon's limit.

For last-known-good handling, with inheritance active change the copied value
to `StreamMaxLength invalid`. Expect a warning and retention of the last valid
policy. Restore a valid value. A bad file on initial startup, with no valid
previous policy, pauses managed-default scanning until corrected. For exclusions,
add `ExcludePath \.skip$` and test a small lab directory with both a `.skip`
file and a normal file. All-excluded must not become a fabricated clean result.

Pause observation and save: expect PAUSED. Polling controls change the Web UI's
behavior only; they do not stop ClamD, freshclam, scans, metrics or PostgreSQL.
Restore your original observation mode and test configuration when finished.

#### 10. Permissions, revocation and cleanup

- Sign in as a VIEWER/OPERATOR: admin pages, integration settings and downloads
  must be forbidden. Repeat with ADMIN: they should work.
- Create a health-only API token: status should work, scan/audit should be denied.
- For an endpoint-restricted token, attempt an unlisted endpoint ID: denied.
- Call MCP scan_file with a real file outside the configured upload root: denied.
- Revoke the temporary API token in the UI while clamctl/MCP are configured with
  it. Their next API request must fail. Existing accepted jobs can still finish.
- CLI logout removes saved credentials but does not revoke the server token.
- Stop only the optional lab monitoring stack using its specific Compose file:
  `docker compose -f monitoring.compose.yml down`. Keep production services intact.
- Delete only the lab fixture files you created. Restore any changed default
  endpoint policy. Remove test tokens, and unset API/metrics secret shell variables.

Record each test's job ID, time, expected/actual verdict, CLI exit code and any
error. Logs and screenshots should omit passwords and tokens.

Reference: [EICAR test file](https://www.eicar.org/download-anti-malware-testfile/),
[Prometheus configuration](https://prometheus.io/docs/prometheus/latest/configuration/configuration/),
and the project [Official CLI — clamctl v2.1.1](https://github.com/Kosztyk/clamv-webui/blob/main/DOCUMENTATION.md#doc-docs-cli), [ClamAV Web UI MCP server](https://github.com/Kosztyk/clamv-webui/blob/main/DOCUMENTATION.md#doc-docs-mcp), [Prometheus / Grafana metric contract (issue #7)](https://github.com/Kosztyk/clamv-webui/blob/main/DOCUMENTATION.md#doc-docs-prometheus-grafana-metrics).
<!-- END: docs/HOME_LAB_TESTING.md -->

<a id="doc-src-main-resources-admin-home-lab-testing"></a>
<!-- BEGIN: src/main/resources/admin/home-lab-testing.md -->
### Home-lab download

The Integrations page provides the [same lab guide](#doc-docs-home-lab-testing) as a Markdown download. The build extracts the current instructions from this manual, including the versioned CLI download links.
<!-- END: src/main/resources/admin/home-lab-testing.md -->

[Back to contents](#contents)

<a id="topic-installation-and-upgrades"></a>

## Installation and upgrades

- [Build and deploy ClamAV Web UI v2.1.1](#doc-server-deployment)
- [Update to ClamAV Web UI 2.1.1 and verify the deployment](#doc-docs-update-and-verify)
- [ClamAV Web UI 2.1.1 upgrade and verification](#doc-docs-release-notes-v2-1-1)
- [Building the Web UI container](#doc-docs-docker-build)
- [Non-root container runtime](#doc-docs-non-root-container)
- [Bundled ClamD isolation — issue #15](#doc-docs-clamd-isolation)
- [ClamAV Web UI — secure upload scanning deployment](#doc-docs-production-scanning)
- [Reported deployment validation](#doc-docs-field-validation)
- [Deployment and verification index](#doc-docs-readme)

<a id="doc-server-deployment"></a>
<!-- BEGIN: SERVER_DEPLOYMENT.md -->
### Build and deploy ClamAV Web UI v2.1.1

The [v2.1.1 release](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.1) full-source ZIP includes the Java application, templates, static assets, database migrations, monitoring dashboards, [CLI/MCP source](#doc-cli-readme) and documentation. The JAR and platform binaries are separate build artifacts. Building from an extracted ZIP still requires access to the build dependencies and container images.

Use a new directory for the source. Keep a live deployment's Compose file, settings and data separate. For a first installation on Linux amd64, follow [the quick start](README.md#quick-start-with-the-bundled-scanner). For an existing installation, see [Update and verify](#doc-docs-update-and-verify) for the upgrade procedure and local HTTPS tests.

#### Configuration methods

Use [the minimum named-volume Compose](docker-compose.minimal.yaml) for GUI-managed application settings, or [the Compose environment example](docker-compose.environment.yaml) for deployment-managed core connections. Both are explained with first-run recovery-token and login steps in [README](README.md#configure-the-app-with-configuration-center). Existing deployments should retain their original mounts and SQL connection. To publish source, use [the included GitHub script and guide](#doc-docs-publishing).

#### Normal Docker build

Extract the full ZIP and build from the extracted application directory:

```bash
unzip clamav-webui-v2.1.1-full-source.zip
cd clamav-webui-v2.1.1
sha256sum -c SOURCE_MANIFEST.sha256
docker build --pull -t clamav-web-client:2.1.1-local .
```

Docker builds the JAR and runs Maven verification in the build stage. The
runtime image includes native ClamdTop and its PTY helper. Host Java, Maven,
Node and Go are not required for this Web UI build.

The resulting image already includes:

- **Configuration Center:** seven categorized tabs, conditional inputs, deployment locks, encrypted persistence, reviewed changes and protected setup/recovery before database initialization.

- **Non-root runtime:** `USER 10001:10001`; writable image-owned `/app/data`
  and `/app/conf`; a root-owned, read-only application JAR.
- **Forwarded-header protection (issue #13):** the packaged default is
  `server.forward-headers-strategy=${SERVER_FORWARD_HEADERS_STRATEGY:none}`.
  Direct requests retain their socket IP address and actual transport security.
  TLS proxy support (issue #11) is an explicit opt-in using `native` and an
  allowlist of actual proxy peers. Native mode alone trusts nobody.
- **Webhook resilience (issue #12):** notifications use a dedicated bounded
  executor, finite timeouts and a public-address policy by default. Internal
  receivers require an explicit startup setting; see
  [webhook policy](#doc-docs-webhook-resilience).

No deployment script is required. HTTPS, token validity, scope enforcement and
revocation checks remain active. Remove or replace old explicit `framework`
overrides in Compose, command-line settings and saved Configuration Center
settings; higher-priority deployment configuration still overrides defaults.
Use `none` for direct access, or follow the proxy opt-in below.

<a id="doc-server-deployment-update-an-existing-deployment"></a>

#### Update an existing deployment

Back up the database, `conf/` including `configuration-center.key`, and `data/` together before upgrading. Keep the existing Compose service, database settings, ports, ClamD settings,
LDAP/OIDC settings, secrets and mounted `conf`/`data` directories. Select the
local image in that service:

```yaml
services:
  clamav-web-client:
    image: clamav-web-client:2.1.1-local
    pull_policy: never
    # Keep the rest of your existing service configuration here.
```

Check that the existing bind mounts are writable by UID/GID 10001. If permissions need adjusting, follow [non-root deployment and permission migration](#doc-docs-non-root-container) for your storage type. The Docker image cannot change a bind mount's host permissions.

From the existing Compose deployment directory, recreate only the UI service:

```bash
docker compose config --quiet
docker compose up -d --no-deps --no-build --force-recreate clamav-web-client
docker compose logs -f clamav-web-client
```

Substitute your actual service name. The newly built image must exist on that
Docker host. Upgrading from 2.1.0 requires no additional Flyway migration, baseline or account reset. For a v1 database follow the [database migration guide](#doc-docs-phase2-database-portability). After restarting, check login, existing jobs and a new scan. For OIDC, verify the issuer matches discovery metadata exactly and that the provider supplies a subject.

#### First installation

The [root Compose file](docker-compose.yml) runs a separate, digest-pinned ClamAV 1.5.5 scanner on Linux amd64. The Web UI can initialize an embedded H2 database. On other platforms, choose an existing ClamD or verify a suitable scanner image first. From the extracted source directory, use the local image built above.

```bash
sudo install -d -o 10001 -g 10001 -m 0700 conf data
export CLAMAV_WEBUI_IMAGE_TAG=2.1.1-local
docker compose -f docker-compose.yml up -d --no-build
docker compose -f docker-compose.yml logs --tail=100 clamav-web-client
docker compose -f docker-compose.yml exec -T clamav-web-client sh -c 'cat /app/conf/configuration-recovery-token; echo'
```

Keep the tag setting for subsequent Compose operations. If the recovery file is not yet available, check the startup logs and retry the last command. Treat the recovery credential as a secret.

Open [setup on the Docker host](http://127.0.0.1:8081/setup/) and unlock it with the recovery credential. For local HTTP, select **Allow sign-in and configuration over HTTP on this trusted network (saved)**. The root Compose file supplies `clamav-server` and port `3310`. Choose a database, review and apply the settings, then select **Start application**. Allow ClamAV time to download its signatures.

Read the generated administrator password for a new installation with `docker exec clamav-web-client cat /app/data/bootstrap-admin-password`. Sign in as `admin`, change the password and remove the bootstrap file after verifying access. Existing accounts are preserved.

#### ClamD network and filesystem isolation

The default scanner has no published host port and no mount of the Web UI's application data. The Web UI connects to `clamav-server:3310` over the Compose network and sends uploads with INSTREAM. Keep unauthenticated ClamD traffic on a trusted network. Updating only the Web UI leaves a separately managed scanner unchanged.

For native upload filenames, use [the native path overlay](docker-compose.native-path.yml). Set `CLAMAV_BASE_IMAGE` to a verified digest, prepare `data/uploads` for UID/GID 10001, and follow [production scanning](#doc-docs-production-scanning) to verify shared access before enabling native mode. Only the upload directory needs to be shared read-only at `/app/data/uploads`. Sharing the whole data directory would expose the H2 database and bootstrap credentials. Remove old broad mounts and host port mappings from the original Compose file before recreating the scanner.

For server-path scans and watched directories, see [the shared paths example](examples/compose/shared-paths.override.yaml) and [ClamD isolation](#doc-docs-clamd-isolation). The optional [external REST scanner](#doc-integration) uses a separate HTTP service. Its `CLAMAV_REST_URL` is empty by default.

#### Reverse proxy deployment

Enable native forwarding and specify only the proxy's actual socket IP/CIDR as
seen by the application (Docker NAT may change it):

```yaml
environment:
  SERVER_FORWARD_HEADERS_STRATEGY: native
  SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES: "192.0.2.10/32"
  SERVER_TOMCAT_REMOTEIP_TRUSTED_PROXIES: "(?!)"
  SERVER_SERVLET_SESSION_COOKIE_SECURE: "true"
```

Replace the example address with your proxy. IPv6 `/128`, comma-separated CIDRs
and Tomcat regular expressions are supported. The default `(?!)` matches nobody;
never use a blank value or trust an entire client LAN. Keep the backend reachable
only from the proxy/Ingress. Replace incoming forwarded headers and send
`X-Forwarded-Proto` and `X-Forwarded-For`; native mode does not interpret RFC
`Forwarded` alone. Use the public HTTPS URL in `clamctl`, MCP and API clients.
See [safe proxy deployment and migration](#doc-docs-reverse-proxy-tls).

#### Optional existing-deployment helper

`build-and-start.sh` is retained as a convenience for operators who want it to
detect an existing Compose deployment and prepare its bind-mount ownership.
It is not used by the Dockerfile and is not required to apply these changes:

```bash
bash build-and-start.sh
```

It builds `clamav-web-client:local` before stopping the existing UI, writes
an image override beside the existing Compose files, and verifies startup. Its
`--trusted-proxy` option requires `CLAMAV_TRUSTED_PROXY_CIDRS` and writes native
mode with that allowlist. `--direct-access` explicitly sets `none`. An older
managed `framework` override requires an explicit choice to migrate it. If using the
helper, include its `clamv-webui-local-image.override.yml` with the original
Compose files for later operations.

#### Verification

Check the [release workflow](#doc-release) and the [GitHub Actions runs](https://github.com/Kosztyk/clamv-webui/actions) for the exact release commit. After deploying, verify the displayed version, database access, scanner status and a test scan. Check any external identities and integrations you use.

[Configuration Center validation](#doc-docs-configuration-center-validation), [post-audit validation](#doc-post-audit-fixes-validation-results) and [quarantine transaction tests](#doc-quarantine-tx-validation) record earlier test runs. Each report covers only the build and environment it identifies.

#### Daemon timeouts and scheduler capacity

The bundled scheduler uses four threads so a slow daemon metrics poll does not serialize configuration polling, watcher checks, job gauges and queue reconciliation. TCP and Unix health snapshots have a shared five-second budget; DNS/connect work is capped at three seconds within it. INSTREAM and MULTISCAN use a separate 24-hour total scan budget, with bounded stalled writes and replies capped at 4 MiB. The Web UI requires complete NUL-terminated scan replies over TCP and Unix sockets. If scans fail, check ClamD's stream limits and whether the connection closed before a complete verdict arrived.

These are startup deployment settings. Defaults work without adding environment entries; optional overrides are:

```yaml
environment:
  CLAMAV_CLIENT_CONNECT_TIMEOUT: "3s"
  CLAMAV_CLIENT_COMMAND_TIMEOUT: "5s"
  CLAMAV_CLIENT_SCAN_TIMEOUT: "24h"
  SPRING_TASK_SCHEDULING_POOL_SIZE: "4"
```

Recreate the application after changing them. Connect/command durations must be 1 ms–1 minute, the scan duration 1 ms–7 days, and the pool size 4–64; invalid values fail startup. Health failures return promptly instead of consuming the scan budget. These settings are separate from the optional REST scanner's HTTP timeouts and from `clamd.conf` limits. See [timeout behavior and tests](#doc-docs-clamd-timeouts).

#### Upload retention and private native scan inputs

Clean uploaded copies are deleted by default after completion; infected copies are quarantined or deleted. Configure the 24-hour upload retention and optional job/audit history limits under **Configuration Center → Scanning → Upload cleanup and history**. See [complete settings and upgrade steps](#doc-docs-upload-retention).

POSIX uploads use `0700` directories and `0600` files. For native upload scanning, the optional overlay builds a scanner with UID/GID 10001 to match the Web UI. A separately managed daemon needs matching access to read private uploads. INSTREAM works without a shared mount.

#### Browser session limits and account revocation (issue #22)

Account deletion, disabling, role changes and password resets revoke existing
browser sessions after commit. Local account state is rechecked before protected
requests. The default idle timeout is **30 minutes**; a separate **one-hour
absolute lifetime** requires fresh authentication even during activity. Adjust
both in Configuration Center → Network → Reverse proxy & session security →
Advanced, then recreate the application. Optional deployment overrides:

```yaml
environment:
  SERVER_SERVLET_SESSION_TIMEOUT: "30m"
  CLAMAV_SECURITY_SESSION_MAX_AGE: "1h"
```

The absolute setting accepts 1s–24h and rejects invalid startup values. Session
revocation returns API 401 or a browser login redirect. Admin → Users also offers
explicit local/external **Revoke sessions** and access editing. Remove external
group access at the IdP before revoking its recorded identity's sessions; live
LDAP/OIDC membership removal is not automatically pushed to the app. Explicit
revocations are per application instance. No schema migration is required.
See [complete behavior, WebSocket handling and verification](#doc-docs-session-revocation).

#### Bounded login and scan throttling (issue #23)

The default login store tracks at most 10,000 realm/account records; the scan
store tracks at most 10,000 token/account/anonymous-IP budgets. Records expire
and indexed cleanup performs bounded work. At capacity, new keys are temporarily
throttled rather than evicting active protection. Monitor capacity warnings and
retain ingress abuse controls; a saturated login store can block a new legitimate
account until space is released. Existing browser sessions remain usable.

Optional overrides on the existing web service:

```yaml
environment:
  CLAMAV_SECURITY_LOGIN_MAX_ENTRIES: "10000"
  API_V1_SCAN_RATE_LIMIT_MAX_ENTRIES: "10000"
  API_V1_SCAN_RATE_LIMIT_PER_MINUTE: "30"
```

Capacities accept 1–100000. Scan attempts accept 1–10000 per subject per
60-second window. These settings require restart and are also in Configuration
Center → Identity & API. State is per instance; no distributed throttle or schema
migration is added. See [identity rules and verification](#doc-docs-bounded-limiters).

#### Scan path privacy and alias compatibility (issue #24)

Rebuild/recreate the app to apply lexical root screening before any untrusted
target lookup and canonical containment afterward. No setting or schema change is
required. Configured root aliases remain usable through their configured or real
spelling. Arbitrary aliases outside all configured/canonical roots are denied;
submit the canonical in-root path or the configured root spelling instead.

Missing and forbidden paths share a generic validation error. Restricted Bearer
path denials use one 403 status, including missing targets, so private filesystem
existence cannot be inferred from those errors. Diagnose root mounts/permissions
on the host when needed. See [behavior and tests](#doc-docs-scan-path-privacy).
<!-- END: SERVER_DEPLOYMENT.md -->

<a id="doc-docs-update-and-verify"></a>
<!-- BEGIN: docs/UPDATE_AND_VERIFY.md -->
### Update to ClamAV Web UI 2.1.1 and verify the deployment

The [2.1.1 patch](#doc-docs-releases-v2-1-1) adds no Flyway migration over 2.1.0.
Keep the existing database, mount paths, encryption keys and API token settings.
Retain local administrator access while you verify [OIDC issuer and subject checks](#doc-docs-oidc-configuration-compatibility). Back up the database and persistent
volumes together and record your previous image digest before switching versions.

The instructions below replace only the Web UI. The supplied root Compose file
also pins ClamAV 1.5.5. Review your own scanner image and any `CLAMAV_BASE_IMAGE`
override separately. Recreating only the Web UI leaves the running scanner intact.

#### 1. Build and deploy

Use a clean source directory separate from your live deployment's `conf`,
`data` and Compose configuration. From a Git checkout:

```bash
git clone --branch v2.1.1 --single-branch https://github.com/Kosztyk/clamv-webui.git clamv-webui-source
cd clamv-webui-source
docker build --pull -t clamav-web-client:2.1.1-local .
```

If you already have the latest complete source archive, extract it and run the
same Docker build from the directory containing `Dockerfile`, `pom.xml` and
`src/`. An image built on another machine must be transferred to the Docker
host or published to your chosen registry before deployment.

In your **existing
deployment's Compose file**, select the tested local image for the Web UI:

```yaml
services:
  clamav-web-client:
    image: clamav-web-client:2.1.1-local
    pull_policy: never
    # Preserve the rest of your existing configuration.
```

Keep database settings, ports, secrets, identity settings and volume mounts.
Use the actual Compose service name in the following commands. After the build
succeeds, run these from the live deployment directory, substituting the actual
host paths mounted at `/app/conf` and `/app/data`:

```bash
docker compose config --quiet
docker compose stop clamav-web-client
# Only if the bind mounts still require the non-root permission migration
# sudo chown -hR 10001:10001 ./conf ./data
# sudo chmod -R u+rwX ./conf ./data
docker compose up -d --no-deps --no-build --force-recreate clamav-web-client
docker compose logs --tail=100 clamav-web-client
```

Do not apply these ownership commands to database server storage or unrelated
scan roots. For new installations, create the two directories before assigning
ownership. For named volumes/PVCs, follow your storage system's migration
procedure and [non-root deployment guide](#doc-docs-non-root-container).

After startup, verify local sign-in, historical jobs, each configured provider and a small clean upload against your scanner. A malformed or incomplete scanner reply must never produce a clean verdict.

Wait for `Started ClamAVWebClientApplication` before testing through Nginx.
Startup duration depends on the machine and database. A `502` while the backend
is starting does not establish a proxy failure. If it persists, check backend
logs and the proxy's configured upstream. For the Docker container name used in
the remaining examples:

```bash
docker port clamav-web-client 8080/tcp
docker inspect clamav-web-client --format '{{range .Mounts}}{{println .Source "->" .Destination "writable=" .RW}}{{end}}'
```

Replace the container name if your deployment uses another name. A mount with
`writable=true` can still contain files owned by root. An `Operation not
permitted` failure from `AtomicPropertiesFile.ownerOnly` usually means UID 10001
cannot change a file's private permissions; correct file ownership as well as
directory access. These changes do not require Flyway baselining or a database
reset.

#### 2. Verify non-root execution

```bash
docker exec clamav-web-client sh -eu -c '
  id
  test "$(id -u):$(id -g)" = "10001:10001"
  for directory in /app/conf /app/data; do
    probe=$(mktemp "$directory/.permission-test.XXXXXX")
    rm "$probe"
  done
  test -r /app/clamav-web-client.jar
  test ! -w /app/clamav-web-client.jar
  echo "PASS: non-root user, writable configuration/data, protected application JAR"
'
```

Expected: UID/GID `10001:10001` and the `PASS` line. The probes are removed
without changing existing settings or scan data.

The repository's stricter `scripts/smoke-non-root.sh` also checks capability
dropping, no-new-privileges, native PTY operation and fresh anonymous volumes.
It targets the included Compose deployment; a custom deployment may omit those
additional hardening settings even when the numeric non-root check passes.

#### 3. Verify HTTPS through the reverse proxy

Use your deployment's HTTPS address. **Public DNS is not required.** A local IP
or local DNS name works. Set the URL without a trailing slash:

```bash
APP_URL='https://clamav.example.com'
curl -sS -i --max-time 15 \
  -H 'Authorization: Bearer deliberately-invalid' \
  "$APP_URL/api/v1/health/live"
```

| Result | Meaning |
|---|---|
| `401` and `invalid_token` | Expected: the application recognizes HTTPS and rejects the deliberately invalid credential |
| `403` and `tls_required` | Check explicit `native` mode, the actual proxy peer allowlist, and that the proxy sends the HTTPS scheme |
| curl error 60 | Certificate verification stopped the request before API authentication; configure client trust and check the URL's certificate SAN |
| `502` from Nginx | Check application startup, backend connectivity and upstream address/port |

##### Local address and self-signed certificates

Replace the example IP with your own LAN address. This one diagnostic uses only
a fake token and skips certificate verification:

```bash
APP_URL='https://192.0.2.10'
curl -k -sS -i --max-time 15 \
  -H 'Authorization: Bearer deliberately-invalid' \
  "$APP_URL/api/v1/health/live"
```

Expected: `401` with `invalid_token`. This verifies forwarding, not successful
authentication with a valid token. Keep certificate verification enabled for
real credentials. Obtain the trusted local CA certificate, or the server's
certificate if it is directly self-signed, through your own certificate
management process. For example:

```bash
TLS_CA='/absolute/path/to/your/trusted-certificate.pem'
curl --cacert "$TLS_CA" -sS -i --max-time 15 \
  -H 'Authorization: Bearer deliberately-invalid' \
  "$APP_URL/api/v1/health/live"
```

The IP/hostname in `APP_URL` must match the certificate's SAN. If the certificate
only contains a local name such as `clamav.example.internal`, you can test that name without
public DNS or editing `/etc/hosts`:

```bash
APP_URL='https://clamav.example.internal'
curl --cacert "$TLS_CA" --resolve 'clamav.example.internal:443:192.0.2.10' \
  -sS -i --max-time 15 \
  -H 'Authorization: Bearer deliberately-invalid' \
  "$APP_URL/api/v1/health/live"
```

Keep the same `--resolve` option on subsequent commands if the local name is
not otherwise resolvable. See [curl certificate verification](https://curl.se/docs/sslcerts.html).
The Java LDAP truststore and your client's trust of the Nginx certificate are
separate settings; a working LDAPS connection does not configure curl's trust.

##### Positive token and plain HTTP checks

In **Admin → API Tokens**, create a temporary token with only `health:read`.
For a trusted certificate already in your system store:

```bash
read -r -s -p 'Temporary API token: ' API_TOKEN
printf '\n'
printf 'header = "Authorization: Bearer %s"\n' "$API_TOKEN" |
  curl -sS -i --max-time 15 --config - \
    "$APP_URL/api/v1/health/live"
unset API_TOKEN
```

For your local certificate, add `--cacert "$TLS_CA"` to that curl command, and
the matching `--resolve` option if needed. Expected: `200` and JSON containing
`"status":"UP"`. Revoke the temporary token after verification. Do not paste it
into issue reports.

For the negative test, use the published backend port returned by `docker port`
and **only the fake token**. Example for a deployment publishing port 8081:

```bash
curl -sS -i --max-time 15 \
  -H 'Authorization: Bearer deliberately-invalid' \
  'http://127.0.0.1:8081/api/v1/health/live'
```

Expected: `403` and `tls_required`. Send no forwarding headers on this test.
Keep backend access restricted to the trusted proxy; do not expose it to perform
the test. These statuses concern `/api/v1` API tokens; the separate Prometheus
scrape-token gate at `/actuator/prometheus` is unchanged.

<a id="doc-docs-update-and-verify-4-verify-webhook-notifications"></a>

#### 4. Verify webhook notifications

1. In **Admin → Settings → Webhook notifications**, enable delivery and save a
   Discord webhook or another public receiver you control. A blank replacement
   retains the current saved URL; the Remove checkbox explicitly clears it.
2. Upload a harmless small text file through **Scan**, then check that the job
   completes and the receiver gets the notification. **API Scan** uses a separate
   external REST service whose webhook system is not changed here.
3. Try saving `http://127.0.0.1:18080/hook`: the default policy rejects the URL.
   Try `http://169.254.169.254/latest/meta-data/`: it remains rejected even if
   internal receivers are permitted. Failed validation preserves the saved URL.
   You do not need to contact either address to test form rejection.
4. For a manual latency test, use a public receiver you control that waits 30
   seconds before responding. Submit at least three small scans. Scan completion
   should proceed independently of delivery; active deliveries have a default
   total deadline of 20 seconds. Queue waiting time is separate from that bound.

Restore your intended notification settings after testing. Inspect sanitized
warnings without printing the receiver URL or token:

```bash
docker logs --since 5m clamav-web-client 2>&1 | grep -i webhook
```

An empty result does not prove delivery: success is not logged at warning level.
Confirm receipt at the receiver. Queue-full and timeout warnings are expected
when those failures are deliberately exercised by the automated tests below.

The private-address policy applies only to outbound notifications. The UI can
remain on a private IP, and private ClamD/PostgreSQL connections are unaffected.
For an internal receiver, opt in at startup using
`CLAMAV_WEBHOOK_ALLOW_PRIVATE_ADDRESSES: "true"`, recreate the UI service, then
save its receiver URL. Metadata and other permanently prohibited addresses
remain blocked. See [all webhook settings and limitations](#doc-docs-webhook-resilience).

##### Automated timeout, dispatch and address tests

Run from a **separate source copy**, preferably on your build/test machine,
not from the live deployment's configuration/data directory:

```bash
docker run --rm \
  -v "$PWD":/src -w /src \
  maven:3.9-eclipse-temurin-21 \
  mvn -B -ntp \
  -Dtest=NotificationServiceTest,NotificationDispatchTest,WebhookAddressPolicyTest,WebhookDeliveryClientTest,WebhookNotificationPropertiesTest \
  test
```

Expected: **82 tests, zero failures/errors, `BUILD SUCCESS`**. These focused
tests use mocks and local HTTP receivers, not your production database or saved
webhook. They cover slow receivers, total cancellation, queue saturation, scan
caller isolation, redirects, DNS address checks, payload snapshots and defaults.
The Maven container downloads dependencies and writes build output under
`target`; it does not update the running application image.

#### 5. Optional settings and complete verification

You do not need new Compose environment fields for the three fixes. The
defaults live in the application and Dockerfile. An old explicit
Forwarded headers now default to `none`. TLS proxies require explicit `native` mode and a proxy allowlist; replace old `framework` overrides. See [safe proxy opt-in](#doc-docs-reverse-proxy-tls).

The current UI controls scan settings and webhook URL/enable state. Database
bootstrap, identity truststores, proxy trust and webhook timeout/address policy
remain deployment settings.

For full source verification, run `mvn -B -ntp clean verify` and
`bash scripts/release-gate.sh --static-only` on a machine with the documented
tools. The included CI workflow also builds the Docker image and exercises the
non-root and EICAR checks. See [the complete feature acceptance checklist](#doc-docs-complete-user-guide-25-end-to-end-verification-and-eicar-detection)
and [reported field validation](#doc-docs-field-validation) for coverage and limits.
<!-- END: docs/UPDATE_AND_VERIFY.md -->

<a id="doc-docs-release-notes-v2-1-1"></a>
<!-- BEGIN: docs/RELEASE_NOTES_V2_1_1.md -->
### ClamAV Web UI 2.1.1 upgrade and verification

[Downloads](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.1) · [Changelog](#doc-changelog) · [Installation](README.md) · [Operations](#doc-docs-update-and-verify)

#### Before upgrading

The upgrade from 2.1.0 introduces no new Flyway migration, API v1 route change or mandatory configuration setting. Keep your current database type and connection settings. Do not enable a Flyway baseline for an already managed database.

1. Pause scheduled scans and wait for active jobs to finish. Record the current image digest or JAR version. Back up the database and the matching `conf/` and `data/` directories, including the encryption key. Store backups outside the source tree.
2. Keep the existing deployment file, private environment values, TLS configuration, volume paths and permissions. Extract the new source into a separate directory. Keep the current deployment available until verification finishes.
3. For single sign-on, check the configured OIDC issuer against discovery metadata and confirm users have a subject identifier. Verify that LDAP certificates cover the hostname used for StartTLS.
4. Choose the [deployment method](#doc-server-deployment) appropriate for your installation. Use Java 21 for the server JAR. A source build needs cached or downloadable dependencies and base images.

#### Verify the files

Download the full-source ZIP and `SHA256SUMS` from the same release. On Linux, run these commands from the download directory.

```bash
grep '  clamav-webui-v2.1.1-full-source.zip$' SHA256SUMS | sha256sum -c -
unzip clamav-webui-v2.1.1-full-source.zip
cd clamav-webui-v2.1.1
sha256sum --quiet -c SOURCE_MANIFEST.sha256
python3 scripts/check-versions.py --tag v2.1.1
```

For the six CLI builds, verify the [signed checksum manifest](#doc-docs-issue54-cli-quality-signed-release) against the exact release tag. The GitHub downloads cover the source, JAR and CLI. Check registry evidence separately before using a prebuilt image.

#### Scanner compatibility

The default Compose scanner is pinned to a Linux amd64 ClamAV 1.5.5 image. The Web UI's native `clamdtop` monitor and the separate scanner have independent versions. For an external scanner, keep your current endpoint and update the scanner separately. If you override `CLAMAV_BASE_IMAGE`, verify the architecture and digest before deployment.

The Web UI uses ClamAV client 2.3.0. Malformed or incomplete responses are scan errors. Check the daemon logs and transport if a job fails. Only a completed clean verdict establishes a clean result. If you use path scanning, keep the same paths visible to the daemon and the Web UI. See [production scanning](#doc-docs-production-scanning).

#### After restart

- Verify the displayed version, sign-in and your normal authentication provider. Check saved settings, tokens, endpoints and job history.
- Confirm the daemon is healthy. Scan a known clean file through your usual upload or API route and check the result, history and cleanup. Test quarantine and notifications in an isolated test deployment.
- Check CLI or MCP clients that use the API. Supply whole numbers for numeric endpoint IDs.
- If verification fails, stop new jobs, retain redacted logs and restore the previous image or JAR. Restore matching database, configuration and data backups together if state has changed. See [rollback guidance](#doc-release-5-rollback-yank-or-withdraw).
<!-- END: docs/RELEASE_NOTES_V2_1_1.md -->

<a id="doc-docs-docker-build"></a>
<!-- BEGIN: docs/DOCKER_BUILD.md -->
### Building the Web UI container

Build from the [v2.1.1 source](#doc-docs-releases-v2-1-1) with `--pull` and scan the resulting local image. Replacing the source archive leaves existing images unchanged.

Extract the full source archive and run from the directory containing
`Dockerfile`, `pom.xml`, `src/` and `dashboards/`:

```bash
docker build --pull -t clamav-web-client:2.1.1-local .
```

The Dockerfile runs the application as `10001:10001` (issue #10). The JAR
defaults to `server.forward-headers-strategy=none` for direct access. When a
proxy terminates HTTPS, configure `SERVER_FORWARD_HEADERS_STRATEGY=native`
and allowlist the proxy addresses. The proxy must replace incoming forwarding
headers and be the only path to the backend.
See [proxy TLS configuration](#doc-docs-reverse-proxy-tls) for issues #11 and #13.

Issue #12 is also built into the source: asynchronous, bounded webhook delivery,
finite timeouts and private-address filtering. See [webhook configuration](#doc-docs-webhook-resilience)
for optional operator tuning; the defaults need no build helper.

See [Update and verify](#doc-docs-update-and-verify) for the complete existing-deployment
procedure and copyable runtime checks, including local HTTPS with a self-signed
certificate. [Release notes](#doc-docs-releases-v2-1-1) summarize compatibility
and the optional settings.

The build stage uses Maven 3.10.2 with JDK 25 LTS, targets Java 21 and runs
`mvn verify` including tests. CI checks the packaged application bytecode and
the running Java version. The Java 21 runtime contains the application, native
`clamdtop` and its PTY helper. Java, Maven and Go are not required on the Docker
host. Build the [standalone CLI/MCP executables](#doc-docs-cli) separately or use the signed release binaries.

For a fresh deployment using the included Compose file:

```bash
mkdir -p conf data
sudo chown -R 10001:10001 conf data
sudo chmod -R u+rwX conf data
docker compose config --quiet
docker compose up -d --build
docker compose logs -f clamav-web-client
```

The root `docker-compose.yml` starts a ClamAV 1.5.5 scanner by digest unless
`CLAMAV_BASE_IMAGE` overrides it. By default, open `http://127.0.0.1:8081/setup/`
on the Docker host. For remote setup, use a tunnel or a trusted HTTPS proxy.
The Web UI uses `clamav-server:3310` on the Compose network. Choose H2 or an
existing external database using the [setup steps](#doc-docs-configuration-center).

An existing deployment should retain its own Compose environment,
external database settings, endpoint configuration, secrets and volume mounts.
Do not replace runtime settings or delete `conf`/`data` to update application
source.

The runtime uses UID/GID `10001:10001`. Before updating an existing installation,
prepare its bind-mounted folders using the
[non-root permission migration](#doc-docs-non-root-container). Image ownership does not
change the ownership of mounted host directories. Docker-managed named volumes
are an alternative for new installs, including Docker Desktop.

If using an existing deployment Compose, select the locally built image in its
Web UI service:

```yaml
image: clamav-web-client:2.1.1-local
pull_policy: never
```

Then recreate just that service (substitute its name if different):

```bash
docker compose up -d --no-deps --force-recreate clamav-web-client
docker compose logs -f clamav-web-client
```

When building on an ARM Mac for an x86-64 server, select the deployment platform:

```bash
docker build --platform linux/amd64 --pull -t clamav-web-client:2.1.1-local .
```

The resulting image stays on the build machine until transferred to the server
or an explicitly chosen registry. Do not use `--platform linux/amd64` for an
ARM64 deployment.

#### Maven verification failures corrected on 30 October 2026

The previous Dockerfile copied `pom.xml` and `src/` but omitted `dashboards/`.
`MonitoringDashboardTest` needs the Grafana JSON and Prometheus alert YAML at
those source-relative paths. The build stage now copies that directory before
running verification.

OIDC tests use static mocking. Test resources explicitly select Mockito's inline
mock maker, and Maven starts test JVMs with the managed Mockito JAR as a startup
agent. The dependency plugin resolves its JAR path rather than hard-coding a
host Maven cache path. Surefire and the optional Failsafe profile preserve any
caller/coverage `argLine`. No manual `-javaagent` option is required. Mockito and
its configuration remain test-only and are not added to the application image.

Tests remain enabled. Neither `-DskipTests` nor `maven.test.skip` is used for the
verification step. See [Docker build validation](#doc-docs-docker-build-validation) for the checks run on this
corrected package.
<!-- END: docs/DOCKER_BUILD.md -->

<a id="doc-docs-non-root-container"></a>
<!-- BEGIN: docs/NON_ROOT_CONTAINER.md -->
### Non-root container runtime

The Web UI Dockerfile runs Java and native ClamdTop as the dedicated
`clamav-web` account, **UID 10001, GID 10001**. Its runtime stage declares
`USER 10001:10001`, so Kubernetes can verify a numeric non-root identity.
Package installation and user creation happen during image build.

`/app/data` and `/app/conf` belong to that account. `/app` and the application
JAR remain owned by root; the JAR is read-only. The account has `/bin/sh` for
the command used by `util-linux script` to allocate ClamdTop's PTY. Java uses
port 8080. No privileged container or runtime privilege escalation is needed.

Compose examples additionally drop all Linux capabilities and set
`no-new-privileges`. Rebuild/publish the image before deploying this change;
editing the Dockerfile does not change an image already pulled from a registry.

#### New Linux installation with bind mounts

Run these in the deployment directory containing the Compose file:

```bash
mkdir -p conf data
sudo chown -R 10001:10001 ./conf ./data
sudo chmod -R u+rwX ./conf ./data
docker compose up -d
```

The permissions command grants the owner access without making files
world-writable or replacing existing private modes such as `0600`. Do not use
`chmod 777` for the application volumes.

#### Upgrade an existing installation

Back up the database, `conf` (including `auth-settings.key`) and `data` first.
Stop only the Web UI, prepare the actual paths mounted into `/app/conf` and
`/app/data`, then recreate it with the new image:

```bash
docker compose stop clamav-web-client
sudo chown -R 10001:10001 ./conf ./data
sudo chmod -R u+rwX ./conf ./data
docker compose up -d --no-deps --force-recreate clamav-web-client
docker compose logs --tail=100 clamav-web-client
```

Substitute the service name and host paths if different. Apply ownership only
to application-owned folders, not to an external PostgreSQL/MySQL/MariaDB data
directory or unrelated scan roots. No Flyway baseline or database reset is
required by the user-ID change. Preserve the existing database settings and
identity encryption key.

Bind mounts obscure the image directories: ownership assigned in the Dockerfile
cannot change a root-owned host folder. Docker also creates a missing bind
source as root, so prepare the folders before first start. If startup reports
`AccessDeniedException` or cannot create a bootstrap password, H2 database,
configuration file or authentication key, check the mounted folders' owner and
permissions. A mount reported as `writable=true` only means Docker permits
writes; it does not make UID 10001 the owner of an existing file.

`FileSystemException: conf/integrations.properties: Operation not permitted`
from `AtomicPropertiesFile.ownerOnly` means the application could not set the
file's owner-only mode. Group write access alone does not permit `chmod` of a
file owned by another user. Apply the ownership migration above to the existing
configuration files as well as their directory. Do not run the application as
root or make secrets world-writable to work around this error. If ownership is
already correct, inspect the backing filesystem's POSIX permission support,
ACLs and mount policy with the storage administrator.

An Nginx `502` during this failure is a consequence of the backend failing to
start. Confirm a `Started ClamAVWebClientApplication` log entry and check the
upstream address/port after startup. See [upgrade verification](#doc-docs-update-and-verify).

Read the one-time password through the container:

```bash
docker compose exec -T clamav-web-client cat /app/data/bootstrap-admin-password
```

#### Docker Desktop and named volumes

For new installations on macOS/Windows, Docker-managed named volumes avoid host
UID mapping differences. Replace the Web UI's two bind mounts and add the
top-level volume definitions to the standalone INSTREAM example:

```yaml
services:
  clamav-web-client:
    volumes:
      - clamav-conf:/app/conf
      - clamav-data:/app/data

volumes:
  clamav-conf:
  clamav-data:
```

Keep the existing ClamAV signature volume definition when combining examples.
Fresh Docker volumes inherit the prepared image directory ownership. Existing
named volumes retain their previous ownership and may need an operator-managed
permission migration. Changing a bind mount into an empty named volume does not
copy your old data; migrate it explicitly before switching an existing install.

#### Native scans, quarantine and Unix sockets

Native path scans still require the Web UI and ClamD to see identical absolute
paths. Grant UID 10001 read access and directory traversal on approved scan
roots; ClamD separately needs read access to scanned files. The image keeps the
data directory traversable for shared-path deployments. Moving original files
to quarantine also requires write access to their parent directory; a read-only
scan mount cannot support that operation. The UI's own upload/quarantine folders
must remain writable by UID 10001.

For a mounted ClamD Unix socket, grant the Web UI access through the daemon's
numeric socket group, for example `group_add: ["1234"]` with the actual GID.
Keep appropriate socket/directory permissions. The fixed primary group 10001
does not automatically grant access to another service's socket. Configuration
observer files and custom CA/truststore mounts must also be readable by the
runtime identity. INSTREAM with TCP does not require shared filesystem access.

#### Kubernetes

This Pod-spec fragment uses existing PVCs and the image's numeric identity:

```yaml
spec:
  securityContext:
    runAsNonRoot: true
    runAsUser: 10001
    runAsGroup: 10001
    fsGroup: 10001
    fsGroupChangePolicy: OnRootMismatch
    seccompProfile:
      type: RuntimeDefault
  containers:
    - name: clamav-web-client
      image: kosztyk/clamav-web-client:v2
      securityContext:
        allowPrivilegeEscalation: false
        capabilities:
          drop: ["ALL"]
      ports:
        - containerPort: 8080
      volumeMounts:
        - name: conf
          mountPath: /app/conf
        - name: data
          mountPath: /app/data
  volumes:
    - name: conf
      persistentVolumeClaim:
        claimName: clamav-conf
    - name: data
      persistentVolumeClaim:
        claimName: clamav-data
```

Use an image rebuilt with this change. Configure ClamD and the database through
your existing environment/Secrets. `fsGroup` handling depends on the storage
driver; storage that does not support ownership adjustment needs permissions
prepared by its operator. `fsGroup` can grant group access but does not make the
application the owner of existing files; persisted files whose private modes
the application manages must be owned by UID 10001. Prepare ownership using the
storage system's supported provisioning/migration process. `runAsNonRoot` is one part of the Kubernetes
[Restricted Pod Security Standard](https://kubernetes.io/docs/concepts/security/pod-security-standards/);
the fragment also supplies the privilege, capability and seccomp settings.

#### Verify

After building and starting the repository's Compose deployment:

```bash
bash scripts/smoke-non-root.sh
bash scripts/smoke-eicar.sh
```

The non-root smoke checks image identity and PID 1, dropped effective
capabilities, no-new-privileges, writable bind mounts, read-only application
code, a real native PTY and fresh anonymous Docker volumes. The EICAR test uses
an authenticated session with CSRF and verifies detection, persisted results and
audit records. CI runs both against the built image.
<!-- END: docs/NON_ROOT_CONTAINER.md -->

<a id="doc-docs-clamd-isolation"></a>
<!-- BEGIN: docs/CLAMD_ISOLATION.md -->
### Bundled ClamD isolation — issue #15

The default Compose services keep ClamD on the Compose network. The Web UI connects to `clamav-server:3310`; the scanner publishes no host port. ClamD has no authentication. Never expose port 3310 to an untrusted LAN or the Internet, even when the Web UI itself is authenticated or behind HTTPS.

#### Private application state and shared inputs

| Storage | Web UI | ClamD |
|---|---|---|
| `./conf` | Read/write | Not mounted |
| `./data` (H2, bootstrap password, quarantine) | Read/write | Not mounted |
| `./data/uploads` (shared-path override only) | Read/write through `./data` | Read-only at `/app/data/uploads` |
| `clamav-signatures` (standalone example) | Not mounted | Read/write at `/var/lib/clamav` |
| Optional `./scandir` | Read-only | Read-only at the same `/scandir` path |

Root Compose and the standalone H2 example both use INSTREAM by default, with no shared upload mount. The [shared-path override](examples/compose/shared-paths.override.yaml) sets `CLAMAV_UPLOAD_DIR=/app/data/uploads`, enables native path scanning and disables INSTREAM fallback. ClamdTop can then show uploaded-file paths.

The scanner must never receive `./data:/app/data`, a parent of the private state, or `./conf`. A read-only whole-data mount still reveals password hashes and bootstrap credentials. Read-only alone is not sufficient isolation.

Prepare the upload directory before starting the narrowed bind mount:

```bash
sudo install -d -o 10001 -g 10001 -m 0700 data/uploads
```

The shared-path mount uses `bind.create_host_path: false` so a missing path fails clearly rather than being silently created with root ownership. Existing uploads remain subject to the configured retention; see [upload lifecycle and migration](#doc-docs-upload-retention). The optional deployment helper also prepares the upload directory before starting a fresh bundled scanner. Files in that directory must be readable by ClamD; new uploads use private `0700` directories and `0600` files; the native scanner build maps its `clamav` account to the matching UID/GID 10001. Retain all existing database settings, encryption keys and conf/data volumes when updating.

#### Update an existing bundled scanner

Remove the old `3310:3310` publication and `./data:/app/data:ro` mount from the
**ClamD service**. Keep the Web UI's own data mount and database settings. Adding
an upload-only override does not remove an older parent mount: Compose merges
volumes by target, so both would remain unless the old `/app/data` target is
removed from the base/override that declared it.

After preparing `data/uploads`, applying the new daemon image pin and matching
upload setting, recreate the affected containers. Editing YAML does not change
an already running container:

```bash
docker compose config --quiet
docker compose up -d --build --force-recreate clamav-server clamav-web-client
```

Use your existing Compose files/service names and retain the existing database
credentials and Web UI conf/data contents. Never remove the data volume to
apply this change.

#### Optional host-only diagnostics

Use the loopback override only when a host process needs direct scanner access:

```bash
docker compose -f docker-compose.yml \
  -f examples/compose/clamd-loopback.override.yaml up -d
```

It publishes `127.0.0.1:3310:3310`. This limits network reachability and does not add authentication; local processes can still issue ClamD commands. Remote scanners should use a separately controlled private network or tunnel, with no untrusted ingress.

#### Image pin and optional REST bridge

The native-path scanner is now a local UID-aligned build from `Dockerfile.clamd`, with its official base pinned to:

```text
clamav/clamav:1.5.5@sha256:46eb6eaa5c37f92e472b9347090a5bb09f6d2ed57a0fce36af0843ddea98eddd
```

The [pin manifest](docs/security/clamd-image-pin.json) records the immutable registry digest and links to the Docker Hub tag. CI builds the pinned image on Linux amd64 and checks the live scanner version. Check the target platform separately before deploying on another architecture. Existing `CLAMAV_BASE_IMAGE` values in `.env` override the root Compose default.

The INSTREAM configurations use the official image directly. The shared-path override derives `clamav-server:1.5.5-uid10001-local` from the pinned base, changing only the scanner account IDs and signature/log ownership. Rebuild both services when upgrading to private uploads. A digest fixes the upstream base image. FreshClam still updates signatures independently of the engine image. Review and refresh the image pin when applying upstream engine or base-image security updates.

`CLAMAV_REST_URL` is optional and blank by default. Set it only for an existing separate REST scanner reachable from the Web UI container, with `CLAMAV_REST_API_KEY` when required. It is unrelated to the internal ClamD TCP connection. No private author's LAN URL is preconfigured.

#### Checks and CI

```bash
python3 scripts/test-clamd-compose-isolation.py
bash scripts/smoke-eicar.sh
python3 scripts/test-clamd-compose-isolation.py --runtime
```

The Compose checks use Docker Compose's own rendered JSON, including root/standalone and shared-path override combinations. They check host port exposure, narrow read-only upload mounts, the application upload path, the digest pin, optional REST settings and the explicit loopback override.

Run `--runtime` on a disposable INSTREAM stack or `--runtime-native` on a disposable stack with the shared-path override. Both require a fresh H2 installation with a bootstrap password. They confirm that the scanner cannot read private Web UI files and has no published host port. Native mode also verifies the read-only upload mount and scanner UID.

The `docker-smoke` job in `.github/workflows/ci.yml` builds the image, checks Compose isolation, and starts a disposable root Compose stack with the shared-path override. CI scans EICAR and a clean upload, then checks isolation with `--runtime-native`.

For hosts without Docker, `scripts/test-eicar-native.py` can run the same EICAR shell smoke against a real native ClamD and executable JAR. That verifies native scan execution with fallback disabled. With `--isolate` and bubblewrap, it also runs Web UI and ClamD in separate restricted Linux filesystems with the Compose-style mounts, verifies ClamD cannot scan the actual Web UI H2/bootstrap files, and verifies the upload mount rejects writes. These checks are explicitly not a Docker image/network test. See `docs/security/clamd-isolation-validation.json` for the checks actually executed and their limits.

References: [official ClamAV Docker documentation](https://docs.clamav.net/manual/Installing/Docker.html), [ClamAV 1.4 support policy](https://docs.clamav.net/faq/faq-eol.html), [upstream image repository](https://github.com/Cisco-Talos/clamav-docker).
<!-- END: docs/CLAMD_ISOLATION.md -->

<a id="doc-docs-production-scanning"></a>
<!-- BEGIN: docs/PRODUCTION_SCANNING.md -->
### ClamAV Web UI — secure upload scanning deployment

#### Changes in this full-source candidate

This is a **directly edited source tree, not a patch**. Existing application logic for issues
#13–#24 is retained. The new-install defaults are `app.upload.pathScan.enabled=false`
and `app.upload.pathScan.fallbackToInstream=true` (INSTREAM). Configuration Center
hints explain the operational dependency for native pathname scans.

The source does not alter `PrivateFiles` (directory `0700`, file `0600`), scan cleanup,
quarantine, session revocation, rate limiting, LDAP, API scope, audit, or reverse proxy
security. No database migration is required for these two defaults.

#### Fresh installation

1. Use `docker-compose.yml` as a secure **example** and merge your own DB, volumes,
   and trusted TLS-terminating reverse proxy configuration. Do NOT expose Spring Boot's
   plain HTTP listener to untrusted networks.
2. Pin `CLAMAV_BASE_IMAGE` to a tested immutable image digest in `.env`.
3. No shared upload mount is required for INSTREAM. The bundled `clamav-server` has no
   public port and no access to application data.
4. Start the containers, verify the `clamav-server:3310` endpoint, and test clean and
   EICAR uploads. With quarantine disabled, completed infected uploads are deleted by
   the existing code; deletion can fail and be retried by the retention janitor.

#### Upgrade from an existing installation

**Do not replace your live Compose file with the sample.** Back up your PostgreSQL/H2
DB, `conf`, and `data`. Retain NGINX TLS and the correct **site-specific** trusted
proxy peer CIDR; never copy `192.0.2.1/32` to another host without checking.

Old installations can have saved GUI values `pathScan.enabled=true` and
`fallbackToInstream=false`. New defaults **do not overwrite saved GUI values**.
Before removing clamd's full data mount or public scanner port, set native path
scanning OFF and INSTREAM fallback ON in Configuration Center; remove conflicting
Compose environment overrides. Update the existing scanner endpoint to
`clamav-server:3310` if using the bundled daemon. No credentials or volumes should
be deleted as part of this step.

PATH/WATCH jobs still require that the clamd daemon can access those scan roots.
INSTREAM upload scanning does not make remote filesystem PATH/WATCH scans portable;
configure only necessary read-only mounts and allowed roots for those features.

#### Optional native pathname / `clamdtop` filenames

The `docker-compose.native-path.yml` overlay and `Dockerfile.clamd-uid` are a **candidate**
implementation. They align clamd's numeric UID to the web container's UID 10001 and
mount only `./data/uploads` read-only, retaining `0700`/`0600`. Verify the actual
ClamAV entrypoint and file-access behavior with `verify-native.sh` before enabling
native path mode in Configuration Center. `clamd` requires write access to its *own*
signature/working directories; this overlay does not make those read-only.

Run the appropriate combined Compose command (not a blind overwrite of a running
production stack), verify the daemon process runs as UID 10001 and can traverse/read
private test uploads, and test EICAR. Keep fallback ON. If native mode is not proven,
leave native scanning OFF.

**Fundamental limitation:** native `clamdtop` cannot show an original upload filename
for an INSTREAM scan. The application records the job's uploaded filename for its own
scan history; it cannot force the remote daemon's native `clamdtop` to show the name
without daemon filesystem access.

#### Production gates

- Maven verification (`mvn -B verify`) and the existing issue #13–#24 regression suite.
- Fresh H2 + PostgreSQL upgrade tests with saved Configuration Center settings.
- EICAR and clean file uploads; expected deletion after successful scans.
- No public clamd port, no scanner mount of the H2 DB/bootstrap password/LDAP secrets.
- Native overlay runtime test, including daemon UID and read-only upload share.
- NGINX, CSRF, local/LDAP sign-in, session revocation and proxy-spoofing regression tests.

This candidate has been **statically** inspected only; Docker/Maven execution and
release CI are required before production publication. Do not publish the server's
existing Compose, `conf/`, `data/`, credentials, or TLS truststore.
<!-- END: docs/PRODUCTION_SCANNING.md -->

<a id="doc-docs-field-validation"></a>
<!-- BEGIN: docs/FIELD_VALIDATION.md -->
### Reported deployment validation

This page records deployment results reported on **31 October 2026**. These
reports are evidence for the named environments and checks, not a claim that
every identity provider, database engine, Kubernetes policy or registry image
has been independently certified.

#### Kubernetes Prometheus exporter — reported by fchicout

Source: [field report on issue #7](https://github.com/Kosztyk/clamv-webui/issues/7#issuecomment-6543165620).

- ClamAV Web UI 2.0.0 in Kubernetes; Prometheus scraping
  `/actuator/prometheus` every 15 seconds through Kubernetes Service DNS.
- Missing/invalid scrape credentials rejected; the configured
  `CLAMAV_METRICS_SCRAPE_TOKEN` accepted with a 200 text exposition response.
- Prometheus target reported UP and parsed the samples successfully.
- Reporter verified scan counters/duration/detections, ClamD slot/thread/queue/
  memory/database gauges, application worker and job backlog gauges, PostgreSQL
  availability, and endpoint availability/staleness/configuration flags.

This validates the reported scrape gate and telemetry. It does not imply that
multiple Web UI replicas are supported for distributed job execution. The
Prometheus scrape-token gate is separate from `/api/v1` Bearer authentication.

#### LLDAP over verified LDAPS — reported by fchicout

Source: [field report on issue #3](https://github.com/Kosztyk/clamv-webui/issues/3#issuecomment-6543162862).

- Kubernetes deployment using LLDAP over LDAPS with verified certificates.
- User search under `ou=people` with `(uid={0})`; group search under `ou=groups`
  with `(member={0})`.
- `CLAMAV_IDENTITY_LDAP_GROUPS_ADMIN=clamav_ui_admins` mapped the dedicated
  directory group to `ROLE_ADMIN`.
- Successful credential authentication and group-based administrator access.
- Users without mapped groups denied access; local database administrator
  sign-in remained available alongside LDAP.

This is LLDAP acceptance evidence. It does not stand in for testing Microsoft
Active Directory, OIDC providers, nested groups or every possible TLS setup.

#### Operator's local Docker deployment — reported by Kosztyk

The operator built the updated full source using the normal Docker build and
tested a LAN deployment behind Nginx with a self-signed certificate:

| Check | Reported result |
|---|---|
| Runtime identity | UID/GID `10001:10001` |
| Persisted filesystem access | Temporary writes to `/app/conf` and `/app/data` passed |
| Application protection | JAR readable and not writable by the runtime user |
| Direct backend HTTP with fake Bearer token | `403 tls_required` |
| HTTPS through Nginx with fake Bearer token | `401 invalid_token`, confirming the request reached token validation after HTTPS recognition |
| Focused webhook tests in a Maven Docker container | 82 tests, zero failures/errors/skips, BUILD SUCCESS |

Existing root-owned configuration caused an initial startup failure while the
application tried to set owner-only permissions. Migrating application volume
ownership resolved it; startup subsequently completed. A Docker mount marked
read/write did not by itself satisfy file ownership requirements.

These checks do not establish successful authentication with a valid API token
or actual production notification delivery. Complete those final checks using
[Update and verify](#doc-docs-update-and-verify). Self-signed certificate trust is a
client setting; public DNS is not required for reverse-proxy HTTPS recognition.

#### Automated checks and remaining deployment coverage

- Packaged historical validation evidence: [Configuration Center validation](#doc-docs-configuration-center-validation)
  and [webhook resilience validation](docs/security/webhook-resilience-validation.json).
  The former server-package JSON was a generated deployment report and is not
  included with this source archive; see [current post-audit limits](#doc-post-audit-fixes-validation-results).
- Runtime dependency query evidence: `security/webhook-runtime-dependencies.json`;
  this is not a scan of Docker OS/JRE layers.
- Publication-time source checks: `security/repository-update-validation.json`.
- Native Docker image/PTY/EICAR checks require a Docker-capable runner; the CI
  workflow contains them. External database engine tests use the separate
  Docker-backed integration profile.

Keep reports sanitized: do not attach API/scrape tokens, webhook URLs, LDAP bind
passwords, encryption keys or production database credentials to GitHub issues.
<!-- END: docs/FIELD_VALIDATION.md -->

<a id="doc-docs-readme"></a>
<!-- BEGIN: docs/README.md -->
### Deployment and verification index

The recommended entry point is the **[ClamAV Web UI Complete User, Administrator & Deployment Guide](#doc-docs-complete-user-guide)** — one document with a linked table of contents covering every browser feature, each configuration field, Docker Compose examples, database/authentication, monitoring, CLI/MCP, security, upgrades and troubleshooting.

#### Current deployment and verification guides

- [Publish the complete source snapshot to GitHub](#doc-docs-publishing)
- [Source-package privacy and integrity](#doc-docs-source-package-privacy)
- [Configuration Center, minimal Compose, encrypted persistence and recovery](#doc-docs-configuration-center)
- [Configuration Center field and environment reference](#doc-docs-configuration-reference)
- [Database connection tests, timeouts and first-run H2 behavior](#doc-docs-database-connection-tests)
- [Configuration Center validation](#doc-docs-configuration-center-validation)

- [Build and deploy the complete application](#doc-server-deployment)
- [Update an existing deployment and verify all three changes](#doc-docs-update-and-verify)
- [31 October 2026 update notes](#doc-docs-update-notes-2026-10-31)
- [Non-root runtime, existing volumes and Kubernetes permissions](#doc-docs-non-root-container)
- [Reverse proxies, HTTPS forwarding and API tokens](#doc-docs-reverse-proxy-tls)
- [Webhook timeouts, queue behavior and address policy](#doc-docs-webhook-resilience)
- [Reported Kubernetes and local Docker field validation](#doc-docs-field-validation)
- [Database migration and portability](#doc-docs-phase2-database-portability)
- [Prometheus and Grafana](#doc-docs-prometheus-grafana-metrics)
- [LDAP/AD and OIDC](#doc-docs-phase3-enterprise-identity)
- [Command-line client](#doc-docs-cli) and [MCP bridge](#doc-docs-mcp)

The repository also contains historical phase-specific design, validation and compatibility notes. For current deployment instructions use the consolidated guide and the deployment guides above; archived or intermediate docs may describe earlier defaults or refer to optional examples not included in every source archive.
<!-- END: docs/README.md -->

[Back to contents](#contents)

<a id="topic-configuration-and-databases"></a>

## Configuration and databases

- [Configuration Center](#doc-docs-configuration-center)
- [Configuration Center field reference](#doc-docs-configuration-reference)
- [Configuration Center: complete field audit (v2.1.0)](#doc-docs-configuration-field-audit)
- [One configuration editor and live Scan Jobs](#doc-docs-configuration-consolidation)
- [Mounted ClamAV configuration synchronization — v2.1.1](#doc-docs-daemon-configuration-sync)
- [Database Test connection — v2.1.0 correction](#doc-docs-database-connection-tests)
- [Phase 2: Database portability (feature request #5)](#doc-docs-phase2-database-portability)
- [Issue #34 — Database indexes for frequent job and audit queries](#doc-docs-issue-34-database-indexes)
- [Issue #36 — file-backed H2 graceful shutdown](#doc-docs-issue-36-h2-shutdown)

<a id="doc-docs-configuration-center"></a>
<!-- BEGIN: docs/CONFIGURATION_CENTER.md -->
### Configuration Center

ClamAV Web UI 2.1.1 includes Configuration Center in the ordinary JAR and Docker build. No helper flag or image patch is required.

The administration page is **Administration → Configuration center**, `/admin/configuration-center`. The independent first-run/recovery page is `/setup/`. All seven categories use the same validated catalogue and persistence layer.

#### Minimum Compose and first-run setup

The complete, current steps are also in [README: Configuration Center](README.md#configure-the-app-with-configuration-center). Copy [docker-compose.minimal.yaml](docker-compose.minimal.yaml) to `docker-compose.yaml` for a fresh installation:

```yaml
services:
  clamav-web-client:
    image: clamav-web-client:${CLAMAV_WEBUI_IMAGE_TAG:-local}
    pull_policy: never
    container_name: clamav-web-client
    ports:
      - "8080:8080"
    volumes:
      - clamav-conf:/app/conf
      - clamav-data:/app/data
    stop_grace_period: 60s
    restart: unless-stopped

volumes:
  clamav-conf:
  clamav-data:
```

```bash
export CLAMAV_WEBUI_IMAGE_TAG=2.1.1-local
docker build --pull -t "clamav-web-client:$CLAMAV_WEBUI_IMAGE_TAG" .
docker compose -f docker-compose.yaml up -d
docker exec clamav-web-client sh -c 'cat /app/conf/configuration-recovery-token; echo'
```

Keep `CLAMAV_WEBUI_IMAGE_TAG` in the Compose environment for later recreations. This example uses named volumes and requires no application environment variables. Docker initializes their permissions from the non-root image. The Web UI starts before any database connection is opened; the scanner itself is a separate service. Keep existing deployments' original conf/data mounts and SQL connection. The older [bind-mount example](docker-compose.configuration-center.yaml) is also supported; prepare its host directories for UID/GID 10001 according to [non-root deployment](#doc-docs-non-root-container). The optional `deploy-configuration-center.sh` uses that bind-mount example; neither it nor `build-and-start.sh` is required for these application features.

Open `http://YOUR_DOCKER_HOST:8080/setup/` (or `http://localhost:8080/setup/` on that host). The container name in the token command must identify this same instance. To address the service regardless of its container name, use:

```bash
docker compose -f docker-compose.yaml exec -T clamav-web-client sh -c 'cat /app/conf/configuration-recovery-token; echo'
```

1. Paste the separate owner credential into **Recovery credential** and unlock configuration. Keep it private. If the file does not exist yet, wait for startup and inspect logs/volume permissions. Do not create a token manually.
2. On direct HTTP, enable **Allow sign-in and configuration over HTTP on this trusted network (saved)**. The setting is reviewed and saved like any other configuration change, persists `server.servlet.session.cookie.secure=false`, and requires restart. This does not encrypt HTTP; use it only on a trusted network.
3. Enter the ClamD connection and select built-in H2 or an existing external database. Enable optional services and complete their fields. Use **Test connection** where available; testing does not save the draft. A test does not create an empty H2 file: a fresh database shows an amber “not initialized yet” explanation. Review/apply/start initializes it, and testing afterward verifies the saved credentials. See [database test behavior](#doc-docs-database-connection-tests).
4. Select **Review changes** or **Review initial configuration**, acknowledge any database selection, apply, then select **Start application**. Wait for the main application to initialize.
5. For a newly created database with no supplied bootstrap password, obtain the generated administrator password:

   ```bash
   docker exec clamav-web-client sh -c 'cat /app/data/bootstrap-admin-password; echo'
   ```

   Sign in as `admin`, set a new password under Users, and remove that one-time bootstrap file after verifying access. Existing accounts are retained. The setup/recovery credential is not an administrator login password or an API token.
6. After login, manage all global settings under **Administration → Configuration center**. Restart saved startup-bound fields using the same Compose file. Normal sensitive edits require an enabled local administrator's password as well as the authenticated admin session.

##### Native ClamdTop timeout (Monitoring)

Go to **Administration → Configuration Center → Monitoring → Native ClamdTop sessions**, edit **Native ClamdTop idle timeout (seconds)** (default **180**, valid range **1–86400**), and **Review changes → Apply → Restart**. The setting is persisted under `/app/conf` like other GUI-managed options. This independent section is accessible even if Prometheus metrics are disabled. If `CLAMAV_CLAMDTOP_IDLE_TIMEOUT_SECONDS` is present in Compose, the effective deployment value is shown read-only; remove it and recreate the container to manage the timeout in the GUI. This setting does not alter the fixed 2-per-user / 8-global native process caps.

#### Configure through Compose, the GUI, or both

[README: docker-compose.yaml](README.md#configure-the-app-with-docker-composeyaml) and [docker-compose.environment.yaml](docker-compose.environment.yaml) explain the environment-managed alternative. Supply your own connection values via the private `.env`; no real deployment is preconfigured. Only declared `environment`/`env_file` entries become container settings.

Deployment overrides win over GUI values and appear read-only, including explicit `false` and empty strings. Saved GUI settings override built-in defaults. Unchanged legacy properties, identity settings and scrape-token hashes remain compatible. To move a field to GUI management, remove its deployment entry, recreate the container and inspect the selected value; a prior saved GUI value may become effective. To update Compose environment, recreate instead of merely restarting:

```bash
docker compose -f docker-compose.yaml up -d --force-recreate clamav-web-client
```

Keep the same persistent volumes/database during an upgrade. Selecting another JDBC URL changes the connection, not the stored users/jobs/history; it does not migrate them. An unavailable external database does not silently fall back to H2. Recovery itself is independent of the database and does not bypass deployment locks.

#### One global configuration editor

Configuration Center is the **only editor for global application settings**. The duplicate Settings and Authentication menu entries are removed. Old GET bookmarks redirect to the relevant central category. Old settings, provider Test/Save, Prometheus and observer POST routes return **409** without changing configuration; they cannot bypass review or administrator verification.

Daemon status & files and Monitoring & clients remain useful read-only views with diagnostics, downloads and setup instructions. The default ClamD engine is edited only in Configuration Center. Additional named endpoints, users, API tokens and individual watched-directory records remain separate resources on their management pages; their operational fields are not duplicate global settings. Existing Compose values, legacy properties, encrypted identity rows and hashed scrape tokens are still read for compatibility. They are not reset on upgrade.

LDAP contains every runtime option formerly shown on Authentication: both search filters, member/name attributes, StartTLS, pooling, nested groups/depth, referrals, both timeouts, role maps and the retained bind credential. These options are visible together when LDAP is enabled; depth appears when nesting is enabled. Mounted secret files remain under Advanced. OIDC also exposes scopes, group claim, role maps, button label, logout mode and context-aware callback guidance. All identity changes use the same validated runtime option mapping and require restart. LDAP depth is 1–8 and timeouts are 1000–30000 ms. OIDC scopes are canonicalized so commas versus spaces do not create a false pending restart.

Prometheus token generation now stages a random token locally in Configuration Center. Copy it before leaving; it becomes active only after review and apply. **Stage application defaults** in Monitoring stages built-in values and explicit credential clearing for review; it keeps deployment locks and does not silently restore an older legacy token. Observer mode/polling changes refresh the active snapshot immediately. See [the consolidation audit](#doc-docs-configuration-consolidation).

#### Categories and activation

| Category | Settings and related management | Activation |
|---|---|---|
| Connections | Default ClamD TCP/socket/name/platform/enabled; REST bridge and paths; JDBC, driver, LOB setting and reviewed Flyway baseline | ClamD live; REST/database restart |
| Scanning | Allowed roots, upload limits/path scan/fallback, workers/storage, quarantine, watched-folder policy | Policies live; worker capacity and storage paths restart |
| Identity & API | Local recovery links, LDAP/AD, OIDC, roles, scopes, secret files, API limits and daemon database freshness | Central identity/API settings restart |
| Notifications | Webhook enable/URL; connect/read/DNS/total timeout; bounded workers/queue; internal-address policy | URL/enable live; transport/address policy restart |
| Network | Framework/native/none forwarded handling, canonical HTTPS base URL, context path, secure/SameSite cookies, Java truststore | Restart |
| Monitoring | Prometheus gate/token/polling/management port; daemon config mount paths, inspection/inheritance/polling | Gate/token and observer controls live; clients/paths/management listener restart |
| System | Theme/language defaults, daemon timestamp timezone, protected recovery link | Restart |

Disabled optional features stay collapsed. Enable one to see its inputs. Opening one section collapses the previous section in that category. Advanced options start collapsed. Drafts survive switching tabs and sections. Only explicitly edited keys are submitted; a connection test tests its section's draft without saving it.

The canonical HTTPS application URL, when set, determines OIDC callback base URLs and appears in client instructions. Include a configured context path in it. Leaving it blank uses the address of the current request, including trusted forwarded headers when enabled.

**Apply live** means the running service supports re-reading those settings. **Restart required** means the saved value is staged, while the current running value remains active. Restart with the same Compose file you normally use, for example:

```bash
docker compose -f docker-compose.yaml restart clamav-web-client
```

Changing Compose environment requires **recreation**, not just restart. Changing image code requires rebuilding/recreating; changing GUI configuration requires neither rebuilding nor a helper flag. The page never terminates a healthy application itself.

Webhook private-address policy is privileged, default-deny and startup-bound. When it changes, a newly submitted webhook destination/enable is held until that restart as well. Existing bounded delivery, DNS pinning, redirect restrictions and metadata safeguards remain in force. Enable internal webhooks only for intentional receivers reachable from this container.

#### Optional reverse proxy and API transport

A reverse proxy is optional. Direct HTTP GUI setup and administration work using the published application port. If an operator chooses HTTPS termination at a proxy, that proxy must replace forwarded headers and route to the operator's own application instance; the application never knows or assumes a particular proxy, server address or domain.

The GUI's HTTP confirmation is scoped to authenticated configuration operations. It does not alter `request.isSecure()`, API token checks, scopes or revocation. API Bearer tokens used by CLI/MCP still require HTTPS. For a direct-access deployment that ignores forwarded headers, select `none` under Network; configure TLS separately when using those machine clients. Outbound LDAP/OIDC/Discord transport requirements and webhook SSRF filtering remain unchanged.

#### Upload cleanup and history

**Scanning → Upload cleanup and history** controls immediate clean deletion, the 24-hour upload retention and optional job/audit history durations. Upload retention protects active work; history pruning is disabled by default and requires an explicit positive duration. The upload-cleanup edition added four fields; the current catalogue has 117 fields, including the session durations below. See [behavior, bounds and native scanner migration](#doc-docs-upload-retention).

#### Persistence, encryption and audit

| Path under `/app/conf` | Purpose |
|---|---|
| `configuration-center.properties` | Versioned GUI values; credentials stored as AES-256-GCM ciphertext |
| `configuration-center.key` | Independent 256-bit encryption key; must survive container recreation |
| `configuration-recovery-token` | Separate random owner credential for setup/recovery |
| `configuration-audit.jsonl` | Independent audit of configuration save requests/completion and start requests; records key names, never values |
| `configuration-database-state.properties` | Previous selected database kind/fingerprint; prevents accidental silent fallback |
| `configuration-database-choice.properties` | Explicitly reviewed database selection fingerprint |
| `auth-settings.key` | Existing encryption key for legacy database-managed identity credentials; retain it too |

Back up the **whole conf directory together**, plus the database and data volume. Keep backups encrypted and access restricted. Restoring the properties file without its matching key cannot decrypt credentials; the application fails closed and never generates a substitute key for existing ciphertext. It cannot safely repair a lost key from the GUI. Restore the matched backup or deliberately rebuild configuration from known credentials. If credentials are solely in deployment secret files, preserve those files independently as well.

Blank secret inputs retain the current value. For LDAP/OIDC, this requires an unchanged destination and bind/client identity: changing the LDAP URL, StartTLS, base DN, manager DN or referral policy, or the OIDC issuer or client ID, requires re-entering the credential before Test or Save. The same rule applies in setup/recovery and while a provider is disabled. See [provider secret protection](#doc-docs-provider-secret-binding). Use the explicit **Clear** control to remove a credential; an enabled provider still requires valid credentials. Secret-bearing webhook URLs are also private/write-only. Legacy plaintext webhook destinations are migrated into encrypted central storage on normal startup; deployment values are never copied into the GUI file. Scrape tokens saved by the older integration page remain hashed; newly central-managed tokens are encrypted so both setup and the live gate can use the shared source.

LDAP/OIDC secret files remain supported. A deployment secret-file source locks the matching inline credential too, preventing GUI bypass. Selecting a GUI secret file clears its saved inline credential; entering a new inline credential clears its GUI file path. Re-submitting a file path does not authorize sending the existing credential to a changed provider destination. If a deployment-controlled credential prevents GUI re-entry, update the provider destination and credential together through deployment configuration and recreate the service. Never configure conflicting deployment credential sources.

Optional deployment-only controls:

| Variable / property | Purpose |
|---|---|
| `CLAMAV_CONFIGURATION_FILE` / `clamav.configuration.file` | Alternate configuration file path |
| `CLAMAV_CONFIGURATION_KEY_FILE` / `clamav.configuration.key-file` | Alternate matching encryption key path |
| `CLAMAV_CONFIGURATION_RECOVERY=true` / `clamav.configuration.recovery=true` | Enter protected recovery before attempting the main application |

These bootstrap paths are intentionally not editable inside their own GUI.

#### Database-independent recovery

If DataSource, Flyway or another startup dependency fails, the failed Spring context is closed and the protected listener opens `/setup/` on the application port. It retains the selected database, does not migrate data to H2 and reports application health as DOWN. Correct unlocked configuration, review/apply and choose Start. A database locked by deployment configuration must be corrected in that deployment, followed by recreation.

`/setup/` also remains available alongside a running application, independently of SQL and external identity. Saves from that route use the separate owner credential and require a manual container restart for startup settings. It does not impersonate an application user or bypass the local-admin retention rules. When the database is unavailable, legacy settings stored only in it cannot be displayed by recovery; only explicit edits are saved, leaving those stored rows intact for the next successful startup.

To force recovery after stopping normal startup, add `CLAMAV_CONFIGURATION_RECOVERY: "true"` to the existing service and recreate it. Remove the flag when finished so subsequent restarts follow the normal path. The recovery token has bounded authentication attempts, same-origin checks and no cookie-based authentication. A mismatched token returns **401** with an instance-specific explanation. Eight failed attempts trigger **429 Too Many Requests** with `Retry-After: 60`; the limit is temporary and the credential is retained across restarts. Mount/key permission failures still require host-volume repair; the GUI cannot grant itself filesystem access.

#### Deployment responsibilities and limits

Docker image tags, host listeners, volumes, socket mounts, secret mounts, ownership, networking, ingress certificates and database provisioning stay in Compose/Kubernetes/host configuration. The GUI cannot create those resources. Java truststore settings select an already mounted readable file and keep certificate/hostname validation enabled. JVM `JAVA_TOOL_OPTIONS` truststore overrides remain authoritative.

A different JDBC URL does **not** copy users, jobs, tokens, audit records or schema history. Use a planned database migration and backups. Legacy Flyway baselining remains deliberate and version 1; validation and Hibernate schema checking are not exposed as unsafe GUI toggles. Existing insecure `admin/admin` databases still require controlled account recovery before startup.

Configuration is per instance. This is not a distributed configuration bus. Coordinate file/key backups and restarts explicitly; do not assume changes fan out across replicas. H2 is for single-instance use.

See [every supported field and environment alias](#doc-docs-configuration-reference), [validation results](#doc-docs-configuration-center-validation), [non-root volumes](#doc-docs-non-root-container), [proxy TLS](#doc-docs-reverse-proxy-tls) and [webhook policy](#doc-docs-webhook-resilience).

#### Session limits and revocation (issue #22)

**Network → Reverse proxy & session security → Advanced** includes **Session
idle timeout** (`30m`) and **Absolute session lifetime** (`1h`). The idle timer
slides; the absolute timer always starts at successful login. These work for
local, LDAP and OIDC browser authentication and require a restart after saving.
The GUI accepts 1m–24h idle and 1s–24h absolute age; the application also validates
absolute age at startup. Both settings remain available for direct deployment
with forwarded-header trust disabled.

Local account controls and explicit local/external session revocation are on
**Admin → Users**. See [account changes, IdP limitations and upgrade details](#doc-docs-session-revocation).

#### Limiter capacities (issue #23)

**Identity & API → Local recovery administrator → Advanced** exposes **Maximum tracked login
accounts**. The API section exposes **Maximum tracked scan subjects**. Both
default to 10,000, accept 1–100000 and require restart. At capacity, new keys are
throttled; live budgets remain intact. Scheduled indexed expiry frees unused
state. The existing API requests-per-minute control applies per authenticated
subject, with an anonymous IP fallback. See [bounded limiter behavior](#doc-docs-bounded-limiters).

#### Stable LDAP identity (issue #44)

The LDAP **Advanced → Stable LDAP directory ID** setting (`clamav.identity.ldap.directory-id`) controls the persistent principal namespace. For existing deployments leave it blank and start the upgraded release once with the original LDAP URL and Base DN; Flyway V8 pins that legacy issuer without rehashing users or changing history. Only after that startup should you modify LDAP connection URLs or Base DN. A custom ID is supported only before the directory namespace has been initialized; conflicting edits are rejected at review and startup. An env override `CLAMAV_IDENTITY_LDAP_DIRECTORY_ID` locks this field. More details: [issue #44 guide](#doc-docs-issue44-ldap-stable-directory-id).
<!-- END: docs/CONFIGURATION_CENTER.md -->

<a id="doc-docs-configuration-reference"></a>
<!-- BEGIN: docs/CONFIGURATION_REFERENCE.md -->
### Configuration Center field reference

Generated from `src/main/resources/configuration-center/catalog.json`, the same catalogue used by setup and the administration API. All 128 global fields have one GUI editor. Deployment overrides are read-only; blank credential inputs retain saved secrets. LDAP/OIDC destination or bind/client identity changes require explicit credential re-entry before Test or Save; see [provider secret protection](#doc-docs-provider-secret-binding). See [Configuration Center](#doc-docs-configuration-center) and [the consolidation audit](#doc-docs-configuration-consolidation) and [the complete field audit](#doc-docs-configuration-field-audit).

#### Connections

| Field | Application key | Environment / compatibility input aliases | Default | Activation |
|---|---|---|---|---|
| Enable the default engine | `center.clamd.enabled` | — | `true` | Live |
| Endpoint name | `center.clamd.name` | — | `default` | Live |
| ClamAV host or Unix socket path | `clamav.service.host` | `CLAMAV_HOST` | `localhost` | Live |
| ClamAV port | `clamav.service.port` | `CLAMAV_PORT` | `3310` | Live |
| Daemon platform | `clamav.service.platform` | `CLAMAV_PLATFORM` | `UNIX` | Live |
| Enable the external REST scanner | `clamav.rest.enabled` | `CLAMAV_REST_ENABLED` | `true` | Restart |
| External REST URL | `CLAMAV_REST_URL` | `CLAMAV_REST_URL` | Not configured | Restart |
| API key (private) | `CLAMAV_REST_API_KEY` | `CLAMAV_REST_API_KEY` | Not configured | Restart |
| Authentication header | `CLAMAV_REST_AUTH_MODE` | `CLAMAV_REST_AUTH_MODE` | `x-api-key` | Restart |
| Upload form field | `CLAMAV_REST_FORM_KEY` | `CLAMAV_REST_FORM_KEY` | `FILES` | Restart |
| Request timeout (seconds) | `CLAMAV_REST_TIMEOUT_SECONDS` | `CLAMAV_REST_TIMEOUT_SECONDS` | `10` | Restart |
| Upload timeout (seconds) | `CLAMAV_REST_UPLOAD_TIMEOUT_SECONDS` | `CLAMAV_REST_UPLOAD_TIMEOUT_SECONDS` | `3600` | Restart |
| Maximum report jobs | `CLAMAV_REST_REPORT_MAX_JOBS` | `CLAMAV_REST_REPORT_MAX_JOBS` | `5000` | Restart |
| REST history snapshot cache TTL (ms) | `CLAMAV_REST_HISTORY_CACHE_TTL_MS` | `CLAMAV_REST_HISTORY_CACHE_TTL_MS` | `5000` (1000–30000) | Restart |
| Statistics path | `CLAMAV_REST_STATS_PATH` | `CLAMAV_REST_STATS_PATH` | `/api/v1/stats` | Restart |
| Jobs path | `CLAMAV_REST_JOBS_PATH` | `CLAMAV_REST_JOBS_PATH` | `/api/v1/jobs` | Restart |
| History path | `CLAMAV_REST_HISTORY_PATH` | `CLAMAV_REST_HISTORY_PATH` | `/api/v1/history` | Restart |
| Webhook definitions path | `CLAMAV_REST_WEBHOOKS_PATH` | `CLAMAV_REST_WEBHOOKS_PATH` | `/api/v1/webhooks` | Restart |
| Async scan path | `CLAMAV_REST_SCAN_PATH` | `CLAMAV_REST_SCAN_PATH` | `/api/v1/asyncscan` | Restart |
| Scan history path | `CLAMAV_REST_SCAN_HISTORY_PATH` | `CLAMAV_REST_SCAN_HISTORY_PATH` | `/api/v1/scan-history` | Restart |
| Webhook form field | `CLAMAV_REST_WEBHOOK_FIELD` | `CLAMAV_REST_WEBHOOK_FIELD` | `webhookId` | Restart |
| Database connection URL | `spring.datasource.url` | `SPRING_DATASOURCE_URL` | `jdbc:h2:file:./data/clamav-web-client;MODE=PostgreSQL;DB_CLOSE_DELAY=0` | Restart |
| Database username | `spring.datasource.username` | `SPRING_DATASOURCE_USERNAME` | `sa` | Restart |
| Database password (private) | `spring.datasource.password` | `SPRING_DATASOURCE_PASSWORD` | Not configured | Restart |
| JDBC driver (automatic when blank) | `spring.datasource.driver-class-name` | `SPRING_DATASOURCE_DRIVER_CLASS_NAME` | Not configured | Restart |
| Pool connection timeout (ms) | `spring.datasource.hikari.connection-timeout` | `SPRING_DATASOURCE_HIKARI_CONNECTION_TIMEOUT` | `10000` | Restart |
| Non-contextual JDBC LOB creation | `spring.jpa.properties.hibernate.jdbc.lob.non_contextual_creation` | `SPRING_JPA_PROPERTIES_HIBERNATE_JDBC_LOB_NON_CONTEXTUAL_CREATION` | `true` | Restart |
| Baseline a reviewed legacy database | `spring.flyway.baseline-on-migrate` | `SPRING_FLYWAY_BASELINE_ON_MIGRATE` | `false` | Restart |
| Legacy baseline version | `spring.flyway.baseline-version` | `SPRING_FLYWAY_BASELINE_VERSION` | `1` | Restart |

#### Scanning

| Field | Application key | Environment / compatibility input aliases | Default | Activation |
|---|---|---|---|---|
| Allowed scan roots | `app.allowedScanRoots` | `CLAMAV_ALLOWED_SCAN_ROOTS` | `/scandir` | Live |
| Maximum upload (bytes) | `app.upload.maxBytes` | `CLAMAV_UPLOAD_MAX_BYTES` | `2147483648` | Live |
| Concurrent scan workers | `app.concurrentScans` | `CLAMAV_CONCURRENT_SCANS` | `2` | Restart |
| Upload storage directory | `app.storage.uploadDir` | `CLAMAV_UPLOAD_DIR` | `./data/uploads` | Restart |
| Use native uploaded-path scanning | `app.upload.pathScan.enabled` | `CLAMAV_UPLOAD_PATH_SCAN_ENABLED` | `true` | Live |
| Fall back to INSTREAM | `app.upload.pathScan.fallbackToInstream` | `CLAMAV_UPLOAD_PATH_SCAN_FALLBACK_TO_INSTREAM` | `false` | Live |
| Multipart temporary directory | `spring.servlet.multipart.location` | `SPRING_SERVLET_MULTIPART_LOCATION` | Docker: `/app/data/tmp/multipart`; JAR: OS temp | Restart |
| HTTP file size ceiling | `spring.servlet.multipart.max-file-size` | `SPRING_SERVLET_MULTIPART_MAX_FILE_SIZE` | `2047MB` | Restart |
| HTTP request size ceiling | `spring.servlet.multipart.max-request-size` | `SPRING_SERVLET_MULTIPART_MAX_REQUEST_SIZE` | `2048MB` | Restart |
| Enable quarantine | `app.quarantine.enabled` | `CLAMAV_QUARANTINE_ENABLED` | `false` | Live |
| Quarantine directory | `app.storage.quarantineDir` | `CLAMAV_QUARANTINE_DIR` | `./data/quarantine` | Restart |
| Enable directory watching | `app.watch.enabled` | `CLAMAV_WATCH_ENABLED` | `false` | Live |
| Watch interval (seconds) | `app.watch.pollSeconds` | `CLAMAV_WATCH_POLL_SECONDS` | `30` | Live |

| Delete clean uploads | `app.uploads.deleteClean` | `CLAMAV_UPLOADS_DELETE_CLEAN` | `true` | Live |
| Upload retention (hours) | `app.uploads.retentionHours` | `CLAMAV_UPLOADS_RETENTION_HOURS` | `24` | Live |
| Job history retention (days) | `app.history.jobsRetentionDays` | `CLAMAV_HISTORY_JOBS_RETENTION_DAYS` | `0` (keep history) | Live |
| Audit history retention (days) | `app.history.auditRetentionDays` | `CLAMAV_HISTORY_AUDIT_RETENTION_DAYS` | `0` (keep history) | Live |

#### Identity & API

| Field | Application key | Environment / compatibility input aliases | Default | Activation |
|---|---|---|---|---|
| Enable LDAP | `clamav.identity.ldap.enabled` | `CLAMAV_IDENTITY_LDAP_ENABLED`, `SECURITY_LDAP_ENABLED`, `security.ldap.enabled` | `false` | Restart |
| LDAP URL | `clamav.identity.ldap.url` | `CLAMAV_IDENTITY_LDAP_URL`, `SECURITY_LDAP_URL`, `security.ldap.url` | Not configured | Restart |
| Stable LDAP directory ID (Advanced) | `clamav.identity.ldap.directory-id` | `CLAMAV_IDENTITY_LDAP_DIRECTORY_ID` | Blank; freezes the legacy issuer on first startup with configured LDAP | Restart |
| Base DN | `clamav.identity.ldap.base-dn` | `CLAMAV_IDENTITY_LDAP_BASE_DN`, `SECURITY_LDAP_BASE_DN`, `security.ldap.base-dn` | Not configured | Restart |
| Bind / manager DN | `clamav.identity.ldap.manager-dn` | `CLAMAV_IDENTITY_LDAP_MANAGER_DN`, `SECURITY_LDAP_BIND_DN`, `security.ldap.bind-dn` | Not configured | Restart |
| Bind password (private) | `clamav.identity.ldap.manager-password` | `CLAMAV_IDENTITY_LDAP_MANAGER_PASSWORD`, `SECURITY_LDAP_BIND_PASSWORD`, `security.ldap.bind-password` | Not configured | Restart |
| Bind password file | `clamav.identity.ldap.manager-password-file` | `CLAMAV_IDENTITY_LDAP_MANAGER_PASSWORD_FILE` | Not configured | Restart |
| User search base | `clamav.identity.ldap.user-search-base` | `CLAMAV_IDENTITY_LDAP_USER_SEARCH_BASE`, `SECURITY_LDAP_USER_SEARCH_BASE`, `security.ldap.user-search-base` | Not configured | Restart |
| User search filter | `clamav.identity.ldap.user-search-filter` | `CLAMAV_IDENTITY_LDAP_USER_SEARCH_FILTER`, `SECURITY_LDAP_USER_SEARCH_FILTER`, `security.ldap.user-search-filter` | `(uid={0})` | Restart |
| Group search base | `clamav.identity.ldap.group-search-base` | `CLAMAV_IDENTITY_LDAP_GROUP_SEARCH_BASE`, `SECURITY_LDAP_GROUP_SEARCH_BASE`, `security.ldap.group-search-base` | Not configured | Restart |
| Group search filter | `clamav.identity.ldap.group-search-filter` | `CLAMAV_IDENTITY_LDAP_GROUP_SEARCH_FILTER`, `SECURITY_LDAP_GROUP_SEARCH_FILTER`, `security.ldap.group-search-filter` | Not configured | Restart |
| Group member attribute | `clamav.identity.ldap.group-member-attribute` | `CLAMAV_IDENTITY_LDAP_GROUP_MEMBER_ATTRIBUTE` | `member` | Restart |
| Group name attribute | `clamav.identity.ldap.group-name-attribute` | `CLAMAV_IDENTITY_LDAP_GROUP_NAME_ATTRIBUTE` | `cn` | Restart |
| Use StartTLS | `clamav.identity.ldap.start-tls` | `CLAMAV_IDENTITY_LDAP_START_TLS` | `false` | Restart |
| Pool LDAP connections | `clamav.identity.ldap.pooled` | `CLAMAV_IDENTITY_LDAP_POOLED` | `false` | Restart |
| Search nested groups | `clamav.identity.ldap.nested-groups` | `CLAMAV_IDENTITY_LDAP_NESTED_GROUPS` | `false` | Restart |
| Maximum nested-group depth | `clamav.identity.ldap.max-nested-depth` | `CLAMAV_IDENTITY_LDAP_MAX_NESTED_DEPTH` | `3` | Restart |
| LDAP referrals | `clamav.identity.ldap.referrals` | `CLAMAV_IDENTITY_LDAP_REFERRALS` | `ignore` | Restart |
| Connect timeout (ms) | `clamav.identity.ldap.connect-timeout-millis` | `CLAMAV_IDENTITY_LDAP_CONNECT_TIMEOUT_MILLIS` | `5000` | Restart |
| Read timeout (ms) | `clamav.identity.ldap.read-timeout-millis` | `CLAMAV_IDENTITY_LDAP_READ_TIMEOUT_MILLIS` | `5000` | Restart |
| Viewer groups | `clamav.identity.ldap.groups.viewer` | `CLAMAV_IDENTITY_LDAP_GROUPS_VIEWER` | Not configured | Restart |
| Operator groups | `clamav.identity.ldap.groups.operator` | `CLAMAV_IDENTITY_LDAP_GROUPS_OPERATOR` | Not configured | Restart |
| Admin groups | `clamav.identity.ldap.groups.admin` | `CLAMAV_IDENTITY_LDAP_GROUPS_ADMIN` | Not configured | Restart |
| Enable SSO | `clamav.identity.oidc.enabled` | `CLAMAV_IDENTITY_OIDC_ENABLED` | `false` | Restart |
| Issuer URL | `clamav.identity.oidc.issuer` | `CLAMAV_IDENTITY_OIDC_ISSUER`, `spring.security.oauth2.client.provider.oidc.issuer-uri`, `SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI` | Not configured | Restart |
| Client ID | `clamav.identity.oidc.client-id` | `CLAMAV_IDENTITY_OIDC_CLIENT_ID`, `spring.security.oauth2.client.registration.oidc.client-id`, `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_ID` | Not configured | Restart |
| Client secret (private) | `clamav.identity.oidc.client-secret` | `CLAMAV_IDENTITY_OIDC_CLIENT_SECRET`, `spring.security.oauth2.client.registration.oidc.client-secret`, `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_SECRET` | Not configured | Restart |
| Client secret file | `clamav.identity.oidc.client-secret-file` | `CLAMAV_IDENTITY_OIDC_CLIENT_SECRET_FILE` | Not configured | Restart |
| Requested scopes | `clamav.identity.oidc.scopes` | `CLAMAV_IDENTITY_OIDC_SCOPES`, `spring.security.oauth2.client.registration.oidc.scope`, `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_SCOPE` | `openid,profile,email,groups` | Restart |
| Groups claim | `clamav.identity.oidc.groups-claim` | `CLAMAV_IDENTITY_OIDC_GROUPS_CLAIM` | `groups` | Restart |
| Login button label | `clamav.identity.oidc.button-label` | `CLAMAV_IDENTITY_OIDC_BUTTON_LABEL` | `Sign in with SSO` | Restart |
| Logout mode | `clamav.identity.oidc.logout-mode` | `CLAMAV_IDENTITY_OIDC_LOGOUT_MODE` | `local` | Restart |
| Viewer groups | `clamav.identity.oidc.groups.viewer` | `CLAMAV_IDENTITY_OIDC_GROUPS_VIEWER` | Not configured | Restart |
| Operator groups | `clamav.identity.oidc.groups.operator` | `CLAMAV_IDENTITY_OIDC_GROUPS_OPERATOR` | Not configured | Restart |
| Admin groups | `clamav.identity.oidc.groups.admin` | `CLAMAV_IDENTITY_OIDC_GROUPS_ADMIN` | Not configured | Restart |
| Scan requests per minute | `api.v1.scan-rate-limit-per-minute` | `API_V1_SCAN_RATE_LIMIT_PER_MINUTE` | `30` | Restart |
| Maximum API page size | `api.v1.max-page-size` | `API_V1_MAX_PAGE_SIZE` | `100` | Restart |
| Maximum signature age (hours) | `api.v1.clamd.max-database-age-hours` | `API_V1_CLAMD_MAX_DATABASE_AGE_HOURS` | `168` | Restart |

#### Notifications

| Field | Application key | Environment / compatibility input aliases | Default | Activation |
|---|---|---|---|---|
| Enable notifications | `app.webhook.enabled` | `CLAMAV_WEBHOOK_ENABLED` | `false` | Live |
| Webhook URL (private) | `app.webhook.url` | `CLAMAV_WEBHOOK_URL` | Not configured | Live |
| Connect timeout | `clamav.webhook.connect-timeout` | `CLAMAV_WEBHOOK_CONNECT_TIMEOUT` | `5s` | Restart |
| Response timeout | `clamav.webhook.read-timeout` | `CLAMAV_WEBHOOK_READ_TIMEOUT` | `10s` | Restart |
| DNS timeout | `clamav.webhook.dns-timeout` | `CLAMAV_WEBHOOK_DNS_TIMEOUT` | `5s` | Restart |
| Overall active delivery deadline | `clamav.webhook.delivery-timeout` | `CLAMAV_WEBHOOK_DELIVERY_TIMEOUT` | `20s` | Restart |
| Delivery workers | `clamav.webhook.workers` | `CLAMAV_WEBHOOK_WORKERS` | `2` | Restart |
| Pending delivery capacity | `clamav.webhook.queue-capacity` | `CLAMAV_WEBHOOK_QUEUE_CAPACITY` | `100` | Restart |
| Allow internal webhook receivers | `clamav.webhook.allow-private-addresses` | `CLAMAV_WEBHOOK_ALLOW_PRIVATE_ADDRESSES` | `false` | Restart |

#### Network

| Field | Application key | Environment / compatibility input aliases | Default | Activation |
|---|---|---|---|---|
| Forwarded-header strategy | `server.forward-headers-strategy` | `SERVER_FORWARD_HEADERS_STRATEGY` | `none` | Restart |
| Proxy peer allowlist | `server.tomcat.remoteip.internal-proxies` | `SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES` | `(?!)` (trust nobody) | Restart |
| Additional proxy chain allowlist | `server.tomcat.remoteip.trusted-proxies` | `SERVER_TOMCAT_REMOTEIP_TRUSTED_PROXIES` | `(?!)` (trust nobody) | Restart |
| Application HTTPS base URL | `clamav.public-url` | `CLAMAV_PUBLIC_URL` | Not configured | Restart |
| URL prefix | `server.servlet.context-path` | `SERVER_SERVLET_CONTEXT_PATH` | Not configured | Restart |
| Require HTTPS for session cookies | `server.servlet.session.cookie.secure` | `SERVER_SERVLET_SESSION_COOKIE_SECURE` | `true` | Restart |
| Cookie SameSite policy | `server.servlet.session.cookie.same-site` | `SERVER_SERVLET_SESSION_COOKIE_SAME_SITE` | `lax` | Restart |
| Java truststore path | `javax.net.ssl.trustStore` | `CLAMAV_TRUSTSTORE_PATH` | Not configured | Restart |
| Truststore password (private) | `javax.net.ssl.trustStorePassword` | `CLAMAV_TRUSTSTORE_PASSWORD` | Not configured | Restart |
| Truststore type | `javax.net.ssl.trustStoreType` | `CLAMAV_TRUSTSTORE_TYPE` | `PKCS12` | Restart |

#### Monitoring

| Field | Application key | Environment / compatibility input aliases | Default | Activation |
|---|---|---|---|---|
| Enable Prometheus scraping | `clamav.metrics.enabled` | `CLAMAV_METRICS_ENABLED` | `false` | Live |
| Scrape token (private) | `clamav.metrics.scrape-token` | `CLAMAV_METRICS_SCRAPE_TOKEN` | Not configured | Live |
| ClamD telemetry interval (ms) | `clamav.metrics.clamd-poll-ms` | `CLAMAV_METRICS_CLAMD_POLL_MS` | `30000` | Restart |
| Native ClamdTop idle timeout (seconds) | `clamav.clamdtop.idle-timeout-seconds` | `CLAMAV_CLAMDTOP_IDLE_TIMEOUT_SECONDS` | `180` (range 1–86400) | Restart |
| Distinct exact signature labels | `clamav.metrics.signatures.max-distinct` | `CLAMAV_METRICS_SIGNATURES_MAX_DISTINCT` | `100` (plus `other` and `unknown`) | Restart |
| Maximum polled endpoints | `clamav.metrics.clamd-max-endpoints` | `CLAMAV_METRICS_CLAMD_MAX_ENDPOINTS` | `12` | Restart |
| Separate management listener port (optional) | `management.server.port` | `MANAGEMENT_SERVER_PORT` | Not configured | Restart |
| Enable configuration observation | `center.observer.enabled` | `CLAMAV_CONFIG_OBSERVER_ENABLED` | `true` | Live |
| Mounted clamd.conf path | `clamav.config.clamd-path` | `CLAMAV_CONFIG_PATH` | Not configured | Restart |
| Mounted freshclam.conf path | `clamav.config.freshclam-path` | `FRESHCLAM_CONFIG_PATH` | Not configured | Restart |
| Synchronize discovered endpoint and policy | `clamav.config.discovery-enabled` | `CLAMAV_CONFIG_DISCOVERY_ENABLED` | `true` | Live |
| Configuration interval (ms) | `clamav.config.poll-ms` | `CLAMAV_CONFIG_POLL_MS` | `30000` | Live |

#### System

| Field | Application key | Environment / compatibility input aliases | Default | Activation |
|---|---|---|---|---|
| Default theme | `clamav.ui.default-theme` | `CLAMAV_UI_DEFAULT_THEME` | `system` | Restart |
| Default language | `clamav.ui.default-language` | `CLAMAV_UI_DEFAULT_LANGUAGE` | `en` | Restart |
| Daemon database timestamp timezone | `api.v1.clamd.database-timezone` | `API_V1_CLAMD_DATABASE_TIMEZONE` | `UTC` | Restart |

#### Identity validation and display

LDAP contains its existing 20 runtime options plus the stable directory identity setting plus the inline and mounted-file credential sources. OIDC contains all 10 runtime options plus its two credential sources. All former Authentication form options appear together when a provider is enabled. Nested depth appears when nesting is enabled; secret-file paths remain under Advanced.

- LDAP nesting depth: **1–8**; connect/read timeouts: **1000–30000 ms**.
- Group filter: blank uses the member attribute; `{0}` is the user DN and `{1}` is the login name.
- Group member/name attributes, pooling, referrals, StartTLS and exact role maps share runtime validation.
- OIDC scopes accept commas or spaces, require `openid`, and are saved in canonical form.
- Group claim, button label and local/provider logout behavior are editable in the same central section.
- Standard `SPRING_SECURITY_OAUTH2_*` aliases remain accepted deployment inputs. GUI values bind only their application namespace, so partial disabled drafts cannot create incomplete Spring registrations.
- Connection tests validate drafts and transport, not actual end-user authorization. Verify real LDAP/SSO sign-in and group mappings separately.

See [the complete guide](#doc-docs-complete-user-guide) for per-field meaning and [validation](#doc-docs-configuration-center-validation) for the tested scope.

#### Validated limits

API page size: 1–500. Metrics endpoint slots: 1–12. Watch interval: 30–3600 seconds, checked with a one-second scheduler tick. Watch polls traverse the complete tree without overlapping; large traversals can extend the effective interval. See [watcher coverage and retry behavior](#doc-docs-watcher-reliability). REST multipart field names must start with a letter and contain at most 51 letters, digits, underscores or hyphens. REST paths require valid absolute URI path syntax without traversal or query components. Upload and quarantine directories cannot be blank. Flyway baseline versions must be numeric; enabling legacy baselining still requires version 1 and an acknowledged backup.

#### Database test budgets

The pool connection timeout also supplies the database Test connection budget, clamped to 1–30 seconds for interactive tests. The outer test deadline adds five seconds; the default is 15 seconds. PostgreSQL uses seconds, while MySQL/MariaDB use milliseconds. New H2 databases are reported as not initialized, not falsely verified. See [database connection tests](#doc-docs-database-connection-tests).

#### Upload cleanup and history

Clean uploaded copies are deleted after completion by default. Infected copies are quarantined or deleted. Upload retention is 1–8760 hours, with active jobs and copies in progress protected. Job/audit history retention is 0–3650 days; 0 disables history pruning. See [upload retention and native scanner migration](#doc-docs-upload-retention).
<!-- END: docs/CONFIGURATION_REFERENCE.md -->

<a id="doc-docs-configuration-field-audit"></a>
<!-- BEGIN: docs/CONFIGURATION_FIELD_AUDIT.md -->
### Configuration Center: complete field audit (v2.1.0)

Issue #44 adds an optional restart-bound LDAP directory identity field, bringing the current catalog to **128 fields**. It freezes the historic issuer (or a new-installation explicit ID) in Flyway V8, so later LDAP URL/base-DN changes do not change established principal hashes. See [LDAP stable directory ID](#doc-docs-issue44-ldap-stable-directory-id) for migration precautions and tests. Historical field counts below remain scoped to their original audits.

Issue #23 adds two restart-bound limiter capacities, bringing the current catalogue to **117 fields** (23 live, 94 restart-bound). Generic persistence/precedence and actual consumer checks cover both. [Bounded limiter validation](docs/security/bounded-limiters-validation.json) records the current 832-test build and packaged HTTP checks. Historical counts and browser audits below retain their edition scope.

Issue #22 adds two restart-bound session durations, bringing the current catalogue to **115 fields** (23 live, 92 restart-bound). Both join the generic review/persistence and override checks. Current Java and packaged HTTP evidence, together with the Chromium environment limitation, is in [session revocation validation](docs/security/session-revocation-validation.json). The historical browser field audit below retains its original scope.

Issue #13 adds two proxy allowlist fields, bringing the current catalogue to **109 fields** (19 live, 90 restart-bound). The original audit below covered 107 fields. Current forwarding regressions and all-fields persistence/precedence checks are recorded in [issue #13 validation](docs/security/forwarded-header-trust-validation.json).

Current issue #18 adds four live cleanup/history fields, bringing the catalog to **113**. They participate in the generic field review/persistence and override tests; [upload-specific behavior and results](#doc-docs-upload-retention) cover their runtime use. Historical baseline counts below describe the earlier audit.


The audit covers all **107 fields**, across seven categories: **19 live** and **88 restart-bound**. It checks the global editor, review/apply boundary, encrypted credential storage, deployment precedence, startup snapshots and runtime consumers. The application still builds directly with:

```bash
docker build --pull -t clamav-web-client:2.1.1-local .
```

#### Corrections found by the audit

- Disabled engines were still accepted by browser and watcher submission paths. The shared scan service now rejects them before writing files or jobs; execution also rechecks queued jobs before contacting ClamD.
- Renaming the primary engine could bypass daemon-derived size/exclusion policy, which used its old literal name. Policy now follows the primary engine record.
- A primary-engine name colliding with an additional engine could be saved before the database rejected the live change. Review and apply now reject the collision first.
- Watch intervals such as 45 seconds were rounded up by a fixed 30-second schedule. A one-second tick now honors the selected interval. Supported values remain 30–3600 seconds.
- Watch files were marked processed before successful job creation. Issue #17 now commits a durable job and its fingerprint together, preserving the old fingerprint on failure. Polling now resumes traversal over bounded scheduler ticks and loads fingerprint markers in small batches, rather than preloading the entire directory history. Disabled engines remain skipped; hourly cleanup prunes absent paths. See [watcher reliability](#doc-docs-watcher-reliability) and [incremental-watcher validation](#doc-watcher-incremental-validation).
- The form allowed page sizes above the API's 500-row ceiling and more than the metrics collector's 12 endpoint slots. GUI validation now matches both supported limits.
- Invalid REST multipart field names could be silently replaced with defaults. Invalid path whitespace/percent escapes could fail only when making a request. Review now rejects those inputs; the adapter also validates path syntax at construction.
- Blank storage locations and invalid Flyway baseline version text are rejected before saving.

#### Verification

`ConfigurationAllFieldsTest` has 215 checks: one review/save/activation test and one deployment-alias/locking test for each field, plus invalid-value regressions. It reopens the actual encrypted configuration files, verifies live versus startup values and confirms that blank secrets retain credentials. Existing core tests cover explicit clearing, optimistic revisions, key loss, ciphertext tampering and independent audit records.

`ConfigurationConsumerWiringTest` exercises real Spring Boot binding and service behavior. `scripts/test_configuration_center_all_fields.py` visits every control in Chromium, including conditional and advanced fields, saves a multi-category draft, recreates the actual packaged application and checks its behavior over HTTP. It uses temporary data, synthetic credentials, a ClamD protocol fixture and a self-signed HTTPS REST receiver. No public DNS or nginx is involved.

The former Settings and Authentication bookmarks redirect to the central editor. Daemon status/files and monitoring/client pages contain no global configuration form; retired global POST writers cannot change settings. Additional endpoints, accounts, API credentials and watched-directory records remain operational resources with their own management screens. They do not provide a second editor for the corresponding global defaults.

Results and commands for the original field audit are recorded in [Configuration Center validation](#doc-docs-configuration-center-validation). For the current beta2 source candidate, consult [post-audit validation](#doc-post-audit-fixes-validation-results) and [the latest quarantine/transaction validation](#doc-quarantine-tx-validation), which explicitly list checks not yet executed. The earlier server-package JSON report was a generated deployment artifact and is **not included in this source ZIP**; no current package verification is implied by that historical report. The original field audit did not exercise external PostgreSQL/MySQL/MariaDB servers, real identity providers or Docker, and five AF_UNIX client cases remained skipped there; its TCP ClamD fixtures and other reported tests ran.

#### Per-field wiring and evidence

Every row additionally receives both exhaustive storage/override checks and the real-browser control inspection. Runtime evidence uses representative valid values and boundary cases; it does not assert every possible deployment combination.


##### Connections (28)

| Application key | Activation | Runtime consumer | Runtime evidence |
|---|---|---|---|
| `center.clamd.enabled` | Live | EndpointService; ClamavClientProvider; ScanJobService; DaemonScanPolicy | Primary-engine HTTP regression; disabled-engine and renamed-engine tests |
| `center.clamd.name` | Live | EndpointService; ClamavClientProvider; ScanJobService; DaemonScanPolicy | Primary-engine HTTP regression; disabled-engine and renamed-engine tests |
| `clamav.service.host` | Live | EndpointService; ClamavClientProvider; ScanJobService; DaemonScanPolicy | Primary-engine HTTP regression; disabled-engine and renamed-engine tests |
| `clamav.service.port` | Live | EndpointService; ClamavClientProvider; ScanJobService; DaemonScanPolicy | Primary-engine HTTP regression; disabled-engine and renamed-engine tests |
| `clamav.service.platform` | Live | EndpointService; ClamavClientProvider; ScanJobService; DaemonScanPolicy | Primary-engine HTTP regression; disabled-engine and renamed-engine tests |
| `clamav.rest.enabled` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_URL` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_API_KEY` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_ALLOW_INSECURE` | Restart | RestTransportPolicy; RestApiBridge; RestApiConfig; ConfigurationConnectionTester | Default-deny non-loopback HTTP with API key; GUI persistence/env override, fail-fast and response isolation tests |
| `CLAMAV_REST_AUTH_MODE` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_FORM_KEY` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_TIMEOUT_SECONDS` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_UPLOAD_TIMEOUT_SECONDS` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_REPORT_MAX_JOBS` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_HISTORY_CACHE_TTL_MS` | Restart | RestJobHistoryCache; RestMonitorController | Shared history cache and concurrency regression tests; restart to apply; Docker environment override wins |
| `CLAMAV_REST_STATS_PATH` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_JOBS_PATH` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_HISTORY_PATH` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_WEBHOOKS_PATH` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_SCAN_PATH` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_SCAN_HISTORY_PATH` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `CLAMAV_REST_WEBHOOK_FIELD` | Restart | RestApiBridge; RestMonitorController | Saved-value HTTP receiver tests for all paths, headers, form fields, limits and distinct deadlines; packaged self-signed HTTPS receiver |
| `spring.datasource.url` | Restart | Spring DataSource/Hikari; Flyway; Hibernate | Saved-property binding, real authenticated H2 connections and migration to V4; existing fresh/legacy H2 migration regressions |
| `spring.datasource.username` | Restart | Spring DataSource/Hikari; Flyway; Hibernate | Saved-property binding, real authenticated H2 connections and migration to V4; existing fresh/legacy H2 migration regressions |
| `spring.datasource.password` | Restart | Spring DataSource/Hikari; Flyway; Hibernate | Saved-property binding, real authenticated H2 connections and migration to V4; existing fresh/legacy H2 migration regressions |
| `spring.datasource.driver-class-name` | Restart | Spring DataSource/Hikari; Flyway; Hibernate | Saved-property binding, real authenticated H2 connections and migration to V4; existing fresh/legacy H2 migration regressions |
| `spring.datasource.hikari.connection-timeout` | Restart | Spring DataSource/Hikari; Flyway; Hibernate | Saved-property binding, real authenticated H2 connections and migration to V4; existing fresh/legacy H2 migration regressions |
| `spring.jpa.properties.hibernate.jdbc.lob.non_contextual_creation` | Restart | Spring DataSource/Hikari; Flyway; Hibernate | Saved-property binding, real authenticated H2 connections and migration to V4; existing fresh/legacy H2 migration regressions |
| `spring.flyway.baseline-on-migrate` | Restart | Spring DataSource/Hikari; Flyway; Hibernate | Saved-property binding, real authenticated H2 connections and migration to V4; existing fresh/legacy H2 migration regressions |
| `spring.flyway.baseline-version` | Restart | Spring DataSource/Hikari; Flyway; Hibernate | Saved-property binding, real authenticated H2 connections and migration to V4; existing fresh/legacy H2 migration regressions |

The database keys above also have [dedicated probe/startup validation](#doc-docs-database-connection-tests): unsaved draft testing, safe diagnostics, explicit driver selection, driver-specific timeout units, H2 initialization handling and native MySQL/MariaDB startup/retest round trips.

##### Scanning (12)

| Application key | Activation | Runtime consumer | Runtime evidence |
|---|---|---|---|
| `app.allowedScanRoots` | Live | SettingsService; ScanJobService; ScanExecutionService; DaemonScanPolicy | Real filesystem upload/size/root checks; worker-pool capture; packaged INSTREAM/path/fallback scans |
| `app.upload.maxBytes` | Live | SettingsService; ScanJobService; ScanExecutionService; DaemonScanPolicy | Real filesystem upload/size/root checks; worker-pool capture; packaged INSTREAM/path/fallback scans |
| `app.concurrentScans` | Restart | SettingsService; ScanJobService; ScanExecutionService; DaemonScanPolicy | Real filesystem upload/size/root checks; worker-pool capture; packaged INSTREAM/path/fallback scans |
| `app.storage.uploadDir` | Restart | SettingsService; ScanJobService; ScanExecutionService; DaemonScanPolicy | Real filesystem upload/size/root checks; worker-pool capture; packaged INSTREAM/path/fallback scans |
| `app.upload.pathScan.enabled` | Live | SettingsService; ScanJobService; ScanExecutionService; DaemonScanPolicy | Real filesystem upload/size/root checks; worker-pool capture; packaged INSTREAM/path/fallback scans |
| `app.upload.pathScan.fallbackToInstream` | Live | SettingsService; ScanJobService; ScanExecutionService; DaemonScanPolicy | Real filesystem upload/size/root checks; worker-pool capture; packaged INSTREAM/path/fallback scans |
| `spring.servlet.multipart.location` | Restart | Spring Boot MultipartProperties; Docker private spool fallback; ConfigurationSource startup property | New field; absolute private pre-created path, explicit deployment alias locks; blank uses OS temp |
| `spring.servlet.multipart.max-file-size` | Restart | SettingsService; ScanJobService; ScanExecutionService; DaemonScanPolicy | Real filesystem upload/size/root checks; worker-pool capture; packaged INSTREAM/path/fallback scans |
| `spring.servlet.multipart.max-request-size` | Restart | SettingsService; ScanJobService; ScanExecutionService; DaemonScanPolicy | Real filesystem upload/size/root checks; worker-pool capture; packaged INSTREAM/path/fallback scans |
| `app.quarantine.enabled` | Live | SettingsService; QuarantineService | Real enabled/disabled file moves; packaged detected uploads into the saved directory |
| `app.storage.quarantineDir` | Restart | SettingsService; QuarantineService | Real enabled/disabled file moves; packaged detected uploads into the saved directory |
| `app.watch.enabled` | Live | SettingsService; WatcherService | Clock-controlled due-time checks; disabled endpoint, failed enqueue and successful enqueue tests |
| `app.watch.pollSeconds` | Live | SettingsService; WatcherService | Clock-controlled due-time checks; disabled endpoint, failed enqueue and successful enqueue tests |

##### Identity & API (37)

| Application key | Activation | Runtime consumer | Runtime evidence |
|---|---|---|---|
| `clamav.identity.ldap.enabled` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.url` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.base-dn` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.manager-dn` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.manager-password` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.manager-password-file` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.user-search-base` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.user-search-filter` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.group-search-base` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.group-search-filter` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.group-member-attribute` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.group-name-attribute` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.start-tls` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.pooled` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.nested-groups` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.max-nested-depth` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.referrals` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.connect-timeout-millis` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.read-timeout-millis` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.groups.viewer` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.groups.operator` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.ldap.groups.admin` | Restart | AuthenticationSettingsService; IdentityProperties; DynamicLdapAuthenticationProvider | All-field storage/override tests; existing LDAP compatibility, group-resolution and upgrade browser regressions |
| `clamav.identity.oidc.enabled` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.issuer` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.client-id` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.client-secret` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.client-secret-file` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.scopes` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.groups-claim` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.button-label` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.logout-mode` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.groups.viewer` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.groups.operator` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `clamav.identity.oidc.groups.admin` | Restart | AuthenticationSettingsService; IdentityProperties; LazyOidcClientRegistrationRepository | All-field storage/override tests; existing OIDC compatibility, registration, group and disabled-draft regressions |
| `api.v1.scan-rate-limit-per-minute` | Restart | ScanRateLimitFilter; ApiV1Controller | Saved-value rate filter, accepted/rejected pagination and timezone-aware stale-daemon health; packaged HTTP pagination |
| `api.v1.max-page-size` | Restart | ScanRateLimitFilter; ApiV1Controller | Saved-value rate filter, accepted/rejected pagination and timezone-aware stale-daemon health; packaged HTTP pagination |
| `api.v1.clamd.max-database-age-hours` | Restart | ScanRateLimitFilter; ApiV1Controller | Saved-value rate filter, accepted/rejected pagination and timezone-aware stale-daemon health; packaged HTTP pagination |

##### Notifications (9)

| Application key | Activation | Runtime consumer | Runtime evidence |
|---|---|---|---|
| `app.webhook.enabled` | Live | SettingsService; NotificationService; WebhookNotificationProperties; WebhookDeliveryClient; WebhookAddressPolicy | Saved duration/pool/policy binding and dispatch; existing real timeout, saturation, DNS, address-policy and delivery tests |
| `app.webhook.url` | Live | SettingsService; NotificationService; WebhookNotificationProperties; WebhookDeliveryClient; WebhookAddressPolicy | Saved duration/pool/policy binding and dispatch; existing real timeout, saturation, DNS, address-policy and delivery tests |
| `clamav.webhook.connect-timeout` | Restart | SettingsService; NotificationService; WebhookNotificationProperties; WebhookDeliveryClient; WebhookAddressPolicy | Saved duration/pool/policy binding and dispatch; existing real timeout, saturation, DNS, address-policy and delivery tests |
| `clamav.webhook.read-timeout` | Restart | SettingsService; NotificationService; WebhookNotificationProperties; WebhookDeliveryClient; WebhookAddressPolicy | Saved duration/pool/policy binding and dispatch; existing real timeout, saturation, DNS, address-policy and delivery tests |
| `clamav.webhook.dns-timeout` | Restart | SettingsService; NotificationService; WebhookNotificationProperties; WebhookDeliveryClient; WebhookAddressPolicy | Saved duration/pool/policy binding and dispatch; existing real timeout, saturation, DNS, address-policy and delivery tests |
| `clamav.webhook.delivery-timeout` | Restart | SettingsService; NotificationService; WebhookNotificationProperties; WebhookDeliveryClient; WebhookAddressPolicy | Saved duration/pool/policy binding and dispatch; existing real timeout, saturation, DNS, address-policy and delivery tests |
| `clamav.webhook.workers` | Restart | SettingsService; NotificationService; WebhookNotificationProperties; WebhookDeliveryClient; WebhookAddressPolicy | Saved duration/pool/policy binding and dispatch; existing real timeout, saturation, DNS, address-policy and delivery tests |
| `clamav.webhook.queue-capacity` | Restart | SettingsService; NotificationService; WebhookNotificationProperties; WebhookDeliveryClient; WebhookAddressPolicy | Saved duration/pool/policy binding and dispatch; existing real timeout, saturation, DNS, address-policy and delivery tests |
| `clamav.webhook.allow-private-addresses` | Restart | SettingsService; NotificationService; WebhookNotificationProperties; WebhookDeliveryClient; WebhookAddressPolicy | Saved duration/pool/policy binding and dispatch; existing real timeout, saturation, DNS, address-policy and delivery tests |

##### Network (8)

| Application key | Activation | Runtime consumer | Runtime evidence |
|---|---|---|---|
| `server.forward-headers-strategy` | Restart | Spring ServerProperties; servlet session; UiModelAdvice | Real Boot binder; packaged context-path recreation; existing proxy/direct TLS tests |
| `clamav.public-url` | Restart | UiModelAdvice; OIDC callback/logout helpers | Saved-value model check; existing callback/logout and context-path regressions |
| `server.servlet.context-path` | Restart | Spring ServerProperties; servlet session; UiModelAdvice | Real Boot binder; packaged context-path recreation; existing proxy/direct TLS tests |
| `server.servlet.session.cookie.secure` | Restart | Spring ServerProperties; servlet session; UiModelAdvice | Real Boot binder; packaged context-path recreation; existing proxy/direct TLS tests |
| `server.servlet.session.cookie.same-site` | Restart | Spring ServerProperties; servlet session; UiModelAdvice | Real Boot binder; packaged context-path recreation; existing proxy/direct TLS tests |
| `javax.net.ssl.trustStore` | Restart | ConfigurationEnvironmentPostProcessor; ConfigurationSource; JSSE | GUI-saved file, password and PKCS12 type used by the packaged REST client against a self-signed HTTPS receiver |
| `javax.net.ssl.trustStorePassword` | Restart | ConfigurationEnvironmentPostProcessor; ConfigurationSource; JSSE | GUI-saved file, password and PKCS12 type used by the packaged REST client against a self-signed HTTPS receiver |
| `javax.net.ssl.trustStoreType` | Restart | ConfigurationEnvironmentPostProcessor; ConfigurationSource; JSSE | GUI-saved file, password and PKCS12 type used by the packaged REST client against a self-signed HTTPS receiver |

##### Monitoring (10)

| Application key | Activation | Runtime consumer | Runtime evidence |
|---|---|---|---|
| `clamav.metrics.enabled` | Live | IntegrationSettingsService; PrometheusAccessFilter; ClamdMetricsCollector; Boot management server | Live real token gate; saved-value scheduled collector/endpoint cap; separate management HTTP listener after recreation |
| `clamav.metrics.scrape-token` | Live | IntegrationSettingsService; PrometheusAccessFilter; ClamdMetricsCollector; Boot management server | Live real token gate; saved-value scheduled collector/endpoint cap; separate management HTTP listener after recreation |
| `clamav.metrics.clamd-poll-ms` | Restart | IntegrationSettingsService; PrometheusAccessFilter; ClamdMetricsCollector; Boot management server | Live real token gate; saved-value scheduled collector/endpoint cap; separate management HTTP listener after recreation |
| `clamav.clamdtop.idle-timeout-seconds` | Restart | NativeClamdtopWebSocket @Value injection; scheduled idle reaper | GUI save/reload and deployment-override tests; runtime constructor validation (1–86400) and session lifecycle tests |
| `clamav.metrics.clamd-max-endpoints` | Restart | IntegrationSettingsService; PrometheusAccessFilter; ClamdMetricsCollector; Boot management server | Live real token gate; saved-value scheduled collector/endpoint cap; separate management HTTP listener after recreation |
| `management.server.port` | Restart | IntegrationSettingsService; PrometheusAccessFilter; ClamdMetricsCollector; Boot management server | Live real token gate; saved-value scheduled collector/endpoint cap; separate management HTTP listener after recreation |
| `center.observer.enabled` | Live | ClamdConfigurationObserver; IntegrationSettingsService; EndpointService | Actual clamd/freshclam file parsing, immediate mode/poll changes and existing synchronization tests |
| `clamav.config.clamd-path` | Restart | ClamdConfigurationObserver; IntegrationSettingsService; EndpointService | Actual clamd/freshclam file parsing, immediate mode/poll changes and existing synchronization tests |
| `clamav.config.freshclam-path` | Restart | ClamdConfigurationObserver; IntegrationSettingsService; EndpointService | Actual clamd/freshclam file parsing, immediate mode/poll changes and existing synchronization tests |
| `clamav.config.discovery-enabled` | Live | ClamdConfigurationObserver; IntegrationSettingsService; EndpointService | Actual clamd/freshclam file parsing, immediate mode/poll changes and existing synchronization tests |
| `clamav.config.poll-ms` | Live | ClamdConfigurationObserver; IntegrationSettingsService; EndpointService | Actual clamd/freshclam file parsing, immediate mode/poll changes and existing synchronization tests |

##### System (3)

| Application key | Activation | Runtime consumer | Runtime evidence |
|---|---|---|---|
| `clamav.ui.default-theme` | Restart | ClamAVWebClientAppConfig; UiModelAdvice; ApiV1Controller; ClamdMetricsCollector | Saved default locale/theme in actual HTML; daemon timestamp conversion in API and metrics tests |
| `clamav.ui.default-language` | Restart | ClamAVWebClientAppConfig; UiModelAdvice; ApiV1Controller; ClamdMetricsCollector | Saved default locale/theme in actual HTML; daemon timestamp conversion in API and metrics tests |
| `api.v1.clamd.database-timezone` | Restart | ApiV1Controller; ClamdMetricsCollector | Actual API stale/fresh timestamp conversion; existing metrics timestamp conversion tests |
<!-- END: docs/CONFIGURATION_FIELD_AUDIT.md -->

<a id="doc-docs-configuration-consolidation"></a>
<!-- BEGIN: docs/CONFIGURATION_CONSOLIDATION.md -->
### One configuration editor and live Scan Jobs

This v2.1.1 source revision consolidates global application configuration in
**Administration → Configuration center**. The ordinary Docker build includes
the changes; no build helper, homelab URL or reverse proxy is required.

#### Audit of the former editors

| Former location | Fields audited | Sole editing location now |
|---|---|---|
| Settings | Allowed roots, upload size, worker concurrency, upload/quarantine storage, quarantine enable, global watcher enable/interval | Configuration Center → Scanning |
| Settings / webhook panel | Enabled receiver and private webhook URL, including explicit clearing | Configuration Center → Notifications; clearing also disables delivery |
| Authentication / LDAP | Enabled, URL, base/bind DNs, user and group search bases/filters, member/name attributes, role maps, nested groups/depth, connect/read timeouts, referrals, pooling, StartTLS and bind credential | Configuration Center → Identity & API → LDAP |
| Authentication / OIDC | Enabled, issuer, client ID/secret, scopes, group claim, role maps, button label and logout behavior | Configuration Center → Identity & API → OpenID Connect / SSO |
| Monitoring & clients | Scrape enable/token, generation and defaults | Configuration Center → Monitoring → Prometheus & Grafana |
| Configuration | Observation enable, inheritance and polling, plus existing file paths | Configuration Center → Monitoring → Mounted daemon configuration |
| Endpoints / default row | Default engine name, host/socket, port, platform and enable state | Configuration Center → Connections → Managed ClamAV scans |

The shared catalogue still covers all **107 global fields**: Connections 28,
Scanning 12, Identity & API 37, Notifications 9, Network 8, Monitoring 10 and
System 3. The [field reference](#doc-docs-configuration-reference) lists every key,
input alias, default and activation rule from that same catalogue.

Settings and Authentication are removed from the sidebar. Old GET bookmarks
redirect to the appropriate central category. Their old POST writers, the old
provider tests, Prometheus writes and observation writes return **409** with a
central link and do not modify either storage layer. They cannot bypass review,
CSRF, deployment locks or local administrator verification.

**Daemon status & files** retains read-only mounted-file inspection, effective
policy and live telemetry. **Monitoring & clients** retains status, Grafana and
alert downloads, and CLI/MCP instructions. Additional named engines, local
users, tokens and individual watched-directory records remain separate
operational resources on their management pages. The default engine has no
second edit/delete form there, and additional engines cannot take its reserved
name. Its selected record remains stable across renames and process recreation.
Job submission controls and personal theme/language controls also remain in
their operational locations.

#### Provider parity and retained state

LDAP exposes all **20 runtime options** and both credential-source fields.
The former basic attributes, timeouts, referrals, nesting and pooling options
are visible together. Nesting depth is conditional on nesting; mounted secret
files remain advanced. OIDC exposes all **10 runtime options**, both credential
sources and callback guidance derived from the actual application context.
An automated parity check compares runtime option names with central mappings.

Both providers use the same backend validation used by the runtime. LDAP depth
is 1–8 and timeouts are 1000–30000 ms. OIDC scopes accept commas/spaces and are
saved canonically, preventing a false pending-restart warning. Disabled
provider drafts bind only the application's own configuration namespace;
standard Spring OAuth aliases remain deployment inputs and are not synthesized
from partial GUI drafts. This prevents an incomplete disabled OIDC draft from
blocking startup.

Existing provider rows, matching encryption keys, legacy application settings,
hashed scrape credentials and explicit deployment configuration remain intact.
Editing one central LDAP option retains the other legacy values and an
untouched bind credential. Nothing resets credentials merely because a form
moved. New central secrets are encrypted, remain write-only, and require the
existing sensitive-change verification. Provider changes require restart;
Compose/environment overrides remain authoritative and locked in the GUI.

Prometheus token generation creates a local draft. Copy it, then review/apply
to activate it. **Stage application defaults** stages reviewed built-in values
and credential clearing, preserving deployment-controlled fields. Observer
mode/poll changes immediately refresh the active snapshot without editing or
reloading the daemon's own files.

#### Scan Jobs refresh

The table fetches an authenticated, uncached server-rendered fragment every
**2 seconds while listed jobs are queued/running**, and every **5 seconds**
otherwise. Finished status and verdict update without navigation or reload.
The same shared table refreshes on Scan and on the dashboard for authorized
operators/administrators. Viewer-only dashboards retain their read-only table
without attempting the operator endpoint.

Requests do not overlap, have a 10-second browser deadline, pause when hidden
and stop when leaving the page. Temporary failures retain the last result and
retry. Authentication failures pause updates. Changes preserve table scroll
and focused job links. Each tab fetches the latest authorized view when opened. Only the most recent navigation can replace the visible page.

The list endpoint retains operator authorization, bounded history, HTML escaping
and `Cache-Control: no-store`. No scan worker waits on the browser refresh.
API/CLI/MCP transport and authorization rules remain unchanged.

#### Verification

See [the current validation report](#doc-docs-configuration-center-validation). The
real packaged-app browser regression seeds a legacy encrypted LDAP row in a
temporary H2 database, verifies every option in the GUI, applies partial edits,
recreates the process and checks the retained values and credential. It also
submits three uploads to a gated synthetic ClamD server: two running workers
and one queued job must become finished with clean, detected and error verdicts
without navigation. Tests use synthetic credentials and isolated volumes.

```bash
mvn -B -ntp clean verify
python3 scripts/test_configuration_center_consolidation.py
python3 scripts/test_configuration_center_direct.py
python3 tools/verify-configuration-center.py
bash scripts/release-gate.sh --static-only
```

The browser scripts require Playwright/Chromium and the JDK. These tests do not
claim live LDAP/SSO provider acceptance or a Docker image build on this host.
<!-- END: docs/CONFIGURATION_CONSOLIDATION.md -->

<a id="doc-docs-daemon-configuration-sync"></a>
<!-- BEGIN: docs/DAEMON_CONFIGURATION_SYNC.md -->
### Mounted ClamAV configuration synchronization — v2.1.1

> **Current v2.1.1 configuration:** global application fields are edited only in Configuration Center. Former Settings/Authentication bookmarks redirect there; old provider, metrics and observer write routes are retired. Use Test connection, Review changes and Apply; restart provider changes when indicated. Diagnostic/client pages remain read-only. Earlier form behavior described below is historical. See [the consolidation audit](#doc-docs-configuration-consolidation) and [current setup](#doc-docs-configuration-center).

An explicitly configured `CLAMAV_CONFIG_PATH` enables observation of `clamd.conf`
and synchronization of the endpoint named `default`. Existing records are updated
in place, retaining their IDs, scan history and enabled/disabled state. Other
named endpoints retain their settings. No database migration is required.

#### Enable it in an existing deployment

Merge these environment variables and mounts into the existing web service:

```yaml
environment:
  CLAMAV_CONFIG_PATH: /etc/clamav/clamd.conf
  FRESHCLAM_CONFIG_PATH: /etc/clamav/freshclam.conf
  CLAMAV_CONFIG_DISCOVERY_ENABLED: "true"
  CLAMAV_CONFIG_POLL_MS: "30000"
volumes:
  - ./clamav-config:/etc/clamav:ro
  # Required only when clamd.conf uses this LocalSocket path:
  - /run/clamav:/run/clamav:ro
```

Use the actual config and socket directories from your installation. A read-only
socket-directory mount does not grant socket permissions: the web process must
have permission to connect. Share the socket directory rather than a single
socket file so daemon socket replacement remains visible.

`CLAMAV_HOST` or `CLAMAV_PORT`, when nonblank, prevents file-driven changes to the
endpoint connection. Remove those overrides if the file should own the connection.
Keep an explicit reachable host for ClamD in a separate container network; the
mounted file's policy still applies to the endpoint named `default`.

With no `CLAMAV_CONFIG_PATH`, synchronization and inherited policy are disabled.
`FRESHCLAM_CONFIG_PATH` alone enables inspection of that file. Set
`CLAMAV_CONFIG_DISCOVERY_ENABLED=false` to inspect both files without applying
their settings. File values are never written back to either config file.

#### Endpoint discovery and ongoing updates

- `LocalSocket` takes priority when specified. Its absolute path is stored as
  the endpoint host, with port `0` (ignored for Unix sockets). The same socket
  path must be available in the web process's filesystem namespace. A daemon
  may start later; connection failure is reported through ordinary health checks.
- Otherwise `TCPSocket` supplies the port. `TCPAddr` supplies the address; when
  it is absent, `127.0.0.1` is used. Wildcard `0.0.0.0` and `::` become loopback
  `127.0.0.1` and `::1`. If multiple TCPAddr directives exist, the first is used.
- Polling re-reads the main file and its includes, even if a timestamp is
  unchanged. A changed endpoint updates the existing `default` record; subsequent
  commands use the new connection. An already-running daemon command is not moved.
- Native Unix transport supports PING, VERSION, STATS, INSTREAM and MULTISCAN.
  Native ClamdTop also accepts the socket path as one safely quoted argument.

#### Inherited scanning policy

Policies apply only to the endpoint named `default`, including browser, legacy API,
versioned API and directory-watcher jobs. Mounted configuration does not grant
access outside the application's canonical allowed roots.

| Directive | Client behavior |
|---|---|
| `StreamMaxLength` | Lowers the upload ceiling, including uploads configured for path scanning or INSTREAM fallback |
| `MaxScanSize` | Lowers upload and individual path/watch input-file ceilings |
| `MaxFileSize` | Also lowers upload and individual path/watch input-file ceilings |
| Repeated `ExcludePath` | Rejects directly excluded targets and omits matching files/directories from recursive scans; checks stored paths for uploads |

The application upload ceiling always remains in force. Sizes accept bytes and
binary K/M/G suffixes, with checked arithmetic. `MaxScanSize=0` and
`MaxFileSize=0` disable those extra ceilings; they never remove the application
ceiling. `StreamMaxLength=0` accepts no nonempty INSTREAM data.

Only explicitly specified limits are inherited; omitted directives do not invent
additional client defaults. ClamD remains responsible for its own defaults and
expanded archive limits. The client can check an archive's input size; it cannot
predict how much ClamD will extract.

ExcludePath expressions preserve regex backslashes and quoted values, use search
matching and support standard POSIX character classes. The client compiles them
using Java's regex engine. An expression outside its supported syntax is rejected
instead of silently ignored. Recursive managed scans visit eligible regular files
individually, do not follow directory/file symlinks, and retain per-file signature
results. An oversized member fails the scan; a directory with no eligible regular
files is not reported clean. Other named endpoints keep the existing daemon-side
recursive scan behavior.

Upload batches are checked before any file is copied or job queued. Path/watch
targets are checked at submission, and queued work is checked again at execution
against the latest successfully observed policy. Watcher exclusions are checked
before files enter the processed-file cache.

#### Invalid or unavailable files

Includes stay within the mounted configuration directory, with limits of 1 MiB
per file, 40 files and six include levels. Escaping includes, missing includes,
oversized/truncated input, malformed quotes, invalid limits, duplicate scalar
directives and invalid exclusion expressions prevent a partial policy from being
activated. Secret-like directives and credential-bearing URLs remain redacted.

A bad update retains the entire last valid policy and connection configuration in
memory. The inspection page shows the current read error and the older policy's
observation timestamp. A corrected file is picked up on the next poll. If the app
starts without any valid mounted configuration, managed default-endpoint scans
are rejected until a valid file appears. This in-memory fallback is rebuilt from
the mounted file after a restart.

#### Inspection and live telemetry

Administration → Configuration (`/admin/configuration`) is administrator-only and
shows desired `clamd.conf` and `freshclam.conf` values, applied client limits and
exclusions, actual database endpoint connections, VERSION, and raw STATS sampled
by the existing bounded collector. Failed daemon polls clear the displayed STATS
instead of presenting old output as current. The last successful poll remains
visible. Telemetry covers at most 12 enabled endpoints, as configured for metrics.

The read-only view refreshes at the configured file-poll interval while visible.
Opening it does not cause an additional daemon connection. File polling and daemon
sampling have independent schedules, so their displayed timestamps can differ.
The refresh link requests the current view immediately.

Changing a file does **not** restart/reload ClamD or FreshClam. The page distinguishes
desired file values from sampled live daemon output; STATS cannot prove which
configuration file the daemon has loaded.

Validation and remaining deployment checks are recorded in
[Daemon configuration validation](#doc-docs-daemon-configuration-validation).
<!-- END: docs/DAEMON_CONFIGURATION_SYNC.md -->

<a id="doc-docs-database-connection-tests"></a>
<!-- BEGIN: docs/DATABASE_CONNECTION_TESTS.md -->
### Database Test connection — v2.1.0 correction

The same database probe serves direct `/setup/` before Spring starts, protected recovery after startup, and the authenticated Configuration Center. The HTTP scheme used by the browser is separate from the database connection's TLS/JDBC configuration. Direct HTTP still requires the existing explicit confirmation before sending a new password.

#### Why Test could fail while Start application succeeded

The old probe imposed a **three-second connection/socket timeout** and a seven-second overall deadline. Normal application startup used the configured connection-pool budget and different driver defaults. A PostgreSQL server needing four seconds to complete authentication could therefore fail the test while the application could connect successfully afterward. The old error handler replaced the actual JDBC failure with a generic address/credentials/certificate/network message.

A separate H2 case also produced that generic error: the probe deliberately refused to create a new database file, whereas Start application created it. Existing H2 URLs containing `IFEXISTS` could also fail testing because the probe appended a conflicting duplicate option.

These paths were reproduced with isolated test data. They do not establish which exception a particular external deployment returned; the corrected diagnostics now distinguish those causes without exposing connection values.

#### Corrected behavior for every supported database

| Database | Driver | Test behavior |
|---|---|---|
| PostgreSQL | `org.postgresql.Driver` | Authenticate to the selected existing database and run `SELECT 1`; connect/read/login timeout values use seconds. |
| MySQL | `com.mysql.cj.jdbc.Driver` | Authenticate and run `SELECT 1`; connect/read timeout values use milliseconds. Unknown database and permission errors use the vendor's SQL states/error codes. |
| MariaDB | `org.mariadb.jdbc.Driver` | Authenticate and run `SELECT 1`; connect/read timeout values use milliseconds. The distinct JDBC URL selects the MariaDB driver explicitly. |
| Existing H2 | `org.h2.Driver` | Verify the supplied credentials and `SELECT 1`, without Flyway, schema creation or data copying. The probe replaces any existing `IFEXISTS` option with `TRUE`. |
| New H2 | `org.h2.Driver` | Return HTTP 200 with `ok: false` and `status: not_initialized`. The GUI shows an amber informational message explaining that the connection/credentials are unverified and initialization happens through Review → Apply → Start application. No database file is created by the test. |

The probe initializes the driver matching the selected JDBC family using the same allow-listed mapping as configuration validation. It does not rely on which driver happened to initialize earlier in the process.

If the saved H2 URL explicitly includes `IFEXISTS=TRUE`, startup also requires an existing database. Remove that option or use `IFEXISTS=FALSE` when intentionally initializing a new one. The probe itself always requires an existing database and never changes the saved URL.

Database connection/read budgets follow **Connections → Database & persistence → Advanced settings → Pool connection timeout (ms)**, limited to **1–30 seconds** for a bounded interactive test. The default is **10 seconds**. PostgreSQL rounds fractional seconds upward. The total database-test deadline adds five seconds for query validation/cleanup; the default is 15 seconds and maximum 35 seconds. `SELECT 1` retains its two-second query timeout. Other service tests retain their existing seven-second overall deadline. Driver-specific URL options remain relevant; a deliberately stricter timeout in the URL can still cause a timeout.

Tests remain on a separate bounded executor. Testing does not save a draft, replace a retained password, create an external database, migrate schema, copy data or start the application. A test against a new H2 database is not reported as a successful authenticated connection. The normal administration audit records this case as `NOT_INITIALIZED`.

#### Diagnostics

Errors distinguish rejected credentials/authentication rules, a missing external database, insufficient permissions, certificate/TLS problems, hostname resolution, refused connections and timeouts. H2 storage/option/locking errors are separate from a missing first-run database. Messages contain no raw JDBC exception text, URL, hostname, username or password.

For an external database, create the database and grant the application account appropriate access before testing. Use its own TLS policy and a trusted certificate; the fix does not turn off certificate verification. A newly staged application truststore must be activated by restart before a probe can use it. A successful connection test confirms connectivity/authentication and a simple query, not every privilege needed by later migrations.

#### Regression coverage

- Actual H2 files: missing database, existing database, wrong credentials, retained marker table and no Flyway history, and both `IFEXISTS=TRUE/FALSE` input cases.
- All four packaged JDBC drivers: allow-listed selection, correct timeout units, rounding and bounded budgets.
- Actual PostgreSQL JDBC driver against a loopback protocol fixture: authentication, `SELECT 1`, bad credentials, missing database, and a four-second login exceeding the old timeout. This is a wire fixture, not a PostgreSQL server.
- The same four-second PostgreSQL fixture also authenticates through the application's Hikari connection pool. Both paths now accept that login with the default ten-second budget.
- Native MySQL **8.0.46** and MariaDB **10.11.14**, each with a temporary database and synthetic account over loopback TCP: the packaged app tests an unsaved draft before Spring startup, rejects a wrong password, identifies a missing database, leaves the schema/revision untouched during testing, then saves, starts, migrates, authenticates the administrator and successfully retests. Both engines passed all five reported stages. These are actual database engines, separate from the PostgreSQL protocol fixture.
- Real browser and packaged application over direct HTTP: first-run H2 warning, HTTP consent, slow PostgreSQL testing, failure/correction/retest, unchanged draft revision, review/apply/start, verified initialized H2 and unchanged saved credentials after failed tests.
- The existing Docker/Testcontainers suite now tests unsaved credentials before migrations and the same connection afterward for PostgreSQL 17, MySQL 8.4 and MariaDB 11.8. It runs in the `db-integration` profile and the database CI workflow when Docker is available. Those external-engine tests are not claimed as local passes without Docker.

The MySQL/MariaDB servers can return a permission error for an inaccessible database instead of revealing whether it exists. The probe follows that server result; it does not guess existence or retry with a more privileged account. No live PostgreSQL server or Docker image was run in this validation environment.

Reproduce the Docker-backed suite:

```bash
mvn -B -Pdb-integration verify
```

Run the direct HTTP browser regression after building the JAR and installing Playwright/Chromium:

```bash
python3 scripts/test_configuration_database_setup.py
```

This correction is inside the ordinary application source/JAR. Build the complete source normally:

```bash
docker build --pull -t clamav-web-client:2.1.1-local .
```

Keep existing persistent conf/data volumes and database selection when replacing the image. No special Compose fields or build helper flag is required. See [Configuration Center](#doc-docs-configuration-center), [the complete guide](#doc-docs-complete-user-guide), [validation](#doc-docs-configuration-center-validation) and [source-package privacy](#doc-docs-source-package-privacy).

Driver references: [PostgreSQL JDBC settings](https://jdbc.postgresql.org/documentation/use/), [MySQL Connector/J networking settings](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-networking.html), [MariaDB Connector/J settings](https://mariadb.com/docs/connectors/mariadb-connector-j/about-mariadb-connector-j).
<!-- END: docs/DATABASE_CONNECTION_TESTS.md -->

<a id="doc-docs-phase2-database-portability"></a>
<!-- BEGIN: docs/PHASE2_DATABASE_PORTABILITY.md -->
### Phase 2: Database portability (feature request #5)

#### Scope / safety status

**Candidate pending the database integration suite and host-side scan tests.** This
adds H2, PostgreSQL, MySQL and MariaDB drivers, vendor SQL baselines and Flyway.
Schema changes are executed before Hibernate `ddl-auto=validate`, not `update`.
The same Spring repositories, scan jobs, browser/UI, phase-1 API tokens, REST
monitor, native ClamdTop and Discord configuration remain intact.

**Multi-replica/high availability is NOT supported by this release.**
An atomic status transition prevents duplicate job claiming, and a periodic
reconciler retries persisted QUEUED jobs after transient DB connectivity loss, but the initial
requeue logic and watcher loop are single-instance. Uploads are stored on the
local configured filesystem, not a shared durable object store; a second
replica cannot safely execute those jobs. The watcher has no distributed leader
lease, jobs have no renewable ownership lease, and recovery while a worker is
alive is not coordinated. Do not run `--scale` or point multiple running Web UI
containers at the same DB. An external DB is not a clustering guarantee.

#### Schema inventory (from JPA entities in this Phase 1 snapshot)

| Table | Role | Essential columns |
|---|---|---|
| `app_users` | account credentials | `id`, `username`, `password_hash`, `enabled`, `created_at`, `last_login_at` |
| `app_user_roles` | roles | `user_id`, `role` (Set<String> element collection) |
| `api_credentials` | Phase 1 hashed tokens | `token_hash` unique, `scopes`, `endpoint_ids`, `path_roots`, timestamps |
| `clamd_endpoints` | ClamD connections | `id`, `name` unique, `host`, `port`, `platform`, `enabled` |
| `scan_jobs` | jobs & outcomes | `id`, `type`, `status`, `verdict`, `target`, `stored_path`, `found_viruses_json` TEXT, `error_message` TEXT, endpoint & timestamps |
| `audit_events` | actors and outcomes | `id`, `at`, `username`, `action`, `details`, `job_id`, `endpoint_id`, `transport` |
| `watched_directories` | watcher state | `id`, `path`, `endpoint_id`, `enabled` |
| `processed_files` | processed watcher paths | `id`, `path`, `last_modified`, `size_bytes`, `sha256`, `processed_at` |

Default settings and webhook URL are in mounted `./conf`, **not** in the DB.
Uploads and quarantine live in mounted `./data`; restoring only SQL will not
restore those files. Preserve both volumes.

Vendor migrations `src/main/resources/db/migration/{h2,postgresql,mysql,mariadb}`
create V1 for empty databases. Java migration V2 adds any missing Phase 1 token
columns, transport/audit columns and indexes to legacy databases, **without
altering/dropping existing values**. MySQL/MariaDB need a generated SHA-256
path digest index because 4096-character paths cannot be indexed directly in
utf8mb4; full paths remain stored, and hash collision risk is negligible.

#### New installation — no variables needed for H2

Use the existing `docker-compose.yml`, unchanged: the default is
`jdbc:h2:file:./data/clamav-web-client;MODE=PostgreSQL;DB_CLOSE_DELAY=0`
with `sa` / empty password for backward compatibility. `DB_CLOSE_DELAY=0` repairs older
file databases whose `-1` setting persisted, and the H2 JVM shutdown hook is no
longer disabled. A new H2 installation can set `SPRING_DATASOURCE_PASSWORD` via a
private Compose `.env`; do **not** set a new password on an existing database without
rotating the H2 user credential first. H2 is intended for one Web UI instance;
**PostgreSQL is recommended for production**. Flyway creates the schema; Hibernate validates.
First run creates one administrator credential, never an insecure default.
If the data directory already contains a DB, **do not treat it as new**.

#### PostgreSQL / MySQL / MariaDB configuration

Set environment variables on `clamav-web-client` (illustrative ONLY):

```yaml
SPRING_DATASOURCE_URL: "jdbc:postgresql://db:5432/clamav"
SPRING_DATASOURCE_USERNAME: "clamav"
SPRING_DATASOURCE_PASSWORD: "<secret from Docker secret or local config>"
```

MySQL URL: `jdbc:mysql://db:3306/clamav?connectionTimeZone=UTC`.
MariaDB URL: `jdbc:mariadb://db:3306/clamav`.
Use unique, restricted DB credentials, TLS to remote databases, UTF-8 / utf8mb4
(and synchronized clocks). Do not expose DB ports publicly. Schema `clamav`
must exist, be empty for new installations and be writable for schema setup.
Do not switch `SPRING_DATASOURCE_URL` to point at a different DB expecting
automatic data copying. Migration between DB products requires a separate
export/import and integrity verification (e.g. timestamps/auto IDs).

#### EXISTING populated H2 / PostgreSQL — manual baseline procedure

1. Stop the Web UI completely. Do NOT delete SQL data, uploads, quarantine,
   configuration, or rotate keys while migrating. Back up the whole
   `./data` and `./conf` directories; for PostgreSQL use a consistent `pg_dump
   -Fc` plus backed-up mounted data. For MySQL/MariaDB use a consistent
   `mysqldump --single-transaction --routines --triggers` or physical backup.
2. On a *clone* of that database, inspect `INFORMATION_SCHEMA`, enumerate
   row counts in the eight tables above and any historical variations. For
   older builds without API credentials, the `api_credentials` table may be
   absent. Verify all seven core tables first. In PostgreSQL, inspect type of
   `scan_jobs.found_viruses_json` and `scan_jobs.error_message`; see below.
3. For a cleanly identified, backed-up **legacy** database without
   `flyway_schema_history`, set `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` on
   the CLONED deployment for **one controlled startup only**. Flyway records
   V1 as the legacy baseline and applies the non-destructive V2 column/index
   reconciliation. `spring.jpa.hibernate.ddl-auto=validate` then blocks schema
   mismatches, rather than modifying more data. Do NOT enable baseline for an
   unrecognized or partially initialized schema.
4. Compare `SELECT count(*)` for every table and sample jobs/roles/audit fields
   against backups; run `/api/v1/health/ready` and `/api/v1/health/clamd` and
   complete a clean/EICAR scan, with job/audit persistence after restarting.
5. Remove `SPRING_FLYWAY_BASELINE_ON_MIGRATE` and restart. It should remain
   **false** for every subsequent deployment. Keep the backup for rollback.

**Important:** `baselineOnMigrate` acknowledges the *current* layout as already
matching V1. It does not copy data. V2 adds missing fields only and fails
closed when essential tables are absent or PostgreSQL OIDs are detected. On
some substantially older variants additional schema reconciliation may be
required; restore a clone instead of using Hibernate `update` blindly.

For PostgreSQL legacy schemas, the pre-migration callback
`beforeMigrate__repair_legacy_processed_path_constraint.sql` also recognizes the
historical `processed_files.idx_processed_path` UNIQUE-constraint shape. It
converts that constraint to the standalone unique index expected by V9 before
versioned migrations run. Fresh databases, already Flyway-managed V1-V8
databases, and V9+ databases are no-ops. This keeps the original V9 migration
checksum unchanged for installations that already applied it successfully.

##### PostgreSQL historical OID Large Objects

Historical `@Lob` mappings may store OID identifiers in
`scan_jobs.found_viruses_json` or `scan_jobs.error_message`. They are not
normal VARCHAR/TEXT, and Hibernate validation cannot accept them. Phase 2
**does not auto-convert or drop** these columns: Flyway V2 stops with an
explicit error if either column is OID.

Inspect before any changes:

```sql
SELECT column_name, data_type
FROM information_schema.columns
WHERE table_schema=current_schema() AND table_name='scan_jobs'
  AND column_name IN ('found_viruses_json','error_message');
```

On a verified, restored copy, the previously provided
`db/PostgresLobMigration.java` code remains available as an **explicit opt-in**
via `APP_DB_POSTGRES_LOB_AUTO_MIGRATE=true` (do not enable during first
Flyway baseline; Hibernate validation happens first). Prefer a planned,
transactional DBA-guided manual conversion of each OID with `lo_get`,
`convert_from(..., 'UTF8')`, row-count and value checks, then rename columns.
Do **not** call `lo_unlink`, drop original OID columns, or modify production
without checked backups and a rollback plan. The conversion may require
increased locks and disk space; coordinate downtime.

#### Rollback and disaster recovery

Stop all writers before restoring DB and the **matching** `data` and `conf`
backups. Roll back both application and schema/data to a consistent checkpoint.
Do not remove Flyway history alone or blindly run `flyway repair` to bypass
validation. On MySQL/MariaDB DDL auto-commits: validate in staging first,
and restore the backup if migration fails midway.

#### Verification on a Docker-enabled CI/developer host

```
mvn -B verify                     # unit + H2 fresh/legacy migration tests
mvn -B -Pdb-integration verify     # also starts PostgreSQL, MySQL and MariaDB Testcontainers
```

The normal Dockerfile runs `mvn verify` while building the image, without
mounting a Docker socket. The Testcontainers suite is deliberately in the
`db-integration` Maven profile, which must be run on a **Docker-enabled host**
(not from the build stage). CI contains a separate job for the integration
profile. The tests use disposable databases, seed representative users, roles,
audit, jobs, watcher rows, and run new + upgrade migrations. They do not
validate production credentials, uploaded-file persistence after multi-replica
failover, or real ClamD scans; use manual acceptance checks.

#### Outage/restart manual acceptance

1. Test on a disposable external DB. Submit a scan; verify FINISHED, persisted
   verdict and audit. Stop the Web UI and start again; confirm the same rows.
2. Pause/stop the database temporarily; expect readiness DOWN, not false UP.
   Observe failure handling and retry of the container, then restore DB. If
   restart is necessary to recover abandoned RUNNING jobs, restart only the
   single Web UI instance (do not scale replicas). Do not delete pending uploads.
3. Confirm that resumed jobs use the same original file and scan outcome; a
   duplicate queue entry must not claim an already RUNNING/FINISHED job.
4. The queued-job reconciler attempts to re-enqueue persisted QUEUED work
   after the DB becomes accessible; verify no duplicate runs or results.
5. Keep watchers single-instance. The database alone cannot guarantee a
   single watcher or access to uploaded files across separate containers.

##### Phase 2 completion criteria

- [ ] Clean H2/PostgreSQL/MySQL/MariaDB schema migrations tested in CI
- [ ] Legacy upgraded data retention tested in CI and verified on snapshots
- [ ] Real clean+infected scan job persistence after restart for all four DBs
- [ ] Database outage/restart tested on a disposable environment
- [ ] HA claiming lease + shared uploads + watcher leadership built and tested

The last item is **not implemented in this candidate**, so do not declare HA.
<!-- END: docs/PHASE2_DATABASE_PORTABILITY.md -->

<a id="doc-docs-issue-34-database-indexes"></a>
<!-- BEGIN: docs/ISSUE_34_DATABASE_INDEXES.md -->
### Issue #34 — Database indexes for frequent job and audit queries

**Local candidate:** ClamAV Web UI v2.1.0beta2, including fixes #25–#33.

#### The migration is V6, not V5

Issue #28 already shipped vendor-specific **`V5__scan_jobs_history_indexes.sql`**:

- `idx_scan_jobs_status_submitted_id` on `(status, submitted_at, id)` — supports the queue's oldest-first status scan and its stable tie-breaker;
- `idx_scan_jobs_recent_id` on `(submitted_at DESC, id DESC)` — supports recent-job pagination.

Flyway V5 checksums **must not be changed** after deployment. Issue #34 therefore adds **`V6__common_query_indexes.sql`** in each database's existing Flyway location (H2, PostgreSQL, MySQL and MariaDB), rather than renaming or rewriting V5.

##### New indexes

| Index name | Leading columns | Rationale |
| --- | --- | --- |
| `idx_scan_jobs_endpoint_at_id` | `scan_jobs(endpoint_id, submitted_at DESC, id DESC)` | Filter by endpoint and list newest jobs; FK operations can also find referencing rows |
| `idx_scan_jobs_verdict_at_id` | `scan_jobs(verdict, submitted_at DESC, id DESC)` | API verdict filters, newest-first |
| `idx_audit_endpoint_at_id` | `audit_events(endpoint_id, at DESC, id DESC)` | Endpoint-scoped audit lookups and ordered history |
| `idx_audit_username_at_id` | `audit_events(username, at DESC, id DESC)` | Actor-specific audit history |
| `idx_app_user_roles_user` | `app_user_roles(user_id)` | User-role joins on **PostgreSQL and H2** |

**MySQL/MariaDB:** The InnoDB foreign key `fk_app_user_roles_user` already requires and creates/reuses an index beginning with `user_id`. Adding another explicit index would duplicate write/storage work, so V6 does not add that extra index in those two vendors. Tests verify the actual index prefix is present on all four databases, regardless of its name.

Composite indexes support their **leading** equality column, so standalone `scan_jobs(endpoint_id)` or `scan_jobs(verdict)` indexes would be redundant. The existing V1 `idx_scan_jobs_status` remains intact; V5's composite status index supersedes it for ordered queue lookups without altering an existing migration.

#### Upgrade safety

- No table definitions, record data, audit content, constraints or existing Flyway migrations are modified.
- Flyway automatically applies **V6** once for databases already migrated through V5. An existing untracked database still requires the documented, operator-reviewed Flyway baseline procedure; **do not** globally enable `SPRING_FLYWAY_BASELINE_ON_MIGRATE` for fresh or already managed installations.
- `CREATE INDEX` may scan and lock a populated table (particularly with large PostgreSQL/MySQL tables). Plan a backup and maintenance window for large job histories. Flyway uses ordinary transactional index creation where supported; do not move this into a blind `CONCURRENTLY` statement or change already-shipped migration SQL.
- These indexes improve selective filters, but low-cardinality verdict values and small tables may legitimately use a sequential scan. They add some storage and write amplification; the SQL planner chooses whether to use them.
- The vendor-specific `V6` files are checked for unique names and supported syntax in source checks. The existing H2 migration fixture and optional `-Pdb-integration` Testcontainers profile check both fresh and baselined upgrades, retained rows, and JDBC index-prefix metadata.

#### PostgreSQL EXPLAIN verification

On a staging copy **after Flyway completes**, run:

```sql
ANALYZE scan_jobs;
ANALYZE audit_events;
ANALYZE app_user_roles;

-- Replace :endpoint_id with a real, selective endpoint ID.
EXPLAIN (ANALYZE, BUFFERS)
SELECT id FROM scan_jobs
WHERE endpoint_id = :endpoint_id
ORDER BY submitted_at DESC, id DESC LIMIT 50;

EXPLAIN (ANALYZE, BUFFERS)
SELECT id FROM scan_jobs
WHERE verdict = 'VIRUS_FOUND'
ORDER BY submitted_at DESC, id DESC LIMIT 50;

EXPLAIN (ANALYZE, BUFFERS)
SELECT id FROM scan_jobs
WHERE status = 'QUEUED'
ORDER BY submitted_at ASC, id ASC LIMIT 100;

EXPLAIN (ANALYZE, BUFFERS)
SELECT id FROM audit_events
WHERE endpoint_id = :endpoint_id
ORDER BY at DESC, id DESC LIMIT 50;

EXPLAIN (ANALYZE, BUFFERS)
SELECT role FROM app_user_roles WHERE user_id = :user_id;
```

The output may include `Index Scan`, `Index Only Scan` or `Bitmap Index Scan` for sufficiently selective queries and sufficiently populated tables. Do **not** hard-assert that PostgreSQL must choose an index on an empty or very small test table.

Check index definitions directly:

```sql
SELECT tablename, indexname, indexdef
FROM pg_indexes
WHERE schemaname = current_schema()
  AND tablename IN ('scan_jobs', 'app_user_roles', 'audit_events')
ORDER BY tablename, indexname;
```

#### Tests to run before production

```bash
mvn -B -Dtest=Phase2H2MigrationTest,Issue34IndexMigrationTest test
mvn -B -Pdb-integration verify   # needs Docker: PostgreSQL, MySQL, MariaDB Testcontainers
```

The integration fixture checks fresh and Flyway-baselined legacy schemas, ensures sample scan/audit/user records survive migration, checks every expected leading-index prefix, and re-runs migration to confirm idempotence. Live PostgreSQL `EXPLAIN` plans and Testcontainers builds must be performed on an environment with Maven/Docker; static checks alone cannot establish the acceptance criterion.


**Cumulative audit extension:** V7 adds timestamp-first retention indexes for `(status,finished_at,id)` on `scan_jobs` and `(at,id)` on `audit_events`, and switches cleanup to bounded keyset queries. V1–V6 are untouched. Query-plan examples: [PostgreSQL EXPLAIN](docs/sql/CUMULATIVE_AUDIT_RETENTION_EXPLAIN_POSTGRES.sql). See [audit remediation](#doc-docs-cumulative-audit-remediation-13-35).
<!-- END: docs/ISSUE_34_DATABASE_INDEXES.md -->

<a id="doc-docs-issue-36-h2-shutdown"></a>
<!-- BEGIN: docs/ISSUE_36_H2_SHUTDOWN.md -->
### Issue #36 — file-backed H2 graceful shutdown

Issue: https://github.com/Kosztyk/clamv-webui/issues/36

#### Root cause

The historical packaged file-backed URL was:

```properties
spring.datasource.url=jdbc:h2:file:./data/clamav-web-client;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE
```

`DB_CLOSE_DELAY=-1` prevents closing the database on the last connection and **is a persistent H2 database setting**. `DB_CLOSE_ON_EXIT=FALSE` disables the JVM's normal H2 shutdown hook. Consequently, simply removing `DB_CLOSE_ON_EXIT=FALSE` would be incomplete for databases that have already been opened with the old URL.

#### Resolution

* Packaged `application.properties`, the Configuration Center catalog default, and its H2 browser preset now use `jdbc:h2:file:./data/clamav-web-client;MODE=PostgreSQL;DB_CLOSE_DELAY=0`.
* Explicit `DB_CLOSE_DELAY=0` resets any previously stored `-1` value when an existing file database is opened, allowing closure when the connection pool finishes closing. `DB_CLOSE_ON_EXIT` is omitted, restoring H2's built-in normal JVM exit behavior.
* `ConfigurationStore` upgrades **only the exact legacy shipped H2 URL** in memory when reading a saved Configuration Center file; it does **not** rewrite `configuration-center.properties` until the user next saves settings. All custom database URLs are otherwise preserved. A Compose or system-property override takes precedence and is **not** silently modified.
* Configuration Center rejects newly submitted file-backed H2 URLs containing a negative close delay or `DB_CLOSE_ON_EXIT=FALSE`; in-memory H2 tests retain their independent `DB_CLOSE_DELAY=-1` setting.
* All four bundled standalone Compose examples grant `stop_grace_period: 60s` to the Web UI service. Add the same option to **existing Compose files**; Docker Compose will not update user-managed files automatically.
* Tests and shipped sample scripts that explicitly opened file-backed H2 with `DB_CLOSE_DELAY=-1` have been updated; `jdbc:h2:mem:` test URLs remain intentionally unchanged.
* The HikariCP regression now checks that closing the actual application connection-pool type removes the H2 `.lock.db` file, and that a fresh pool can read persisted rows.
* The upgraded legacy-file regression creates an H2 database with the **old** `DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE` URL, confirms a pool close still leaves the lock, and then connects via the **new** `DB_CLOSE_DELAY=0` URL. Without any explicit `SHUTDOWN` between the pools, it checks the old data is preserved and the lock disappears once the corrected pool closes.
* The Docker smoke test deliberately **does not set `SPRING_DATASOURCE_URL`**; it checks the image's packaged default rather than hiding a broken default behind a test-only override. It also rejects SIGKILL/OOM termination as evidence of a graceful shutdown.

This issue requires **no database schema migration** or change to Flyway migrations V1–V7.

#### Important deployment boundaries

Embedded H2 is a **single-instance** persistence option, not a shared database. **PostgreSQL is recommended for production**, particularly for large job histories and repeated container lifecycle operations. Do not run multiple Web UI replicas against the same H2 file. PostgreSQL, MySQL and MariaDB connection settings are unaffected by this issue.

For a new H2 database, a nonempty `SPRING_DATASOURCE_PASSWORD` can be supplied via a private Compose environment value; the connection already supports that setting. The legacy default `sa` account and empty password are retained for existing installations. **Do not add or change the password for an existing H2 database without a controlled H2 credential rotation and a verified backup**, or the Web UI will not be able to authenticate. Keep `conf` and `data` securely mounted and not publicly accessible.

Do not send `SIGKILL`, `docker kill`, or `docker compose down -v` as part of routine shutdown or migration. Allow the application to close naturally; a forced shutdown or power loss can still require recovery on next boot.

#### Ubuntu Docker smoke test (isolated, never touches production)

1. Build the new image from the corrected source (`docker compose build clamav-web-client`) and confirm the image tag or image ID (`docker compose images`).
2. Run:

```bash
bash scripts/verify-issue36-h2-shutdown.sh clamav-web-client:2.1.0beta2-local
```

The smoke test creates a **new disposable Docker volume** and container (no host-published ports or network), starts the application using its **packaged H2 default** (with no JDBC URL override), checks the new H2 database file, stops with a 60-second grace period, verifies no `.lock.db` remains, restarts against the same database, scans logs for H2 lock/recovery errors, and stops and verifies once more. The temporary volume and container are automatically deleted; use `KEEP_ISSUE36_VOLUME=1` only when you need to retain a failed test's synthetic database for investigation.

You can also run the JUnit class without starting production:

```bash
mvn -B -Dtest=Issue36H2ShutdownTest test
mvn -B verify
```

**Acceptance criteria:** a normal SIGTERM shutdown removes the file lock, and a subsequent restart reads the same database without H2 recovery or lock errors. A file lock still present **while the application is running** is normal; only check after it has stopped. Tests that reuse the existing production H2 file must be performed only during a planned downtime, after a backup.

##### Existing Compose deployment

Add under `services.clamav-web-client`:

```yaml
stop_grace_period: 60s
```

If you explicitly set the old URL in Compose, change it to:

```yaml
SPRING_DATASOURCE_URL: "jdbc:h2:file:./data/clamav-web-client;MODE=PostgreSQL;DB_CLOSE_DELAY=0"
```

Only change `SPRING_DATASOURCE_URL` when **the actual deployment uses that H2 file**. Keep any PostgreSQL/MySQL/MariaDB deployment URL as is. Changes to Compose environment require `docker compose up -d --force-recreate --no-deps clamav-web-client` after the new image has been successfully built and data backed up.

Official H2 documentation: https://h2database.github.io/html/features.html#closing_a_database and https://h2database.github.io/html/commands.html#set_db_close_delay
<!-- END: docs/ISSUE_36_H2_SHUTDOWN.md -->

[Back to contents](#contents)

<a id="topic-scanning-and-file-handling"></a>

## Scanning and file handling

- [Upload filenames, quarantine evidence and database transactions](#doc-docs-upload-filenames)
- [Upload cleanup, permissions and retention — issue #18](#doc-docs-upload-retention)
- [Quarantine identity and aggregate failure recovery (Flyway V11)](#doc-docs-quarantine-identity-v11)
- [Quarantine recovery V10 — operator and validation notes](#doc-docs-quarantine-recovery-v10)
- [Directory watcher coverage and retries — issue #17](#doc-docs-watcher-reliability)
- [Watcher retry ownership and live scan reconciliation (V12 candidate)](#doc-docs-watcher-retry-live-recovery-v12)
- [Daemon deadlines and scheduler isolation](#doc-docs-clamd-timeouts)
- [Issue #28 — Bounded job history, safe startup recovery, pagination](#doc-docs-issue-28-job-history-performance)
- [Issue #29 — Directory scanning throughput and partial failures](#doc-docs-issue-29-directory-scan-performance)
- [Issue #30 — Multipart upload performance and early 413 admission](#doc-docs-issue-30-upload-performance)
- [Multipart temporary directory in Configuration Center (v2.1.0beta2)](#doc-docs-issue-30-multipart-configuration-center)

<a id="doc-docs-upload-filenames"></a>
<!-- BEGIN: docs/UPLOAD_FILENAMES.md -->
### Upload filenames, quarantine evidence and database transactions

Issue [#19](https://github.com/Kosztyk/clamv-webui/issues/19) covers oversized filesystem components, silent quarantine errors and database connections retained during large upload copies. This edition addresses all three and preserves the upload cleanup/retention behavior from [issue #18](#doc-docs-upload-retention).

#### Display names and storage names

The submitted filename is a job label, separate from its storage component:

| Use | Rule |
|---|---|
| Job `target` | Strip client path components, replace control characters, use `upload` for an empty/invalid label, and cap at 1,024 UTF-16 units without splitting a surrogate pair |
| Upload disk component | A 32-character hex ID, `-`, and at most 120 ASCII characters from `[a-zA-Z0-9._-]`; at most 153 bytes in total |
| Extension | Preserve the last extension when it is at most 20 characters, including the dot, within the 120-character name bound |
| Uploaded copy in quarantine | The job's 32-character hex ID followed by `.bin`; 36 ASCII bytes |
| PATH/WATCH file in quarantine | A fresh 32-character hex ID followed by `.bin` for each file |

A 400-character ASCII or Unicode filename is preserved in the job's display label and does not create an oversized filesystem component. Duplicate labels have distinct ID-prefixed storage names. Quarantine uses a no-clobber move and owner-private permissions; it cannot exceed a filesystem component limit merely because the submitted name was long.

Existing stored and quarantined files keep their names. The UUID-prefixed upload format remains compatible with the retention task. Job labels longer than 1,024 UTF-16 units are shortened. Storage limits, allowed paths, upload byte limits and scan policy still apply.

#### Copy first, commit metadata afterward

Both browser and API uploads follow the same sequence:

1. Validate the full batch, reserve private upload files and hold in-flight storage leases.
2. Copy each stream while computing SHA-256 with `DigestInputStream`, without a second file read. No upload database transaction surrounds this phase.
3. Open a separate short transaction through `UploadJobCommitter`, save/flush all prepared job rows, and commit the batch.
4. Enqueue scans only after successful commit. Release leases after the durable outcome is known.

The upload entry point rejects an already-active caller transaction before any copy begins. `spring.jpa.open-in-view=false` is also the application default, so a request-scoped persistence context does not retain a connection acquired earlier in the request. Preserve this default when overriding Spring settings.

If copying, hashing or the job insert fails, the batch's files are removed. Confirmed commit rollback also removes them. If enqueue fails after commit, durable jobs and copies remain for queue reconciliation. Unknown commit outcomes conservatively retain the files for database-aware retention. These behaviors are tested against real H2/JPA transactions, including commit-time constraint failure. Source files from PATH/WATCH scans are outside upload deletion.

#### Visible quarantine failures

When quarantine is enabled but a move or permission-hardening step fails, the job detail page displays a warning. Both the legacy job API and `/api/v1/jobs/{id}` return safe evidence such as:

```json
{
  "verdict": "VIRUS_FOUND",
  "quarantineStatus": "FAILED",
  "error": {
    "code": "QUARANTINE_FAILED",
    "message": "Malware was detected, but quarantine could not be completed. An administrator can inspect this job."
  }
}
```

This is a partial response example. The malware verdict, signatures and timestamps remain available. Raw filesystem paths and exception text are not added to the public DTO. An administrator can inspect private job details and server logs. A move followed by a permission-hardening failure retains its recorded location while still reporting `FAILED`.

Disabling quarantine is not a quarantine failure; an infected upload without a recorded move remains `NOT_RECORDED`. Historical evidence is not retroactively invented. PATH/WATCH jobs without per-file evidence may remain `UNKNOWN` unless a failure was explicitly recorded. API/MCP consumers must allow `error` alongside `VIRUS_FOUND` and continue treating it as a malware detection.

After a persisted infected upload result, upload cleanup still attempts to remove any copy left in upload storage. Quarantined copies remain operator-managed. A failed quarantine attempt on a PATH/WATCH source does not authorize upload cleanup to delete that source. See [retention boundaries](#doc-docs-upload-retention-retention-boundaries).

#### Verification

Run the Java suite with JDK 21:

```bash
mvn verify
```

`UploadBatchPersistenceTest` covers 400-character ASCII and Unicode labels, bounded storage components, copied bytes, hashes, rollback and the transaction boundary. Its application Hikari pool has exactly **one connection**. Three concurrent uploads block mid-copy after a real pre-copy SQL query; all three observe no active transaction, the pool reports zero borrowed connections, and an independent `SELECT 1` succeeds while they remain blocked. On release, all three job batches persist and enqueue. A separate direct Flyway migration datasource prepares the same H2 database without enlarging the tested application pool. Another test rejects an ambient transaction before opening the upload stream.

`UploadStorageTest` moves a file with a 255-byte source component into a short quarantine name and covers failed-quarantine evidence/cleanup. `ApiV1CliSupportIntegrationTest` verifies both APIs and the administrator job page expose failure while preserving `VIRUS_FOUND` and masking server paths. Existing watcher, authentication and lifecycle regressions remain in the full suite.

`scripts/test-eicar-native.py --isolate` runs the packaged application and real ClamAV through native MULTISCAN with streaming fallback disabled. It submits a clean upload with a 400-character name and checks persisted verdicts, audit, completed-copy deletion and Linux filesystem isolation. Add `--quarantine-failure` to force an unwritable quarantine destination and verify the public `FAILED` / `QUARANTINE_FAILED` outcome for EICAR. This runner needs the real engine, shared libraries and a packaged JAR as described by its arguments; it does not execute a Docker image.

For an existing smoke environment, `scripts/smoke-eicar.sh` also accepts an optional safe ASCII `CLAMAV_SMOKE_FILENAME` and `CLAMAV_SMOKE_EXPECT_QUARANTINE_FAILED=true`. The latter requires an enabled, deliberately failing quarantine destination in an isolated test deployment. Do not change production quarantine settings merely to run this check.

See [executed results and limits](docs/security/upload-filenames-validation.json). No database schema migration or new Configuration Center field is required. Rebuild and recreate the application container using the existing deployment settings; retain its database, conf/data and encryption keys. Follow the existing [scanner migration instructions](#doc-docs-upload-retention-private-permissions-and-native-scanner-migration) when upgrading from a version before #18.
<!-- END: docs/UPLOAD_FILENAMES.md -->

<a id="doc-docs-upload-retention"></a>
<!-- BEGIN: docs/UPLOAD_RETENTION.md -->
### Upload cleanup, permissions and retention — issue #18

Local uploaded copies are temporary scanner inputs. Their job verdict, hash, size, signatures and audit record remain available after the copy is deleted. This policy covers uploads received by the Web UI's browser and local APIs; storage managed by an external REST scanner is that service's responsibility.

#### Completion and rollback

| Outcome | Default behavior |
|---|---|
| Clean upload | Delete its stored copy after the OK verdict is persisted and scan streams are closed |
| Infected upload, quarantine enabled and successful | Move into the private quarantine directory; retain its quarantine path and verdict |
| Infected upload, quarantine disabled or unsuccessful | Delete the uploaded copy after the VIRUS_FOUND verdict is persisted |
| Scan error | Retain the copy for diagnosis until upload retention expires |
| Queued/running job | Preserve its file regardless of age |
| Upload transaction rolls back | Remove complete and partially written copies from that batch |
| Database commit fails | Transaction-completion cleanup removes the batch files on confirmed rollback |
| Enqueue fails after a successful commit | Keep the durable QUEUED job and its copy for the existing queue reconciler |

Failed multi-file requests clean all files created by that request. Both browser and API entry points copy/hash outside a database transaction, then commit all job rows in a separate short transaction. File leases remain active across preparation and that commit, so rollback cleanup and retention protection still apply. A transaction with an unknown commit outcome conservatively retains files for later database-aware retention. Cleanup errors are logged and retried by retention; source files from PATH/WATCH scans are never deleted by upload cleanup. See [long filenames and transaction boundaries](#doc-docs-upload-filenames).

If quarantine fails, the job page records a warning and both job APIs expose `quarantineStatus: FAILED` with error code `QUARANTINE_FAILED`. The malware verdict remains `VIRUS_FOUND`. Cleanup still attempts to delete the infected uploaded copy after its result is persisted; this does not delete PATH/WATCH source files. Quarantine filenames are bounded opaque IDs, independent of the submitted filename.

#### Configuration Center and environment settings

Open **Configuration Center → Scanning → Upload cleanup and history**. Changes are live and use the normal reviewed administrator verification. Deployment overrides remain authoritative.

| GUI field | Property | Environment variable | Default / range |
|---|---|---|---|
| Delete clean uploads | `app.uploads.deleteClean` | `CLAMAV_UPLOADS_DELETE_CLEAN` | `true` |
| Upload retention (hours) | `app.uploads.retentionHours` | `CLAMAV_UPLOADS_RETENTION_HOURS` | `24`; 1–8760 |
| Job history retention (days) | `app.history.jobsRetentionDays` | `CLAMAV_HISTORY_JOBS_RETENTION_DAYS` | `0` keeps history; 1–3650 enables pruning |
| Audit history retention (days) | `app.history.auditRetentionDays` | `CLAMAV_HISTORY_AUDIT_RETENTION_DAYS` | `0` keeps history; 1–3650 enables pruning |

For deployment-managed settings, add only the settings you want to control in Compose:

```yaml
environment:
  CLAMAV_UPLOADS_DELETE_CLEAN: "true"
  CLAMAV_UPLOADS_RETENTION_HOURS: "24"
  # Optional permanent history pruning; omit these to keep all job/audit records.
  CLAMAV_HISTORY_JOBS_RETENTION_DAYS: "90"
  CLAMAV_HISTORY_AUDIT_RETENTION_DAYS: "365"
```

Recreate the container after changing deployment variables. To use GUI management instead, omit those variables. Disabling immediate clean deletion retains clean copies only until the configured upload retention expires. Infected copies are still quarantined or deleted.

<a id="doc-docs-upload-retention-retention-boundaries"></a>

#### Retention boundaries

The retention task first runs one minute after startup, then hourly. It considers only regular files directly inside the configured upload directory whose names match the application's UUID-prefixed upload format. It never recursively deletes arbitrary directories, follows file symlinks or deletes unknown/manual filenames. Old versions used the same filename format, so eligible legacy copies and rollback orphans are included.

A candidate must be older than the configured retention. A corresponding job protects it while QUEUED/RUNNING, and a recently finished job protects it for the full retention period after completion too. In-progress copies remain protected before their job rows commit. If the database cannot be checked, the file is retained. Changing the configured upload directory does not authorize sweeping a former directory; review old storage separately after its jobs finish.

Job and audit history pruning are independent and **disabled by default**. When enabled, cleanup advances through all old records in 500-row primary-key batches. It removes only FINISHED jobs whose stored artifacts are confirmed absent. Jobs with quarantine paths remain for evidence tracking, even if their history age exceeds the chosen duration. Quarantine files are not automatically removed. Audit retention applies to SQL `audit_events`; the independent configuration audit file and server log rotation remain deployment-managed. It permanently removes old SQL audit records regardless of job retention, so choose it to match your recordkeeping needs.

<a id="doc-docs-upload-retention-private-permissions-and-native-scanner-migration"></a>

#### Private permissions and native scanner migration

On POSIX filesystems, new upload/quarantine directories use `0700` and files use `0600`. Files are created privately before bytes are written; cleanup also tightens eligible legacy upload permissions. Filesystems without POSIX attributes retain their native ACL policy and must have restricted ACLs configured by the operator.

Native path scanning requires both identical paths and filesystem read permission. The [shared-path override](examples/compose/shared-paths.override.yaml) builds `clamav-server:1.5.5-uid10001-local` using an inline copy of [Dockerfile.clamd](Dockerfile.clamd). Its official ClamAV 1.5.5 base remains pinned by digest. The build changes the `clamav` account to UID/GID 10001, matching the Web UI's private upload owner, while retaining the upstream entrypoint and daemon configuration. Signature/log ownership is adjusted; application configuration, database and quarantine are still not mounted into ClamD. Port 3310 remains unpublished, and only uploads are shared read-only.

Rebuild **both services** when using the bundled native scanner:

```bash
sudo install -d -o 10001 -g 10001 -m 0700 data/uploads
docker compose -f docker-compose.yml -f examples/compose/shared-paths.override.yaml config --quiet
docker compose -f docker-compose.yml -f examples/compose/shared-paths.override.yaml up -d --build --force-recreate clamav-server clamav-web-client
```

Keep existing database credentials, conf/data volumes and encryption keys. No schema migration is required. An old prebuilt ClamD image with a different daemon UID cannot read new private uploads just because a path is shared. For a separately managed scanner, align its daemon UID with the upload owner or use INSTREAM:

```yaml
environment:
  CLAMAV_UPLOAD_PATH_SCAN_ENABLED: "false"
```

INSTREAM does not need an upload mount or matching filesystem ownership. Native ClamdTop filenames remain available in the UID-aligned bundled setup. The standalone INSTREAM example keeps the official scanner image directly. The optional shared-path override builds the matching-UID variant; use a recent Compose version supporting `dockerfile_inline` and `!reset`, and validate the merged configuration before starting it.

#### Verification

`UploadStorageTest` exercises the real scan worker's completion logic with synthetic scan results, clean retention opt-out, infected deletion/quarantine, failed quarantine, active/recent file protection, orphan expiration, leases, symlinks, containment, private modes and collision safety. `UploadBatchPersistenceTest` uses real H2/JPA transactions to verify browser/API multi-file rollback, commit-time database failure, durable queue recovery and multi-batch history pruning. The four fields also participate in the generic configuration review/persistence and deployment override tests.

`scripts/test-eicar-native.py --isolate` runs the rebuilt application with real ClamAV 1.4.7 in separate restricted Linux filesystems. It scans EICAR and a clean fixture through native MULTISCAN with streaming fallback disabled, checks persisted verdicts and audit, waits for both stored copies to disappear, and rechecks private-state/read-only mount isolation. This is not a Docker image execution test. CI builds the derived scanner image and runs the same clean/infected smoke and live isolation checks. See [the delivery validation record](docs/security/upload-retention-validation.json) for executed results and limits.

Upstream references: [official ClamAV Docker documentation](https://docs.clamav.net/manual/Installing/Docker.html), [official 1.4 Alpine Dockerfile and daemon account](https://github.com/Cisco-Talos/clamav-docker/blob/main/clamav/1.4/alpine/Dockerfile).
<!-- END: docs/UPLOAD_RETENTION.md -->

<a id="doc-docs-quarantine-identity-v11"></a>
<!-- BEGIN: docs/QUARANTINE_IDENTITY_V11.md -->
### Quarantine identity and aggregate failure recovery (Flyway V11)

**Status:** v2.1.0beta2 local source candidate; NOT a production-tested release.

#### Two corrected failure modes

1. **Mixed quarantine outcomes.** A successful permission repair for one infected file must not clear the failure marker for another infected file rejected by path authorization. Before moving any file, the coordinator now reserves a **complete set** of per-detection journal records in one transaction, including a durable `FAILED` record for each rejected or inaccessible candidate. Warning reconciliation inspects every staged detection, not just unfinished journal rows. Missing journal entries are treated as unresolved (fail closed).
2. **Replaced source on restart or before a normal move.** A pathname is not proof of the file that was examined. Each authorized candidate is fingerprinted with streaming SHA-256 and file size **after the ClamAV result and before the journal reservation**. Evidence is committed before any file is moved. The move rechecks that evidence and validates the destination afterward; a content mismatch refuses to move the new occupant or attempts a no-overwrite rollback if it changed during the move. Restart recovery never creates a fresh fingerprint for an unjournaled staged detection; it leaves that path untouched and records a quarantine failure. Recovered PREPARED records without V11 evidence also fail closed instead of moving by pathname alone.

#### Schema V11

New nullable columns on `quarantine_artifacts`:

- `source_sha256 VARCHAR(64)` — lowercase SHA-256 content evidence.
- `source_size_bytes BIGINT` — captured file size.
- `failure_code VARCHAR(32)` — explicit failure reason for rejected/invalid detection paths and unavailable evidence.

New nullable `scan_jobs.quarantine_requested BOOLEAN` persists whether quarantine was enabled when the positive scan was staged, so a later settings change cannot silently convert disabled scans into recovery moves, or conceal a missed requested quarantine.

Migrations are supplied for **H2, PostgreSQL, MySQL, and MariaDB**. Existing records remain nullable. They are not backfilled using files at their present location, which could be replacements. The migration contains no mass-file scan or purge.

#### Crash-window behavior

| Crash point | Restart action |
|---|---|
| Positive verdict staged but no batch reservation committed | Mark requested quarantine unresolved; **do not move** any file identified only by its pathname |
| Complete batch reserved but no move | Revalidate each source against its original path scope and committed content evidence before moving |
| One of several files moved | Verify existing destination content, repair permissions where necessary, process other reserved files, then finalize |
| A source was replaced, vanished, or became a symlink | Preserve replacement/original location; record quarantine failure and preserve `VIRUS_FOUND` |
| One rejected source and another with pending permission repair | Keep failure warning even after the permission repair succeeds |
| Journal transition or reservation commit fails | Leave positive verdict staged and job unfinished for recovery; do not claim successful quarantine |

A failed post-move rollback is logged and leaves the scan recoverable for further reconciliation; it is not reported as a successful quarantine. Quarantine never overwrites an existing file at the original location on rollback.

#### Limits and operating requirements

- Hashing is streaming and memory-bounded but incurs **additional disk I/O proportional to the sizes of detected files**, including a check immediately before movement and a post-move check. Capacity-test with large malware detections on your actual filesystem.
- Source hashes are collected **after** ClamAV returns the detection. If an attacker changes a file between the daemon scanning it and this evidence collection, no pathname-based application can prove that the exact bytes fingerprinted were the bytes originally scanned. For high-assurance workflows use immutable scan snapshots / trusted read-only inputs. The fix specifically closes replacement after journal reservation and during recovery, not every possible concurrent-filesystem race.
- A previously staged scan with missing evidence is deliberately not auto-quarantined on restart. Its `VIRUS_FOUND` verdict is preserved with a `SOURCE_FAILURE` warning and requires operator review or a fresh scan. Do not remove such files based on the old verdict alone.
- Database history retention still honors every existing quarantine artifact. Never delete the quarantine directory or journal rows without a controlled reconciliation procedure.

#### Required release verification

1. Back up the database, upload directory and quarantine directory together.
2. Run the complete Maven/JUnit/quality suite, especially `QuarantineEvidenceRegressionTest`, `QuarantineRecoveryCompletenessTest`, `QuarantineArtifactCoordinatorTest` and `QuarantineIdentityMigrationTest`.
3. Apply V1–V11 on fresh databases and V9/V10 → V11 on **all four actual DB vendors**, then validate JPA mappings.
4. Test crashes at staging, batch reservation, individual source move, journal transition and post-commit notification boundaries with multiple infected files. Verify old PREPARED rows without evidence do not move a replacement.
5. Test authorization failures, symlinks, identical-size replacement content, partial directory scan, permission repair with another failed entry, and configuration toggles.
6. Run the live ClamAV and Docker stop/restart suites. Offline source tests alone cannot qualify production deployment.

Do not downgrade an already migrated database to an older binary without restoring a matching backup. V11 schema changes have **not** been exercised against production databases in the packaging environment.

Legacy PREPARED records without saved fingerprints are not treated as successfully verified, even if a file exists at the expected quarantine destination. Recovery records `MISSING_EVIDENCE`, preserves the existing file without moving it, and retains the quarantine-failure warning for manual review.
<!-- END: docs/QUARANTINE_IDENTITY_V11.md -->

<a id="doc-docs-quarantine-recovery-v10"></a>
<!-- BEGIN: docs/QUARANTINE_RECOVERY_V10.md -->
### Quarantine recovery V10 — operator and validation notes

**Status:** local v2.1.0beta2 source candidate. Not yet released or approved for production.

#### Why V10 is required

A crash can occur after ClamAV returns `VIRUS_FOUND`, after the verdict is staged,
between individual file moves, or after a move but before the journal transition commits.
To resume safely, the application must know whether the original path target was a
file or a directory. V10 adds nullable `scan_jobs.scan_target_was_directory` to
H2, PostgreSQL, MySQL and MariaDB. Existing rows intentionally retain NULL;
recovery never widens their allowed move scope by guessing from the current
filesystem. A legacy staged positive result can therefore be recorded with a
quarantine-failure warning instead of moving a potentially unauthorized file.

#### Crash and failure semantics

For a positive scan, the detection verdict and original scan scope are persisted
before source quarantine begins. Each candidate gets a committed `PREPARED`
journal entry before a file move. Transition failures leave the scan unfinished
for startup reconciliation. Recovery checks the entire persisted detection set,
including candidates for which no journal row was created before termination.
Recovered `HARDEN_FAILED` records are retried, including records attached to
finished jobs. History pruning retains jobs with any existing journaled evidence.

The detection report stored in `scan_jobs.found_viruses_json` is limited to
48 KiB of serialized UTF-8; excess paths or signatures are omitted with a
warning, and the malware verdict remains positive. This cap protects the
MySQL/MariaDB `TEXT` column, but **does not** bound every upstream protocol
parser's in-memory allocations. If the cap is reached, review the warning and
consider a broader incident response/manual scan.

#### Deployment checklist

1. Take a verified backup of the database and the configured quarantine and upload directories.
2. Run the complete Maven test and quality suite (`mvn -B -ntp clean verify`) in the supported JDK.
3. Test **both fresh installs and migrations from v9** on H2, PostgreSQL, MySQL and MariaDB.
4. Run Docker/ClamAV crash-injection tests at each journal/FS commit boundary with two or more infected files, including scan cancellation and permission-denied cases.
5. Confirm history retention does not remove rows for any file still quarantined; verify clean, infected and partial-scan API responses.
6. Only after checks pass, deploy in a maintenance window with enough database and Docker stop grace; do not attempt to roll back the binary against a v10 database without restoring a compatible backup.

The included unit tests and standalone Java harness provide partial evidence.
A syntax-only Java parse or source-string check is not a replacement for the
Spring transaction and real-database tests described above.

#### V11 follow-up: changed recovery guarantees

V11 supersedes the older assumption above that a staged detection lacking a
journal entry can safely be quarantined after restart. It cannot: the file
may have been replaced. **Only candidates with committed content evidence may
be moved by recovery.** The full detection set is batch-journaled before the
first move, and rejected candidates get `FAILED` rows. See
[quarantine identity and V11 migration](#doc-docs-quarantine-identity-v11).
<!-- END: docs/QUARANTINE_RECOVERY_V10.md -->

<a id="doc-docs-watcher-reliability"></a>
<!-- BEGIN: docs/WATCHER_RELIABILITY.md -->
### Directory watcher coverage and retries — issue #17

An enabled watch eventually traverses its complete directory tree in an incremental cycle spread across scheduler ticks. The old first-1,000-files and five-level limits remain removed. Eligible files beyond either boundary create WATCH jobs as their entries are reached. Directory symlinks are not followed, preventing recursive cycles; file symlinks are allowed only when their real target is inside an allowed root. Disabled endpoints and current application/daemon scan policies still control submissions.

#### Timing and workload

The scheduler runs every second. A completed scan cycle waits for the configured `app.watch.pollSeconds` interval (5–3600 seconds, default 30) before starting another. **An incomplete cycle continues on the next scheduler tick**, without waiting for the full interval again. Each tick inspects at most **256 filesystem entries across all enabled watched roots** and has an approximately **750 ms cooperative processing budget**. Slow database transactions may make a tick longer than this budget; it is not a hard execution timeout. Large directories are completed over multiple ticks, and other roots receive round-robin opportunities. One poll runs at a time.

Filesystem iteration is lazy and depth-first. The watcher keeps only the open ancestor directory streams for its current unfinished traversals, not a list of every file. Memory for the directory cursors is proportional to **tree depth and active watched roots**, not the number of historical files. Directory streams are closed when the cycle completes, a watch is disabled/removed, the watcher stops, or Spring destroys the service. Restarting the application abandons an unfinished traversal; the next due cycle begins at the root and will skip previously submitted unchanged fingerprints. This is an at-least-once discovery process, not an exactly-once filesystem snapshot.

**Marker lookups use indexed `path IN (...)` equality queries for at most 128 paths**, never a full historical prefix load. Each file's scan-job submission and fingerprint update remain in a single transaction. The existing unique path index is reused; no migration is necessary. A marker-lookup failure skips only the affected batch in that cycle and retries it on a subsequent full cycle. A file may be discovered later when a huge tree is watched, and newly created/deleted files during a traversal may be observed in the next cycle. File and directory symlink restrictions, allowed-root checks, and downstream policy validation are unchanged.

The file-count and depth ceilings remain removed, but individual filesystem operations and database commits can still be slow, especially on network shares. Deep directory nesting consumes one open stream per active ancestor level. Monitor watched root size, available file descriptors, queue pressure and WARN logs for delayed coverage.

#### Submission and failure behavior

| Situation | Result |
|---|---|
| New or changed eligible file | Commit a durable WATCH job and its new fingerprint together in one per-file transaction |
| Unchanged size/mtime | Retain the fingerprint and avoid duplicate submission |
| Job creation, validation or database write fails before commit | Roll back both changes, retain any old fingerprint, log a WARN with the path and retry on a subsequent poll |
| Marker write fails after job insertion | Roll back the job too; the worker is queued only after a successful commit |
| In-memory enqueue fails after commit | Keep the durable QUEUED job and fingerprint; the existing periodic scan queue reconciler retries enqueueing without creating another job |
| A file/directory is unreadable or resolves outside allowed roots | Log the affected path; continue other readable entries; do not mark it submitted |
| A completed scan has an error verdict | Inspect the Scan Jobs error and correct the cause; a fingerprint records submission, not a clean verdict |

Failures for one file do not stop remaining files from being considered. Each completed directory traversal logs counts for eligible files, submitted jobs, unchanged files, skipped paths and failures. Fingerprints returned for a small lookup batch are not mutated before a replacement commits.

The cache uses size and modification time, not a content hash. A rewrite that preserves both values is not a reliable change signal. The existing watcher is a polling scanner rather than a real-time filesystem security monitor.

#### Deleted paths and upgrade recovery

An hourly task prunes markers for paths the operating system confirms no longer exist. It also covers rows left by inactive/deleted watch registrations. It reads at most 500 rows at a time, advances by primary key and continues through all batches; deleting one batch cannot shift later rows past an offset. Paths with unknown/inaccessible existence are retained. This removes cache rows only, never source files, scan jobs or audit records.

Rebuild/recreate the Web UI with its existing database, configuration, data and keys. No schema migration is needed. Existing watch registrations and fingerprints remain. The next due traversal cycle progressively reaches previously unvisited files beyond the old limits.

If an older deployment may already have recorded a file without a corresponding scan, its historical fingerprint cannot prove scan completion. To request a full resubmission, stop the Web UI and back up its database, then run this statement against that application's database using your normal database administration tool:

```sql
DELETE FROM processed_files;
```

Restart the Web UI with the intended watches enabled. It will resubmit all eligible files in those watches. This clears only the watcher fingerprint cache; existing jobs and audit history remain. An unchanged file with a legitimately queued or completed job normally requires no cache reset.

#### Verification

`WatcherPersistenceTest` runs the real JPA repositories, Flyway schema and transactional submission service against H2. It creates 2,500 files and advances multiple scheduled ticks to verify 2,500 durable WATCH jobs/fingerprints and no duplicate jobs on an unchanged rescan. It injects a failure after job insertion for new and changed files, forces a real marker constraint failure, verifies rollback/retry, checks post-commit queue recovery, tests indexed exact-path lookup for wildcard-containing and sibling names, and prunes more than two batches.

`WatcherCoverageTest` covers deep paths, per-file failure continuation, WARN paths, preservation of previous fingerprints, symlink containment and overlapping polls. `WatcherIncrementalTest` covers the per-tick entry cap, 128-key lookup cap, round-robin root fairness, timing, interruption of an in-progress cycle, and retry after a transient marker lookup error. Existing scheduling/disabled-endpoint tests remain in `WatcherConfigurationTest`. Run `mvn verify`; see [the delivery validation record](docs/security/watcher-reliability-validation.json) for exact executed checks. Worker enqueueing is mocked in persistence tests, so these tests prove durable job coverage rather than 2,500 live ClamD scans.
<!-- END: docs/WATCHER_RELIABILITY.md -->

<a id="doc-docs-watcher-retry-live-recovery-v12"></a>
<!-- BEGIN: docs/WATCHER_RETRY_LIVE_RECOVERY_V12.md -->
### Watcher retry ownership and live scan reconciliation (V12 candidate)

#### Behavioral contract

- A persisted WATCH fingerprint is associated with its submitted scan job (`last_scan_job_id`), not a successful verdict until that job finishes.
- The marker suppresses duplicate submissions while its scan remains queued/running or has successfully finished.
- A final `ERROR` verdict updates the *currently owned* marker in the same DB transaction with a bounded exponential deadline (30 s initial, maximum 1 h). An old job must never alter a marker taken over by a newer submission.
- After the retry deadline, unchanged files become eligible for a fresh WATCH job. Changing the file fingerprint resets retry history.
- The incremental watcher continues to visit files and roots under its existing 256-entry/tick and 128-marker-lookup limits; no global marker preload was added.
- Live periodic reconciliation recovers bounded pages of stranded staged positive jobs without re-scanning possibly moved or replaced files; it skips jobs owned by local workers. Separately, unowned RUNNING jobs with no staged detection older than five minutes are conditionally returned to QUEUED. Failure attempts are backed off.
- Non-default endpoint directory scans use the same symlink/no-traversal preflight before issuing native MULTISCAN; if local configuration discovery is disabled, a null primary config snapshot does not disable remote scanning. Allowed-root changes still invalidate the scan.
- Public API v1 reports positive detections with truncated persisted results as `INCOMPLETE` with a `DETECTION_REPORT_TRUNCATED` diagnostic. This does not reconstruct omitted detections.

#### V12 schema migration

New nullable `processed_files.last_scan_job_id` (varchar 64), non-null `retry_failures` default 0, nullable `retry_after` and an index on `last_scan_job_id` are introduced by Flyway V12 in H2, PostgreSQL, MySQL and MariaDB.

Legacy rows have no known successful job identity. They will be eligible for a one-time rescan when encountered by the incremental watcher. Database backup and rollback planning are mandatory before upgrade.

#### Validation / release restriction

Source syntax, source-contract checks and offline Java compilation checks can be run without Maven. They are **not** a substitute for JUnit, real Spring JPA transactional tests, or actual Flyway migrations. Run `mvn -B -ntp clean verify` with JDK 21 and Maven >= 3.9. Then run the fresh/upgrade migrations and Docker/ClamAV restart tests against each supported DB before any production release.

Noteworthy limitations: a multi-instance deployment is not supported by the process-local in-flight ownership mechanism; very large ClamAV reports are still bounded and must be treated as incomplete rather than assumed fully quarantined; file-content evidence is collected after ClamAV scans rather than from an immutable scan snapshot.
<!-- END: docs/WATCHER_RETRY_LIVE_RECOVERY_V12.md -->

<a id="doc-docs-clamd-timeouts"></a>
<!-- BEGIN: docs/CLAMD_TIMEOUTS.md -->
### Daemon deadlines and scheduler isolation

Issue [#20](https://github.com/Kosztyk/clamv-webui/issues/20) covered a single shared scheduler thread and TCP calls that could block on the operating system's default timeouts. This edition provides a scheduler pool and a bounded socket client for both TCP and Unix endpoints.

#### Defaults and deployment settings

| Setting | Property | Environment variable | Default | Allowed range |
|---|---|---|---|---|
| DNS + connect budget | `clamav.client.connect-timeout` | `CLAMAV_CLIENT_CONNECT_TIMEOUT` | `3s` | 1 ms–1 minute |
| Health/command budget | `clamav.client.command-timeout` | `CLAMAV_CLIENT_COMMAND_TIMEOUT` | `5s` | 1 ms–1 minute |
| Total scan budget | `clamav.client.scan-timeout` | `CLAMAV_CLIENT_SCAN_TIMEOUT` | `24h` | 1 ms–7 days |
| Scheduled worker threads | `spring.task.scheduling.pool.size` | `SPRING_TASK_SCHEDULING_POOL_SIZE` | `4` | 4–64 |

For optional deployment overrides:

```yaml
environment:
  CLAMAV_CLIENT_CONNECT_TIMEOUT: "3s"
  CLAMAV_CLIENT_COMMAND_TIMEOUT: "5s"
  CLAMAV_CLIENT_SCAN_TIMEOUT: "24h"
  SPRING_TASK_SCHEDULING_POOL_SIZE: "4"
```

These infrastructure settings apply at application startup; recreate the application after changing them. They add no Configuration Center fields. Invalid/unbounded durations and unsafe pool sizes fail startup. The existing configuration catalogue still has 113 fields. REST scanner HTTP budgets and ClamD's own scan/body limits remain separate settings.

The explicit `ThreadPoolTaskScheduler` keeps fixed-delay work in a real pool even when virtual threads are enabled. A scheduled task does not overlap its own previous fixed-delay invocation. The pool allows other tasks to run while the metrics sampler waits for an endpoint.

#### Which operations are bounded

Health clients created by `probeFor` share **one total command deadline** across PING, VERSION and STATS. `/main`, `/api/clamdtop`, v1 ClamD health and metrics snapshots use this mode. A peer that answers PING slowly cannot obtain a fresh five seconds for each remaining command. Individual controls on a regular scan client also have a command deadline.

DNS resolution and connecting share a shorter budget, capped by the remaining operation deadline. DNS uses two daemon workers and a queue of sixteen; calls time out or fail when capacity is unavailable. Native OS resolution can ignore cancellation, but cannot create unbounded resolver threads or queues. Numeric addresses remain usable when hostname DNS is saturated.

INSTREAM and MULTISCAN have a separate total scan budget, including connection, streaming and response reading. Network writes also have a command-sized inactivity budget, capped by the remaining scan time. A daemon that stops reading an upload cannot leave a socket write blocked indefinitely. File streams used by the application are local stored files; this network deadline does not promise to interrupt arbitrary blocking filesystem/InputStream implementations.

The shared protocol implementation uses nonblocking channels and selectors with monotonic deadlines. Reads do not renew the total deadline whenever a byte arrives, so trickled data cannot keep a probe alive forever. Connections/selectors close on success, timeout, interruption or response-limit failure. All replies are capped at **4 MiB**. Oversized or malformed scan replies fail the scan; they do not become clean results.

TCP now uses the same framing/parser as Unix sockets: NUL-framed commands, network-byte-order INSTREAM chunks, all MULTISCAN records and STATS termination at END. TCP retains the endpoint's configured UNIX/Windows path conversion. Native upload path scans also use this client, replacing their separate raw-socket reader. The application uses the platform and scan result types from `xyz.capybara:clamav-client` 2.3.0. Its own socket client enforces the deadlines above on both transports. Stream size errors and malformed verdicts fail the scan. A clean response needs a nonempty target followed by `: OK` and a detection needs a nonempty signature.

Each INSTREAM and MULTISCAN verdict must end with a NUL byte. If the connection closes during a record, the client reports an incomplete scan even when a previous record was complete or the final bytes spell `OK`.

#### Visible failures and practical limits

| Surface | Unreachable or silent daemon |
|---|---|
| `/api/clamdtop` | HTTP 200 with `ok: false` and an error, within the probe budget |
| `/api/v1/health/clamd` | HTTP 503 with `connectivity: DOWN` |
| `/main` | Renders the daemon error instead of waiting for OS TCP timeouts |
| Scheduled ClamD metrics | Endpoint marked unavailable; unrelated scheduled work can proceed |
| Scan job | Persists `ERROR` on timeout, subject to existing database availability/recovery handling |

Timeout scan failures use the existing bounded `TIMEOUT` metrics label. Public job error summaries continue masking private diagnostic text. A native path-scan failure can still use the configured INSTREAM fallback, which receives its own bounded scan operation. Upload cleanup and retention from #18/#19 remain in effect; failed scan copies are retained for diagnosis until retention expires.

Metrics still visits the configured endpoint slots sequentially. Twelve failing endpoints can therefore occupy that sampler for up to roughly twelve probe budgets; this does not reserve all four scheduler threads. The change bounds daemon network work and removes the single-thread coupling; it does not guarantee deadlines for unrelated database outages, slow mounted filesystems or custom scheduler replacements.

#### Tests and runtime checks

Run with JDK 21/Maven:

```bash
mvn verify
python3 tools/verify-clamd-timeouts.py --jar target/clamav-web-client-2.1.1.jar
```

`TcpClamdClientTest` uses real local TCP peers for normal framing, streaming, Windows path conversion, multiple detection records, empty/error replies, a peer that never responds, trickled replies, stalled upload writes, response caps, scan deadlines and a shared multi-command probe deadline. A fake native DNS resolver that ignores interruption verifies bounded capacity and continued literal-address resolution.

`ClamdSchedulingTest` checks defaults/overrides and invalid startup settings. Its real metrics collector blocks on a silent TCP peer while an independent Spring `@Scheduled` task keeps ticking before the network timeout. `ClamdProbeTimeoutIntegrationTest` sends MockMvc requests through real TCP clients to a silent peer and a TEST-NET address, checking the legacy API, Main and v1 health failure behavior. Existing lifecycle, lockout, forwarding, provider and watcher regressions remain in the full suite.

`tools/verify-clamd-timeouts.py` starts the actual packaged HTTP application with isolated H2/conf/data and synthetic TCP peers. It verifies real scheduled configuration polling progresses while the metrics probe is blocked, a healthy endpoint remains usable, default five-second failures on the three HTTP surfaces, connection closure and continued application liveness. This fixture does not scan malware.

Separately, `scripts/test-eicar-native.py --isolate` uses real ClamAV 1.4.7 and an EICAR-only signature fixture through native MULTISCAN with fallback disabled. Both clean and infected uploads, 400-character labels, cleanup, audit and private-state/read-only mount isolation are checked. Its `--quarantine-failure` scenario verifies #19 warning behavior with the new transport too. Native Linux namespaces are distinct from Docker image execution.

See [the executed validation record](docs/security/clamd-timeouts-validation.json). No schema migration is needed. Keep the database, conf/data and encryption keys; rebuild/recreate the application with existing deployment settings. Earlier versions' [private native-scanner migration](#doc-docs-upload-retention-private-permissions-and-native-scanner-migration) still applies when upgrading from before #18.

Primary references: [ClamD wire protocol](https://docs.clamav.net/manual/Usage/ClamdProtocol.html) and [Spring Boot scheduling](https://docs.spring.io/spring-boot/reference/features/task-execution-and-scheduling.html).
<!-- END: docs/CLAMD_TIMEOUTS.md -->

<a id="doc-docs-issue-28-job-history-performance"></a>
<!-- BEGIN: docs/ISSUE_28_JOB_HISTORY_PERFORMANCE.md -->
### Issue #28 — Bounded job history, safe startup recovery, pagination

**Source baseline:** ClamAV Web UI v2.1.0beta2 including fixes #25, #26 and #27. These fixes and the earlier #13–#24 security controls remain in place. No DB rows are deleted or rewritten by the history optimization.

#### Changes in this build

1. `ScanJobSummary` is a scalar JPQL constructor projection. Dashboard, scan history, `/jobs`, `/jobs/table`, and the legacy `/api/jobs` use it instead of hydrated `ScanJob` entities. SQL returns basic metadata, a nullable endpoint ID/name, and timing/size scalars. It **does not select** `found_viruses_json`, `error_message`, `stored_path` or `quarantine_path`. Endpoint objects are not materialized for these views.
2. The `ScanJob.endpoint` association is `LAZY`; `ScanJobRepository.findById()` explicitly fetches the endpoint for full job detail, execution, and authorization. `/api/v1/jobs` (full DTO API with token path-scope filtering) keeps its existing rich response; it converts rows while a read-only transaction is active. Those API v1 requests still load rich records when necessary for their published contract.
3. `/jobs` and `/jobs/table` are paginated with `page` (zero-based) and `size` (1–100, UI choices 25/50/100). Sorting is stable: newest `submitted_at DESC`, then `id DESC`. The live-refresh fragment follows the selected page/size, retaining the previous authorization and no-cache behavior. Dashboard and scan previews show 25 entries. The legacy `/api/jobs` remains a 200-item response but queries only metadata; use `/api/jobs/{id}` to obtain signatures, specific error detail, and quarantine status. The list's signatures will be empty and error status generic by design.
4. Startup recovery no longer invokes `findAll()` or per-job `save()`. A single indexed update converts `RUNNING` rows to `QUEUED` and the dispatcher enqueues only the oldest 100 queued job IDs at a time; the existing periodic reconciler continues in bounded batches. Executor CAS claiming and in-memory deduplication remain unchanged. This preserves the single-instance recovery model; this is **not** a distributed scan scheduler.
5. The expensive global `SettingsService.snapshot()` call was removed from the shared MVC model interceptor. The active settings page redirects to Configuration Center and does not need a full settings copy.
6. Adds Flyway `V5__scan_jobs_history_indexes.sql` for H2, PostgreSQL, MySQL and MariaDB: indexed `(status, submitted_at, id)` recovery and `(submitted_at DESC, id DESC)` latest-job paging. Flyway must apply the migration on startup. Plan a maintenance window for a very large existing job table because index creation can temporarily lock/write-amplify the table depending on the database engine.

#### Upgrade and compatibility

**No environment variables or Docker Compose changes required.** Preserve existing PostgreSQL/MariaDB/MySQL/H2 database and authentication configuration. Make a backup before upgrading. Flyway applies the new index migration automatically to a normal existing Flyway-managed database. Do not switch on Flyway baseline flags unless the existing deployment specifically requires baselining.

The legacy `GET /api/jobs` continues returning a list of the existing `Job` DTO fields, but its list-only `signatures`, detailed error and quarantine status are intentionally omitted/simplified. Request `/api/jobs/{id}` for complete per-job information. `/api/v1/jobs` continues its existing scoped API contract. Native filename scanning and upload cleanup are untouched.

#### Validation

New tests:

- `Issue28JobHistoryTest`: Spring Data/H2 query results, pagination, JOINed endpoint metadata, and SQL-inspector exclusion of `TEXT` columns; one bulk state reset; bounded ID-only query.
- `Issue28StartupRecoveryTest`: asserts only a bounded ID query and a single bulk reset (no `findAll()`/per-job `save()`), including recovery poll.
- `JobsLiveViewTest`: adds pagination/live fragment assertions while retaining authorization, escaping and context-path checks.

Run with Maven and JDK 17 or a supported newer JDK:

```bash
mvn -B -Dtest=Issue28JobHistoryTest,Issue28StartupRecoveryTest,JobsLiveViewTest test
mvn -B verify
```

For local SQL inspection, add `logging.level.org.hibernate.SQL=DEBUG`, request `/dashboard` and `/jobs?page=0&size=25`, and verify SELECTs do not include `found_viruses_json` and `error_message`. **Individual `/jobs/{id}` detail requests must still fetch those fields**.

For the 1,000,000-row acceptance criterion, populate a **staging-only** database, not production. Compare JVM heap and cold-start elapsed time before/after; inspect SQL/EXPLAIN plans with the new indexes. The startup SQL must not enumerate finished rows. An actual million-row benchmark and full Maven run have **not** been executed in the artifact creation environment; do not claim production performance until they have passed.
<!-- END: docs/ISSUE_28_JOB_HISTORY_PERFORMANCE.md -->

<a id="doc-docs-issue-29-directory-scan-performance"></a>
<!-- BEGIN: docs/ISSUE_29_DIRECTORY_SCAN_PERFORMANCE.md -->
### Issue #29 — Directory scanning throughput and partial failures

**Source version:** ClamAV Web UI `v2.1.0beta2` local candidate, incorporating issues #13–#28. No GitHub changes or releases are made by this package.

#### What changed

The default endpoint's mounted-daemon-policy directory scanner previously opened one `MULTISCAN <file>` command **sequentially per file** and threw away any partial work after an unreadable file. The revised implementation uses two paths:

1. **Fast directory path:** When the effective daemon configuration has no `ExcludePath` rules, preflight the complete directory without following symlinks. Check canonical allowed-root membership, regular-file types, size limits and local readability. A safe, nonempty tree is sent to the existing bounded ClamAV client in **one native `MULTISCAN <directory>` command**. The preflight is streaming and does not construct a list of all files. A daemon error causes a fallback to the bounded per-file scanner; this can take longer, but reports individual failures instead of discarding detections.
2. **Filtered/recovery path:** If exclusions exist, preflight finds an unsafe/symlinked member, or the directory command fails, traverse safely and send only eligible regular files to ClamAV through a **shared, fixed four-thread executor**. The scan has at most **16 outstanding futures per directory job**, regardless of directory size. This keeps thread count and pending-result memory bounded. Excluded directories are pruned once; each file tests exclusions against its own path, not every ancestor. The initial canonical allowed roots are cached for the scan; each file's current path is still resolved to reject symlink escapes. Changes to daemon policy or allowed roots abort rather than silently widen authorization.

Directory fast-path preflight deliberately disables bulk `MULTISCAN` when a symlink or special file is present. This preserves the previous `walkFileTree` no-follow behavior and does **not** introduce an unreviewed symlink traversal. The allowlisted scan directories must remain administrator-controlled. Changes to directories during a scan are a deployment-level race inherent in daemon path commands; untrusted-writable scan roots should be avoided.

#### Explicit partial-result verdict policy

| Results observed | Persisted verdict | Job detail |
| --- | --- | --- |
| All eligible files scanned successfully, no detection | `OK` | Normal clean result |
| Virus detected, no file scan failures | `VIRUS_FOUND` | Detected signatures |
| Virus detected plus one or more unreadable/error files | `VIRUS_FOUND` | Detected signatures **and** bounded partial-scan warning in `errorMessage` |
| One or more failed files, no virus detected | `ERROR` | Bounded partial-scan report with relative filenames and successful-file count; **never falsely `OK`** |
| All files excluded / empty directory | Error (unchanged) | `No eligible regular files remain...` |

Traversal and ClamAV failures are recorded individually and scanning continues when safe. Error details are deliberately restricted to relative file names and sanitized reason categories; there is a maximum of 100 saved per-file details, with the additional failure count shown if needed. An unexpected **policy change** or interruption still terminates the job, as required to preserve access controls and correct cancellation. Existing virus/quarantine behavior for PATH/WATCH jobs is retained. Infected uploaded-file cleanup is unaffected.

#### Changed files

- `PathPolicy.java`: reusable per-scan cached canonical allowed-root scope, retaining per-file canonical resolution and the earlier API.
- `DaemonScanPolicy.java`: safe one-command directory path, bounded concurrent filtered path, exclusion pruning, failure aggregation, and partial result report.
- `ScanExecutionService.java`: records partial warnings in job details and prevents partial-clean results from becoming `OK` while keeping detected malware and quarantine behavior.
- `DaemonScanPolicyTest.java`: updated oversized-directory-member expectation to a partial error report.
- `Issue29DirectoryScanTest.java`: new 10,000-file one-command test; exclusions, symlink safety, concurrent worker processing, ClamAV errors, partial results, and fully unreadable trees.
- `Issue29PartialJobVerdictTest.java`: new job-verdict regression tests for partial clean/infected scans.

There are **no SQL migrations**, no Compose/environment-variable changes and no changes to the issue #25 audit, #26 admin validation, #27 cookies, or #28 job-pagination implementations.

#### Validation and acceptance tests

Run in a development/staging deployment (JDK 17+ supported by this project's Maven source level):

```bash
mvn -B -Dtest=DaemonScanPolicyTest,Issue29DirectoryScanTest,Issue29PartialJobVerdictTest test
mvn -B verify
```

For a real 10,000-file benchmark, mount a test directory at the same path in the application and `clamd` containers, configure a trusted allowed root and an eligible default endpoint, turn on clamd-config discovery without exclusions, and compare the scan duration to direct `clamd` `MULTISCAN`. Enable SQL/daemon debug logging if necessary. Also introduce an unreadable file and confirm the job detail shows its relative filename while other files are processed. Test a configured `ExcludePath` subtree, a symlink pointing outside the allowed root, and a test virus plus unreadable file.

**Checks performed while building this archive:** Compiled the actual `PathPolicy.java`, `DaemonScanPolicy.java` and `ScanExecutionService.java` with Java 17 language level against minimal service stubs, then ran a standalone actual-code behavior test with 10,000 files and checks for concurrency, exclusions, symlinks and mixed-virus/errors; these passed. Source security scripts and ZIP checks also passed. The Maven test suite, real ClamAV integration, and a true 10,000-file daemon throughput benchmark **were not executed in this environment**. The included 10,000-file JUnit test verifies one daemon command, not a live throughput number.


**Cumulative audit:** The configuration observer now retains the same effective policy object for unchanged file contents and the scan guard uses value-based comparison. This prevents scheduled issue #33 refreshes from aborting normal directory scans; changed policy and allowed roots still fail closed. See [audit remediation](#doc-docs-cumulative-audit-remediation-13-35).
<!-- END: docs/ISSUE_29_DIRECTORY_SCAN_PERFORMANCE.md -->

<a id="doc-docs-issue-30-upload-performance"></a>
<!-- BEGIN: docs/ISSUE_30_UPLOAD_PERFORMANCE.md -->
### Issue #30 — Multipart upload performance and early 413 admission

#### Scope and behavior

Earlier beta2 already hashed file contents **during** the destination copy (one read and one write for the application copy), so the original issue's separate *third hash read* no longer applied to non-servlet uploads. The new optimization targets the remaining duplicate disk write from Tomcat's temporary spool into private upload storage.

**Servlet multipart fast path:** when Spring exposes the standard servlet-backed multipart implementation, `ScanJobService` calls the **`File` overload** of `MultipartFile.transferTo`. Tomcat can rename its on-disk part into the destination when source and destination share a filesystem. The application then reads the final file once to calculate SHA-256. This is typically one spool write plus one hash read, rather than spool write + copied write + read. A servlet container may still copy instead of renaming; this is an optimization, not a fixed I/O guarantee on all filesystems. `MultipartFile.transferTo(Path)` is deliberately **not** used because its default implementation copies.

**Other MultipartFile implementations:** retain the previously verified single-pass digest-during-copy behavior, with a private destination created before writing. Both code paths call `DaemonScanPolicy.requireUpload` before materialization and again using measured bytes, keep the `0700` directory and `0600` file mode, avoid database transactions around I/O, and preserve batch rollback plus upload retention. The new `Batch.reserve` allocates a collision-resistant name while tracking the file for cleanup without creating it before a possible atomic rename.

**Early 413:** a Spring Security filter runs **before CSRF form-parameter lookup and before DispatcherServlet multipart parsing**. This ordering is necessary because retrieving `_csrf` from a multipart form can trigger Tomcat spooling. The endpoint-specific size check is limited to already-authenticated session operators or administrators; unauthenticated requests and machine-token/Basic requests still get the global 413 preflight, and all requests retain full per-file enforcement. It rejects requests whose declared `Content-Length` is larger than the configured `spring.servlet.multipart.max-request-size`. The first-party browser upload form additionally places `uploadPreflightEndpointId` and selected `uploadFileCount` in the query string at form submit, letting the filter calculate a conservative multipart envelope limit from `DaemonScanPolicy.uploadMaxBytes` for the selected endpoint. A 64 KiB allowance per file and one extra 64 KiB avoids most false rejections due to form fields and boundaries. The per-file policy is always enforced again after parsing. Old API clients without these hints remain supported but can only receive the earlier global early check; they still receive per-file rejection after multipart parsing. For programmatic uploads, add `?uploadPreflightEndpointId=7&uploadFileCount=1` when that information is known *before* sending the request body. These fields are optimization hints, not trusted limits or authorization tokens. The endpoint id in the multipart form remains validated by the controller. Malformed or missing hints are ignored, not treated as authorization.

**Limitations:** HTTP requests without `Content-Length` (chunked uploads) cannot use this header-only early check and remain subject to Tomcat's multipart request limits and the application's per-file validation. The body length includes multipart overhead, so an exact file-size estimate from it is not possible. Reverse proxies may have independent body-size limits. No guarantee is claimed that multi-file uploads with deceptive metadata are stopped before parsing; file-size enforcement remains on the server. The declared `Content-Length` is used only for preflight rejection; per-file limits never depend on it.

#### Docker deployment

The Docker image supplies `CLAMAV_CONTAINER_MULTIPART_DEFAULT=/app/data/tmp/multipart` as a fallback. Its owner-only entrypoint creates that path with mode `0700` as UID 10001; Configuration Center can override the corresponding Spring property after a restart without a Docker-environment lock. See [the Configuration Center instructions](#doc-docs-issue-30-multipart-configuration-center). The existing `./data:/app/data` bind-mount preserves the temporary and final upload files on the same filesystem without making the rest of `data/` available to clamd. This does not weaken `0600` uploads or introduce an exposed ClamAV port. The temp spool remains private, outside the ClamAV container's `data/uploads` read-only mount.

Example application service:

```yaml
services:
  clamav-web-client:
    build: .
    user: "10001:10001"
    environment:
      # Optional deployment override; omit this line to manage the spool via Configuration Center.
      SPRING_SERVLET_MULTIPART_LOCATION: "/app/data/tmp/multipart"
    volumes:
      - ./data:/app/data
      - ./conf:/app/conf
```

Ensure the host `./data` bind mount is writable by numeric UID 10001 (for example, the owner on the host is 10001). The image's startup script needs write permission and fails rather than relaxing a world-writable directory. For plain `java -jar` execution without Docker, no multipart location is forced; you can set `SPRING_SERVLET_MULTIPART_LOCATION` to an absolute path on the same volume as `app.storage.uploadDir` and create it with owner-only permissions.

To confirm whether the move is happening, benchmark representative 1–2 GiB uploads on your actual storage using `iostat`, mount information, and a matching servlet container. File moves can be optimized only on compatible volumes; performance results must be validated for that deployment.

#### Verification

1. Compile and run `UploadRequestLimitsTest`, `UploadAdmissionFilterTest`, and `UploadBatchPersistenceTest`.
2. Run `mvn -B verify` and run the container with `docker compose up -d --build`.
3. Send an oversized **authenticated** single-file upload with query hints and `Content-Length`; verify HTTP 413 without filesystem spool creation or job insertion.
4. Test the same upload with no hints and chunked transfer to confirm the existing multipart and per-file limits still protect the request.
5. Upload ordinary and EICAR samples, inspect successful SHA-256, job submission, and deletion of clean/infected uploads after scanning.
6. Confirm the source and spool directories are owner-only, no unintended symlinks or public clamd 3310 port, and all prior issues #13–#29 still pass.

**Validation caveat:** The source archive is prepared for testing, but full Maven/HTTP/Tomcat tests and disk-I/O benchmarks were not run in this offline environment.


**Cumulative audit:** `POST /rest-monitor/upload` now receives early global `Content-Length` rejection with JSON HTTP 413. The file ceiling defaults to `2047MB` and request ceiling to `2048MB`, reserving 1MiB for multipart framing; Configuration Center rejects newly saved combinations leaving less than 64KiB. Chunked uploads remain subject to Tomcat/post-parse limits. See [audit remediation](#doc-docs-cumulative-audit-remediation-13-35).
<!-- END: docs/ISSUE_30_UPLOAD_PERFORMANCE.md -->

<a id="doc-docs-issue-30-multipart-configuration-center"></a>
<!-- BEGIN: docs/ISSUE_30_MULTIPART_CONFIGURATION_CENTER.md -->
### Multipart temporary directory in Configuration Center (v2.1.0beta2)

**Location:** Administration → Configuration Center → Scanning → Scan policy & upload storage → Advanced → **Multipart temporary directory**.

| Field | Value |
|---|---|
| Spring property | `spring.servlet.multipart.location` |
| Docker Compose override | `SPRING_SERVLET_MULTIPART_LOCATION` |
| Docker image fallback | `/app/data/tmp/multipart` |
| Standalone JAR fallback | Servlet container / operating system temp directory |
| Apply | **Restart required** |

#### Docker setup

The Docker image now sets `CLAMAV_CONTAINER_MULTIPART_DEFAULT=/app/data/tmp/multipart`, **not** `SPRING_SERVLET_MULTIPART_LOCATION`. The startup script still creates the private default spool (`0700`), and the packaged Spring property uses that fallback when no GUI or deployment override is present. This means the field is no longer locked merely because the user started the official Docker image.

**To configure in the GUI:** Do not set `SPRING_SERVLET_MULTIPART_LOCATION` in Docker Compose. The default image spool is already `/app/data/tmp/multipart`. To select a different directory, create it in advance in the **Web UI** container and ensure it is an absolute, existing, writable, non-symlink directory with private `0700` access and ownership suitable for UID 10001. It must not overlap the upload or quarantine directories. Save in Configuration Center, then recreate/restart the application container. Changing this setting does not create a Docker volume or mount.

Example for administrators who prefer immutable deployment configuration instead of GUI management:

```yaml
services:
  clamav-web-client:
    build: .
    image: clamav-web-client:2.1.0beta2-local
    environment:
      SPRING_SERVLET_MULTIPART_LOCATION: "/app/data/tmp/multipart"
    volumes:
      - ./data:/app/data
      - ./conf:/app/conf
```

The image shown here must be built **from this updated source ZIP**, since an older published tag does not contain this new GUI control.

With the explicit Compose variable above, the Configuration Center field is **locked** and displays **Controlled by deployment configuration**. Remove that entry and recreate the container to manage it in the GUI.

**Blank saved path:** Explicitly saving a blank path uses the servlet container's platform temp directory, potentially disabling the same-volume rename optimization. Clearing a saved field is not the same as leaving a new install unconfigured (where the Docker fallback applies).

#### Security and compatibility

- Existing uploaded files and ClamAV directory-scanning permissions remain unchanged (`0700`/`0600`), and the clamd container still receives only its explicitly configured upload-only mount.
- This is a Tomcat **startup-bound** property, not a live setting. The UI displays pending restart.
- Only the Web UI container needs the multipart spool; never mount this directory into the ClamAV daemon.
- Keep the spool and uploads on the same filesystem to make a servlet-backed `transferTo(File)` move possible. Containers may still copy in some environments.
- This source update does not modify the runtime version string or any issue #25–#30 security logic.
- Before release, verify a real Docker restart and a clean/EICAR upload using a saved GUI path; the test suite is not a substitute for that runtime check.
<!-- END: docs/ISSUE_30_MULTIPART_CONFIGURATION_CENTER.md -->

[Back to contents](#contents)

<a id="topic-security-and-sign-in"></a>

## Security and sign-in

- [Security policy](#doc-security)
- [Security and deployment](#doc-docs-security-and-deployment)
- [Forwarded-header trust and proxy TLS — issues #11 and #13](#doc-docs-reverse-proxy-tls)
- [HTTP Basic password lockout — issue #14](#doc-docs-basic-auth-lockout)
- [Bounded login and scan throttling (issue #23)](#doc-docs-bounded-limiters)
- [Account changes and browser session revocation (issue #22)](#doc-docs-session-revocation)
- [Issue #27 — Secure session and locale cookies](#doc-docs-issue-27-cookie-security)
- [LDAP configuration compatibility — v2.1.1](#doc-docs-ldap-configuration-compatibility)
- [OIDC configuration compatibility (v2.1.1)](#doc-docs-oidc-configuration-compatibility)
- [LDAP/OIDC stored-secret protection — issue #16](#doc-docs-provider-secret-binding)
- [Issue #44 — Persistent LDAP identity namespace and strict StartTLS certificate verification](#doc-docs-issue44-ldap-stable-directory-id)
- [Phase 3 — LDAP / Active Directory and OIDC authentication](#doc-docs-phase3-enterprise-identity)
- [LDAP TLS trust and configuration diagnostics](#doc-docs-phase31-ldap-tls-and-save-diagnostics)
- [Token path roots, job visibility and canonical paths](#doc-docs-token-path-scopes)
- [Scan path validation privacy (issue #24)](#doc-docs-scan-path-privacy)
- [Issue #39 — Viewer privacy and authenticated webhooks](#doc-docs-issue39-viewer-webhook-security)
- [Issue #41 — Lossless CSV spreadsheet protection](#doc-docs-issue41-csv-export-integrity)
- [Issue #42 — tracked runtime configuration and webhook URL migration](#doc-docs-issue42-runtime-configuration-security)

<a id="doc-security"></a>
<!-- BEGIN: SECURITY.md -->
### Security policy

#### Supported releases

| Release line | Security support |
| --- | --- |
| `2.1.1` | Current stable release on the maintained `2.1.x` line |
| `2.0.x` | Legacy release with no guaranteed backports. Upgrade to 2.1.x. |
| `1.x` | No active security maintenance |

The current stable release is **ClamAV Web UI v2.1.1**. Review the [upgrade notes](#doc-docs-release-notes-v2-1-1) and check the available
artifacts and checksums under
[GitHub Releases](https://github.com/Kosztyk/clamv-webui/releases). Historical
beta and release-candidate documents remain in the repository as validation
records. They do not change the active release version.

A source archive or a draft release is **not** a security-patched production
image by itself. Verify the published tag, release assets, image digest,
signatures and checksums before deployment.

#### Report vulnerabilities **privately**

**Do not disclose exploits, credentials, tokens, real IPs, full internal URLs,
customer data or working proof-of-concept attacks in public issues or PRs.**

Use the repository's [private vulnerability reporting form](https://github.com/Kosztyk/clamv-webui/security/advisories/new)
when the feature is enabled. GitHub privately delivers the report to repository
maintainers, with an advisory collaboration channel. Include a concise impact
summary, affected release, reproduction steps with redacted or fabricated
inputs, and any proposed patch; do not upload real secrets. Request a CVE
through the advisory process only when appropriate.

**Administrator setup required:** Under **GitHub → repository Settings → Code
security → Private vulnerability reporting**, enable the feature and verify
that the private advisory submission form opens for an unaffiliated reporter.
This policy does not activate this GitHub setting; acceptance is incomplete
until a repository administrator verifies it. If private reporting is not yet
available, contact the maintainer through an already-established private
channel; do not move disclosure to a public GitHub issue.

#### Coordinated disclosure process

1. Maintainers acknowledge receipt privately as soon as practical; urgent
   critical reports receive priority. Do not promise a fixed SLA without a
   funded security response team.
2. Reproduce and scope the finding without transferring live customer data.
   Apply mitigation and rotate exposed credentials immediately if necessary.
3. Patch on a restricted branch/private advisory when appropriate, run the
   complete CI `gate`, contract tests and tag release validation, and publish
   signed, checksummed artifacts only after approval.
4. Coordinate publication with the reporter, issue a GitHub Security Advisory
   when appropriate, and describe upgrades/mitigations in release notes.
5. Treat leaked internal IPs as information exposure and audit repository
   history, published images and previously downloaded archives; changing
   working-tree files cannot retroactively erase already-public revisions.

#### Security of build artifacts and local deployment

Verify GitHub Actions provenance, image digests/Cosign signatures, and signed
CLI checksum manifests as described in [release procedure](#doc-release),
[Issue #51 — GHCR multi-architecture, scanned and signed release images](#doc-docs-issue51-signed-ghcr-release) and
[Issue #54 — Go CLI security, reproducibility and signed checksums](#doc-docs-issue54-cli-quality-signed-release). Local Docker Compose examples
contain documentation-only TEST-NET addresses, not deployable LAN defaults.
Keep real server addresses, database URLs with passwords, and TLS keys in
protected runtime config and deployment secrets; never commit them.
<!-- END: SECURITY.md -->

<a id="doc-docs-security-and-deployment"></a>
<!-- BEGIN: docs/SECURITY_AND_DEPLOYMENT.md -->
### Security and deployment

#### Credentials / secrets

- A new database causes the server to create `admin` with a **cryptographically random password** saved **once** to `data/bootstrap-admin-password` (`0600` permissions on POSIX volumes). Read it with `docker compose exec -T clamav-web-client cat /app/data/bootstrap-admin-password` (the host user may not have permission to read its `0600` owner-only file). Do **not** publish this file or upload it with support requests.
- Instead you may set `CLAMAV_BOOTSTRAP_ADMIN_PASSWORD` (12–128 characters) **before the first boot**. Supply this from an uncommitted `.env` or an environment secret manager; the Compose file passes it through when set. Note that `docker compose config` may print interpolated secrets, so do not publish its full output. The env var does not overwrite existing users.
- After first login, update the administrator password at **Admin > Users**, then securely delete the bootstrap password file. The file is not regenerated if an account already exists.
- This change does **not** silently reset existing accounts. Older deployments that still use `admin/admin` log an urgent warning and must rotate the credential manually.
- The application prohibits deleting its last enabled admin account; create a second admin before removing the first.
- Do not keep webhook URLs with embedded bearer tokens in public source control; they are persisted encrypted by Configuration Center; legacy plaintext URLs are migrated and scrubbed on startup. Restrict that file/directory and back up separately from the image.
- `/api/v1/**` supports scoped Bearer tokens over HTTPS; browser sessions and legacy Basic-auth routes retain their own role/CSRF rules. Local, LDAP/AD and OIDC sign-in are supported. See the [API and authentication guide](#doc-docs-complete-user-guide).

#### Transport security / reverse proxies

For Bearer/CLI/MCP HTTPS recognition behind a trusted TLS-terminating proxy,
see [issue #11 configuration and regression coverage](#doc-docs-reverse-proxy-tls).

- This application does **not** terminate HTTPS itself in the supplied Compose example. Bind port 8080 to `127.0.0.1` and front it with a trusted NGINX, Traefik, or Caddy reverse proxy that serves HTTPS and handles certificates/HSTS.
- Password lockout covers HTTP Basic and local form login using one account-wide counter, independent of client IP (issue #14). Five failed passwords within 15 minutes cause a 15-minute lockout; Basic returns `429` with `Retry-After`. Successful authentication before lockout resets failures. LDAP uses a separate account-wide budget. Counters are in process memory; see [lockout scope and tests](#doc-docs-basic-auth-lockout).
- Basic authentication and the web login session must never transit unencrypted public connections. Configure `Secure`, `HttpOnly`, and `SameSite` cookies through the TLS-terminating proxy and Spring configuration appropriate to deployment; avoid mixed HTTP/HTTPS links.
- Forwarded headers are ignored by default (`server.forward-headers-strategy=none`, issue #13). For TLS termination use `native` with an explicit `server.tomcat.remoteip.internal-proxies` allowlist of actual proxy peers; the packaged internal/trusted defaults `(?!)` trust nobody. Restrict backend access to those proxies, which must strip and replace incoming forwarded headers. Migrate any old explicit `framework` settings; see [proxy configuration](#doc-docs-reverse-proxy-tls).
- `/actuator/**` should be restricted to a management network or disabled if not needed. Spring Actuator metrics/health exposure does not imply a public, authenticated metrics endpoint.
- The H2 web console is **disabled** by default. The H2 database file is inside the mounted data directory.

#### Webhook egress policy

Direct notifications use bounded background delivery, explicit connection/read/DNS/total
timeouts and address validation at connection-time resolution. Private destinations
are denied unless `CLAMAV_WEBHOOK_ALLOW_PRIVATE_ADDRESSES=true` is set by the
server operator; listed metadata/platform and link-local addresses remain denied.
Redirects, automatic retries and receiver-body buffering are disabled. URL
credentials and response/exception content are not logged. See
[Webhook resilience](#doc-docs-webhook-resilience) for exact policy, settings and limits.

#### Volumes / file access

The container runs as UID/GID `10001:10001`. Prepare writable host `conf` and
`data` folders before first start or upgrading an existing root-owned install;
see [non-root deployment](#doc-docs-non-root-container) for the commands, Docker
Desktop/named-volume options, scan/socket permissions and Kubernetes settings.

| Path | Web UI | ClamAV daemon | Use |
|---|---|---|---|
| `./data:/app/data` | Read/write | Not mounted | Private job DB, quarantine and bootstrap secret. |
| `./data/uploads:/app/data/uploads` | Read/write through the data mount | Read-only, same absolute path | Only uploaded scan inputs; directory must exist and files must be readable by ClamD. |
| `clamav-signatures:/var/lib/clamav` | Not mounted | Read/write | Independent scanner signature database. |
| `./conf:/app/conf` | Read/write | Not mounted | Persisted web UI settings, including webhook URL. |
| `/scandir` (optional) | Read for path/watcher policy | Read at **same absolute path** | Native path scans and watched directories. |

- Do **not** mount Docker socket, host root filesystem, or broad host secrets into either container.
- All bundled-scanner defaults keep port 3310 inside the Compose network. Never expose it to untrusted networks: ClamD has no authentication. Use the explicit loopback-only override if host diagnostics are needed. See [scanner isolation](#doc-docs-clamd-isolation).
- Back up H2 while the application is stopped or use a database-consistent backup method. Never share the file-backed H2 volume between replicas.
- Filesystem symlinks and scan roots are resolved by `Path.toRealPath()` and checked against canonical, existing allowed directories when a job is queued; the scanner also rechecks the target at execution. An operator with write access to target directories can still race a filesystem pathname between validation and ClamD access; use read-only, trusted mounts for path scans.

#### Scanning mode: native MULTISCAN vs INSTREAM

**Native upload path scanning** (`CLAMAV_UPLOAD_PATH_SCAN_ENABLED=true`) sends `nMULTISCAN /app/data/uploads/<file>\n` to clamd. ClamD must see **the exact same filesystem path** as the web client. This produces file paths in clamdtop, while allowing the daemon to work directly on files. The Web UI keeps its data mount; ClamD receives only `./data/uploads` at `/app/data/uploads:ro`. If mount paths or daemon permissions differ, the scan fails unless fallback is explicitly enabled.

**INSTREAM** (`CLAMAV_UPLOAD_PATH_SCAN_ENABLED=false`) sends file *bytes* to the daemon and works when the scanner is remote or cannot see the web container volume. ClamdTop then typically displays `INSTREAM` rather than the original filename; this is expected protocol behavior.

For a remote daemon where shared storage cannot be mounted, set:

```yaml
CLAMAV_UPLOAD_PATH_SCAN_ENABLED: "false"
CLAMAV_UPLOAD_PATH_SCAN_FALLBACK_TO_INSTREAM: "true"
```

To retain filenames in clamdtop, use **true / false** with identical mount paths. `CLAMAV_UPLOAD_PATH_SCAN_FALLBACK_TO_INSTREAM=true` explicitly enables a fallback when native scanning fails but means the filenames may disappear from ClamdTop.

For PATH/WATCH scans the user-supplied target must also be readable by **both** the web container (for root-policy validation) and the ClamD container (for native path execution). Configure `app.allowedScanRoots` and consistent readonly volumes (e.g. `- /srv/media:/scandir:ro` in both services).

#### Verification

```bash
mvn -B -ntp verify
docker compose config --quiet
docker compose build
docker compose up -d
scripts/smoke-eicar.sh
docker compose down
```

The integration smoke script uploads the harmless EICAR test signature and requires `VIRUS_FOUND`, a persisted signature and a visible audit entry. It needs a clean database (or provide `CLAMAV_SMOKE_PASSWORD` for an existing administrator).

See [CI workflow](.github/workflows/ci.yml) for automatic execution on pushes and pull requests.

##### Embedded H2 clean shutdown (#36)

File-backed H2 uses `DB_CLOSE_DELAY=0` with H2's default close-on-exit behavior; this avoids the historical no-close pairing. The packaged Docker Compose provides a 60-second stop grace period. If overriding `SPRING_DATASOURCE_URL`, use `jdbc:h2:file:./data/clamav-web-client;MODE=PostgreSQL;DB_CLOSE_DELAY=0`; never use `DB_CLOSE_ON_EXIT=FALSE` for an embedded H2 file. Keep a single instance, ensure the mounted `/app/data` directory is writable by UID 10001, and back it up while the application is stopped. Prefer PostgreSQL for sustained production workloads.
<!-- END: docs/SECURITY_AND_DEPLOYMENT.md -->

<a id="doc-docs-reverse-proxy-tls"></a>
<!-- BEGIN: docs/REVERSE_PROXY_TLS.md -->
### Forwarded-header trust and proxy TLS — issues #11 and #13

Direct access ignores forwarded headers by default:

```properties
server.forward-headers-strategy=${SERVER_FORWARD_HEADERS_STRATEGY:none}
server.tomcat.remoteip.internal-proxies=${SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES:(?!)}
server.tomcat.remoteip.trusted-proxies=${SERVER_TOMCAT_REMOTEIP_TRUSTED_PROXIES:(?!)}
```

A direct HTTP client cannot change `getRemoteAddr()` or `isSecure()` with
`X-Forwarded-For`, `X-Forwarded-Proto` or RFC `Forwarded`. This protects login
lockout, scan rate limiting, audit IP addresses and HTTPS requirements. Direct
GUI setup remains available with its existing explicit HTTP confirmation.
Bearer tokens and legacy Basic authentication continue to require HTTPS.

With Spring Boot 4.2, keep using `SERVER_FORWARD_HEADERS_STRATEGY` for this
application. Leave `SERVER_REQUEST_HEADER_FORWARDED_STRATEGY` unset. The
application already defines the former property and Spring Boot rejects
configuring both strategies together.

#### Enable a TLS-terminating proxy explicitly

Use Tomcat's native `RemoteIpValve` and allowlist only the actual proxy socket
addresses. If the application sees its proxy as `192.0.2.10`, for example:

```yaml
environment:
  SERVER_FORWARD_HEADERS_STRATEGY: native
  SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES: "192.0.2.10/32"
  SERVER_TOMCAT_REMOTEIP_TRUSTED_PROXIES: "(?!)"
  SERVER_SERVLET_SESSION_COOKIE_SECURE: "true"
```

Replace the example with the actual socket peer seen by the backend. Docker
NAT, a host proxy or Kubernetes networking can change that address. Prefer fixed
proxy IPs and exact IPv4 `/32` or IPv6 `/128` entries. The bundled Tomcat accepts
comma-separated CIDRs or a single regular expression. The default `(?!)`
expression matches nobody, so native mode alone trusts neither loopback nor
private networks. Never leave the allowlist blank, use `.*`, or allow an entire
client LAN.

Configuration Center exposes these settings under Network → Reverse proxy &
session security. When editing an allowlist, enter comma-separated CIDRs or
`(?!)` to trust no peers. Existing saved regular expressions stay in effect
until the allowlist is edited. Changes require an application restart. Explicit
deployment settings retain precedence and also accept Tomcat regular expressions.

The opt-in override requires an explicit proxy address:

```bash
export CLAMAV_TRUSTED_PROXY_CIDRS='192.0.2.10/32'
docker compose -f docker-compose.yml \
  -f examples/compose/reverse-proxy.override.yaml up -d --force-recreate clamav-web-client
```

Keep the backend reachable only through the proxy, using a firewall, private
container network or Kubernetes NetworkPolicy. A loopback host port binding can
suit a proxy on the Docker host, but verify the peer address the container sees;
it may differ from `127.0.0.1`.

#### Proxy header handling

The first trusted edge must discard client-supplied forwarding information and
write its own values. Do not append arbitrary incoming `X-Forwarded-For` at a
single edge. Native mode uses `X-Forwarded-Proto` and `X-Forwarded-For`; RFC
`Forwarded` alone is not interpreted. Headers from unlisted socket peers are
ignored even with native mode enabled.

For a simple Nginx HTTPS virtual host, use this in its proxy location:

```nginx
proxy_pass http://127.0.0.1:8080;
proxy_http_version 1.1;
proxy_set_header Host $host;
proxy_set_header Forwarded "";
proxy_set_header X-Forwarded-For $remote_addr;
proxy_set_header X-Forwarded-Proto $scheme;
proxy_set_header X-Forwarded-Host $host;
proxy_set_header X-Forwarded-Port $server_port;
proxy_set_header X-Forwarded-By "";
proxy_set_header X-Forwarded-Prefix "";
proxy_set_header X-Forwarded-Ssl "";
```

Adjust the upstream and allowlist the actual Nginx peer. Retain WebSocket
Upgrade/Connection handling for `/ws/clamdtop`, upload limits and certificate
configuration. This assumes Nginx is the TLS edge. For multiple proxies, restrict
every trusted hop and preserve only information generated by those hops. Apply
the same rule to Traefik, HAProxy and Kubernetes Ingress.

#### Upgrade an existing deployment

Older versions selected `framework` automatically. Explicit old settings still
win over the new default, including saved Configuration Center values. Check
Compose and its overrides, `.env`, external Spring configuration, command-line
arguments and Network settings:

- Direct access: select `none`.
- TLS proxy: replace `framework` with `native` and configure the proxy allowlist.
- Restart/recreate the Web UI after applying startup settings.

The optional `build-and-start.sh --trusted-proxy` helper now requires
`CLAMAV_TRUSTED_PROXY_CIDRS` and writes native mode with that allowlist. An older
managed framework override requires an explicit migration choice. A normal
Docker build needs no helper:

```bash
docker build --pull -t clamav-web-client:2.1.1-local .
```

Legacy `framework` remains an explicit compatibility option for the main Spring
server. It trusts headers from every sender and requires an isolated backend;
migrate to native mode. The independent first-run/recovery listener only treats
a forwarded HTTPS header as secure in native mode from an allowlisted peer.
Otherwise explicit HTTP confirmation remains required. Recovery rate limiting
continues to use the socket peer.

The distributable root Compose uses environment placeholders for the uploaded
installation's PostgreSQL credentials and optional endpoints. Keep your
existing deployment's database URL, credentials, mounts and truststore settings;
apply the forwarding changes without replacing your deployment values. Use
`docker-compose.minimal.yaml` for a fresh Configuration Center installation.

#### Kubernetes

Allowlist only actual Ingress peers and use a NetworkPolicy that only permits
those peers to reach the backend. Avoid broad pod/client network trust. The
image still runs as UID/GID 10001. Provision writable `/app/conf` and `/app/data`
volumes with the correct ownership; see [non-root deployment](#doc-docs-non-root-container).

#### Verification

Real embedded-server tests cover default direct access, spoofed IP and HTTPS
headers, unlisted peers, native mode without an allowlist, and an allowlisted
proxy. Existing token validity, scope and revocation checks remain covered.
Recovery tests cover peer trust, malformed allowlists, IPv4/IPv6 and mixed
schemes. Run:

```bash
mvn -Dtest='ApiToken*IntegrationTest,RecoveryProxyHeadersTest' test
```

This direct request must return `403 tls_required` with the default settings:

```bash
curl -i -H 'Authorization: Bearer invalid-diagnostic-token' \
  -H 'X-Forwarded-For: 1.2.3.4' -H 'X-Forwarded-Proto: https' \
  http://127.0.0.1:8080/api/v1/health/live
```

After configuring the actual proxy, use its public HTTPS URL and a valid token
with `health:read` to get `200`:

```bash
curl -H "Authorization: Bearer $CLAMAV_API_TOKEN" \
  https://clamav.example.com/api/v1/health/live
```

Use `--cacert` for an internal CA; see [local HTTPS checks](#doc-docs-update-and-verify).
A `403 tls_required` behind a proxy means native mode, the socket-peer allowlist
or the original HTTPS header needs correction. Invalid tokens over recognized
HTTPS return `401 invalid_token`; insufficient scopes remain `403`.

References: [Spring Boot proxy configuration](https://docs.spring.io/spring-boot/4.0/how-to/webserver.html),
[Tomcat Remote IP Valve](https://tomcat.apache.org/tomcat-11.0-doc/config/valve.html#Remote_IP_Valve).
<!-- END: docs/REVERSE_PROXY_TLS.md -->

<a id="doc-docs-basic-auth-lockout"></a>
<!-- BEGIN: docs/BASIC_AUTH_LOCKOUT.md -->
### HTTP Basic password lockout — issue #14

HTTP Basic retains its existing authentication routes and HTTPS requirement. It now participates in password lockout before credentials are checked, including requests to the legacy `/api/**` routes and protected GUI routes.

#### Policy

| Behavior | Result |
|---|---|
| Failed passwords | Five failures within 15 minutes lock the account |
| Locked account | HTTP Basic returns `429`, JSON error `login_locked`, `Cache-Control: no-store` and `Retry-After` |
| Correct password during lockout | Also rejected; authentication is not attempted |
| Lockout duration | 15 minutes from the failure that reaches the threshold |
| Additional blocked requests | Do not extend the lockout |
| Successful authentication before lockout | Clears the account's failed-attempt counter across all IPs |
| Basic versus local form | Share the local account's budget, preventing route alternation |
| Different client IPs | Share the same account budget, preventing address rotation |
| LDAP | Separate account-wide budget in the LDAP realm |
| Other users | Independent counters |
| Bearer tokens and OIDC | Bearer tokens do not use this password counter; OIDC protection remains with the identity provider |

Form login keeps its existing `/login?locked` redirect. HTTP Basic is rejected over plaintext HTTP before password authentication; adding a client-supplied HTTPS header does not change the safe direct-access defaults from issue #13. Proxy deployments still require explicit native forwarding and a narrow proxy allowlist.

#### Implementation

`BasicLoginLockoutFilter` uses Spring's Basic credential converter to obtain the username and checks the local counter before `BasicAuthenticationFilter`. It marks Basic authentication details and records actual Spring authentication success/failure events. HTTP response codes are not used to guess whether authentication succeeded; an authenticated request denied by authorization still counts as a successful password check. The marker prevents existing form and LDAP failure handlers from being counted twice. The filter is registered only inside Spring Security.

`LoginAttemptService` keys the budget by realm and normalized username, excluding the remote address. Counts and expiry updates are atomic per account. The five-attempt and 15-minute values remain built in. Issue #23 adds a strict configurable capacity, hashed account keys and indexed/scheduled expiry; new keys are temporarily throttled at capacity, while live lockouts remain intact. This needs no database migration. See [bounded limiter behavior and settings](#doc-docs-bounded-limiters).

Counters are in process memory and reset on application restart. They are not shared across replicas. This does not replace the application's existing single-active-instance deployment constraint or an external provider's own abuse controls. Existing authenticated browser sessions are not revoked when an account reaches password lockout.

#### Validation

`BasicAuthenticationLockoutIntegrationTest` sends real HTTP requests through embedded Tomcat and the complete Basic authentication chain, using an explicitly allowlisted loopback proxy to exercise HTTPS termination. It covers:

- Failure counting and correct-password rejection after five failed attempts.
- Different forwarded client IPs and protected routes sharing the lockout.
- Successful Basic and local form login resetting the shared failure counter.
- Alternating Basic/form failures reaching one combined threshold, and locked form login being refused.
- Plain HTTP and malformed Basic credentials; other users, LDAP counters and Bearer tokens remaining independent.

`LoginAttemptServiceTest` uses a controllable clock to verify failure-window expiry, a full lockout interval from the threshold, successful reset across IPs and blocked requests not extending the interval.

```bash
mvn -Dtest='BasicAuthenticationLockoutIntegrationTest,LoginAttemptServiceTest,ApiToken*IntegrationTest' test
```

The cumulative archive retains the issue #13 regressions and deployment documentation. See `docs/security/basic-auth-lockout-validation.json` for the completed build/test results and limits.
<!-- END: docs/BASIC_AUTH_LOCKOUT.md -->

<a id="doc-docs-bounded-limiters"></a>
<!-- BEGIN: docs/BOUNDED_LIMITERS.md -->
### Bounded login and scan throttling (issue #23)

Login failure records and scan rate-limit buckets now have a strict capacity
and TTL expiry. Raw Authorization headers are never stored or hashed into a
bucket key. Account-wide login protection from issue #14 is retained.

#### Login failures

Local form and HTTP Basic share five failed passwords per normalized local
account within 15 minutes, independent of client IP. LDAP has a separate realm
in the same bounded store. The fifth failure starts a full 15-minute lockout;
requests during lockout do not extend it. A successful authentication before
lockout removes the record. Existing authenticated sessions remain usable.

The stored key contains the realm and a fixed-length SHA-256 digest of the
trimmed, lower-case username. Missing and literal `null` usernames remain
separate keys. Names longer than 1024 characters and unsupported realms are
rejected without allocating state. Local account names remain subject to their
existing smaller database limit.

Expired partial-failure and locked records are removed, even without a successful
login. The existing fixed lockout is preserved: this change introduces no sleeps
on servlet threads and does not replace the established five-attempt policy
with progressive delays. Basic returns `429 login_locked` and `Retry-After`;
form login redirects to `/login?locked`.

#### Scan submission identity

The scan filter runs **after authentication and before authorization**. It
covers browser `/scan/upload` and `/scan/path`, legacy `/api/scan/upload` and
`/api/scan/path`, and POST routes under `/api/v1/scans/`.

| Request identity | Shared budget |
|---|---|
| Scoped Bearer token | Immutable token ID, across header spelling and client IPs |
| Local browser session or Basic credentials | Immutable local account ID, across both mechanisms, routes and IPs |
| LDAP/OIDC session | Source-qualified canonical principal name |
| Anonymous request reaching the filter | Socket/trusted-proxy client IP only; arbitrary unrecognized headers do not create new buckets |

Different authenticated identities behind one NAT have independent budgets.
The default is **30 attempts per subject per 60-second window**, beginning at
that subject's first attempt. Crossing a wall-clock minute does not reset it.
Rejected requests do not extend the deadline or keep incrementing an unbounded
counter. A rejection returns `429 rate_limited`, `Retry-After` and
`Cache-Control: no-store`. Reads and non-scan actions do not allocate scan state.
Authenticated requests rejected later by role, scope or input validation still
consume a scan attempt.

Invalid Basic/Bearer credentials, TLS violations and missing CSRF tokens can be
rejected by earlier security filters. They do not acquire an authenticated scan
identity or allocate scan buckets. Invalid Bearer headers remain unauthorized;
rotating them never permits a scan. Anonymous requests that reach the rate filter
share the IP budget regardless of the raw header. Direct clients cannot change
their peer address using forwarded headers under the safe issue #13 defaults.

#### Capacity and expiry

| Setting | Default | Configuration Center |
|---|---|---|
| `clamav.security.login.max-entries` / `CLAMAV_SECURITY_LOGIN_MAX_ENTRIES` | `10000` | Identity & API → Local recovery administrator → Advanced |
| `api.v1.scan-rate-limit-max-entries` / `API_V1_SCAN_RATE_LIMIT_MAX_ENTRIES` | `10000` | Identity & API → API tokens, CLI & MCP → Advanced |
| `api.v1.scan-rate-limit-per-minute` / `API_V1_SCAN_RATE_LIMIT_PER_MINUTE` | `30` | Existing API rate control |

The maximum-entry settings accept **1–100000** and require restart. They bound
both live records and their expiry index; login capacity includes both realms.
The scan count accepts **1–10000**. Invalid startup capacities/counts fail startup.
No database migration or additional cache dependency is required. Optional
Compose overrides belong on the existing web service:

```yaml
environment:
  CLAMAV_SECURITY_LOGIN_MAX_ENTRIES: "10000"
  API_V1_SCAN_RATE_LIMIT_MAX_ENTRIES: "10000"
  API_V1_SCAN_RATE_LIMIT_PER_MINUTE: "30"
```

A live record is **never evicted to admit another key**. At capacity, a new login
account or scan subject is temporarily rejected until expiry or a successful
tracked login frees space. Tracked subjects keep their counters and deadlines.
This avoids defeating protection by flooding an LRU cache with random names.
It also means a flood can temporarily deny a legitimate *untracked* account;
choose sufficient capacity and retain edge abuse controls. The application logs
a capacity warning at most once per minute per store, without usernames or
credentials. The response keeps the normal lockout/rate-limit shape; this is a
fail-closed overload condition.

An ordered expiry index avoids a full-map scan. A one-second scheduled task
removes at most 1024 expired entries from each store per run. On a full store,
a request can reclaim at most 16 expired entries, plus its own expired key.
Expiry/index changes cost logarithmic time in the bounded index; a shared-deadline
bucket uses a linked set so removing its first key does not scan sparse hash
storage. Atomic updates enforce the bound and counters under concurrency.
Inactive cleanup does not depend on incoming requests or successful logins.

State remains **per application instance**, resets on restart, and is not a
distributed throttle. This does not add supported multi-replica operation. Use
external ingress controls for larger distributed attacks and continue to keep
ClamD private. Rebuild/recreate the application to apply the fix.

#### Verification

```sh
mvn verify
python3 tools/verify-bounded-limiters.py --output /tmp/bounded-limiters.json
```

Tests exercise one million distinct account names, one million rotating headers,
one million distinct scan peers, and one million store keys with small capacities.
They check both storage bounds, retention of existing budgets, concurrency,
expiry, bounded cleanup work, Basic/session sharing, stable token identities,
separate users behind one IP, and actual Configuration Center consumer binding.
The packaged runner uses the real JAR, Spring Security and isolated H2, with
synthetic ClamD replies and explicit loopback trusted proxy headers. It verifies
both normal authentication and fail-closed cache saturation. See the
[current validation record](docs/security/bounded-limiters-validation.json).
<!-- END: docs/BOUNDED_LIMITERS.md -->

<a id="doc-docs-session-revocation"></a>
<!-- BEGIN: docs/SESSION_REVOCATION.md -->
### Account changes and browser session revocation (issue #22)

Deleting, disabling, changing the roles of or resetting the password of a local
account ends **all existing sessions for that account** after the account
transaction commits. The next protected API request receives `401` with
`error=session_expired`; browser navigation redirects to `/login?expired`.
The login page explains that the session ended or the account changed. A reset
also signs out the administrator performing it when resetting their own account.

A failed or rolled-back change leaves valid sessions intact. Changing only the
last-login timestamp, or saving identical access settings, does not revoke them.
A new login uses the current enabled flag, password and roles. The last enabled
local administrator cannot be deleted, disabled or demoted.

#### Administration

Open **Admin → Users**:

- **Change access → Role / Account → Save access** changes the account's roles
  or enabled flag and revokes its sessions when either changes.
- **New password → Reset password** changes the password and revokes sessions.
- **Delete** removes the account and revokes sessions.
- **Revoke sessions** requires a fresh authentication without modifying the
  account. Other accounts keep their sessions.

These actions require an administrator and a valid browser CSRF token. Successful
access updates and explicit revocations appear in the audit log, alongside the
existing deletion/password-reset records. Passwords and session IDs are not
included in those audit entries.

#### Current-state checks and lifetime

Every authenticated browser request checks the local account's immutable ID,
username, enabled flag, roles and credential state against the database. This
also catches direct database edits and account changes observed by a different
instance. A deleted account recreated with the same username cannot inherit an
old session. An unavailable database returns `503 authentication_unavailable`
without authorizing cached privileges or destroying an otherwise recoverable
session. This adds an account lookup for each authenticated browser request.

The session principal retains an immutable digest of the encoded password for
comparison after Spring erases its password field. It retains no cleartext
password. No account schema change is needed.

| Setting | Default | Meaning |
|---|---|---|
| `server.servlet.session.timeout` / `SERVER_SERVLET_SESSION_TIMEOUT` | `30m` | Idle timeout; activity refreshes it. |
| `clamav.security.session.max-age` / `CLAMAV_SECURITY_SESSION_MAX_AGE` | `1h` | Absolute time since successful login; activity does not refresh it. |

Both are editable under **Configuration Center → Network → Reverse proxy &
session security → Advanced** and require application recreation/restart. The
GUI accepts an idle duration from 1 minute to 24 hours. Absolute age must be from
1 second to 24 hours, with startup validation as well as GUI validation. Leave
these unset in Compose to use the defaults, or add to the existing web service:

```yaml
environment:
  SERVER_SERVLET_SESSION_TIMEOUT: "30m"
  CLAMAV_SECURITY_SESSION_MAX_AGE: "1h"
```

The absolute timer begins at successful local, LDAP or OIDC authentication,
including when login rotates an anonymous session ID. Cookie activity and
background page refreshes cannot extend it. No concurrent-login count limit is
introduced. A successful fresh authentication begins a new lifetime.

Spring's session registry tracks form and OIDC logins and the custom LDAP login
filter. Servlet destruction/ID-change events maintain the registry on logout,
expiry and session fixation protection. Active native ClamdTop WebSockets close
on explicit revocation/session destruction. Their input is checked before use;
a one-second scheduled check closes connections whose account or lifetime has
become invalid, including otherwise idle connections.

#### LDAP and OIDC

External group memberships are a **login-time snapshot**. Remote group removal
is not pushed to the application automatically. Remove the user's access at the
identity provider, then use **Admin → Users → External user sessions → Revoke
sessions** for the recorded issuer/subject. This expires that source-qualified
identity's sessions, including multiple browser logins, without confusing an
LDAP identity with an OIDC identity or local account of a similar name.

Without an explicit revocation, the absolute lifetime bounds how long the
existing role snapshot remains usable. Fresh authentication obtains current
LDAP memberships or current OIDC claims; the identity provider may reuse its
own SSO login, and must issue up-to-date claims. Saving/loading a new active
provider configuration invalidates existing external sessions on their next
request through the provider revision check. Configuration Center provider
changes take effect after the required restart, which also ends in-memory
sessions. Disabling an active provider rejects its sessions immediately on the
next request. Local emergency-admin sessions remain independent.

The registry and explicit session revocations are **per application instance**;
a distributed session cluster is not supported. In a multi-instance deployment,
repeat manual local/external revocation on each instance. Local database state
checks still reject changed accounts on every instance's next request. Remote
membership removal requires revocation on each instance or expiry/relogin.
Requests already executing when a change commits are not retroactively undone.

#### Compatibility and upgrade

Rebuild/recreate the application using this complete source. No Flyway migration
or special upgrade flags are added by #22. Keep existing database, configuration,
proxy and scanner settings. Restart ends existing in-memory sessions.

Basic and Bearer machine credentials keep their existing per-request checks;
Basic can still carry an anonymous CSRF cookie for CLI writes. Explicit Basic
headers always cause fresh password authentication rather than reuse cached
browser authentication. Scoped API tokens are independent credentials: revoke a
compromised token separately in **Admin → API Tokens**.

#### Verification

Run the complete suite and the packaged HTTP acceptance script:

```sh
mvn verify
python3 tools/verify-session-revocation.py --output /tmp/session-acceptance.json
```

Tests cover real form sessions, all account mutations, multiple sessions and
unaffected users, fresh roles/passwords, rollback, direct database changes,
absolute expiry, Basic/CSRF compatibility, external revision/disable/revocation,
LDAP session registration, WebSocket rejection and real servlet registry cleanup.
The packaged script uses the actual executable JAR and Tomcat HTTP with isolated
H2 data and independent cookie jars. External identity and WebSocket behavior is
covered by focused tests with synthetic principals/transports; no live remote
LDAP/OIDC server, native PTY or Docker run is implied by those tests. See the
[current validation record](docs/security/session-revocation-validation.json).
<!-- END: docs/SESSION_REVOCATION.md -->

<a id="doc-docs-issue-27-cookie-security"></a>
<!-- BEGIN: docs/ISSUE_27_COOKIE_SECURITY.md -->
### Issue #27 — Secure session and locale cookies

This change is based on the **v2.1.0beta2 full-source archive containing issues #25 and #26**. No code from those fixes is removed.

#### Default (HTTPS production)

The packaged application now explicitly defines:

```properties
server.servlet.session.timeout=${SERVER_SERVLET_SESSION_TIMEOUT:30m}
server.servlet.session.cookie.secure=${SERVER_SERVLET_SESSION_COOKIE_SECURE:true}
server.servlet.session.cookie.http-only=true
server.servlet.session.cookie.same-site=${SERVER_SERVLET_SESSION_COOKIE_SAME_SITE:lax}
```

Both `JSESSIONID` and the `clamav_lang` locale cookie use `Secure`, `HttpOnly`, and `SameSite=Lax`. The locale cookie derives its `Secure` and `SameSite` policy from the same resolved settings, *not* from the backend request's `isSecure()` state; this addresses TLS-terminating proxies. Spring Security sends `Referrer-Policy: no-referrer` on protected and public MVC responses.

These options are **startup-bound**. Restart/recreate the Web UI container after changing them. NGINX must overwrite client-supplied forwarding headers and the backend must trust only its actual proxy peer(s). The trusted-proxy issue #13 protection stays unchanged.

#### Docker Compose: HTTPS behind NGINX

```yaml
services:
  clamav-web-client:
    image: clamav-web-client:v2.1.0beta2-issue27-local # build this source locally
    environment:
      SERVER_FORWARD_HEADERS_STRATEGY: "native"
      SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES: "${TRUSTED_PROXY_CIDR:?set to actual proxy peer CIDR}"
      SERVER_SERVLET_SESSION_COOKIE_SECURE: "true"
      SERVER_SERVLET_SESSION_COOKIE_SAME_SITE: "lax"
      SERVER_SERVLET_SESSION_TIMEOUT: "30m"
```

This is an *environment snippet*, not a complete install: merge it into your existing Compose. The image reference is a **local build tag**, not an image published to Docker Hub. Build it from this source (`docker build -t clamav-web-client:v2.1.0beta2-issue27-local .`). Do not reuse another environment's proxy CIDR.

#### Plain HTTP development **only**

For an intentionally direct-HTTP deployment on a trusted network, use **Setup & recovery → Direct HTTP configuration** and enable **Allow sign-in and configuration over HTTP on this trusted network (saved)**. This persists `server.servlet.session.cookie.secure=false`; the equivalent deployment override is `SERVER_SERVLET_SESSION_COOKIE_SECURE=false`. Secure cookies are not transmitted over ordinary HTTP by browsers, so leaving the secure default on prevents session-based login from sticking. HTTP provides no transport encryption; HttpOnly and SameSite=Lax remain enabled.

#### Existing Configuration Center values

Previously saved `server.servlet.session.cookie.secure=false` values are **not overwritten** during upgrades. The direct-HTTP banner reflects the saved value, and Administration → Configuration Center → Network exposes **Require HTTPS for session cookies** without hiding it under Advanced settings. Re-enable HTTPS-only cookies when moving the deployment to HTTPS, then restart. A deployment override takes precedence over GUI configuration and can lock the field. SameSite stays Lax by default. `SameSite=None` must never be used without Secure enabled.

#### Security headers and CSP

Referrer-Policy `no-referrer` is enabled via Spring Security. A blocking `script-src 'self'` CSP is **not** enabled yet because current templates still contain inline `<script>` and event-handler attributes (`onclick`/`onchange`); enforcing that policy before removing them would break functionality. Existing CSP settings on recovery/setup pages remain unchanged.

#### Verification

Run the new automated tests (`CookieLocaleSecurityTest`, `CookieSessionHttpIntegrationTest`) together with the full Maven suite. Check actual HTTP response headers (using HTTPS at your proxy):

```bash
curl -sk -D - https://YOUR_CLAMAV_UI/login -o /dev/null | grep -iE 'set-cookie|referrer-policy'
curl -sk -D - 'https://YOUR_CLAMAV_UI/setLocale?lang=ro&returnTo=/login' -o /dev/null | grep -iE 'set-cookie|referrer-policy'
```

Expected session/locale attributes: `Secure; HttpOnly; SameSite=Lax`. The session cookie is issued when a session is created; the login form normally obtains a CSRF token and creates one. Proxy/Tomcat startup options and the optional HTTP-development override must be verified in the actual deployment.
<!-- END: docs/ISSUE_27_COOKIE_SECURITY.md -->

<a id="doc-docs-ldap-configuration-compatibility"></a>
<!-- BEGIN: docs/LDAP_CONFIGURATION_COMPATIBILITY.md -->
### LDAP configuration compatibility — v2.1.1

> **Current v2.1.1 configuration:** global application fields are edited only in Configuration Center. Former Settings/Authentication bookmarks redirect there; old provider, metrics and observer write routes are retired. Use Test connection, Review changes and Apply; restart provider changes when indicated. Diagnostic/client pages remain read-only. Earlier form behavior described below is historical. See [the consolidation audit](#doc-docs-configuration-consolidation) and [current setup](#doc-docs-configuration-center).

This update implements the configuration contract and group-search filter from
[issue #3](https://github.com/Kosztyk/clamv-webui/issues/3). The filter uses the existing settings format and needs no database migration.

#### Supported variables and properties

| Environment variable | Equivalent property |
|---|---|
| `SECURITY_LDAP_ENABLED` | `security.ldap.enabled` |
| `SECURITY_LDAP_URL` | `security.ldap.url` |
| `SECURITY_LDAP_BASE_DN` | `security.ldap.base-dn` |
| `SECURITY_LDAP_USER_SEARCH_BASE` | `security.ldap.user-search-base` |
| `SECURITY_LDAP_USER_SEARCH_FILTER` | `security.ldap.user-search-filter` |
| `SECURITY_LDAP_GROUP_SEARCH_BASE` | `security.ldap.group-search-base` |
| `SECURITY_LDAP_GROUP_SEARCH_FILTER` | `security.ldap.group-search-filter` |
| `SECURITY_LDAP_BIND_DN` | `security.ldap.bind-dn` |
| `SECURITY_LDAP_BIND_PASSWORD` | `security.ldap.bind-password` |

LDAP remains disabled when `SECURITY_LDAP_ENABLED` is omitted and no existing
configuration enables it. Both environment variables and dotted properties are
supported. Do not add real passwords to source files or committed examples.

#### Precedence and existing installations

1. Explicit deployment values lock the corresponding fields in Configuration Center. `clamav.identity.ldap.*` and `CLAMAV_IDENTITY_LDAP_*` take precedence over equivalent `security.ldap.*` and `SECURITY_LDAP_*` aliases.
2. Configuration Center supplies settings for unlocked fields, ahead of the legacy authentication settings file.
3. Existing defaults apply when no value is configured.

Saved settings without `groupSearchFilter` retain their member-attribute lookup. Set the bind password from a single source. For a deployment-managed password file, use `CLAMAV_IDENTITY_LDAP_MANAGER_PASSWORD_FILE` and remove any competing inline bind password. Check the effective field sources and test the connection before applying the changes.

Existing group-to-role settings are unchanged: use the current admin UI or
`CLAMAV_IDENTITY_LDAP_GROUPS_VIEWER`, `_OPERATOR`, and `_ADMIN`. Unmapped users
receive no application role. Local login remains available independently.

#### Custom group filters

Set `SECURITY_LDAP_GROUP_SEARCH_FILTER`,
`clamav.identity.ldap.group-search-filter`, or the new **Group search filter**
field under Administration → Authentication → LDAP / AD.

| Placeholder | Value |
|---|---|
| `{0}` | Full DN of the authenticated user; during nested lookup, the current group DN |
| `{1}` | Authenticated login name |

Substituted values are LDAP-filter escaped in a single pass. Parentheses,
wildcards, backslashes and NUL in a DN/login name cannot inject filter operators.
Operators written by the administrator remain intact. Filters must contain
`{0}` or `{1}`; invalid structure, escapes, unsupported placeholders and excessive
nesting are rejected. Attribute and matching-rule support is validated by the
directory when a search is performed.

Examples:

```text
(member={0})
(&(objectClass=groupOfNames)(member={0}))
(&(objectClass=group)(member={0}))
(&(objectClass=posixGroup)(memberUid={1}))
```

Nested group traversal needs a DN-based `{0}` filter; disable **Resolve nested
groups** when using a username-only `{1}` filter. The configured group-search
base remains relative to the configured base DN. Group names continue to come
from the existing group-name attribute and existing role mappings.

Leave the filter blank to use the existing **Group member attribute** field.
For example, `uniqueMember` produces `(uniqueMember={0})`. This preserves current
deployments. Clearing the filter in the UI restores this behaviour. Older
callers that omit the new field retain an already configured custom filter.

The existing **Test LDAP connection** checks configuration and manager bind/TLS.
It does not prove a particular user's membership query succeeds. Verify an
actual directory login and mapped role after choosing a custom filter.

#### Example: configure through Docker environment

Merge these entries into the existing service rather than replacing its
database, volumes or proxy configuration:

```yaml
environment:
  SECURITY_LDAP_ENABLED: "true"
  SECURITY_LDAP_URL: "ldaps://ldap.example.com:636"
  SECURITY_LDAP_BASE_DN: "dc=example,dc=com"
  SECURITY_LDAP_USER_SEARCH_BASE: "ou=people"
  SECURITY_LDAP_USER_SEARCH_FILTER: "(uid={0})"
  SECURITY_LDAP_GROUP_SEARCH_BASE: "ou=groups"
  SECURITY_LDAP_GROUP_SEARCH_FILTER: "(&(objectClass=groupOfNames)(member={0}))"
  SECURITY_LDAP_BIND_DN: "cn=service,ou=people,dc=example,dc=com"
  SECURITY_LDAP_BIND_PASSWORD: "${LDAP_BIND_PASSWORD}"
  CLAMAV_IDENTITY_LDAP_GROUPS_VIEWER: "ClamAV-Readers"
  CLAMAV_IDENTITY_LDAP_GROUPS_OPERATOR: "ClamAV-Operators"
  CLAMAV_IDENTITY_LDAP_GROUPS_ADMIN: "ClamAV-Administrators"
```

Supply `LDAP_BIND_PASSWORD` privately. If using the existing password-file option,
omit the inline password variable instead. Trust the directory CA in the JVM.
`ldap://` connections still require the existing StartTLS option; this change
does not enable plaintext credential transport.

#### Build and validation

```bash
mvn -B -ntp verify
```

The included tests cover real Spring environment/property binding, old-name
precedence, escaped compound filters, direct/nested group lookup, admin form
render/save, H2 persistence, legacy saved settings, bind-secret retention and
local login with LDAP enabled. Tests of directory queries use mocked LDAP
connections; they are not a live AD/OpenLDAP/FreeIPA/LLDAP certification.

For installation, extract the full source into a separate build directory and
build the image using the existing deployment process. Preserve the live
`docker-compose.yml`, `.env`, `conf/`, `data/`, truststore and database. Keep
existing Flyway baseline settings unchanged. No GitHub publication or live
deployment is performed by this source update.
<!-- END: docs/LDAP_CONFIGURATION_COMPATIBILITY.md -->

<a id="doc-docs-oidc-configuration-compatibility"></a>
<!-- BEGIN: docs/OIDC_CONFIGURATION_COMPATIBILITY.md -->
### OIDC configuration compatibility (v2.1.1)

> **Current v2.1.1 configuration:** global application fields are edited only in Configuration Center. Former Settings/Authentication bookmarks redirect there; old provider, metrics and observer write routes are retired. Use Test connection, Review changes and Apply; restart provider changes when indicated. Diagnostic/client pages remain read-only. Earlier form behavior described below is historical. See [the consolidation audit](#doc-docs-configuration-consolidation) and [current setup](#doc-docs-configuration-center).

Issue #4 now supports the requested standard Spring configuration in the existing
native OIDC authorization-code flow. The OAuth2 client dependency, login button,
claim-to-role mapping and local recovery login are retained. No migration is needed.

#### Upgrade checks for 2.1.1

Keep a local administrator session available. Run **Test connection** in Configuration Center and confirm that the discovery document's `issuer` exactly matches the configured HTTPS issuer, including any trailing slash. Then sign in with a mapped test account. The returned issuer must match exactly and the `sub` claim must contain a nonblank subject. A successful discovery check alone cannot verify the user's claims or group mapping.

#### Standard variables

| Environment variable | Spring property | Active setting |
|---|---|---|
| `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_ID` | `spring.security.oauth2.client.registration.oidc.client-id` | Client ID |
| `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_SECRET` | `spring.security.oauth2.client.registration.oidc.client-secret` | Client secret |
| `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_SCOPE` | `spring.security.oauth2.client.registration.oidc.scope` | Requested scopes |
| `SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI` | `spring.security.oauth2.client.provider.oidc.issuer-uri` | Trusted HTTPS issuer |

Supplying a nonempty standard issuer, client ID and client secret automatically
enables the SSO option. Scopes default to `openid,profile,email,groups` when omitted.
An incomplete standard registration stays disabled unless explicitly enabled.
Dotted properties and indexed scope lists in application configuration also work.
Issuer discovery is still delayed until the SSO action; an unavailable IdP does
not prevent startup or local authentication.

The internal registration and callback remain `clamav` for compatibility. Register
`https://YOUR_PUBLIC_HOST/login/oauth2/code/clamav` with your identity provider.
The `oidc` portion of the standard configuration keys selects the input properties;
it does not change the existing callback URL.

#### Configuration precedence

1. Deployment values take priority over saved settings. Explicit `clamav.identity.oidc.*` and `CLAMAV_IDENTITY_OIDC_*` values override the equivalent standard Spring property. Setting `CLAMAV_IDENTITY_OIDC_ENABLED=false` prevents automatic activation.
2. The four standard Spring properties supply otherwise missing startup values.
3. For unlocked fields, Configuration Center settings take priority over earlier authentication settings. Check the source of each field before saving and restart when indicated.

Legacy-only configuration keeps its existing explicit enable switch. Existing
client-secret files are retained and are not combined with a standard inline
secret. Leaving the secret field blank during an admin save retains its startup
source or previously encrypted replacement. Stored settings JSON and UI responses
do not contain the secret. Old saved JSON without scopes inherits startup scopes
until scopes are explicitly saved in the admin UI.

#### Example

```yaml
services:
  clamav-web-client:
    environment:
      SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_ID: "clamav-webui"
      SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_SECRET: "${OIDC_CLIENT_SECRET}"
      SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_SCOPE: "openid,profile,email,groups"
      SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI: "https://identity.example/realms/home"
      CLAMAV_IDENTITY_OIDC_GROUPS_CLAIM: "groups"
      CLAMAV_IDENTITY_OIDC_GROUPS_VIEWER: "clamav-viewers"
      CLAMAV_IDENTITY_OIDC_GROUPS_OPERATOR: "clamav-operators"
      CLAMAV_IDENTITY_OIDC_GROUPS_ADMIN: "clamav-admins"
```

Supply the secret through the deployment environment. For a mounted secret file,
keep the existing `CLAMAV_IDENTITY_OIDC_CLIENT_SECRET_FILE` mechanism and explicit
`CLAMAV_IDENTITY_OIDC_ENABLED=true` instead of the standard inline secret.

#### Scopes and roles

Scopes can be configured using the standard `..._SCOPE` variable,
`CLAMAV_IDENTITY_OIDC_SCOPES`, `clamav.identity.oidc.scopes`, or **Requested scopes**
in **Administration → Configuration center**. Comma-separated and space-separated
lists are accepted and duplicates are removed. The `openid` scope is required.
Invalid scope input cannot replace saved settings. Saving scopes refreshes the
client registration used for subsequent authorization requests.

Only request scopes your IdP supports. For a provider without a `groups` scope,
set `openid,profile,email` and arrange for the configured authorization claim to
be emitted by that provider. Requesting `groups` alone does not create group
memberships or grant an application role.

Set `CLAMAV_IDENTITY_OIDC_GROUPS_CLAIM` to the intended claim (`groups`, `roles`,
or a nested path such as `realm_access.roles`). Map its values to explicit viewer,
operator and admin groups. Unmapped users receive no application access. Local
username/password login remains alongside SSO. Provider logout remains optional.

See [OIDC configuration validation](#doc-docs-oidc-configuration-validation) for the
completed validation and the limits of provider testing.

Spring property reference:
https://docs.spring.io/spring-security/reference/servlet/oauth2/login/core.html
<!-- END: docs/OIDC_CONFIGURATION_COMPATIBILITY.md -->

<a id="doc-docs-provider-secret-binding"></a>
<!-- BEGIN: docs/PROVIDER_SECRET_BINDING.md -->
### LDAP/OIDC stored-secret protection — issue #16

Provider credentials remain write-only. Knowing an administrator password or holding an administrator session does not authorize redirecting a saved credential to a different destination without supplying that credential again.

#### Test and Save behavior

| Draft | Result |
|---|---|
| Unchanged destination and bind/client identity; blank credential | Reuse the current credential for Test or Save |
| Changed protected field; saved credential exists; blank credential | Reject with a message to re-enter the bind password or client secret; no connection test runs and no configuration is saved |
| Changed protected field; credential explicitly re-entered | Validate and test/save using the submitted credential; entering the same credential explicitly also works |
| No existing credential | Allow initial configuration, subject to ordinary provider validation |
| Disabled provider; protected field changed | Apply the same re-entry requirement, preventing later activation with a redirected saved credential |
| Disabled provider; credential explicitly cleared along with its GUI file source | Allow reconfiguration without reusing the old credential; enabling still requires valid settings |

Protected LDAP fields are URL, StartTLS, base DN, bind/manager DN and referral policy. Protected OIDC fields are issuer URL and client ID. Values are compared after existing field normalization. LDAP referrals are included because they affect forwarding of directory credentials.

The check runs in shared configuration review, before a connection test and again before apply. It covers the administration Configuration Center and the separate database-independent setup/recovery API. Stale reviewed configuration must be reloaded. The retired Authentication page redirects to Configuration Center and its old POST routes remain disabled; the legacy settings service also enforces the rule for compatibility callers.

To move a provider, enter its new destination and the known bind password/client secret together, run Test, then Review and Apply. Test never saves; provider changes still require restart. Other existing validation, TLS trust and administrator verification continue to apply. Rejection messages, masked reviews and audit records do not disclose the stored secret.

#### Mounted credentials and deployment overrides

A file-backed saved credential receives the same protection. Re-submitting or changing only its file path does not count as credential re-entry. For a GUI-managed credential, enter the known credential explicitly when changing the destination; this switches the saved source to inline encrypted storage under the existing source-selection rules.

If a deployment property or mounted deployment secret controls the credential, its inline editor stays locked. Change the destination and credential together through the deployment configuration, review the actual destination, and recreate the service. The GUI cannot override deployment-controlled credentials. Explicitly clearing a GUI credential also removes its GUI file source; an active provider cannot be saved without its required credential.

#### Encryption and upgrade

Central configuration already authenticates each encrypted value with its full property key as AES-GCM associated data, including the provider namespace. Newly written legacy SQL credentials now use `gcm2:` ciphertext with associated data `clamav-auth-provider:ldap` or `clamav-auth-provider:oidc`. Swapping a new ciphertext between provider rows fails authentication.

Existing `gcm1:` SQL credentials remain readable with the existing key. An unchanged successful legacy save upgrades that row to `gcm2:` without requiring secret rotation. Untouched old rows retain their old format; no eager database rewrite or schema migration is performed. Retain `conf/auth-settings.key` (or the configured legacy key), `conf/configuration-center.key`, configuration and database backups. A rollback to code that only understands `gcm1:` needs its matching pre-upgrade database/configuration backup.

#### Verification

`ConfigurationProviderSecretTest` covers all seven protected fields, unchanged settings, explicit re-entry, file-backed secrets, explicit clearing, fabricated review rejection and recovery tests with a local socket confirming no outbound connection. `ConfigurationProviderSecretUiTest` covers administration Test/Review/Apply, using a mocked connection tester for permitted drafts. `AuthenticationSettingsSecretBindingTest` covers legacy validation/save, provider ciphertext swaps and old-format upgrade.

Run the full Java checks with `mvn verify`. After building, run `python3 scripts/test-provider-secret-runtime.py --jar target/clamav-web-client-2.1.1.jar` for real HTTP setup, administration and restart checks with synthetic credentials and local connection sentinels. These checks do not claim live LDAP bind or OIDC authorization-code validation against an external provider. Exact delivery results are recorded in [the validation report](docs/security/provider-secret-binding-validation.json).
<!-- END: docs/PROVIDER_SECRET_BINDING.md -->

<a id="doc-docs-issue44-ldap-stable-directory-id"></a>
<!-- BEGIN: docs/ISSUE44_LDAP_STABLE_DIRECTORY_ID.md -->
### Issue #44 — Persistent LDAP identity namespace and strict StartTLS certificate verification

The old LDAP login implementation computed the `ExternalIdentityMapper` issuer from `LDAP_URL + "/" + LDAP_BASE_DN`. This string is input to `ldap:` + first 48 SHA-256 hex chars of `(issuer + NUL + immutable LDAP subject DN)`. Editing an LDAP hostname, switching a failover server, or changing the configured search base caused new canonical principals, even when the LDAP user was unchanged.

#### Fix and safe upgrade

**The first application startup after this upgrade must use the old LDAP URL and base DN.** Flyway V8 (H2, PostgreSQL, MySQL, MariaDB) creates `ldap_directory_identity`, a single-row identity namespace in the same DB as `external_identities` and scan history. If LDAP is enabled and no ID has been pinned yet, the service stores the *historical issuer string exactly* (`old URL + "/" + old base DN`). Existing principal hashes, submitted-by values and external identity relationships remain valid. Subsequent starts, LDAP hostname failover and changes to base DN use the saved ID, not the current connection details. The pin is shared between application instances that use the same DB. If LDAP is disabled and no ID has ever been pinned, the service waits for LDAP to be enabled.

**Do not change both the connection URL/base and application version before the first upgrade startup**: the application cannot infer the previous issuer if it was never recorded. If you already changed the LDAP URL before upgrading, restore it for the first startup, then edit the URL after the ID has been stored. Make backups of the database and the existing configuration before upgrading. No automatic rewrite of `external_identities` or scan/audit history is performed. If the LDAP server changes the *actual returned user DN* (the immutable subject), an additional identity migration is necessary; changing the issuer alone cannot correct changes to the subject.

#### Configuration Center

**Administration → Configuration Center → Identity & API → LDAP → Advanced → Stable LDAP directory ID**

- Canonical property: `clamav.identity.ldap.directory-id`
- Docker env override: `CLAMAV_IDENTITY_LDAP_DIRECTORY_ID`
- Default: blank = automatically pin the legacy issuer, once, in the application database
- Custom ID: 1–128 characters, letters/digits followed by letters/digits/dot/underscore/hyphen/colon; set **before first enabling LDAP** on a new installation
- Applying changes to this setting requires a restart. Environment override locks the GUI field.
- Once an ID has been pinned, changing it through Configuration Center Review/Apply is rejected. On startup, a conflicting deployment-level value is also rejected. To change the identity namespace deliberately requires a separately planned identity migration, not simply editing this field.

For new installations only, this is a valid explicit ID:

```yaml
environment:
  CLAMAV_IDENTITY_LDAP_DIRECTORY_ID: "corporate-ldap"
```

For **existing deployments upgrading from previous versions**, leave that environment variable and the GUI field unset. The first startup automatically pins the exact historical issuer, preserving previously computed principal names. After that first startup you can change `CLAMAV_IDENTITY_LDAP_URL` or the LDAP Base DN without changing canonical principals as long as the LDAP subject DN remains stable.

The pinned ID is stored in the same database as the auth/audit data; **migrating to a different database must include the V8 table and row**. Do not discard it between container recreations or database migrations.

#### StartTLS hostname verification

The application continues to use `DefaultTlsDirContextAuthenticationStrategy` with its **default hostname verifier** (`null`, not a permissive custom verifier). The Spring LDAP default invokes the JNDI/JSSE hostname check during TLS negotiation. LDAPS uses JVM TLS hostname verification as before; trust validation and SAN/hostname checks must stay enabled. StartTLS never uses native JNDI LDAP pooling.

The regression suite includes an **actual local JNDI StartTLS exchange**: a temporary self-signed certificate is trusted by the test client but intentionally has a SAN that does *not* match the loopback LDAP URL. The JDK 21 client must throw `SSLPeerUnverifiedException` with a hostname-mismatch diagnostic; rejection for a different reason is not counted as a pass. The fixture uses JDK `keytool`, Java's built-in TLS engine, and a minimal local LDAP BER responder, without third-party LDAP servers or network access.

Tests:

```bash
python3 scripts/check-issue44-ldap-identity.py
mkdir -p target/issue44-jndi
javac -d target/issue44-jndi src/test/java/info/trizub/clamav/webclient/identity/StartTlsJndiMismatchProbe.java
java -cp target/issue44-jndi info.trizub.clamav.webclient.identity.StartTlsJndiMismatchProbe
mvn -B -ntp '-Dtest=Issue44LdapDirectoryIdentityTest,Issue44StartTlsHostnameVerificationTest,LdapSettingsCompatibilityTest,LdapConfigurationUiTest,ConfigurationConsumerWiringTest' test
mvn -B -ntp verify
```

**Note:** StartTLS checks run against the configured JVM trust material (including Configuration Center truststore and any mounted CA). Production LDAP must present a certificate whose SAN matches the exact LDAP hostname/IP used by the app. Do not disable hostname verification to workaround a certificate mismatch.
<!-- END: docs/ISSUE44_LDAP_STABLE_DIRECTORY_ID.md -->

<a id="doc-docs-phase3-enterprise-identity"></a>
<!-- BEGIN: docs/PHASE3_ENTERPRISE_IDENTITY.md -->
### Phase 3 — LDAP / Active Directory and OIDC authentication

LDAP configuration also supports the issue #3 `SECURITY_LDAP_*` names and a full
group-search filter. See [LDAP configuration compatibility](#doc-docs-ldap-configuration-compatibility)
for precedence, examples and preservation of existing settings.

Phase 3 extends the working Phase 2 Spring Boot 3.5 / Flyway / PostgreSQL application. **Both providers are disabled by default.** Existing local users and v1 Bearer tokens remain separate; no previous phase functionality is intentionally removed.

#### Security model and data upgrade

- Flyway V3 adds `external_identities` on H2, PostgreSQL, MariaDB and MySQL. It stores an opaque, deterministic `ldap:<SHA256>` or `oidc:<SHA256>` principal with the exact `(source, issuer, immutable subject)`, first seen and last seen timestamps. It **never** stores reusable passwords for external users or creates local `app_users` rows for them. Email/usernames are not identity keys and never link accounts automatically. No local-profile linking UI is enabled; linking would require a separate explicit, audited admin workflow.
- Local accounts continue authenticating only against `app_users`; `/login` is the local break-glass form. LDAP has a **distinct** `/login/ldap` POST form. OIDC uses a Spring Security authorization-code callback at `/login/oauth2/code/clamav` (or configured registration ID). This avoids ambiguous provider selection and allows local login to function when external providers fail.
- Roles are explicit allowlists. All external users get **zero authorities** unless a group matches a configured mapping. `ROLE_OPERATOR` implies `ROLE_VIEWER`; `ROLE_ADMIN` implies all three. IdP administrator names or email domains alone do not grant any role. On successful external admin sign-in, the audit log records `EXTERNAL_ADMIN_GRANTED`, with a source-qualified principal ID.
- Once authorized, an external profile's groups are mapped on every new sign-in. Existing browser sessions keep their role snapshot until logout/expiration; revoke sessions as part of IdP role revocation where immediate revocation is necessary.
- All browser-changing requests require CSRF, including legacy session-based `/api/**`. Explicit HTTP Basic on legacy API and Bearer token on v1 API bypass browser CSRF but **require HTTPS**. Browser sessions and API tokens are separate authentication mechanisms.
- Local form and HTTP Basic failures share one account-wide budget (issue #14). Five failures within 15 minutes lock the local account for 15 minutes from the fifth failure, across client IPs. LDAP has a separate account-wide budget. Successful authentication before lockout resets the account counter; blocked requests do not extend the window. This is **per-process only**, not a distributed lockout store. OIDC lockouts remain the identity provider's responsibility. See [Basic lockout](#doc-docs-basic-auth-lockout).
- Existing local `admin/admin` credentials are **rejected at startup** instead of silently running a weak emergency account. Rotate those on Phase 2 *before upgrading*. An existing database with no enabled local administrator likewise fails closed; it will not silently promote an unassigned user. New empty DBs generate a cryptographically random one-time local admin password (or require a provided password of at least 12 characters); rotate and securely delete `data/bootstrap-admin-password`.

##### Existing PostgreSQL database `appdb`

1. Stop the web client and take a consistent DB backup before upgrading: `pg_dump -Fc -h YOUR_DATABASE_HOST -U YOUR_DB_USER -d appdb -f appdb-phase2-before-phase3.dump`. Back up `./conf` and `./data` too. Store the DB dump outside the container and restrict access.
2. Confirm `flyway_schema_history` currently reports successful V1 and V2, and that at least one enabled secure local admin exists. **Do not** set `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true`; that flag is only for intentionally baselining old unmanaged databases.
3. Build the full source: `docker compose build --no-cache clamav-web-client`. Startup should apply V3 automatically. Verify `flyway_schema_history` includes V3, and that `external_identities` exists. Local sign-in and scan history should be unchanged.
4. Keep OIDC/LDAP disabled until local-login and post-restart scanning tests pass. Enable **one** provider first and verify role mapping before enabling the second.
5. Rollback: stop Phase 3, **restore the consistent Phase 2 PostgreSQL backup** plus matching files/config and Phase 2 image. Do not attempt an ad-hoc Flyway `clean`, downgrade, or table drop on production data.

##### LDAP/Active Directory (optional)

Use a DNS hostname with a certificate trusted by the Java runtime (public CA or import the enterprise CA into a mounted JVM truststore). **Self-signed-untrusted, LDAP without StartTLS, and disabling certificate/hostname verification are not supported.** A simple working LDAPS example:

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_IDENTITY_LDAP_ENABLED: "true"
      CLAMAV_IDENTITY_LDAP_URL: "ldaps://ldap.example.com:636"
      CLAMAV_IDENTITY_LDAP_BASE_DN: "dc=example,dc=com"
      CLAMAV_IDENTITY_LDAP_MANAGER_DN: "cn=clamav-bind,ou=service,dc=example,dc=com"
      CLAMAV_IDENTITY_LDAP_MANAGER_PASSWORD_FILE: "/run/secrets/ldap_bind_password"
      CLAMAV_IDENTITY_LDAP_USER_SEARCH_BASE: "ou=people"
      CLAMAV_IDENTITY_LDAP_USER_SEARCH_FILTER: "(uid={0})"
      CLAMAV_IDENTITY_LDAP_GROUP_SEARCH_BASE: "ou=groups"
      CLAMAV_IDENTITY_LDAP_GROUP_MEMBER_ATTRIBUTE: "member"
      CLAMAV_IDENTITY_LDAP_GROUP_NAME_ATTRIBUTE: "cn"
      CLAMAV_IDENTITY_LDAP_NESTED_GROUPS: "true"
      CLAMAV_IDENTITY_LDAP_MAX_NESTED_DEPTH: "3"
      CLAMAV_IDENTITY_LDAP_CONNECT_TIMEOUT_MILLIS: "5000"
      CLAMAV_IDENTITY_LDAP_READ_TIMEOUT_MILLIS: "5000"
      CLAMAV_IDENTITY_LDAP_REFERRALS: "ignore"
      CLAMAV_IDENTITY_LDAP_POOLED: "false"
      CLAMAV_IDENTITY_LDAP_GROUPS_VIEWER: "ClamAV-Readers"
      CLAMAV_IDENTITY_LDAP_GROUPS_OPERATOR: "ClamAV-Operators"
      CLAMAV_IDENTITY_LDAP_GROUPS_ADMIN: "ClamAV-Administrators"
    secrets: [ldap_bind_password]
secrets:
  ldap_bind_password:
    file: ./.secrets/ldap_bind_password
```

For **Active Directory**, use `CLAMAV_IDENTITY_LDAP_USER_SEARCH_FILTER: "(sAMAccountName={0})"`, `CLAMAV_IDENTITY_LDAP_GROUP_SEARCH_BASE` to match your directory, and ensure the bind account can read group membership. Nested group lookup walks `member` DN links to a configured depth (maximum 8, 256 groups), not `tokenGroups`. AD-specific trust/forest boundaries require deployment-specific testing. LDAPS connection pooling is optional; StartTLS **forces native pooling off**.

For StartTLS use `ldap://ldap.example.com:389`, `CLAMAV_IDENTITY_LDAP_START_TLS=true`. Never set StartTLS and `ldaps://` together. A secure manager password must be mounted from a secret file or environment (the file is preferred), not committed to the repository.

##### OIDC: Authentik / Keycloak (optional)

The four standard Spring OIDC variables are also supported, with configurable
scopes (default `openid,profile,email,groups`). A complete standard registration
enables SSO unless explicitly disabled; existing custom settings and admin-saved
settings retain precedence. See [OIDC configuration compatibility (v2.1.1)](#doc-docs-oidc-configuration-compatibility).

Create a **confidential** authorization-code client in your IdP. Set the allowed redirect URI to the public HTTPS origin + `/login/oauth2/code/clamav` and allowed post-logout URL to your login page. Configure claims/scope mappings to expose exact group names; do not assume `groups` exists by default. Use the IdP's exact issuer URL from its `/.well-known/openid-configuration` response (must be HTTPS). No insecure issuer, arbitrary issuer fallback, or automatic email linking.

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_IDENTITY_OIDC_ENABLED: "true"
      CLAMAV_IDENTITY_OIDC_ISSUER: "https://auth.example.com/application/o/clamav/"
      CLAMAV_IDENTITY_OIDC_CLIENT_ID: "YOUR_PUBLIC_CLIENT_ID"
      CLAMAV_IDENTITY_OIDC_CLIENT_SECRET_FILE: "/run/secrets/oidc_client_secret"
      CLAMAV_IDENTITY_OIDC_SCOPES: "openid,profile,email,groups"
      CLAMAV_IDENTITY_OIDC_REGISTRATION_ID: "clamav"
      CLAMAV_IDENTITY_OIDC_GROUPS_CLAIM: "groups"
      CLAMAV_IDENTITY_OIDC_GROUPS_VIEWER: "ClamAV Viewers"
      CLAMAV_IDENTITY_OIDC_GROUPS_OPERATOR: "ClamAV Operators"
      CLAMAV_IDENTITY_OIDC_GROUPS_ADMIN: "ClamAV Administrators"
      CLAMAV_IDENTITY_OIDC_BUTTON_LABEL: "Sign in with Authentik"
      CLAMAV_IDENTITY_OIDC_LOGOUT_MODE: "local"
      SERVER_FORWARD_HEADERS_STRATEGY: "native"
      SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES: "${CLAMAV_TRUSTED_PROXY_CIDRS:?Set the proxy peer addresses}"
      SERVER_SERVLET_SESSION_COOKIE_SECURE: "true"
    secrets: [oidc_client_secret]
secrets:
  oidc_client_secret:
    file: ./.secrets/oidc_client_secret
```

**Authentik**: set `CLAMAV_IDENTITY_OIDC_ISSUER` to the provider issuer (usually `https://auth.example.com/application/o/<slug>/`) and configure its group scope mapping. **Keycloak**: issuer typically `https://keycloak.example.com/realms/<realm>`; configure a groups mapper or set `CLAMAV_IDENTITY_OIDC_GROUPS_CLAIM: "realm_access.roles"` if using realm roles. Never use broad `admin` group names without explicit intended authorization.

OIDC discovery is delayed until first SSO login, so a temporarily offline IdP **cannot stop the service from booting**. Spring Security performs state, nonce, ID-token issuer/signature/audience validation, confidential authorization-code exchange and session handling. Application claim mapping then denies identities without configured groups.

`CLAMAV_IDENTITY_OIDC_LOGOUT_MODE=local` only invalidates the local session; `provider` uses Spring's OIDC RP-initiated logout when supported. Always log out and back in after changing IdP groups.

For NGINX reverse proxy, forward the original public host/protocol **only from a trusted proxy**; sanitize incoming `Forwarded`/`X-Forwarded-*` headers at the edge, and restrict backend access to that proxy. The application defaults to `none` (untrusted proxy headers ignored). For TLS termination at NGINX, explicitly set `SERVER_FORWARD_HEADERS_STRATEGY=native` **and** `SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES` to the actual proxy peer(s). `framework` is unsafe if untrusted clients can reach the backend. A publicly reachable backend that trusts spoofed headers can poison redirect URIs. Set a secure session cookie in HTTPS deployments.

##### Verification checklist

1. **Both providers disabled**: original local login and API Bearer tokens work; SSO/LDAP options are hidden; `/login/ldap` is not an active authenticator.
2. **LDAP only**: valid read/operator/admin group members receive only intended roles; LDAP user with no group cannot log in; invalid password fails; nested groups work; directory offline fails quickly without preventing local login.
3. **OIDC only**: Authentik and Keycloak authorization-code login, state/nonce handling and exact issuer enforcement; users without mapped claims fail; distinct issuers with identical `sub` do not collide; logout and re-login refresh roles.
4. **Both enabled**: identical username/email across local, LDAP and OIDC produces separate principals; local admin works when both IdPs are unreachable; HTTP Basic and Bearer tokens still need HTTPS and are not silently converted to sessions.
5. **Lockout/CSRF**: after five incorrect password attempts the corresponding provider account is temporarily blocked across client IPs; Basic and local form attempts share the local budget, while LDAP remains independent; browser POST without CSRF is rejected; logout invalidates session.
6. **Database**: Flyway V3 succeeds from empty schema and from Phase 2 V2; legacy users, roles, audit and scans remain; external subjects are written only to `external_identities` with **no password hash**.

Automated tests cover role mapping, claim parsing, identity separation, H2 V3 migration, password throttling, JPA external identity persistence, and startup/local login with a deliberately unreachable OIDC issuer. **Real Authentik/Keycloak and directory TLS integration have not been executed here**: run the above end-to-end matrix against your configured IdPs before declaring enterprise authentication production-ready. Per-instance lockouts and sessions are not a distributed HA solution; Phase 2 multi-replica limitations remain.
<!-- END: docs/PHASE3_ENTERPRISE_IDENTITY.md -->

<a id="doc-docs-phase31-ldap-tls-and-save-diagnostics"></a>
<!-- BEGIN: docs/PHASE31_LDAP_TLS_AND_SAVE_DIAGNOSTICS.md -->
### LDAP TLS trust and configuration diagnostics

This historical Phase 3.1 topic now follows the v2.1.1 Configuration Center workflow. LDAP configuration is edited only under **Configuration Center → Identity & API → LDAP / Active Directory**. Provider changes require restart. Keep a working local administrator for recovery.

#### Trust a private directory CA

Obtain the directory service's CA certificate from its administrator. Import it into a dedicated Java truststore; `keytool` prompts for the password rather than placing it in the command line:

```bash
mkdir -p certificates
keytool -importcert -alias directory-ca \
  -file ./certificates/directory-ca.crt \
  -keystore ./certificates/directory-truststore.p12 \
  -storetype PKCS12
```

Mount the prepared file in the Web UI service. These paths are examples; the file must exist and be readable by container UID 10001:

```yaml
volumes:
  - ./certificates/directory-truststore.p12:/app/trust/directory-truststore.p12:ro
```

In **Configuration Center → Network → Java truststore**, choose `/app/trust/directory-truststore.p12`, select `PKCS12`, and enter the truststore's password. Review, apply and restart the application. A deployment `JAVA_TOOL_OPTIONS` truststore override remains authoritative; remove that override before managing the same setting in the GUI.

Use the actual directory URL in LDAP settings. A documentation-only example is `ldaps://directory.example.test:636`. The server certificate must be valid for the chosen hostname or IP address, and Java must trust its issuing CA. The browser-facing HTTPS certificate and the directory certificate are separate trust relationships.

Select **Test connection** before enabling LDAP. Testing does not save the draft. Select **Review changes**, apply the reviewed settings, then restart. Keep certificate and hostname validation enabled.

#### Diagnose a failed operation

Check the HTTP status and sanitized application logs:

```bash
docker compose logs --tail=150 clamav-web-client
docker exec clamav-web-client sh -c 'ls -ld /app/conf /app/data /app/trust'
```

A 401 or 403 can indicate an expired session, authorization failure or missing CSRF token. Review errors are shown without exposing submitted credentials. Connection tests distinguish certificate, bind and network failures. Do not print a complete environment or `JAVA_TOOL_OPTIONS` into an issue: either can contain secrets.

Back up `conf/configuration-center.key`, the corresponding configuration file and the complete persistent conf/data volumes. Retain `conf/auth-settings.key` when upgrading older database-managed provider settings. Never delete a key to fix a permission problem; restore access or the matching backup.

See [current configuration and recovery](#doc-docs-configuration-center), [the complete guide](#doc-docs-complete-user-guide) and [the field audit](#doc-docs-configuration-field-audit).
<!-- END: docs/PHASE31_LDAP_TLS_AND_SAVE_DIAGNOSTICS.md -->

<a id="doc-docs-token-path-scopes"></a>
<!-- BEGIN: docs/TOKEN_PATH_SCOPES.md -->
### Token path roots, job visibility and canonical paths

Issue [#21](https://github.com/Kosztyk/clamv-webui/issues/21) is resolved by applying path restrictions to job history as well as submission. Endpoint restrictions and capabilities still apply independently.

#### Visibility rules

| Caller | PATH/WATCH jobs | Uploaded jobs | Audit events |
|---|---|---|---|
| Bearer token with nonempty roots | Recorded canonical target must be under one of its roots | Only uploads recorded as submitted by this token with `API_TOKEN` transport | Only events linked to visible jobs; missing-job and unlinked events hidden |
| Bearer token with empty roots | Endpoint-scoped history when `jobs:read` is granted | Endpoint-scoped history when `jobs:read` is granted | Endpoint-scoped events when `audit:read` is granted |
| Browser/session or Basic identity | Existing role and global policy | Existing role policy | Existing administrator policy |

All rows must also satisfy endpoint grants. Empty roots **deny path submission**, even if `scan:path` is selected; they do not turn a history credential into a tenant-isolated credential. Set roots when issuing a history credential that should be limited. `jobs:read` and `audit:read` remain separate capabilities. Granting neither is still the way to prevent history access entirely.

For a token rooted at `/scandir/a`, PATH/WATCH targets `/scandir/a` and `/scandir/a/file` are eligible; `/scandir/b/file` and `/scandir/a-other/file` are not. The owner of a PATH/WATCH job need not be this token; the path grant determines its visibility. Uploads have no server-path target, so a root-constrained token can read only its own uploaded jobs. Legacy uploads without verifiable token/transport metadata remain hidden from such tokens.

`GET /api/v1/jobs`, job details and `/progress` use the same policy. A known but forbidden job returns 403. List records and `totalItems`/`totalPages` exclude unauthorized jobs. `/api/v1/audit` and the MCP recent-audit resource cannot provide an alternate read of hidden job IDs/verdicts. Sanitized DTOs continue omitting raw targets, stored/quarantine paths, raw exception text and detection-map filenames.

#### Root issuance and symlinks

Roots must be existing absolute directories within the application's global allowed scan roots. Issuance resolves the supplied directory and configured global roots before comparing them, and stores the canonical directory name. A symlink alias therefore works even if its text is outside the physical root's lexical prefix. Both containment checks use filesystem path components rather than string-prefix matching.

Roots containing commas/control characters, resolved names incompatible with the existing CSV format, non-directories, missing paths or grants exceeding the 2,048-character storage limit are rejected before a secret is issued. The administrator token table and token metadata show the stored roots.

If `/scandir/alias` points to `/scandir/a` at issuance, the grant is stored as `/scandir/a`. Retargeting the original alias to `/scandir/b` does not move the grant. Roots must remain available as canonical directories; missing/inaccessible roots or a stored root now resolving through a symlink fail closed for path operations and PATH/WATCH history. Ownership-based upload visibility remains independent of directory availability.

Existing tokens with unresolved alias roots from an earlier version are **not silently expanded or rewritten**. Revoke and reissue them after reviewing the intended physical directory. Existing physical canonical roots continue working. No database migration or new configuration field is required.

#### Submission and queued work

The bearer access check returns its authorized canonical `Path`. Job creation receives that value and does not reopen the original submitted alias or replace it with a newly resolved target. Current global and daemon policy still applies, and the canonical target is recorded on the job.

Before dispatching PATH/WATCH work, the worker resolves the saved target for validation and rejects it if it now resolves to a different path. Redirecting it to another globally allowed directory therefore produces a visible scan error instead of scanning the replacement. Noncanonical legacy queued targets may need to be resubmitted. Historical job visibility uses the recorded canonical target, so deleting or quarantining a scanned file does not erase access to its history while the root remains available. Malformed/relative/non-normalized stored targets fail closed for root-scoped reads.

Canonical paths are pathname grants, not inode or content snapshots. Operator-controlled roots and remote ClamD filesystem mappings must remain trustworthy. A remote daemon's later path lookup is not an atomic filesystem snapshot; the authorization handoff and worker check do not claim otherwise.

#### SQL filtering, pagination and resource use

Queries first narrow candidates by endpoint, job type, escaped component-boundary path prefixes and upload ownership. `%`, `_` and the SQL escape character in directory names are treated literally. A final Java path/ownership check prevents case-insensitive database collations from widening filesystem grants.

Restricted pagination walks all candidate **metadata** in batches of 500 with a stable timestamp/ID cursor, counts only authorized records and loads full job/audit entities only for the selected page. This avoids short pages or inflated counts from SQL overmatches and avoids a file-count cap. Memory remains bounded by a metadata batch and requested page; exact counts require visiting the matching candidate history. Very large authorized histories can therefore cost more than a broad SQL count. Concurrent updates retain normal history-pagination consistency limits. Unrestricted/session history keeps the existing query path.

#### Verification and upgrade

```bash
mvn verify
python3 tools/verify-token-path-scopes.py --jar target/clamav-web-client-2.1.1.jar
```

`ApiV1PathScopeIntegrationTest` uses real H2/JPA with case-insensitive string columns; it verifies that SQL equality actually overmatches case before checking that API results/counts remain correct. It covers lists, details, progress, own/foreign uploads, endpoint intersections, audit filtering, escaped roots, 1,201 visible jobs across metadata batches, 501 audit events, symlink issuance/retargeting, alias changes immediately after authorization, deleted-file history, unavailable/legacy roots and invalid issuance inputs. Source-worker tests cover both PATH and WATCH redirection before any daemon command.

The packaged runner uses the real HTTP application and isolated H2/files with a **synthetic ClamD verdict fixture**, including real token issuance, path submissions, uploads, page totals, forbidden reads, linked audit and the administrator page. Its loopback transport simulates a trusted TLS-terminating proxy; it does not claim external TLS, real malware-engine or Docker validation. See [executed results and limits](docs/security/token-path-scopes-validation.json).

Rebuild/recreate the application with the existing deployment settings; keep its database, conf/data and encryption keys. No schema migration is added. Review and reissue legacy unresolved alias grants, and verify a restricted token can read its own allowed history while sibling-root and foreign-upload reads return 403. Earlier [private scanner migration](#doc-docs-upload-retention-private-permissions-and-native-scanner-migration) remains applicable to upgrades from before #18.

Primary reference: [Java Path canonicalization and component containment](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/file/Path.html).

#### Scan rejection privacy (issue #24)

Untrusted submissions undergo global lexical screening before target resolution
and a final canonical containment check. Configured global root aliases and
permitted in-root aliases continue to work; an arbitrary alias outside every
configured/canonical global root is rejected even if it points inward.
Administrator root selection still resolves a chosen alias and validates its
canonical global containment before issuing a pinned grant.

All restricted Bearer path failures now return the same generic **403 forbidden**,
including missing targets inside a grant, globally denied paths and paths outside
the token roots. This prevents error-status differences from revealing another
tenant's file existence. Session/Basic validation keeps its generic 400 response.
Canonical handoff and queued-target revalidation remain active. See
[full behavior and tests](#doc-docs-scan-path-privacy).
<!-- END: docs/TOKEN_PATH_SCOPES.md -->

<a id="doc-docs-scan-path-privacy"></a>
<!-- BEGIN: docs/SCAN_PATH_PRIVACY.md -->
### Scan path validation privacy (issue #24)

An OPERATOR's scan submission no longer distinguishes an existing path outside
allowed scan roots from a missing or inaccessible target. The shared validator
returns one message:

> Path is not allowed or does not exist

The error omits the rejected path and filesystem exception cause. Directory
traversal, sibling-prefix tricks, missing targets, dangling/looping links and
symlink escapes remain denied. Rejected submissions create no scan job.

#### Validation order

1. Normalize the submitted path lexically to an absolute path. This does not
   inspect the submitted target on disk.
2. Resolve the trusted, administrator-configured roots and retain both their
   configured spellings and canonical directory paths.
3. Check that the lexical target is below one of those root spellings. Reject an
   outside target immediately, without calling its `toRealPath()` or inspecting
   its filesystem metadata.
4. Resolve an eligible target, then re-check its canonical path against the
   canonical roots. Reject symlinks that escape them.

Only configured roots are inspected before the prefix check. Missing, unreadable
or non-directory roots do not expand access. Normalization handles `..`, and
path-component comparison prevents `/scandir-other` matching `/scandir`.

Configured root symlinks remain usable through their configured or canonical
spelling. In-root aliases resolving to another permitted path remain usable.
An **arbitrary alias outside every configured/canonical root is rejected even
when it points inward**. Use the configured root spelling or the real in-root
path for scan submission.

Administrator-only token root selection can still resolve a chosen directory
alias before checking its canonical containment in the global roots. Issued roots
remain canonical and pinned. This is separate from untrusted scan submission;
OPERATOR users cannot issue or change token grants. The canonical authorization
result is still passed directly to job creation, preserving the #21 protection
against re-resolving the original submitted alias. Queued PATH/WATCH work retains
its execution-time containment/redirect checks.

#### Public responses

| Entry point | Rejected target response |
|---|---|
| Browser `/scan/path` | Same generic `errorMsg`, without path/cause text |
| Legacy `/api/scan/path`, session or Basic | Existing generic `400 invalid_request` response |
| v1 session/Basic path submission | Existing generic `400 invalid_request` response |
| Restricted v1 Bearer path submission | Generic `403 forbidden` for missing, globally denied, symlink-denied and token-root-denied targets alike |

Bearer path failures now use one forbidden status, including missing targets
within a grant. This closes the secondary existence oracle between a token's
roots and other globally permitted paths. Clients should treat the rejection as
a failed authorization/validation and check their configured roots and mounts.
The v1 envelope retains its normal timestamp, which is not compared as error
content. Required-field/body validation, authentication, TLS, CSRF and rate-limit
responses retain their respective behavior.

Daemon exclusions and file-size checks apply after global path containment.
The existing exclusion check for the submitted spelling is retained after that
boundary, as well as the canonical exclusion check. Filesystem errors for
unsubmitted, inaccessible engine data or an execution-time change remain subject
to the existing job/error policy; the change does not promise filesystem snapshot
isolation or retroactively stop work already executing.

#### Deployment and verification

Rebuild/recreate the application. No configuration flag, schema migration or new
dependency is required. Keep the intended read-only scan mounts and explicit
`app.allowedScanRoots`. The error deliberately does not reveal whether a denied
path exists: administrators should diagnose mounts/permissions from the host and
configured roots, rather than probing private container paths through scans.

```sh
mvn verify
python3 tools/verify-path-privacy.py --output /tmp/path-privacy.json
```

Unit tests verify lexical rejection before any target resolution, uniform errors,
root aliases, symlink escapes, and pinned canonical results. Integration tests use
real operator form authentication and the actual path/job services for UI,
legacy session/Basic and v1 session/Bearer requests; job execution is mocked to
verify denial before queueing. The packaged runner uses the real executable JAR,
Tomcat and isolated H2/files, with a synthetic ClamD peer and explicitly trusted
loopback proxy headers for machine HTTPS checks. See [current results and limits](docs/security/path-privacy-validation.json).
<!-- END: docs/SCAN_PATH_PRIVACY.md -->

<a id="doc-docs-issue39-viewer-webhook-security"></a>
<!-- BEGIN: docs/ISSUE39_VIEWER_WEBHOOK_SECURITY.md -->
### Issue #39 — Viewer privacy and authenticated webhooks

#### Changes

- **VIEWER** users now receive the same allowlisted numeric ClamD STATS projection from `/api/clamdtop` as `/api/v1/metrics/clamd`: `ok`, `endpointId`, validated thread/queue/memory numbers, `pools` and `checkedAt`. No host, port, endpoint name, raw STATS, commands, queued filenames, arbitrary `unparsed` content, or exception text is serialized.
- `/main` displays counts for VIEWER rather than raw STATS/version/errors. `/api/endpoints`, `/api/health`, v1 endpoint metadata and v1 ClamD health use anonymous endpoint labels for VIEWER sessions, and the dashboard no longer shows other users' scan targets.
- Native `/ws/clamdtop` terminal is **OPERATOR/ADMIN-only**, including the handshake interceptor; `/clamdtop` remains available to VIEWER as a safe live summary. This is necessary because the real ncurses program itself shows queued filenames.
- Diagnostics for OPERATOR and ADMIN remain available over raw legacy `/api/clamdtop` and the native terminal. Connection failures report generic text to clients; full exceptions go only to server logs.
- Managed-scan webhooks no longer send scan targets, quarantine paths, raw errors, endpoint names, submitters, or original `foundViruses` path keys by default. `foundViruses` is a structured JSON object (or `null`), with path keys replaced by `item-1`, `item-2`, etc.; suspicious free-text/non-signature values are excluded. Discord uses the same safe rendering and disables mentions.
- Every webhook HTTP delivery uses `X-Signature: sha256=<lowercase-hex>` calculated with HMAC-SHA256 over **the exact UTF-8 bytes of the JSON HTTP body**. The transport rejects missing/invalid signatures. One configured webhook URL uses one secret; keys are write-only in Configuration Center.

#### Configuration Center

Open **Administration → Configuration Center → Notifications → Webhook notifications**. New settings:

| UI field | Configuration key | Docker variable | Default | Activation |
| --- | --- | --- | --- | --- |
| Webhook signing secret (write-only) | `app.webhook.signing-secret` | `CLAMAV_WEBHOOK_SIGNING_SECRET` | empty; required for enabled delivery | live |
| Include scan targets and server paths | `app.webhook.include-paths` | `CLAMAV_WEBHOOK_INCLUDE_PATHS` | `false` | live |
| Include raw scan error messages | `app.webhook.include-error-details` | `CLAMAV_WEBHOOK_INCLUDE_ERROR_DETAILS` | `false` | live |
| Include endpoint name and submitted username | `app.webhook.include-identity` | `CLAMAV_WEBHOOK_INCLUDE_IDENTITY` | `false` | live |

All fields can be configured in the GUI; deployment overrides are locked in Configuration Center and must be removed in Compose to restore UI control. Sensitive privacy overrides require administrative confirmation. To enable a webhook, configure a URL and a **unique secret of at least 32 UTF-8 bytes**. Use a password generator or `openssl rand -hex 32` (64 random printable characters). The GUI never returns the saved key and stores it encrypted in the existing Configuration Center encrypted settings store. Replacing a signing secret applies immediately to new notifications.

**Upgrade note:** previously enabled webhooks without a key **stop sending** until a signing secret is configured. This is intentionally fail-closed; no unsigned notifications leave the application. Existing saved destination URLs are kept, and background scan completion is never failed by a delivery rejection. Clearing either the URL or signing secret also disables delivery.

Example Compose deployment overrides (omit these if you want to edit settings in the GUI):

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_WEBHOOK_ENABLED: "true"
      CLAMAV_WEBHOOK_URL: "https://receiver.example.net/clamav"
      CLAMAV_WEBHOOK_SIGNING_SECRET: "${CLAMAV_WEBHOOK_SIGNING_SECRET:?define-a-long-random-secret}"
      CLAMAV_WEBHOOK_INCLUDE_PATHS: "false"
      CLAMAV_WEBHOOK_INCLUDE_ERROR_DETAILS: "false"
      CLAMAV_WEBHOOK_INCLUDE_IDENTITY: "false"
```

For sensitive secrets, Configuration Center or a properly secured deployment secret store is preferable to a literal Compose value, which may be visible in `docker inspect`. Keep webhook receivers on HTTPS with their existing URL/address restrictions.

#### Receiver verification

Read the **raw body bytes**, compute `HMAC_SHA256(secret, body_bytes)`, convert to lowercase hexadecimal, and compare to the value after `sha256=` in `X-Signature` with a constant-time comparison. Reject absent or malformed signatures. For example, Python receiver verification:

```python
import hmac, hashlib

def verified(raw_body: bytes, signature: str, secret: str) -> bool:
    if not signature.startswith("sha256="):
        return False
    digest = hmac.new(secret.encode("utf-8"), raw_body, hashlib.sha256).hexdigest()
    return hmac.compare_digest(signature, "sha256=" + digest)
```

**Replay caveat:** authenticating a request's body does not prevent replay. The receiver should deduplicate by `jobId` for normal JSON deliveries (or by a delivery identifier maintained on the receiver) and apply its own time/rate limits. Discord webhook URLs do not offer custom request HMAC validation; the application still supplies the signed header, but Discord authentication is the webhook URL token.

#### Validation

- `Issue39MetricsProjectionTest`: synthetic raw STATS paths, hostnames, injected fields and exception text are excluded from VIEWER responses.
- `Issue39ViewerHttpPrivacyIntegrationTest`: real MVC responses for `/api/clamdtop`, `/api/endpoints`, `/main`, `/clamdtop`, `/dashboard` and `/ws/clamdtop` with viewer/operator roles.
- `Issue39WebhookPrivacySignatureTest`: default/opt-in payloads, structured signatures, fail-closed key policy, live HTTP receiver verifying HMAC over the exact body.
- `Issue39WebhookConfigurationCenterTest`: encrypted signing-secret persistence, GUI editability, Compose override locking, and privacy opt-in defaults.
- Existing webhook dispatch, Configuration Center, ClamdTop timeout and role tests updated for new security policy.

Recommended runtime test commands:

```sh
mvn -B '-Dtest=Issue39*Test,NotificationServiceTest,NotificationDispatchTest,WebhookDeliveryClientTest,ConfigurationCenterUiTest,ConfigurationAllFieldsTest,ClamdProbeTimeoutIntegrationTest' test
mvn -B verify
```

Docker/runtime execution should be performed before closing #39. No database migration is needed.
<!-- END: docs/ISSUE39_VIEWER_WEBHOOK_SECURITY.md -->

<a id="doc-docs-issue41-csv-export-integrity"></a>
<!-- BEGIN: docs/ISSUE41_CSV_EXPORT_INTEGRITY.md -->
### Issue #41 — Lossless CSV spreadsheet protection

Issue: https://github.com/Kosztyk/clamv-webui/issues/41

#### Root cause

`RestMonitorController.csv` used `replaceAll("^[=+@\\t\\r\\n-]+", "'")` to mitigate spreadsheet formula injection. It **replaced** the entire unsafe prefix instead of **prefixing** the original value. Examples: `-5` was exported as `'5` and `==x` as `'x`. This changes identifiers and negative-number values.

#### Fix

Both `/rest-monitor/export?format=csv` and the detailed REST report CSV now use `CsvCellEncoder.encode`. The encoder:

1. Checks for a leading formula/command trigger: `=`, `+`, `-`, `@`, `|`, `%`, as well as leading TAB, CR or LF. It also checks for dangerous triggers after leading whitespace to prevent whitespace-prefixed formula interpretation.
2. Prepends **one** apostrophe to the *unmodified* original value if triggered. It never removes a character from the original input.
3. Applies CSV field quoting and doubles embedded `"` characters. This preserves commas, double quotes, newlines and UTF-8 text as legitimate cell data.

This protects against a wider range of spreadsheet-specific formula syntaxes while retaining the source string after the intentional leading apostrophe. The encoding does **not** rewrite all negative numbers as numeric Excel cells: `-5` becomes the text cell `'-5`, as required by the issue. For raw machine-to-machine data, continue to use `format=json`, which is unchanged.

| Original input | CSV field bytes (shown as text) | Decoded CSV field |
| --- | --- | --- |
| `-5` | `"'-5"` | `'-5` |
| `==x` | `"'==x"` | `'==x` |
| `+identifier` | `"'+identifier"` | `'+identifier` |
| `|cmd` | `"'|cmd"` | `'|cmd` |
| `%value` | `"'%value"` | `'%value` |
| `ordinary-id` | `"ordinary-id"` | `ordinary-id` |
| `a,"b"` | `"a,""b"""` | `a,"b"` |

#### Compatibility and configuration

No new configuration flag, database migration, schema change or environment variable is required. The existing API endpoints, column order, authorization and JSON export behavior are unchanged. CSV fields which start with a spreadsheet trigger now intentionally contain a leading apostrophe, including negative numeric strings. Other fields round-trip without modification.

#### Verification

From the extracted full source tree:

```bash
python3 scripts/check-issue41-csv-export.py
mvn -B '-Dtest=CsvCellEncoderTest,RestReportServiceTest,RestMonitorIntegrationTest' test
mvn -B verify
```

The static checker compiles the actual encoder with Java 21 and runs 24 behavioral cases plus quote-escaping checks. The Maven tests exercise the encoder, the detailed report exporter and `/rest-monitor/export` end-to-end with an authenticated mock user and mocked upstream API. No external REST scanner or credentials are needed.

As a manual smoke test: request a CSV export including IDs `-5`, `==x` and an ordinary identifier. Confirm `'-5`, `'==x` and the unmodified ordinary identifier. Confirm `format=json` returns the exact original inputs.

Runtime limitation for the prepared offline source package: this environment contains Java 21 but not Maven or Docker, so the full Spring integration test and container build must be run in CI or on the deployment host. Source checks cannot substitute for these tests.
<!-- END: docs/ISSUE41_CSV_EXPORT_INTEGRITY.md -->

<a id="doc-docs-issue42-runtime-configuration-security"></a>
<!-- BEGIN: docs/ISSUE42_RUNTIME_CONFIGURATION_SECURITY.md -->
### Issue #42 — tracked runtime configuration and webhook URL migration

#### Impact and change

`conf/clamav-web-client.properties` is a **runtime file** rewritten by
`SettingsService`. Git must never track it: webhook destinations can embed bearer
credentials and webhook URLs. The only distributed file under `conf/` is now
`clamav-web-client.properties.example`, a credential-free template.

`.gitignore` ignores all contents of `conf/` except that template, including
`clamav-web-client.properties`, `integrations.properties`, Configuration Center
storage, keys, audit records and recovery credentials. Docker Compose continues
to mount `./conf:/app/conf` and the Java process creates the runtime file on
startup. No deployment configuration or database migration is required.

#### Encryption and migration

The webhook URL field is already marked `secret` in the Configuration Center
catalog and the ConfigurationStore uses authenticated AES-GCM encryption with a
local `configuration-center.key`. This change hardens the legacy path:

1. On startup, a non-empty `app.webhook.url` in the legacy properties is copied
   to the encrypted store **only when no saved value exists**.
2. Migration must succeed before the plaintext URL is removed. If encrypted
   storage is unavailable, startup fails closed without silently erasing the
   legacy credential or continuing plaintext persistence.
3. After encrypted save succeeds, the URL is scrubbed from the legacy
   properties and the file is rewritten atomically. A saved empty value is
   considered an explicit clear and must not be overwritten by older plaintext.
4. The legacy Settings page routes secret field edits through encrypted
   Configuration Center. It rejects secret writes if that store is unavailable.
5. Preserve and back up both `configuration-center.properties` and
   `configuration-center.key`: losing the key makes the saved secrets unreadable.

The legacy file can still hold **nonsecret** settings such as scan roots and
upload limits. The encrypted Configuration Center remains the proper UI for
webhook URL and signing secret.

#### Upgrade and Git procedure

On an existing clone, after backing up the `conf` volume, remove the file from
Git **index only** (not from disk) and commit the removal along with the example
and new `.gitignore`:

```bash
git rm --cached --ignore-unmatch conf/clamav-web-client.properties
git add .gitignore conf/clamav-web-client.properties.example
git commit -m "fix: untrack runtime webhook settings (#42)"
```

Do not run `git rm` without `--cached` against an active deployment, because
that deletes your local configuration. Source-only archive publication via the
included `publish-clamav-webui.sh` also deletes any previously tracked runtime
file from the repository index. It never includes the local runtime file.

If a webhook URL was previously committed to any branch, rotate it. Removing
it from the current branch does **not** erase the secret from Git history.

#### Acceptance tests

```bash
python3 scripts/check-issue42-runtime-config.py
mvn -B -Dtest=Issue42LegacyWebhookMigrationTest test
# after launching the application from a fresh clone:
git status --porcelain
# must be empty (assuming no other local edits)
git ls-files -- conf
# should show only conf/clamav-web-client.properties.example
```

The offline test creates a temporary Git repository with the actual ignore
rules and simulates startup-generated runtime files. It does not substitute for
starting the real application; the real startup/git status check remains a
manual or integration validation step.
<!-- END: docs/ISSUE42_RUNTIME_CONFIGURATION_SECURITY.md -->

[Back to contents](#contents)

<a id="topic-api-and-integrations"></a>

## API and integrations

- [Official CLI — clamctl v2.1.1](#doc-docs-cli)
- [clamctl — ClamAV Web UI CLI (version inherited from root `pom.xml`)](#doc-cli-readme)
- [Third-party notices for clamctl](#doc-cli-third-party-notices)
- [ClamAV Web UI MCP server](#doc-docs-mcp)
- [External REST scanner](#doc-integration)
- [Issue #40 — REST API credential transport and upstream response isolation](#doc-docs-issue40-rest-transport-security)
- [Issue #43 — legacy API parity and deprecation](#doc-docs-issue43-legacy-api-parity)
- [Phase 1: Stable, secure `/api/v1` + scoped API tokens](#doc-docs-phase1-api-security)
- [Webhook delivery resilience and address policy — issue #12](#doc-docs-webhook-resilience)

<a id="doc-docs-cli"></a>
<!-- BEGIN: docs/CLI.md -->
### Official CLI — clamctl v2.1.1

Use the public HTTPS URL in `clamctl`. For TLS termination at a reverse proxy
or Ingress, enable `native` forwarded-header handling and allowlist the proxy
addresses. The Web UI defaults to `none` for direct access.
See [proxy TLS configuration](#doc-docs-reverse-proxy-tls) for the settings and
`403 tls_required` troubleshooting.

The standalone Go CLI is in [`cli/`](#doc-cli-readme). The build generates
Linux, macOS and Windows executables for both amd64 and arm64 in `cli/dist`.
The executables require no language runtime. The full-source ZIP contains the Go source. Prebuilt executables and the [signed checksum list](#doc-docs-issue54-cli-quality-signed-release) are separate release assets.

It implements server configuration, verified Basic/token login, status, endpoint
listing, streamed upload and server-path submissions, wait-for-verdict, filtered
job listing, job details, progress watching and audit listing. Tables are the
default; `--json` provides machine-readable output. `CLAMAV_API_TOKEN` and
`CLAMAV_API_KEY` are supported token aliases. See the CLI guide for installation,
precedence, private CA support, credential storage and CI exit-code semantics.

#### Additive API support

- `GET /api/v1/auth`: checks the caller's authentication without requiring an
  unrelated scope. Returns only authenticated status, principal name and kind.
- `GET /api/v1/csrf`: provides the normal session CSRF token/header for Basic-auth
  writes. The CLI retains the session cookie and sends the header. Existing
  browser and token-management CSRF checks remain in force.
- Job DTOs add `signatures` (sorted/distinct, bounded to 1,000 values) and
  `durationMillis` (started-to-finished execution time, excluding queueing).
  Detection-map keys, raw error text and internal file paths remain excluded.
  Missing/invalid metadata is represented by an empty signature list; unfinished
  or invalid timestamps produce a null duration.
- `/api/v1/metrics/clamd` adds pool count and allowlisted native memory quantities.
  Threads and queue values are also allowlisted numeric fields. Unknown values
  are absent/null rather than fabricated zeros. Raw commands, filenames and
  arbitrary daemon text are not exposed through this route.
- The packaged OpenAPI `info.version` and the CLI take their version from the
  root POM (`2.1.1`). The public API remains at `/api/v1`.

These are response additions and authenticated helper routes. No database schema,
Maven dependency, endpoint, identity configuration or existing scan engine change
is required. Deploy the updated web application before using CLI `login` or
Basic-auth scan writes. Existing scoped Bearer API access remains available.

See [CLI quality checks](#doc-docs-issue54-cli-quality-signed-release) for the current process and [CLI validation](#doc-docs-cli-validation) for historical test results.
<!-- END: docs/CLI.md -->

<a id="doc-cli-readme"></a>
<!-- BEGIN: cli/README.md -->
### clamctl — ClamAV Web UI CLI (version inherited from root `pom.xml`)

`clamctl` 2.1.1 talks to the Web UI's `/api/v1` API. Each platform uses one executable;
Python, Java, Go, Docker and ClamAV are not required on the CLI machine. The Web UI
server and its ClamD backend remain separate services.

#### Ready-built executables

Build outputs and GitHub release assets provide the following six executables. The **full-source archive does not contain generated binaries**; run `python3 scripts/issue54-cli-repro.py --out cli/dist` in a Git checkout with Go 1.25+ or download them from the [v2.1.1 GitHub release](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.1). The table shows paths produced by the source build.

| Platform | Executable |
|---|---|
| Linux x86-64 | `linux_amd64/clamctl` |
| Linux ARM64 | `linux_arm64/clamctl` |
| macOS Intel | `darwin_amd64/clamctl` |
| macOS Apple Silicon | `darwin_arm64/clamctl` |
| Windows x86-64 | `windows_amd64/clamctl.exe` |
| Windows ARM64 | `windows_arm64/clamctl.exe` |

Copy the matching executable to a directory on your PATH. On Linux/macOS, run
`chmod +x clamctl` if the extraction tool did not preserve executable permissions.
In PowerShell, a binary in the current directory is invoked as `./clamctl.exe`.
The binaries use `CGO_ENABLED=0`; Linux executables are statically linked. macOS
and Windows use their normal operating-system APIs. Apple/Windows code signing
and notarization are not supplied.

For a local build, run the checksum check from `cli/dist` using the command for your platform.

```bash
sha256sum -c SHA256SUMS         # Linux
shasum -a 256 -c SHA256SUMS     # macOS
```

Windows example:

```powershell
Get-FileHash ./windows_amd64/clamctl.exe -Algorithm SHA256
```

Compare with `SHA256SUMS`. `manifest.json` records each target, compiler version,
version and checksum.

For **official signed releases**, also download `clamctl-SHA256SUMS` and
`clamctl-SHA256SUMS.sigstore.json` into the same directory as the six *flattened*
release binaries (`clamctl-linux-amd64`, etc.). Use the following commands from the source root, setting `release_dir` to the directory containing the eight downloads. Verify the GitHub Actions signing identity before checking the binary digests.

```bash
release_dir=/path/to/downloads
export GITHUB_REPOSITORY=Kosztyk/clamv-webui
bash scripts/issue54-verify-cli-signature.sh \
  "$release_dir/clamctl-SHA256SUMS" \
  "$release_dir/clamctl-SHA256SUMS.sigstore.json" v2.1.1
(cd "$release_dir" && sha256sum -c clamctl-SHA256SUMS)
```

On macOS, use `shasum -a 256 -c clamctl-SHA256SUMS` for the final checksum step. Signature verification requires `cosign`. The expected keyless
certificate identity is
`https://github.com/Kosztyk/clamv-webui/.github/workflows/release.yml@refs/tags/v2.1.1`
for that tag. The `--certificate-oidc-issuer` must equal
`https://token.actions.githubusercontent.com`. The identity changes with the
release tag. The Sigstore signature authenticates the manifest. The checksums then verify that each binary matches it.

The signed `clamctl-SHA256SUMS` covers only the six CLI binaries; the existing
release-wide `SHA256SUMS` also covers the application JAR, source archive, SBOMs,
image evidence, and the signed CLI manifest and Sigstore bundle. The
release-wide file cannot include its own checksum and is not itself the detached
signed CLI manifest.

#### Configure and authenticate

```bash
clamctl config set-server https://clamav.example.com
clamctl login --username admin --password-stdin < password-file
clamctl status
```

`login --username admin --password 'your-password'` is also supported. Stdin input
avoids putting the credential in the command's arguments. A successful login is
verified against the server before credentials are saved. No token issuance or
privilege change is performed by `login`.

For API tokens, create an appropriately scoped token under Administration → API
Tokens, then either save it with `clamctl login --token-stdin < token-file` or
supply it through the environment without logging in:

```bash
export CLAMAV_SERVER=https://clamav.example.com
export CLAMAV_API_TOKEN="$(cat /secure/path/clamav-token)"
clamctl status --json
```

`CLAMAV_API_KEY` is an alias for the same opaque Bearer token, not a different
server-side key mechanism. If both are set, `CLAMAV_API_TOKEN` takes precedence.

PowerShell example using a token supplied by a CI secret:

```powershell
$env:CLAMAV_SERVER = 'https://clamav.example.com'
$env:CLAMAV_API_TOKEN = $env:CLAMAV_CI_SECRET
./clamctl.exe scan upload ./payload.exe --wait --json
exit $LASTEXITCODE
```

Basic authentication may instead use `CLAMAV_USERNAME` and `CLAMAV_PASSWORD`.
Normal commands prefer environment token, environment Basic credentials, then
saved credentials. Explicit login flags select that login's authentication mode.

Saved credentials are plaintext in the per-user JSON configuration file, written
with `0600` permissions on POSIX. Windows uses the directory's inherited ACLs;
keep custom configuration locations private. For CI, environment credentials
avoid persistence. `config show` never displays passwords or tokens. `logout`
removes local saved credentials; it does not revoke an API token on the server.

Default configuration locations follow the operating system:

- Linux: `$XDG_CONFIG_HOME/clamctl/config.json` or `~/.config/clamctl/config.json`.
- macOS: `~/Library/Application Support/clamctl/config.json`.
- Windows: `%AppData%/clamctl/config.json`.

Override with `--config FILE` or `CLAMAV_CONFIG`. Server selection is `--server`,
then `CLAMAV_SERVER`, then saved configuration. Both a base application URL and a
URL ending in `/api/v1` are accepted, including a reverse-proxy context path.
Changing the configured server clears saved credentials. A one-off server override
cannot silently reuse credentials stored for another server.

#### Commands

```bash
clamctl config show
clamctl status --endpoint 1
clamctl endpoints list

clamctl scan upload ./suspicious.bin
clamctl scan upload ./payload.exe --wait --json
clamctl scan upload ./one.bin ./two.bin --wait --endpoint 1
clamctl scan path /var/www/uploads --wait --endpoint 1

clamctl jobs list --status RUNNING
clamctl jobs list --verdict VIRUS_FOUND --limit 25 --page 0 --json
clamctl jobs get JOB_ID
clamctl jobs watch JOB_ID --interval 2s --timeout 30m
clamctl audit list --limit 20
clamctl version
clamctl --help
```

Options may appear before or after filenames and other operands. Use `--` before
an operand whose name starts with a dash; put options before that separator.
Upload files must be nonempty regular files. Multipart file contents are streamed
instead of buffered in memory. Uploading does not delete or modify local files.
Server paths are passed unchanged to the server; they are not local CLI paths.

Without `--wait`, scans return their accepted job IDs and exit immediately.
With `--wait`, the CLI polls until a final verdict and fetches signature details.
The default polling interval is two seconds and the overall wait limit is 30
minutes. Set `--interval` and `--timeout` to positive Go duration values such as
`500ms`, `10s` or `1h`. Each HTTP request has its own `--request-timeout` (default
two minutes); increase it for slow or large uploads.

`jobs watch` reports state changes and the final job. This is status polling,
not raw daemon log tailing or a byte-level scan percentage. Ctrl+C cancels the
active request/wait; accepted server jobs continue to run.

#### Output and CI exit codes

Human output uses tables. `--json` emits one JSON document per normal command;
errors are JSON on stderr. `scan upload --wait --json` emits one job object for a
single upload, or `{"jobs":[...]}` for several uploads. It does not mix progress
text into stdout. `jobs watch --json` emits newline-delimited `progress` events
and one final `result` event.

| Exit code | Meaning |
|---|---|
| `0` | Successful command, clean completed scan, or accepted asynchronous scan |
| `1` | API/network error, scan error or unhealthy/stale daemon |
| `2` | Invalid arguments, missing/invalid configuration or unreadable local input |
| `3` | Completed scan contains malware |
| `4` | Request or polling timeout |
| `130` | Interrupted/cancelled |

`jobs get` and `jobs watch` also return `3` for a malware-positive finished job.
A multi-upload wait returns `1` if any job errors, otherwise `3` if any job finds
malware. `jobs list` and `audit list` return `0` when the query succeeds, regardless
of historical verdicts. `--limit` supports 1–100 records per page; `--page` starts
at zero. Scan jobs expose deduplicated signatures and execution duration, without
internal stored paths, quarantine paths or raw daemon error messages.

#### Permissions and TLS

- `status`: `health:read`; endpoint listing: `endpoints:read`.
- Upload: `scan:upload`; server path: `scan:path` with explicit authorized path roots.
- Job listing/details/watch and `--wait`: `jobs:read`.
- Audit: `audit:read` (or a local administrator's Basic credentials).

Endpoint restrictions and existing application scan policy remain authoritative.
The CLI does not grant roles or bypass upload limits/exclusions. Basic-auth writes
fetch the normal session CSRF token and retain its session cookie. Bearer writes
use the existing scoped machine-authentication flow. Browser CSRF protection
remains enabled.

HTTPS and certificate verification are required. Enterprise/private CAs can be
added with `--ca-file /path/to/ca.pem` or `CLAMAV_CA_FILE`; a CA supplied during
`config set-server` or `login` is saved as an absolute path. There is no certificate
verification bypass. HTTP redirects are refused to avoid forwarding credentials
or replaying scan requests. HTTPS terminated at a reverse proxy requires the
server's documented trusted-forwarded-header configuration.

#### Build, test and release

Go 1.25+ is required only when building from source. The source build now
selects Go 1.26.12 through the toolchain directive in `go.mod`. MCP support uses the official Go
MCP SDK 1.9.1 and its dependencies in `go.mod`/`go.sum`; the executable still needs no
additional runtime. See [Third-party notices for clamctl](#doc-cli-third-party-notices) for dependency licenses.

```bash
cd cli
go test -race -count=1 ./...
go vet ./...
go run ./tools/build.go
```

The builder compiles all six targets with `CGO_ENABLED=0`, stripped symbols and
trimmed source paths, then writes checksums and a manifest. A single target can
be selected with `-targets linux/amd64`. Source builds do not require the server
JAR. In [CI](.github/workflows/ci.yml), `cli-test` runs native tests on Linux, macOS and Windows. The `cli-build` job checks reproducible builds for all six targets. The `cli-integration` job tests the native CLI against the Spring application.

The optional full pipeline test requires the built server JAR, Go and the native
Linux CLI, then runs from the source root:

```bash
python3 scripts/test-clamctl-integration.py
```

It starts an isolated Spring application, temporary H2/settings/files, local TLS
proxy and a synthetic ClamD wire fixture. It does not connect to a production
server. See [CLI validation](#doc-docs-cli-validation) for recorded results and
remaining platform checks.

The CLI follows the parent project's declared LGPL 2.1 license (`LICENSE`).
Distributed binaries also contain the Go runtime/standard library under the
Go Authors' BSD license (`GO-LICENSE.txt`).

#### MCP server

Run `clamctl mcp serve --upload-root /srv/artifacts` as a local MCP stdio server.
It exposes `clamav_scan_file`, `clamav_scan_path`, `clamav_get_job`,
`clamav_check_health`, `clamav_list_endpoints`, and the `clamav://stats`,
`clamav://jobs/recent`, `clamav://audit/recent` resources. Credentials and TLS
settings are shared with normal CLI commands. Local uploads require explicit
roots. `--transport http` offers a loopback Streamable HTTP endpoint with a
separate Bearer token. When specifying an endpoint, pass its integer ID from
`clamctl endpoints list`. MCP rejects fractional IDs. See [MCP setup](#doc-docs-mcp)
for permissions, remote proxy guidance and client examples.
<!-- END: cli/README.md -->

<a id="doc-cli-third-party-notices"></a>
<!-- BEGIN: cli/THIRD_PARTY_NOTICES.md -->
### Third-party notices for clamctl

The standalone binaries include the Go runtime/standard library (see `GO-LICENSE.txt`) and the following pinned Go modules. Full license texts are copied below this directory. The parent application and CLI follow the project's declared LGPL 2.1 license (`LICENSE`).

| Module | Version | License text |
|---|---|---|
| `github.com/google/jsonschema-go` | `v0.4.3` | [LICENSE](cli/third_party/licenses/github.com_google_jsonschema-go-v0.4.3.txt) |
| `github.com/modelcontextprotocol/go-sdk` | `v1.9.1` | [LICENSE](cli/third_party/licenses/github.com_modelcontextprotocol_go-sdk-v1.9.1.txt) |
| `github.com/segmentio/asm` | `v1.1.3` | [LICENSE](cli/third_party/licenses/github.com_segmentio_asm-v1.1.3.txt) |
| `github.com/segmentio/encoding` | `v0.5.4` | [LICENSE](cli/third_party/licenses/github.com_segmentio_encoding-v0.5.4.txt) |
| `github.com/yosida95/uritemplate/v3` | `v3.0.2` | [LICENSE](cli/third_party/licenses/github.com_yosida95_uritemplate_v3-v3.0.2.txt) |
| `golang.org/x/oauth2` | `v0.35.0` | [LICENSE](cli/third_party/licenses/golang.org_x_oauth2-v0.35.0.txt) |
| `golang.org/x/sync` | `v0.20.0` | [LICENSE](cli/third_party/licenses/golang.org_x_sync-v0.20.0.txt) |
| `golang.org/x/sys` | `v0.44.0` | [LICENSE](cli/third_party/licenses/golang.org_x_sys-v0.44.0.txt) |
| `golang.org/x/time` | `v0.15.0` | [LICENSE](cli/third_party/licenses/golang.org_x_time-v0.15.0.txt) |

The CLI uses the module versions listed in `go.mod` with Go 1.26.12. Module checksums are retained in `go.sum`. No dependency source code has been modified.
<!-- END: cli/THIRD_PARTY_NOTICES.md -->

<a id="doc-docs-mcp"></a>
<!-- BEGIN: docs/MCP.md -->
### ClamAV Web UI MCP server

When an HTTPS reverse proxy or Kubernetes Ingress forwards HTTP to the Web UI,
enable `native` forwarded-header handling and allowlist the proxy addresses.
The Web UI defaults to `none` for direct access. Use the public HTTPS URL in
the MCP/`clamctl` configuration. See [proxy TLS setup](#doc-docs-reverse-proxy-tls)
for the settings and `403 tls_required` troubleshooting.

The official MCP server is included in `clamctl` v2.1.1. It bridges the Web UI's
`/api/v1` REST API using the official Go MCP SDK, pinned to v1.9.1. No Python,
Node.js, Go installation or additional runtime is needed to run the distributed
binary. Deploy the updated Web UI server to obtain the new job diagnostics and
normalized database timestamp.

#### Start a local stdio server

Build or install the executable for your platform using [the CLI instructions](#doc-cli-readme).
Then configure its server and credentials. A scoped API token is
recommended for agents; Basic authentication is also supported.

```bash
clamctl config set-server https://clamav.example.com
clamctl login --token-stdin < /secure/web-ui-api-token
clamctl mcp serve --upload-root /srv/artifacts
```

The MCP client launches this command and owns stdin/stdout. Only MCP JSON-RPC
messages go to stdout. Startup and command errors go to stderr. Environment
authentication uses `CLAMAV_API_TOKEN` (alias `CLAMAV_API_KEY`) or
`CLAMAV_USERNAME` plus `CLAMAV_PASSWORD`. Use `--server`, `--config`, `--ca-file`
and `--endpoint` exactly as for other CLI commands. Saved credentials are bound to their configured server. If you change servers, sign in again or provide explicit credentials. HTTPS upstream certificate
verification, redirect refusal and Basic-auth CSRF sessions remain enabled.

Example for a client accepting the `mcpServers` format, such as Claude Desktop
or Cursor (also provided as `examples/mcp/stdio.json`):

```json
{
  "mcpServers": {
    "clamav": {
      "command": "/usr/local/bin/clamctl",
      "args": ["--config", "/home/operator/.config/clamctl/config.json", "mcp", "serve", "--upload-root", "/srv/artifacts"]
    }
  }
}
```

Replace the command, private configuration path and upload directory with your
actual absolute paths. The client process must be able to read that private
configuration. Windows paths can use forward slashes, for example
`C:/Tools/clamctl.exe` and `C:/Artifacts`. Multiple `--upload-root` arguments are
allowed. A server with no upload roots still exposes every tool but denies local
file uploads. Clients cannot expand these roots through MCP roots notifications.

VS Code's compatible `.vscode/mcp.json` format uses a top-level `servers` object
and `type: "stdio"`; `examples/mcp/vscode.json` supplies that variant. Its newer
portable Copilot configurations use `mcpServers`. Follow the selected client's
configuration format. These examples use saved credentials rather than placing
secrets in a project configuration file.

#### Tools

| Tool | Arguments | Result | Required API scopes |
|---|---|---|---|
| `clamav_scan_file` | `file_path`, optional positive `endpoint_id` | Completed job with verdict, signatures, execution duration, quarantine status and safe error | `scan:upload`, `jobs:read` |
| `clamav_scan_path` | `path`, optional positive `endpoint_id` | `jobId` and `status: ACCEPTED` | `scan:path` |
| `clamav_get_job` | `job_id` | Job state, verdict, signatures, duration, quarantine status and safe error | `jobs:read` |
| `clamav_check_health` | none | `health` and `metrics`: connectivity, database version/time/freshness, threads, queue and memory pools | `health:read` |
| `clamav_list_endpoints` | none | `endpoints` array with ID, name and enabled state | `endpoints:read` |

Supply `endpoint_id` as a positive JSON integer or omit it to use the default. Tests against the MCP Go SDK 1.9.1 check that large integral IDs reach the REST API unchanged and that fractional values such as `3.5` are rejected.

##### Example tool arguments

```json
{"file_path":"/srv/artifacts/package.tgz","endpoint_id":1}
```

```json
{"path":"/var/www/uploads","endpoint_id":1}
```

```json
{"job_id":"returned-job-id"}
```

`file_path` is on the **MCP server host**, including in HTTP mode. It must be
absolute and beneath a configured local upload root. File handles are opened
with Go's `os.Root`, preventing symlink escape and path replacement races.
Nonregular, empty and oversized files are rejected. The default bridge limit is
100 MiB; `--max-upload-bytes 209715200` changes it. The Web UI's own upload limits,
daemon limits and scan exclusions also apply. File data is streamed as multipart,
without buffering the entire file. Uploading leaves the local original intact;
the server may quarantine its uploaded copy.

`path` is on the **Web UI/ClamD host**, subject to the Web UI allowed scan roots,
the API token's path roots, endpoint restrictions and daemon policy. The bridge
does not remap it to the MCP host. Server-side path scans may quarantine source
files under the existing server policy, so both scan tools advertise that they
can modify server state. They create new jobs on each invocation and are not
idempotent. Read tools advertise read-only behavior.

`clamav_scan_file` waits up to `--timeout 30m`, polling at `--interval 2s` by
default. Each REST request additionally uses `--request-timeout 2m`; increase it
for large/slow uploads. MCP cancellation interrupts the request/wait. A job that
was accepted continues running on the server; timeout and polling failures
include its ID so the client can resume using `clamav_get_job`. If an upload
connection is lost before the response arrives, acceptance is unknown; inspect
recent jobs before resubmitting.

Tool results contain both `structuredContent` and equivalent JSON text for older
clients, with advertised input/output schemas. Completed scan verdicts `OK`,
`VIRUS_FOUND` and `ERROR` are observations returned in a successful MCP tool
result. API/authentication/validation failures set MCP `isError: true`. Scan
errors do not become a clean verdict. Daemon `DOWN`, stale definitions and
unknown statistics are returned as observations by the health tool.

#### Resources

| URI | Content | Required API scope |
|---|---|---|
| `clamav://stats` | Live safe STATS snapshot: threads, queue, pools, memory and check time | `health:read` |
| `clamav://jobs/recent` | Latest 20 authorized jobs, newest first, with pagination metadata | `jobs:read` |
| `clamav://audit/recent` | Latest 20 authorized security audit events, newest first | `audit:read` |

Resources have MIME type `application/json`. Each read queries the API. Reads
are not cached and subscriptions are not advertised. `--endpoint ID` selects
the endpoint for health/statistics and filters recent jobs. Endpoint overrides
on scan tools do not change this default. With nonempty token path roots, recent
jobs include only in-root PATH/WATCH jobs and this token's own uploads; recent
audit includes only events linked to those visible jobs. Page totals exclude
hidden records too. Empty-root history credentials retain endpoint-wide reads,
while still denying path submissions. See [root semantics and legacy alias migration](#doc-docs-token-path-scopes).
A resource read without its required
scope fails rather than returning another identity's data.

#### Job diagnostics and timestamps

The REST job DTO now adds `quarantineStatus` and a nullable `error` object.
It continues to omit server paths, raw detection JSON and raw exception text.

| `quarantineStatus` | Meaning |
|---|---|
| `PENDING` | The job has not finished and no quarantine location is recorded |
| `RECORDED` | A successful quarantine operation recorded a location; this is not a current disk-presence check |
| `FAILED` | A quarantine error was recorded; the infected verdict remains `VIRUS_FOUND` |
| `INCOMPLETE` | The report was truncated. Some infected files may still need manual quarantine. |
| `NOT_RECORDED` | A finished infected upload has no recorded quarantine operation, for example when quarantine is disabled |
| `NOT_APPLICABLE` | A finished clean job has nothing to quarantine |
| `UNKNOWN` | No reliable per-job evidence, including older PATH/WATCH detections that can quarantine files without recording their locations |

`error` contains fixed `code`/`message` values for verdict `ERROR` or a recorded
quarantine failure or truncated report alongside verdict `VIRUS_FOUND`.
Codes are `POLICY_REJECTED`, `NO_ELIGIBLE_FILES`, `CONFIGURATION_UNAVAILABLE`,
`LIMIT_EXCEEDED`, `QUARANTINE_FAILED`, `DETECTION_REPORT_TRUNCATED`, or the fallback `SCAN_FAILED`. An administrator can use the job
ID to investigate private diagnostic details in server logs. The bridge does not
make historical quarantine state more certain than the server record allows.

In 2.1.1, `GET /api/v1/jobs` and `GET /api/v1/jobs/{id}` can return the
`FAILED` quarantine status and the `QUARANTINE_FAILED` error code. Regenerate
clients that validate these fields against the closed enums from earlier
OpenAPI documents.

A `VIRUS_FOUND` verdict remains positive even if the report is incomplete or quarantine failed. CLI/MCP consumers must continue treating the malware
detection as positive. See [upload and quarantine behavior](#doc-docs-upload-filenames).

The health DTO adds `signatureDatabaseTimestamp`, an RFC 3339 UTC timestamp
parsed using the server's `api.v1.clamd.database-timezone` (default UTC). It is
null for missing/unparseable daemon timestamps. The original daemon timestamp
string, signature version and freshness remain available. Missing pool/thread/
queue values remain absent or null rather than invented zeros.

#### Optional Streamable HTTP transport

For a client using HTTP, run a dedicated bridge identity on a host with access to
the required files. Generate a separate random MCP token, for example with
`openssl rand -hex 32`, store it in a private file, and start:

```bash
chmod 600 /secure/mcp-http-token
clamctl mcp serve --transport http --listen 127.0.0.1:8090 \
  --http-token-file /secure/mcp-http-token --upload-root /srv/artifacts
```

Alternatively set `CLAMAV_MCP_HTTP_TOKEN` in the service environment. The file
option takes precedence. Tokens must be at least 32 characters, without
whitespace, and different from the upstream API credential. All `/mcp` requests
require `Authorization: Bearer <MCP token>`, including discovery. This token is
validated by the bridge and is never passed to the Web UI; the upstream API
credential is configured separately. All clients of one bridge use that one
API identity. Run separate bridge processes for different privileges.

HTTP binds only to literal loopback addresses. For remote use, put it behind a
TLS reverse proxy on the same host. Proxy `/mcp` without buffering, set an
upstream Host of `127.0.0.1:8090` (or the bound loopback address), preserve the
client's MCP Authorization header and set a response timeout longer than the
scan wait. Do not expose the plaintext listener through a public port mapping.
The normal SDK localhost Host protection stays enabled.

The bridge uses stateless Streamable HTTP with JSON responses, supporting the
SDK's current `2026-07-28` protocol and older negotiated versions. Standalone
GET event streams and DELETE sessions return 405. There is no legacy `/sse`
transport, resumable event store or OAuth authorization server in this bridge.
Clients accepting static Bearer headers can connect directly; remote clients
requiring OAuth need a compatible OAuth gateway in front of it. Examples do not
claim a completed sign-in setup for every hosted assistant.

Requests with an Origin header are rejected by default. Add an exact trusted
HTTPS origin using repeatable `--allowed-origin https://assistant.example.com`
only if the selected client sends one. Wildcards, null origins and origins with
paths are refused. Browser CORS access is not enabled automatically. Native
server-to-server MCP clients normally omit Origin. Both transports limit inbound
MCP messages to 1 MiB and allow up to four active API operations per process.

`examples/mcp/http.json` illustrates a client with URL/custom-header support.
Replace its placeholder token using the client's private secret mechanism. Its
MCP URL is distinct from the upstream Web UI REST URL.

#### Build and validate

The module requires Go 1.25+ and selects Go 1.26.12 for builds. Dependencies are
pinned in `cli/go.mod` and `cli/go.sum`. Third-party notices and license texts are
under [Third-party notices for clamctl](#doc-cli-third-party-notices) and `cli/third_party/licenses`.

```bash
cd cli
go test -race -count=1 ./...
go vet ./...
go run ./tools/build.go
```

From the source root, after packaging the Java JAR and CLI binaries:

```bash
python3 scripts/test-clamctl-integration.py
```

The integration runner includes native MCP stdio discovery, all five tools and
all three resources, with Basic/CSRF and real scoped Bearer authentication
against the isolated Spring application. ClamD is a synthetic wire fixture.
See [MCP validation](#doc-docs-mcp-validation) for recorded checks and deployment limits.

Reference documentation used for the protocol and examples:

- [Official Go MCP SDK](https://github.com/modelcontextprotocol/go-sdk/tree/v1.9.1).
- [MCP transports](https://modelcontextprotocol.io/specification/2025-11-25/basic/transports).
- [Local client configuration](https://modelcontextprotocol.io/docs/develop/connect-local-servers).
- [Cursor MCP configuration](https://cursor.com/docs/mcp).
- [VS Code MCP configuration](https://code.visualstudio.com/docs/agent-customization/mcp-servers).
<!-- END: docs/MCP.md -->

<a id="doc-integration"></a>
<!-- BEGIN: INTEGRATION.md -->
### ClamAV Web UI v2.1.1 and the external REST scanner

The optional REST integration connects the Web UI to one compatible external scanner, such as `clamav-rest-api:1.6.13-kosz.1`. Direct ClamD scanning and the Web UI's own `/api/v1` work independently. Leave the external REST URL blank if you use only ClamD.

#### What is integrated

| GUI page | Added API information or action |
| --- | --- |
| Dashboard | Lifetime scanned/infected files, failed jobs, scanned bytes, live running/queued/uploading counts, retention and storage health |
| Main | API statistics, ClamAV version and local/published signature versions, with independent connection errors |
| Scan jobs | API jobs alongside the existing direct GUI jobs; live polling, pagination, file results and webhook state |
| API reports | Filters, async upload, job details, current file and completed-file progress, failed webhook retry, daily UTC activity, detected signatures and CSV/JSON reports |
| Scan | Link to the API upload workflow; existing upload/path scanning continues to work |
| ClamdTop | Live API queue strip above the existing native terminal |
| Audit | API upload, webhook retry and report export actions performed through the GUI are recorded with the logged-in user |

The integration monitors one configured REST API service. Existing clamd endpoints remain independently selectable. API and direct GUI counts are labelled separately, and API jobs are not copied into the direct job database.

#### Connect the scanner

Start with [the deployment guide](#doc-server-deployment) or an existing Web UI installation. The default Compose configuration leaves the REST URL unset. Use either of the following methods.

##### Configure through the Web UI

Open **Configuration Center → Connections → External REST scanner**. Enable the integration, enter an HTTPS URL reachable from the Web UI container and set the API key if the scanner requires one. Match the scanner's authentication header and form field. Review and apply the changes, then restart the Web UI. The server handles scanner requests and stores GUI-managed credentials encrypted. Preserve the `conf/` volume and its key.

##### Configure through Compose

Merge the required fields into the existing Web UI service. Replace the example URL with your scanner's origin. A base URL ending in `/api/v1` is also supported. Store the API key privately and omit the API key entry if the service does not require one.

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_REST_ENABLED: "true"
      CLAMAV_REST_URL: "https://scanner.example.com"
      CLAMAV_REST_API_KEY: "${CLAMAV_REST_API_KEY:-}"
      CLAMAV_REST_FORM_KEY: "FILES"
```

Environment entries take precedence over saved settings, including an explicit empty string. Recreate the Web UI after changing the environment. From the directory of the existing deployment, use its Compose files and service name.

```bash
docker compose config --quiet
docker compose up -d --force-recreate --no-deps clamav-web-client
docker compose logs --tail=100 clamav-web-client
```

##### Verify the connection

Sign in as an operator or administrator and open **API Reports**. With the root Compose file, the UI is at `http://127.0.0.1:8081/` on the Docker host. Check the scanner status and submit a small test file via **API Scan**. Confirm that the job appears in REST history. Keep direct ClamD endpoints on the daemon's socket or TCP port.

#### Make ClamdTop and API scans match

ClamdTop still connects directly to clamd TCP port 3310. Configure the selected endpoint under **Endpoints** to the same host/port as `CLAMD_IP`/`CLAMD_PORT` in the REST API. Existing endpoint records are stored in the GUI database: changing `CLAMAV_HOST` alone does not change an existing record.

The API's `/stats` contains application job statistics, not daemon threads, RAM or all daemon activity. Native ClamdTop supplies those live daemon metrics. API scans use `INSTREAM`, so the daemon may display a stream rather than the original upload filename; API job details show filenames and detections. A short scan may finish between ClamdTop refreshes.

#### Reports and retention

- Job filters: status, sync/async mode, infected/clean, exact request ID, creation-time range. Date inputs use your browser timezone; daily report buckets use UTC.
- Generate analytics and CSV/JSON exports use the **applied** filters and **terminal** jobs only. Select completed/failed or all statuses for history reports; queued/running filters produce no terminal results.
- Lifetime dashboard totals come from `/stats`. Reports use `/history` and can only describe retained jobs, governed by API `APP_HISTORY_LIMIT` and `APP_HISTORY_DAYS`.
- The report uses the same cached history response as the jobs table. The default local cap is 5,000 jobs. An external scanner may return fewer records in a page. Filters apply to that snapshot. A partial report means the upstream service advertised more rows or the local cap was reached with additional matches. Use the scanner’s own paginated history to retrieve omitted rows.
- The GUI requests file-level reports from `/rest-monitor/export?detail=files` with `format=json` or `format=csv`. Omitting `detail` keeps the job-level export schema. JSON includes `included_jobs`, `matching_retained_jobs` and `truncated`. CSV carries the same information in the `X-Report-Included-Jobs`, `X-Report-Matching-Retained-Jobs` and `X-Report-Truncated` headers. The matching total is unknown when the scanner does not provide enough information. The original job-level `/rest-monitor/analytics` and `/rest-monitor/export` endpoints remain available.
- CSV has one row per file, including signatures and errors; spreadsheet formula prefixes are neutralized.
- Reports are live snapshots, not a durable audit archive. Retention changes and jobs finishing during collection can change coverage. Save exports if you need longer history.
- Failed jobs may contain successful or infected file results from before the failure. Reports count those files without treating the overall job as completed/clean.
- Progress measures completed files. It is not ClamAV's internal percentage, and a failed job can remain below 100%.

#### Uploads, notifications and audit

API uploads are streamed from the GUI's disk-backed multipart storage to `/asyncscan`. No full upload is loaded into a Java byte array. GUI upload/request limits and API size/file-count/queue limits both apply. Files can be scanned without sharing the GUI upload directory with clamd.

The browser's initial percentage measures transfer to the GUI. The GUI then waits for API acceptance; after a `202` response the job runs independently and appears in history even if the browser closes. If an upload times out, check API jobs before resubmitting to avoid duplicates.

The webhook selector lists server-configured IDs from `/webhooks`. Blank uses the API's default webhook if one is configured. Destination URLs and signing secrets are not exposed. The GUI can retry failed deliveries; it does not configure destinations or receive webhook callbacks. Five-second polling updates jobs; engine/signature information refreshes once per minute while visible.

GUI operators/admins can read API filenames/history, upload and retry webhooks. Viewers receive aggregate API summaries and health only. New mutation routes retain CSRF protection. The GUI audit records actions taken through this integration. The API does not supply the submitting GUI user/IP for jobs sent by external clients; their `request_id` is shown as a correlation field, not a verified identity.

#### Optional environment variables

| Variable | Default | Meaning |
| --- | --- | --- |
| `CLAMAV_REST_ENABLED` | `true` | Enable the integration when a URL is configured |
| `CLAMAV_REST_URL` | empty (disabled) | REST API origin or `/api/v1` base URL |
| `CLAMAV_REST_API_KEY` | empty | Must match API `APP_API_KEY` |
| `CLAMAV_REST_AUTH_MODE` | `x-api-key` | Header mode, either `x-api-key` or `bearer` |
| `CLAMAV_REST_ALLOW_INSECURE` | `false` | Explicitly allow a key on non-loopback HTTP. Prefer HTTPS. |
| `CLAMAV_REST_FORM_KEY` | `FILES` | Must match API `APP_FORM_KEY` |
| `CLAMAV_REST_TIMEOUT_SECONDS` | `10` | Connect/read request timeout for monitoring |
| `CLAMAV_REST_UPLOAD_TIMEOUT_SECONDS` | `3600` | API upload/acceptance request timeout |
| `CLAMAV_REST_REPORT_MAX_JOBS` | `5000` | Maximum jobs collected per report |
| `CLAMAV_REST_HISTORY_CACHE_TTL_MS` | `5000` | Shared history snapshot lifetime, 1,000–30,000 milliseconds |

See the [field reference](#doc-docs-configuration-reference) for path overrides and restart requirements. A key sent over non-loopback HTTP is blocked by default. See [REST transport security](#doc-docs-issue40-rest-transport-security) before upgrading a deployment with a plaintext scanner URL.

#### Build and test from source

Use Java 21 and Maven from the repository root.

```bash
mvn -B -ntp clean verify
```

The Dockerfile builds on JDK 25 LTS with Maven 3.10.2 and runs the application on Java 21. See [Docker build and verification](#doc-docs-docker-build).
<!-- END: INTEGRATION.md -->

<a id="doc-docs-issue40-rest-transport-security"></a>
<!-- BEGIN: docs/ISSUE40_REST_TRANSPORT_SECURITY.md -->
### Issue #40 — REST API credential transport and upstream response isolation

#### Security behavior

Both external REST clients (`RestApiBridge` and `RestApiClient`) and the Configuration Center connection test enforce the same rule:

- `https://` with an API key: supported (recommended); TLS peer verification remains enabled.
- `http://localhost`, `http://127.0.0.0/8` and `http://[::1]` with an API key: supported for loopback test/same-network-namespace proxy endpoints. Hostname resolution never grants a loopback exemption.
- `http://` with **no** API key: allowed; no credentials are sent. HTTP is nevertheless unencrypted and should be used only on trusted networks.
- `http://` to a **non-loopback** host with a nonempty API key: **refused at application startup** unless explicitly opted in with `CLAMAV_REST_ALLOW_INSECURE=true`.
- Even with the opt-in, all API routes remain restricted to configured origins and allowlisted paths; HTTP redirects are never followed. The opt-in prints a prominent server-side security warning and does **not** encrypt HTTP.

The policy covers both `X-API-Key` and `Authorization: Bearer` modes. No key or URL values are included in policy errors. An explicitly enabled insecure transport is a conscious administrator exception for legacy scanners, **not** the recommended configuration.

#### Configuration Center

Go to **Administration → Configuration Center → Connections → External REST scanner → Advanced**:

| Field | Setting | Default | Activation |
| --- | --- | --- | --- |
| Allow API key over insecure HTTP | `CLAMAV_REST_ALLOW_INSECURE` | `false` | Restart |

Configuration Center validates the URL/key/opt-in combination **during Review/Apply**. The value is persisted with other settings and takes effect after restart. The field is locked when the same value is set through Docker/Podman/Kubernetes environment configuration. The key itself remains masked/encrypted in Configuration Center.

#### Docker Compose examples

**Preferred: authenticated HTTPS**

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_REST_URL: "https://scanner.internal.example:3000"
      CLAMAV_REST_API_KEY: "${CLAMAV_REST_API_KEY}"
      CLAMAV_REST_ALLOW_INSECURE: "false"
```

**Legacy external HTTP scanner — opt in knowingly**

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_REST_URL: "http://rest-scanner:3000"
      CLAMAV_REST_API_KEY: "${CLAMAV_REST_API_KEY}"
      CLAMAV_REST_ALLOW_INSECURE: "true"  # credentials traverse the network unencrypted
```

If you want to manage the opt-in in Configuration Center instead of Compose, **omit** `CLAMAV_REST_ALLOW_INSECURE` from Compose entirely, save the field in Configuration Center, and restart/recreate the application container. The opt-in is not applied live.

Existing deployments that set both an API key and an HTTP REST URL to a Docker bridge/LAN server will now fail startup until migrated to HTTPS or explicitly allowed. This is intentional, and is not a change to the ClamD TCP connection. `http://localhost` inside a container refers to that container, not necessarily the Docker host.

#### Upstream response isolation

- Non-2xx upstream HTTP responses are not forwarded verbatim to browsers. Browser errors have a fixed `error` / `message` JSON shape and do not include response bodies, network addresses, stack traces or request credentials.
- `404` remains distinguishable for the existing jobs/history fallback.
- Both clients read upstream response streams with a fixed **10 MiB** limit. `Content-Length` is checked when present; chunked bodies are bounded independently, and oversized/malformed JSON is rejected. Stream cleanup happens on all paths.
- Redirect following is disabled; an upstream HTTP 3xx response is treated as a failed operation without contacting its `Location`.
- On success, trusted upstream API data is still shown to authorized operators as required by API Scan/Reports. This change does not redact successful job payloads and is not a substitute for role-based access controls.

#### Verification and deployment

Run before deploying:

```sh
python3 scripts/check-issue40-rest-security.py
mvn -B '-Dtest=Issue40*Test,RestApiBridgeTest,RestApiClientTest,RestMonitorIntegrationTest,ConfigurationAllFieldsTest,ConfigurationConsumerWiringTest' test
mvn -B verify
docker build --pull -t clamav-web-client:issue40 .
```

Check fail-fast startup with a non-loopback HTTP URL and nonempty synthetic key (without opt-in), then verify successful HTTPS or deliberate opt-in operation. Do not use a real credential in CI or test logs. Do not claim the issue complete until full Maven tests and a container deployment verify startup and error isolation.
<!-- END: docs/ISSUE40_REST_TRANSPORT_SECURITY.md -->

<a id="doc-docs-issue43-legacy-api-parity"></a>
<!-- BEGIN: docs/ISSUE43_LEGACY_API_PARITY.md -->
### Issue #43 — legacy API parity and deprecation

#### Behavior

The legacy `/api/**` scan and monitoring routes now use the same endpoint-resolution
and scan-enabled guard as `/api/v1`. An explicit endpoint ID that does not exist returns
HTTP **404** (JSON `error: not_found`); scan attempts against a disabled endpoint
return HTTP **400** (JSON `error: invalid_request`); missing or malformed input returns
HTTP **400**; oversized multipart requests return HTTP **413**. An unavailable default
endpoint returns HTTP **503**. Unknown job IDs return JSON 404. Error details are not
reflected to clients. Successful legacy scan submission payloads remain unchanged.

The read-only `/api/clamdtop` endpoint validates the requested endpoint ID before
querying the daemon; connectivity failures are still reported using the existing
sanitized, compatible response (`ok: false`). VIEWER output remains the safe
numeric projection introduced in issue #39.

`AuditService` is best effort and records stable outcomes: `QUEUED` after successful
submission and `FAILED` for errors, without storing exception class names or raw paths.
Existing service-side enabled checks remain in place as defense in depth.

Existing Basic account lockout, credential/TLS checks, browser CSRF, token scopes
on `/api/v1`, and rate limits remain unchanged. Do not remove them as part of this fix.

#### Migration and removal

**Deprecated** since 2.1.0-beta2. **Planned removal: 2027-12-31**, no earlier than
a major-version release, subject to final release notes. Legacy routes remain usable
for existing clients until removal. Migrate clients as follows:

| Legacy path | Preferred v1 replacement |
| --- | --- |
| `POST /api/scan/upload` | `POST /api/v1/scans/uploads` (202 Accepted) |
| `POST /api/scan/path` | `POST /api/v1/scans/paths` (202 Accepted) |
| `GET /api/jobs` | `GET /api/v1/jobs?page=0&size=25` (paged) |
| `GET /api/jobs/{id}` | `GET /api/v1/jobs/{id}` |
| `GET /api/clamdtop` | `GET /api/v1/metrics/clamd` (sanitized) |
| `GET /api/endpoints` | `GET /api/v1/endpoints` |
| `GET /api/health` | `GET /api/v1/health/live` (and `/ready`) |

Use HTTPS with scoped Bearer tokens in new integrations. The current legacy machine
clients may continue to use Basic authentication with the existing TLS/CSRF flow.

#### Test and verification

```sh
mvn -B -Dtest=Issue43LegacyApiIntegrationTest,ApiV1ContractIntegrationTest,PathPrivacyIntegrationTest test
python3 scripts/check-issue43-legacy-api.py
```

Check a nonexistent endpoint against `/api/scan/path` and `/api/scan/upload` for
404 `not_found`, a disabled endpoint for 400 `invalid_request`, and a bad job ID
for 404. The tests assert no scan job is queued for these failures, as well as
unchanged v1 endpoint behavior. Full Maven and Docker tests must pass before
closing the issue.
<!-- END: docs/ISSUE43_LEGACY_API_PARITY.md -->

<a id="doc-docs-phase1-api-security"></a>
<!-- BEGIN: docs/PHASE1_API_SECURITY.md -->
### Phase 1: Stable, secure `/api/v1` + scoped API tokens

Current token root/visibility behavior is documented in [Token path scopes](#doc-docs-token-path-scopes) and the [issue #21 validation record](docs/security/token-path-scopes-validation.json). Earlier phase notes retain their original feature scope; forwarding and database defaults below reflect the current safe deployment behavior.

#### Baseline and preservation

Built on `clamv-webui-phase0-clamdtop-terminal-fit-full-source.zip`, **not** the older GitHub `main` source. Preserves Phase 0 pages, sidebar, native PTY ClamdTop, REST monitor (`/rest-monitor/*`, `/api-scan`, `/api-reports`), Discord webhook settings, H2/Postgres support, Dockerfile, Compose, existing database mappings and legacy `/api` route paths. This release does **not** claim completion of proposals #8 or #9; it provides their API/security foundation.

#### Interfaces

OpenAPI 3.0 contract: `src/main/resources/openapi/clamav-v1.yaml`, served at **`GET /api/v1/openapi.yaml`** after authentication with `endpoints:read`. The YAML is a **maintained static contract** rather than annotations synthesized by springdoc; this avoids introducing a new runtime dependency and is an intentional departure from fully auto-generated docs. Keep it updated with endpoint changes.

| Endpoint | Authorization | Behavior |
|---|---|---|
| `GET /api/v1/health/live` | `health:read` or VIEWER+ | Web application liveness (not clamd) |
| `GET /api/v1/health/ready` | `health:read` or VIEWER+ | JDBC connection validity; 503 if unavailable |
| `GET /api/v1/health/clamd?endpointId=` | `health:read` or VIEWER+ | Actual ping, daemon version, DB timestamp/freshness; 503 if unavailable/stale |
| `GET /api/v1/metrics/clamd?endpointId=` | `health:read` or VIEWER+ | Parsed threads/queue only; no raw commands or filenames |
| `GET /api/v1/endpoints` | `endpoints:read` or VIEWER+ | Enabled/disabled endpoint IDs and names, no hostnames |
| `GET /api/v1/jobs?page=&size=&status=&verdict=&endpointId=` | `jobs:read` or OPERATOR+ | Safe paginated DTOs, max 100/page by default |
| `GET /api/v1/jobs/{id}` | `jobs:read` or OPERATOR+ | One job DTO |
| `GET /api/v1/jobs/{id}/progress` | `jobs:read` or OPERATOR+ | Polling state until `completed=true` |
| `POST /api/v1/scans/uploads` | `scan:upload` or OPERATOR+ | Multipart `files` (repeat field) and optional endpointId; HTTP 202 jobIds |
| `POST /api/v1/scans/paths` | `scan:path` or OPERATOR+ | JSON `{ "path": "/scandir/example", "endpointId": 1 }`, HTTP 202 jobId |
| `GET /api/v1/audit` | `audit:read` or ADMIN | Sanitized paginated audit events |
| `GET, POST /api/v1/tokens` / `DELETE /api/v1/tokens/{id}` | ADMIN only | Read public metadata, issue one-time credential, revoke |

#### API token lifecycle

Go to **Administration → API Tokens** in the UI **over HTTPS**. Creation over plain HTTP is rejected. Only ADMIN can issue/revoke. Select least-privileged scopes; set an expiration. The secret is shown exactly once and must be copied immediately. Only SHA-256 hash, a short public prefix and metadata are stored in `api_credentials`. Token revocation takes effect at the next request (validated against the DB each time). No signing key or plaintext token is persisted in your `conf` or source archive.

Example using an already-issued token (shell environment variable or secure secrets manager, **not** a token embedded into the command line):

```bash
export CLAMV_API_TOKEN="$(cat "$HOME/.config/clamv/token")"   # permissions 0600
printf 'header = "Authorization: Bearer %s"\n' "$CLAMV_API_TOKEN" | \
  curl -fsS --config - https://clamav.example.com/api/v1/health/ready
printf 'header = "Authorization: Bearer %s"\n' "$CLAMV_API_TOKEN" | \
  curl -fsS --config - 'https://clamav.example.com/api/v1/jobs?page=0&size=25'
```

`scan:path` tokens **must** have explicit `pathRoots` naming existing absolute directories inside global allowed scan roots. Issuance stores canonical directory paths, including when the supplied or global root is an alias. With nonempty roots, PATH/WATCH history is restricted by recorded canonical target and upload history by this token's ownership. Details, progress, lists, counts and linked audit events enforce the same policy. Blank roots deny path submissions but retain endpoint-wide history reads; blank endpoint restrictions mean any configured endpoint. Existing unresolved alias grants fail closed and should be reissued. See [complete root semantics](#doc-docs-token-path-scopes).

**HTTPS required** for token and HTTP Basic credentials. Direct deployments ignore forwarded headers by default (`none`). For TLS termination, explicitly select `native`, allowlist the actual proxy peers, replace incoming forwarded headers at the proxy and restrict backend access. See [safe proxy deployment](#doc-docs-reverse-proxy-tls). Plain HTTP cannot be upgraded by a client-supplied header. Browser form sessions retain their existing transport behavior.

#### Health truthfulness

* `/api/health` is retained as **legacy compatibility** and is not authoritative for actual ClamD health.
* `/api/v1/health/live` proves only that the HTTP app is responding.
* `/api/v1/health/ready` attempts a real JDBC connection.
* `/api/v1/health/clamd` uses a live ClamD PING and VERSION response, parses the signature database timestamp and compares it to the configured maximum age (168 hours by default). The timestamp from ClamD VERSION lacks an explicit timezone; the default assumption is UTC and can be changed using `API_V1_CLAMD_DATABASE_TIMEZONE`. If it is missing/unparseable, freshness is `UNKNOWN`, **not** `FRESH`. Unreachable/STALE returns HTTP 503, UNKNOWN is surfaced explicitly. A server can be reachable without a provably current database.

#### Security, privacy and audit

* Tokens are generated from `SecureRandom` (32 random bytes), hashed at rest (SHA-256), verified each request against revocation/expiry, and never logged.
* No token has `ROLE_ADMIN`, and bearer credentials cannot mint or revoke other tokens. Management is protected by ADMIN role and session CSRF token, with a browser UI.
* New job response DTOs omit `storedPath`, `quarantinePath`, raw detection/path JSON, raw errors and user private data; endpoint DTOs omit network host/port.
* **Intentional legacy schema hardening:** `GET /api/jobs` and `/api/jobs/{id}` still exist but now serialize safe DTOs rather than JPA entities. Stable core fields `id`, `type`, `status`, `verdict`, timestamps remain; sensitive fields `storedPath`, `quarantinePath`, user info, internal errors, raw detections and absolute target paths are removed. This is a response-schema difference and may require legacy client migration. Upload submission response shapes and route paths remain unchanged.
* Browser, legacy API and v1 submission routes call the same `ScanJobService` and `ScanExecutionService`. New scan audit events use `endpointId`, `jobId`, `transport` (BROWSER/API_SESSION/API_TOKEN/API_BASIC_OR_SESSION/WATCH), `QUEUED`, `FAILED`, then worker `SCAN_RESULT` verdict `OK`, `VIRUS_FOUND` or `ERROR`.
* An in-process limiter covers legacy, browser and v1 scan-submission endpoints, default **30 submissions/minute per IP/credential**. This is not distributed across replica instances. Add a trusted reverse proxy/API gateway limiter for multi-node/high-risk internet deployment. Rejections return HTTP 429.
* Error DTOs use generic codes/messages and do not expose exception strings or server paths. API audit DTOs omit raw details, IP addresses and user agents.

#### Configuration / upgrades

The current server uses Flyway migrations followed by Hibernate schema validation. Follow the existing [upgrade instructions](#doc-docs-update-and-verify), including the documented v1 baseline procedure when applicable. Issue #21 adds no migration or database column. Keep the existing database, conf/data and keys. The external REST monitor remains separate from the local v1 API.

| Spring property | Default | Environment variable |
|---|---|---|
| `api.v1.scan-rate-limit-per-minute` | 30 | `API_V1_SCAN_RATE_LIMIT_PER_MINUTE` |
| `api.v1.max-page-size` | 100 | `API_V1_MAX_PAGE_SIZE` |
| `api.v1.clamd.max-database-age-hours` | 168 | `API_V1_CLAMD_MAX_DATABASE_AGE_HOURS` |
| `api.v1.clamd.database-timezone` | UTC | `API_V1_CLAMD_DATABASE_TIMEZONE` |
| `server.forward-headers-strategy` | none | `SERVER_FORWARD_HEADERS_STRATEGY` (safe proxy mode is explicit `native` plus a peer allowlist) |

#### Verification and limitations

Automated Java tests cover token issuance/revocation, HTTPS, scoped reads/writes, CSRF, DTO redaction and root privacy. Current executed results and limitations are in [Validation](#doc-validation) and [the issue #21 report](docs/security/token-path-scopes-validation.json). The original Phase 1 edition had only static validation; later scoped reports supersede that limitation without claiming local Docker execution. Build on a Docker-enabled test host with:

```bash
docker compose build --no-cache clamav-web-client
docker compose up -d --no-build
docker compose logs -f clamav-web-client
```

Then validate role matrix, token rotation/revocation, 401/403, upload and path scans, job progress, `SCAN_RESULT` audit parity for clean/infected/error, database readiness vs daemon availability, ClamdTop terminal, existing REST API integration and Discord. Do not remove legacy routes until CLI/MCP callers have migrated.

#### Bounded submission and login throttling (issue #23)

Scan attempts now use authenticated token/account identity across client IPs and
header spellings, with an IP fallback for anonymous requests. Browser and Basic
scans share the local account budget. Invalid credentials rejected before the
scan filter allocate no scan bucket. Both stores have configurable 10,000-entry
capacities and indexed TTL cleanup. At capacity, new keys are throttled while
active budgets remain intact. See [settings, overload behavior and tests](#doc-docs-bounded-limiters).

#### Scan target existence privacy (issue #24)

Global lexical containment is checked before resolving untrusted targets, followed
by canonical containment to reject escapes. Restricted Bearer path denials are
uniform 403 responses for missing and forbidden targets, closing the cross-root
existence oracle. Browser/legacy/v1 session errors remain generic. See
[configured aliases, response semantics and verification](#doc-docs-scan-path-privacy).
<!-- END: docs/PHASE1_API_SECURITY.md -->

<a id="doc-docs-webhook-resilience"></a>
<!-- BEGIN: docs/WEBHOOK_RESILIENCE.md -->
### Webhook delivery resilience and address policy — issue #12

Direct scan notifications run on a dedicated bounded executor. Slow or failed
receivers cannot occupy the scan execution workers or change a completed scan's
result. All defaults below are part of the application source and are included
by a normal build:

```bash
docker build --pull -t clamav-web-client:2.1.1-local .
```

No helper script or build flag is required. The archive also retains issue
#10's non-root runtime, issue #11's default forwarded HTTPS support, and the
previous dependency/security fixes.

#### Enable notifications in the UI

Open **Admin → Settings → Webhook notifications**, select **Enabled**, paste a
receiver URL and save. The URL remains write-only: a blank replacement retains
the saved URL, and the Remove checkbox deletes it and disables delivery.
Only administrators can change the URL; existing CSRF protections remain.

The panel shows the configured connection/response timeouts and whether server
policy permits internal receivers. Hostname DNS is checked during actual
delivery, not while saving the settings form. A hostname that later resolves
to a prohibited address is not contacted. Numeric private/metadata destinations
are also rejected when saving or re-enabling them.

Generic receivers retain the existing JSON fields, including nullable scan
outcome fields. Discord keeps its adapted message, disabled mentions and HTTPS
requirement. Payloads can contain target paths, submitter names, signatures,
errors and quarantine paths, so choose receivers accordingly. These settings
apply to managed scans submitted through the Web UI/API/watcher. Webhooks on a
separate external REST scanner remain controlled by that scanner.

#### Built-in defaults and deployment controls

| Environment variable | Spring property (`clamav.webhook.` prefix) | Default | Purpose |
|---|---|---|---|
| `CLAMAV_WEBHOOK_CONNECT_TIMEOUT` | `connect-timeout` | `5s` | TCP connection and connection-pool acquisition bounds |
| `CLAMAV_WEBHOOK_READ_TIMEOUT` | `read-timeout` | `10s` | Socket/response timeout |
| `CLAMAV_WEBHOOK_DNS_TIMEOUT` | `dns-timeout` | `5s` | Maximum wait for a DNS answer |
| `CLAMAV_WEBHOOK_DELIVERY_TIMEOUT` | `delivery-timeout` | `20s` | Cancels an active delivery, including long or trickling responses |
| `CLAMAV_WEBHOOK_WORKERS` | `workers` | `2` | Dedicated webhook worker count, independent of `app.concurrentScans` |
| `CLAMAV_WEBHOOK_QUEUE_CAPACITY` | `queue-capacity` | `100` | Maximum pending notifications, excluding active deliveries |
| `CLAMAV_WEBHOOK_ALLOW_PRIVATE_ADDRESSES` | `allow-private-addresses` | `false` | Explicit operator opt-in for internal receiver addresses |

Durations must be from 1 millisecond to 5 minutes. DNS timeout must not exceed
the delivery timeout. Worker count is limited to 1–8 and queue capacity to
1–1000. Invalid values fail application startup instead of enabling infinite
timeouts or an unbounded executor.

These are **server deployment settings**, loaded at startup. They do not belong
in encrypted Configuration Center storage (`conf/configuration-center.properties` with its key), which stores the URL and other secret `app.webhook.*` fields
enable/URL settings. Recreate the UI container after changing deployment values.
The settings form cannot override server address policy.

#### Internal receiver example

Public webhooks work with the defaults. To deliberately notify a private LAN
receiver, add the following to the existing Web UI Compose service:

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_WEBHOOK_ALLOW_PRIVATE_ADDRESSES: "true"
      CLAMAV_WEBHOOK_CONNECT_TIMEOUT: "5s"
      CLAMAV_WEBHOOK_READ_TIMEOUT: "10s"
      CLAMAV_WEBHOOK_DNS_TIMEOUT: "5s"
      CLAMAV_WEBHOOK_DELIVERY_TIMEOUT: "20s"
      CLAMAV_WEBHOOK_WORKERS: "2"
      CLAMAV_WEBHOOK_QUEUE_CAPACITY: "100"
```

Keep the service's existing image, database configuration, ports and volumes.
Then recreate that service and save its internal receiver URL in Admin Settings:

```bash
docker compose up -d --no-deps --no-build --force-recreate clamav-web-client
```

The repository's root Compose and standalone/remote examples also interpolate
these variables from `.env`. An explicit override example is provided in
[`examples/compose/webhook-policy.override.yaml`](examples/compose/webhook-policy.override.yaml).
For Kubernetes, use the same environment names in the application container.

#### Address and protocol safeguards

- Default policy rejects loopback, private IPv4, IPv6 unique-local/site-local,
  shared-address space and special/non-routable ranges. Abbreviated IPv4,
  IPv4-mapped IPv6 and mixed public/private DNS answers are checked too.
- Internal opt-in permits private/shared/loopback receivers. Unspecified,
  link-local, multicast, reserved and listed cloud metadata/platform addresses
  remain denied, including `169.254.169.254`, `169.254.170.2`, `fd00:ec2::254`,
  `100.100.100.200` and `168.63.129.16`.
- The custom resolver validates every DNS address that a new connection might
  use and passes those resolved addresses directly to the HTTP connection
  manager. It does not validate once and then perform an unchecked DNS lookup.
  DNS threads and their queue are bounded even if an OS lookup ignores interruption.
- HTTP redirects and automatic retries are disabled. A 3xx response is a failed
  delivery, so receiver credentials/payloads cannot be redirected elsewhere.
  TLS uses normal certificate/hostname verification. Cookies are disabled.
  No HTTP proxy is configured by the webhook client.
- Response bodies are not buffered or drained; only a 2xx status counts as an
  accepted notification. Logs omit receiver URLs, tokens, payloads, response
  bodies and exception messages.

Use network egress policy as an additional boundary; application address policy
cannot identify every custom metadata service or unusual infrastructure route.
Private receiver opt-in deliberately permits communication with internal services.

#### HTTP dependency security

The dedicated transport uses Apache HttpClient **5.6.5** and HttpCore
**5.4.4**, explicitly overriding the older Spring Boot defaults. These versions
include the fixes for CVE-2026-64607 (connection release on decoding failure),
CVE-2026-54399 (HTTP/1 header parser resource use) and CVE-2026-54428 (HTTP/2
header decoder resource use). The refreshed advisory scan also required the
MariaDB JDBC maintenance update **3.5.10 → 3.5.11**, covering CVE-2026-119210,
CVE-2026-119276, CVE-2026-119280 and CVE-2026-119281. It remains on the 3.5
line. These version comparisons refer to the October 2026 webhook update.

References: [Apache security advisories](https://hc.apache.org/security.html),
[MariaDB 3.5.11 release](https://github.com/mariadb-corporation/mariadb-connector-j/releases/tag/3.5.11)
and [MariaDB maintenance compatibility](https://mariadb.com/resources/blog/whats-new-in-mariadb-connector-j-4-0/).

[`security/webhook-runtime-dependencies.json`](docs/security/webhook-runtime-dependencies.json)
records the runtime dependencies and advisory checks from 31 October 2026.
For the current checkout, run `mvn dependency:list -DincludeScope=runtime`
and compare the result with the libraries in the built JAR.
The [CycloneDX inventory](docs/security/runtime.cdx.json) covers the current
Maven runtime dependencies. Regenerate it after dependency changes and review
the result against the packaged JAR before committing.

```bash
mvn org.cyclonedx:cyclonedx-maven-plugin:2.9.1:makeBom \
  -DincludeTestScope=false -DincludeProvidedScope=false -DincludeSystemScope=false \
  -DincludeRuntimeScope=true -DincludeCompileScope=true -DoutputFormat=json \
  -DoutputName=runtime.cdx
cp target/runtime.cdx.json docs/security/runtime.cdx.json
```

The previous [OSV report](docs/security/osv-runtime-check.json) covers the
156 components from the earlier security revision. Consult the current CI
dependency and container scans for findings on the current checkout.

#### Queue, shutdown and failure behavior

Notifications contain an immutable JSON snapshot made before dispatch; delivery
threads never load the scan's JPA entities. Network work runs only on named
`webhook-notify-*` workers. The queue uses immediate rejection rather than a
caller-runs policy. If full or shutting down, the new notification is dropped
with a sanitized warning, while scanning and saved results continue.

Delivery is **best effort and in memory**. There is no durable outbox, automatic
retry/backoff, delivery-history UI or guaranteed ordering with multiple workers.
Process shutdown can discard queued notifications. A receiver accepting a 2xx
response does not prove it has durably processed the event. Executor, resolver,
HTTP client and deadline timer resources are closed during application shutdown.

#### Verification and troubleshooting

Follow [Update and verify](#doc-docs-update-and-verify-4-verify-webhook-notifications)
for manual receiver/address checks and the command for the 82 focused webhook
tests. The address policy applies only to outbound webhook destinations; it
does not prevent private-IP access to the Web UI or private ClamD/SQL connections.

Tests cover hanging receivers, response timeouts, total cancellation, queue
saturation, caller isolation, payload snapshots, URL secrecy, redirects,
metadata addresses, mixed DNS answers, DNS changes and server-only internal
opt-in. Existing Discord, null-field payload, UI permission/CSRF, non-root and
proxy TLS behavior is retained. Results are in
[`security/webhook-resilience-validation.json`](docs/security/webhook-resilience-validation.json).

For a missing notification, inspect sanitized application warnings, confirm the
saved URL and server address policy, verify receiver reachability from the
container and check its response status. Increasing scan worker count does not
fix an unavailable receiver. If queue capacity is exhausted, fix receiver
latency/availability or intentionally tune webhook workers/queue separately.


#### Issue #39 signing and privacy

Webhook delivery now requires a Configuration Center signing key (≥32 UTF-8 bytes) and adds `X-Signature: sha256=<hex HMAC-SHA256(raw JSON body)>`. Destination URLs are preserved on upgrade; unsigned delivery is disabled until a key is configured. Targets, quarantine paths, error text, endpoint names and usernames are excluded by default. JSON `foundViruses` is a structured JSON object, with scan path keys replaced by `item-N`. Use Configuration Center → Notifications → Webhook notifications to opt into sensitive fields. See [Issue #39 — Viewer privacy and authenticated webhooks](#doc-docs-issue39-viewer-webhook-security).
<!-- END: docs/WEBHOOK_RESILIENCE.md -->

[Back to contents](#contents)

<a id="topic-monitoring-and-performance"></a>

## Monitoring and performance

- [Prometheus / Grafana metric contract (issue #7)](#doc-docs-prometheus-grafana-metrics)
- [Phase 4 — Operations: Prometheus, Grafana and ClamD configuration observer](#doc-docs-phase4-operations)
- [Issue #38 — Native clamdtop subprocess isolation and monitor resource limits](#doc-docs-issue38-native-clamdtop-security)
- [Issue #31 — Shared ClamD metrics snapshot and visibility-aware UI polling](#doc-docs-issue-31-clamdtop-polling)
- [Issue #32 — Bounded and cached external REST monitoring](#doc-docs-issue-32-rest-monitor-performance)
- [Issue #33 — Configuration polling and ClamAV client reuse (v2.1.0beta2)](#doc-docs-issue-33-configuration-poll-performance)
- [Issue #35 — bounded Prometheus labels and canonical completion metrics](#doc-docs-issue-35-metric-cardinality)

<a id="doc-docs-prometheus-grafana-metrics"></a>
<!-- BEGIN: docs/PROMETHEUS_GRAFANA_METRICS.md -->
### Prometheus / Grafana metric contract (issue #7)

> **Current v2.1.1 configuration:** global application fields are edited only in Configuration Center. Former Settings/Authentication bookmarks redirect there; old provider, metrics and observer write routes are retired. Use Test connection, Review changes and Apply; restart provider changes when indicated. Diagnostic/client pages remain read-only. Earlier form behavior described below is historical. See [the consolidation audit](#doc-docs-configuration-consolidation) and [current setup](#doc-docs-configuration-center).

This guide applies to application v2.1.1. The existing LDAP/OIDC changes, database setup and
mounted configuration/data remain compatible. No database migration is required.

#### Public metrics

| Prometheus name | Kind | Labels / meaning |
|---|---|---|
| `clamav_scans_total` | Counter | `type="upload|path|watch"`, `verdict="ok|virus_found|error"`; completed scan jobs |
| `clamav_scan_duration_seconds` | Histogram family | `type="upload|path|watch"`; `_bucket`, `_count`, `_sum` and `_max` series; execution time excluding queue time |
| `clamav_viruses_detected_total` | Counter | `signature="...|other|unknown"`; at most 100 exact names by default, plus two fixed buckets; unique file/signature detections from completed positive jobs |
| `clamav_queue_items` | Gauge | ClamD queued items from native STATS |
| `clamav_threads_live` | Gauge | Live ClamD threads |
| `clamav_threads_idle` | Gauge | Idle ClamD threads |
| `clamav_threads_busy` | Gauge | Busy ClamD threads (`live - idle`) |
| `clamav_pools_used_bytes` | Gauge | Used pool memory from the STATS `MEMSTATS` line |
| `clamav_pools_total_bytes` | Gauge | Total pool memory from the STATS `MEMSTATS` line |
| `clamav_database_version` | Gauge | Numeric signature database version from VERSION |
| `clamav_database_timestamp` | Gauge | Signature database timestamp as Unix seconds |

Daemon gauges also have a fixed `slot` label (`0`–`11`). Prometheus supplies its
normal `job` and `instance` labels. The dashboard filters all three independently.
Map a slot to the current endpoint under Admin → Configuration. Slots follow the
ordered enabled endpoints and are not permanent identities across reconfiguration.

`clamav_threads_max` supports thread-saturation queries. `clamav_database_age`
provides age in seconds. Existing worker, queued/running job and endpoint
availability/staleness metrics remain available.

#### Counting and telemetry semantics

- Each completed job increments the scan counter once at the shared completion
  boundary, regardless of how many files or signatures it contains.
- Each unique file/signature pair increments its signature counter. The same
  signature in two files counts twice. Duplicate signature entries for one file
  count once. Only stored result values become labels; file keys, usernames and
  job IDs are not exported as labels.
- Up to 100 distinct exact signature names are admitted per application process by default; excess names and names over 160 characters are counted in `signature="other"`. `unknown` and `other` are fixed, pre-registered buckets, separate from the configured exact-name capacity. The first admitted names stay until restart (no LRU churn); this is a bounded first-seen set, not a top-N frequency ranking. Configure `clamav.metrics.signatures.max-distinct` in Configuration Center (1–500, restart required; Compose `CLAMAV_METRICS_SIGNATURES_MAX_DISTINCT` overrides). Full signatures remain in scan details/API.
- A positive job without readable signature metadata increments
  `signature="unknown"` once. Clean and failed jobs do not increment detection
  counters. The zero-valued `unknown` series is initialized at startup.
- Scan execution duration histograms extend to **24 hours**, including explicit 1h, 6h, 12h and 24h buckets to cover the configured maximum scan timeout (instead of the previous 5-minute bound).
- All nine normal scan type/verdict combinations and three duration histograms
  start at zero. Counters reset on process restart. Prometheus stores historical
  samples; existing database jobs are not replayed into counters.
- Native `QUEUE: N items` is accepted. A missing queue capacity remains unknown.
  Repeated pool sections contribute to aggregate thread and queue counts.
- ClamD prints its `M` memory suffix using 1024 × 1024 bytes. Reported values are
  converted to bytes and rounded to whole bytes; precision remains limited by
  ClamD's rounded source values. Missing/invalid memory stays NaN, not zero.
- `api.v1.clamd.database-timezone` (default UTC) must match the timezone used in
  ClamD's VERSION timestamp. Invalid timestamps remain NaN. An unreachable daemon
  clears its numeric sample and reports unavailable/stale.

#### Enable scraping

Keep the existing deployment configuration and supply
`CLAMAV_METRICS_SCRAPE_TOKEN` with at least 24 characters. Requests to
`GET /actuator/prometheus` require `Authorization: Bearer YOUR_TOKEN`. Missing or
incorrect tokens return 403, including requests with an administrator session.
Valid requests return Prometheus exposition text.

Use `dashboards/prometheus.yml.example` to configure your target and token file.
Optional management-port setup is described in [Phase 4 — Operations: Prometheus, Grafana and ClamD configuration observer](#doc-docs-phase4-operations).

#### Grafana dashboard and alerts

Import `dashboards/grafana-clamav-webui.json` and select the Prometheus datasource.
The dashboard includes 18 panels and job/instance/slot filters, covering:

- Scan rate and verdict distribution, plus execution-duration p95.
- Virus detection timeline and a table of the top 25 detected signatures.
- Daemon queue count, separate live/idle/busy/max thread series and saturation.
- Used/total pool memory in bytes.
- Signature database version, timestamp and a freshness indicator.
- Application queue/worker state, scan failures and daemon availability/staleness.

The detection timeline counts malware-positive jobs within each rate interval.
The signature table shows cumulative per-file/per-signature counts since the
selected application processes started; its description states this explicitly.
Freshness uses green below 24 hours, amber from 24 hours and red from 168 hours.
Multiple thread/job series use separate targets, so a set-union query cannot hide
the second series. Unconfigured endpoint slots are excluded from daemon panels.

`dashboards/clamav-alerts.yml` uses the canonical metric names for detections,
queue depth, daemon threads, memory spikes and database freshness. Its thresholds
are examples to tune for the intended workload; queue alerts do not require a
nonexistent queue-capacity value.

#### Compatibility

| Previous name / labels | Current behaviour |
|---|---|
| `clamav_scan_completed_total` with uppercase type/verdict | **Retired in issue #35** to avoid counting each completion twice. Replace any custom queries with canonical `clamav_scans_total` (lowercase `type` and `verdict`). |
| `clamav_scan_detections_total` | Retained as a count of malware-positive jobs; the new signature counter counts file/signature pairs |
| `clamav_scan_duration_seconds` with uppercase type/verdict | Now uses lowercase `type` only; update any custom queries selecting uppercase values or `verdict` |
| `clamav_clamd_queue_items`, `clamav_clamd_threads_*`, `clamav_clamd_database_version` / `_age` | Retained as aliases to the same daemon sample |
| `clamav_clamd_queue_max` | Retained, but NaN when the native response does not report capacity |

Use the canonical `clamav_scans_total` for completion counts, and do not add `clamav_scan_detections_total` to it: the latter counts the subset of malware-positive jobs.
The distinct exact-signature meter budget is fixed for the process lifetime, so 10,000 different signatures cannot produce more than the configured number plus `other` and `unknown`.

#### References and validation

- [ClamD native STATS formatting](https://github.com/Cisco-Talos/clamav/blob/main/clamd/thrmgr.c)
- [Micrometer Prometheus timers and naming](https://docs.micrometer.io/micrometer/reference/implementations/prometheus.html)
- [Completed validation and runtime limits](#doc-docs-metrics-validation)
<!-- END: docs/PROMETHEUS_GRAFANA_METRICS.md -->

<a id="doc-docs-phase4-operations"></a>
<!-- BEGIN: docs/PHASE4_OPERATIONS.md -->
### Phase 4 — Operations: Prometheus, Grafana and ClamD configuration observer

#### Baseline and version

The current application release is **v2.1.1**, retaining the seven Phase 4 roadmap items. This operations guide does not claim production validation. No database migration is necessary. Previous settings and mounted `./data` / `./conf` are preserved.

#### Scope

- UI: fixes clipped language menu, consistent sidebar icon/width/alignment, API Reports below API Scan; Configuration added under Administration. No existing UI features removed.
- Scan metrics: completed jobs counted **once at ScanExecutionService's common terminal completion boundary**, using `clamav_scans_total` with lowercase `type` and `verdict` labels. Timer histograms record execution time with lowercase `type`, excluding time spent in QUEUED state. `clamav_viruses_detected_total{signature="..."}` counts unique file/signature detections from stored results; file paths never become labels. The legacy aggregate completion/detection counters remain available. See [Prometheus / Grafana metric contract (issue #7)](#doc-docs-prometheus-grafana-metrics) for the full public contract and compatibility details.
- Current `QUEUED`/`RUNNING` job gauges query the database every 15s; worker utilization from the ThreadPoolExecutor. A DB outage reports `clamav_scan_database_available 0` and `-1` for unavailable job counts; do not interpret -1 as a valid count.
- ClamdTop snapshots: one polling service (default 30s) samples at most 12 enabled endpoints and uses **fixed slot labels `0..11`**. Canonical gauges export queue depth, live/idle/busy/max threads, pool memory in bytes and signature database version/timestamp/age. Native `QUEUE: 0 items` is supported without inventing a queue capacity; repeated pool sections are aggregated. Unavailable snapshots have **NaN numeric values** and `available=0`, `stale=1`. Missing memory or timestamp fields remain unknown. Slot-to-endpoint mapping appears in Administration → Configuration. Filepaths, users, job IDs and endpoint names do not enter metric labels; engine signatures appear only on the dedicated detection counter.
- Config observation and synchronization: explicitly mounted `clamd.conf` / `freshclam.conf`, comments and quoting support, repeated options and bounded includes, secret redaction. An explicit clamd path enables synchronization of the endpoint named `default` and its scan policy; set `CLAMAV_CONFIG_DISCOVERY_ENABLED=false` for inspection only. File updates do **not** reload ClamD or change allowed roots. The configuration page shows sampled VERSION/STATS beside desired file values and the effective client policy. See [Mounted ClamAV configuration synchronization — v2.1.1](#doc-docs-daemon-configuration-sync).

#### Secure metrics (must configure before scraping)

**Metrics access is denied unless a bearer token of at least 24 characters is configured.** The `/actuator/prometheus` gate is separate from browser sessions and normal API tokens. Other actuator paths require Admin.

For **Docker Compose** in the ClamAV service, merge these settings into your **existing** environment and ports; do not replace the PostgreSQL/LDAP/NGINX configuration:

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_METRICS_SCRAPE_TOKEN: "REPLACE_WITH_A_RANDOM_32+_CHARACTER_SECRET"
      MANAGEMENT_SERVER_PORT: "9091"
      MANAGEMENT_SERVER_ADDRESS: "0.0.0.0"
    ports:
      - "8081:8080"
      - "127.0.0.1:9091:9091" # host-loopback only; a containerized Prometheus needs a trusted internal network instead
```

For a containerized Prometheus attached to the same isolated Compose network, **do not publish management port 9091 on the host**; scrape `clamav-web-client:9091` from that network instead, with firewall/segment controls. Update `dashboards/prometheus.yml.example` target accordingly. Store the token as an injected secret, not in Git or a broadly readable Compose file. Set TLS between Prometheus and the listener if it travels outside an isolated trusted network.

Generate a token on the host with `openssl rand -hex 32` and ensure its content matches the contents of `/etc/prometheus/secrets/clamav_metrics_token` used by your Prometheus instance. Restrict permissions.

Verify that unauthenticated requests return HTTP 403, and a valid token returns Prometheus text:

```bash
curl -i http://127.0.0.1:9091/actuator/prometheus
curl -i -H "Authorization: Bearer YOUR_TOKEN" http://127.0.0.1:9091/actuator/prometheus
```

`management.server.port` creates a separate management context. **Validate the 403/200 behavior after deployment; this implementation has not been live-tested on your JVM.** Never expose management 9091 on a public address without its token gate and trusted network restriction.

#### Optional config mounts

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_CONFIG_PATH: "/app/config-observer/clamd.conf"
      FRESHCLAM_CONFIG_PATH: "/app/config-observer/freshclam.conf"
      CLAMAV_CONFIG_DISCOVERY_ENABLED: "true" # false = inspection only
    volumes:
      - ./clamd-config:/app/config-observer:ro
```

Bind mount the directory containing config includes. Parser refuses include paths resolving outside that directory (and limits total include files), so it cannot recursively read unrelated host locations. It reports unreadable files and does not expose secret-like directives. **The `CLAMAV_CONFIG_PATH` and `FRESHCLAM_CONFIG_PATH` must be explicit:** no mount means disabled.

Connection precedence: explicit `CLAMAV_HOST`/`CLAMAV_PORT` prevents file-driven connection changes; otherwise mounted configuration creates or updates the endpoint named `default`, including an existing record. Other named endpoints and the default endpoint's enabled/disabled state are preserved. `LocalSocket` takes priority over TCP: mount it at the same absolute path in the web container. Wildcard TCP bind addresses map to loopback, appropriate to a shared host or pod network. For separate container networks, use an explicit reachable `CLAMAV_HOST` override. The mounted daemon policy still restricts the default endpoint.

The poll defaults to 30 seconds (`CLAMAV_CONFIG_POLL_MS`); included files are re-read too. Invalid or incomplete updates retain the last valid configuration in memory and show a warning. If no valid configuration has been observed, scans through the managed default endpoint are paused. Application upload limits remain ceilings; daemon StreamMaxLength/MaxScanSize/MaxFileSize can lower them. ExcludePath applies to path/watch targets, stored upload paths and recursive child files. No settings file or database schema change is required.

For remote ClamD configurations, keep config mounts disabled if there is no shared config; metrics still work against the configured ClamD TCP endpoint.

#### Grafana, scraping, alerting

- Import `dashboards/grafana-clamav-webui.json` and select your Prometheus datasource.
- Apply `dashboards/clamav-alerts.yml` to Prometheus rule files, then reload Prometheus.
- Configure scraping from `dashboards/prometheus.yml.example`; protect token-file read permissions and restrict metrics network traffic.
- Alert thresholds in the example are defaults: signatures > 7d; daemon unavailable > 3min; queue > 10 items for 5min; thread saturation >= 90% for 5min; pool memory above 150% of its one-hour average for 10min; any malware-positive scan in the last 5min. Tune these examples for your workload.
- Scan counters and duration histograms are initialized to zero before the first scan. Daemon gauges remain unknown until a successful sample. Counter values reset on service restart (Prometheus `increase` handles resets); detailed incident history remains in DB and is not replayed into counters.
- Grafana label `slot` identifies an ephemeral ordered endpoint slot; consult Admin → Configuration to map it to the current endpoint name.

#### Validation matrix

| Check | Expected |
|---|---|
| Missing metrics token | 403 for `/actuator/prometheus` |
| Valid token | 200 in Prometheus format |
| Viewer browser session | No access to Admin → Configuration |
| Admin browser session | Read-only observer visible |
| No config mounts | NOT_MOUNTED, no file guessing |
| Changed config file | Updated view after next 30s poll, no daemon reload |
| Missing/invalid included file | Notice; no expansion beyond mounted root |
| One completed scan | One `clamav_scans_total` increment with lowercase labels |
| Positive scan with known signatures | One per-file/per-signature counter increment; no file path labels |
| Native `QUEUE: 0 items` | Zero queue count; no fabricated queue capacity |
| ClamD unreachable | `available=0`, `stale=1`, numeric stats unknown |
| Existing default DB ClamD endpoint | Connection updated when synchronization is enabled and no explicit host/port override exists |
| Other named ClamD endpoints | Unchanged by file synchronization |
| Invalid config update | Last valid policy retained; warning shown |
| Unix LocalSocket | Used for health, telemetry, INSTREAM, path scans and native ClamdTop |
| Scan roots | Unchanged by ExcludePath or limits in a config file |

Compilation, regression tests, Prometheus exposition and protected MVC endpoint checks are recorded in [Metrics validation](#doc-docs-metrics-validation). Deployed ClamD/Prometheus/Grafana and Docker acceptance remain separate from those checks. Run the matrix above on the intended installation.
<!-- END: docs/PHASE4_OPERATIONS.md -->

<a id="doc-docs-issue38-native-clamdtop-security"></a>
<!-- BEGIN: docs/ISSUE38_NATIVE_CLAMDTOP_SECURITY.md -->
### Issue #38 — Native clamdtop subprocess isolation and monitor resource limits

**Change status:** Implemented in the source candidate, not a published image/release. Runtime verification on a JDK 21 + Maven + Linux/Docker machine is required before closing the issue.

#### Risk and remediation

- The only registered terminal is `NativeClamdtopWebSocket` on `/ws/clamdtop` and continues to use the existing authenticated `SessionWebSocketGuard`. The unused older `NativeClamdtopWebSocketHandler` component has been deleted to avoid maintaining a second process launcher.
- `newClamdtopProcessBuilder` clears the entire inherited parent environment **before** introducing four fixed settings: `TERM=xterm-256color`, `COLUMNS=<bounded terminal width>`, `LINES=<bounded terminal height>`, and `PATH=/usr/bin:/bin`. No `CLAMAV_*`, LDAP/OIDC secrets, Java options, or arbitrary inherited keys are copied. A test changes the command to `/usr/bin/env` and checks a real child process against the exact whitelist.
- A single in-process `ClamdtopSessionBudget` synchronizes admissions, so its global cap **8** and **per-authenticated-user cap 2** are atomic even under parallel upgrades. All browser tabs belonging to the same username share the per-user quota; a different user still has room while a single user has two processes.
- Reservations are taken before native process creation. On connection refusal, endpoint failure, process startup failure, WebSocket close, session revocation, PTY exit, idle timeout, and JVM shutdown, cleanup stops the `script` parent and any clamdtop descendants and releases the reservation **once**.
- The browser issues JSON `{ "type": "heartbeat" }` every 30 seconds **only while the page is visible**. The server refreshes activity on heartbeats or valid terminal input, not on ClamD's periodic output, so abandoned/hidden terminals expire. A scheduler reaps expired sessions every 30 seconds. Default inactivity limit **180 seconds**.
- The native monitor remains read-only apart from its existing normal ncurses keyboard controls; the server still chooses the configured endpoint and safely quotes the connection spec.

#### Configuration Center (GUI)

Open **Administration → Configuration Center → Monitoring → Native ClamdTop sessions**.
Set **Native ClamdTop idle timeout (seconds)** to an integer from **1 to 86400** (default **180**), select **Review changes → Apply**, and **restart the Web UI**. Values are persisted in the existing Configuration Center store under `conf` and take effect when the WebSocket handler is reconstructed at application startup. No Compose setting is needed if the GUI manages this value.

The section remains accessible when **Prometheus & Grafana** is disabled: native sessions do not depend on metrics scraping. This setting changes only the inactivity threshold; the **2 per user / 8 global** process caps and **30-second** reaper cadence remain fixed. Prefer **90 seconds or longer** for reliable visible-tab heartbeat operation. Do not confuse this setting with the separate ClamdTop **snapshot cache TTL**.

If the Compose service supplies `CLAMAV_CLAMDTOP_IDLE_TIMEOUT_SECONDS`, Configuration Center shows the effective deployment value and marks the field **read-only**. Remove the variable and **recreate** the container to return control to the GUI. An older saved value may then take effect. The environment value overrides the saved GUI value without deleting it.

#### Deployment configuration

`application.properties`:

```properties
clamav.clamdtop.idle-timeout-seconds=${CLAMAV_CLAMDTOP_IDLE_TIMEOUT_SECONDS:180}
```

Optional Compose override under `clamav-web-client.environment` (not needed when configured in the GUI):

```yaml
CLAMAV_CLAMDTOP_IDLE_TIMEOUT_SECONDS: "180"
```

The inactivity interval accepts 1–86400 seconds. Use at least 90 seconds for browser timer throttling and network delays; the default is 180. The quotas are intentionally fixed at 8 global / 2 per user for the beta release. The server-side idle timer applies **per WebSocket** and is independent from the login session idle timeout. After a hidden tab has expired, click **Connect** to start a new monitor.

#### Verification

```sh
python3 scripts/check-issue38-clamdtop-security.py
node --check src/main/resources/static/js/native-clamdtop.js
mvn -B '-Dtest=ClamdtopSessionBudgetTest,Issue38NativeClamdtopSecurityTest,NativeClamdtopConnectionTest' test
mvn -B verify
docker build --pull -t clamav-web-client:issue38 .
```

Manual interactive smoke test with a configured ClamD endpoint:

1. Sign in as one VIEWER and open `/clamdtop` in two browser tabs; both must connect. Open a third tab under **the same account**: the server must reject it with a per-user-cap message and must not start a third process.
2. Sign in as a different account in a separate browser profile and connect. This must work while the first account uses its full allowance.
3. Disconnect or close one of the first account's tabs. Reconnect its third tab; the freed slot must be immediately available.
4. Keep a visible tab connected for longer than three minutes without typing; heartbeats must keep it alive. Leave a tab hidden for longer than three minutes plus up to 30 seconds reaper delay: it must be closed and its slot available to other users.
5. Revoke a login session or stop the container gracefully: its monitor process and descendants must terminate.
6. With permission to inspect your test container, check the `/proc/<pid>/environ` of the spawned `script` process. It must not contain `CLAMAV_AUTH_SETTINGS_KEY`, REST tokens, LDAP bind passwords, or OIDC client secrets. The command's environment is intentionally limited to the four documented keys.

##### Compatibility and limitations

- No changes to the HTTP ClamdTop `/api/clamdtop` snapshots, ClamD metrics, endpoints, scan jobs, database, WebSocket URL, permission roles, reverse-proxy configuration, or H2/PostgreSQL/MySQL/MariaDB support.
- `TERMINFO` overrides from the legacy, unused handler are not needed: the issue #37 image supplies `ncurses-term` on the default system search path.
- Capacities are **per Web UI JVM instance**, not a distributed cluster-wide budget. Do not present them as a multi-replica global limit; production multi-node capacity enforcement requires a shared coordinator or per-node ingress constraints.
- A deliberately connected user can maintain up to two native processes indefinitely while their page is visible; the limit prevents that user from exhausting all eight. Idle expiry is not a hard total session duration.
- Source-only checks do not prove the live child environment, browser timer behavior, or image startup. Confirm the Maven tests and manual smoke test before closing GitHub issue #38.
<!-- END: docs/ISSUE38_NATIVE_CLAMDTOP_SECURITY.md -->

<a id="doc-docs-issue-31-clamdtop-polling"></a>
<!-- BEGIN: docs/ISSUE_31_CLAMDTOP_POLLING.md -->
### Issue #31 — Shared ClamD metrics snapshot and visibility-aware UI polling

#### Scope

`ClamdTopService.snapshot()` is now the shared snapshot cache for `/api/clamdtop`,
`/api/v1/metrics/clamd`, and the scheduled `ClamdMetricsCollector`.
The two HTTP endpoints **retain their existing authentication, API-token endpoint scope and output redaction rules**;
the raw daemon STATS output is never added to the v1 metrics response.
The `checkedAt` field reflects the actual cached observation timestamp, not the HTTP response time.

- Cache key includes the selected endpoint ID, connection address, platform, port, name, and enabled state. Changing
  endpoint configuration therefore invalidates the old key without forcing a restart.
- Cache TTL is **2 seconds** by default, bounded to 1–3 seconds via
  `CLAMAV_CLAMDTOP_CACHE_TTL_MS` (`clamav.metrics.clamdtop-cache-ttl-ms`). The property is read at startup.
  The same setting is now in **Administration → Configuration Center → Monitoring → Prometheus & Grafana** as
  **ClamdTop snapshot cache TTL (ms)**. Values are validated from 1000 to 3000 milliseconds. The field is marked
  **restart required** because the cache interval is captured when `ClamdTopService` is constructed. A Docker
  environment variable with the same setting takes precedence and locks the GUI field.
- Per-endpoint single-flight locking prevents concurrent callers from opening redundant ClamD connections. For a
  stale entry, other callers may briefly receive the previous result while the refresh is in progress.
- Failures are also cached for the TTL, limiting load during daemon outages. The existing bounded probe deadline
  still applies to the VERSION + STATS pair.
- PING was removed from this service only. A successful STATS response proves the daemon is reachable; VERSION is
  still requested for signature database metadata. The explicit health-check endpoint is unchanged.
- Cache holds at most 128 endpoint/configuration snapshots in process memory.
- The legacy DOM `clamdtop.js` poller no longer requests data while its tab is hidden, refreshes when visible,
  and avoids overlapping requests.
- The genuine interactive `clamdtop` PTY WebSocket is **not** converted to cached STATS because users need
  its live ncurses display, keystrokes, and active filename visibility.

#### Acceptance and verification

`Issue31ClamdSnapshotCacheTest` covers concurrent cold readers, TTL refresh, failure caching, and endpoint changes.
Verify the actual HTML client with multiple simultaneous tabs; within a TTL, one endpoint should generate no more
than a single VERSION+STATS pair, regardless of viewer count. The 30-second scheduled Prometheus collector reuses
this cache. With `CLAMAV_CLAMDTOP_CACHE_TTL_MS=2000`, repeated refreshes should be limited to two ClamD commands
per active endpoint per cache refresh, not three per viewer.

Run `mvn -B -Dtest=ClamdTopServiceTest,Issue31ClamdSnapshotCacheTest,ClamdMetricsCollectorTest test`
and `mvn -B verify` before production. There is no DB migration or Docker Compose change.

#### Rollback and configuration

To slow polling further, adjust client/browser polling independently; decreasing cache TTL increases
background ClamD load. Do not disable API authorization to share the cache: sharing occurs only within the server.
Use Configuration Center for per-installation adjustment without changing Compose. Leave
`CLAMAV_CLAMDTOP_CACHE_TTL_MS` unset to make the field editable. If an environment override is needed,
set it in Compose and recreate the container; the GUI will display it as deployment-controlled.
Saving in Configuration Center preserves the current active TTL until the next application restart.
No database migration is necessary.
Existing issue #25–#30 fixes and private upload filesystem permissions are unchanged.
<!-- END: docs/ISSUE_31_CLAMDTOP_POLLING.md -->

<a id="doc-docs-issue-32-rest-monitor-performance"></a>
<!-- BEGIN: docs/ISSUE_32_REST_MONITOR_PERFORMANCE.md -->
### Issue #32 — Bounded and cached external REST monitoring

Status: implemented in the local **v2.1.0beta2** candidate. This documentation describes the code changes and limits; it does not claim that a production stress test has passed.

#### Problem

`RestMonitorController.fetchedJobs` previously requested full upstream `jobs` or `history` on **every** page, analytics and export call. The bridge decoded the entire response with an unlimited `BodyHandlers.ofString`. With several browser viewers, an untrusted or malfunctioning upstream could create excessive network, parsing and memory load.

#### Changes

1. **Bounded upstream response reader:** `RestApiBridge.execute` uses `BodyHandlers.ofInputStream`, checks a declared `Content-Length`, then reads at most **10 MiB + 1 byte** for requests without trustworthy length (including chunked responses). It immediately closes the stream and returns **HTTP 502** if the cap is exceeded; all REST bridge operations, including uploads and job details, use this limit. JSON decoding only happens after the response passes the cap.
2. **Stable upstream errors:** status 404 is preserved for compatibility with history-to-jobs fallback; other upstream HTTP failures return a generic **502** JSON (`error`, `message`) without passing through upstream body contents. A controller exception handler uses the same stable JSON fields for local 400/502 errors. No raw upstream stack trace or error JSON is returned to the browser.
3. **Shared history cache:** `RestJobHistoryCache` caches each of `history` and `jobs` for five seconds, shared across authenticated users and page/filter/analytics/export requests. Each key has exactly one synchronized refresh at a time; on transient gateway exceptions a one-second failure cache prevents connection storms. Cache entries are invalidated on successful REST upload submission and webhook retry. This is a **bounded, in-process** cache for the two history endpoints, not durable storage. Other API endpoints continue to request current data and are protected by the response cap.
4. **Reduced browser polling:** hidden tabs stop scheduled summary/jobs REST requests, and resume on visibility. Visible pages with active jobs refresh job lists every 5 seconds; idle views refresh every 30 seconds. Summary polls move from 10 seconds active to 30 seconds idle. Explicit user actions still refresh immediately.
5. **Configuration Center:** Connections → External REST API → Advanced → **External REST history cache TTL (ms)**, default **5000**, range **1000–30000**, requires application restart. `CLAMAV_REST_HISTORY_CACHE_TTL_MS` in Docker Compose overrides and locks this field. The upstream limit is deliberately a fixed safety ceiling of 10 MiB.

#### Limitations and compatibility

- Upstream pagination conventions differ; the existing controller continues **local filtering/pagination** on a cached list rather than sending unknown pagination parameters to incompatible upstream APIs. Repeated navigation within the TTL avoids redundant list downloads. If an upstream has a history payload larger than 10 MiB, the report endpoint now fails safely with 502; implement upstream server-side paging before increasing such a cap.
- `CLAMAV_REST_REPORT_MAX_JOBS` still bounds aggregated records and export output, but it does not limit the number of upstream records parsed within the 10 MiB safety ceiling.
- Cache snapshots are **process-local**; multiple independently deployed Web UI replicas each maintain their own cache. Cache does not alter managed `/jobs` queries, native `clamdtop`, or scanning jobs. Role checks and audit logging remain in place.
- Saved Configuration Center values are unchanged. The existing REST API endpoint URL, API key and field mappings remain unchanged.

#### Tests

- `RestJobHistoryCacheTest` verifies 20 concurrent viewers use one refresh, TTL expiry, invalidation and unsupported-key rejection.
- `RestApiBridgeTest` includes oversized `Content-Length` and chunked responses (HTTP 502), and upstream error sanitization.
- `RestMonitorIntegrationTest` verifies two report pages, analytics and CSV export share one upstream snapshot.
- `node --check src/main/resources/static/js/rest-api.js` checks frontend syntax. A live multi-user browser/ClamAV upstream benchmark is still recommended.

Run `mvn -B -Dtest=RestJobHistoryCacheTest,RestApiBridgeTest,RestMonitorIntegrationTest test` and `mvn -B verify` before deployment.
<!-- END: docs/ISSUE_32_REST_MONITOR_PERFORMANCE.md -->

<a id="doc-docs-issue-33-configuration-poll-performance"></a>
<!-- BEGIN: docs/ISSUE_33_CONFIGURATION_POLL_PERFORMANCE.md -->
### Issue #33 — Configuration polling and ClamAV client reuse (v2.1.0beta2)

#### Problem

`EndpointService.scheduledConfigurationPoll()` previously ran every 1000 ms with `@Transactional` and returned early most of the time. Spring transaction interception could still start/close a database transaction for these no-op cycles. When a refresh was due, `ClamdConfigurationObserver.refresh()` parsed mounted files inside that same transaction. `ClamavClientProvider.clientFor()` also allocated a new immutable client wrapper for every scan.

#### Changes

1. `EndpointConfigurationPollScheduler` registers a Spring `Trigger` task rather than a fixed one-second heartbeat. It reads `ClamdConfigurationObserver.pollMillis()` after each completion; this resolves the current `IntegrationSettingsService` value (Docker env, Configuration Center, or existing observer setting). Existing `clamav.config.initial-delay-ms` is honored. The normal interval is 30,000 ms, bounded to 5,000–3,600,000 ms. Invalid legacy values are logged and use a safe 30-second interval rather than cancelling future scheduling.
2. `EndpointService.pollConfiguration()` is **not transactional**. It reads/parses mounted clamd.conf/freshclam.conf first. If discovery has no valid endpoint candidate or a connection override controls the default endpoint, it exits with **no database transaction**. Only default-endpoint persistence is executed via `TransactionTemplate` (which uses `PlatformTransactionManager`). `ensureDefaultEndpoint()` and CRUD transaction semantics remain unchanged.
3. `ClamavClientProvider.clientFor()` reuses immutable `ClamdClient` wrappers by **persistent endpoint ID and connection key** (trimmed host, port, platform, connect/command/scan timeouts). Changed settings automatically invalidate the signature. Endpoint updates, deletes and observed default-endpoint changes explicitly evict the affected entry. Unsaved endpoints are not cached.
4. `probeFor()` intentionally stays **uncached**: probes have a new overall deadline per request. No active TCP connection is pooled or reused; every ClamAV command still creates and closes a bounded socket. Existing timeout, DNS, SSRF and transport behavior is unchanged.

#### Configuration Center

**Administration → Configuration Center → Monitoring → Configuration observation → Configuration interval (ms)**

- Key: `clamav.config.poll-ms`.
- Alias: `CLAMAV_CONFIG_POLL_MS`.
- Default: `30000` (30 seconds).
- Valid range: `5000`–`3600000` ms.
- Apply mode: live. The next due time is recalculated after the previously scheduled poll finishes. An interval reduction therefore may take one old interval to become effective.
- Docker Compose overrides take precedence over saved GUI settings.

No new settings or database migrations are needed. Normal scan and upload behavior, quarantine, session security and the fixes for issues #13–#32 are unchanged.

#### Tests and verification

New tests:

- `Issue33ConfigurationPollingTest`: no transaction when no candidate; observer refresh before transaction start; dynamic, bounded rescheduling and malformed saved values; explicit endpoint update/delete invalidation.
- `Issue33ClientReuseTest`: reuse, concurrent callers, live endpoint signature changes, invalidation and fresh probe deadlines.

Run:

```bash
mvn -B -Dtest=Issue33ConfigurationPollingTest,Issue33ClientReuseTest,ConfigurationEndpointSyncTest,ClamdSchedulingTest test
mvn -B verify
```

To verify the acceptance criterion on a live instance, enable transaction tracing temporarily (do **not** log secrets):

```properties
logging.level.org.springframework.transaction=TRACE
logging.level.org.springframework.orm.jpa.JpaTransactionManager=DEBUG
```

With a 30-second observation interval, there should be no `EndpointService.scheduledConfigurationPoll` transaction every second and no database transaction during mounted-file parsing. Measure a full minute on a test system with discovery enabled and disabled; check that the default endpoint still updates when an eligible clamd.conf changes. Confirm no query regression across PostgreSQL and H2.

**Validation boundary:** isolated Java 17 compilation and behavior smoke test passed for the three changed production classes, static source checks passed, but the full Maven/Spring Boot integration suite and live database transaction logging were not executed in the packaging environment.


**Cumulative audit:** EndpointService now skips its short database transaction when the discovered endpoint is identical to the last successfully committed candidate. The marker is invalidated on primary endpoint edits/deletions, override activation, and observation pause. The observer also reuses unchanged policy objects to avoid false directory-scan interruptions. See [audit remediation](#doc-docs-cumulative-audit-remediation-13-35).
<!-- END: docs/ISSUE_33_CONFIGURATION_POLL_PERFORMANCE.md -->

<a id="doc-docs-issue-35-metric-cardinality"></a>
<!-- BEGIN: docs/ISSUE_35_METRIC_CARDINALITY.md -->
### Issue #35 — bounded Prometheus labels and canonical completion metrics

#### Implementation

- `clamav_scans_total{type,verdict}` is now the **only** scan-completion counter. The duplicate `clamav_scan_completed_total` metric (uppercase labels) is intentionally no longer emitted. Update custom PromQL alerts and dashboards. `clamav_scan_detections_total` remains a distinct metric counting malware-positive **jobs**, not an additional scan-completion counter.
- `clamav_viruses_detected_total{signature=...}` registers **at most N exact signature names for the entire process lifetime**; default N=100, supported N=1–500. `signature="other"` accumulates new signatures after saturation and names exceeding 160 characters. `signature="unknown"` is reserved for positive jobs lacking readable signature metadata. `other` and `unknown` are pre-registered and count separately from the N exact names. Maximum signature-label series: **N+2** (102 by default).
- The admission map is synchronized for correctness across concurrent scan jobs. Admission is sticky: evicting meters would cause unlimited churn in Prometheus even when the in-process cache size stayed bounded. The first N encountered names are retained until the process restarts. This is **not** a frequency-ranked top-N implementation. The stored scan results and the authenticated API still include the original exact signatures.
- `clamav.scan.duration` histogram's expected upper bound is now **24 hours**, matching the maximum configured scan timeout, with 1h/6h/12h/24h SLOs. Additional histogram buckets marginally increase its fixed (type-only) series count.
- All static job counters/timers, `clamav.scan.detections`, failure reason counters and reserved signature buckets are registered once in the constructor rather than rebuilding MeterBuilders on every completion.

#### Configuration Center

**Monitoring → Prometheus & Grafana → Advanced**: **Distinct signature metric labels** (`clamav.metrics.signatures.max-distinct`), default `100`, valid `1–500`, **restart required**. An explicit Docker Compose `CLAMAV_METRICS_SIGNATURES_MAX_DISTINCT` override takes precedence and locks the GUI field.

```yaml
services:
  clamav-web-client:
    environment:
      CLAMAV_METRICS_SIGNATURES_MAX_DISTINCT: "100"  # optional; omit to use Configuration Center
```

#### Compatibility

The metric `clamav_scan_completed_total` is removed deliberately. Update external dashboards/alerts to query **`clamav_scans_total`**, using lowercase labels (`upload|path|watch`, `ok|virus_found|error`). The shipped Grafana dashboard and alert rules already use the canonical counter. `clamav_scan_detections_total` remains for users tracking malware-positive jobs. Full per-file signature detail is **unchanged** in scan jobs and the API.

#### Validation

Included `Issue35MetricCardinalityTest` feeds **10,000 distinct signatures** and verifies at most N+2 signature meters and correct overflow counts. It also checks concurrent admission, removal of duplicate completion meters, and the extended duration histogram range. Existing `ScanMetricsTest` and `PrometheusMetricsContractTest` still verify the public metric contract and private-path exclusion. Run `mvn -B -Dtest=ScanMetricsTest,Issue35MetricCardinalityTest,PrometheusMetricsContractTest test && mvn -B verify` in an environment with the build dependencies installed. Full Maven/Prometheus tests were not executed in this minimal environment.
<!-- END: docs/ISSUE_35_METRIC_CARDINALITY.md -->

[Back to contents](#contents)

<a id="topic-contributing-and-releasing"></a>

## Contributing and releasing

- [Pull request checklist](#doc-github-pull-request-template)
- [ClamAV Web UI — maintainer release procedure](#doc-release)
- [Publish the full application source to GitHub](#doc-docs-publishing)
- [Source-package privacy and integrity — v2.1.1](#doc-docs-source-package-privacy)
- [Issue #37 — minimal Web UI runtime, liveness and dependency hygiene](#doc-docs-issue37-container-maintenance)
- [Issue #45: supply-chain and CI controls](#doc-docs-security-issue45-supply-chain)
- [Vendored browser libraries (issue #45)](#doc-src-main-resources-static-js-vendored)
- [CVE-2026-107891 — Alpine 3.24 musl VEX handling](#doc-docs-vex-cve-2026-107891)
- [Issue #46 — service-layer maintenance and transaction parity](#doc-docs-maintenance-issue46-service-layer-cleanup)
- [Issue #48 — One always-reporting GitHub CI required check](#doc-docs-issue48-ci-required-gate)
- [Issue #49 — verified, tag-triggered GitHub releases](#doc-docs-issue49-verified-release-pipeline)
- [Issue #50 — One canonical release version](#doc-docs-issue50-version-consistency)
- [Issue #51 — GHCR multi-architecture, scanned and signed release images](#doc-docs-issue51-signed-ghcr-release)
- [Issue #52 — Security scanning with a single required CI gate](#doc-docs-issue52-security-scanning-gates)
- [Issue #53: Java quality gates](#doc-docs-issue53-java-quality-gates)
- [Issue #54 — Go CLI security, reproducibility and signed checksums](#doc-docs-issue54-cli-quality-signed-release)
- [Issue #55 — API v1 contract, response validation and breaking-change gate](#doc-docs-issue55-api-contract-gate)
- [Issue #56 — release governance and internal-address privacy](#doc-docs-issue56-release-process-and-source-privacy)
- [Issue #57 — tested previous-release database upgrades](#doc-docs-issue57-upgrade-path-gate)
- [Post-audit fixes: scan dispatch, Java quality, release upgrades](#doc-docs-queue-coverage-upgrade-hardening)

<a id="doc-github-pull-request-template"></a>
<!-- BEGIN: .github/pull_request_template.md -->
### Pull request checklist

#### Summary

What changes, why, and which issue does this address? (Example: `Fixes #123`.)

#### Release / compatibility impact

- Version change (if a release is intended): set the build version in `pom.xml` and update user-facing examples and archive checks.
- New/changed environment variables, Configuration Center settings or defaults:
- Database schema/Flyway migration and supported upgrade paths:
- `/api/v1` contract and `clamctl` compatibility:
- Authentication, authorization, privacy and network trust changes:
- Release-note category / [CHANGELOG](#doc-changelog) user-visible entry:

#### Verification checklist

- [ ] I did not commit passwords, secrets, keys, production config, user data,
      internal IP addresses, hostnames or real infrastructure paths.
- [ ] I ran `python3 tools/audit-source-package.py .` (including private IPv4
      sanitization), and reviewed the diff for values scanner rules may miss.
- [ ] I ran `python3 scripts/check-versions.py` and applicable source tests.
- [ ] I added/updated Java, Go or UI tests, including negative cases as needed.
- [ ] I updated README/user guide/CHANGELOG and release migration notes.
- [ ] I added Flyway migrations for each supported database when applicable,
      and verified safe backup/rollback behavior.
- [ ] I checked API v1 OpenAPI compatibility, CLI behavior and error payloads.
- [ ] I considered security impact (SSRF, auth/session, webhook, path disclosure,
      CSRF, remote dependencies); sensitive details were **not** posted publicly.
- [ ] I reviewed vendored assets and pinned Actions/dependency changes.
- [ ] CI's single `gate` check is green; release tags are not created in PRs.

#### Reviewer notes

List specific files, failure scenarios, migration considerations, and any
risk that warrants review by a separate code owner. For vulnerability reports,
use the private channel linked from [security policy](#doc-security) rather than including
working exploits or secrets in a public PR.
<!-- END: .github/pull_request_template.md -->

<a id="doc-release"></a>
<!-- BEGIN: RELEASE.md -->
### ClamAV Web UI — maintainer release procedure

This is the **single, end-to-end release runbook**. It complements the technical
release implementation in `.github/workflows/release.yml`, not a substitute for
its required checks. Nothing in a GitHub release deploys to a production server.

#### Ownership, prerequisites and one-time GitHub setup

- A maintainer with write access prepares the release. The GitHub `release`
  environment requires approval from a listed reviewer. A sole maintainer can
  serve as that reviewer when GitHub's **Prevent self-review** option is off.
- **Protect `main`** with the single required `CI / gate` status check, and
  enable **Require review from Code Owners** when an independent code owner
  can approve PRs. The `CODEOWNERS` file alone does not enforce approvals.
- Under **Settings → Environments**, create `release`, configure required
  reviewers and restrict deployment branches/tags as appropriate. Only **after**
  protection is set, add the repository Actions variable
  `RELEASE_PUBLICATION_ENABLED=true`. Leave it unset/false for draft-only
  releases. GitHub Actions must be enabled and the repository must have rights
  to publish GHCR packages and use OIDC for Sigstore signing.
- Under **Settings → Code security**, enable **Private vulnerability reporting**
  (see [security policy](#doc-security)); an administrator must verify this setting in GitHub. The
  contents of this source archive cannot enable repository settings.
- Verify that Dependabot, CodeQL, GitHub Actions, and the container registry
  are configured; check registry package visibility for public image pulls.
- Have `git`, `gh`, Python 3, Maven, JDK 21, Go (per `cli/go.mod`) and Docker
  when performing the optional local end-to-end checks.

#### 1. Prepare and review the release candidate

1. Choose the version. Set the canonical application version in the root
   `pom.xml` `<version>`. Keep build-time placeholders intact. Update the display
   text, documentation, examples, ZIP validation and test fixtures together. The current patch release is `2.1.1` and uses the exact tag **`v2.1.1`**.
   Prerelease forms such as the historical `v2.1.0-beta2` remain historical;
   uppercase legacy tags are not the format for new releases.
2. Open a PR against `main`; complete the [Pull request checklist](#doc-github-pull-request-template)
   checklist. Update [CHANGELOG](#doc-changelog) **Unreleased** with user-visible changes;
   separate security, fixed, changed, and migration/compatibility notes.
   Categorize issues/PRs using GitHub labels; `.github/release.yml` controls
   GitHub-generated release-note sections.
3. Review Flyway migrations for H2/PostgreSQL/MySQL/MariaDB, any rollback
   limits, environment variables, Configuration Center settings, API v1
   compatibility, and upgrades from existing instances. In particular,
   verify `SPRING_FLYWAY_BASELINE_ON_MIGRATE` / `SPRING_FLYWAY_BASELINE_VERSION`
   guidance for an existing unversioned database (not a universal setting for
   fresh databases). Back up persistent `data/` and `conf/` outside Git.
4. Run local checks when available:

   ```bash
   python3 scripts/check-versions.py
   python3 scripts/check-issue56-release-docs.py
   python3 tools/audit-source-package.py .
   bash scripts/release-gate.sh --docker-build
   ```

   The **full** gate runs `mvn clean verify` and Docker build; `--static-only`
   is useful for developing documentation but **not sufficient** for release.
   Run relevant Go/CLI checks and the OpenAPI contract suite as applicable.
   CI additionally performs database Testcontainers, security scanners,
   native image/EICAR smoke, and signed-artifact checks.
5. Merge the PR only after the same `gate` is green. Wait for the **main-push**
   `CI / gate` to finish successfully at the exact merge commit. A PR green
   check alone does **not** qualify for release.

#### 2. Create the immutable version tag

```bash
# On the approved main commit after its main-push CI gate is green:
git fetch origin main --tags
git switch main
git pull --ff-only origin main
python3 scripts/check-versions.py
# Replace this example with the exact pom.xml version. Do NOT reuse a tag.
git tag -a v2.1.1 -m 'ClamAV Web UI v2.1.1'
git push origin v2.1.1
```

A tag pushed to another branch, an unapproved commit, or a version different
from the POM **fails before any image or release publication**. If the tag
already exists, do not move/reuse it: publish a new version instead.

An audited source refresh for an existing version can be attached as a
separately named ZIP to the published release after the exact source commit
passes the main-push gate. List that commit and the ZIP's SHA-256 in the release
notes. GitHub's automatic source downloads refer to the original tag.

For a no-publication diagnostic of an **existing tag**, the release workflow
has `workflow_dispatch`; manual runs **cannot** write the image/release:

```bash
gh workflow run release.yml --ref v2.1.1 -f tag=v2.1.1
```

Use the tag as the workflow ref as well as the input. The CLI signature verifier checks
the exact workflow identity under `refs/tags/v2.1.1`. A manual run builds and checks
the release artifacts. The image promotion, draft and publication jobs only run on a tag push.

##### GitHub downloads without a registry update

For a GitHub-only release, check the exact main commit and the tagged validation
run before drafting. Require successful tests, scans, database upgrades, CLI
integration and signature verification. Collect the JAR, six CLI binaries and
signed CLI checksums from that run. Use `scripts/release-assets.py` with
`--cli-sign-dir` and `--require-cli-signature` at the tag to build the full-source ZIP
and `SHA256SUMS`. Recheck the tag, download the draft assets and verify the
checksums and signature before approving publication. Apply the repository's
release environment protections. The release notes must state which downloads
are included. Only a separate verified registry publication can establish an
image digest, image signature, SBOM or VEX for that registry.

#### 3. Observe the automated, full release pipeline

Watch **Actions → Verified release** for the tag:

1. `verify-tag` checks exact tag, canonical POM version, `main` ancestry,
   latest successful `main` push `CI / gate`, and immutable commit SHA.
2. `release-tests`, `db-migrations`, **`upgrade-path` (H2 and PostgreSQL)**,
   `cli-test`, `clamctl`, and `cli-integration` run Maven/JDK 21, Flyway Testcontainers matrix, browser,
   `--docker-build`, CodeQL/CI prerequisites, Go staticcheck/govulncheck,
   reproducibility and the real built-server CLI integration.
3. **`upgrade-path` must pass for both vendors**: a real pinned published predecessor image
   is upgraded in place with preserved database and `data/` + `conf/` state;
   actual Basic/bearer logins, API data, Flyway history and AES-GCM settings
   are checked before image promotion or release drafting. See
   [Issue #57 — tested previous-release database upgrades](#doc-docs-issue57-upgrade-path-gate).
4. `cli-sign` signs the detached binary checksums via keyless Sigstore.
5. `image-publish` pushes a temporary multiarch index (amd64/arm64) to GHCR,
   scans **both pushed architectures** for fixable HIGH/CRITICAL CVEs, generates
   CycloneDX SBOMs and provenance, signs/attests the immutable image digest,
   verifies signatures, and pulls/runs **that same pushed digest** for non-root
   and EICAR smoke tests. Only then does it promote the digest to public tags.
   Prereleases receive only their exact version tag; stable releases get
   `X.Y.Z`, `X.Y`, `latest`.
6. `draft` re-verifies the tag and all image/CLI signatures, downloads the JAR,
   six Go binaries, full-source ZIP, image evidence, SBOMs and detached CLI
   checksum signature, checks `SHA256SUMS`, and creates a **draft** GitHub
   release with automatically generated category notes. Existing releases
   are never overwritten.
7. `publish` runs only when `RELEASE_PUBLICATION_ENABLED=true`. The protected
   `release` environment pauses for **required reviewer approval**; after it
   checks the tag and signatures yet again, it publishes the draft. Otherwise
   the draft stays unpublished for manual inspection.

**A failed build, test, scan, signature or smoke test is a release blocker.**
Do not use manual release creation to bypass a red gate; repair and submit
an updated source PR, then use a **new tag/version**.

#### 4. Post-release verification and communication

```bash
gh release view v2.1.1 --repo Kosztyk/clamv-webui
# Download, then run: (the release publishes SHA256SUMS and signed CLI checksums)
sha256sum -c SHA256SUMS
# For the image, obtain the exact published digest from the release evidence:
docker pull ghcr.io/kosztyk/clamav-web-client:2.1.1
# Verify signatures against the exact trusted GitHub Actions identity/issuer,
# not just that *some* signature exists (see DOCUMENTATION.md#doc-docs-issue51-signed-ghcr-release).
```

Verify release assets and run API smoke tests. For a registry release, verify
image pullability and GHCR package visibility. Confirm `CVE-2026-107891.vex.json` is present in the release assets
and that Docker Scout reports VEX statements from the registry for the published image;
the VEX product must still name the exact immutable digest. Announce changes from [CHANGELOG](#doc-changelog) and generated GitHub
notes. Document upgrade migrations and backup/restore paths. A published release
is **not** a Docker Hub push and does **not** restart any production container.
If the same release is published separately to Docker Hub, authenticate to that
registry and run:

```bash
bash scripts/attach-release-vex.sh docker.io/kosztyk/clamav-web-client:2.1.1 2.1.1

# Scout trusts only Docker-authored VEX by default; explicitly trust this publisher:
docker scout cves --org kosztyk --vex-author 'https://github.com/Kosztyk/clamv-webui' --only-vex-affected registry://docker.io/kosztyk/clamav-web-client:v2.1.1
```

This lets Docker Scout apply the same digest-scoped assessment there. A production rollout is
a separate, scheduled approval using the verified image **digest** (see
`docker-compose.ghcr.yml`).

<a id="doc-release-5-rollback-yank-or-withdraw"></a>

#### 5. Rollback, yank or withdraw

- **Production:** restore the previously verified **digest**, redeploy the
  Compose service, check health/EICAR. If a Flyway schema migration is involved,
  **do not blindly downgrade** against the upgraded DB; restore a compatible
  DB/`data/`/`conf/` backup in a controlled maintenance window and validate.
- **Broken but unpublished draft:** leave it unpublished, fix the code and
  create a **new** tag/version. Preserve the failed logs and review evidence.
- **Published vulnerability/regression:** promptly mark the release unsafe in
  its notes, set `gh release edit TAG --draft=true` where GitHub permits it,
  mark affected GHCR image tags deprecated/restricted, notify downstream
  users, and release a patched version. Unpublishing cannot retract already
  downloaded binaries/images; never silently repoint an immutable version tag.
- **Credentials or sensitive IPs accidentally committed:** stop publication,
  revoke/rotate credentials, remove offending literals from current source,
  and evaluate Git history/packages and cached artifacts. Deleting a GitHub
  release does **not** remove exposed bytes from Git history or forks. Seek
  GitHub support for sensitive-history removal if appropriate; force rewrites
  need coordination and cannot guarantee historical erasure.
- **Rollback of workflow itself:** revert via reviewed PR, retain `CI / gate`
  and last verified digest; do not disable the required checks.

#### Files and further detail

- `.github/workflows/ci.yml` — always-reporting required `gate`.
- `.github/workflows/release.yml` — full tag verification and artifacts.
- `.github/release.yml` — generated release-note categories.
- [Issue #49 — verified, tag-triggered GitHub releases](#doc-docs-issue49-verified-release-pipeline) — approval mechanics.
- [Issue #51 — GHCR multi-architecture, scanned and signed release images](#doc-docs-issue51-signed-ghcr-release) — cosign/image attestations.
- [Issue #54 — Go CLI security, reproducibility and signed checksums](#doc-docs-issue54-cli-quality-signed-release) — six CLI binaries/signatures.
- [Issue #55 — API v1 contract, response validation and breaking-change gate](#doc-docs-issue55-api-contract-gate) — API compatibility.
- [security policy](#doc-security) — coordinated private vulnerability disclosure.
<!-- END: RELEASE.md -->

<a id="doc-docs-publishing"></a>
<!-- BEGIN: docs/PUBLISHING.md -->
### Publish the full application source to GitHub

Use the `clamav-webui-v2.1.1-full-source.zip` asset from [v2.1.1](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.1). Verify its SHA-256 against the release's `SHA256SUMS`. The archive contains `publish-clamav-webui.sh` and a regenerated `SOURCE_MANIFEST.sha256`. The automatic GitHub source snapshots use a different top-level directory and do not substitute for this asset.

#### macOS and Linux

Offline validation requires Bash, `unzip`, Python 3 and a SHA-256 utility. Publishing also requires Git, `curl`, a network connection and access to the target repository. On macOS, `xcode-select --install` installs the Command Line Tools if Git is missing.

Extract the verified ZIP and copy its `publish-clamav-webui.sh` beside the ZIP. Start with the [offline and preview commands](#doc-docs-publishing-verify-or-preview-first) below. To publish the complete snapshot from Downloads, run the following command.

```bash
cd "$HOME/Downloads"
bash ./publish-clamav-webui.sh \
  ./clamav-webui-v2.1.1-full-source.zip \
  OWNER/REPOSITORY
```

Replace `OWNER/REPOSITORY` with the intended existing GitHub repository. If the browser renamed a duplicate download with `(1)`, pass that actual filename in quotes. The ZIP's internal application directory remains `clamav-webui-v2.1.1/`.

The script uses an installed `gh` or downloads the official GitHub CLI 2.103.3 asset for macOS/Linux on Apple Silicon/ARM64 or x86_64. It checks the pinned asset SHA-256 before running it. Downloaded CLI files are cached under the current account's local application-data directory. Checksums were checked against the official GitHub release API. No administrator installation or Homebrew is needed.

If necessary, GitHub CLI prompts for browser authentication. Repository and workflow access are needed because this update includes `.github/workflows`. An existing OAuth login without workflow scope is refreshed. For a fine-grained token, grant the destination repository **Contents** and **Workflows** write access, plus **Pull requests** write access if a PR is needed. Authentication secrets are handled by `gh`; the script does not embed a token or place one in a source file.

The publisher reads the repository's actual default branch instead of assuming `main`. Git and GitHub pagers are disabled, so the changed-file list cannot pause at a `:` prompt. Commit identity uses the authenticated GitHub account and its GitHub noreply address.

<a id="doc-docs-publishing-verify-or-preview-first"></a>

#### Verify or preview first

This validates ZIP integrity, safe paths, complete application files and every SHA-256 entry without using GitHub or the network:

```bash
bash ./publish-clamav-webui.sh ./clamav-webui-v2.1.1-full-source.zip --check
```

This prepares and displays the update in an isolated clone, with no commit or push:

```bash
bash ./publish-clamav-webui.sh ./clamav-webui-v2.1.1-full-source.zip OWNER/REPOSITORY --dry-run
```

To publish a new branch and open a PR directly:

```bash
bash ./publish-clamav-webui.sh ./clamav-webui-v2.1.1-full-source.zip OWNER/REPOSITORY --pull-request
```

#### What gets published

The verified ZIP is the complete intended source snapshot. In a temporary clone, the script removes obsolete **tracked repository files**, copies the verified application files, stages the full snapshot and commits it. This preserves Git history while making the resulting tracked source match the archive, including removing tracked files absent from the new source. It does not read or modify an existing local checkout, running deployment, `.env`, database, conf volume or data volume.

The normal command tries a regular fast-forward push to the default branch. It never force-pushes, rebases away concurrent changes or deletes branches/tags. If the branch is protected or has advanced, the same prepared commit is published on a uniquely named update branch and a PR is opened. Review/merge that PR to complete the default-branch update. If both pushes fail, the command exits with an error and retains the isolated working directory for diagnosis. It claims success only after an accepted push or opened PR. If the complete source is already present, it reports that no update is needed.

A previous credential committed to GitHub history is not erased by a source snapshot update; that requires a separate credential rotation/history-cleanup procedure. This ZIP itself contains no Git history or live deployment state.

#### What remains separate

Pushing source does not publish a GitHub release, build/push a Docker Hub image or deploy the application. CI is configured in the repository, but its successful completion must be checked on GitHub after the push.

Build this source normally:

```bash
docker build --pull -t clamav-web-client:2.1.1-local .
```

Then follow [README: Configuration Center](README.md#configure-the-app-with-configuration-center) or [README: docker-compose.yaml](README.md#configure-the-app-with-docker-composeyaml). No `build-and-start.sh --trusted-proxy` step is needed.

Official references: [GitHub CLI browser login](https://cli.github.com/manual/gh_auth_login), [Git credential setup](https://cli.github.com/manual/gh_auth_setup-git), [repository metadata](https://cli.github.com/manual/gh_repo_view), [pull request creation](https://cli.github.com/manual/gh_pr_create) and [the pinned CLI release](https://github.com/cli/cli/releases/tag/v2.103.3).
<!-- END: docs/PUBLISHING.md -->

<a id="doc-docs-source-package-privacy"></a>
<!-- BEGIN: docs/SOURCE_PACKAGE_PRIVACY.md -->
### Source-package privacy and integrity — v2.1.1

The [v2.1.1 release](#doc-docs-releases-v2-1-1) packages tracked files under `clamav-webui-v2.1.1/` with a regenerated manifest. Check the ZIP against the release's `SHA256SUMS` before extracting or running any included script.

This deliverable contains the complete application source, templates, static assets, database migrations, monitoring assets, CLI/MCP source, tests, Compose examples, documentation and publishing script. It contains no Git history, installed deployment state or generated client/server executables.

#### Source exclusions and earlier sanitization

The original sanitization review checked the source against the deployment identifiers and credentials supplied during support. Their addresses, database names, operating-system account/host names, workstation paths and truststore-specific paths were removed from examples, historical documents, comments and test fixtures. Configuration Center's external SQL URL templates now use the generic database name `appdb`. Compose examples use generic service names or reserved documentation domains and placeholders.

The test suite retains deliberately synthetic credentials and representative public/private/loopback addresses where those are necessary to exercise authentication, SSRF restrictions and networking. They are test data, not a user's deployment or production defaults. Public project names, repository URLs, original author credits and required third-party licenses remain intact. Binary documentation artwork was inspected; the existing historical screenshot shows generic loopback/default settings, while icons and font assets contain no deployment configuration.

Excluded runtime files include populated `.env`, data volumes/databases, recovery/bootstrap credentials, encryption keys, saved GUI settings/audits and private TLS/truststore files. Ignore rules keep these out of normal Git additions and the Docker build context. The publisher rejects runtime credential files, unsafe paths, duplicate archive members and symbolic links before authentication or extraction.

Keep server logs (`*.log`), backup files (`*.bak`) and deployment snapshots (`*.yml.before-*`, `*.yaml.before-*`) outside source packages. Git and Docker ignore these local files. The source audit rejects them even if someone forces them into Git or adds them directly to a ZIP. CI stores diagnostic logs separately from the source ZIP.

#### File integrity

`SOURCE_MANIFEST.sha256` lists every application-package file except the manifest itself. The publisher verifies ZIP CRCs, manifest paths/file counts and every SHA-256 entry before preparing a repository update. Its `--check` mode is offline and requires no GitHub login:

```bash
bash publish-clamav-webui.sh /path/to/clamav-webui-v2.1.1-full-source.zip --check
```

To inspect an extracted source tree or full source ZIP with the reusable privacy rules:

```bash
python3 tools/audit-source-package.py .
python3 tools/audit-source-package.py /path/to/clamav-webui-v2.1.1-full-source.zip
```

For additional deployment-specific checks, pass `--deny-file /private/identifiers.json`. That private input accepts `literals` and `patterns` string lists; matched values are never printed. Keep that input outside the source tree. Built-in checks identify runtime-state files, common credential forms and workstation paths; no generic scanner can identify every unknown personal value by itself. The earlier manual review of supplied identifiers and binaries is separate from the automated release checks.

The archive and manifest provide file-integrity evidence; they are not a claim that every arbitrary replacement ZIP is authenticated. Obtain the source and publisher from the intended release/delivery. Publishing updates the repository's current tracked files and retains history; it does not remove credentials that may have been committed in older history.

See [configuration through Compose or the GUI](README.md#configure-the-app-with-configuration-center), [the publishing guide](#doc-docs-publishing), [the field audit](#doc-docs-configuration-field-audit) and [the earlier validation results](#doc-docs-configuration-center-validation).
<!-- END: docs/SOURCE_PACKAGE_PRIVACY.md -->

<a id="doc-docs-issue37-container-maintenance"></a>
<!-- BEGIN: docs/ISSUE37_CONTAINER_MAINTENANCE.md -->
### Issue #37 — minimal Web UI runtime, liveness and dependency hygiene

This change follows the #36 full-source archive; does not modify scan mode, the external ClamD image, database schema, Configuration Center precedence, or existing Prometheus token protection.

#### What changed, and why

- A dedicated build stage compiles upstream `clamdtop` against the packaged libxml2 ABI. The final image carries the ClamAV GPL notice. The runtime installs `clamav-libs`, curses and terminfo, the `util-linux-misc` PTY helper, and `curl`. ClamD and freshclam stay in the separate scanner service. Build and smoke checks start `clamdtop` to verify dynamic linkage.
- The Maven stage uses Ubuntu Noble and the Java 21 runtime uses Alpine 3.24. Both bases are pinned to multi-platform digests for AMD64 and ARM64. Dependabot proposes digest updates for review.
- Until Alpine 3.24 packages the `CVE-2026-119602` fix, the build compiles the upstream `libmspack` 0.12alpha release, runs its tests, and installs it as a signed APK. Alpine's build tool tries the FreeBSD ports cache before the publisher unless a local mirror is configured. Both downloads must match the pinned upstream SHA-256. The runtime smoke test checks the installed version and starts ClamdTop. [Upstream source and release](https://www.cabextract.org.uk/libmspack/) · [Release announcement](https://seclists.org/oss-sec/2026/q4/686)
- Fontconfig uses its libxml2 backend in the signed runtime APK. This preserves Java font discovery and removes Expat from the image while `CVE-2025-66382` is open. The build and smoke test check for Expat, and the smoke test resolves the installed DejaVu Sans font. [Upstream CVE tracker](https://github.com/libexpat/libexpat/issues/1076)
- The native build and runtime use signed OpenSSL packages from Alpine 3.24, with a minimum version of 3.5.10-r0. The Docker build and the container smoke test check the installed versions of OpenSSL, libssl3 and libcrypto3. LLVM uses Alpine’s older libxml2 ABI while compiling ClamdTop. The runtime ships the ABI 16 package from libxml2 2.15.4. The build checks the installed OpenSSL, musl and libxml2 versions and verifies that the old Expat and libxml2 shared libraries are absent. The release image copies the updated root filesystem with Alpine’s installed-package database. BusyBox supplies the shell utilities. [OpenSSL 3.5 release notes](https://openssl-library.org/news/openssl-3.5-notes/) · [Alpine 3.24 package](https://github.com/alpinelinux/aports/blob/3.24-stable/main/openssl/APKBUILD)
- Executable JAR drops unused H2 web console and mail starter. File-backed H2 **remains supported**. Historical `/h2` CSRF exemption and `X-Frame-Options: SAMEORIGIN` exception are removed; frame handling returns to DENY.
- H2/PostgreSQL/MySQL/MariaDB JDBC and Flyway remain bundled deliberately; all are documented working deployment modes. Removing them by default would break deployments switching database engines without recompilation. Do not omit these silently.
- Maven now targets Java 21, matching the Docker runtime. Running the standalone JAR on Java 17 is no longer supported.
- JVM: `-XX:MaxRAMPercentage=${JAVA_MAX_RAM_PERCENTAGE:-70.0}` and `-XX:+ExitOnOutOfMemoryError`. Operators may set `JAVA_MAX_RAM_PERCENTAGE=60` for native-memory-heavy workloads and use `JAVA_TOOL_OPTIONS` for other JVM arguments.

#### HEALTHCHECK, reverse proxies and security

Spring's standard `management.endpoint.health.probes.enabled=true` enables `/actuator/health/liveness` (minimal `{"status":"UP"}` while healthy). Only HTTP **GET** on this path is unauthenticated. `/actuator/health`, `/actuator/health/readiness`, `/actuator/info`, and all other Actuator endpoints remain ADMIN-only. `/actuator/prometheus` remains protected by the existing independent scrape-token filter; **do not expose it without a token**. Application API health endpoints do not change.

Docker's HTTP probe calls only container **loopback**, without credentials, every 30 seconds, with 6-second timeout, a 90-second start period and 3 retries. The response is liveness of the JVM/application, *not* a guarantee that an external ClamD endpoint/database/network is ready to scan. It does not create sessions, scrape metrics, or call ClamD.

The default port 8080 is maintained, which **does not change existing Prometheus URLs**. A separate management port is an **opt-in** isolation mode; set both:

```yaml
environment:
  MANAGEMENT_SERVER_PORT: "9091"
  MANAGEMENT_SERVER_ADDRESS: "127.0.0.1"
```

Do not publish `9091` to the host. When selecting this mode, existing Prometheus scrapes must be reviewed and may need a secure network route or explicit management listener address and firewall controls. `MANAGEMENT_SERVER_PORT` is automatically used by the image health check. `SERVER_PORT` is also supported for a custom primary listener. Do not set `SERVER_ADDRESS` to a non-loopback-only address if that would prevent local Docker liveness probes.

For Kubernetes, choose `httpGet: {path: /actuator/health/liveness, port: 8080}` on default configuration, or the internal management port if configured, **not** `/actuator/health` and **not** the authenticated `/api/v1/health/*`.

#### Build / verify on a Docker + Maven machine

First, preserve your existing image as a local baseline (`clamav-web-client:issue36-before` below); or extract/build the previously supplied issue #36 archive under that tag. Build the candidate from this updated project tree:

```sh
mvn -B -Dtest=Issue37LivenessSecurityTest test
docker build --pull -t clamav-web-client:issue37 .
./scripts/issue37-smoke.sh clamav-web-client:issue37
```

Run your usual production Compose image **with the candidate tag** and verify the healthy status:

```sh
docker inspect clamav-web-client --format '{{.State.Health.Status}}'
docker inspect clamav-web-client --format '{{json .Config.Healthcheck}}'
```

Measure the precise image size *only after both images have been built on the same machine*:

```sh
./scripts/issue37-verify-and-compare.sh \
  clamav-web-client:issue36-before \
  clamav-web-client:issue37 \
  clamav-web-client
```

When container changes select the unified `docker-smoke` job, it builds the PR base and candidate, executes the health smoke and publishes the actual size difference in the PR job summary.

The script prints both actual `.Size` values (MiB), byte difference and percent change, and verifies the candidate is the image running in the named container; it **fails** if container health isn't `healthy`. Record its output in the #37 PR. It is not an estimate of savings. If it does not improve size, investigate `libclamav12` transitive dependencies and compare `docker history` and `docker image inspect`, rather than claim a reduction.

Offline source checks: `python3 scripts/check-issue37-maintenance.py`. Database H2 lock handling can be re-tested separately with the existing `scripts/verify-issue36-h2-shutdown.sh`.

#### Operational notes

- Base image digests are intentionally immutable. Dependabot runs weekly, but digest updates are **reviewed**, not automatically deployed. Scanner image pin remains defined in `Dockerfile.clamd` / `docs/security/clamd-image-pin.json`; scanner Compose relies on the explicit `CLAMAV_BASE_IMAGE` setting.
- The final runtime stays UID/GID 10001 with owner-only upload permissions and keeps `script` and `clamdtop` for the native terminal. Existing `/app/data` and `/app/conf` Docker volumes and `stop_grace_period: 60s` remain unchanged.
- A health probe may report UP while remote ClamD is unavailable; use protected readiness/endpoint monitoring for scan dependency alerts. No unauthenticated database, filesystem, ClamD or settings data is exposed.
<!-- END: docs/ISSUE37_CONTAINER_MAINTENANCE.md -->

<a id="doc-docs-security-issue45-supply-chain"></a>
<!-- BEGIN: docs/security/ISSUE45_SUPPLY_CHAIN.md -->
### Issue #45: supply-chain and CI controls

See [asset inventory](#doc-src-main-resources-static-js-vendored).

- **Dependabot:** `.github/dependabot.yml` schedules Maven, Docker and GitHub Actions updates weekly. PRs require review; schedules alone do not guarantee an immediate PR. Vendored JS is outside these ecosystems.
- **Immutable actions:** Every workflow `uses:` reference is a full, verified GitHub commit SHA. Dependabot updates SHA-pinned references in subsequent PRs.
- **CVE gate:** the `docker-smoke` job of `.github/workflows/ci.yml` builds the production image locally and runs `trivy-action@<verified-sha>` with `severity: CRITICAL`, `vuln-type: os,library`, and `exit-code: '1'`. It includes unfixed CVEs. No `continue-on-error`, no empty ignore file. Trivy DB refresh means scan results can evolve while base digests remain fixed.
- **SAST:** CodeQL Java/Kotlin (manual Maven build). `security-events: write` is limited to the CodeQL job.
- **Reproducibility:** Main Java images and ClamAV scanner are digest-pinned. The default Compose scanner now directly resolves to the verified ClamAV 1.5.5 digest when .env is absent; overrides should always be pinned. CI no longer uses `docker build --pull`. Alpine package repositories and vulnerability database updates still prevent bit-for-bit repeatability.
- **Verification:** Run `python3 scripts/check-issue45-supply-chain.py`, `mvn -B verify`, and monitor the Trivy + CodeQL workflow results. Docker and Maven runtime execution was unavailable in the archive-build environment; do not treat source checks as equivalent.

The tag-gated `release.yml` runs the complete gate, database matrix, Docker smoke and blocking CRITICAL-CVE scan before creating a **draft** GitHub release. Publication requires separately configured protected-environment approval.
<!-- END: docs/security/ISSUE45_SUPPLY_CHAIN.md -->

<a id="doc-src-main-resources-static-js-vendored"></a>
<!-- BEGIN: src/main/resources/static/js/VENDORED.md -->
### Vendored browser libraries (issue #45)

These files are **self-hosted**; browser operation has no runtime dependency on a third-party CDN. SHA-256 checks protect against unreviewed local modification, not against upstream vulnerabilities.

| Library | Version | Upstream | Asset | SHA-256 | License | Provenance |
|---|---|---|---|---|---|---|
| jQuery | 3.7.1 | https://code.jquery.com/jquery-3.7.1.min.js | `src/main/resources/static/js/jquery-3.7.1.min.js` | `fc9a93dd241f6b045cbff0481cf4e1901becd0e12fb45166a8f17f95823f0b1a` | MIT | Verified official full distribution (not slim build) |
| Bootstrap JS | 5.3.3 | https://github.com/twbs/bootstrap/releases/tag/v5.3.3 | `src/main/resources/static/js/bootstrap.bundle.min.js` | `0833b2e9c3a26c258476c46266e6877fc75218625162e0460be9a3a098a61c6c` | MIT | Previously bundled; exact release artifact not independently re-fetched |
| Bootstrap CSS | 5.3.3 | https://github.com/twbs/bootstrap/releases/tag/v5.3.3 | `src/main/resources/static/css/bootstrap.min.css` | `3c8f27e6009ccfd710a905e6dcf12d0ee3c6f2ac7da05b0572d3e0d12e736fc8` | MIT | Previously bundled; exact release artifact not independently re-fetched |
| xterm JS | unverified legacy build | https://github.com/xtermjs/xterm.js | `src/main/resources/static/js/xterm-vendored.js` | `ca27ce1f70305d3285455c1d98b3774cc556c871397bae4e77dc0ef2566a9850` | MIT | Original version/build provenance not recorded; do not relabel without verification |
| xterm CSS | unverified legacy build | https://github.com/xtermjs/xterm.js | `src/main/resources/static/css/xterm-vendored.css` | `8baa5877506c5bebaeb458dbcce84e415211fad588410df31529d41b7f505eb1` | MIT | Original version/build provenance not recorded; matched to bundled JavaScript only |

#### Upgrade and verification process

1. Check upstream release notes and security advisories at least monthly. Dependabot **does not** update manually copied JavaScript/CSS, so maintainers must manage these assets separately.
2. For jQuery, use the **full** production build from `https://code.jquery.com/jquery-<version>.min.js` (not the slim build). Compare its SHA-256 with an independently published release SRI digest. Change the versioned filename and the Thymeleaf header reference together; keep self-hosting.
3. For Bootstrap, update the official **matching** CSS and bundled JS versions as a set. Verify upstream release integrity and test the UI/navigation/modal flows.
4. For xterm, first establish a verifiable upstream source tag/build and compatibility with `native-clamdtop.js` (the legacy bundle uses `new Terminal()`, `term.on('data', ...)`, `term.destroy()` and direct renderer measurement). Until provenance can be established, this version is **unverified**, not falsely described as an official version. Future xterm upgrades require browser/WebSocket PTY smoke tests and review of layout changes.
5. Recalculate the SHA-256 of every changed file (`sha256sum <file>`) and update the table in the **same PR** as the binary change. Preserve copyright/license notices. CI enforces checksums and action SHA pins via `scripts/check-issue45-supply-chain.py`.
6. Run `python3 scripts/check-issue45-supply-chain.py`, `mvn -B verify`, browser smoke tests, and Docker Trivy + CodeQL workflows before merge. Treat newly reported CRITICAL vulnerabilities as blocking; fix or explicitly review exposure, do not silently set `continue-on-error`.

#### Reference image digests

Java builder/runtime images and the ClamAV scanner are pinned in `Dockerfile`, `Dockerfile.clamd`, `docs/security/clamd-image-pin.json` and Compose. Build tooling uses a pinned base, but `apt` repositories, Trivy's CVE database and Maven metadata can still evolve: **the build is not bit-for-bit reproducible**. The Trivy database is intentionally updated for current findings. `docker build --pull` in CI has been removed to avoid needlessly updating mutable references; digest pins, not `--pull`, enforce image identity.
<!-- END: src/main/resources/static/js/VENDORED.md -->

<a id="doc-docs-vex-cve-2026-107891"></a>
<!-- BEGIN: docs/VEX_CVE_2026_107891.md -->
### CVE-2026-107891 — Alpine 3.24 musl VEX handling

#### Decision

The runtime remains on Alpine 3.24 `musl 1.2.6-r3`. Alpine's security tracker
marks that branch/package revision fixed for CVE-2026-107891, while Docker
Scout can report `1.2.6-r6` as the fixed revision by comparing against a
different Alpine package branch. The release therefore records the branch
backport as a narrowly scoped OpenVEX `not_affected` assessment rather than
installing edge libc packages into the stable Alpine 3.24 runtime.

Evidence:

- Alpine security tracker: https://security.alpinelinux.org/vuln/CVE-2026-107891
- Docker VEX guide: https://docs.docker.com/scout/how-tos/create-exceptions-vex/
- Docker Scout VEX tutorial: https://docs.docker.com/learn/content/document-vulnerabilities-that-dont-affect-your-app/

#### Release implementation

`scripts/vex_release.py` generates the document after the pushed image digest is
known. It fails closed unless all of the following remain true:

- vulnerability: `CVE-2026-107891`
- status: `not_affected`
- justification: `inline_mitigations_already_exist`
- subcomponents (matching Docker Scout 1.29+ Alpine package identities):
  - `pkg:apk/alpine/musl@1.2.6-r3?arch=x86_64&os_name=alpine&os_version=3.24`
  - `pkg:apk/alpine/musl@1.2.6-r3?arch=aarch64&os_name=alpine&os_version=3.24`
- product: the exact image digest as a Docker PURL
- advisory: Alpine's CVE-2026-107891 tracker entry

Docker Scout requires the image digest as the `pkg:docker` version for an image
whose SBOM comes from an attestation. A tag-only product can load successfully
without matching the image, leaving the finding visible, so the generator never
uses the release tag as the VEX product version.

`.github/workflows/release.yml` then attaches the validated document through the
existing GHCR staging tag with the SHA-pinned `docker/scout-action`, explicitly
using OCI referrers and the `kosztyk` Scout organization. The OpenVEX product
itself remains bound to the exact immutable digest and uses predicate type
`https://openvex.dev/ns/v0.2.0`. A second Scout step verifies that the publisher
author `https://github.com/Kosztyk/clamv-webui` is explicitly trusted and that
`not_affected` findings are filtered before the release proceeds. The release
artifact inventory also includes `CVE-2026-107891.vex.json`, and
`scripts/release-assets.py` revalidates its image digest and package scope when
assembling and approving a release.

#### Docker Hub

The project's verified release workflow intentionally publishes GHCR, not
Docker Hub. VEX attestations are bound to the image in the target registry and
do not automatically appear on a separately published Docker Hub repository.
After pushing the corresponding Docker Hub image, authenticate to Docker Hub
and Docker Scout and run:

```bash
bash scripts/attach-release-vex.sh \
  docker.io/kosztyk/clamav-web-client:2.1.1 \
  2.1.1
```

The helper resolves the current immutable digest first, refuses unexpected
repositories, generates a fresh digest-scoped VEX document, validates it, and
then attaches through Docker Scout's normal attestation backend with
`docker scout attestation add --org kosztyk`. For Docker Hub the helper normalizes
`docker.io/kosztyk/...` to the short `kosztyk/...` reference before attaching; this
avoids the older full-reference `:latest` resolution problem while keeping the VEX
discoverable by `docker scout cves` and `docker scout attestation list`. It does not
push or modify image layers.

Docker Scout intentionally trusts only Docker-authored VEX by default
(`--vex-author` defaults to `<.*@docker.com>`). A plain third-party scan can
therefore show this publisher-authored VEX in the output while still counting
the CVE. To apply the assessment, explicitly trust this repository's VEX author
and filter `not_affected` statements:

```bash
docker scout attest list \
  registry://docker.io/kosztyk/clamav-web-client:2.1.1

docker scout cves \
  --org kosztyk \
  --vex-author 'https://github.com/Kosztyk/clamv-webui' \
  --only-vex-affected \
  registry://docker.io/kosztyk/clamav-web-client:2.1.1
```

With that publisher trust decision, the scan should report that VEX statements
were obtained from an attestation and CVE-2026-107891 should be filtered from
the High count. This trust requirement is a Docker Scout safety feature; the
project must not spoof a Docker-owned author merely to change default output.
If the image digest changes, generate and attach a new statement; do not reuse
the old document.

#### Reassessment triggers

Reassess and regenerate the VEX statement whenever any of these changes:

- Alpine branch or base image
- installed musl version
- image digest
- Alpine's CVE disposition
- Docker Scout's advisory mapping or VEX matching behavior

The VEX is an auditable exception for a distribution backport, not a blanket
waiver for future images.
<!-- END: docs/VEX_CVE_2026_107891.md -->

<a id="doc-docs-maintenance-issue46-service-layer-cleanup"></a>
<!-- BEGIN: docs/maintenance/ISSUE46_SERVICE_LAYER_CLEANUP.md -->
### Issue #46 — service-layer maintenance and transaction parity

Issue: https://github.com/Kosztyk/clamv-webui/issues/46

#### What changed

- Removed obsolete `ScanJobService` terminal-state methods (`finishOk`, `finishFound`, `finishError`, `markRunning`, `setQuarantinePath`). `ScanExecutionService` remains the single owner of terminal scan state and its existing FINISHED guard.
- Removed `ScanJobService` three-argument overloads. Browser `/scan/upload` and `/scan/path` now call the four-argument service methods with transport `BROWSER`, as the legacy and v1 APIs already do. Browser path requests consequently enter Spring through the annotated transactional method, not through `this` self-invocation.
- Preserved the established two-phase upload transaction design. Multipart copying/hashing happens **without** a database transaction. All prepared metadata records are flushed as **one** `@Transactional(REQUIRES_NEW)` batch in `UploadJobCommitter`, which both UI and API routes use; the associated upload artifacts are deleted on transaction rollback. Enqueue happens after commit only.
- Switched executor worker naming from `Thread.getId()` to Java 21 `Thread.threadId()`.
- Added warning-level failure logging for quarantine operations, infected source quarantines, and notification delivery. The notification warning intentionally omits raw exception messages that may embed webhook endpoints or credentials; server-side job IDs and exception types are retained.
- Scoped readability cleanup of complex identity-provider and native ClamdTop code. A project-wide formatter is **not** applied to unrelated Java files, to avoid a very large maintenance diff with accidental functional churn.

#### Acceptance-test design

`UploadBatchPersistenceTest.secondDatabaseInsertFailureRollsBackEntireBatchForUiAndApi` runs against real H2 tables. It creates a `CHECK` constraint rejecting only the second file (`reject-second.txt`) so the first row succeeds before the batch fails. It then asserts for `BROWSER`, `API_BASIC_OR_SESSION`, and `API_TOKEN` that:

1. Neither database row was committed.
2. Neither copied file remains in the private upload storage.
3. No scan was sent to the executor before committing.

`pathCreationUsesTheProxiedTransactionForBothRoutes` verifies that the path policy is executed inside a Spring-managed transaction for both browser and API sessions.

The previous `threeCopiesLeaveASingleConnectionPoolAvailableForOtherQueries` regression remains intact to prevent reintroducing a long transaction around multipart streams.

#### Validation

```bash
python3 scripts/check-issue46-service-layer.py
mvn -B -ntp '-Dtest=UploadBatchPersistenceTest,DaemonPolicyScanBoundaryTest,DisabledEngineScanTest,ConfigurationConsumerWiringTest,RateLimitSecurityIntegrationTest' test
mvn -B -ntp verify
```

This maintenance change introduces no database migration, Configuration Center setting, environment variable, or API schema change. The upload and path submission routes retain their established request/response contracts.
<!-- END: docs/maintenance/ISSUE46_SERVICE_LAYER_CLEANUP.md -->

<a id="doc-docs-issue48-ci-required-gate"></a>
<!-- BEGIN: docs/ISSUE48_CI_REQUIRED_GATE.md -->
### Issue #48 — One always-reporting GitHub CI required check

#### Why

GitHub does not produce a workflow check when a workflow is skipped by
`on.pull_request.paths` or `on.push.paths`. Requiring one of those checks
causes an unrelated PR to be permanently **Expected / Waiting**. The previous
full-source archive also contained multiple issue-specific checks; the three
historic `phase0-ci.yml`, `phase2-db-integration.yml`, and `clamctl.yml` files
referenced in old documentation were no longer present. This patch replaces
all issue-specific PR workflows with one `.github/workflows/ci.yml`.

#### Required status check

Only require **`gate`** in GitHub's branch protection/ruleset for `main`.
It is a job in the workflow named `CI` with `if: ${{ always() }}` and depends
on **all** other jobs. It fails if:

- change detection fails, supplies no output, or Git history is insufficient;
- a job selected by change detection fails, is cancelled, or is unexpectedly
  skipped;
- any job runs and fails, even if the change classifier would normally skip it;
- a declared prerequisite job is missing from the `needs` data.

The gate treats `skipped` as successful **only when the classifier expressly
marked that heavy job unnecessary**. A docs-only PR gets the same required
`gate` status as a change to a database migration. Every pull request gets
`changes`, `static`, and `gate` because the workflow itself is unfiltered.

##### Job selection

| Files changed | Selected jobs (in addition to `changes`, `static`, `gate`) |
| --- | --- |
| Documentation (`docs/**`, README, Markdown only) | None |
| `src/main/resources/db/migration/**` | Java tests, PostgreSQL/MySQL/MariaDB database matrix, Docker smoke, CodeQL |
| Other Java sources or `pom.xml` | Java tests, Docker smoke, CodeQL (and DB matrix for POM/DB sources) |
| `cli/**` Go code | Linux/macOS/Windows Go tests and vet, six-target cross-build on Linux |
| `Dockerfile*`, Compose files, entrypoint | Container smoke + Trivy critical vulnerability gate |
| Browser assets/templates | Java tests, Docker smoke, browser/Playwright checks and CodeQL |
| Manual workflow dispatch or empty diff | All jobs, fail closed |

The classifier is `scripts/ci-detect-changes.py`, using the checked-out
Git history instead of the pull-request API. PRs compare the recorded base
commit with the merge ref; pushes compare the pre-push commit with HEAD.
If the Git base cannot be retrieved, `changes` fails and `gate` rejects it.

##### Existing protection retained

- All `uses:` references pin immutable 40-character GitHub commit SHAs.
- Root permissions are `contents: read`; only CodeQL adds
  `security-events: write`.
- CI uses concurrency group `ci-${{ github.ref }}` and cancels superseded runs.
- Every job has an explicit timeout.
- Maven and Go modules are cached by the respective setup actions.
- The Docker job runs an actual image HEALTHCHECK, H2 lock cleanup, Compose
  isolation, EICAR end-to-end scan, and Trivy with `severity: CRITICAL` and
  `exit-code: '1'` before a successful gate result is possible.
- The `codeql` job analyzes Java/Kotlin as a manual build.
- Surefire/Failsafe XML, CI-only container logs, CLI executables, and Playwright
  traces are uploaded as short-retention build artifacts.

#### Migrating branch protection

1. Push the new source to a branch and open a PR. Verify `CI / gate` reports.
2. In GitHub **Settings → Rules → Rulesets** (or **Settings → Branches**),
   edit the rule protecting `main`.
3. Choose `gate` as the **only** required CI status. Remove old checks such as
   `native-clamdtop-security`, `container-smoke`, and phase-specific names.
4. Test a docs-only PR: heavy jobs should be `skipped`, and `gate` should pass.
5. Test a migration change: all database matrix legs must run, and any failure
   must make `gate` fail.

Keep review and security policies you already require; “gate only” means one
required **CI** check, not disabling required reviews or other protections.
The separate `release.yml` runs on version tags (plus manual dry-run) and is not
suitable as a required PR check. It still runs verification and Trivy.

#### Local validation

```bash
python3 scripts/check-ci-workflow.py
python3 scripts/test-ci-gate.py
python3 scripts/check-issue45-supply-chain.py
bash scripts/release-gate.sh --static-only
```

Run `mvn -B -ntp verify`, `mvn -B -ntp -Pdb-integration verify`, the Go
suite, Docker smoke and browser tests in GitHub Actions or a host with those
tools. Offline scripts cannot prove that GitHub has actually posted a check.
<!-- END: docs/ISSUE48_CI_REQUIRED_GATE.md -->

<a id="doc-docs-issue49-verified-release-pipeline"></a>
<!-- BEGIN: docs/ISSUE49_VERIFIED_RELEASE_PIPELINE.md -->
### Issue #49 — verified, tag-triggered GitHub releases

**Implementation:** `.github/workflows/release.yml` supersedes the old
`beta-prerelease.yml`. The unified pull-request workflow `ci.yml` and its
single required `gate` check from issue #48 are retained unchanged.

#### Release lifecycle and security boundary

1. A **push** of an existing canonical SemVer tag `vMAJOR.MINOR.PATCH` or
   `vMAJOR.MINOR.PATCH-PRERELEASE` starts the release workflow. Manual
   `workflow_dispatch` takes a tag name and performs **verification only**:
   draft creation and publication are both disabled for dispatched runs.
2. The initial read-only job refuses tags with a version different from the
   Maven project's own `<version>`. It resolves the tag (including annotated
   tags), verifies the tag object matches the checked-out commit, and checks
   via the GitHub compare API that the commit is on `main`.
3. The exact commit must have a **completed successful `CI` push run on `main`**
   with exactly one completed successful **`gate`** job. The most recent run is
   authoritative; a previous success cannot mask a newer failure. A PR check
   from a different branch does not qualify. If the latest CI run is pending,
   missing or red, the tag workflow fails **before any publishing**. Wait for
   main CI to finish before creating the tag.
4. Jobs pin checkout to that exact commit and execute `bash
   scripts/release-gate.sh --docker-build`, including `mvn clean verify`,
   the scanner Docker build, mandatory Playwright tests, Docker HEALTHCHECK
   smoke, a Trivy **CRITICAL** blocker, actual Compose EICAR scanning, and the
   Testcontainers database migration matrix (PostgreSQL, MySQL, MariaDB).
5. The Go job runs `go test`, `go vet` and produces **six `clamctl` binaries**:
   Linux, macOS and Windows, each for amd64 and arm64. Every binary must match
   the tag-derived version in the Go build manifest and the manifest's SHA-256.
6. The draft job, **only for push events**, waits for every prior job to
   succeed. Its write token is scoped to the draft job. It checks that the
   remote tag has not moved, downloads the immutable CI artifacts, and
   assembles the versioned application JAR, six CLI executables, the full
   tracked-source ZIP, five image evidence files (OCI index, two CycloneDX SBOMs,
   immutable image reference, and OpenVEX), and the signed CLI checksum
   manifest with its Sigstore bundle. `SHA256SUMS` covers all fifteen files.
   The checksums are independently verified before `gh release create` is
   allowed to create a **draft** release with automatically generated notes.
   Existing releases are never overwritten. Prerelease tags produce prereleases.
7. The draft remains **unpublished by default**. The publish job is enabled
   only when the repository variable `RELEASE_PUBLICATION_ENABLED` equals
   `true`. It uses the **`release` protected environment**, which **must**
   have required reviewers configured. After approval, the job rechecks the
   remote tag, downloads the draft assets, verifies all SHA-256 sums again,
   and only then sets `--draft=false`. No workflow can configure GitHub
   required reviewers on its own. **Do not enable the variable before
   configuring the environment protection.**

##### Configure protected publication in GitHub

Open **Settings → Environments → New environment**. Create `release`, add one
or more **Required reviewers**, and consider allowing deployment only from
protected tags. Review that the reviewers are active and that bypass is
restricted. After this has been configured, create the repository Actions
variable `RELEASE_PUBLICATION_ENABLED` with value `true` under **Settings →
Secrets and variables → Actions → Variables**. Without that variable, each
successful tag push produces **a draft but no public release**. You can also
publish a draft manually in GitHub after verifying the assets.

##### Correct version and tag

The current source is **`2.1.1`** in `pom.xml`, so the canonical final-release
tag is **`v2.1.1`**. Historical prerelease spellings remain historical and are
not reused. The release workflow requires the tag to match the Maven version
exactly and to point at a commit already merged into `main` with a successful
main-push `gate` run.

Before tagging, confirm that `v2.1.1` does not already exist. Use the exact commit from the successful `main` push run, even if `main` advances during verification.

```bash
git fetch origin main --tags
git tag -a v2.1.1 -m 'ClamAV Web UI v2.1.1' "${VERIFIED_MAIN_SHA:?Set VERIFIED_MAIN_SHA to the green main commit}"
git push origin v2.1.1
```

Do not move or reuse an already published release tag. To rerun verification on GitHub without creating a release, dispatch the workflow against an existing tag.

```bash
gh workflow run release.yml --ref main -f tag=v2.1.1
```

The tag must already exist in GitHub; dry-run still verifies its provenance
and executes the expensive release jobs. You may also verify policy locally:

```bash
python3 scripts/check-issue49-release.py
python3 scripts/test-issue49-release.py
bash scripts/release-gate.sh --static-only
```

A local `--static-only` check **does not certify** Maven, Docker, Go, GitHub
Actions, the database matrix, environment approvals or release assets. The
`release.yml` tag run executes these checks in GitHub CI before creating a
release draft. The GitHub CI job uploads Surefire/Failsafe, Playwright and
container logs for diagnostics on failure.

**Access:** Root `GITHUB_TOKEN` is read-only. The verifier has `actions: read`
for checking CI status; only the draft/publish jobs have `contents: write`.
GitHub Actions are SHA-pinned. No GitHub write operations are performed by
these offline source tests.

**Issue #51 extension:** The tag-only workflow now builds a multi-architecture
GHCR image after the full release tests, scans fixable HIGH/CRITICAL CVEs
on each architecture, signs the pushed digest with cosign, records CycloneDX
SBOMs and BuildKit provenance, and runs non-root/EICAR smoke on the
**published digest** before assigning stable tags or drafting the release.
See [issue #51 guide](#doc-docs-issue51-signed-ghcr-release).
<!-- END: docs/ISSUE49_VERIFIED_RELEASE_PIPELINE.md -->

<a id="doc-docs-issue50-version-consistency"></a>
<!-- BEGIN: docs/ISSUE50_VERSION_CONSISTENCY.md -->
### Issue #50 — One canonical release version

**Canonical version:** top-level `<project><version>` in `pom.xml` (currently `2.1.1`). The spelling of a git release tag is always the lowercase `v` followed by the **exact** Maven version. Historical `V1.0.0` / `V2.0.0` tags and previous release documentation are not retroactively rewritten.

#### What updates automatically

| Consumer | Implementation |
|---|---|
| Maven JAR name | Maven `<project><version>` |
| Spring Boot `/actuator/info` build metadata | Already-generated `spring-boot-maven-plugin:build-info` |
| Application `clamav.app.version` | Maven resource filter: `@@project.version@@` in `src/main/resources/application.properties` |
| OpenAPI `info.version` | Maven resource filter for `src/main/resources/openapi/clamav-v1.yaml`; published resource from JAR is generated from POM |
| Login/footer and unauthenticated setup page | Maven-filtered version placeholders; Thymeleaf binds the running app version |
| Template JS/CSS cache busting | Runtime `${appVersion}` instead of a manually-maintained numeric query suffix |
| `clamctl` binary version | `cli/tools/build.go` reads `../pom.xml`, injects version through `-ldflags=-X main.version=...`, and rejects conflicting `-version` |
| CLI `User-Agent` | Uses the actual executable/application version, not a second literal |
| Docker Compose / local build scripts | Stable local tag `clamav-web-client:local`; user-overridable `CLAMAV_WEBUI_IMAGE_TAG`, no fictitious release version |
| README | Identifies POM as canonical; historical issue write-ups remain historical |

Only the six explicitly listed Maven resources are filtered. The delimiter is `@@` with Maven's default delimiters disabled, so **Spring `${CLAMAV_...}` and Thymeleaf `@{...}` expressions are not substituted by Maven**. The original runtime file under `conf/` is not filtered or shipped; never store credentials in source files.

#### Release procedure

The root `<project><version>` is `2.1.1`. For a future release, change this element and leave the Spring Boot parent version independent. Review versioned release examples and package defaults, then run the checks below.

```bash
python3 scripts/check-versions.py
python3 scripts/test-issue50-versions.py
mvn -B -ntp clean verify
python3 scripts/check-versions.py --verify-built
(cd cli && go run ./tools/build.go -targets linux/amd64)
```

After merging to `main`, wait for the successful required `gate` check and create a `v2.1.1` tag (never an uppercase `V`). `.github/workflows/release.yml` rejects a tag that differs from the POM or lacks a successful `main` gate, then verifies the full release build and package checksums. Maven and the Go build supply the application, OpenAPI and CLI versions. Update README, release notes, deployment examples and packaging scripts for the new release.

When building a local Compose image:

```bash
docker compose build clamav-web-client
docker compose up -d
```

The local image tag is `clamav-web-client:local` unless `CLAMAV_WEBUI_IMAGE_TAG` is set in your deployment environment. This is deliberately separate from the release's `vX.Y.Z` Git tag. For a versioned published image, use an explicitly approved/tagged release artifact rather than overwriting the local tag.

#### Failure-mode acceptance tests

```bash
python3 scripts/check-versions.py --tag v2.1.1
# PASS — tag and current POM version match.

python3 scripts/check-versions.py --tag v2.1.0
# FAIL — tag/POM mismatch on the 2.1.1 source.
```

The regression suite simulates a POM-only bump and proves that no downstream version sources require manual modification. It intentionally corrupts the app version, OpenAPI, CLI, Compose, README and release gate independently and verifies each failure. With `--verify-built` the checker also inspects Maven-filtered `target/classes` to catch misconfigured resource filtering, missing files, or stale values.

#### Test boundaries

The offline checker, adversarial fixtures, CI YAML parsing and release-gate static mode can run without Maven/Docker. **The Maven resource filtering build, Java/Spring runtime metadata, Docker smoke and full Go CLI tests require Maven, Docker and the Go toolchain from `cli/go.mod` on a runner** and must be verified in CI before releasing. Never treat successful source checks as proof of a complete release build.
<!-- END: docs/ISSUE50_VERSION_CONSISTENCY.md -->

<a id="doc-docs-issue51-signed-ghcr-release"></a>
<!-- BEGIN: docs/ISSUE51_SIGNED_GHCR_RELEASE.md -->
### Issue #51 — GHCR multi-architecture, scanned and signed release images

ClamAV Web UI uses `pom.xml` as the version source. The protected `gate` check
(issue #48), tag validation, full release gate, database matrix and `clamctl`
release builds (issues #49/#50) **must all succeed** before a release workflow
may obtain registry write credentials. The separate `release` environment and
`RELEASE_PUBLICATION_ENABLED` still control making a GitHub *draft release*
public. **GHCR image publication happens earlier**, only after the checks
below; GitHub Packages visibility is configured separately.

#### Container release lifecycle

1. `release.yml` runs only for tags `vMAJOR.MINOR.PATCH[-prerelease]` and
   accepts manual `workflow_dispatch` **only as a dry-run**. It verifies the
   exact git tag against POM, main ancestry and the most recent successful
   `main`-push `gate`. It rechecks the remote tag before any registry write.
2. The normal Maven/Java, browser, Testcontainers (PostgreSQL, MySQL,
   MariaDB), Docker/EICAR, Trivy CRITICAL, and six-platform Go checks run.
3. Only `image-publish` has `packages: write`. This job and the separate CLI
   signing job use `id-token: write` for keyless signatures. Image builds use
   SHA-pinned QEMU/Buildx/login/build-push actions.
   It publishes an **intermediate staging tag** with two native platforms,
   `linux/amd64` and `linux/arm64`, plus BuildKit SPDX SBOM and
   `provenance: mode=max` SLSA provenance attestations. Java and scanner base
   images in the Dockerfiles are pinned by digest.
4. The pushed **index digest**, not a locally built tag, is inspected. Its OCI
   manifests must contain BOTH platforms and attestation manifests. Trivy
   v0.70.0 scans the **pushed digest twice** (one scan per architecture),
   failing on *fixable* `HIGH`/`CRITICAL` OS and library CVEs. An unavailable
   scanner, registry or vulnerability database fails the release.
5. Trivy exports a CycloneDX JSON SBOM for each architecture. `cosign sign`
   creates a keyless OIDC signature over the **pushed immutable index digest**;
   `cosign attest --type cyclonedx` attaches the SBOMs. `cosign verify` and
   `cosign verify-attestation` check certificate identity and issuer.
6. CI performs an explicit `docker pull --platform linux/amd64` of the
   **pushed digest**. It selects that exact reference through
   `CLAMAV_WEBUI_IMAGE_REF` in the existing Compose file; `docker compose up
   --no-build --pull never` cannot silently rebuild or pull an unrelated tag.
   CI checks the running container's original image reference, then invokes
   the **existing** `scripts/smoke-non-root.sh` and `scripts/smoke-eicar.sh`.
7. **Only after the smoke tests pass**, the workflow applies release aliases
   to the same OCI index and confirms each alias resolves to the exact digest.
   Beta/pre-release tags use **only their exact version**; stable releases
   use `X.Y.Z`, `X.Y`, and `latest`. A failed job cannot reach the draft stage.
8. The image digest/aliases, both CycloneDX SBOMs, and OCI manifest become
   checksummed GitHub release assets alongside the JAR, six CLI files and
   full tracked-source archive. Draft creation and protected publication
   repeat digest signature checks. `SHA256SUMS` covers the complete modern release payload: **15 payload assets** (JAR, six CLI binaries, source ZIP, five image/VEX evidence files, and two signed-CLI evidence files). Together with `SHA256SUMS` itself, the release contains 16 files.

Note: BuildKit's provenance and SPDX SBOM are native OCI attestations, while
additional CycloneDX SBOM attestations are signed through Sigstore. Image
provenance is generated by the BuildKit build, not fabricated by a release
metadata script. The image evidence JSON records the digest, tag, and policy;
its claims are independently validated by the CI steps.

#### Deploy with Docker Compose

Use the [published-image Compose example](docker-compose.ghcr.yml), which
runs the Web UI against an existing reachable clamd daemon. **The example does
not package a second clamd process in the Web UI.**

```bash
export CLAMAV_WEBUI_RELEASE_VERSION=2.1.1
export CLAMAV_HOST=192.0.2.73                   # example: set your actual clamd host
# First verify the release's version, signature and SHA256SUMS before deployment.
docker compose -f docker-compose.ghcr.yml pull
docker compose -f docker-compose.ghcr.yml up -d --no-build
```

For a **digest-pinned** deployment using the existing Compose file, set:

```bash
export CLAMAV_WEBUI_IMAGE_REF='ghcr.io/kosztyk/clamav-web-client@sha256:<actual_digest_from_image-reference.json>'
docker pull "$CLAMAV_WEBUI_IMAGE_REF"
docker compose up -d --no-build --pull never
```

Replace the `<actual_digest...>` placeholder with the release's 64-hex SHA.
`CLAMAV_WEBUI_IMAGE_REF` is optional; without it, the source Compose file still
builds and runs `clamav-web-client:local`, as before. The `clamav/clamav:1.5.5`
scanner digest in the source Compose is currently documented as **amd64-only**;
validate companion scanner images separately for other architectures. This
is not a limitation of the **multi-arch Web UI** image itself.

#### Verify the published image signature manually

For a public package, unauthenticated `docker pull` should succeed. GitHub
Packages may initially create a **private** package; in that case the owner
must set GHCR package visibility to public in GitHub's package settings, or
call `docker login ghcr.io` for authorized pulls. Use the actual published
digest in the commands:

```bash
IMAGE='ghcr.io/kosztyk/clamav-web-client@sha256:<actual_64_hex_digest>'
TAG='v2.1.1'
COSIGN_IDENTITY="https://github.com/Kosztyk/clamv-webui/.github/workflows/release.yml@refs/tags/$TAG"
cosign verify \
  --certificate-identity "$COSIGN_IDENTITY" \
  --certificate-oidc-issuer https://token.actions.githubusercontent.com \
  "$IMAGE"
cosign verify-attestation --type cyclonedx \
  --certificate-identity "$COSIGN_IDENTITY" \
  --certificate-oidc-issuer https://token.actions.githubusercontent.com \
  "$IMAGE"
```

For stable `v2.1.1`, the expected tags are `2.1.1`, `2.1`, `latest`.
Prereleases receive only a prerelease-specific alias.

Publication of the GitHub draft is separate and requires either a manual publication or the approved [protected workflow](#doc-docs-issue49-verified-release-pipeline). GHCR tags do not redeploy production. The previous Docker Hub
image `kosztyk/clamav-web-client:v2` is not modified by this workflow.

#### Source checks and runtime requirements

```bash
python3 scripts/check-issue51-container-release.py
python3 scripts/test-issue51-image-release.py
python3 scripts/test-issue51-policy.py
bash scripts/release-gate.sh --static-only
```

These are offline policy/unit checks, **not proof** of publication. The live
acceptance criteria require a complete GitHub Actions tag run on `main`,
GitHub Packages permission, working Trivy databases, OIDC/Sigstore and
Buildx/QEMU, plus an active clamd scanner. Do not close issue #51 until an
actual tag pull, cosign verification and published-digest smoke test succeed.


#### CVE-2026-107891 OpenVEX evidence

The release job generates `artifacts/image/CVE-2026-107891.vex.json` only after
the immutable multi-architecture image digest exists. The product identifier is
digest-scoped (`pkg:docker/...@sha256:...`) and the sole subcomponent is exactly
qualified Alpine 3.24 `musl 1.2.6-r3` package PURLs for both `x86_64` and `aarch64`. The statement is `not_affected` with
`inline_mitigations_already_exist`, documenting Alpine 3.24's backported fix.

The workflow validates the document locally and then uses the SHA-pinned Docker
Scout action to attach it through the existing staging tag via OCI referrers
(`organization: kosztyk`, `referrer: true`) while the VEX product remains bound
to the exact pushed digest, with predicate type `https://openvex.dev/ns/v0.2.0`.
A follow-up Scout CVE check explicitly trusts the publisher VEX author and filters
`not_affected` findings. A failure to generate, validate, attach, or apply the VEX
statement blocks the image release. The same JSON is carried
into the signed-image artifact and the checksummed GitHub release assets.

For a separately published Docker Hub copy, the GHCR attestation does not move
across registries. Run `scripts/attach-release-vex.sh` against the Docker Hub
reference after that image is pushed. See [CVE-2026-107891 — Alpine 3.24 musl VEX handling](#doc-docs-vex-cve-2026-107891).
<!-- END: docs/ISSUE51_SIGNED_GHCR_RELEASE.md -->

<a id="doc-docs-issue52-security-scanning-gates"></a>
<!-- BEGIN: docs/ISSUE52_SECURITY_SCANNING_GATES.md -->
### Issue #52 — Security scanning with a single required CI gate

#### Scope

Issue #52 extends the unified required `gate` introduced in issue #48 instead of
adding path-filtered, independently required workflows. `.github/workflows/ci.yml`
triggers on every pull request, every push to `main`, manual dispatch, and Monday
at 04:17 UTC. The scheduled scan performs a full sweep even without changed files.
**Only `gate` should be configured as a required GitHub status check.**

| Gate job | Engine / version | Behavior on a regular PR | Failure policy |
|---|---|---|---|
| `secrets` | Gitleaks 8.30.1 (Go module-pinned) | Every PR; checked-out tree and PR commits | Blocks on matches, errors or failed generated-token self-test |
| `workflow-lint` | actionlint 1.7.12, hadolint-action v3.3.0 by SHA | Every PR | actionlint errors and hadolint **error-level** findings block |
| `dependency-vulns` | OSV-Scanner v2.2.1 (Go module-pinned) | Every non-doc-only PR, main push and weekly run | Any nonsuppressed known vulnerability blocks, including LOW/MEDIUM (stricter than requested HIGH/CRITICAL) |
| `filesystem-vulns` | Trivy v0.70.0 via SHA-pinned action | Every non-doc-only PR, main push and weekly run | Fixable HIGH/CRITICAL OS/library vulnerabilities block |
| `docker-smoke` | Trivy v0.70.0 | Docker-impacting PRs, main changes and weekly run | CRITICAL including unfixed **and** fixable HIGH/CRITICAL block; Docker EICAR/non-root smoke preserved |
| `codeql-*` | GitHub CodeQL v3.30.0 SHA-pinned | Source changes, and weekly full run | Java, JavaScript/TypeScript and Go analysis must complete; failures block `gate` |

Docs-only PRs continue to execute `static`, `secrets`, `workflow-lint`,
`changes` and `gate`, while skipping heavyweight scans after explicit change
detection. A failed or cancelled scanner **always fails** the gate even if its
scope is normally filtered; an unexpectedly skipped required scanner also
fails. The CI root `permissions` remains `contents: read`; CodeQL receives
`security-events: write` only within its dedicated job. All GitHub marketplace
Action references are full reviewed commit SHAs. Maven/Go caches are enabled.

#### Dependency suppression policy

`osv-scanner.toml` defaults to **zero exclusions**. OSV runs recursively over
the application and `cli/` dependencies. Exceptions are possible only for a
specific vulnerability ID and must include a descriptive, reviewed `reason`
(20+ characters) and an unexpired `effectiveUntil` date. Broad package ignores
are forbidden by `scripts/check-issue52-security-gates.py`. Every exception
should link its risk assessment and be revisited before expiry. Never add an
exception merely to make CI green; update vulnerable dependencies instead.

Dependabot checks the root Maven project, Docker references, GitHub Actions and
`cli/` Go modules each week. Vendored browser assets are intentionally *not*
under npm; [Vendored browser libraries (issue #45)](#doc-src-main-resources-static-js-vendored) retains the self-hosted
jQuery 3.7.1, Bootstrap and xterm hashes and human-managed update process.
Hashes are integrity evidence, not vulnerability clearance. Review vendored
library advisories separately.

#### Release protection

The tag-triggered `release.yml` still refuses any tag not referencing a `main`
commit with a green `gate`. It additionally repeats Trivy filesystem and
candidate image scans at release time, checking fixable HIGH/CRITICAL findings,
while retaining the older CRITICAL-unfixed scan. The issue #51 multi-platform
GHCR flow then scans the actual pushed digest and performs keyless Cosign
signing, SBOM/provenance attestation, signature verification, and post-push
EICAR/non-root smoke tests against the digest before promotion.

#### How to verify the acceptance criteria on GitHub

1. Push this complete source on a branch and open a PR. In **Actions → CI**, the
   selected security jobs should appear individually and contribute to `gate`.
2. For a secret-scanner acceptance test, use an **isolated throwaway test branch**
   with an obviously fake `ghp_`-format value (never a genuine token). Confirm
   `secrets` and `gate` fail, then delete the test branch. CI also generates a
   nonfunctional secret pattern in a temporary directory and verifies Gitleaks
   rejects it on *every* run.
3. For the dependency scanner acceptance test, on a separate throwaway branch,
   add a disposable Maven dependency with a documented known CVE (e.g. the
   historical `org.apache.logging.log4j:log4j-core:2.14.1`) and confirm OSV
   reports the advisory and `dependency-vulns` / `gate` fail. Never ship the
   test dependency. Scanner results depend on the current OSV advisory data.
4. Try a docs-only PR: heavyweight conditional checks may skip; the consistent
   `gate` must still report. A migration PR must also trigger the 3-database
   matrix; the new security jobs do not replace existing CI coverage.
5. In **Settings → Rules → Rulesets**, require only `gate` on `main`.

#### Offline tests, limitations and troubleshooting

```bash
python3 -m pip install PyYAML==6.0.2
python3 scripts/check-ci-workflow.py
python3 scripts/test-ci-gate.py
python3 scripts/check-issue52-security-gates.py
python3 scripts/test-issue52-security-gates.py
python3 scripts/check-issue45-supply-chain.py
```

These tests verify wiring, pins, suppression governance and adversarial gate
semantics **without executing CVE databases or scanners**. They do not certify
that Maven, Docker, CodeQL, Trivy, Gitleaks, OSV, or the GitHub runners pass.
Actual scanner execution (including false-positive triage) happens only when
CI is pushed. Do not suppress scanner failures using `continue-on-error`,
`exit-code: 0` or permissive ignore files. CI intentionally fails closed.

**Note:** Installing Go scanners in CI uses version-pinned Go modules, not
mutable third-party container tags. The tools' transitive dependencies are
resolved by Go's module integrity mechanism. Hadolint uses an Action pinned
by full Git commit SHA; its `failure-threshold: error` blocks lint errors while
warnings remain informational to avoid changing the application's existing
Dockerfile package-installation semantics without a separate review.
<!-- END: docs/ISSUE52_SECURITY_SCANNING_GATES.md -->

<a id="doc-docs-issue53-java-quality-gates"></a>
<!-- BEGIN: docs/ISSUE53_JAVA_QUALITY_GATES.md -->
### Issue #53: Java quality gates

This change extends the **single required GitHub Actions `gate`** from issue #48. It does not introduce a separately required check or change application, database, or Configuration Center behavior.

#### What runs

| Where | Enforcement | Generated evidence |
|---|---|---|
| `java-tests` (Temurin 21 and 25) | `mvn clean verify`, tests, JaCoCo `check` | Surefire, Failsafe, `target/site/jacoco/`, `target/jacoco.exec` |
| `java-quality` (Temurin 21) | Maven Enforcer convergence, SpotBugs with FindSecBugs, PMD, Spotless `check` | `target/spotbugsXml.xml`, `target/pmd.xml` |
| Release `release-tests` | Maven full gate then CI quality profile, Spotless | release test and static-analysis artifacts |
| `gate` | Reject failed, cancelled or unexpectedly skipped `java-quality` and `java-tests` | always-reporting required status |

The Maven Enforcer plugin runs basic requirements in **ordinary** `mvn verify`: Maven 3.9+, Java 21+, no duplicate dependency declarations, and no SNAPSHOT dependency in non-SNAPSHOT releases. The `ci-quality` Maven profile adds dependency convergence; a nonconverging dependency tree fails CI.

Java 17 is **not** a compatible build target in this branch: `pom.xml` sets `java.version` to 21 and production uses Java 21 APIs. A 17/21 test matrix would fail by design. The CI matrix instead validates the production JDK **21** and forward-compatibility JDK **25**; the Docker runtime remains JDK 21. JaCoCo 0.8.16 supports both. The Docker builder uses Maven 3.10.2 and JDK 25 LTS to compile for Java 21. CI separates the Maven cache for clean verification from package-only jobs to ensure the clean plugin is available.

#### JaCoCo coverage policy

JaCoCo enforces an 82% application line-coverage floor. CI compares the actual coverage report with the PR or push base when application or Maven inputs change. A drop greater than 0.01 percentage point fails the relative check. The Mockito Java agent remains enabled in test forks.

The DB migration jobs set `-Djacoco.skip=true` for their Failsafe integration-test subsets. Coverage remains mandatory in the full Java test jobs, both Maven builds in `java-quality`, and release validation.

#### Existing static-analysis debt and formatting

The cumulative revision applies Google Java Format to all Java source and test files. Spotless 3.12.0 checks subsequent changes against the exact PR or push base and the release job checks the tagged commit against its first parent. Run `mvn -B -Pci-quality -Dspotless.ratchet.ref=origin/main spotless:apply` from a Git checkout to format your changes.

The Maven `ci-quality` profile generates SpotBugs 4.10.5.0 with FindSecBugs 1.14.0 and PMD 3.28.0 reports. The `java-quality` job also analyzes the exact PR or push base with the same rules. `scripts/issue53-compare-quality.py` rejects findings above the existing counts in the base or the reviewed `config/java-quality-baseline.json`. The comparison keys use rules, classes and members for SpotBugs and rules and file paths for PMD, ignoring changes in line numbers. Missing or incomplete reports and scanner failures block CI. FindSecBugs disables `OverlyPermissiveFilePermissionDetector` because the detector crashes in the analyzer. Integration tests exercise the file permissions.

#### Running the gates

Within a full Git checkout (not the source ZIP alone):

```bash
# Full JDK 21 test and coverage build.
mvn -B -ntp clean verify

# Static report generation, convergence and changed-file format enforcement.
git fetch origin main
mvn -B -ntp -Pci-quality verify spotless:check

# Deterministic offline wiring, negative tests and baseline comparator checks.
python3 scripts/check-issue53-java-quality.py
python3 scripts/test-issue53-java-quality.py
```

To compare the new SpotBugs/PMD findings against a historical commit, `java-quality` does the following automatically:

1. Determines the immutable PR base or previous main commit SHA, then creates a detached temporary Git worktree.
2. Injects the **candidate** `ci-quality` Maven profile and aligns the JaCoCo version in the baseline POM to keep scanner versions and rules identical, without changing the historical commit.
3. Builds each revision with `-Pci-quality verify` and tests enabled. Maven Enforcer runs on the candidate, and the baseline build uses `-Denforcer.skip=true` to allow historical dependencies. JaCoCo continues to enforce the Maven floor in both builds.
4. Requires valid `spotbugsXml.xml` and `pmd.xml` reports from both revisions; rejects any new findings. Uploads candidate reports even on failure.

#### CI acceptance checks and limitations

- A formatting violation in a changed Java file must fail `java-quality` and thus `gate`.
- New SpotBugs, FindSecBugs, or PMD findings must fail compared with the base, even if the total number of findings drops elsewhere.
- Dropping below the JaCoCo threshold must fail the JDK 21/25 test jobs and thus `gate`.
- Dependency convergence violations and non-release dependencies in a release are build errors.
- A documentation-only PR can skip Java jobs while retaining the same `gate` check.

The comparison consumes native SpotBugs XML and PMD XML. It blocks unreadable or incomplete reports and findings above the audited counts in `config/java-quality-baseline.json` or the same-rule base checkout. FindSecBugs 1.14.0 crashes while analyzing the POSIX permission helper with its `OverlyPermissiveFilePermissionDetector`. The profile omits that detector and relies on upload-mode and isolation tests for this behavior.
<!-- END: docs/ISSUE53_JAVA_QUALITY_GATES.md -->

<a id="doc-docs-issue54-cli-quality-signed-release"></a>
<!-- BEGIN: docs/ISSUE54_CLI_QUALITY_SIGNED_RELEASE.md -->
### Issue #54 — Go CLI security, reproducibility and signed checksums

Review the [CI run](https://github.com/Kosztyk/clamv-webui/actions/workflows/ci.yml) for the exact release commit. The [tag workflow](https://github.com/Kosztyk/clamv-webui/actions/workflows/release.yml) handles release signing.

#### Unified CI gate

On CLI changes (`cli/`, relevant scripts, the canonical `pom.xml`, or either CI/release workflow), the existing `gate` requires:

| Job | Checks | Output |
|---|---|---|
| `cli-test` | Go 1.25 module with the Go 1.26.12 toolchain from `cli/go.mod`; Linux/macOS/Windows unit tests and `go vet`; Linux race detector, `staticcheck` 2026.1, `govulncheck` v1.1.4 | Test failure status, blocks `gate` |
| `cli-build` | Twice independently compile every supported Linux/macOS/Windows amd64/arm64 executable using the exact POM version | `cli/dist/`, JSON manifest, six-entry SHA256SUMS |
| `cli-integration` | Download CI binary artifact, verify all SHA-256 hashes and Linux `--json --version`; package the actual Spring JAR and run `TestSpringApplication` against an isolated fake ClamD | Validates real CLI/API compatibility and scanner behavior |

These jobs depend on one another; a skipped or failed CLI job is not a passing `gate`. Documentation-only PRs still run lightweight checks without cross-compiling. Workflow/Go dependency changes trigger CLI validation; old `go-cli` is replaced. Third-party Actions remain pinned by commit SHA and Go dependency caching uses `cli/go.sum`.

#### Deterministic Go release builds

`python3 scripts/issue54-cli-repro.py --out cli/dist` derives the version exclusively from the root `pom.xml` and `SOURCE_DATE_EPOCH` from the exact source commit timestamp (`git show -s --format=%ct HEAD`). It runs `go run ./tools/build.go` **twice** in fresh directories, with the same toolchain and environment: `-trimpath`, disabled VCS stamping, `-ldflags=-s -w -buildid= -X main.version=VERSION`, `CGO_ENABLED=0`, `GOTOOLCHAIN=local`, empty `GOFLAGS` and the fixed `SOURCE_DATE_EPOCH`. All six binary hashes, their CLI manifests and the generated SHA256SUMS must match byte-for-byte. A mismatch stops the job without publishing artifacts. The native Linux/amd64 executable is executed with `--json --version` and must report exactly the canonical version.

This is a reproducibility check **on one pinned CI environment and toolchain**, not a guarantee of byte-identical output across unrelated compiler versions or operating systems.

#### Signed release assets

The release workflow separates `release-cli-test`, `release-clamctl-build`, `release-cli-integration`, and `release-cli-sign-checksums` jobs. Every job is gated on the exact tag's verified `main` commit. The signing job has `contents: read` and `id-token: write` only; it downloads the tested binaries, independently hashes them into a deterministic six-line **`clamctl-SHA256SUMS`** manifest (flat release-asset filenames), and invokes:

```bash
cosign sign-blob --yes --new-bundle-format \
  --bundle artifacts/cli-sign/clamctl-SHA256SUMS.sigstore.json \
  artifacts/cli-sign/clamctl-SHA256SUMS
```

Cosign uses GitHub OIDC keyless signing; no repository signing key or private-key secret is required. The signing identity is restricted to the **exact tag-triggered** `.github/workflows/release.yml` path and the GitHub OIDC issuer. The draft and approved publication jobs reverify **the signature, signer identity and SHA-256 data**, not just the existence of the bundle. The image-signing and digest-smoke workflow from issue #51 remains required.

The automated release workflow includes all six CLI executables, `clamctl-SHA256SUMS`, `clamctl-SHA256SUMS.sigstore.json`, and the release-wide `SHA256SUMS`. The checks in `scripts/release-assets.py` cover the signed CLI inventory and its bundle. Check the GitHub release's assets for signed binaries and their verification files. [Release notes](#doc-docs-releases-v2-1-1)

##### Verification by users

Download the six CLI binaries and both `clamctl-SHA256SUMS*` assets from the same release. On macOS or Linux, install Cosign, save these assets in the extracted source root beside `scripts/` and run the following from that root.

```bash
export GITHUB_REPOSITORY=Kosztyk/clamv-webui
bash scripts/issue54-verify-cli-signature.sh \
  clamctl-SHA256SUMS clamctl-SHA256SUMS.sigstore.json v2.1.1
sha256sum -c clamctl-SHA256SUMS
```

On macOS use `shasum -a 256 -c clamctl-SHA256SUMS`. Check a specific file with `sha256sum` or `shasum -a 256` if not all six are downloaded. The verification fails for missing bundles, altered checksums, a wrong signing issuer, or a different GitHub repository/tag. For production deployments also verify the separate GHCR image signature as documented in issue #51.

#### Tests and limitations

`python3 scripts/check-issue54-cli-quality.py` validates workflow wiring, dependencies, tool versions, signing stages and the required CI gate. `python3 scripts/test-issue54-cli-quality.py` runs positive/negative tests for detached checksum manifests, tampered binaries, wrong/missing signatures, CI-policy bypass attempts and unsigned release assets. `scripts/release-gate.sh` invokes both checks, but its `--static-only` option does **not** certify the real Go build or Sigstore signing.

**Acceptance requires a live GitHub CI run:** Go staticcheck and govulncheck succeed, both deterministic builds match for all six binaries, and the real Spring integration passes. A tag-triggered release must produce the detached Sigstore bundle and independent verification in both draft and protected-approval jobs. A deliberate synthetic failing CLI change should turn `gate` red; a tampered detached checksum must fail verification. No tag or GitHub release is created by adding these source files alone.
<!-- END: docs/ISSUE54_CLI_QUALITY_SIGNED_RELEASE.md -->

<a id="doc-docs-issue55-api-contract-gate"></a>
<!-- BEGIN: docs/ISSUE55_API_CONTRACT_GATE.md -->
### Issue #55 — API v1 contract, response validation and breaking-change gate

The packaged OpenAPI version for this release is `2.1.1`. The public route prefix remains `/api/v1`.

#### Why this is necessary

The published `src/main/resources/openapi/clamav-v1.yaml`, Spring REST controllers and the Go `clamctl` client were maintained separately. A removed path, narrowed response or renamed field could break existing automation while individual Java and Go tests passed.

#### Required CI checks

The existing path classifier exposes `changes.outputs.api`. OpenAPI spec, `ApiV1Controller`/`ApiTokenAdminController` or other v1 Java handlers, Go CLI source, CI/release workflow and API contract policy changes activate **`api-contract`**. All API/controller edits also activate `cli-test`, `cli-build`, `cli-integration`, and Java tests, so the actual Go binary is exercised against an actual built Spring JAR.

`api-contract` executes the following checks; all are blocking:

1. **`scripts/issue55-api-contract.py`**: parses the OpenAPI YAML with PyYAML, checks every controller `@*Mapping` pair, verifies that `clamctl` calls documented endpoints, validates success response schemas and protected required JSON keys. This is a fast source inventory, **not** a substitute for the Spring runtime test.
2. **Spectral** (`@stoplight/spectral-cli@6.17.1`, Node 22): lints the OpenAPI 3.0 document under `.spectral.yaml` (`extends: spectral:oas`, required OAS schema validation), failing at severity ERROR or higher. Historically omitted operation IDs and descriptions do not become release blockers solely due to formatting policy.
3. **oasdiff v1.11.8** runs `oasdiff breaking --fail-on WARN` against the previous stable release's resolved commit and, for PR/push runs, the event's base SHA. Only warnings explicitly listed in `config/oasdiff-reviewed-warnings.txt` are ignored.
4. **Spring MockMvc/JUnit**: `Issue55OpenApiContractIntegrationTest` runs in the Java JDK 21/25 tests, introspects Spring `RequestMappingHandlerMapping` to compare actual route/method registrations, compares Java DTO record fields with OpenAPI schemas, and validates actual JSON against the resolved OpenAPI schema for GET success and HTTP 201/400/404 responses. Required fields, types, arrays, enums, `$ref`, nullable fields and timestamps are checked.
5. **Go CLI integration**: the existing `scripts/test-clamctl-integration.py` runs an actual CLI artifact against a real isolated Spring server with fake ClamD. The CLI job is required by the same always-reporting `gate` on any API/controller change.

The final GitHub branch protection check remains **only `gate`**. A docs-only PR still runs the static validators and receives an unconditional `gate`, without the heavy API/Java/CLI jobs. The existing supply-chain security scans, Java quality gates, signed releases and GHCR digest verification remain intact.

#### Breaking-change policy

CI and release checks resolve the previous published stable release with `scripts/issue58-resolve-predecessor.py --stable-only` and record its immutable commit in `artifacts/api-contract/predecessor.json`. For the 2.1.1 patch, the comparison is against v2.1.0. The historical `V2.0.0` fallback and `docs/api-baselines/issue54-clamav-v1.yaml` snapshot do not replace the resolved baseline.

`oasdiff` treats removal of a path or method, deleting an expected response field, incompatible parameter/schema changes or response code removals as incompatibilities. Errors and unreviewed warnings **fail the job and block a release**. The policy intentionally requires fixing the incompatibility or publishing a new versioned API route; simply increasing the artifact version does **not** silently exempt a breaking change to the stable `/api/v1` contract. If a future major version intentionally breaks clients, it must be introduced under a new versioned prefix with its own explicit contract and baseline.

`artifacts/api-contract/previous-release.txt` and `change-base.txt` contain oasdiff evidence and are uploaded as a CI artifact where available. An inaccessible release tag, invalid SHA, missing comparator, unparsable contract or failed command is a **hard failure**, not an automatic pass.

#### Source and runtime changes

- Expanded the OpenAPI response schemas for database readiness, failed ClamD health, job progress, upload/path acceptance, audit pagination and token issuing/listing; explicit `required` keys for stable DTOs and errors.
- Added a test-only SnakeYAML dependency for reading **the actual Maven-filtered OpenAPI resource** in MockMvc tests. Production dependencies and routes remain unchanged.
- No new API endpoint, Configuration Center setting, authentication bypass, Flyway migration, Docker environment variable or runtime configuration is introduced.

#### Local validation

```bash
python3 -m pip install 'PyYAML==6.0.2'
python3 scripts/issue55-api-contract.py
python3 scripts/check-issue55-api-contract.py
python3 scripts/test-issue55-api-contract.py

# On a workstation with Node 22, the CLI Go toolchain and Maven installed:
npx --yes --package=@stoplight/spectral-cli@6.17.1 spectral lint \
  --ruleset .spectral.yaml --fail-severity error \
  src/main/resources/openapi/clamav-v1.yaml
go install github.com/oasdiff/oasdiff@v1.11.8
python3 scripts/issue58-resolve-predecessor.py --stable-only --output artifacts/api-contract/predecessor.json
previous="$(python3 -c 'import json; print(json.load(open("artifacts/api-contract/predecessor.json"))["commit_sha"])')"
python3 scripts/issue55-api-breaking.py --previous-tag "$previous" --oasdiff "$(go env GOPATH)/bin/oasdiff"
mvn -B -ntp '-Dtest=Issue55OpenApiContractIntegrationTest,ApiV1ContractIntegrationTest,ApiV1SecurityIntegrationTest' test
mvn -B -ntp clean verify
```

For the historical release check, run commands inside a real Git checkout with access to the full history and tags. The supplied source ZIP alone does not contain `.git` history and cannot perform tag-based `oasdiff` comparison without a repository clone. The `v2.1.1` release must be based on the exact green CI commit and the Maven version is already `2.1.1`, consistent with issue #50.

#### Acceptance testing

- Removing a route from OpenAPI, a Java controller, or the Go client fails CI (static or runtime contract).
- Removing a protected response property from the schema fails the fast inventory, and dropping/renaming one of the Java DTO properties fails the MockMvc/JUnit contract check.
- A real incompatible change relative to the preceding stable release or the PR base produces a blocking `oasdiff breaking --fail-on WARN` status.
- The actual `cli-integration` test is selected and must succeed on controller/spec changes.
- The release workflow repeats Spectral and oasdiff before JAR, signed CLI or GHCR release publication.
<!-- END: docs/ISSUE55_API_CONTRACT_GATE.md -->

<a id="doc-docs-issue56-release-process-and-source-privacy"></a>
<!-- BEGIN: docs/ISSUE56_RELEASE_PROCESS_AND_SOURCE_PRIVACY.md -->
### Issue #56 — release governance and internal-address privacy

#### Scope

The new root-level [ClamAV Web UI — maintainer release procedure](#doc-release) is the maintainer's single
release checklist. [Changelog](#doc-changelog) tracks user-visible
changes, `.github/release.yml` configures GitHub's generated release-note
categories, [Pull request checklist](#doc-github-pull-request-template) collects review evidence,
[Security policy](#doc-security) provides coordinated private disclosure,
and `.github/CODEOWNERS` identifies security-sensitive files for code-owner review.

##### GitHub settings that source cannot activate

The following must be configured and verified by a repository administrator:

1. **Settings → Code security → Private vulnerability reporting → Enable.**
   Verify a reporter can access the private reporting UI. The policy file
   and URL alone do not enable private reporting. The connected GitHub
   integration cannot change this setting.
2. **Settings → Rulesets / Branches:** require the single `CI / gate` check;
   enable code-owner review only when there is an eligible reviewer other than
   the PR author. The `CODEOWNERS` file alone cannot enforce approval.
3. **Settings → Environments → release:** configure required reviewers,
   then enable the `RELEASE_PUBLICATION_ENABLED=true` Actions variable if
   automated draft publication is desired.

Do not publish from an unapproved commit or manually skip signature checks.

#### Source-address inventory and remediation

The **issue #55 complete source** was inspected with a strict RFC1918 IPv4
matcher. The initial source had **26 literal RFC1918 matches across 17 files**.
Some were genuine home-network values; others were generic Docker bridge
examples, deliberate private-address security-test fixtures, or incidental
SVG country-flag vector decimal path coordinates. Those categories must not
be confused: removing security regression tests would weaken SSRF protection,
while altering flag artwork would risk UI changes.

The issue #56 update removes real home-subnet values from 6 documentation/test
files and replaces them with RFC 5737 documentation-only TEST-NET addresses.
It also replaces private Docker-network addresses in 4 documentation files.
A separate controller SSRF test was changed to an unrelated synthetic private
address. **Do not copy TEST-NET addresses into production configuration:**
set production service endpoints and trusted proxy CIDRs through runtime
configuration appropriate for your network, not committed files.

The updated `tools/audit-source-package.py` now **fails on all RFC1918 dotted
IPv4 literals** outside individually allowlisted, intentionally synthetic
SSRF/security test fixtures. Third-party SVG flag artwork receives one narrow
false-positive exception for coordinate strings that resemble `10.x.x.x`
addresses; `172.16/12` and `192.168/16` still trigger the scan, even in SVG.
All output is file-oriented: the private value is never printed back in CI.

The audit runs in the always-reporting unified CI static job, the complete
release gate, and the publisher's pre-authentication archive check. The audit
supports both extracted source directories and entire ZIPs, including assets.

```bash
python3 tools/audit-source-package.py .
python3 scripts/check-issue56-release-docs.py
python3 scripts/test-issue56-release-docs.py
bash publish-clamav-webui.sh /path/to/full-source.zip --check
```

**Limits:** these checks inspect the current source snapshot, not every prior
Git commit, a developer's untracked ignored local files, or already published
binaries/images. GitHub code search against current indexed `main` is only a
supplement to the archive audit, and cannot prove Git history never contained
sensitive values. If an old commit or published asset leaked a private address,
remediation must also cover Git history, releases, builds and forks. A network
address is not an authentication secret, but exposing topology is undesirable.

##### Regression checks

- A deliberately injected RFC1918 literal in README, Java test, or ZIP fails.
- The source audit redacts offending values from its messages.
- A documentation-only TEST-NET IP is permitted.
- The allowlisted webhook/SSRF security regression fixtures remain valid, but
  newly introduced private addresses in those files fail.
- SVG drawing coordinates are not mistaken for private infrastructure.
- The publisher refuses a tampered archive **before GitHub authentication**.

#### Remaining acceptance checks

- Confirm [security policy](#doc-security) can be viewed from the repository's Security tab.
- **Enable GitHub private vulnerability reporting manually** and test the
  submission flow. This cannot be accomplished by committing Markdown.
- Require `CI / gate` and configure code-owner reviews where appropriate.
- Run GitHub Actions and the protected release flow to validate approvals.
<!-- END: docs/ISSUE56_RELEASE_PROCESS_AND_SOURCE_PRIVACY.md -->

<a id="doc-docs-issue57-upgrade-path-gate"></a>
<!-- BEGIN: docs/ISSUE57_UPGRADE_PATH_GATE.md -->
### Issue #57 — tested previous-release database upgrades

#### Baseline and invariant

The upgrade job selects the newest eligible published predecessor. For 2.1.1, the v2.1.0 predecessor and candidate both use Flyway V12. Even without a new migration, the job exercises the same persisted records and encryption keys after the application upgrade.

When building the exact v2.1.0 predecessor, the test preloads the libmspack source archive from the Debian mirror. The original host can time out. The test checks the historical Dockerfile hash and package checksum before passing the cache instruction to Docker on standard input. BuildKit verifies the archive SHA-256 and Alpine runs the original package checks. The tagged checkout stays unchanged. All other versions use their own Dockerfiles directly.

The frozen fixture in `config/upgrade-baseline.json` came from `v2.1beta1` at commit `d06ea6a8ea4d2fd6c89fea1c4be7f55707c77eb3`. It independently tests the older V4 to V12 migration path.

No production credentials, addresses, database dumps or SQL exports are included in the repository. The versioned `src/test/resources/upgrade-fixtures/v2.1beta1/seed.sql.template` creates only synthetic historical records, with runtime-injected random API bearer-token hashes and properly authenticated AES-GCM ciphertext for LDAP/OIDC; the paired frozen V1/V3/V4 H2 SQL files are predecessor-era schema fixtures. Plaintext secrets and actual populated databases remain in a temporary CI runner directory and are never uploaded as artifacts.

#### PR gate: fail-closed upgrade-path matrix

`.github/workflows/ci.yml` selects `upgrade-path` for Java, Flyway migrations, application configuration, release/CI scripts and `pom.xml` changes. The `gate` evaluator includes `upgrade-path`, and does **not** treat failed, cancelled or missing selected jobs as successful. Two jobs run independently: `upgrade-h2` and `upgrade-postgresql`. Documentation-only PRs skip the costly container upgrade but still run the static issue #57 policy/negative tests.

For each vendor, the CI runner fetches all Git tags, checks the selected predecessor tag resolves to the immutable SHA found by the resolver, creates an isolated worktree, and builds its original Dockerfile as the previous image. The candidate is built from the current Git checkout; both applications run as the same non-root UID on the *same* mounted `data/` and `conf/` directories. For PostgreSQL, both applications reuse a separate disposable PostgreSQL 17.6 container; for H2, they reopen the **same physical H2 file database**.

1. Boot the genuine predecessor and validate its HTTPS login page and successful migrations.
2. Shut it down. Seed its schema with a local user and two roles, API-token SHA-256 digest, endpoint, completed scan job and audit event, plus AES-GCM encrypted LDAP/OIDC provider settings. Preserve the generated authentication key, integrations config, Configuration Center settings and TLS keystore.
3. Restart the predecessor. Exercise Basic authentication, bearer token identity, endpoint lookup, historical job lookup and readiness. Fail if predecessor fixtures cannot actually be used by its own API.
4. Stop the predecessor cleanly and snapshot historical rows and its full Flyway history.
5. Boot the candidate on the identical persistent stores. Require successful startup, authenticated HTTP API smoke, and every expected Flyway migration applied successfully. The candidate’s expected versions come from its migration files.
6. Stop the candidate and snapshot records; assert exact historical record equality and that the unchanged original encryption key successfully decrypts **both** LDAP and OIDC ciphertext values. Verify persisted key/configuration hashes are unchanged.
7. Upload a small privacy-safe JSON evidence artifact (no token, password, ciphertext or internal IP). Remove temporary containers, network and predecessor worktree even after failure.

A deleted scan job, changed token hash, missing role, lost key, failed Flyway history, broken API login or changed provider secret fails the job. For application exceptions, bounded redacted container logs are uploaded. The runner must provide Docker, Java 21, Maven and Python 3 with `cryptography`.

#### Fast fixture feedback without Docker

`src/test/java/info/trizub/clamav/webclient/db/Issue57H2UpgradeFixtureTest.java` loads the frozen predecessor H2 V1/V3/V4 schema and synthetic historical rows into a disposable H2 in-memory database, applies the current Flyway migrations, and verifies preserved records, AES-GCM authenticity, Flyway validation and migration idempotency on restart. Its `baselineOnMigrate(true)` is **only** for this synthetic no-history database. The real container upgrade performs **no baseline-on-migrate** and validates the actual previous release's schema history; no production Flyway state is modified automatically.

#### Release gate

The independent `upgrade-path` matrix in `.github/workflows/release.yml` is mandatory for the candidate. `image-publish` and `draft` both depend on it, before GHCR tag promotion or release drafting. No manual fallback or continue-on-error bypass is enabled. Run `python3 scripts/check-issue57-upgrade-path.py && python3 scripts/test-issue57-upgrade-path.py` to verify static wiring; run `python3 scripts/issue57-upgrade-path.py --vendor h2` and `--vendor postgresql` after preparing the Maven JDBC drivers and a Git checkout with all tags to exercise the real upgrade locally. The release process in root [release procedure](#doc-release) requires these two jobs to pass.

#### Maintaining the synthetic fixture

When the published predecessor’s schema requires an updated synthetic fixture, record its actual tag and commit SHA in `config/upgrade-baseline.json`. Snapshot the predecessor schema and update the versioned fixture directory and tests. An incompatible fixture or missing Git history fails the gate. See [ClamAV Web UI — maintainer release procedure](#doc-release) for rollback and controlled legacy database onboarding.

#### Validation limits

The earlier V4 to V12 audit ran the published predecessor and candidate JARs against persistent H2 and PostgreSQL 17.11 databases. Both passed the authenticated HTTP checks and upgraded from Flyway V4 to V12 while keeping the seeded records and configuration. The two-image Docker verification remains a release gate.
<!-- END: docs/ISSUE57_UPGRADE_PATH_GATE.md -->

<a id="doc-docs-queue-coverage-upgrade-hardening"></a>
<!-- BEGIN: docs/QUEUE_COVERAGE_UPGRADE_HARDENING.md -->
### Post-audit fixes: scan dispatch, Java quality, release upgrades

#### 1. Bounded, durable scan dispatch

The scan worker now has a bounded `LinkedBlockingQueue` of **256 IDs by default**, configurable with `APP_SCAN_QUEUE_CAPACITY` / `app.scan.queue-capacity` (valid range 1–10000; restart required). The separate `app.concurrentScans` property still controls worker concurrency. Because accepted jobs are **committed to `scan_jobs` before local dispatch**, a full queue does not lose a job or cause an after-commit HTTP 500. Instead, it removes the rejected ID from the in-memory deduplication set, increments `clamav.scan.dispatch.deferred`, and leaves the record `QUEUED`. The existing scheduled `ScanJobService.reconcileQueued()` retries bounded DB batches (default 60 seconds) and workers atomically claim QUEUED → RUNNING. A one-worker/one-slot JUnit concurrency test exercises this behavior and startup capacity validation.

**Residual risk:** This limits only process memory, not the number of rows stored in the DB. Apply upload/API rate limits, disk quotas and retention. When scans are slower than intake, waiting time grows; the metric indicates pressure. A full restart requeues interrupted RUNNING work.

##### Shutdown and startup recovery

The executor participates in Spring's `SmartLifecycle` shutdown, before singleton dependencies / Hikari are destroyed, with `@PreDestroy` as an idempotent fallback. Once shutdown begins it rejects new in-memory dispatch, cancels only waiting `FutureTask`s without changing the durable `QUEUED` rows, and lets active scans finish for `APP_SCAN_SHUTDOWN_GRACE_SECONDS` (default **20**, valid 0–300). After the grace it calls `shutdownNow()`, waits for `APP_SCAN_SHUTDOWN_FORCE_SECONDS` (default **5**, valid 0–60), and suppresses terminal `ERROR` persistence on forced cancellation. A `RUNNING` row is requeued to `QUEUED` at single-instance startup by `ScanJobService.resumeQueued()`; previously queued jobs are dispatched in bounded batches and retried by periodic reconciliation. Scan requests are **at-least-once** across crashes/restarts, not exactly-once: an interrupted scan may run again.

The total shutdown budget must be shorter than `spring.lifecycle.timeout-per-shutdown-phase` (Spring default 30s) and the container's `stop_grace_period` (the supplied Compose uses 60s). Raise both if operators increase the scan-grace period. Scans over a remote socket may not respond to Java thread interruption; worker threads are daemon as the final JVM-exit fallback after both waits. The interrupted job remains `RUNNING` for next boot and must not delete its upload or be marked `ERROR`. If ClamAV never returns, shutting down may still abandon that command on the daemon; account for duplicate daemon execution when running multiple instances (this restart model assumes one application instance per database).

#### 2. Measured Java quality non-regression

The Java quality job runs Maven tests for the candidate and its immutable Git base. Full candidate builds enforce the **82% minimum** in `pom.xml`. The relative line-coverage comparison runs when the diff includes `src/`, `pom.xml`, `.mvn/`, `mvnw` or `mvnw.cmd`. It fails when coverage drops by more than **0.01 percentage point**. On a forced full run with no changes to those paths, both Maven test builds, Spotless, SpotBugs/FindSecBugs and PMD still run. The workflow records that the relative comparison is inapplicable. This keeps timing differences in integration tests from failing a CI-only change. Application changes still use measured coverage and can show run-to-run variance.

#### 3. Dynamic release upgrade baseline

`issue58-resolve-predecessor.py` selects the most recently published eligible GitHub release with a version earlier than the candidate. This includes earlier releases from a separate release branch. The resolver excludes drafts and the candidate tag and records the selected tag's commit. Both H2 and PostgreSQL jobs use that commit. The upgrade runner checks the tag again before building the predecessor and rejects a moved tag. Expected Flyway versions come from the SQL and Java migrations in each build. Upgrade failures block automated release publication.

`config/upgrade-baseline.json` now documents only the **frozen synthetic fixture provenance**, originally `v2.1beta1`, not a floating previous-release choice. If the latest predecessor's schema cannot accept the frozen fixture, the gate fails closed; maintainers must refresh the fixture after reviewing the schema. It does not silently test a fresh database.

#### How to validate

```bash
python3 scripts/check-issue58-hardening.py
python3 scripts/test-issue58-hardening.py
python3 scripts/check-issue57-upgrade-path.py
python3 scripts/test-issue57-upgrade-path.py
mvn -B -ntp clean verify
```

The live upgrade requires a Git checkout with Docker and access to GitHub, Maven repositories and image registries.
<!-- END: docs/QUEUE_COVERAGE_UPGRADE_HARDENING.md -->

[Back to contents](#contents)

<a id="topic-release-history"></a>

## Release history

- [ClamAV Web UI v2.1.1](#doc-docs-releases-v2-1-1)
- [Changelog](#doc-changelog)
- [ClamAV Web UI v2.1.0](#doc-docs-releases-v2-1-0)
- [ClamAV Web UI v2.1.0 — final release](#doc-docs-release-notes-v2-1-0)
- [ClamAV Web UI v2.1.0-beta2](#doc-docs-releases-v2-1-0beta2)
- [ClamAV Web UI v2.1beta1 — Beta release notes](#doc-docs-releases-v2-1beta1)

<a id="doc-docs-releases-v2-1-1"></a>
<!-- BEGIN: docs/releases/v2.1.1.md -->
### ClamAV Web UI v2.1.1

This patch tightens scan verdict and sign-in checks. It keeps the existing API v1 contract and database schema.

- **Scanning** requires a complete ClamD reply over TCP or Unix sockets. Incomplete replies produce errors so they cannot be mistaken for clean results. The bundled Compose scanner uses ClamAV 1.5.5 on Linux amd64.
- **Authentication** rejects incomplete OIDC identities. The regression suite also checks LDAP StartTLS hostname verification.
- **Dependencies** include Spring Boot 4.2.0, PostgreSQL JDBC 42.7.15, ClamAV client 2.3.0 and Go MCP SDK 1.9.1. The application still runs on Java 21.
- **Builds** retry temporary Maven download failures and verify native source downloads. The ZIP publisher checks the version before authentication.

##### Upgrading from 2.1.0

Back up the database, `conf/` including its encryption key, and `data/` together. Keep your deployment settings and mounts. No new Flyway migration or baseline setting is needed. After switching versions, check sign-in, saved endpoints, job history and a scan. External ClamD servers keep their existing versions.

##### GitHub downloads

Use **clamav-webui-v2.1.1-full-source.zip** for the complete source tree and its internal file manifest. Building from source needs dependencies and container images. The Java server JAR and six standalone CLI binaries are available separately. Check downloads against `SHA256SUMS` and verify the signed CLI manifest. This GitHub release does not update Docker Hub or GHCR.

[Upgrade and verification guide](https://github.com/Kosztyk/clamv-webui/blob/v2.1.1/docs/RELEASE_NOTES_V2_1_1.md) · [User guide](https://github.com/Kosztyk/clamv-webui/blob/v2.1.1/docs/COMPLETE_USER_GUIDE.md) · [Changes since v2.1.0](https://github.com/Kosztyk/clamv-webui/compare/v2.1.0...v2.1.1)
<!-- END: docs/releases/v2.1.1.md -->

<a id="doc-changelog"></a>
<!-- BEGIN: CHANGELOG.md -->
### Changelog

All notable **user-visible** changes to ClamAV Web UI are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/);
releases use [Semantic Versioning](https://semver.org/). The project's
canonical build/version value comes from `pom.xml`. A version is **released**
only after its Git tag, verified artifacts and GitHub release have been published.
The entries below describe released source when a dated version heading is present.

#### [Unreleased]

##### Build

- The Docker builder now uses Maven 3.10.2 and Temurin JDK 25 LTS. The application still targets Java 21 and uses the same Java 21 runtime image.
- The standalone and shared-path Compose examples now use the same refreshed ClamAV 1.5.5 image as `Dockerfile.clamd`. If you set `CLAMAV_BASE_IMAGE` in `.env`, update it to match `.env.example` to use the new image.

##### Security

- Updated embedded Tomcat from 11.0.27 to 11.0.30 across core, EL and WebSocket to include the fix for [CVE-2026-118028](https://github.com/advisories/GHSA-hjgg-fgrg-v37h). The Java 21 target and database schema are unchanged.
- Updated the CodeQL actions to 4.39.7 for [GHSA-r4rr-x8p7-qv2x](https://github.com/github/codeql-action/security/advisories/GHSA-r4rr-x8p7-qv2x).

##### Verification

- Packaged-JAR tests now select the same direct HTTP option as the setup page in their isolated loopback fixtures. Java 21 CI exercises login, recovery, scanner timeouts, path privacy, token scope, session revocation and rate limits.
- Upgrade tests preload the v2.1.0 libmspack source from a mirror and verify it against the original SHA-256 to avoid intermittent upstream download failures. The previous application source stays unchanged.

#### [2.1.1] - 2026-12-13

##### Fixed

- A truncated or malformed ClamD reply now produces a scan error. TCP and Unix socket clients require a complete verdict before reporting a clean file.
- The full-source publisher checks the archive folder and Maven version together before contacting GitHub. Source audits catch local backup and log files.
- Docker builds retry temporary Maven download failures and can use a checksum-verified fallback for native sources. Separate CI caches keep package-only builds from leaving test dependencies out.
- Image promotion can now authenticate the final GitHub tag check before changing registry tags.

##### Security

- OIDC rejects incomplete identities and verifies the issuer and subject. Added regression coverage for LDAP StartTLS hostname mismatches.
- Updated the bundled ClamD image to a pinned ClamAV 1.5.5 build for Linux amd64 and raised the OpenSSL package floor.

##### Changed

- Updated Spring Boot to 4.2.0, PostgreSQL JDBC to 42.7.15, the ClamAV client to 2.3.0 and the Go MCP SDK to 1.9.1. Tests cover exact integer endpoint IDs.
- The v2.1.1 release used Maven 3.10.0 and JDK 26 for its Docker build. The application still targets Java 21. CI tests on Java 21 and 25.
- Updated CLI, server, deployment and recovery guides. See the [2.1.1 upgrade notes](#doc-docs-release-notes-v2-1-1).

##### Upgrading

- No new Flyway migration or API v1 contract change since 2.1.0. Preserve the database, encryption key, configuration, mounts and application data. Existing external scanners are managed separately.

#### [2.1.0] - 2026-11-22

##### Audited source refresh

- Skip the relative JaCoCo comparison on full CI runs with no changes to application or Maven inputs. Full Java builds still enforce the 82% floor.
- Correct proxy TLS examples for CLI, MCP, and identity-provider setup.
- Document the audit of all 57 closed issues and refresh the SHA-256 source manifest.

- Direct-HTTP setup/recovery now persists only `server.servlet.session.cookie.secure=false` when explicitly enabled on a trusted HTTP network; forwarded-header trust is not silently changed.
- PostgreSQL startup now detects the legacy `processed_files.idx_processed_path` UNIQUE constraint shape and safely normalizes it before Flyway V9, while leaving the V9 migration checksum unchanged.
- Docker Hub OpenVEX attachment now uses Docker Scout's normal discoverable attestation backend with the short Hub repository reference and publisher-author verification.
- Fixed the ClamAV 1.4.7 hardened-runtime validation so the final Web UI image requires the installed `clamav-libs>=1.4.7-r0` package while explicitly rejecting the `clamav` meta-package. The native `clamdtop` binary is copied from the build stage, so requiring the meta-package made otherwise-correct images fail during Docker build.

##### Quarantine identity and recovery hardening (Flyway V11)

- Reserve all source detections atomically in the quarantine journal before moving the first file. Rejected paths receive a durable `FAILED` outcome; permission repair can no longer erase other files' quarantine-failure warnings.
- Commit SHA-256/size evidence per authorized source and revalidate it before and after movement, including restart recovery. Missing evidence, replaced paths and mismatched destinations fail closed and retain a positive malware verdict.
- Persist the scan-time quarantine-enabled flag and add V11 migrations for H2, PostgreSQL, MySQL and MariaDB. Extend regression coverage for replacement files, incomplete journals, rejected paths, transaction failures and settings changes. Runtime/database validation remains pending.


##### Added

- Fail-closed prior-release-to-candidate Flyway upgrade tests for persisted H2 and PostgreSQL databases, Basic/bearer authentication, encrypted LDAP/OIDC settings and user/job/token history.

- Required, always-reporting unified GitHub Actions `gate` for Java, CLI,
  database migrations, browser, API contract, and Docker smoke tests.
- Maven quality checks, coverage floor, Checkstyle-equivalent/PMD and
  SpotBugs/FindSecBugs baselining, Java 21/25 test matrix.
- Gitleaks, OSV-Scanner, CodeQL (Java/JS/Go), Trivy, actionlint, hadolint,
  Dependabot and vendored JavaScript dependency inventory.
- Verified tag-triggered draft releases, signed multiarch GHCR images,
  SBOM/provenance attestations, reproducible and signed CLI executables,
  immutable-digest EICAR and non-root smoke tests.
- OpenAPI Spectral linting, `oasdiff` breaking-change gate, MockMvc API
  contract tests and required CLI-to-built-server integration.
- Release/incident runbook, private vulnerability disclosure guidance, code
  ownership rules, PR checklist, automated release-note categories, and
  fail-closed source privacy audit for internal IPv4 addresses.

##### Changed

- Source-file PATH/WATCH quarantine now validates every daemon-reported filename against the current configured allowed roots AND the original scan target. Paths outside either scope, symlink aliases, relative/traversal spellings and stale targets are rejected; the VIRUS_FOUND evidence is retained with a quarantine warning. Upload quarantine remains separate.
- Scan completion methods now delegate to an independently proxied `ScanJobFinalizationService` with short Spring transactions; completion metrics and audit recording occur only after successful commit, not on rolled-back updates. No database migration or configuration changes.

- POM is the canonical application version for resources, CLI, OpenAPI and
  release tags; development Compose builds use a version-neutral local tag.
- Service-layer cleanup removes duplicate scan completion methods and routes
  both UI/API scan creation through transactional batch metadata commits.
- LDAP directory identity remains stable across URL/base DN changes after
  the historical issuer is pinned on the first upgraded startup.
- Documented examples use RFC 5737 TEST-NET addresses instead of an operator's
  real homelab IPs.

##### Security

- Upgraded the bundled native ClamAV monitor/library package and the default pinned ClamD service from 1.4.6 to 1.4.7, the upstream security patch release fixing CVE-2026-76411, CVE-2026-76414, CVE-2026-76415, CVE-2026-76416, CVE-2026-76417, CVE-2026-76421, CVE-2026-76422, CVE-2026-76430, CVE-2026-76515, and CVE-2026-76516. Docker/runtime smoke checks require installed `clamav-libs>=1.4.7-r0` and explicitly reject installing the `clamav` meta-package in the hardened Web UI runtime; native `clamdtop` is copied separately.
- Release VEX generation now uses Docker Scout 1.29-compatible qualified Alpine package PURLs for both x86_64 and aarch64 so the `CVE-2026-107891` `not_affected` statement is actually suppressed rather than merely displayed.
- Release images now generate a digest-scoped OpenVEX statement for `CVE-2026-107891`, validate that it names exactly Alpine `musl 1.2.6-r3`, attach it through the existing pushed registry tag with Docker Scout while retaining the exact digest inside the VEX product, and include the exact VEX document in checksummed release evidence. A registry-agnostic helper can attach the same release-scoped statement to the separately published Docker Hub image.
- Container runtime now builds and installs `libfontenc 1.1.10-r0` from the Alpine recipe to remediate `CVE-2026-109908` while retaining Alpine 3.24's distribution-patched `musl 1.2.6-r3` for `CVE-2026-107891`. Runtime and Docker smoke assertions enforce the fixed `libfontenc` floor.
- HTTP REST scanner credential safeguards, safe audit logging, webhook HMAC,
  server-side redaction, session revocation, runtime configuration protection,
  ClamdTop process isolation and stricter authorization/validation parity.
- Supply-chain release artifacts fail closed on critical defects, including
  signature, checksum, image scan and provenance verification errors.

##### Fixed

- Corrected references to a historical, unshipped server-package validation JSON; documentation now links to validation reports actually included in the source archive. A CI regression guard checks these links and confirms that the scan-type quarantine authorization and absence of obsolete suppression remain intact.
- Directory watching is now incremental and bounded per scheduler tick: up to 256 filesystem entries and 128 indexed fingerprint lookups per batch, with resumable depth-first directory cursors and fair progress across watched roots. The historical full-prefix marker preload is removed; persistence and retry semantics are preserved.
- CI change detection now treats the JaCoCo coverage-ratchet script and its structural/regression tests as Java-quality control-plane changes, ensuring Maven quality and coverage comparison jobs cannot be silently skipped on coverage-policy-only PRs.
- GitHub source-publisher regression fixtures preserve the historical v2.1.0beta2 ZIP-root regression case and required source files, include the real source-privacy auditor, and assert the current PR description. A new test ensures legacy ZIP root layouts remain rejected before authentication.
- Native upload path scans now select their transport before finalizing the result. Only native ClamD I/O failures trigger the configured INSTREAM fallback; database, quarantine and notification failures never cause a duplicate scan. Added targeted regression tests.
- Coordinated scan-worker shutdown during Spring context stop: durable queued jobs are preserved, active scans receive a grace period, forced interruption does not persist a false terminal error, and interrupted jobs are recovered on next single-instance startup. Added concurrency/restart regression tests and configurable shutdown budgets.
- H2 shutdown/legacy database-close behavior and Flyway migration compatibility.
- CSV formula-injection handling, bounded session/scan/HTTP resources and
  response/error-path parity across browser and API endpoints.

##### Compatibility and migration notes

- Existing installations should back up their persistent DB and `conf/` volume
  before upgrading. Flyway baseline-on-migrate is for existing non-Flyway
  schemas, not a blanket setting for fresh databases. See [release procedure](#doc-release) and
  [User and administrator guide](#doc-docs-complete-user-guide).
- Unintended breaking `/api/v1` changes are blocked by compatibility checks.

#### [2.0.0]

- Historical GitHub release `V2.0.0`; consult its original release page for
  the exact historical asset set and publication date. This entry does not
  retroactively claim the unreleased changes above were part of v2.0.0.

#### [1.0.0]

- Historical GitHub release `V1.0.0`. Earlier history is preserved in Git.

[Unreleased]: https://github.com/Kosztyk/clamv-webui/compare/v2.1.1...main
[2.1.1]: https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.1
[2.1.0]: https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.0
[2.0.0]: https://github.com/Kosztyk/clamv-webui/releases/tag/V2.0.0
[1.0.0]: https://github.com/Kosztyk/clamv-webui/releases/tag/V1.0.0

##### Post-audit hardening (2026-11-14)

- Bounded scan dispatch capacity with persistent-job retry and overload metric.
- Measured JaCoCo coverage non-regression relative to the immutable PR/push base.
- Latest published ancestor release selection, commit verification and dynamic Flyway history in upgrade tests.
- Opt-in complete Java formatting modernization workflow; no unsupported claim of completed legacy cleanup.
<!-- END: CHANGELOG.md -->

<a id="doc-docs-releases-v2-1-0"></a>
<!-- BEGIN: docs/releases/v2.1.0.md -->
### ClamAV Web UI v2.1.0

- GitHub publication date **22 November 2026**
- Git tag `v2.1.0`
- Docker Hub image `kosztyk/clamav-web-client:v2.1.0`

#### Highlights

- Resolves the open audit backlog tracked in issues **#25–#57**: validation, audit safety, performance, privacy, database indexes/migrations, CI, release engineering, API contracts and upgrade testing.
- Upgrades native ClamAV runtime libraries and the default ClamD service to **1.4.7**, fixing the November 2026 ClamAV security CVEs reported against 1.4.6.
- Adds PostgreSQL first-start compatibility repair for the legacy `idx_processed_path` UNIQUE-constraint form before Flyway V9.
- Makes trusted **Direct HTTP** session-cookie mode a persistent Configuration Center choice for installations that intentionally run without a reverse proxy.
- Enforces `libfontenc>=1.1.10-r0`; documents Alpine 3.24's `musl 1.2.6-r3` backport with digest-scoped OpenVEX for `CVE-2026-107891`.
- Adds a single required CI `gate`, database upgrade tests, API contract checks, and Java and Go quality/security checks. The source includes a tag-triggered workflow to sign and verify release images and CLI artifacts.

#### Audited source refresh

The refreshed source includes the 57-issue audit, corrected deployment and TLS
proxy guidance, and PR #81's JaCoCo coverage-scoping fix. The GitHub release
notes identify the commit used for the audited download. GitHub's automatic
source ZIP and tarball use the original `v2.1.0` tag.
[Published release](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.0) ·
[Closed-issue audit](#doc-docs-closed-issue-audit) · [Release procedure](#doc-release)

#### Docker Scout / VEX

The Docker Hub release can carry the OpenVEX assessment using:

```bash
bash scripts/attach-release-vex.sh docker.io/kosztyk/clamav-web-client:v2.1.0 2.1.0
```

Publisher-trusted verification:

```bash
docker scout cves \
  --org kosztyk \
  --vex-author 'https://github.com/Kosztyk/clamv-webui' \
  --only-vex-affected \
  registry://docker.io/kosztyk/clamav-web-client:v2.1.0
```

A VEX-aware scan should report **0C / 0H / 0M / 0L** for the verified release image. Docker Hub's ordinary layer vulnerability view may still list the raw musl advisory even when Scout has consumed the VEX attestation.

#### Upgrade

1. Back up the database plus mounted `conf/` and `data/`.
2. Deploy the `v2.1.0` image/source without manually altering Flyway history.
3. PostgreSQL legacy constraint repair runs automatically before Flyway when needed.
4. Direct-HTTP users should save **Direct HTTP configuration** in `/setup/`, restart, then clear stale browser cookies and sign in again. HTTPS users should keep Secure cookies enabled.
5. Validate login, EICAR scanning, ClamdTop/health, configured endpoints, quarantine, and any external identity/provider integration used in production.

For full details see [ClamAV Web UI v2.1.0 — final release](#doc-docs-release-notes-v2-1-0), [Changelog](#doc-changelog), and [ClamAV Web UI — maintainer release procedure](#doc-release).
<!-- END: docs/releases/v2.1.0.md -->

<a id="doc-docs-release-notes-v2-1-0"></a>
<!-- BEGIN: docs/RELEASE_NOTES_V2_1_0.md -->
### ClamAV Web UI v2.1.0 — final release

- Git tag `v2.1.0`
- GitHub publication date **22 November 2026**
- Docker Hub image `kosztyk/clamav-web-client:v2.1.0`

This final 2.1 release consolidates the security, reliability, performance, database, CI and release-engineering work tracked in issues #25–#57. The beta sections retained below are historical implementation notes; the active release identifier is `v2.1.0`.

The audited source refresh includes PR #81, the review of all 57 closed issues,
and the updated proxy TLS instructions. [Release downloads](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.0) ·
[Closed-issue audit](#doc-docs-closed-issue-audit)

#### Final-release fixes added after beta validation

- **ClamAV 1.4.7 security update:** the hardened Web UI runtime carries `clamav-libs 1.4.7-r0` and a separately copied `clamdtop`; the `clamav` meta-package is intentionally absent. The default ClamD service is also pinned to 1.4.7. This remediates the 1.4.6 CVE batch reported by Docker Scout.
- **PostgreSQL legacy upgrade auto-repair:** before Flyway runs, the application checks whether `processed_files.idx_processed_path` is the historical UNIQUE constraint on `path`. Only that exact legacy shape is converted to the standalone unique index expected by V9; already-correct databases are unchanged and V9 itself is not edited.
- **Persistent Direct HTTP mode:** on trusted direct-HTTP deployments, the Configuration Center can persist `server.servlet.session.cookie.secure=false` so browser login sessions work without a TLS reverse proxy. Only the explicitly selected cookie policy is saved; forwarded-header trust is not changed implicitly. HTTPS-only secure cookies remain the default.
- **Docker Hub VEX discovery:** `scripts/attach-release-vex.sh` now attaches the digest-scoped OpenVEX document through Docker Scout's normal attestation backend using the short Docker Hub repository reference and verifies the publisher-authored VEX with `--vex-author`. The VEX-aware Scout result for the published image is `0C/0H/0M/0L`; Docker Hub's raw layer view may still display the underlying musl advisory.
- **Container package floors:** `libfontenc>=1.1.10-r0` is enforced for CVE-2026-109908 and the Alpine 3.24 `musl 1.2.6-r3` backport is documented through release-scoped VEX for CVE-2026-107891.

#### Upgrade notes

Back up the application database plus mounted `conf/` and `data/` before upgrading. Existing PostgreSQL installations should be allowed to start normally; the compatibility repair runs automatically before Flyway when the exact legacy constraint is present. Do not run `flyway repair` or manually drop the constraint for this v2.1.0 migration. H2, MySQL and MariaDB use their existing vendor-specific migration paths.

For a direct LAN deployment using `http://host:port`, open **Setup & recovery → Direct HTTP configuration**, enable the trusted-network HTTP option, save, restart, and clear stale browser cookies before signing in again. Do not disable Secure cookies on an HTTPS deployment.

---

#### Issue #55 — OpenAPI/Java/Go CLI API v1 contract gate (13 November 2026)

API v1 now has a blocking Spectral lint and pinned oasdiff breaking-change policy against both the historical `V2.0.0` release specification and the current PR/push baseline. OpenAPI/controller/CLI structural agreement is validated offline and by the new Spring MockMvc response-schema/handler-mapping test; controller/spec changes additionally run the real `clamctl` integration against the built Spring server. The checks are part of the existing single `gate` and tag-triggered verified release preflight; no new production configuration is required. The OpenAPI document now explicitly defines stable response payloads for uploads, path scans, progress, audit pagination, tokens and health. Source checks have passed, but live Maven/Spectral/oasdiff/GitHub acceptance remains pending. See [Issue #55 — API v1 contract, response validation and breaking-change gate](#doc-docs-issue55-api-contract-gate).

#### v2.1.0-beta2 — issue #50 (source candidate, 2026-11-13)

Release version consistency: `pom.xml` is the only manually maintained application/CLI release version. Maven-filtered resources provide the runtime app version, OpenAPI version and setup/login/footer displays; the CLI builder derives the version from POM, local Compose uses an unversioned `local` tag, and both the required CI `gate` and tag-release workflow verify version metadata. See [Issue #50 — One canonical release version](#doc-docs-issue50-version-consistency). **Not yet runtime-validated for release**; full Maven/Go/Docker CI pending.

#### v2.1.0-beta2 maintenance update — issue #44 (2026-11-13)

- LDAP canonical principals use a persistent per-database directory namespace instead of changing when `ldap.url` or `baseDn` changes. First upgrade startup pins the exact legacy issuer for principal/audit continuity; optional explicit `CLAMAV_IDENTITY_LDAP_DIRECTORY_ID` and Configuration Center Advanced field for new deployments. Pinned ID cannot be changed without migration.
- Flyway **V8** adds `ldap_directory_identity` on H2, PostgreSQL, MySQL and MariaDB. Keep the table when migrating databases.
- A real, local JDK 21 StartTLS certificate SAN mismatch regression checks that trusted certificates for the wrong host fail. No permissive hostname verifier is introduced.
- **Upgrade order matters:** leave the old LDAP URL and base DN for the first beta2 startup, then change connection details; preserve the user DN and database. See [issue #44 guide](#doc-docs-issue44-ldap-stable-directory-id).

### ClamAV Web UI v2.1.0

Released as complete application source on 31 October 2026. The application,
`clamctl`, Maven artifact, UI version labels, build helpers and current local
image examples use **2.1.0**. The HTTP API stays at `/api/v1`; Flyway was at
schema V4 for that original release; the current beta2 source includes later schema
migrations through V9. The existing `SPRING_FLYWAY_BASELINE_*` upgrade guidance
is unchanged.

#### Configuration Center

Administration → Configuration center provides seven categories: Connections,
Scanning, Identity & API, Notifications, Network, Monitoring and System.
Disabled features and advanced options stay collapsed. Connection tests,
masked change review, encrypted persisted credentials and live/restart status
are implemented in the application.

First-run setup and database-independent recovery are available at `/setup/`.
They require the separate owner credential in
`/app/conf/configuration-recovery-token`. Fresh setup opens no database until
the operator applies the reviewed configuration and selects Start application.
An unavailable external database enters recovery without creating an H2
replacement.

#### Consolidated administration and live jobs

Configuration Center is the sole GUI editor for global settings. Duplicate
Settings/Authentication menus and Prometheus/observer forms are retired; their
old writes cannot bypass review. Diagnostics, downloads and separate resource
management remain available. LDAP/OIDC retain all runtime fields and existing
credentials; provider limits and scopes use consistent validation. Disabled
OIDC drafts no longer create incomplete Spring registrations. Default-engine
selection remains stable across renames and recreation.

Scan Jobs automatically refreshes status/verdict without navigation, pauses in
the background, retains results on temporary failures and fetches fresh content
on return. See [the complete consolidation audit](#doc-docs-configuration-consolidation).

#### Direct setup without nginx

Open `http://YOUR_SERVER:8080/setup/` on the published application port. No
reverse proxy, registered DNS name or certificate is required. The interface
uses the address opened in the browser; application defaults and Compose do
not contain a homelab IP or preconfigured external REST URL.

On HTTP, select **Allow sign-in and configuration over HTTP on this trusted network (saved)**; this now persists the session-cookie policy and requires restart
before submitting database passwords or other configuration secrets. This
choice resets on a new page. The browser blocks unconfirmed credential
submission before sending the request, and the server enforces confirmation
independently. HTTP remains unencrypted. HTTPS needs no HTTP confirmation.
Normal sensitive administration still requires an enabled local
administrator's password, role checks, CSRF protection and a current review.

An incorrect recovery credential returns **401** with an explanation that it
must match this application instance. Eight failed attempts trigger a
temporary **429** with `Retry-After: 60`. The persisted owner credential remains
valid after the retry window; restarting does not rotate it.

#### Compose remains supported

The minimal Compose example needs no application environment fields.
Operators can still set any supported deployment override in Compose,
Kubernetes, JVM properties or external Spring configuration. Explicit
deployment values take precedence and appear read-only in the GUI, including
explicit `false` values. The GUI never rewrites deployment YAML.

Persistent `conf` and `data`, mounted sockets/scan paths, external services and
host permissions remain deployment responsibilities. Existing installations
should preserve their own volumes, environment, database and encryption keys.

#### Build and deploy

From the complete extracted source directory:

```bash
docker build --pull -t clamav-web-client:2.1.0-local .
```

For a fresh GUI-managed installation, prepare the mounted folders for UID/GID
10001 and start the included minimal example:

```bash
mkdir -p conf data
sudo chown -R 10001:10001 conf data
sudo chmod 700 conf
docker compose -f docker-compose.configuration-center.yaml up -d
docker exec clamav-web-client cat /app/conf/configuration-recovery-token
```

For an existing installation, build the same image, select
`clamav-web-client:2.1.0-local` with `pull_policy: never` in its existing service,
and recreate that service using its existing Compose files. Back up the
database and the complete `conf`/`data` directories first. Do not extract source
over production runtime data.

All changes are in application source and the Dockerfile. No
`build-and-start.sh --trusted-proxy` step or image patch is required. Publishing
this source archive does not publish a GitHub release or Docker Hub image.

#### Retained behavior and validation

The non-root runtime, reverse-proxy HTTPS recognition, asynchronous bounded
webhook delivery, timeouts and private-address safeguards remain included.
API/CLI/MCP Bearer authentication still requires HTTPS; the GUI's HTTP choice
does not mark a request secure or bypass token checks. Existing scanning,
identity, monitoring, CLI/MCP and database features remain in the full source.

See [setup and compatibility](#doc-docs-configuration-center),
[the field reference](#doc-docs-configuration-reference),
[deployment](#doc-server-deployment) and
[v2.1.0 validation](#doc-docs-configuration-center-validation). Historical v2.0.0 field
and security reports retain their original scope and results.

#### Complete configuration audit

All 107 settings have been audited for a single editor, storage, deployment precedence and runtime consumers. The audit fixes disabled-engine browser/watcher submissions, renamed-primary daemon policy, colliding engine names, watcher interval rounding and failed-enqueue retries. Numeric bounds match the API/metrics implementations; invalid REST field names/paths, empty storage directories and invalid baseline versions are rejected before save.

The final validation has 604 passing Java tests, five environment-limited Unix-socket skips and 236 all-field browser checks, including 55 non-identity GUI saves, recreation, a self-signed REST receiver, metrics on a separate port, API limits and real scan/quarantine/fallback behavior. See [the complete field audit](#doc-docs-configuration-field-audit).

#### Complete public-source documentation package — 1 November 2026

README now provides explicit Configuration Center and Compose/hybrid setup, the minimum no-environment Compose, the exact setup/recovery credential command and first administrator login. Generic examples replace private deployment identifiers throughout the package, including external SQL URL templates. The complete source includes named-volume and environment-managed Compose alternatives, SHA-256 manifest, reusable privacy checks and a macOS/Linux GitHub publisher with 12 local-Git regression tests. See [publishing](#doc-docs-publishing) and [source privacy](#doc-docs-source-package-privacy).

#### Database Test connection correction — 1 November 2026

The setup and Configuration Center probe now use the configured connection-pool budget for PostgreSQL, MySQL and MariaDB with the correct driver timeout units, explicit packaged-driver selection and a bounded overall deadline. This fixes a reproduced PostgreSQL test failure when authentication takes longer than the old three-second limit while normal startup can connect. Errors distinguish authentication, missing database, permissions, TLS, DNS, connection refusal and timeout without exposing raw JDBC details.

Testing a new H2 database now explains that it has not been initialized and that its credentials are unverified; Review → Apply → Start application still creates it. Existing `IFEXISTS` options are replaced rather than duplicated. Connection tests do not save configuration or migrate schemas. Direct HTTP setup keeps its explicit credential confirmation and works without a proxy. See [all database test behavior and validation](#doc-docs-database-connection-tests). No new Compose field or build helper is needed.

#### Beta2 security maintenance — issue #40 (13 November 2026)

External REST API credentials are no longer sent over non-loopback HTTP unless administrators explicitly enable `CLAMAV_REST_ALLOW_INSECURE=true` (Configuration Center: Connections → External REST scanner → Advanced; restart required). Credentialed HTTPS and loopback HTTP remain supported. Both REST clients, including reports, and the Connection Center REST probe use the same policy. Both REST clients enforce an upstream response size bound of 10 MiB; unsafe upstream errors are returned to browsers as fixed-shape JSON without exposing upstream bodies. See [issue #40 deployment notes](#doc-docs-issue40-rest-transport-security). Existing HTTP+key deployments require HTTPS or explicit opt-in before startup. This changes no Flyway schema.

#### Beta2 CSV integrity — issue #41 (13 November 2026)

REST job-history and detailed report CSV exports now share a lossless spreadsheet-safe field encoder. Previously, a destructive regular expression could turn `-5` into `'5` or `==x` into `'x`. The encoder now prefixes one apostrophe to potentially active spreadsheet expressions and retains the complete original value, including leading spaces, tabs/newlines and the prefixes `|` or `%`. Normal values and JSON export are unchanged. No new Configuration Center field, environment variable, or Flyway migration is needed. See [CSV export migration and tests](#doc-docs-issue41-csv-export-integrity).


###### Issue #42 — runtime configuration privacy
Git no longer tracks `conf/clamav-web-client.properties`; the credential-free example remains in source. Existing webhook URLs are migrated to encrypted Configuration Center storage and removed from the legacy plaintext file after a successful write.


##### Issue #56 — release governance and source privacy

Added a maintainer release checklist ([release procedure](#doc-release)), Keep a Changelog log,
review template, security policy with private GitHub reporting guidance,
`CODEOWNERS` and automated GitHub release-note categories. All embedded
operator LAN addresses in the application source/documentation were replaced
with TEST-NET examples. A fail-closed RFC1918 audit now runs on PRs, releases
and before publishing the full-source ZIP. Deliberate SSRF test fixtures stay
allowlisted. GitHub repository admins must separately **enable private
vulnerability reporting**, protect `main` and configure required reviewers.
See [issue #56 runbook](#doc-docs-issue56-release-process-and-source-privacy).

- Candidate V9 adds endpoint-aware watcher fingerprints and durable per-source quarantine journal; see [Audit 10 upgrade notes](#doc-audit10-upgrade-notes).
<!-- END: docs/RELEASE_NOTES_V2_1_0.md -->

<a id="doc-docs-releases-v2-1-0beta2"></a>
<!-- BEGIN: docs/releases/v2.1.0beta2.md -->
### ClamAV Web UI v2.1.0-beta2

This candidate brought together work on issues #13–#57. For production upgrades use the [current upgrade guide](#doc-docs-update-and-verify). The beta's deployment defaults and checks apply only to that snapshot.

- Audit writes gained size limits and separate transactions. Administrator input, viewer privacy and CSV exports received additional validation.
- Shutdown retained queued work for recovery. Upload fallback, source quarantine permissions and interrupted file moves were revised. Later candidates added [recovery records](#doc-docs-quarantine-recovery-v10), [file identity checks](#doc-docs-quarantine-identity-v11) and [watcher retries](#doc-docs-watcher-retry-live-recovery-v12).
- Job history, directory scans, REST monitoring and configuration polling became more efficient. Database indexes and bounded Prometheus labels addressed growth under load.
- The release process added Java quality checks, a required CI gate, source publishing tests and signed multi-architecture images.

[Full beta notes and validation details](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/releases/v2.1.0beta2.md)
<!-- END: docs/releases/v2.1.0beta2.md -->

<a id="doc-docs-releases-v2-1beta1"></a>
<!-- BEGIN: docs/releases/v2.1beta1.md -->
### ClamAV Web UI v2.1beta1 — Beta release notes

> **Pre-release, not recommended for production without validation.** The source branch is independent of `main`; no merge is required or implied. Releasing the beta requires CI to pass.

#### Overview

This beta integrates the current 2.1 application source and Configuration Center experience with secure upload-scanning deployment defaults. It carries forward the previously implemented fixes for [issues #13–#24](https://github.com/Kosztyk/clamv-webui/issues). The central goal is to prevent a fresh installation from failing uploaded-file scans when `clamd` cannot access the web container's private files.

#### Scanning and file lifecycle

- **Fresh installs default to INSTREAM:** native uploaded-path scans default to `false`; `fallbackToInstream` defaults to `true`. INSTREAM works without shared upload directories and supports remote daemons. The original upload filename remains visible in the **Web UI** scan history, but native `clamdtop` cannot recover the original filename from INSTREAM.
- **Native filename mode (optional):** use `docker-compose.native-path.yml` and `Dockerfile.clamd-uid`, with a verified pinned ClamAV base image. Only the uploaded-file directory is mounted read-only. The daemon runs under a matching numeric UID (10001). Prove that daemon UID, actual file access, and container write paths all work before enabling native mode in Configuration Center.
- **Issue #18 cleanup retained:** clean uploads are deleted after completed scans by default, and infected uploaded files are deleted when quarantine is off (or moved if quarantine is enabled and the move succeeds). Uploads use private `0700` directory/`0600` file modes. Retention cleanup is 24 hours by default for eligible leftovers and never substitutes for successful immediate cleanup. A failed deletion may leave a file until recovery/retention; verify live behavior.
- PATH/WATCH jobs continue to need accessible scan roots. INSTREAM *upload* mode does not automatically make remote PATH/WATCH scanning possible.
- Scan jobs and detection metadata remain in the database after source file removal.

#### Security and reliability retained (#13–#24)

| Issue | Protection retained |
| --- | --- |
| #13 | Forwarded headers ignored by default; explicit trusted native proxy allowlist |
| #14 | Account-wide HTTP Basic and local login lockout |
| #15 | Default `clamd` isolated from host TCP port and application private data |
| #16 | Re-enter LDAP/OIDC secrets when destinations or identities change |
| #17 | Watcher coverage, retry safety and cleanup |
| #18 | Upload cleanup, 24-hour retention, private permissions |
| #19 | Bounded stored filenames, short DB transactions, quarantine error reporting |
| #20 | Bounded TCP/Unix daemon operations and independent scheduled tasks |
| #21 | Canonicalized API token path scopes and restricted job visibility |
| #22 | Session revocation on local account changes |
| #23 | Bounded throttling state, account-wide lockout |
| #24 | Uniform path-policy denials and symlink escape protection |

The login error page has an explicit anonymous GET permission, without opening authenticated routes or disabling CSRF. LDAP sign-in remains separate from local users and requires a mapped role.

#### Install and upgrade safely

1. Back up the existing application database, `conf/`, and `data/`. Never overwrite a production Compose file with a generic example.
2. See [deployment examples](#doc-docs-beta-deployment-examples) and [production scanning](#doc-docs-production-scanning).
3. For existing installs, review saved Configuration Center scan mode and Compose environment overrides; changing source defaults does **not** overwrite saved GUI values.
4. If migrating a legacy, non-Flyway database, follow the database-specific migration procedure. Do not apply Flyway baseline flags blindly to a new or already-versioned database.
5. For NGINX TLS termination, use `SERVER_FORWARD_HEADERS_STRATEGY=native` only with the actual proxy peer IP/CIDR, and restrict backend HTTP access. **Do not copy `192.0.2.1/32` from another user's Docker network.**
6. Run clean and EICAR upload tests, verify scan job status, verify deletion, and (for optional native mode) inspect real daemon UID and mount access.

#### Beta validation and known limitations

Source-only consistency checks do not substitute for Maven/CI and live Docker integration. Native filename mode remains hardware/deployment dependent. The Docker base-image digest must be set to a verified immutable `clamav/clamav@sha256:...` reference; sample placeholders cannot start a stack. Existing PATH/WATCH mounts may need deliberate migration to maintain function without violating issue #15.

This release is a **GitHub prerelease** when published, not a promotion of `main` or a guarantee that an untested production upgrade will succeed.
<!-- END: docs/releases/v2.1beta1.md -->

[Back to contents](#contents)

<a id="topic-earlier-changes-and-investigations"></a>

## Earlier changes and investigations

- [Issue #18: upload completion cleanup and retention](#doc-bug-issue-18)
- [Issue #19 — bounded upload names and short database transactions](#doc-bug-issue-19)
- [Issue #20 — bounded ClamD network work and scheduler pool](#doc-bug-issue-20)
- [Security issue #13 — forwarded-header trust](#doc-security-issue-13)
- [Security issue #14 — HTTP Basic password lockout](#doc-security-issue-14)
- [Security issue #15 — bundled scanner exposure](#doc-security-issue-15)
- [Security issue #16: stored provider secrets could be redirected](#doc-security-issue-16)
- [Security issue #17: watcher coverage and failed-submission recovery](#doc-security-issue-17)
- [Issue #21 — token-root job privacy and canonical authorization](#doc-security-issue-21)
- [Issue #22 — revoke sessions when accounts change](#doc-security-issue-22)
- [Issue #23 — bounded login and scan limiters](#doc-security-issue-23)
- [Issue #24 — scan path validation must not disclose target existence](#doc-security-issue-24)
- [Security update: 2.3.9-kosz.2](#doc-security-update)
- [v2.1.0beta2 deployment examples and Configuration Center](#doc-docs-beta-deployment-examples)
- [Complete-source build and feature reconciliation](#doc-docs-build-and-features)
- [ClamdTop right-side black-strip fix](#doc-docs-clamdtop-right-gap-fix)
- [ClamAV Web UI 2.1.0 closed-issue audit](#doc-docs-closed-issue-audit)
- [Comprehensive full-source review — 2026-11-14](#doc-docs-comprehensive-source-review-2026-11-14)
- [Phase 0 verification report](#doc-docs-phase0-verification)
- [Phase 1: right-hand header retained; native ClamdTop panel flush fit](#doc-docs-phase1-header-and-clamdtop-flush-fit)
- [Phase 1 header restoration](#doc-docs-phase1-header-restoration)
- [v2.0.0 — Authentication form persistence and responsive shell fix](#doc-docs-phase31-auth-form-persistence-layout-fix)
- [ClamAV Web UI 2.0.0 — Phase 3.1 Authentication Management](#doc-docs-phase31-auth-management)
- [v2.0.0 Phase 3.1 — Authentication Save HTTP 405 root-cause fix](#doc-docs-phase31-auth-save-http405-root-cause)
- [LDAP Viewer navigation — v2.0.0 UI consistency fix](#doc-docs-phase31-ldap-viewer-navigation-fix)
- [ClamAV Web UI v2.0.0 — Six-language UI](#doc-docs-phase4-six-language-ui)
- [Restoring API Scan, API Reports and *native* ClamdTop in Phase 0 UI](#doc-docs-rest-and-native-clamdtop-restoration)
- [Phase 0 UI + external REST reintegration](#doc-docs-rest-ui-reintegration)
- [Dependency security revision 1 — 30 October 2026](#doc-docs-security-dependency-update)
- [31 October 2026 — Configuration Center, runtime, proxy and webhook update](#doc-docs-update-notes-2026-10-31)
- [Restored Discord webhook configuration and ClamdTop page-wide mode](#doc-docs-webhook-and-clamdtop-fullscreen)

<a id="doc-bug-issue-18"></a>
<!-- BEGIN: BUG_ISSUE_18.md -->
### Issue #18: upload completion cleanup and retention

Clean uploads are deleted by default after completion. Infected copies are quarantined or deleted. Multi-file request failures and confirmed transaction rollbacks remove their full/partial filesystem copies, while committed queued work remains recoverable.

Hourly configurable upload retention protects active jobs and copies in progress, expires managed orphan/completed files, and offers independent opt-in job/audit history pruning. Uploads use owner-only POSIX permissions. Bundled native scans keep working through a UID-aligned image derived from the same pinned official ClamAV base; its read-only upload-only mount and private-state isolation remain.

This full source retains issues #13–#17. See [configuration and scanner migration](#doc-docs-upload-retention), [validation](docs/security/upload-retention-validation.json) and [changed files](#doc-changed-files). No schema migration is required; retain existing database/configuration and their keys.
<!-- END: BUG_ISSUE_18.md -->

<a id="doc-bug-issue-19"></a>
<!-- BEGIN: BUG_ISSUE_19.md -->
### Issue #19 — bounded upload names and short database transactions

This complete source edition retains fixes #13–#18 and addresses [issue #19](https://github.com/Kosztyk/clamv-webui/issues/19).

- Preserve submitted names as bounded readable job labels; store uploads under ID-prefixed ASCII components of at most 153 bytes. Both 400-character ASCII and Unicode names are covered.
- Name quarantined uploads by job ID and PATH/WATCH copies by independent IDs. A 255-byte source component can be moved without extending that name.
- Persist quarantine warnings on the job and expose `FAILED` / `QUARANTINE_FAILED` through both job APIs while retaining `VIRUS_FOUND` and protecting private paths.
- Copy and hash in one pass outside database transactions. Commit the complete batch in a separate short transaction, then enqueue scans. Disable Open EntityManager in View by default and reject ambient upload transactions before opening streams.
- Preserve private permissions, active-file leases, failed-batch/rollback cleanup, post-commit queue recovery and upload retention from #18.

The full Java suite passed with **703 passed, 5 existing skipped, zero failures/errors**. This adds six cases, including a one-connection pool test with three blocked copies and another query. Real ClamAV runtime checks passed for a 400-character clean upload, forced quarantine failure on EICAR, upload deletion and private-state/read-only mount isolation. All 36 packaged Configuration Center checks passed.

No schema migration or configuration catalogue field is added. Application version remains 2.1.0. Docker image execution was not available locally; native Linux runtime and rendered-Compose evidence are identified separately in the validation record. No GitHub push or release publication was performed.

See [behavior and upgrade details](#doc-docs-upload-filenames), [current validation](docs/security/upload-filenames-validation.json), and the cumulative [changed-file list](#doc-changed-files).
<!-- END: BUG_ISSUE_19.md -->

<a id="doc-bug-issue-20"></a>
<!-- BEGIN: BUG_ISSUE_20.md -->
### Issue #20 — bounded ClamD network work and scheduler pool

This complete source retains fixes #13–#19 and addresses [issue #20](https://github.com/Kosztyk/clamv-webui/issues/20).

- Configure an explicit four-thread scheduler, adjustable from 4–64, including when virtual threads are enabled.
- Replace the unbounded library TCP client with nonblocking TCP/Unix transports sharing deadlines, framing, scan parsing and a 4 MiB response cap.
- Share a five-second budget across each health snapshot's PING/VERSION/STATS; include bounded DNS and a three-second connection budget.
- Keep scan operations on a separate configurable total budget, with a timeout on stalled upload writes. Route native upload MULTISCAN through the same client.
- Return existing API/page failure responses promptly, close network resources and classify timeout scan metrics correctly.

The Java suite passed with **729 passed, 5 existing skipped, zero failures/errors** (734 total; 26 new cases). Tests cover a real TCP peer that never answers, trickled replies, write backpressure, response caps, independent scan budgets, DNS saturation, HTTP surfaces and scheduled-task progress. Real ClamAV and packaged application verification are described with their scope/limits in the validation record.

No schema migration or new Configuration Center field is added. Application version remains 2.1.0. The complete archive includes exact changed-file lists and retains previous validation reports with their original scope. Docker image execution and live external SQL engines were not run locally for this issue; no GitHub push or release publication was performed.

See [settings, behavior and upgrade details](#doc-docs-clamd-timeouts), [current validation](docs/security/clamd-timeouts-validation.json), and [the cumulative change list](#doc-changed-files).
<!-- END: BUG_ISSUE_20.md -->

<a id="doc-security-issue-13"></a>
<!-- BEGIN: SECURITY_ISSUE_13.md -->
### Security issue #13 — forwarded-header trust

Direct requests now ignore forwarded headers by default. A client cannot change its socket IP address or make HTTP pass HTTPS gates with X-Forwarded-* or RFC Forwarded headers. Application version remains 2.1.0; no database migration is needed.

Build this complete source from its extracted root:

```bash
docker build --pull -t clamav-web-client:2.1.0-local .
```

For an existing deployment, retain the existing database URL, credentials, mounts and truststore settings. Apply `SERVER_FORWARD_HEADERS_STRATEGY: none` for direct access. The packaged root Compose replaces the uploaded installation's private endpoints and database credentials with environment placeholders; do not overwrite a working deployment Compose without carrying its values across. Use docker-compose.minimal.yaml for a fresh Configuration Center installation.

For TLS termination, explicitly select native forwarding and set SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES to the proxy's actual socket IP/CIDR. The default (?!) trusts nobody, including in native mode. Replace any existing explicit framework override, including a saved GUI value, then restart/recreate the Web UI. Follow [Forwarded-header trust and proxy TLS — issues #11 and #13](#doc-docs-reverse-proxy-tls) for the complete proxy settings, edge header replacement and migration steps.

The standalone recovery listener now also checks native mode and the proxy peer allowlist before treating a forwarding header as HTTPS. Explicit HTTP confirmation and recovery lockout remain enforced for direct clients.

Validation: Maven verify succeeded (628 tests: 623 passed, 5 existing UnixClamdClientTest tests skipped by their assumptions, zero failures/errors). All 9 packaged recovery/forwarding checks, 36 Configuration Center checks and 11 deployment-helper scenarios passed. Docker image execution was not performed. See docs/security/forwarded-header-trust-validation.json for exact coverage and limits.

[Changed files](#doc-changed-files) lists every changed/new source file relative to the uploaded archive. Runtime databases, uploads, credentials, encryption keys, recovery tokens, local certificates, logs and old generated JARs are excluded from this source package. Keep your existing conf/data volumes when deploying.
<!-- END: SECURITY_ISSUE_13.md -->

<a id="doc-security-issue-14"></a>
<!-- BEGIN: SECURITY_ISSUE_14.md -->
### Security issue #14 — HTTP Basic password lockout

This complete source includes both the forwarded-header fix (#13) and Basic authentication brute-force protection (#14). Application version remains 2.1.0; no database migration or extra deployment flag is required.

HTTP Basic and local form login now share an account-wide counter across IP addresses. Five failed passwords within 15 minutes cause a 15-minute lockout from the fifth failure. Further Basic requests return 429 with login_locked and Retry-After, even with the correct password. A successful Basic or local form login before lockout clears the counter. LDAP keeps a separate account-wide counter; Bearer tokens are unaffected. Blocked requests do not extend the window. Counters remain in process memory.

Build from the extracted source root:

```bash
docker build --pull -t clamav-web-client:2.1.0-local .
```

Keep the existing database credentials, proxy settings and conf/data volumes when updating. Direct access should use SERVER_FORWARD_HEADERS_STRATEGY=none. Proxy TLS requires native forwarding and the actual proxy peer allowlist from the issue #13 instructions; an older explicit framework override still requires migration.

See [HTTP Basic password lockout — issue #14](#doc-docs-basic-auth-lockout) for behavior and tests, docs/security/basic-auth-lockout-validation.json for current verification, and [Changed files](#doc-changed-files) for the file-by-file additions to the previous fixed archive.
<!-- END: SECURITY_ISSUE_14.md -->

<a id="doc-security-issue-15"></a>
<!-- BEGIN: SECURITY_ISSUE_15.md -->
### Security issue #15 — bundled scanner exposure

This complete source retains fixes #13 and #14 and adds scanner isolation:

- No host port is published by the default ClamD service. An optional override binds only to 127.0.0.1.
- ClamD sees only read-only data/uploads and its independent signature volume. The Web UI database, bootstrap password, quarantine and configuration are not mounted.
- Native upload scans use the explicit /app/data/uploads path on both sides.
- The scanner image is pinned by version and verified registry digest.
- The separate REST bridge URL is optional and blank by default.
- EICAR smoke assertions use the current API signatures field, with CI checks for live private-state isolation.

Before starting the narrowed native-path mount, create data/uploads for UID/GID 10001; see [Bundled ClamD isolation — issue #15](#doc-docs-clamd-isolation). Keep existing database settings, conf/data contents and keys. No database migration or application version change is required.

Build from the extracted root using the existing command:

```bash
docker build --pull -t clamav-web-client:2.1.0-local .
```

The pinned Alpine scanner image contains linux/amd64. Validation records distinguish the Compose configuration checks and real native EICAR execution from Docker runtime checks, which require a Docker-enabled host/CI runner. [Changed files](#doc-changed-files) lists cumulative and incremental file changes.
<!-- END: SECURITY_ISSUE_15.md -->

<a id="doc-security-issue-16"></a>
<!-- BEGIN: SECURITY_ISSUE_16.md -->
### Security issue #16: stored provider secrets could be redirected

This cumulative source edition retains issues #13–#15 and requires explicit credential re-entry when an LDAP destination/bind identity or OIDC issuer/client ID changes. Unchanged destinations still accept a blank secret field. Shared validation covers Configuration Center, setup/recovery, review/apply and the compatibility settings service; rejected drafts make no provider connection and change no saved settings.

Newly saved legacy SQL credentials are cryptographically bound to the provider. Existing credentials and keys remain usable; no schema migration or forced rotation is required.

See [behavior, protected fields and upgrade details](#doc-docs-provider-secret-binding), [validation results](docs/security/provider-secret-binding-validation.json) and [the cumulative changed-file list](#doc-changed-files).
<!-- END: SECURITY_ISSUE_16.md -->

<a id="doc-security-issue-17"></a>
<!-- BEGIN: SECURITY_ISSUE_17.md -->
### Security issue #17: watcher coverage and failed-submission recovery

The watcher now traverses the full tree without the 1,000-file or five-level cap. A per-file transaction commits each WATCH job and fingerprint together. Failed creation/marker writes roll back and remain eligible for retry; errors identify their paths at WARN. Existing committed QUEUED work remains recoverable by the queue reconciler.

Fingerprints load once per watched directory, allowed traversal roots are resolved once per poll, and hourly keyset-batch cleanup removes cache rows for deleted paths. Polls cannot overlap. No database schema change is required.

This complete source retains issues #13–#16. See [behavior and legacy cache recovery](#doc-docs-watcher-reliability), [executed validation](docs/security/watcher-reliability-validation.json) and [changed files](#doc-changed-files).
<!-- END: SECURITY_ISSUE_17.md -->

<a id="doc-security-issue-21"></a>
<!-- BEGIN: SECURITY_ISSUE_21.md -->
### Issue #21 — token-root job privacy and canonical authorization

This complete source retains fixes #13–#20 and addresses [issue #21](https://github.com/Kosztyk/clamv-webui/issues/21).

- Apply nonempty token roots to PATH/WATCH job lists, details and progress; restrict upload reads to the submitting token.
- Apply the same policy to linked audit events and pagination totals. Use escaped SQL candidate filters plus final Java checks, including under case-insensitive database collations.
- Canonicalize existing directory grants at issue time, including aliases and symlinked global roots. Preserve pinned grants when the original alias is retargeted; reject invalid/unavailable legacy alias grants.
- Pass the canonical authorization result into job creation, and reject redirected queued PATH/WATCH targets before a daemon command.
- Preserve empty-root endpoint-wide history semantics, role checks, DTO redaction and the prior scanner/upload behavior. Document the stricter upload/audit rules and legacy token reissuance.

The full Java suite passed with **751 passed, 5 existing skipped, zero failures/errors** (756 total; 22 new cases). Tests include 1,201 visible jobs, 501 linked audit events, actual case-insensitive H2 overmatches, canonical aliases, ownership and deterministic authorization/queue race cases. The packaged HTTP verification record identifies its synthetic scanner fixture and exact limits.

Application version remains 2.1.0. No schema migration or new Configuration Center field is required. Rebuild/recreate the application and retain the database, conf/data and keys. No GitHub repository write or release publication was performed.

See [complete semantics and upgrade details](#doc-docs-token-path-scopes), [validation](docs/security/token-path-scopes-validation.json) and [the cumulative changed-file list](#doc-changed-files).
<!-- END: SECURITY_ISSUE_21.md -->

<a id="doc-security-issue-22"></a>
<!-- BEGIN: SECURITY_ISSUE_22.md -->
### Issue #22 — revoke sessions when accounts change

This cumulative complete source retains fixes #13–#21 and fixes stale browser
sessions after local account deletion, password reset, disabling or role changes.
Committed changes expire all registered sessions for that immutable account ID;
local state is also checked before each authenticated browser request. API calls
receive 401 and browser navigation returns to an explanatory login page.

Admin → Users now provides access editing and explicit local/external session
revocation. Local, LDAP and OIDC logins share a one-hour absolute session lifetime
and a 30-minute idle timeout by default. Native ClamdTop connections also respect
session revocation. Basic/CSRF CLI requests and independent scoped Bearer tokens
keep their supported authentication flows.

External memberships remain login-time snapshots: remove access at the IdP and
revoke the recorded external identity's sessions, or wait for the bounded
lifetime and fresh authentication. Explicit registry revocation is per instance;
local database state validation works across instances sharing the database.

No schema migration is required. Build/recreate the application, then sign in
again. See [behavior, settings, administration and limits](#doc-docs-session-revocation)
and [verification results](docs/security/session-revocation-validation.json).
<!-- END: SECURITY_ISSUE_22.md -->

<a id="doc-security-issue-23"></a>
<!-- BEGIN: SECURITY_ISSUE_23.md -->
### Issue #23 — bounded login and scan limiters

This complete source retains fixes #13–#22. Login failure and scan limiter state
now has a strict configurable capacity, indexed TTL expiry and scheduled bounded
cleanup. New keys are rejected at capacity; live lockouts/budgets are retained
instead of being evicted by random-identity churn.

Scan submission throttling runs after authentication and uses token/account IDs,
source-qualified external principals or an anonymous IP fallback. Rotating raw
Authorization headers no longer creates fresh buckets. Basic and browser scans
share the local account's budget across routes and client addresses. Invalid
credentials rejected earlier do not allocate scan state or permit a scan.

The account-wide five-failure/15-minute lockout introduced in #14 is preserved.
The new bounded settings are in Configuration Center and accept deployment
overrides. No schema migration or new dependency is required.

See [policy, capacity behavior, settings and tests](#doc-docs-bounded-limiters) and
[current results](docs/security/bounded-limiters-validation.json).
<!-- END: SECURITY_ISSUE_23.md -->

<a id="doc-security-issue-24"></a>
<!-- BEGIN: SECURITY_ISSUE_24.md -->
### Issue #24 — scan path validation must not disclose target existence

This complete source retains fixes #13–#23. Untrusted path submissions are
screened lexically against trusted configured/canonical roots before resolving
the target. A final canonical containment check still blocks symlink escapes.
Missing, inaccessible and forbidden paths use one safe shared-validator message,
without a rejected path or filesystem exception cause.

UI and legacy/v1 error handling remains generic. Restricted Bearer path failures
now uniformly return 403, including missing targets, so a token cannot probe
existence in another globally permitted directory. Configured root aliases and
permitted in-root aliases remain supported; arbitrary outside aliases are denied.
Canonical job pinning and execution-time checks from #21 are retained.

Rebuild/recreate the application. No migration or new setting is required.
See [validation order, response behavior and compatibility](#doc-docs-scan-path-privacy)
and [current verification](docs/security/path-privacy-validation.json).
<!-- END: SECURITY_ISSUE_24.md -->

<a id="doc-security-update"></a>
<!-- BEGIN: SECURITY_UPDATE.md -->
### Security update: 2.3.9-kosz.2

The Docker Scout screenshot identified `tomcat-embed-core-10.1.55.jar` inside `/app/clamav-web-client.jar`, with these findings:

- CVE-2026-65905: DIGEST authentication replay handling.
- CVE-2026-68525: FORM authentication redirect and method-specific constraints.
- CVE-2026-65182: security constraint ordering.

This update sets the Spring Boot parent property in `pom.xml`:

```xml
<tomcat.version>10.1.60</tomcat.version>
```

The override updates the embedded Tomcat modules together. The GUI/API features remain in place, and the included Compose file now carries forward a documentation-only REST endpoint `http://192.0.2.144:3000`.

#### Why 10.1.60

Although Scout lists 10.1.58 as a fix threshold, Apache says the 10.1.58 release vote did not pass. The fixes were distributed in 10.1.59. Version 10.1.60 also includes subsequent security fixes and is the current 10.1 release checked on 2026-09-28.

Official references:

- https://tomcat.apache.org/security-10.html
- https://tomcat.apache.org/download-10.cgi

The screenshot establishes a vulnerable dependency version; it does not establish that the GUI is exploitable through every listed issue. Exploitability depends on the affected Tomcat features and configuration. The update removes the affected dependency version rather than relying on that distinction.

#### Rebuild your GUI

Extract the source over your source directory while preserving your existing `conf/`, `data/` and any production-specific Compose settings. Use the new image tag `kosztyk/clamav-web-client:2.3.9-kosz.2`.

The archive's Compose filename is `docker-compose.yml`. Use it explicitly so an older `docker-compose.yaml` does not take precedence:

```bash
docker compose -f docker-compose.yml build --pull --no-cache clamav-web-client
docker compose -f docker-compose.yml up -d --force-recreate --no-deps clamav-web-client
docker compose -f docker-compose.yml logs --tail=100 clamav-web-client
```

If maintaining your own Compose file, preserve its settings and change only its image tag to `kosztyk/clamav-web-client:2.3.9-kosz.2`, then build and recreate that file's GUI service explicitly. No REST API image change is required.

Re-scan the newly built image in Docker Scout. The dependency listing should show `tomcat-embed-core`, `tomcat-embed-el` and `tomcat-embed-websocket` at 10.1.60. Scanning a previous tag, digest or running container can still show 10.1.55. Refreshing base images without changing the Maven dependency does not update the Tomcat library packaged inside the application JAR.

This is a targeted dependency fix. A zero-vulnerability Docker image is not claimed; Docker Scout must scan the rebuilt image to evaluate its other contents.
<!-- END: SECURITY_UPDATE.md -->

<a id="doc-docs-beta-deployment-examples"></a>
<!-- BEGIN: docs/BETA_DEPLOYMENT_EXAMPLES.md -->
### v2.1.0beta2 deployment examples and Configuration Center

The repository's root `docker-compose.yml` is a **fresh-install, host-network NGINX** example; it deliberately binds the Web UI to `127.0.0.1:8081`, leaves ClamD port 3310 unpublished, and shares no application data with ClamD. Copy/adapt it **only for a new installation**.

#### A. Local ClamD, secure INSTREAM default

```yaml
services:
  clamav-web-client:
    build: .
    image: clamav-web-client:2.1.0beta2-local
    ports: ["127.0.0.1:8081:8080"] # for HTTPS-terminating proxy on Docker host
    environment:
      CLAMAV_HOST: "clamav-server"
      CLAMAV_PORT: "3310"
      # Leave native-path scan variables UNSET for safe INSTREAM defaults.
    volumes:
      - ./conf:/app/conf
      - ./data:/app/data
    depends_on: [clamav-server]
    restart: unless-stopped
  clamav-server:
    image: "${CLAMAV_BASE_IMAGE:?Set a verified image digest in .env}"
    restart: unless-stopped
    # No ports or application-data volumes
```

Set `CLAMAV_BASE_IMAGE` in `.env` to a verified immutable ClamAV image digest, then `docker compose config -q` and `docker compose up -d --build`. This example requires you to configure a trusted HTTPS proxy before remote clients use HTTP Basic or Bearer authentication. Direct HTTP must never be used for secrets on an untrusted network.

#### B. Add PostgreSQL and trusted HTTPS headers

Merge this block into the **web service** environment of your own Compose file (no credentials in Git):

```yaml
services:
  clamav-web-client:
    environment:
      SPRING_DATASOURCE_URL: "jdbc:postgresql://${POSTGRES_HOST}:${POSTGRES_PORT:-5432}/${POSTGRES_DB}"
      SPRING_DATASOURCE_USERNAME: "${POSTGRES_USER}"
      SPRING_DATASOURCE_PASSWORD: "${POSTGRES_PASSWORD}"
      SERVER_FORWARD_HEADERS_STRATEGY: "native"
      SERVER_TOMCAT_REMOTEIP_INTERNAL_PROXIES: "${TRUSTED_PROXY_CIDR:?Set real backend peer IP/CIDR}"
      SERVER_SERVLET_SESSION_COOKIE_SECURE: "true"
```

Set values privately in your deployment's `.env` or secrets manager, and ensure host port 8081 stays bound to loopback if NGINX runs on that same host. Replace the proxy CIDR with the **actual source IP the Java container observes**, not the public address. NGINX must overwrite `X-Forwarded-For` and `X-Forwarded-Proto` and remove untrusted `Forwarded` headers. Retain all existing PostgreSQL, LDAP, OIDC, data and `conf` volumes during upgrades.

#### C. Remote daemon

Point the web container's `CLAMAV_HOST` and `CLAMAV_PORT` at your remote daemon on a restricted internal network; do not deploy the bundled `clamav-server` in that stack. Use INSTREAM; a remote daemon cannot scan container-local paths it cannot see. `clamd` TCP is not authenticated: firewall it or otherwise isolate its network.

#### D. Native path-based scanning and clamdtop filenames (optional)

```sh
# From the repository root; tested images only
# Prepare the upload dir with UID 10001 and private permissions.
./prepare-upload-dir.sh .
docker compose -f docker-compose.yml -f docker-compose.native-path.yml config -q
docker compose -f docker-compose.yml -f docker-compose.native-path.yml up -d --build
./verify-native.sh
```

The optional native scanner receives only `./data/uploads` read-only and runs as UID 10001 to match `0700`/`0600` ownership. After runtime verification, enable **Native uploaded-path scanning** in Configuration Center and keep **INSTREAM fallback** enabled. If verification fails, disable native scanning until the UID/mount problem is resolved. The group-readable permission workaround is *not* required.

#### E. Settings, cleanup and user interface

In **Administration → Configuration Center**, `Scanning` exposes native uploaded-path scanning, fallback, quarantine, clean-upload deletion and retention. By default, clean and infected uploaded files are removed after successful scans (infected only if quarantine is disabled). Failed/orphaned uploads are eligible for retention cleanup after 24 hours. The Config Center does not create Docker mounts or change the running `clamd` UID.

`Network` exposes forwarded-header strategy, trusted proxy lists, secure cookies and SameSite. Startup-bound network settings require restarting the application. Docker environment overrides always take precedence over saved GUI fields and may lock controls.

#### F. Upgrading from v1 / an existing v2 release

Back up the current database and volumes first. Use [ClamAV Web UI — secure upload scanning deployment](#doc-docs-production-scanning) and the database migration docs. The one-time Flyway baseline flags apply only when intentionally baselining a legacy non-Flyway schema; they are **not** generally required for every database vendor or for new installations. Test migrations on a copy before deploying.

#### Smoke tests

- Login through HTTPS using local credentials and verify `/login?error` remains reachable anonymously; test LDAP separately with an actual directory account and mapped role.
- Submit a clean test upload and EICAR; both must finish with correct verdicts, and completed uploads must be removed when cleanup is enabled and quarantine is off.
- Confirm port 3310 is not publicly exposed and the scanner cannot access `/app/data` DB/secrets.
- If native mode is selected, confirm `clamd` UID `10001`, readonly upload-only mount, and no INSTREAM fallback warnings.
- Check PATH/WATCH functionality separately when removing any legacy full-data mounts.
<!-- END: docs/BETA_DEPLOYMENT_EXAMPLES.md -->

<a id="doc-docs-build-and-features"></a>
<!-- BEGIN: docs/BUILD_AND_FEATURES.md -->
### Complete-source build and feature reconciliation

This is a **full source tree**. The Phase 0 sidebar/theme are retained. Direct ClamD scan, jobs, audit, settings, endpoint administration, watched directories, Quarantine, notification, and live STATS-based ClamdTop backends remain present from the Phase 0 source. API Scan and API Reports have been reintroduced as a newly written optional server-side REST bridge.

#### Important provenance

The **original 2.3.9-kosz.2 GUI source** was not available when producing this archive. The public GitHub branch and supplied source ZIP are older. The REST 1.6.13-kosz.1 service routes were recovered from prior project work, but the original GUI controller, native terminal integration and JavaScript were not. Thus this is not a byte-for-byte restoration, and feature/API parity has to be tested on the actual REST service. This is an architectural deviation that should not be silently treated as completed functionality.

#### New / returned UI features

- API Scan tab: multipart `FILES` upload (multiple files), webhook selection, async submission, API service status and latest external jobs
- API Reports tab: external queue/totals, external jobs and history, status/mode/detection/date/request ID filters, pagination, detail inspection, progress and webhook status/retry, analytics, CSV/JSON export
- Dashboard: separated external REST API statistics and links for API Scan/Reports
- Role enforcement: VIEWER may see summary counters but cannot inspect REST jobs/history, upload, export, or retry webhooks
- Audit: REST uploads and webhook retries recorded in local audit history
- UI: Phase 0 sidebar remains; REST assets rebind after PJAX navigation
- Docker: build locally; inline Compose environment, no `.env` dependency

#### External REST service (tested routes to verify)

By default these are expected to match the REST 1.6.13-kosz.1 interface:

- `POST /api/v1/asyncscan`
- `GET /api/v1/stats`, `/api/v1/jobs`, `/api/v1/jobs/{id}`, `/api/v1/jobs/{id}/progress`
- `GET /api/v1/history`, `/api/v1/scan-history`, `/api/v1/webhooks`, `/api/v1/jobs/{id}/webhook`
- `POST /api/v1/jobs/{id}/webhook/retry`

Paths are configurable through the optional environment variables in [Phase 0 UI + external REST reintegration](#doc-docs-rest-ui-reintegration) (not used by default). The form key is `FILES` by default.

#### Local build

```bash
docker compose config --quiet
docker compose build --no-cache clamav-web-client
docker compose up -d --no-build
docker compose logs --tail=100 clamav-web-client
```

**Back up existing `./data/` and `./conf/` before upgrade**; the archive contains application source and sample settings but not your database or API key. Do not copy a sample `conf` file over customized local settings.

#### Verification notes

- JavaScript syntax: checked using Node 22
- REST Java classes: statically compiled against minimal framework type stubs; this **is not Maven verification**
- HTML templates: parsed (17 templates)
- Docker Compose: YAML syntax and local-build mapping checked
- Maven, Docker engine, live Clamd scan, upstream API and native terminal: **not run in this environment**

Do not declare the complete Phase 0 acceptance criteria passed until `mvn verify`, application boot, native EICAR and external REST upload/history checks pass on your development machine.
<!-- END: docs/BUILD_AND_FEATURES.md -->

<a id="doc-docs-clamdtop-right-gap-fix"></a>
<!-- BEGIN: docs/CLAMDTOP_RIGHT_GAP_FIX.md -->
### ClamdTop right-side black-strip fix

The requested issue is the unused black strip **inside** the xterm panel to the
right of the rendered native clamdtop ncurses screen, not the main application
sidebar or global app shell. Previous page-wide/overlay navigation mode is
reverted.

#### Root cause

`native-clamdtop.js` derived PTY columns using a hard-coded 8.4 px character
width, which did not match the browser renderer's actual monospace font metrics.
The PTY was started with the wrong number of columns, so ncurses colored only
part of the available terminal width.

#### Correction

- Open terminal first; measure actual **rendered cell width** from the
  `.xterm-screen` canvas and rendered terminal column count; fall back to
  `term.charMeasure` when no renderer metrics are available.
- Compute available space from the terminal element's content box and scrollbar.
- Resize xterm before the WebSocket connects, sending exactly the same columns
  and rows to the native clamdtop PTY at startup.
- Observe terminal container and viewport resize and reconnect only when needed.
- Preserve normal sidebar/navigation; no overlay/menu.
- Keep `app.webhook.*`, REST scan/report adapters, and database settings unchanged.

#### Verification

1. Open ClamdTop in the browser at your regular desktop resolution.
2. Confirm the colored ncurses screen extends to near the right edge of its
   surrounding terminal panel (at most one glyph + scrollbar space).
3. Change browser width; terminal should reconnect at the new width without a
   persistent black strip.
4. Confirm Connect/Disconnect, terminal typing, REST queue and Discord webhook
   settings continue to work.

Maven, Docker runtime and a live remote clamd session were not available in the
artifact-authoring environment. The actual PTY rendering must be confirmed on
the deployment host.

#### Browser validation

A Chromium headless test of the bundled xterm renderer (using a mock WebSocket)
validated terminal grid sizing at 800px, 1120px, and 1440px wide. The remaining
non-grid gap was at most one text cell plus the normal 8px container padding.
The native clamdtop executable and remote daemon were not part of this browser test.
<!-- END: docs/CLAMDTOP_RIGHT_GAP_FIX.md -->

<a id="doc-docs-closed-issue-audit"></a>
<!-- BEGIN: docs/CLOSED_ISSUE_AUDIT.md -->
### ClamAV Web UI 2.1.0 closed-issue audit

Reviewed the uploaded full-source archive against all 57 GitHub issues numbered [#1 through #57](https://github.com/Kosztyk/clamv-webui/issues?q=is%3Aissue+state%3Aclosed) and the open pull request [#81](https://github.com/Kosztyk/clamv-webui/pull/81). The ZIP keeps the Maven and application version at `2.1.0`.

#### Findings and changes

- The uploaded ZIP predates GitHub `main` at `d09409a71a01a01022ed23ce54badd44758324f9`. The audit incorporates the subsequent PostgreSQL V9 compatibility and migration-fixture changes, Configuration Center changes, CI fixes, and release documentation. It also restores executable modes from Git for the affected scripts. [GitHub main revision](https://github.com/Kosztyk/clamv-webui/commit/d09409a71a01a01022ed23ce54badd44758324f9)
- The ZIP includes PR #81's conditional coverage comparison. The workflow reports a Git diff error as a job failure, and the new tests exercise the actual workflow step in temporary Git repositories. Both Maven test runs and static analysis remain blocking on full CI. The candidate's minimum is **82%**. When application or Maven inputs change, the relative comparison fails on a drop greater than **0.01 percentage point**. Integration timing can still affect a comparison on an application change. [Coverage and upgrade guide](#doc-docs-queue-coverage-upgrade-hardening)
- The CLI, MCP, Docker, and identity guides now agree on the actual settings for TLS-terminating proxies. Direct access ignores forwarded headers by default. A TLS-terminating proxy uses `native` and an explicit peer allowlist. [Proxy TLS guide](#doc-docs-reverse-proxy-tls)
- The first full CI run for PR #81 completed **26 of 26 jobs successfully** at `c13b23b28f26a893b0562b7a79271d8dd8b072da`. These included Java 21/25, Java quality, four database engines (H2 in Java verification, PostgreSQL/MySQL/MariaDB in the database matrix), H2 and PostgreSQL live upgrades, Docker smoke, browser, the CLI platform matrix and integration, API contract, and security jobs. The candidate and baseline builds in `java-quality` passed. The relative coverage step was inapplicable on this CI-only revision. Application and test files in the ZIP match that revision. The ZIP's workflow refinements were checked locally. [Full PR CI run](https://github.com/Kosztyk/clamv-webui/actions/runs/45055371545)
- The active ruleset for `main` requires pull requests and the up-to-date `gate` check, blocks deletion and force pushes, and has no bypass actors. Before the audited refresh, the scheduled run passed all 26 jobs. The earlier push-triggered run failed at the relative coverage comparison addressed by #81. [Ruleset](https://github.com/Kosztyk/clamv-webui/rules/27534708) · [Scheduled run](https://github.com/Kosztyk/clamv-webui/actions/runs/45196805231) · [Push run](https://github.com/Kosztyk/clamv-webui/actions/runs/45054560337)
- The versioned source includes tag-triggered verification, signing, and draft publication. The one-time publisher created the original `v2.1.0` release without attached assets. At audit time, public GHCR access and the private vulnerability reporting setting were unverified. The release page lists the downloads available for this version. [Publication run](https://github.com/Kosztyk/clamv-webui/actions/runs/45042026915) · [Published release](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.0) · [Release runbook](#doc-release)

#### Local checks

- The static release gate, issue-specific source checks, standalone Java checks, actionlint, and version check for `v2.1.0` passed.
- `go vet ./...` and `go test -race ./...` passed with Go 1.26.11. Two builds produced identical checksums for all six CLI targets with version `2.1.0`.
- The H2 startup query check used the shipped V1 and V5 SQL and 140 queued rows plus one interrupted row. Adding one million completed jobs left the same H2 index scan count of 142 and the same 100-ID result limit.
- The full Java, Docker, and live database-upgrade results come from the linked GitHub Actions run. Local Maven dependency resolution remained incomplete.

#### Issue-by-issue evidence

| Issue | Implementation and verification evidence |
| --- | --- |
| [#1](https://github.com/Kosztyk/clamv-webui/issues/1) | The packaged login and error templates and permitted routes break the reported redirect loop. `SecurityConfig`, `templates/login.html`, `UiSmokeTest`. The reporter confirmed the earlier fix. |
| [#2](https://github.com/Kosztyk/clamv-webui/issues/2) | Webhook serialization handles absent result fields. Discord receives the appropriate payload. `NotificationService`, `NotificationServiceTest`, `Issue39WebhookPrivacySignatureTest`. |
| [#3](https://github.com/Kosztyk/clamv-webui/issues/3) | LDAP/AD supports bind, user/group search, mapped roles, and local fallback. `DynamicLdapAuthenticationProvider`, `LdapPropertyAliasesTest`, `LdapConfigurationUiTest`. |
| [#4](https://github.com/Kosztyk/clamv-webui/issues/4) | OIDC supports an SSO login option, lazy issuer discovery, and claim-based roles. `IdentityOidcConfiguration`, `ExternalOidcUserServiceTest`, `OidcConfigurationUiTest`. |
| [#5](https://github.com/Kosztyk/clamv-webui/issues/5) | H2 remains the standalone default. The packaged JDBC drivers and Flyway migrations support PostgreSQL, MySQL, and MariaDB. `Phase2H2MigrationTest`, `Phase2DatabaseIT`, and the CI vendor matrix. |
| [#6](https://github.com/Kosztyk/clamv-webui/issues/6) | The observer reads mounted daemon configuration and surfaces it in the UI. Endpoint synchronization and inherited scan limits and exclusions are wired into scanning. `ClamdConfigurationObserverTest`, `DaemonConfigurationUiTest`, `DaemonPolicyScanBoundaryTest`. |
| [#7](https://github.com/Kosztyk/clamv-webui/issues/7) | Prometheus exposes protected scan and daemon metrics. Grafana, scrape, and alert examples ship in `dashboards/`. `PrometheusEndpointTest`, `PrometheusMetricsContractTest`, `MonitoringDashboardTest`. |
| [#8](https://github.com/Kosztyk/clamv-webui/issues/8) | `clamctl` implements authentication, status, scans, job history/watch, and audit commands. Go platform and built-server integration jobs passed on #81. [CLI commands](#doc-cli-readme) |
| [#9](https://github.com/Kosztyk/clamv-webui/issues/9) | `clamctl mcp serve` implements stdio and local HTTP transports, scan and read tools, and the requested resources. `cli/internal/cli/mcp.go` and `mcp_test.go`. [MCP guide](#doc-docs-mcp) |
| [#10](https://github.com/Kosztyk/clamv-webui/issues/10) | The Docker runtime runs as UID/GID 10001. `Dockerfile` and `scripts/smoke-non-root.sh`. Docker smoke passed on #81. |
| [#11](https://github.com/Kosztyk/clamv-webui/issues/11) | Direct TLS and allowlisted proxy TLS both support bearer auth. The stale CLI and MCP proxy instructions were corrected. `ApiTokenDirectTlsIntegrationTest`, `ApiTokenProxyTlsIntegrationTest`. |
| [#12](https://github.com/Kosztyk/clamv-webui/issues/12) | Webhooks use a bounded async dispatcher, connection/read deadlines, and a destination policy. `NotificationDispatchTest`, `WebhookDeliveryClientTest`, `WebhookAddressPolicyTest`. |
| [#13](https://github.com/Kosztyk/clamv-webui/issues/13) | Default forwarding is `none`. Native mode requires trusted peers. Untrusted-proxy and default-allowlist tests exercise that boundary. Active docs and examples now match it. |
| [#14](https://github.com/Kosztyk/clamv-webui/issues/14) | Basic and form authentication share the local account's lockout budget. Tests cover blocking and clearing failed attempts. `BasicLoginLockoutFilter`, `BasicAuthenticationLockoutIntegrationTest`. |
| [#15](https://github.com/Kosztyk/clamv-webui/issues/15) | The default Compose keeps ClamD on the internal network and omits the app data mount. The scanner image is pinned. Optional native path mode shares only uploads. `docker-compose.yml`, `docker-compose.native-path.yml`. |
| [#16](https://github.com/Kosztyk/clamv-webui/issues/16) | Changing the LDAP destination/bind identity or OIDC issuer/client ID requires an explicit credential before test/save. `ProviderSecretGuard`, `AuthenticationSettingsSecretBindingTest`, `ConfigurationProviderSecretTest`. |
| [#17](https://github.com/Kosztyk/clamv-webui/issues/17) | Bounded watcher batches continue through large trees. Job submission and processed markers are coordinated, with retry and pruning. `WatcherPersistenceTest` verifies 2,500 files. `WatcherFailedScanRetryIntegrationTest` covers retry. |
| [#18](https://github.com/Kosztyk/clamv-webui/issues/18) | Terminal upload cleanup, rollback cleanup, file permissions, and retention are implemented. `UploadStorageService`, `StorageRetentionService`, `UploadBatchPersistenceTest`. |
| [#19](https://github.com/Kosztyk/clamv-webui/issues/19) | Bounded stored names, visible quarantine failures, and short metadata transactions after copying are implemented. `UploadStorageTest`, `UploadBatchPersistenceTest`, `QuarantineEvidenceRegressionTest`. |
| [#20](https://github.com/Kosztyk/clamv-webui/issues/20) | ClamD uses bounded TCP/Unix operations and separate scheduler capacity. `ClamdProbeTimeoutIntegrationTest`, `ClamdSchedulingTest`, `TcpClamdClientTest`. |
| [#21](https://github.com/Kosztyk/clamv-webui/issues/21) | Canonical token roots restrict path submits and PATH/WATCH job reads, including list/detail/progress. `TokenJobScope`, `ScopedJobPages`, `ApiV1PathScopeIntegrationTest`. |
| [#22](https://github.com/Kosztyk/clamv-webui/issues/22) | Local account changes invalidate browser sessions. Admins can revoke local and external sessions. `SessionRevocationIntegrationTest`, `SessionLifecycleHttpIntegrationTest`, `SessionWebSocketGuardTest`. |
| [#23](https://github.com/Kosztyk/clamv-webui/issues/23) | Lockout and scan admission use bounded, expiring state. Scan limits follow authenticated identities. The lockout, limiter, and cache tests include one-million-entry input loops. |
| [#24](https://github.com/Kosztyk/clamv-webui/issues/24) | Path validation applies lexical scope before filesystem probing, then checks canonical containment with a generic denial. `PathPolicyTest`, `PathPrivacyIntegrationTest`. |
| [#25](https://github.com/Kosztyk/clamv-webui/issues/25) | Audit values are truncated before insert and audit writes fail independently of the completed operation. `AuditService`, `AuditEventWriter`, `AuditServiceTest`. |
| [#26](https://github.com/Kosztyk/clamv-webui/issues/26) | User, endpoint, and settings inputs receive explicit validation and form feedback. `Issue26AdminFormsTest` and the user, endpoint, and settings validation tests. |
| [#27](https://github.com/Kosztyk/clamv-webui/issues/27) | Session and locale cookie policies are explicit. Trusted Direct HTTP setup can persist the session-cookie exception independently of forwarded-header mode. `CookieLocaleSecurityTest`, `CookieSessionHttpIntegrationTest`, `ConfigurationCoreTest`. |
| [#28](https://github.com/Kosztyk/clamv-webui/issues/28) | History uses paged projections with detail fields loaded separately. Startup uses indexed requeue and bounded ID selection. `Issue28JobHistoryTest` inspects SQL. `Issue28StartupRecoveryTest` and the local H2 million-row fixture verify bounded queue selection. |
| [#29](https://github.com/Kosztyk/clamv-webui/issues/29) | Eligible trees use guarded native MULTISCAN. Fallback has bounded parallelism and keeps partial failures and detections. `Issue29DirectoryScanTest` exercises 10,000 files and an unreadable file. |
| [#30](https://github.com/Kosztyk/clamv-webui/issues/30) | Authenticated oversized requests with known length get early 413. The servlet part can move on the same filesystem, and hashing is integrated into the copy fallback. `UploadAdmissionFilterTest`, `UploadBatchPersistenceTest`, `Issue30MultipartConfigurationCenterTest`. |
| [#31](https://github.com/Kosztyk/clamv-webui/issues/31) | The monitor shares a per-endpoint, single-flight TTL cache and reduces polling when hidden. `Issue31ClamdSnapshotCacheTest`, `Issue31CacheTtlConfigurationCenterTest`. |
| [#32](https://github.com/Kosztyk/clamv-webui/issues/32) | REST history uses a shared snapshot cache with reduced polling and a 10 MiB upstream body limit. Oversize yields 502. `RestJobHistoryCacheTest`, `RestMonitorIntegrationTest`, `Issue40RestSecurityTest`. |
| [#33](https://github.com/Kosztyk/clamv-webui/issues/33) | Configuration observation uses the configured schedule without opening an idle transaction. Client reuse is keyed by endpoint configuration. `Issue33ConfigurationPollingTest`, `Issue33ClientReuseTest`. |
| [#34](https://github.com/Kosztyk/clamv-webui/issues/34) | Vendor Flyway migrations cover requested history, roles, and audit index prefixes. `Phase2MigrationFixture` checks those prefixes after fresh and legacy migrations. |
| [#35](https://github.com/Kosztyk/clamv-webui/issues/35) | Signature metrics cap distinct labels and aggregate overflow. The test feeds 10,000 names and checks metric cardinality and event accounting. `ScanMetrics`, `Issue35MetricCardinalityTest`. |
| [#36](https://github.com/Kosztyk/clamv-webui/issues/36) | File-backed H2 uses `DB_CLOSE_DELAY=0` and resets the old packaged setting. `Issue36H2ShutdownTest` exercises Hikari close and legacy reopen. Docker smoke exercises graceful shutdown. |
| [#37](https://github.com/Kosztyk/clamv-webui/issues/37) | Pinned base images, a minimized runtime, liveness health check, and JDK 21 alignment are present. The workflow measures base and candidate image sizes. [Container checks](#doc-docs-issue37-container-maintenance) |
| [#38](https://github.com/Kosztyk/clamv-webui/issues/38) | The ClamdTop subprocess uses an environment allowlist, atomic per-user and global caps, and an idle timeout. `Issue38NativeClamdtopSecurityTest`, `ClamdtopSessionBudgetTest`. |
| [#39](https://github.com/Kosztyk/clamv-webui/issues/39) | Viewer telemetry uses a safe projection and generic errors. Webhooks hide server paths by default and sign the JSON body. `Issue39ViewerHttpPrivacyIntegrationTest`, `Issue39WebhookPrivacySignatureTest`. |
| [#40](https://github.com/Kosztyk/clamv-webui/issues/40) | Non-loopback HTTP with an API key requires explicit opt-in. The REST bridge bounds bodies and sanitizes errors. `RestTransportPolicy`, `Issue40RestSecurityTest`. |
| [#41](https://github.com/Kosztyk/clamv-webui/issues/41) | Both CSV exporters share an encoder that prefixes hazardous cells while keeping their original contents. `CsvCellEncoderTest` and REST export tests. |
| [#42](https://github.com/Kosztyk/clamv-webui/issues/42) | Runtime config is ignored. The safe example ships. Legacy plaintext webhook settings migrate to encrypted storage. `Issue42LegacyWebhookMigrationTest`, `scripts/check-issue42-runtime-config.py`. |
| [#43](https://github.com/Kosztyk/clamv-webui/issues/43) | Shared endpoint validation and legacy JSON error mapping return 404 for missing endpoints and 400 for disabled endpoints. `Issue43LegacyApiIntegrationTest`. The deprecation is documented. |
| [#44](https://github.com/Kosztyk/clamv-webui/issues/44) | A persisted LDAP directory identifier preserves principals over host changes. StartTLS uses strict hostname verification. `Issue44LdapDirectoryIdentityTest`, `Issue44StartTlsHostnameVerificationTest`. |
| [#45](https://github.com/Kosztyk/clamv-webui/issues/45) | Vendored assets have SHA-256 records, Actions and image bases are pinned, and Dependabot and scanners are configured. `scripts/check-issue45-supply-chain.py`. |
| [#46](https://github.com/Kosztyk/clamv-webui/issues/46) | Dead service paths were removed. Browser and API submissions share transactional persistence, with rollback across a failed multi-file batch. `UploadBatchPersistenceTest`, `scripts/check-issue46-service-layer.py`. |
| [#47](https://github.com/Kosztyk/clamv-webui/issues/47) | Smoke checks and failure artifacts are wired. The active `main` ruleset requires `gate`. The scheduled full run passed, while the last main push reproduced #81. |
| [#48](https://github.com/Kosztyk/clamv-webui/issues/48) | One workflow reports `gate` on every PR, validates selected jobs, and forces a full matrix for CI control changes. `ci-detect-changes.py`, `ci-evaluate-gate.py`, `test-ci-gate.py`. |
| [#49](https://github.com/Kosztyk/clamv-webui/issues/49) | The source workflow checks exact tag, POM, main ancestry, and the green push gate before full validation, draft assembly, and protected publication. The one-time v2.1.0 publication lacks the expected attached assets. |
| [#50](https://github.com/Kosztyk/clamv-webui/issues/50) | The POM is canonical. Version checks cover runtime metadata, OpenAPI, CLI, Compose, README, and the release tag. `check-versions.py --tag v2.1.0` and the mismatch tests passed locally. |
| [#51](https://github.com/Kosztyk/clamv-webui/issues/51) | The source workflow builds and scans both GHCR architectures, creates SBOMs/provenance, signs the immutable digest, and smoke-tests that digest before promotion. The public v2.1.0 GHCR pull and signature remain unverified. |
| [#52](https://github.com/Kosztyk/clamv-webui/issues/52) | CodeQL, dependency/image/filesystem scans, Gitleaks, and workflow/Dockerfile linting are wired into the gates. Scanner and policy checks passed on the full PR workflow. |
| [#53](https://github.com/Kosztyk/clamv-webui/issues/53) | Spotless, SpotBugs/FindSecBugs, PMD, Enforcer, the 82% JaCoCo floor, and the Java 21/25 matrix are active. #81 scopes only the relative comparison, and the guide now matches the workflow. |
| [#54](https://github.com/Kosztyk/clamv-webui/issues/54) | Go lint, vulnerability, test, build, reproducibility, and integration jobs are wired. The tag release workflow signs and reverifies CLI checksums. The published v2.1.0 release lacks signed binaries and checksum assets. |
| [#55](https://github.com/Kosztyk/clamv-webui/issues/55) | Spectral, controller/CLI contract checks, MockMvc response schemas, oasdiff, and CLI integration feed the required gate. `Issue55OpenApiContractIntegrationTest` and `scripts/issue55-api-contract.py`. |
| [#56](https://github.com/Kosztyk/clamv-webui/issues/56) | The source includes the release runbook, changelog, security guidance, PR template, and CODEOWNERS. GitHub's private reporting setting remains unverified. |
| [#57](https://github.com/Kosztyk/clamv-webui/issues/57) | H2 and PostgreSQL previous-release upgrades verify migrations, persisted records, authentication, and settings. Both passed on #81. The ZIP incorporates the PostgreSQL legacy-constraint migration fixture and checks. |
<!-- END: docs/CLOSED_ISSUE_AUDIT.md -->

<a id="doc-docs-comprehensive-source-review-2026-11-14"></a>
<!-- BEGIN: docs/COMPREHENSIVE_SOURCE_REVIEW_2026-11-14.md -->
### Comprehensive full-source review — 2026-11-14

#### Scope and limits

Baseline: the complete source after issues #36–#57, distributed as
`clamav-webui-v2.1.0beta2-issue57-upgrade-path-gate-full-source.zip`.
The review checked **all archive file contents by type** (text decoding, Python,
JSON, YAML, XML/SVG, HTML, JavaScript and shell parsing; Java 21 syntax parsing,
Go formatting), checked exact-file duplicates, and manually inspected critical
Java services, the Go/Java interface, Maven POM, Flyway upgrade probe and
fixtures, Dockerfile, GitHub CI/release workflows, and security/publishing scripts.
This is an extensive source-level inspection, **not proof that every branch of
runtime code or every dynamic feature works**. Binary assets were inventoried
and inspected for packaging/privacy rules, not reverse-engineered. Dead methods
cannot be conclusively identified by text search because Spring dependency
injection, Jackson reflection, Thymeleaf, scheduler and CLI entry points all
create valid dynamic references. No unverified methods have been deleted.

The runner has Java 21, Python 3, Node 22, and Go 1.23, but **no Maven, Docker,
or Go 1.25 toolchain** and no usable Maven Central network. Therefore Spring
integration tests, actual database migrations, external scanners, GHCR
signatures and Docker smoke checks were **not executed**. Real release
acceptance remains dependent on the GitHub runners.

#### Corrected source defects

| Severity | Finding | Remedy and regression |
|---|---|---|
| **High** | Issue #53's `scripts/issue53-prepare-baseline.py` failed whenever an older base POM already contained `ci-quality`, making *every future Java PR* fail after #53 was merged. | Replace the existing baseline quality profile with the candidate's scanner configuration; reject duplicate profiles. Expanded negative tests. |
| **High** | `scripts/ci-detect-changes.py` did not select the complete build/security matrix after CI workflow or gate-selector changes. A workflow change could pass without exercising CodeQL or Docker. | Changes to both CI/release YAMLs, the selector, or gate evaluator now select **all** CI scopes; added negative scenario in `test-ci-gate.py`. |
| **Medium** | The release's `spotless:check` used `-Dspotless.ratchet.ref=HEAD`, a zero-diff reference that effectively disabled formatting checks. | Changed to `HEAD^` and added a policy test that rejects `HEAD`. **Limit:** this checks the tagged commit against its immediate parent. The required earlier `main` CI gate still enforces PR-delta formatting. A clean full-project formatter pass has not been established. |
| **Low** | `pom.xml` SCM publishing metadata still referred to the upstream author's repository instead of `Kosztyk/clamv-webui`. | Corrected Maven SCM connection/developerConnection/URL without changing author attribution; added regression assertion. |

`test-full-source-audit-regressions.py` now runs in the always-reporting CI
static job and in `scripts/release-gate.sh`. This protects the corrections
against recurrence.

#### Remaining risks — intentionally *not* silently "fixed"

| Severity | Area | Observation / next action |
|---|---|---|
| **High (performance)** | `ScanExecutionService.init()` | The `LinkedBlockingQueue<>` is unbounded and `locallyQueued` retains one reference for each waiting job. Large backlogs can cause memory pressure. The persisted database reconciliation makes a bounded queue possible, but the commit callbacks must gracefully defer rejected submissions, and reconciliation/fairness/shutdown must be load-tested. Do not replace this queue with `CallerRunsPolicy` without evaluating API latency and transaction behavior. |
| **High (release assurance)** | Java/Go/Docker/DB integration | Syntax and policy checks cannot prove real Spring startup, H2/PostgreSQL upgrade, secrets decryption, OSV/Trivy, Cosign or the six-platform Go build. Require **live successful GitHub Actions jobs** before publishing. |
| **Medium (quality debt)** | Java formatting/static findings | Spotless uses incremental formatting; existing findings are baseline-compared and the JaCoCo line-coverage minimum is provisionally only 5%. Full automated refactoring or dead-code removal is unsafe without compiler/runtime analysis. Ratchet threshold and debt down as baseline reports become available. |
| **Medium (release maintenance)** | `config/upgrade-baseline.json` | The predecessor is deliberately pinned to `v2.1beta1`. Future releases must refresh this tag, SHA, fixture and version expectations after validating the replacement. It is not an automatic latest-release finder. |
| **Medium (release formatting)** | `release.yml` | The new `HEAD^` ratchet avoids the self-comparison but is not a substitute for an all-source formatting baseline. Ensure all Java files changed since the previous release have been checked by PR CI. |
| **Low** | Duplicate file inventory | Exact duplicates are limited to intentional shared/vendor SQL migration variants, historical fixtures, and vendored artwork/licensing. None was removed without a verified equivalence/use-site proof. |

#### Security and local-network privacy

The package privacy audit succeeded. No project-specific LAN addresses from
previous homelab examples remain. The 8 RFC1918 literal occurrences in the
Java source are deliberate synthetic private-network **negative test fixtures**
in two test classes. These are never network endpoints used by deployed code.
The source archive includes no runtime database, `conf` keys, `.env`, certificates,
or production credentials. This audit does not erase sensitive data from
historical Git commits, tags or previously published ZIPs.

#### Validation performed

- Full-file inventory and UTF-8 parse (1,365 baseline files; 1,345 text files;
  145,611 lines), Python AST, JSON/YAML, XML/SVG, HTML syntax and shell/JS parsing:
  **0 parse/syntax failures** at baseline.
- Java 21 compiler parser: **300 Java files, 0 syntax errors**.
- Go source `gofmt -l`: **no formatting differences**.
- Node configuration-observer regression: **5/5 passing**.
- All **42** applicable standalone repository check scripts: **42/42 passing**
  against the revised tree, including all relevant issue #36–#57 checks.
- `bash scripts/release-gate.sh --static-only`: output reached
  `RELEASE GATE COMPLETE`; compilation/browser tests were explicitly skipped
  as required by that mode; the containing tool invocation exceeded its
  execution wait limit, so only the captured completion log is asserted.
- Maven POM XML, workflow/Compose YAML and source-package privacy checks
  completed; full runtime validation remains pending.

#### Release acceptance before touching production

1. Open a PR and require the single `CI / gate` result to pass on the **PR and
   on the final `main` commit**; inspect Java 21/25, Spotless, PMD, SpotBugs,
   JaCoCo, Go, Docker/Trivy, browser, API and database matrix results.
2. For a release tag, require the **full** `release-tests`, H2/PostgreSQL
   `upgrade-path`, Testcontainers, signed CLI, digest-pulled GHCR smoke and
   post-signature verification jobs. Do not publish merely on static success.
3. Load-test concurrent submissions and scan-queue recovery before deploying
   to high-traffic installations. A separate bounded-queue change needs a
   durable DB-retry behavior and regression coverage.
4. Back up `data/` and `conf/` and the external database before any migration.
   Follow [release procedure](#doc-release) for explicit approval and rollback.
<!-- END: docs/COMPREHENSIVE_SOURCE_REVIEW_2026-11-14.md -->

<a id="doc-docs-phase0-verification"></a>
<!-- BEGIN: docs/PHASE0_VERIFICATION.md -->
### Phase 0 verification report

**Source baseline:** uploaded `clamv-webui-main.zip` (`main` snapshot dated 2026-08-13, Maven version 2.3.6).  This is a source patch, not a certified build of an existing production image. Maven integration tests provide an isolated bootstrap password so they do not leave a real `data/bootstrap-admin-password` in the checkout.

#### Implemented

- Restored Thymeleaf templates for every routed login, operations and admin page; `error.html`; consistent sidebar; existing PJAX navigation hooks.
- New `/clamdtop` live UI backed by existing `ClamdTopService.snapshot()` via role-scoped `/api/clamdtop` endpoint, with escaped text-only command/file rendering.
- Kept native `MULTISCAN` on uploads; Compose now mounts `./data` at `/app/data` on both services so clamd can see upload paths. INSTREAM fallback is explicit.
- `SecurityConfig` permits `/error` and static assets, protects admin URLs; disabled H2 console by default. Exception handler no longer redirects all errors to dashboard (could hide template errors).
- Environment/DB secrets: generated per-install admin password in `data/bootstrap-admin-password` (POSIX 0600), optional `CLAMAV_BOOTSTRAP_ADMIN_PASSWORD`, password length policy, last-enabled-admin deletion safeguard; warning for legacy `admin/admin` accounts.
- `PathPolicy` resolves real filesystem paths (including symlinks) for allowlisted roots and targets; enforced at queueing, directory watching and execution for PATH/WATCH jobs.
- Existing null-safe webhooks preserved. Added notification on successful `OK` scans (existing code had only found/error notifications). Added API audit recording for upload and path requests.
- Compose, `build_docker.sh`, README, security/deployment guide, `.gitignore`, `.dockerignore`, GitHub Actions workflow and EICAR smoke script.

#### Verified in this local session

| Check | Result |
|---|---|
| Java 21 `javac` on standalone PathPolicy and AtomicPropertiesFile | PASS |
| Standalone Java filesystem test (canonical file, denied external path, symlink escape, 0600 atomic settings) | PASS |
| JavaScript syntax using Node `--check` | PASS |
| Shell `bash -n` | PASS |
| YAML parsing of Compose and CI workflow using PyYAML | PASS (structural parser only) |
| HTML structure parsing for all 15 Thymeleaf templates | PASS (HTML syntax only, not Thymeleaf rendering) |

#### Not yet verified here

- Maven dependency resolution and `mvn verify` (Maven not installed; container cannot reach Maven Central).
- Real Spring Boot / Thymeleaf rendering tests, role restrictions, audit/webhook JUnit suite (requires Maven dependency resolution).
- Docker image build/run, `docker compose config` CLI validation and EICAR integration scan (Docker CLI/daemon not available).
- Behavioral parity with a separately deployed native/ncurses ClamdTop binary (the supplied source contained `ClamdTopService`, but not the deployed terminal implementation). The web STATS monitor has been reconstructed, rather than importing unavailable production terminal assets.

The CI workflow is designed to verify these once committed to GitHub on an environment with Docker, Maven and network access. **Do not deploy to production until those checks pass.**

#### Reproduce on a Docker-equipped host

```bash
mvn -B -ntp verify
docker compose config --quiet
docker compose up -d --build
scripts/smoke-eicar.sh
docker compose logs --tail=100
docker compose down
```

Use an isolated, newly created `./data` folder for acceptance; back up existing `./conf` and `./data` before upgrading. This is a non-destructive verification run only if the source is tested separately from production data.
<!-- END: docs/PHASE0_VERIFICATION.md -->

<a id="doc-docs-phase1-header-and-clamdtop-flush-fit"></a>
<!-- BEGIN: docs/PHASE1_HEADER_AND_CLAMDTOP_FLUSH_FIT.md -->
### Phase 1: right-hand header retained; native ClamdTop panel flush fit

#### User-requested layout

The header's right side retains this precise sequence in the shared Thymeleaf
shell: **language selector**, **User: username**, **Dark Theme** toggle, and
**Logout**. The label says `Dark Theme`, not `Theme`; the existing working toggle,
session locale route, username binding and CSRF-protected logout are unchanged.

#### Native ClamdTop black border regression

The black area in the screenshots was **inside the ClamdTop terminal panel**, not
the application's sidebar. No fullscreen/overlay/sidebar changes are made.

Two independent problems created visible black strips:

1. `#native-clamdtop-terminal` added an 8px black padding, a contrasting border,
   and a black background (`#03060c`) around the native ncurses content.
   ClamdTop itself renders ANSI color 0 as `#2e3436`. We removed the padding,
   border, and rounding and made the xterm default background and viewport
   match the ncurses color, so sub-cell remainders are visually seamless.
2. The previous fit algorithm calculated cell width by dividing `.xterm-screen`
   width by initial terminal columns. **The vendored xterm implementation adds
   `viewport.scrollBarWidth` to `.xterm-screen` width.** The result therefore
   overestimated the real glyph width and allocated too few columns, creating
   a widening black strip. The new calculation uses the renderer's actual
   painted cell width, with the canvas width as fallback. It also hides the
   scrollback gutter in this alternate-screen ncurses terminal.

The existing authenticated PTY/WebSocket process, ClamdTop keyboard controls,
connection buttons, external REST monitor, dashboard, tokens, Discord settings,
and Docker configuration have not been modified by this revision.

#### Verification carried out

- Real headless Chromium, local mock WebSocket, using the *bundled old xterm
  renderer*, viewport widths 750/1000/1450/1850 px at DPR 1 and DPR 2.
- Painted canvas gap is <= 8px (one native glyph cell), with background
  `rgb(46, 52, 54)` continuous to the panel edge; padding and border are 0.
- Viewport resize updates the terminal grid and WebSocket dimensions, but does
  **not** reconnect a manually disconnected session.
- The header markup is covered by `UiSmokeTest.originalTopbarControlsRenderWithDarkThemeLabel`.
- Run the optional browser regression as:
  `python scripts/test-native-clamdtop-browser.py`
- The Phase 1 static checks and JS syntax validation were run locally.

**Not verified here:** the Maven/JUnit suite, actual Docker image startup,
remote clamd connection and true ncurses rendering against a daemon. Run the
host-side build and inspect the native terminal at your browser resolution.
<!-- END: docs/PHASE1_HEADER_AND_CLAMDTOP_FLUSH_FIT.md -->

<a id="doc-docs-phase1-header-restoration"></a>
<!-- BEGIN: docs/PHASE1_HEADER_RESTORATION.md -->
### Phase 1 header restoration

This revision changes only the shared application header markup, its focused CSS, and one rendering regression test. It keeps the Phase 0/Phase 1 layout, security, REST monitor, API tokens, native ClamdTop, Discord webhook settings and Docker Compose unchanged.

The restored right side follows the provided reference: English/Українська language selector (existing `/setLocale` session route), `User: <username>`, `Dark Theme` label and accessible switch (existing `themeToggle` JavaScript/localStorage), and `Logout` action with CSRF. The current locale display is driven from the server's session locale. Changing language redirects to the dashboard, preserving the application's existing locale-switch route. Full i18n coverage of new Phase 0/Phase 1 text is outside the scope of this cosmetic fix.

#### Verification

Run `mvn -B verify` or `docker compose build --no-cache clamav-web-client` on a Maven/Docker capable machine. Use the dashboard to verify the four header elements and test the theme switch across page navigation, logout, and both language choices.
<!-- END: docs/PHASE1_HEADER_RESTORATION.md -->

<a id="doc-docs-phase31-auth-form-persistence-layout-fix"></a>
<!-- BEGIN: docs/PHASE31_AUTH_FORM_PERSISTENCE_LAYOUT_FIX.md -->
### v2.0.0 — Authentication form persistence and responsive shell fix

> **Current v2.1.1 configuration:** global application fields are edited only in Configuration Center. Former Settings/Authentication bookmarks redirect there; old provider, metrics and observer write routes are retired. Use Test connection, Review changes and Apply; restart provider changes when indicated. Diagnostic/client pages remain read-only. Earlier form behavior described below is historical. See [the consolidation audit](#doc-docs-configuration-consolidation) and [current setup](#doc-docs-configuration-center).

This is a source-preserving maintenance update to the Phase 3.1 application. It does not change Flyway migrations, the PostgreSQL schema, configured provider credentials, scan jobs, the API, or the ClamdTop implementation.

#### What changed

- `Administration > Authentication`: LDAP/AD and OIDC/SSO Test and Save now use CSRF-protected same-origin JSON requests. They no longer reload the page. Test only probes the provider; **Test does not save**. Save persists validated settings to `auth_provider_settings` and activates them for new sign-ins. Failed requests keep the entire in-browser draft, including a newly typed secret. After a successful Save, a typed secret field is emptied, and the page indicates the secret is stored. After a successful Test, the secret remains in the form so a subsequent Save can persist it.
- Missing LDAP fields are listed explicitly. If `Enable LDAP login` is checked, an LDAPS or StartTLS URL, manager DN, base DN, user search filter, group search base, at least one explicit role group and a configured bind secret are required. Activation still requires a successful connection/TLS check. **To save a partially completed configuration, keep the provider disabled, then configure certificates, test, and enable it.**
- Saving a new secret requires HTTPS. When terminating TLS at a reverse proxy, configure `native` forwarding and allowlist the proxy addresses so Spring sees the public HTTPS scheme. Password inputs are write-only. [Proxy TLS configuration](#doc-docs-reverse-proxy-tls)
- Without JavaScript, the original redirects still function and retain non-secret draft fields after Test or validation failure. Secrets are never placed in flash messages or HTML.
- Tab navigation fetches the current Authentication page after Save.
- Sidebar grows with the full menu and page. Footer sits at the bottom of the main column on short pages, follows the content on long pages, and is included on login and error pages. App version remains **2.0.0**.

#### How to verify

1. Back up the existing PostgreSQL database and `conf` volume; build the updated source with `docker compose build --no-cache clamav-web-client` (this runs the Maven suite).
2. Open `https://YOUR_WEBUI/admin/settings/authentication`; expand LDAP / AD.
3. Enter a valid `ldaps://...` server URL, base DN, bind DN, user search filter `(uid={0})`, group search base (e.g. `ou=groups`), viewer group and bind password. Use the trusted LDAP CA certificate in the Java truststore.
4. Click **Test LDAP connection**. The page must not reload or clear the fields; it must explicitly say that Test did **not** save.
5. If Test fails, edit the field/certificate and retry. The existing typed fields remain visible. If validation reports a missing field, it must identify the field.
6. Click **Save LDAP settings**; expect a successful persistence message, the provider's saved indicator, and a cleared password input (without deleting the encrypted saved credential). If the enable checkbox is checked, the provider must pass the connection test to activate.
7. Reload the page and confirm the nonsecret settings persist, the saved-secret indicator remains set and the provider state is correct. Restart the container and verify again.
8. Verify the login page shows LDAP only when enabled and a local administrator can still log in with LDAP offline.
9. Repeat the draft/Test/Save sequence with OIDC and then compare the footer/sidebar alignment on a short and a long page.

#### Important constraints

- A Test is not a Save. The submitted new secret is temporarily held only in the browser form; after a full reload it must be entered again unless already saved encrypted in the database.
- TLS trust is not relaxed. A failed directory bind, network timeout, or untrusted LDAP CA prevents enabling a provider; see [Phase 3 — LDAP / Active Directory and OIDC authentication](#doc-docs-phase3-enterprise-identity) and [ClamAV Web UI 2.0.0 — Phase 3.1 Authentication Management](#doc-docs-phase31-auth-management).
- Already-saved settings in PostgreSQL are preserved. No `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` is required for this update.
- Maven and live external LDAP/IdP verification must be executed on the Docker-enabled build host; static checks and browser layout tests alone are not sufficient to certify the authentication chain.
<!-- END: docs/PHASE31_AUTH_FORM_PERSISTENCE_LAYOUT_FIX.md -->

<a id="doc-docs-phase31-auth-management"></a>
<!-- BEGIN: docs/PHASE31_AUTH_MANAGEMENT.md -->
### ClamAV Web UI 2.0.0 — Phase 3.1 Authentication Management

> **Current v2.1.1 configuration:** global application fields are edited only in Configuration Center. Former Settings/Authentication bookmarks redirect there; old provider, metrics and observer write routes are retired. Use Test connection, Review changes and Apply; restart provider changes when indicated. Diagnostic/client pages remain read-only. Earlier form behavior described below is historical. See [the consolidation audit](#doc-docs-configuration-consolidation) and [current setup](#doc-docs-configuration-center).

> Historical phase notes. In the Configuration Center edition, explicit deployment values override central and legacy UI settings; central identity changes require restart. Use [current Configuration Center instructions](#doc-docs-configuration-center) for precedence, encrypted configuration and recovery.

#### Migration / safety

1. Back up the existing PostgreSQL `appdb` database using `pg_dump -Fc` and back up mounted `./conf` and `./data`.
2. Upgrade on a copy first; Flyway adds `auth_provider_settings` in V4. Existing V1-V3 schemas and rows remain unchanged.
3. Keep `SPRING_FLYWAY_BASELINE_ON_MIGRATE=false`. Do not force a new baseline on existing migrated databases.
4. Restart with both providers off or with existing Docker bootstrap defaults; **local login is always available** and requires a strong password. Confirm local login and an end-to-end scan after restart.
5. In the UI, use **Administration → Settings → Manage Authentication** (or the Authentication sidebar item). The Local/Recovery guidance remains visible. LDAP/AD and OIDC/SSO are individually expandable from their buttons; enabled providers open automatically.

#### Precedence, persistence, and immediate changes

LDAP accepts both the original configuration and the issue #3 `SECURITY_LDAP_*`
aliases. Its admin form includes **Group search filter**. Details and filter
placeholder semantics are in [LDAP configuration compatibility](#doc-docs-ldap-configuration-compatibility).

* Environment variables `CLAMAV_IDENTITY_LDAP_*` and `CLAMAV_IDENTITY_OIDC_*` are **bootstrap/fallback values**, used until a particular provider is first saved in the UI. After saving, the provider's UI configuration overrides the Docker values across restarts.
* Each provider is independent. Saving a disabled provider retains its settings but hides that provider's login option.
* Providers are registered with Spring Security at startup without connecting to them. LDAP's authentication provider is built only on login; OIDC issuer discovery is lazy. Settings changes increment a revision and replace registrations for **new** sign-ins without restart. Existing sessions retain their authorities until they log in again.
* This is **single-replica configuration**. Multiple replicas require a shared key and coordinated settings refresh before HA can be claimed.
* The fixed OIDC registration ID is `clamav` and callback is `https://YOUR-WEBUI-DOMAIN/login/oauth2/code/clamav`. The provider issuer must be HTTPS and trusted by the JVM. The application defaults to `none` for direct access. For TLS termination, configure `native` mode and an allowlist for the proxy that rewrites forwarding headers. Keep `SERVER_SERVLET_SESSION_COOKIE_SECURE=true` for TLS access. [Proxy TLS configuration](#doc-docs-reverse-proxy-tls)

#### Credentials and rotation

* Password/client secret inputs are write-only. Blank means **keep the existing secret when the destination and bind/client identity are unchanged**. Changes to those fields require credential re-entry before Test or Save; see [current provider secret protection](#doc-docs-provider-secret-binding). New legacy SQL credentials use provider-bound AES-256-GCM ciphertext. No secret is rendered in the page or written into logs/audit.
* The encryption key is stored separately in `./conf/auth-settings.key` (`/app/conf/auth-settings.key` in the container) with owner-read/write permissions. It is created on first secret save. Back it up with the database. Losing it prevents decrypting saved secrets; restore it, or recover by restoring database/key backup. Do not delete it on upgrade.
* Alternatively set `CLAMAV_AUTH_SETTINGS_KEY` to a base64-encoded 32-byte key, or `CLAMAV_AUTH_SETTINGS_KEY_FILE` to a persistent/secret-mounted file holding that key. Keep it stable across restarts and rotate only in a coordinated recovery procedure.
* Secret changes through the UI are rejected unless `HttpServletRequest.isSecure()` reports true. Access the application over HTTPS behind a trusted proxy and configure forwarded headers correctly. The legacy HTTP admin pages remain functional without exposing secrets.
* LDAP service passwords and OIDC client secrets from Docker secrets still work as bootstrap settings. Do not keep plaintext secrets in Docker Compose.

#### Activation and tests

* Test LDAP by making a TLS-protected manager bind and reading the root context. Enter user search base/filter, group search base, member attribute, optional nested-group depth and exact comma-separated viewer/operator/admin groups. Do not enable LDAP over unprotected LDAP connections.
* Test OIDC via issuer discovery over trusted HTTPS. Discovery **does not prove** that a client ID/secret is valid; complete one real Authentik or Keycloak sign-in to test the authorization-code exchange, session state, nonce and group claims.
* Saving with Enable checked automatically probes the provider first. If verification fails, the **previous working** settings remain active. Saving disabled settings is allowed offline.
* Unmapped external group members are denied. `ROLE_ADMIN` requires an explicitly listed group and role grants are audited; identities use source-qualified immutable principals and are not provisioned into `app_users`.
* Local emergency login cannot be disabled through this page. API tokens remain separate from interactive cookie auth, and POST forms require CSRF.
* Audit events: `AUTH_PROVIDER_UPDATED`, `AUTH_PROVIDER_TEST`, `EXTERNAL_LOGIN` and `EXTERNAL_ADMIN_GRANTED`.

#### Acceptance checklist

1. Verify Flyway V4 in PostgreSQL and persistence across restart, with no changes to legacy scan jobs/roles/audit.
2. Confirm provider **configuration panels** are initially collapsed when disabled, while their toggle buttons and Local/Recovery remain visible. Enabled provider panels must automatically expand. Confirm the local administrator remains usable during a simulated external IdP outage.
3. Test LDAP LDAPS/StartTLS with a trusted certificate, wrong bind secret, wrong user password, nested groups, and unmapped group denial.
4. Test Authentik and Keycloak issuer discovery and full SSO sign-in with valid/invalid groups, logout, and reverse-proxy forwarded host.
5. Confirm viewer/operator/admin permissions, audit entries, CSRF enforcement, and API bearer-token behavior.
6. Back up encryption key + database, restart, and verify that the new provider configuration persists and still authenticates.
7. Run `docker compose build --no-cache clamav-web-client` (Maven tests inside build), then `mvn -B -Pdb-integration verify` on a Docker-enabled host for PostgreSQL/MySQL/MariaDB migration tests. Real LDAP/OIDC end-to-end tests require reachable IdPs and are not validated by static checks alone.

#### Versioning

**Application version: 2.0.0**, carried by Maven's artifact version, the local Compose image tag, the login page, and the common footer. This is a product version, distinct from schema migration version **V4** and security protocol version **/api/v1**. The app version remains 2.0.0 across this seven-request implementation scope unless explicitly changed.

#### Authentication page disclosure behavior

* The **Local / Recovery** section stays visible at all times on the Authentication page.
* The **LDAP / AD** and **OIDC / SSO** controls remain visible even when those providers are disabled. Clicking each control independently expands/collapses its corresponding settings form without changing or saving any configuration.
* A provider whose **effective enabled setting** is `true` (from saved UI configuration, or Docker fallback) automatically opens on page load. If both are enabled, both forms are visible; if neither is enabled, neither form is initially displayed.
* The Test/Save actions retain their existing CSRF and server-side checks. The redirect fragment (`#ldap` or `#oidc`) reopens the relevant form after a successful or failed submission so the administrator can review the message.
* The page also works after PJAX sidebar navigation because its disclosure behavior is initialized on the existing `clamav:page-ready` event. The application version remains **2.0.0**.
<!-- END: docs/PHASE31_AUTH_MANAGEMENT.md -->

<a id="doc-docs-phase31-auth-save-http405-root-cause"></a>
<!-- BEGIN: docs/PHASE31_AUTH_SAVE_HTTP405_ROOT_CAUSE.md -->
### v2.0.0 Phase 3.1 — Authentication Save HTTP 405 root-cause fix

> **Current v2.1.1 configuration:** global application fields are edited only in Configuration Center. Former Settings/Authentication bookmarks redirect there; old provider, metrics and observer write routes are retired. Use Test connection, Review changes and Apply; restart provider changes when indicated. Diagnostic/client pages remain read-only. Earlier form behavior described below is historical. See [the consolidation audit](#doc-docs-configuration-consolidation) and [current setup](#doc-docs-configuration-center).

#### Root cause (reproduced in Chromium)

The Authentication page's JavaScript used:

```javascript
const endpoint = submitter?.formAction || form.action;
```

`HTMLButtonElement.formAction` is a reflected property whose value for a Save
button **without** an explicit `formaction` attribute is the current page URL,
not the containing form's action URL. As a result, clicking **Save LDAP settings**
(or **Save OIDC settings**) sent `POST /admin/settings/authentication`.
The Spring MVC endpoint at that URL has only a GET handler, so it correctly
responded with `405 Method Not Allowed`. LDAP was not involved in this 405.

The Test buttons already had explicit `formaction` attributes, explaining why
Test reached the appropriate controller while Save did not.

#### Fix

- The JavaScript honors `submitter.formAction` **only if** the submit button
  explicitly carries the `formaction` attribute; otherwise it uses `form.action`.
- Both Save buttons now have an explicit, Thymeleaf-generated `formaction`:
  `/admin/settings/authentication/ldap/save` and
  `/admin/settings/authentication/oidc/save`.
- The shell includes a versioned authentication-management.js asset URL, so the
  browser will request the new file rather than reuse the previous cached copy.
- Existing CSRF, HTTPS-only secret submission, write-only secret handling,
  persistence and authorization checks were **not changed**.

#### Regression coverage

- `scripts/test_authentication_form_routes.py` loads the **real** HTML template
  (with Thymeleaf URL placeholders materialized) and the production JavaScript
  into Chromium. It simulates both provider Test and Save responses, checks that
  the browser emits exactly the required URLs, tests the old missing-formaction
  case, preserves form fields after failure, and verifies the browser's HTTP
  secret-submission guard. The network is mocked: this is **not** an LDAP or
  PostgreSQL integration test.
- `Phase31AuthenticationUiTest.authenticationButtonsRenderExplicitSaveAndTestPostTargets`
  covers Thymeleaf-rendered form URLs and both Spring MVC AJAX POST endpoints.
  Execute in Docker or a Maven/JDK 21 environment; it was not executable in
  this artifact-building environment.

#### Deployment without changing the existing environment

The included `docker-compose.yml` is a **sample** and may use H2 and port 8080.
Do **not** replace the active Compose file on a PostgreSQL installation using
port 8081. Instead, update the application source or merge application sources
into the currently deployed Compose project. Preserve all of its PostgreSQL,
NGINX/HTTPS and LDAP environment variables, `conf` and `data` volume mounts.

After backing up database and volumes, rebuild from the application's Compose
working directory:

```bash
docker compose build --no-cache clamav-web-client
docker compose up -d --no-deps --no-build --force-recreate clamav-web-client
```

Browse to `https://YOUR_SERVER/login`, sign in as local admin and open
Administration > Authentication. Saving and testing should now send requests
ending with `/ldap/save` or `/ldap/test`, respectively (similarly for OIDC).
Use browser DevTools Network to verify the exact request URL and JSON response.

**Other blocker:** LDAP log `ssl/tls alert certificate unknown` indicates a
separate Java truststore/CA problem. With **Enable LDAP** selected, Save also
requires a successful LDAP test before activating the provider. Until that CA
is trusted by the ClamAV Java runtime, the corrected Save may legitimately
return a JSON validation failure, rather than HTTP 405. For test environments,
settings can first be saved with the provider disabled; enable after TLS
trust and binding are verified.
<!-- END: docs/PHASE31_AUTH_SAVE_HTTP405_ROOT_CAUSE.md -->

<a id="doc-docs-phase31-ldap-viewer-navigation-fix"></a>
<!-- BEGIN: docs/PHASE31_LDAP_VIEWER_NAVIGATION_FIX.md -->
### LDAP Viewer navigation — v2.0.0 UI consistency fix

#### Why `kosztyk` receives HTTP 403 on Scan and Scan Jobs

LDAP group `clamav-viewers` is mapped to `ROLE_VIEWER`. The existing role contract in
[Deployment and verification index](#doc-docs-readme) and SecurityConfig permits `GET /dashboard`, `/main`, `/clamdtop` to VIEWER.
`/scan`, `/jobs`, `/jobs/{id}` are OPERATOR/ADMIN pages and can expose paths and job detail.
This is *not* an LDAP authentication problem: the identity and group mapping are working.

#### Minimal UI correction

- Show **Scan** and **Scan Jobs** sidebar links only to OPERATOR and ADMIN roles.
- On the dashboard, render a scan job ID as non-clickable text for VIEWER-only users.
- Keep the authorized OPERATOR/ADMIN links unchanged.
- Do not broaden scan, file path, job detail, API or admin server permissions.
- Local admin and ClamdTop behavior are unchanged. No migration or configuration changes.

#### How to test scanning using the current LDAP test account

In Authentication → LDAP / AD, set **Operator groups** to `clamav-viewers` and save,
then log out and log back in with `kosztyk`. This gives *every member* of that
LDAP group OPERATOR rights: acceptable for a disposable test server, not preferred
for production. Production should use a separate LDAP group `clamav-operators`
and put only approved scan operators in it. The operator role includes viewer rights.

The role is computed at authentication time; an existing session does not automatically
receive the new authorization after saving a mapping.

#### Verification

`ViewerSidebarAuthorizationTest` covers the rendered sidebar for VIEWER, OPERATOR,
and ADMIN, as well as the server's denial of direct viewer GET requests to scan/jobs.
Execute `mvn test` (or `docker compose build clamav-web-client`) before deployment.
Run a browser login as viewer and as operator after upgrading.
<!-- END: docs/PHASE31_LDAP_VIEWER_NAVIGATION_FIX.md -->

<a id="doc-docs-phase4-six-language-ui"></a>
<!-- BEGIN: docs/PHASE4_SIX_LANGUAGE_UI.md -->
### ClamAV Web UI v2.0.0 — Six-language UI

#### Supported languages

| Code | Language | Menu label |
|---|---|---|
| `en` | English (default) | English |
| `uk` | Ukrainian | Українська |
| `ro` | Romanian | Română |
| `fr` | French | Français |
| `es` | Spanish | Español |
| `de` | German | Deutsch |

Choose the language from the header dropdown on any authenticated page or from the language links on the login page. Switching reloads the current page in the chosen language. The `clamav_lang` cookie retains the selection for up to 365 days, including across logout and browser restarts. A new browser without this cookie defaults to English, regardless of its `Accept-Language` header.

The `/setLocale` endpoint is accessible before login and validates the requested language against the six permitted codes. Its `returnTo` argument accepts **only local application paths**; external redirect targets are rejected. The selected language does not modify authentication, group-to-role mappings, password handling, configuration or database records.

#### Scope and implementation

- Localized: sidebar, header, login/logout, dashboards, endpoint health, ClamdTop control labels, scanning forms, jobs, API scan/report controls, admin settings, webhook settings, endpoints, users, API token controls, LDAP/OIDC administration and Phase 4 configuration observer.
- Shared translation catalog: `src/main/resources/static/js/i18n-catalog.js` (328 UI strings in each of five additional languages). English is the authored template fallback.
- Existing message bundles: `messages.properties` and `messages_uk.properties` are retained and new `messages_ro.properties`, `messages_fr.properties`, `messages_es.properties`, `messages_de.properties` translate the legacy service messages.
- UI translation runtime: `src/main/resources/static/js/i18n.js`. It works after PJAX changes and for new asynchronous status elements, and translates placeholders, titles and accessibility labels where cataloged.
- The user-entered and technical values are **not translated**: login names, scan paths, LDAP distinguished names and filters, tokens, passwords, endpoint addresses, ClamdTop terminal output, raw REST API JSON, ClamAV signature names, protocol identifiers, command-line instructions, and audit record payloads.
- Some unusual or dynamically assembled server diagnostics may still appear in English. Do not translate raw external-service error content indiscriminately: it could conceal important technical identifiers.
- The change has no new Flyway migrations; it does not rewrite the existing authentication implementation or scanning pipeline.

#### Build and test

From the source directory:

```bash
python3 scripts/check-i18n.py            # Python 3 + Node; Chromium checks optional with playwright
mvn -B -ntp verify                         # actual project compile/tests (required before deploy)
docker compose build --no-cache clamav-web-client
```

Run the UI manually in all six languages: start from `/login`, select each language, log in, follow ordinary and PJAX navigation through Dashboard, Scan, API Reports, Authentication and Configuration, observe a live status update, log out and log back in. Verify that the saved language persists and does not affect role assignments or entered credentials. Refresh and restart the container, then repeat. Confirm `en` is the default in a fresh browser profile.

**Verification performed in the authoring environment:** browser tests for six locales, dynamically inserted elements and protected inputs; Java syntax compilation of changed classes against isolated stubs; JavaScript syntax checks; complete catalog shape checks. **Not performed:** full Maven build, actual HTTP `/setLocale` integration, LDAP/OIDC sessions and live ClamdTop on your Docker host. These still require release gating on the server.
<!-- END: docs/PHASE4_SIX_LANGUAGE_UI.md -->

<a id="doc-docs-rest-and-native-clamdtop-restoration"></a>
<!-- BEGIN: docs/REST_AND_NATIVE_CLAMDTOP_RESTORATION.md -->
### Restoring API Scan, API Reports and *native* ClamdTop in Phase 0 UI

#### Objective and provenance

The working application shown in the October 2026 screenshots used the external ClamAV REST API and an **actual interactive ncurses `clamdtop`** console. The Phase 0 reconstruction mistakenly replaced those with a non-following upload form, mismatched REST JSON adapters, and an STATS-only monitor. This build retains the Phase 0 layout and corrects these concrete regressions.

**Provenance limitation:** This ZIP is based on the 2.3.6-derived Phase 0 source plus the reconstructed external REST client, not the exact 2.3.9-kosz.2 original source. Exact feature parity, API schema compatibility and live native terminal behavior cannot be certified without that source and a live build against the existing deployment. Do not deploy to production before acceptance checks pass.

#### Changes

1. `/api-scan`: after `POST /rest-monitor/upload`, normalize `{"success":true,"data":{"job_id":"...","status":"queued"}}`, display job ID, poll `/rest-monitor/jobs/{id}`, and render the resulting file-level verdict/detections whenever present. Keep the reports link and refresh the live list.
2. `/api-reports`: normalize nested `success/data/jobs` and `success/data/history` responses, paginate/filter returned records, display job detail, progress, verdict and link to file-level results. Return an explicit API-format error instead of silently displaying an empty list on unknown schemas. Dashboard and reports stats recursively map common counter fields, including zero values.
3. `/rest-monitor/history`: if the server does not implement `/api/v1/history` (404), fall back to `/api/v1/jobs` and select terminal-status jobs. If the server returns a valid but empty history, **do not invent jobs**.
4. `/clamdtop`: real `/usr/bin/clamdtop` process attached to a pseudo-terminal (`/usr/bin/script`), streamed through a same-origin authenticated WebSocket and rendered with bundled xterm.js. Supports endpoint selection, Connect/Disconnect, input keys, ANSI color, and browser resize reconnect. The earlier STATS API still exists at `/api/clamdtop` for programmatic use.
5. Build adds `clamav-daemon`, `util-linux`, `ncurses-term` to **the Web UI runtime image only**. No extra ClamAV daemon is started in that image; `clamdtop` connects to the selected configured ClamD endpoint.

##### Known differences from the original

- The native monitor is recreated using the actual executable and terminal protocol, not recovered from the original 2.3.9 WebSocket implementation. Some key binding, layout, and resize behavior may differ.
- The reports adapter supports common JSON wrappers. Exact report fields/scan history semantics remain dependent on the external REST API version.
- Job analytics and CSV/JSON export are derived from the limited list returned by the configured REST API, not from a separate analytics database. Their completeness depends on the API's list and pagination semantics.
- The bundled terminal renderer is a legacy MIT-licensed xterm.js build. Do not remove the accompanying license.

#### Local-build deployment (test host)

**Preserve original working 2.3.9 source and image separately.** Copy existing `./data` and `./conf` safely before switching versions, with the service stopped when making an H2 DB snapshot. Do not overwrite or delete the `.mv.db` database or change authentication secrets.

Extract this complete ZIP into an empty directory, enter the folder that contains `Dockerfile`, `pom.xml` and `docker-compose.yml`, then:

```sh
docker compose config --quiet
docker compose build --no-cache clamav-web-client
docker compose up -d --no-build
docker compose logs -f clamav-web-client
```

The Web UI base image and `clamav-daemon` apt packages can still download during image build; **only the application image is locally built, rather than pulled from Docker Hub**.

#### Acceptance checks (must be completed on your test host)

- `/api-scan`: upload an EICAR test file through the external REST API; get an accepted job ID, queued/running status, then completed/detected verdict and per-file detection name. Verify the same ID shows in `/api-reports`.
- `/api-reports`: compare scanned/infected/bytes counters and the exact retained job ID against the original REST API. All jobs, finished history, filters, detailed job results and downloads should display.
- `/clamdtop`: open native console and confirm ClamD host/port, native ncurses screen, memory/queue, keyboard `h`, `q`, `r`, and active filenames from a shared-volume path scan. **INSTREAM scans cannot expose filenames to clamdtop.**
- `/dashboard`, `/scan`, `/jobs`, `/admin/settings`, `/admin/endpoints`, `/admin/users`, `/admin/watch`, `/admin/audit`: verify no regression, correct user access and persistent data.
- If a reverse proxy is used, make sure `/ws/clamdtop` passes `Upgrade: websocket` and forwards cookie/session headers over HTTPS/WSS.

REST API is configured inline in Compose: `CLAMAV_REST_URL`, `CLAMAV_REST_FORM_KEY=FILES`, and optionally `CLAMAV_REST_API_KEY`. The **ClamdTop endpoint comes from the saved endpoints database**, so `CLAMAV_HOST` in Compose may not override an existing default endpoint. Use the endpoint selector, or Admin > Endpoints, to select the correct ClamD daemon.

If the REST service returns different paths, configure `CLAMAV_REST_STATS_PATH`, `CLAMAV_REST_JOBS_PATH`, `CLAMAV_REST_HISTORY_PATH`, `CLAMAV_REST_SCAN_PATH`, and related variables as described in [Phase 0 UI + external REST reintegration](#doc-docs-rest-ui-reintegration). Never provide a browser-supplied upstream URL.

#### Validation performed in preparation environment

- Parsed all Java main/test source files with the JDK compiler parser: syntax check only, no type linking.
- `node --check` on the updated REST and native terminal scripts.
- Loaded bundled xterm.js in Node and checked terminal constructor + writer/keyboard APIs.
- Verified XML and YAML parse, and the complete ZIP integrity.

**Not performed here:** full Maven test suite, Docker build, authenticated WebSocket end-to-end test, live ClamD 1.4.x terminal, or REST API 1.6.x schema/e2e tests. Do not treat these as passed.
<!-- END: docs/REST_AND_NATIVE_CLAMDTOP_RESTORATION.md -->

<a id="doc-docs-rest-ui-reintegration"></a>
<!-- BEGIN: docs/REST_UI_REINTEGRATION.md -->
### Phase 0 UI + external REST reintegration

#### Provenance and compatibility

This full archive merges the Phase 0 visual shell with **newly reconstructed** external REST API pages.
The source of the previously deployed `2.3.9-kosz.2` REST module was **not** present in the supplied archive or public GitHub `main`. These are functional replacements, **not a verbatim restoration** of that module. Exact upstream endpoint compatibility, multi-file upload semantics and reporting schemas must be tested against your REST server before promotion to production.

##### Preserved, rebuilt or pending

| Feature | State |
|---|---|
| Phase 0 dashboard/sidebar/theme | Retained |
| Direct GUI uploads, path scans, jobs, watch, endpoint/users/settings/audit | Retained |
| Phase 0 live STATS-based ClamdTop and native path scans | Retained |
| External API Scan form, multi-file upload proxy and webhook selection | Reconstructed; requires upstream verification |
| External API Reports, jobs/history pagination, filtering, job detail | Reconstructed; requires upstream verification |
| External API analytics and CSV/JSON export | Reconstructed from API history response; upstream pagination limits apply |
| Original native terminal emulator (`native-clamdtop.js`) | **NOT restored**: original module unavailable |
| Original 2.3.9 Java controller/JS contract | **NOT restored verbatim**: unavailable |
| Original v2.3.9 localized UI text | Not restored; base UI English (original message resources retained) |

##### Architectural difference from deployed 2.3.9

Because its source is missing, the REST monitor was reconstructed as a configurable, *allowlisted HTTP adapter*, secured using existing Spring Security roles and CSRF protection. It does not proxy arbitrary browser-selected URLs; `CLAMAV_REST_API_KEY` stays server-side. This differs from any implementation details in the unavailable module. This decision reduces secret disclosure, SSRF, and viewer access to scan history; it may require adapting the REST endpoint mappings to the exact upstream service.

#### Configuration (inline in Docker Compose; no .env dependency)

Existing values preserved:

- `CLAMAV_REST_URL` (for example `https://rest-scanner.example:3000`)
- `CLAMAV_REST_API_KEY` (blank if the API does not require auth)
- `CLAMAV_REST_ALLOW_INSECURE` (default `false`; required to send an API key over non-loopback `http://`; **use HTTPS whenever possible**; also configurable in Configuration Center)
- `CLAMAV_REST_FORM_KEY` (default `FILES`)
- `CLAMAV_REST_TIMEOUT_SECONDS` (default `10`)
- `CLAMAV_REST_UPLOAD_TIMEOUT_SECONDS` (default `3600`)
- `CLAMAV_REST_REPORT_MAX_JOBS` (default `5000`)

Optional route overrides, necessary if the REST API has different paths:

- `CLAMAV_REST_STATS_PATH` default `/api/v1/stats`
- `CLAMAV_REST_JOBS_PATH` default `/api/v1/jobs`
- `CLAMAV_REST_HISTORY_PATH` default `/api/v1/history`
- `CLAMAV_REST_WEBHOOKS_PATH` default `/api/v1/webhooks`
- `CLAMAV_REST_SCAN_PATH` default `/api/v1/asyncscan`
- `CLAMAV_REST_SCAN_HISTORY_PATH` default `/api/v1/scan-history`
- `CLAMAV_REST_WEBHOOK_FIELD` default `webhookId`
- `CLAMAV_REST_AUTH_MODE` `x-api-key` (default) or `bearer`

With a nonempty API key, HTTP to any non-loopback destination without `CLAMAV_REST_ALLOW_INSECURE=true` is rejected at startup. See [issue #40 migration details](#doc-docs-issue40-rest-transport-security).

Routes under `/rest-monitor/` are authenticated browser-to-WebUI requests. All upstream calls originate from the Web UI container. `GET /rest-monitor/summary` allows VIEWER, OPERATOR and ADMIN; the job/history/detail, upload, export and analytics routes require OPERATOR/ADMIN. `/api-scan` and `/api-reports` are OPERATOR/ADMIN pages.

Upstream jobs/history responses may be an array or `{jobs:[...]}`, `{history:[...]}`, `{items:[...]}`, `{results:[...]}` or `{data:[...]}`. Returned timestamps, status and modes are passed through from the upstream service. Reports are limited to the *returned page*; metrics and CSV/JSON exports must not be interpreted as complete lifetime totals without verifying pagination on the upstream REST service. Do not claim that ClamAV signatures replace a sandbox or reputation API.

##### CSV export formula safety (issue #41)

CSV exports prefix an apostrophe to potential spreadsheet formulas while preserving every original character (`-5` → `'-5`, `==x` → `'==x`). Leading `|` and `%` are also protected, and normal values keep their original text after CSV unquoting. For exact unmodified source values with no spreadsheet-specific prefix, use JSON export. See [issue #41](#doc-docs-issue41-csv-export-integrity).

#### Verification

```sh
docker compose config --quiet
docker compose build --no-cache clamav-web-client
docker compose up -d --no-build
docker compose logs --tail=100 clamav-web-client
```

Then, as an OPERATOR or ADMIN, open `http://HOST:8080/api-scan` and `http://HOST:8080/api-reports`, use the test API server to validate the configured URL paths, submit a benign test and EICAR file, and verify webhooks and report history. Test VIEWER access to those two pages and `/rest-monitor/jobs` returns 403.

The included test suite covers UI rendering, authorization and the adapter's basic HTTP functionality. An actual upstream integration run is still required.

The external REST 1.6.13-kosz.1 implementation includes `GET /api/v1/jobs/{id}/progress`, job webhook status and a POST webhook retry endpoint. These are forwarded as protected `/rest-monitor/jobs/{id}/progress`, `/rest-monitor/jobs/{id}/webhook`, and `/rest-monitor/jobs/{id}/webhook/retry`. REST POSTs use Spring CSRF protection; no passwords or API keys are sent to browser JavaScript.
<!-- END: docs/REST_UI_REINTEGRATION.md -->

<a id="doc-docs-security-dependency-update"></a>
<!-- BEGIN: docs/SECURITY_DEPENDENCY_UPDATE.md -->
### Dependency security revision 1 — 30 October 2026

This revision replaces the affected runtime dependency versions behind all 18
CVEs shown in the supplied Docker Scout screenshots. It keeps the application
version at 2.0.0 and identifies the revised image as `2.0.0-security.1`.

#### Dependency changes

| Component | Attached source before this revision | Revised runtime |
| --- | --- | --- |
| Spring Boot | 3.5.16 | 4.0.9 |
| Spring Framework | 6.2.19 | 7.0.10 |
| Embedded Tomcat | 10.1.55 | 11.0.27 |
| Jackson 2 core/databind | 2.21.5 | 2.21.7 |
| Jackson 3 core/databind | Not present | 3.1.7, managed by Boot 4 |
| Log4j API and SLF4J bridge | 2.24.3 | 2.25.5 |
| MariaDB Connector/J | 3.5.8 | 3.5.10 |

These are resolved dependency versions, checked against the nested libraries in
the built executable JAR. Boot manages the compatible dependency set. The
existing PostgreSQL 42.7.13 override is retained.

The two Spring findings affect Spring Framework through 6.2.19. At verification,
Maven Central did not publish a later 6.2 patch. The revision therefore moves to
the stable Boot 4.0 line, which provides patched Spring Framework 7.0.10. This is
a framework migration, rather than five independent version overrides.

#### Reported CVEs and corresponding fixes

Each CVE below links to its published CVE record, including the affected version
ranges and upstream advisory references. The version column is the version
actually packaged in this revision, rather than an asserted minimum fix.

| Reported CVE | Dependency | Revised packaged version |
| --- | --- | --- |
| [CVE-2026-65637](https://www.cve.org/CVERecord?id=CVE-2026-65637) | Tomcat | 11.0.27 |
| [CVE-2026-65905](https://www.cve.org/CVERecord?id=CVE-2026-65905) | Tomcat | 11.0.27 |
| [CVE-2026-47884](https://www.cve.org/CVERecord?id=CVE-2026-47884) | Spring Framework | 7.0.10 |
| [CVE-2026-47890](https://www.cve.org/CVERecord?id=CVE-2026-47890) | Spring Framework | 7.0.10 |
| [CVE-2026-68525](https://www.cve.org/CVERecord?id=CVE-2026-68525) | Tomcat | 11.0.27 |
| [CVE-2026-65182](https://www.cve.org/CVERecord?id=CVE-2026-65182) | Tomcat | 11.0.27 |
| [CVE-2026-91776](https://www.cve.org/CVERecord?id=CVE-2026-91776) | Jackson databind | 2.21.7 / 3.1.7 |
| [CVE-2026-68497](https://www.cve.org/CVERecord?id=CVE-2026-68497) | Jackson databind | 2.21.7 / 3.1.7 |
| [CVE-2026-91777](https://www.cve.org/CVERecord?id=CVE-2026-91777) | Jackson databind | 2.21.7 / 3.1.7 |
| [CVE-2026-89425](https://www.cve.org/CVERecord?id=CVE-2026-89425) | Jackson core | 2.21.7 / 3.1.7 |
| [CVE-2026-89407](https://www.cve.org/CVERecord?id=CVE-2026-89407) | Jackson core | 2.21.7 / 3.1.7 |
| [CVE-2026-49844](https://www.cve.org/CVERecord?id=CVE-2026-49844) | Log4j API | 2.25.5 |
| [CVE-2026-55856](https://www.cve.org/CVERecord?id=CVE-2026-55856) | MariaDB Connector/J | 3.5.10 |
| [CVE-2026-55857](https://www.cve.org/CVERecord?id=CVE-2026-55857) | MariaDB Connector/J | 3.5.10 |
| [CVE-2026-55858](https://www.cve.org/CVERecord?id=CVE-2026-55858) | MariaDB Connector/J | 3.5.10 |
| [CVE-2026-83557](https://www.cve.org/CVERecord?id=CVE-2026-83557) | Jackson databind | 2.21.7 / 3.1.7 |
| [CVE-2026-19032](https://www.cve.org/CVERecord?id=CVE-2026-19032) | Jackson databind | 2.21.7 / 3.1.7 |
| [CVE-2026-61700](https://www.cve.org/CVERecord?id=CVE-2026-61700) | MariaDB Connector/J | 3.5.10 |

The CVE records were retrieved from the CVE Program API at
`https://cveawg.mitre.org/api/cve/<CVE-ID>`. Published artifact availability and
Boot's managed versions were checked against Maven Central. Upstream guidance:
[Boot 4 migration guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide),
[Boot JSON configuration](https://docs.spring.io/spring-boot/4.0/reference/features/json.html),
[Tomcat security notices](https://tomcat.apache.org/security-11.html), and
[Log4j security notices](https://logging.apache.org/security.html).

#### Compatibility changes

- Web MVC, OAuth2 client, Flyway and test dependencies use the Boot 4 modules.
- The application keeps its Jackson 2 `ObjectMapper` and explicitly selects
  Jackson 2 for HTTP and WebSocket messaging. Existing REST JSON, persisted
  authentication settings, notifications and scan records keep that mapper.
  Both Jackson generations present in the runtime use patched releases.
- Security 7's `PathPatternRequestMatcher` replaces the removed
  `AntPathRequestMatcher` for v1 API JSON authentication/authorization errors.
- Test imports, metrics test configuration and Testcontainers 2 database modules
  follow the new package names. Regression coverage includes login redirects
  and anonymous API JSON responses under an application context path.
- SMTP remains in the executable JAR. Its Maven dependency is no longer marked
  optional, because Boot 4 excludes optional dependencies when repackaging.
- The H2 console module remains available when explicitly enabled. Flyway
  auto-configuration is supplied by the new Flyway starter.

Existing Flyway SQL migrations, UI templates, translations, dashboard assets,
standalone CLI binaries, deployment volumes and example Compose settings are
unchanged. No production database or running deployment was accessed.

#### Verification

The checked build used OpenJDK 17.0.20, Maven 3.9.11 and the Java 17 source
target. The Dockerfile continues to build and run with Java 21.

- `mvn -B -ntp verify`: **BUILD SUCCESS**, 219 tests, zero failures, zero errors;
  214 passed and five AF_UNIX socket tests were skipped by the environment.
- Phase 0/1, database migration structure and Phase 4 source checks passed.
- All five configuration-observer JavaScript tests passed. Six-language catalog,
  route and JavaScript syntax checks passed.
- A CycloneDX runtime SBOM contains 156 Maven components. Querying their package
  URLs against the OSV API returned no matching advisories on the verification
  date. This is an OSV database check, not a Docker Scout result.
- The packaged JAR starts successfully with embedded Tomcat 11 and a temporary
  H2 database. See the accompanying HTTP smoke report for the checks performed.

The runtime SBOM and verification results are in `docs/security/`.

Browser execution was blocked by this environment's AF_UNIX restrictions.
Docker is unavailable here, so a complete container build/scan, the native
ClamdTop executable, live EICAR scanning and the Docker-based PostgreSQL/MySQL/
MariaDB integration profile were not run. Live LDAP/OIDC providers were not
contacted. The new dependency set needs those deployment checks on your host.

The additional Trivy scan attempt failed while accessing its local vulnerability
database and produced no usable security result. No zero-vulnerability claim is
based on that attempt. OSV results and vendor version checks do not replace
scanning the rebuilt container, including its OS and JRE packages.

#### Build and scan the corrected image

Extract the source into a separate source directory. Keep the running
installation's Compose file, `conf/`, `data/`, external database credentials,
LDAP truststore and secrets in place.

From the corrected source directory:

```bash
docker build --pull --no-cache -t clamav-web-client:2.0.0-security.1 .
docker scout cves local://clamav-web-client:2.0.0-security.1
```

The Dockerfile runs Maven verification with tests enabled. `--pull` refreshes
the build and JRE base images; `--no-cache` also refreshes the runtime package
installation. Scout's `local://` source selects the newly built local image.

To check specifically for the 18 reported CVEs without filtering out findings
that lack a fix:

```bash
docker scout cves --exit-code \
  --only-cve-id CVE-2026-65637,CVE-2026-65905,CVE-2026-47884,CVE-2026-47890,CVE-2026-68525,CVE-2026-65182,CVE-2026-91776,CVE-2026-68497,CVE-2026-91777,CVE-2026-89425,CVE-2026-89407,CVE-2026-49844,CVE-2026-55856,CVE-2026-55857,CVE-2026-55858,CVE-2026-83557,CVE-2026-19032,CVE-2026-61700 \
  local://clamav-web-client:2.0.0-security.1
```

Also review the full scan for other or newly disclosed issues. Scout returns
exit code 2 when the selected scan finds vulnerabilities; see the
[Docker Scout CLI reference](https://docs.docker.com/reference/cli/docker/scout/cves/).

After the image passes your checks, select it in your existing Web UI service:

```yaml
image: clamav-web-client:2.0.0-security.1
pull_policy: never
```

Then recreate that service, substituting its existing name if different:

```bash
docker compose up -d --no-deps --no-build --force-recreate clamav-web-client
docker compose logs -f clamav-web-client
```

Keep the existing database and configuration mounts. This security revision
does not require enabling Flyway baselining or resetting application data.
<!-- END: docs/SECURITY_DEPENDENCY_UPDATE.md -->

<a id="doc-docs-update-notes-2026-10-31"></a>
<!-- BEGIN: docs/UPDATE_NOTES_2026_10_31.md -->
### 31 October 2026 — Configuration Center, runtime, proxy and webhook update

For the current patch, see [v2.1.1 release notes](#doc-docs-releases-v2-1-1).

These earlier [v2.1.0 notes](#doc-docs-release-notes-v2-1-0) cover issues
[#10](https://github.com/Kosztyk/clamv-webui/issues/10),
[#11](https://github.com/Kosztyk/clamv-webui/issues/11) and
[#12](https://github.com/Kosztyk/clamv-webui/issues/12), retaining the previous
application features, migrations, CLI/MCP distribution and security updates.

Build directly from the repository root:

```bash
docker build --pull -t clamav-web-client:2.1.0-local .
```

No deployment helper, build argument or `--trusted-proxy` flag is required.
This source release does not itself publish a Docker Hub image or GitHub release.

#### Configuration Center edition

This full-source edition adds the application Configuration Center, protected database-independent setup/recovery, encrypted persisted credentials, authoritative Compose overrides and live/restart review. Existing identity UI precedence has changed: explicit deployment values now win. See [setup and compatibility](#doc-docs-configuration-center), [every central field](#doc-docs-configuration-reference) and [new validation](#doc-docs-configuration-center-validation). Application version is 2.1.0 and the Flyway schema remains V4; no new SQL migration or baseline is required for this feature.

#### Direct setup correction

Setup and Configuration Center support direct HTTP on the published application port with explicit GUI confirmation for unencrypted credential submission. Neither nginx nor a homelab address is required. The root Compose no longer preconfigures a REST URL or application environment overrides. Invalid recovery tokens return 401; a temporary retry limit returns 429 with Retry-After. Machine API Bearer authentication still requires HTTPS.

#### Changes

| Area | Result |
|---|---|
| Container identity (#10) | Numeric `USER 10001:10001`; writable image-owned `conf`/`data`; root-owned, read-only application JAR; native ClamdTop retained |
| Reverse-proxy TLS (#11), trust boundary (#13) | Forwarded headers default to `none`; TLS termination requires explicit `native` mode and an allowlist of proxy peers |
| Notification isolation (#12) | Two dedicated delivery workers and a queue of 100 pending events; network latency does not occupy scan workers |
| Delivery bounds (#12) | Defaults: 5s connect, 10s read, 5s DNS, 20s total active delivery deadline |
| Webhook address policy (#12) | Private destinations blocked by default; explicit internal opt-in; metadata/link-local protection, validated DNS addresses and disabled redirects |
| Transport dependencies | Apache HttpClient 5.6.5, HttpCore 5.4.4 and MariaDB JDBC 3.5.11; see the dependency validation report for its scope |

#### Deployment compatibility

- Keep your existing Compose settings, database, identity encryption key,
  endpoints, accounts and persistent data. These changes do not require a schema
  baseline or database reset. Existing v1-to-v2 migrations still require their
  own documented schema review and backup.
- Existing mounted `conf` and `data` files must be accessible to UID/GID 10001.
  Files whose private permissions the app sets also need UID 10001 ownership.
  Image ownership does not replace host/PVC ownership. See
  [the permission migration](#doc-docs-non-root-container).
- Issue #13 supersedes the earlier automatic proxy trust: direct access uses
  `none`. Proxy deployments must opt into `native` and supply the proxy allowlist.
  Replace older explicit `framework` overrides. The proxy must overwrite
  forwarded headers and be the exclusive path to the backend; see
  [migration instructions](#doc-docs-reverse-proxy-tls).
- To use an internal webhook receiver, explicitly set
  `CLAMAV_WEBHOOK_ALLOW_PRIVATE_ADDRESSES=true`. Metadata and other prohibited
  destinations remain blocked. The UI and private ClamD/SQL connections are
  outside this outbound webhook policy.
- Webhooks remain best effort: queue overflow drops new notifications with a
  warning, and shutdown may discard pending events. There is no durable outbox,
  automatic retry or guaranteed delivery order.

#### Verification

[Update and verify](#doc-docs-update-and-verify) contains the complete deployment and
testing procedure. [Field validation](#doc-docs-field-validation) records reported
Kubernetes Prometheus/LLDAP results and local Docker checks without treating
those reports as coverage of every deployment.

Earlier v2.0.0 validation reported 307 Maven tests (302 passed, 5 skipped), 14
executable-JAR checks and a runtime dependency advisory query. The 82 focused
webhook tests also passed on the operator's Docker test host. Historical reports
describe their original test run; the v2.1.0 checks are recorded in
[Configuration Center validation](#doc-docs-configuration-center-validation).
<!-- END: docs/UPDATE_NOTES_2026_10_31.md -->

<a id="doc-docs-webhook-and-clamdtop-fullscreen"></a>
<!-- BEGIN: docs/WEBHOOK_AND_CLAMDTOP_FULLSCREEN.md -->
### Restored Discord webhook configuration and ClamdTop page-wide mode

#### GUI webhook

Admin > Settings now exposes **Webhook notifications** with enabled/disabled selection and a write-only **Webhook URL** replacement input. The existing configuration keys are still `app.webhook.enabled` and `app.webhook.url`, persisted encrypted in Configuration Center (`conf/configuration-center.properties` plus `conf/configuration-center.key`). On upgrade, SettingsService migrates a legacy plaintext URL from `conf/clamav-web-client.properties` and removes the URL from that file after the encrypted write succeeds. Existing values are preserved when the URL field is left empty. Checking **Remove saved webhook URL** clears and disables it. An invalid URL or attempting to enable an empty URL is rejected without persisting other settings.

The URL is never embedded into templates or into this source archive. Keep the entire mounted `./conf` directory private and backed up. Runtime files are ignored by Git; only `conf/clamav-web-client.properties.example` is tracked. Discord webhook URLs are credential-bearing. Rotate any webhook URL previously pasted into a shared channel.

This notification applies to **direct GUI scan jobs**. External REST API scans are processed by the separate REST server. Configure or select a webhook at that server and choose it from API Scan's webhook dropdown. Saving the GUI webhook does not automatically register it on the external REST server.

#### ClamdTop terminal grid fitting (corrected)

The previous full-screen/sidebar-overlay change was not the requested fix and has been
reverted. The standard Phase 0 navigation/sidebar remains on ClamdTop as elsewhere.

The actual problem was the black, unused strip **inside** the terminal on the right.
The native terminal initially estimated cols and rows using fixed pixels-per-cell
constants before opening xterm. It now opens the real xterm renderer first,
measures the real browser font cell width and height, subtracts container padding
and scrollbar space, resizes the xterm grid, then starts ncurses with those exact
cols and rows via the existing WebSocket query.

The resize observer repeats this calculation after layout changes and reconnects
only when rows/cols actually change, since the native PTY wrapper fixes its size
at process startup. An explicit Disconnect remains disconnected until Connect.

No REST scan, report, webhook, authentication, or scanning logic was changed.

#### Acceptance checks

1. After backup of existing `./data` and `./conf`, rebuild locally with `docker compose build --no-cache clamav-web-client`.
2. Admin > Settings: confirm **Webhook notifications** appears and saved state is shown, without the token displayed. Enter a newly rotated URL, enable it, save, then revisit Settings to confirm enabled and saved.
3. Perform a direct GUI scan (clean and EICAR test); check Discord notifications. The external REST API webhook setup is a separate feature.
4. Open ClamdTop: confirm the native ncurses colored area fills the terminal panel horizontally, without a wide unused black strip on the right. Standard sidebar navigation should remain visible. Verify the interactive keyboard and Connect/Disconnect controls.
5. On a reverse proxy, ensure WebSocket upgrade requests to `/ws/clamdtop` are forwarded.

Maven, Docker and live Discord delivery were not runnable in the artifact authoring environment; these checks are required on the user's test server.
<!-- END: docs/WEBHOOK_AND_CLAMDTOP_FULLSCREEN.md -->

[Back to contents](#contents)

<a id="topic-validation-records-and-change-lists"></a>

## Validation records and change lists

These summaries link to the full records at the last commit before consolidation. A check reported as pending in a record refers to that snapshot.

<a id="doc-audit10-upgrade-notes"></a>
<!-- BEGIN: AUDIT10_UPGRADE_NOTES.md -->
### Audit 10 upgrade notes

Flyway V9 keyed processed files by endpoint and path (SHA-256 on MySQL/MariaDB). Legacy rows with unknown owners were ignored and pruned hourly, allowing a one-time rescan. The quarantine journal supports recovery when moves and database commits occur separately. V11 added identity evidence and intent. Restart warns about older reservations lacking identity and avoids moving by pathname alone. The upgrade notes call for backing up the database, `data/` and `conf/`, testing a copy on the target engine and restoring matching backups for rollback. The scan, Spring phase and Compose stop limits were 40, 45 and 60 seconds respectively.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/AUDIT10_UPGRADE_NOTES.md)
<!-- END: AUDIT10_UPGRADE_NOTES.md -->

<a id="doc-audit10-validation"></a>
<!-- BEGIN: AUDIT10_VALIDATION.md -->
### Audit 10 validation

The ten findings covered mixed quarantine warnings, endpoint ownership, watcher fairness, interrupted moves, positive upload verdicts, CI checks and shutdown coordination. Filtered results became partial beyond 1,024 paths or 16 signatures per path. All 312 Java files parsed, both previously failing checks passed and three standalone filesystem cases passed. The wider sweep timed out after 25 passes. Maven/JUnit, migrations on all four engines, Docker restart, live ClamAV, browser/API and release tests remained pending. The package was a candidate.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/AUDIT10_VALIDATION.md)
<!-- END: AUDIT10_VALIDATION.md -->

<a id="doc-audit-changed-files"></a>
<!-- BEGIN: AUDIT_CHANGED_FILES.md -->
### Audit changed files

The quality script could replace an existing baseline profile. Changes to CI or release controls selected the full matrix, and release Spotless compared against `HEAD^`. The patch corrected the POM repository link and added audit regressions to CI and release checks. Application behavior and schema stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/AUDIT_CHANGED_FILES.md)
<!-- END: AUDIT_CHANGED_FILES.md -->

<a id="doc-audit-fix8-changed-files"></a>
<!-- BEGIN: AUDIT_FIX8_CHANGED_FILES.md -->
### Audit fix 8 changed files

Deployment and configuration guides stopped pointing to a missing generated report. The regression script began checking Markdown links and scan handling. The `ScanJobType` argument already restricted source quarantine to PATH/WATCH jobs. Java, deployment settings and schema stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/AUDIT_FIX8_CHANGED_FILES.md)
<!-- END: AUDIT_FIX8_CHANGED_FILES.md -->

<a id="doc-audit-fix8-validation"></a>
<!-- BEGIN: AUDIT_FIX8_VALIDATION.md -->
### Audit fix 8 validation

The audit regressions, nine other offline scripts and Python syntax checks passed. Java matched the prior baseline byte for byte, and `ScanExecutionService` had no unchecked suppression. Earlier cumulative changes still needed Maven/JUnit, CI and live Docker/ClamD validation.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/AUDIT_FIX8_VALIDATION.md)
<!-- END: AUDIT_FIX8_VALIDATION.md -->

<a id="doc-audit-validation-results"></a>
<!-- BEGIN: AUDIT_VALIDATION_RESULTS.md -->
### Audit validation results

The audit checked 1,345 text files, parsed 300 Java files and verified formatting for 14 Go files. Five JavaScript tests, all 42 applicable issue checks and four audit invariants passed. The static gate printed completion before an external timeout. Maven plugins, Go 1.25 builds, Docker/database migration, browser and registry/signing checks remained unverified. The scan queue was still unbounded at this point.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/AUDIT_VALIDATION_RESULTS.md)
<!-- END: AUDIT_VALIDATION_RESULTS.md -->

<a id="doc-beta2-changed-files"></a>
<!-- BEGIN: BETA2_CHANGED_FILES.md -->
### Beta 2 changed files

The beta retained earlier security fixes, isolated audit writes, bounded fields and validated users, endpoints and settings. It added indexed, paginated history, bounded directory scanning, early upload rejection and a private multipart spool. ClamD snapshots shared a refresh per endpoint with a two-second default cache, accurate observation times and hidden-tab polling pauses. Upload source, syntax, standalone filter and hash checks passed. Full Maven, Docker, live multipart rejection and Tomcat benchmarks remained pending.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/BETA2_CHANGED_FILES.md)
<!-- END: BETA2_CHANGED_FILES.md -->

<a id="doc-changed-files"></a>
<!-- BEGIN: CHANGED_FILES.md -->
### Changed files

Successive source packages tightened proxy and recovery trust, provider credential binding, watcher retries, upload retention and quarantine error reporting. They bounded ClamD network waits, restricted token history by canonical roots, revoked sessions, bounded limiter state and stopped disclosing scan target existence. Upgrades retained existing database, volumes and keys, with a private upload and scanner UID migration for older native deployments. Earlier tests applied to their respective editions. The final change added no schema, setting or dependency. No GitHub publication was recorded.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/CHANGED_FILES.md)
<!-- END: CHANGED_FILES.md -->

<a id="doc-ci-quality-gate-fix-changed-files"></a>
<!-- BEGIN: CI_QUALITY_GATE_FIX_CHANGED_FILES.md -->
### CI quality gate fix changed files

The classifier began treating the coverage policy and both coverage tests as Java changes, selecting quality, CodeQL and upgrade checks. Regression tests required the gate to fail if selected Java quality checks were skipped. The workflow, Java sources and then-current 5% threshold stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/CI_QUALITY_GATE_FIX_CHANGED_FILES.md)
<!-- END: CI_QUALITY_GATE_FIX_CHANGED_FILES.md -->

<a id="doc-ci-quality-gate-fix-validation"></a>
<!-- BEGIN: CI_QUALITY_GATE_FIX_VALIDATION.md -->
### CI quality gate fix validation

Each of the three coverage controls, alone or together, selected the expected jobs. Nine offline scripts and checks on the 1,388-entry archive passed. Ten publisher cases passed before a timeout during the rejected branch push case. Maven, live CI and publication remained unverified.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/CI_QUALITY_GATE_FIX_VALIDATION.md)
<!-- END: CI_QUALITY_GATE_FIX_VALIDATION.md -->

<a id="doc-issue36-changed-files"></a>
<!-- BEGIN: ISSUE36_CHANGED_FILES.md -->
### Issue #36 changed files

The beta 2 archive already set H2 `DB_CLOSE_DELAY=0`, omitted `DB_CLOSE_ON_EXIT=FALSE`, mapped the exact legacy URL in memory and rejected unsafe values. New HikariCP tests covered file-backed persistence after reopening and switching a live database from `-1` to `0` without manual shutdown. Three alternate Compose files adopted the main file’s 60-second shutdown window. The revised image smoke test targeted the default URL and classified SIGKILL or an out-of-memory kill as failure.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE36_CHANGED_FILES.md)
<!-- END: ISSUE36_CHANGED_FILES.md -->

<a id="doc-issue36-validation-results"></a>
<!-- BEGIN: ISSUE36_VALIDATION_RESULTS.md -->
### Issue #36 validation results

All 10 source checks, Python and shell syntax checks and YAML parsing of five root Compose files passed. The four Web UI configurations allowed 60 seconds for shutdown. The fifth ran only the scanner. Maven dependencies and Docker were unavailable, leaving real pool behavior, both post-shutdown lock checks and a clean database restart without recovery or corruption unverified.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE36_VALIDATION_RESULTS.md)
<!-- END: ISSUE36_VALIDATION_RESULTS.md -->

<a id="doc-issue37-changed-files"></a>
<!-- BEGIN: ISSUE37_CHANGED_FILES.md -->
### Issue #37 changed files

The build pinned the image digest and kept Java 21. A separate Debian stage extracted native `clamdtop` without installing the scanner or FreshClam in the runtime image. The H2 console, its security exemptions and the unused mail starter were removed. Frame denial was restored. Anonymous liveness access was limited to GET with a loopback probe. The JVM defaulted to a 70% maximum heap and exit on OOM. All four database drivers and Prometheus token protection stayed in place. Dependabot and image health and size checks were added.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE37_CHANGED_FILES.md)
<!-- END: ISSUE37_CHANGED_FILES.md -->

<a id="doc-issue37-validation-results"></a>
<!-- BEGIN: ISSUE37_VALIDATION_RESULTS.md -->
### Issue #37 validation results

On 13 November 2026, 15 container checks and 10 H2 checks passed along with scanner isolation, source privacy, XML, YAML, shell, Python and ZIP integrity checks. Maven and Docker were unavailable. Compilation, liveness access controls, container health, native `clamdtop` and image size savings remained unverified. Measuring the size difference required two real builds.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE37_VALIDATION_RESULTS.md)
<!-- END: ISSUE37_VALIDATION_RESULTS.md -->

<a id="doc-issue38-changed-files"></a>
<!-- BEGIN: ISSUE38_CHANGED_FILES.md -->
### Issue #38 changed files

The native launch path replaced a duplicate handler and enforced atomic limits of two concurrent sessions per authenticated user and eight overall. Child processes inherited only `PATH`, `COLUMNS`, `LINES` and `TERM`. Repeated cleanup after disconnect, shutdown or launch failure was safe. Visible tabs sent heartbeats every 30 seconds with a default idle timeout of 180 seconds. New tests covered launch failures, idle cleanup and 24 concurrent admission attempts.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE38_CHANGED_FILES.md)
<!-- END: ISSUE38_CHANGED_FILES.md -->

<a id="doc-issue38-config-center-changed-files"></a>
<!-- BEGIN: ISSUE38_CONFIG_CENTER_CHANGED_FILES.md -->
### Issue #38 config center changed files

Configuration Center added **Monitoring → Native ClamdTop sessions** independently of Prometheus. The idle timeout accepted whole seconds from 1 to 86,400 with a default of 180. Changes took effect after **Review changes → Apply** and a restart. Persistence required a mounted `/app/conf`. `CLAMAV_CLAMDTOP_IDLE_TIMEOUT_SECONDS` locked the field while preserving its saved value. Removing the override and recreating the container restored that value. Quotas and heartbeat timing stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE38_CONFIG_CENTER_CHANGED_FILES.md)
<!-- END: ISSUE38_CONFIG_CENTER_CHANGED_FILES.md -->

<a id="doc-issue38-config-center-validation"></a>
<!-- BEGIN: ISSUE38_CONFIG_CENTER_VALIDATION.md -->
### Issue #38 config center validation

All 17 Configuration Center, 22 subprocess, 15 container and 10 H2 source checks passed. The 122-field catalog parsed and JavaScript syntax checks passed. Maven, Docker and live browser and WebSocket tests remained outstanding. Manual acceptance included saving 300 seconds, applying a read-only 600-second override, restoring the saved 300 seconds and testing input boundaries, hidden-tab cleanup and visible-tab heartbeats.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE38_CONFIG_CENTER_VALIDATION.md)
<!-- END: ISSUE38_CONFIG_CENTER_VALIDATION.md -->

<a id="doc-issue38-validation-results"></a>
<!-- BEGIN: ISSUE38_VALIDATION_RESULTS.md -->
### Issue #38 validation results

All 22 native session, 15 container and 10 H2 checks passed, as did scanner isolation, source privacy and JavaScript syntax checks. An isolated Java 21 harness used API stubs. Real `/usr/bin/env` confirmed the four allowed keys, a 24-thread race admitted six sessions for three users and `/bin/cat` verified idle cleanup and slot reuse. Full Maven and Spring tests, Docker, live ClamD terminal sessions, proxy authentication and real browser heartbeats remained unverified.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE38_VALIDATION_RESULTS.md)
<!-- END: ISSUE38_VALIDATION_RESULTS.md -->

<a id="doc-issue39-changed-files"></a>
<!-- BEGIN: ISSUE39_CHANGED_FILES.md -->
### Issue #39 changed files

Both API versions adopted a shared metrics view that hid sensitive data from viewers. ClamdTop added a dedicated viewer page, restricted raw terminal access and kept detailed errors in server logs. Notifications switched to structured payloads with mandatory HMAC-SHA256 signing. Configuration Center gained the webhook settings and tests covered the role and delivery changes. Database schemas and drivers stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE39_CHANGED_FILES.md)
<!-- END: ISSUE39_CHANGED_FILES.md -->

<a id="doc-issue39-validation-results"></a>
<!-- BEGIN: ISSUE39_VALIDATION_RESULTS.md -->
### Issue #39 validation results

All 35 security checks and earlier source checks passed, along with privacy, syntax and configuration parsing checks. Java 21 compiled the production signer and metrics view. A smoke test verified HMAC independently, rejected short keys and retained numeric queue counts while hiding filenames, hostnames and raw statistics. Maven and Docker were unavailable. Live delivery, role enforcement, persistence and integration tests remained pending. Enabled webhooks required a signing secret after upgrade.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE39_VALIDATION_RESULTS.md)
<!-- END: ISSUE39_VALIDATION_RESULTS.md -->

<a id="doc-issue40-changed-files"></a>
<!-- BEGIN: ISSUE40_CHANGED_FILES.md -->
### Issue #40 changed files

Both REST clients, Configuration Center review and connection probes adopted a shared policy rejecting credentials over remote HTTP unless explicitly allowed. `CLAMAV_REST_ALLOW_INSECURE` required a restart and triggered a warning. The secondary client capped declared and chunked responses at 10 MiB. Upstream error bodies were hidden from browsers. The publisher’s archive root and manifest were repaired. ClamD TCP transport and the REST path allowlist stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE40_CHANGED_FILES.md)
<!-- END: ISSUE40_CHANGED_FILES.md -->

<a id="doc-issue40-validation-results"></a>
<!-- BEGIN: ISSUE40_VALIDATION_RESULTS.md -->
### Issue #40 validation results

All 31 REST checks, earlier source checks, package audit, parsing and publisher syntax checks passed. Java 21 compiled four production classes with stubs. Eight HTTP tests covered remote credentials, spoofed loopback, permitted transports, redacted upstream errors, redirects, oversized chunked responses and authentication scope. Maven and Docker were unavailable. Spring tests, container startup, external HTTPS and browser access controls remained pending. Remote HTTP with a key required explicit opt-in.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE40_VALIDATION_RESULTS.md)
<!-- END: ISSUE40_VALIDATION_RESULTS.md -->

<a id="doc-issue41-changed-files"></a>
<!-- BEGIN: ISSUE41_CHANGED_FILES.md -->
### Issue #41 changed files

Both REST CSV exporters adopted `CsvCellEncoder` to preserve original text. It prefixed potentially dangerous values, including formulas after whitespace and values starting with `|` or `%`, then applied normal CSV quoting. Regression tests covered negative numbers, repeated prefixes, lossless field handling, authenticated CSV downloads and unchanged JSON output. The archive gained an offline check, a targeted Maven workflow and refreshed source checksums.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE41_CHANGED_FILES.md)
<!-- END: ISSUE41_CHANGED_FILES.md -->

<a id="doc-issue41-validation-results"></a>
<!-- BEGIN: ISSUE41_VALIDATION_RESULTS.md -->
### Issue #41 validation results

All 143 source assertions passed, including 13 CSV checks. Java 21 executed the production encoder against 14 risky and 10 ordinary inputs plus an exact quote-escaping assertion. Maven and Docker were unavailable. Spring HTTP, report export and spreadsheet acceptance checks remained pending. The expected CSV kept all original characters after a protective apostrophe. JSON preserved unmodified values. The offline build made no publication or issue changes.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE41_VALIDATION_RESULTS.md)
<!-- END: ISSUE41_VALIDATION_RESULTS.md -->

<a id="doc-issue42-changed-files"></a>
<!-- BEGIN: ISSUE42_CHANGED_FILES.md -->
### Issue #42 changed files

The source archive omitted runtime `conf/clamav-web-client.properties` and distributed only a credential-free example. Ignore rules, source audits and publisher checks guarded against reintroducing runtime files. The publisher was configured to remove the old tracked file from the index in an isolated clone. `SettingsService` gained migration and scrubbing of the legacy plaintext webhook URL and rejected writes without encrypted storage. Tests covered migration, precedence and storage failure.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE42_CHANGED_FILES.md)
<!-- END: ISSUE42_CHANGED_FILES.md -->

<a id="doc-issue42-validation-results"></a>
<!-- BEGIN: ISSUE42_VALIDATION_RESULTS.md -->
### Issue #42 validation results

All 15 configuration and Git checks passed along with prior regressions, the secrets audit, shell and workflow parsing, manifest and ZIP checks. Simulated runtime file generation kept Git clean. Removing the tracked properties file from the index preserved its local contents. Maven was unavailable. Encrypted migration, a clean checkout after real startup, container recreation and webhook delivery remained unverified. No remote publication or issue closure took place.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE42_VALIDATION_RESULTS.md)
<!-- END: ISSUE42_VALIDATION_RESULTS.md -->

<a id="doc-issue43-changed-files"></a>
<!-- BEGIN: ISSUE43_CHANGED_FILES.md -->
### Issue #43 changed files

Legacy and v1 APIs shared endpoint resolution and enabled-state checks. The legacy controller validated scans and ClamdTop selections, sanitized audit outcomes and returned structured errors. New MVC tests covered JSON 404 and 400 responses and checked that invalid submissions created no jobs. The migration guide marked legacy routes deprecated with a planned 31 December 2027 sunset, no earlier than a major release. No database or Configuration Center changes were required.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE43_CHANGED_FILES.md)
<!-- END: ISSUE43_CHANGED_FILES.md -->

<a id="doc-issue43-validation-results"></a>
<!-- BEGIN: ISSUE43_VALIDATION_RESULTS.md -->
### Issue #43 validation results

All 31 source checks, earlier regressions, package audits, YAML parsing and archive checks passed. Java 21 with stubs passed seven endpoint tests and five error-handling tests covering HTTP 400, 404, 503 and 500 and sanitized responses. Unknown endpoints returned 404, missing defaults 503 and disabled scan targets 400 before queuing. Maven and Docker were unavailable, leaving Spring MVC integration, image build and live ClamD tests pending.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE43_VALIDATION_RESULTS.md)
<!-- END: ISSUE43_VALIDATION_RESULTS.md -->

<a id="doc-issue44-changed-files"></a>
<!-- BEGIN: ISSUE44_CHANGED_FILES.md -->
### Issue #44 changed files

Flyway V8 added `ldap_directory_identity` on all four supported databases. Startup pinned the legacy LDAP issuer without rewriting existing users or scan and audit records. The first upgrade startup required the original LDAP URL and base DN. An optional custom ID could be set only at initialization through Advanced LDAP settings or `CLAMAV_IDENTITY_LDAP_DIRECTORY_ID`. Later attempts to change it were rejected. Startup handled concurrent inserts and tests covered strict StartTLS hostname checks.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE44_CHANGED_FILES.md)
<!-- END: ISSUE44_CHANGED_FILES.md -->

<a id="doc-issue44-validation-results"></a>
<!-- BEGIN: ISSUE44_VALIDATION_RESULTS.md -->
### Issue #44 validation results

All 20 LDAP checks, prior regressions, package and archive checks passed. Java 21 with a JDBC stub preserved legacy IDs across URL and base changes, rejected rotation and handled 100 concurrent starts. A real local StartTLS exchange rejected a trusted certificate with the wrong hostname. Maven, Docker, live SQL migrations and real LDAP login remained unverified. Preserving principal IDs during failover depended on an unchanged full user DN.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE44_VALIDATION_RESULTS.md)
<!-- END: ISSUE44_VALIDATION_RESULTS.md -->

<a id="doc-issue45-changed-files"></a>
<!-- BEGIN: ISSUE45_CHANGED_FILES.md -->
### Issue #45 changed files

The supply chain update revised Dependabot, GitHub Actions, the main and Configuration Center Compose files and the example environment. It replaced bundled jQuery 3.6.0 with 3.7.1, updated the header template, documented vendored JavaScript and regenerated source checksums. New scripts checked supply chain settings and exercised the security checks against altered inputs.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE45_CHANGED_FILES.md)
<!-- END: ISSUE45_CHANGED_FILES.md -->

<a id="doc-issue45-validation-results"></a>
<!-- BEGIN: ISSUE45_VALIDATION_RESULTS.md -->
### Issue #45 validation results

The 87,533-byte full jQuery 3.7.1 bundle matched the published SHA-256. Prior checks, supply chain rules, five tampering and baseline scenarios, YAML, JavaScript and archive checks passed. Maven, Docker, live Trivy and CodeQL runs, Dependabot activity and browser regressions remained pending. The legacy xterm version and provenance were unverified. Mutable build inputs limited reproducibility. Trivy was configured to block even unfixed critical vulnerabilities.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE45_VALIDATION_RESULTS.md)
<!-- END: ISSUE45_VALIDATION_RESULTS.md -->

<a id="doc-issue46-changed-files"></a>
<!-- BEGIN: ISSUE46_CHANGED_FILES.md -->
### Issue #46 changed files

Scan services dropped unused methods and overloads. Browser submissions used the four-argument API, and a single short metadata transaction preserved atomic upload commits. The cleanup improved thread identification, warning logs, executor cleanup and terminal shutdown handling. LDAP and OIDC code received readability edits. New rollback tests, updated mocks, a source check and a Maven workflow covered the revised service paths.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE46_CHANGED_FILES.md)
<!-- END: ISSUE46_CHANGED_FILES.md -->

<a id="doc-issue46-validation-results"></a>
<!-- BEGIN: ISSUE46_VALIDATION_RESULTS.md -->
### Issue #46 validation results

All 25 service checks, 11 earlier scripts, five security scenarios and XML, YAML and shell checks passed. Java 21 parsed 298 files without syntax errors. Dependency and type checking remained pending. Maven and Docker were unavailable, leaving Spring, real H2 rollback, image builds and HTTP submissions unverified. The new H2 test forced a second-row failure after copying both files to check rollback, file cleanup and prevention of early queuing.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE46_VALIDATION_RESULTS.md)
<!-- END: ISSUE46_VALIDATION_RESULTS.md -->

<a id="doc-issue48-changed-files"></a>
<!-- BEGIN: ISSUE48_CHANGED_FILES.md -->
### Issue #48 changed files

A single CI workflow replaced eight issue-specific workflows. It selected jobs from changed files, set time limits, saved artifacts and reported a required `gate` that distinguished expected skips from failures, cancellations and unexpected skips. The three-vendor Testcontainers matrix was configured to fail if Docker was missing. Playwright gained traces, static checks became independent of live browser navigation and older script names remained usable. The beta publisher stayed tag-only.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE48_CHANGED_FILES.md)
<!-- END: ISSUE48_CHANGED_FILES.md -->

<a id="doc-issue48-validation-results"></a>
<!-- BEGIN: ISSUE48_VALIDATION_RESULTS.md -->
### Issue #48 validation results

Local checks passed for the nine-job workflow, Git diffs including renames and deletions, failure and skip handling, supply chain rules, 12 earlier scripts, inventories, both static release checks and a Chromium locale fixture. GitHub `CI / gate` results for documentation and migration PRs remained unverified. Maven, the database matrix, container tests, Trivy, Go 1.25 builds and trace uploads were pending. The proposed branch rule required only `gate` for CI and preserved separate reviews.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE48_VALIDATION_RESULTS.md)
<!-- END: ISSUE48_VALIDATION_RESULTS.md -->

<a id="doc-issue49-changed-files"></a>
<!-- BEGIN: ISSUE49_CHANGED_FILES.md -->
### Issue #49 changed files

The release workflow replaced the beta publisher. It checked the version tag against a passing main-branch CI run and limited manual dispatch to dry runs. Release checks covered Maven, Docker, mandatory Chromium identity tests, Trivy and three database vendors. The workflow defined six CLI builds, asset checksums and a draft for protected publication. Static CI gained release policy tests. Application Java, database migrations and Configuration Center stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE49_CHANGED_FILES.md)
<!-- END: ISSUE49_CHANGED_FILES.md -->

<a id="doc-issue49-validation-results"></a>
<!-- BEGIN: ISSUE49_VALIDATION_RESULTS.md -->
### Issue #49 validation results

Eight release tests and eight policy scenarios passed alongside earlier source, CI, static release and archive checks. Tests rejected mismatched or moved tags, non-main commits, stale green CI results, altered assets and weakened publication controls. JAR and Go fixtures were synthetic. Maven, Testcontainers, Docker, EICAR, health probes, live Trivy, real CLI builds and GitHub approval flows remained pending. No push, tag, release or protection change occurred.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE49_VALIDATION_RESULTS.md)
<!-- END: ISSUE49_VALIDATION_RESULTS.md -->

<a id="doc-issue50-changed-files"></a>
<!-- BEGIN: ISSUE50_CHANGED_FILES.md -->
### Issue #50 changed files

The root POM became the source for application, OpenAPI, UI and CLI versions. Selective filtering preserved Spring placeholders and unfiltered configuration. The CLI builder rejected conflicting overrides, and Compose kept a neutral local tag with an optional override. Source, built artifact and release-tag checks were added to CI and release workflows.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE50_CHANGED_FILES.md)
<!-- END: ISSUE50_CHANGED_FILES.md -->

<a id="doc-issue50-validation-results"></a>
<!-- BEGIN: ISSUE50_VALIDATION_RESULTS.md -->
### Issue #50 validation results

Version checks accepted the canonical beta tag, rejected the mismatched stable tag and caught stale source and build fixtures. Static release, CI, supply-chain, earlier issue checks, shell and YAML checks passed. The standalone Go builder rejected a conflicting version. Maven/JAR filtering, runtime metadata, Docker/Trivy and full Go 1.25 tests were unavailable locally. Live CI and publication remained pending.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE50_VALIDATION_RESULTS.md)
<!-- END: ISSUE50_VALIDATION_RESULTS.md -->

<a id="doc-issue51-changed-files"></a>
<!-- BEGIN: ISSUE51_CHANGED_FILES.md -->
### Issue #51 changed files

The release workflow added multi-platform GHCR builds, per-platform scans, provenance, SPDX and CycloneDX evidence, keyless signing and verification, and non-root and EICAR tests against the published digest. Four image evidence assets joined the checksums. Compose gained optional digest selection while retaining local builds. Java, migrations and Configuration Center settings stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE51_CHANGED_FILES.md)
<!-- END: ISSUE51_CHANGED_FILES.md -->

<a id="doc-issue51-validation-results"></a>
<!-- BEGIN: ISSUE51_VALIDATION_RESULTS.md -->
### Issue #51 validation results

Offline checks passed for the workflow, 11 adverse policy changes, six image test methods, earlier release controls, static gate and packaging. Tests used simulated metadata and covered tampering with the 12-asset checksums. Maven, Buildx, Trivy, GHCR push and pull, signing, attestation verification, digest-based smoke tests and GitHub release acceptance still needed live execution.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE51_VALIDATION_RESULTS.md)
<!-- END: ISSUE51_VALIDATION_RESULTS.md -->

<a id="doc-issue52-changed-files"></a>
<!-- BEGIN: ISSUE52_CHANGED_FILES.md -->
### Issue #52 changed files

One CI gate coordinated weekly scans, Gitleaks history and tree checks with a generated fixture, OSV, Trivy, workflow and Dockerfile linting, and CodeQL for Java, JavaScript and Go. Release checks repeated scans for fixable HIGH and CRITICAL findings. Go updates joined Dependabot, and exemptions required review and expiration. No runtime or schema changes were made.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE52_CHANGED_FILES.md)
<!-- END: ISSUE52_CHANGED_FILES.md -->

<a id="doc-issue52-validation-results"></a>
<!-- BEGIN: ISSUE52_VALIDATION_RESULTS.md -->
### Issue #52 validation results

Workflow parsing, scope selection, source policy, previous checks, package audit and syntax checks passed. Negative cases rejected skipped or failed scanners, weaker severity policies, missing languages, mutable actions and expired or unexplained exemptions. Real scanner runs, fixture detection, linters, Maven/database and Docker tests, registry verification, live CI and Dependabot remained pending.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE52_VALIDATION_RESULTS.md)
<!-- END: ISSUE52_VALIDATION_RESULTS.md -->

<a id="doc-issue53-changed-files"></a>
<!-- BEGIN: ISSUE53_CHANGED_FILES.md -->
### Issue #53 changed files

Maven gained Enforcer and JaCoCo checks plus a quality profile with Spotless, SpotBugs/FindSecBugs, PMD and dependency convergence. CI added JDK 21 and 25 tests and checked new findings against the base commit. Missing or malformed reports blocked the gate. Release jobs retained reports and exempted focused migration tests from the coverage threshold.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE53_CHANGED_FILES.md)
<!-- END: ISSUE53_CHANGED_FILES.md -->

<a id="doc-issue53-validation-results"></a>
<!-- BEGIN: ISSUE53_VALIDATION_RESULTS.md -->
### Issue #53 validation results

Initial offline policy tests passed, including rejection of disabled controls, missing reports and additional findings. The combined static gate timed out, and Maven plugins and JDK 25 were unavailable locally. A later update recorded an 82% coverage floor and successful Maven builds and static comparison in PR #81, CI run `45055371545`.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE53_VALIDATION_RESULTS.md)
<!-- END: ISSUE53_VALIDATION_RESULTS.md -->

<a id="doc-issue54-changed-files"></a>
<!-- BEGIN: ISSUE54_CHANGED_FILES.md -->
### Issue #54 changed files

CLI checks split into test, build and integration jobs. Release tooling compared two independent six-platform builds, checked the embedded POM version, signed the CLI checksum manifest and verified the exact tag, signer and issuer before drafting and again after approval. Runtime Java, database and Compose defaults stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE54_CHANGED_FILES.md)
<!-- END: ISSUE54_CHANGED_FILES.md -->

<a id="doc-issue54-validation-results"></a>
<!-- BEGIN: ISSUE54_VALIDATION_RESULTS.md -->
### Issue #54 validation results

CLI policies, six-platform checksum fixtures, tamper detection, earlier policy checks, version checks, formatting and syntax passed. Go 1.23.2 was below the required 1.25, and Maven and Docker were unavailable. Real staticcheck, govulncheck, repeated builds, executable version checks, Spring integration and Cosign verification remained pending.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE54_VALIDATION_RESULTS.md)
<!-- END: ISSUE54_VALIDATION_RESULTS.md -->

<a id="doc-issue55-changed-files"></a>
<!-- BEGIN: ISSUE55_CHANGED_FILES.md -->
### Issue #55 changed files

OpenAPI gained explicit success and error schemas. A MockMvc suite covered mappings and response fields. CI and release checks added Spectral and oasdiff, with live CLI integration selected for controller and specification changes. An offline snapshot supported review alongside Git history. Routes, authentication and persistence stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE55_CHANGED_FILES.md)
<!-- END: ISSUE55_CHANGED_FILES.md -->

<a id="doc-issue55-validation-results"></a>
<!-- BEGIN: ISSUE55_VALIDATION_RESULTS.md -->
### Issue #55 validation results

Source checks matched 16 API paths and 17 operations across Java, Go and OpenAPI. All 299 Java sources parsed, and GitHub confirmed the `V2.0.0` specification existed. Negative tests used a stub comparator. Individual policy checks passed, but the combined static run timed out. Real Spectral, oasdiff, Maven/MockMvc, Spotless, CLI integration and GitHub CI were pending.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE55_VALIDATION_RESULTS.md)
<!-- END: ISSUE55_VALIDATION_RESULTS.md -->

<a id="doc-issue56-changed-files"></a>
<!-- BEGIN: ISSUE56_CHANGED_FILES.md -->
### Issue #56 changed files

The patch added release, rollback, incident and disclosure guidance, review checklists, code ownership and release categories. TEST-NET examples replaced operator addresses. Source and ZIP audits allowed narrow synthetic private-address fixtures, and the publisher checked packages before authentication. Application behavior stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE56_CHANGED_FILES.md)
<!-- END: ISSUE56_CHANGED_FILES.md -->

<a id="doc-issue56-validation-results"></a>
<!-- BEGIN: ISSUE56_VALIDATION_RESULTS.md -->
### Issue #56 validation results

All 12 governance checks and eight privacy tests passed. The baseline had 26 private-address matches across 17 files. The final archive passed inspection, and the publisher rejected an unsafe fixture before authentication. The review covered the snapshot only. History and prior artifacts, live builds and release checks, private reporting settings and enforced independent code-owner review remained separate concerns.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE56_VALIDATION_RESULTS.md)
<!-- END: ISSUE56_VALIDATION_RESULTS.md -->

<a id="doc-issue57-changed-files"></a>
<!-- BEGIN: ISSUE57_CHANGED_FILES.md -->
### Issue #57 changed files

PR and release workflows added H2 and PostgreSQL upgrade checks before image promotion and draft creation. A pinned release baseline, historical H2 schema, synthetic seed data, Java JDBC probe and Docker runner checked migration history, authentication, encrypted settings and persisted records across image upgrades.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE57_CHANGED_FILES.md)
<!-- END: ISSUE57_CHANGED_FILES.md -->

<a id="doc-issue57-validation-results"></a>
<!-- BEGIN: ISSUE57_VALIDATION_RESULTS.md -->
### Issue #57 validation results

The `v2.1beta1` H2 fixtures matched tagged V1/V3/V4 blobs, with Java V2 present and the candidate extending through V8. The JDBC probe compiled. Tamper, CI, policy and package checks passed individually. The combined static gate timed out. Real Maven, database, Docker, HTTPS authentication, CI and release checks remained pending. The migration test used a local candidate build, so it could not verify the exact published digest. Backup guidance covered both the database and `conf/`, including `auth-settings.key`.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/ISSUE57_VALIDATION_RESULTS.md)
<!-- END: ISSUE57_VALIDATION_RESULTS.md -->

<a id="doc-native-fallback-changed-files"></a>
<!-- BEGIN: NATIVE_FALLBACK_CHANGED_FILES.md -->
### Native fallback changed files

Native upload scanning returned a result for one shared finalization step. Only a native command `IOException` could trigger optional INSTREAM fallback. Persistence, quarantine, notification and unexpected runtime errors could no longer initiate another scan. Seven regression cases were added. Shutdown behavior, toggles and schema stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/NATIVE_FALLBACK_CHANGED_FILES.md)
<!-- END: NATIVE_FALLBACK_CHANGED_FILES.md -->

<a id="doc-native-fallback-validation"></a>
<!-- BEGIN: NATIVE_FALLBACK_VALIDATION.md -->
### Native fallback validation

All 303 Java files parsed. Safe scanning, H2, audit and CI source checks passed, as did ZIP and checksum verification. The wider sweep timed out. The new JUnit cases remained unexecuted, along with live ClamD detection, MULTISCAN fallback and Docker shutdown and recovery.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/NATIVE_FALLBACK_VALIDATION.md)
<!-- END: NATIVE_FALLBACK_VALIDATION.md -->

<a id="doc-post-audit-fixes-changed-files"></a>
<!-- BEGIN: POST_AUDIT_FIXES_CHANGED_FILES.md -->
### Post audit fixes changed files

The patch added queue-capacity tests, coverage comparisons, a Java formatting helper and a resolver for the previous published release. It updated scan dispatch, metrics, configuration, CI, packaging and upgrade fixtures. The inventory recorded no removals.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/POST_AUDIT_FIXES_CHANGED_FILES.md)
<!-- END: POST_AUDIT_FIXES_CHANGED_FILES.md -->

<a id="doc-post-audit-fixes-validation-results"></a>
<!-- BEGIN: POST_AUDIT_FIXES_VALIDATION_RESULTS.md -->
### Post audit fixes validation results

Tests of dispatch limits, coverage regressions and published ancestors passed, along with individual policy, privacy and shell checks. The Java syntax evidence came from the earlier audit. Maven/JaCoCo, formatting, static analysis, worker load, H2/PostgreSQL upgrades and the release API remained unverified. The provisional 5% threshold and historical formatting debt remained at this stage.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/POST_AUDIT_FIXES_VALIDATION_RESULTS.md)
<!-- END: POST_AUDIT_FIXES_VALIDATION_RESULTS.md -->

<a id="doc-publisher-test-fix-changed-files"></a>
<!-- BEGIN: PUBLISHER_TEST_FIX_CHANGED_FILES.md -->
### Publisher test fix changed files

Publisher test archives adopted the correct beta root, required sample configuration, `.gitignore` and real privacy audit script. Tests updated the expected PR body and explicitly rejected the legacy archive root before authentication. The publisher and application stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/PUBLISHER_TEST_FIX_CHANGED_FILES.md)
<!-- END: PUBLISHER_TEST_FIX_CHANGED_FILES.md -->

<a id="doc-publisher-test-fix-validation"></a>
<!-- BEGIN: PUBLISHER_TEST_FIX_VALIDATION.md -->
### Publisher test fix validation

Stale ZIP roots caused 10 of 13 original cases to fail. All 14 corrected tests passed using local Git remotes and a simulated GitHub CLI. The real publisher validated 1,386 files offline, and CRC and manifest checks passed. No live GitHub operation, Maven/JUnit suite or ClamAV run took place.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/PUBLISHER_TEST_FIX_VALIDATION.md)
<!-- END: PUBLISHER_TEST_FIX_VALIDATION.md -->

<a id="doc-quarantine-identity-fix-changed-files"></a>
<!-- BEGIN: QUARANTINE_IDENTITY_FIX_CHANGED_FILES.md -->
### Quarantine identity fix changed files

The patch updated quarantine coordination, the ledger, scan execution and finalization to retain mixed warnings and check content identity. It added `QuarantineFileIdentity`, Flyway V11 migrations for all four database engines, evidence regressions and migration tests. The inventory recorded 17 modified and eight new files before audit reports.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/QUARANTINE_IDENTITY_FIX_CHANGED_FILES.md)
<!-- END: QUARANTINE_IDENTITY_FIX_CHANGED_FILES.md -->

<a id="doc-quarantine-identity-fix-validation"></a>
<!-- BEGIN: QUARANTINE_IDENTITY_FIX_VALIDATION.md -->
### Quarantine identity fix validation

The journal recorded every attempted detection, including rejected paths. Recovery checked stored SHA-256 and size before moves, verified destinations and preserved warnings when identity was missing. A standalone harness passed 25 assertions, all 38 offline checks passed, 320 Java sources parsed and packaging checks passed. Maven, fresh and upgraded V11 databases, live interruption tests and hashing performance remained pending. Evidence captured after detection could miss a change between scanning and hashing.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/QUARANTINE_IDENTITY_FIX_VALIDATION.md)
<!-- END: QUARANTINE_IDENTITY_FIX_VALIDATION.md -->

<a id="doc-quarantine-tx-changed-files"></a>
<!-- BEGIN: QUARANTINE_TX_CHANGED_FILES.md -->
### Quarantine tx changed files

PATH/WATCH moves required authorization by both current roots and the original scan target and type. Rejection retained `VIRUS_FOUND`, signatures and a `SOURCE_FAILURE` warning. Finalization moved to a separate transactional Spring service, with audit and metrics emitted after commit. Upload quarantine, transport, watcher, queue, API and schema stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/QUARANTINE_TX_CHANGED_FILES.md)
<!-- END: QUARANTINE_TX_CHANGED_FILES.md -->

<a id="doc-quarantine-tx-validation"></a>
<!-- BEGIN: QUARANTINE_TX_VALIDATION.md -->
### Quarantine tx validation

All 307 Java files parsed. The quarantine and finalization services compiled against stubs, nine filesystem cases passed and 11 offline scripts passed. Maven/JUnit, actual Spring transactions, live ClamD and database and Docker recovery checks remained pending. Path checks could still race a privileged directory replacement, so host and volume permissions remained important.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/QUARANTINE_TX_VALIDATION.md)
<!-- END: QUARANTINE_TX_VALIDATION.md -->

<a id="doc-scan-shutdown-fix-changed-files"></a>
<!-- BEGIN: SCAN_SHUTDOWN_FIX_CHANGED_FILES.md -->
### Scan shutdown fix changed files

The worker adopted `SmartLifecycle`, synchronized dispatch with shutdown and stopped queued-job reconciliation during shutdown. Unstarted jobs stayed queued. Active jobs had 20 seconds to finish and five more after interruption. Interrupted jobs could restart from the beginning without a false terminal error. Recovery assumed one Web UI instance per database, with Spring and container stop limits longer than the worker budget.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/SCAN_SHUTDOWN_FIX_CHANGED_FILES.md)
<!-- END: SCAN_SHUTDOWN_FIX_CHANGED_FILES.md -->

<a id="doc-scan-shutdown-fix-validation-results"></a>
<!-- BEGIN: SCAN_SHUTDOWN_FIX_VALIDATION_RESULTS.md -->
### Scan shutdown fix validation results

All 302 Java files parsed. Lifecycle, cancellation, H2 and maintenance checks passed, but the sweep timed out before all 50 scripts finished. Concurrency tests, Spring shutdown, coverage, live SIGTERM and H2/PostgreSQL recovery remained unverified. Remote I/O could outlast the forced wait, so JVM exit alone could not establish worker completion.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/SCAN_SHUTDOWN_FIX_VALIDATION_RESULTS.md)
<!-- END: SCAN_SHUTDOWN_FIX_VALIDATION_RESULTS.md -->

<a id="doc-source-changes"></a>
<!-- BEGIN: SOURCE_CHANGES.md -->
### Source changes

New installations defaulted to INSTREAM with fallback enabled and retained saved and environment overrides. The fresh Compose template avoided public port 3310 and a full data mount. Existing deployments were to keep their Compose configuration. Optional native mode needed runtime verification. The source package omitted private configuration, data, compiled output and CLI binaries.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/SOURCE_CHANGES.md)
<!-- END: SOURCE_CHANGES.md -->

<a id="doc-validation"></a>
<!-- BEGIN: VALIDATION.md -->
### Validation

The November 2026 path-privacy build passed 842 of 847 Java tests with five skips and no failures. All 78 packaged HTTP checks passed using H2 and a simulated daemon. Denied paths gave uniform errors and created no jobs. Earlier builds separately tested proxy trust, Basic lockout, provider binding, 2,500 durable watcher jobs, upload isolation, ClamD timeouts, token scopes, session revocation and limiter churn. Some earlier runs used real ClamAV 1.4.6. Those results did not establish browser, Docker, external identity or SQL coverage for the final build. A separate September `2.3.9-kosz.2` build with Tomcat 10.1.60 passed 12 JUnit and 15 end-to-end checks using jsdom and a simulated engine.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/VALIDATION.md)
<!-- END: VALIDATION.md -->

<a id="doc-watcher-incremental-changed-files"></a>
<!-- BEGIN: WATCHER_INCREMENTAL_CHANGED_FILES.md -->
### Watcher incremental changed files

The watcher adopted lazy directory cursors, bounded incremental traversal and indexed exact-path batches in place of unbounded prefix queries. Tests targeted multi-tick completion, fairness, rescans, restart, failed lookups and 2,500 persisted jobs. Migrations, Compose, workers and ClamAV transport stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/WATCHER_INCREMENTAL_CHANGED_FILES.md)
<!-- END: WATCHER_INCREMENTAL_CHANGED_FILES.md -->

<a id="doc-watcher-incremental-validation"></a>
<!-- BEGIN: WATCHER_INCREMENTAL_VALIDATION.md -->
### Watcher incremental validation

Each one-second tick examined up to 256 entries across roots with a cooperative 750 ms budget and 128 paths per query. Blocking I/O could exceed the budget. A standalone service harness traversed 901 files and confirmed both limits and progress on a second root. All 304 Java sources parsed and 11 offline scripts passed. Maven/JUnit, database and live ClamAV tests remained pending. Failed lookups were retried on a later traversal. Restart began at the root and skipped unchanged committed fingerprints.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/WATCHER_INCREMENTAL_VALIDATION.md)
<!-- END: WATCHER_INCREMENTAL_VALIDATION.md -->

<a id="doc-docs-administration-ui-validation"></a>
<!-- BEGIN: docs/ADMINISTRATION_UI_VALIDATION.md -->
### Administration UI validation

Administration gained consistent navigation, live Prometheus and observer controls, scoped client guidance and admin-only lab downloads. Per-instance settings used `conf/integrations.properties` on a persistent volume. UI tokens were stored as SHA-256 hashes. Saves left ClamD and its files untouched. Maven passed 211 cases and skipped five Unix socket tests. One later case brought the combined total to 212 passes. Go race tests, vet, five refresh tests, locale checks and Spring/CLI/MCP integration passed with H2 and a synthetic daemon. Socket restrictions blocked Chromium. Docker builds, real detection and external deployments remained unverified.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/ADMINISTRATION_UI_VALIDATION.md)
<!-- END: docs/ADMINISTRATION_UI_VALIDATION.md -->

<a id="doc-docs-build-fix-issue35-meter-registry-test-compile"></a>
<!-- BEGIN: docs/BUILD_FIX_ISSUE35_METER_REGISTRY_TEST_COMPILE.md -->
### Build fix Issue #35 meter registry test compile

Four registry declarations in `Issue35MetricCardinalityTest` switched to explicit cleanup in `finally` because the selected Micrometer registries lacked `AutoCloseable`. The edit retained all assertions, including the 10,000-signature test, and left production code and dependencies unchanged. The declarations were checked. Maven and Docker were unavailable for full verification.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/BUILD_FIX_ISSUE35_METER_REGISTRY_TEST_COMPILE.md)
<!-- END: docs/BUILD_FIX_ISSUE35_METER_REGISTRY_TEST_COMPILE.md -->

<a id="doc-docs-build-fix-legacy-api-job-summary"></a>
<!-- BEGIN: docs/BUILD_FIX_LEGACY_API_JOB_SUMMARY.md -->
### Build fix legacy API job summary

Restoring `ApiV1Dtos.Job.fromSummary(ScanJobSummary)` fixed the legacy `/api/jobs` method reference and preserved bounded previews with details at `/api/jobs/{id}`. API v1 kept its three-argument mapper for page diagnostics. Regression coverage checked both signatures and exclusion of internal paths. Java 17 compilation against stubs, a method-reference smoke test and offline source checks ran. Full Maven and live Spring tests remained outstanding.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/BUILD_FIX_LEGACY_API_JOB_SUMMARY.md)
<!-- END: docs/BUILD_FIX_LEGACY_API_JOB_SUMMARY.md -->

<a id="doc-docs-build-fix-maven-969-test-run"></a>
<!-- BEGIN: docs/BUILD_FIX_MAVEN_969_TEST_RUN.md -->
### Maven regression fixes for the 969-test run

The supplied Docker log recorded 969 tests, six assertion failures, five errors and no skips. Repairs aligned fixtures with Flyway V7, sanitized REST errors, projection queries, directory permissions, upload limits, secure cookie defaults and capped history. The catalog checked symlinks before directory existence. Unsupported multipart transfers fell back to a private streaming copy with SHA-256 only if no destination existed. Production security defaults stayed intact. Static checks, isolated Java 17 tests, localization, SQLite V5–V7 smoke tests and archive checks passed. Maven, H2, Testcontainers and live ClamAV/Tomcat checks were unavailable, so the 11 repairs awaited full verification.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/BUILD_FIX_MAVEN_969_TEST_RUN.md)
<!-- END: docs/BUILD_FIX_MAVEN_969_TEST_RUN.md -->

<a id="doc-docs-cli-validation"></a>
<!-- BEGIN: docs/CLI_VALIDATION.md -->
### CLI validation

At the original CLI baseline, Maven packaged the JAR with 202 passes and five Unix socket skips. Go race tests passed 16 top-level cases and vet passed. Six Go 1.26.8 binaries were built and inspected. Linux AMD64 ran against Spring, H2, verified TLS and synthetic ClamD. Basic/CSRF and scoped Bearer login, uploads, exit code `3` for infection, job and audit queries, path scanning and logout passed. Other platforms were not executed, binaries lacked Apple/Windows signing, and GitHub CI and real detection remained unverified. Missing Playwright stopped the combined gate after inventory, JavaScript and locale checks.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/CLI_VALIDATION.md)
<!-- END: docs/CLI_VALIDATION.md -->

<a id="doc-docs-configuration-center-validation"></a>
<!-- BEGIN: docs/CONFIGURATION_CENTER_VALIDATION.md -->
### Configuration center validation

Java 17 Maven verification passed 604 of 609 cases. Five Unix socket cases were skipped. The audit covered all 107 fields across seven categories, with 215 persistence and override checks, 236 browser checks, 36 packaged-app checks and 23 checks for consolidation, encrypted legacy LDAP upgrades and live job completion. It corrected worker, endpoint, watcher, storage and REST validation issues. All 20 LDAP and 10 OIDC options had central mappings. The probe adopted the configured connection budget after a three-second timeout misclassified slow PostgreSQL authentication. Tests used real H2, MySQL and MariaDB, with a PostgreSQL protocol fixture. Existing HTTP, TLS and CLI/MCP evidence included prior runs with synthetic ClamD. Archive integrity checks and 12 publisher tests passed using local remotes and simulated GitHub CLI. Docker, live GitHub publication, production services and non-Linux AMD64 execution were outside scope.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/CONFIGURATION_CENTER_VALIDATION.md)
<!-- END: docs/CONFIGURATION_CENTER_VALIDATION.md -->

<a id="doc-docs-cumulative-audit-compatibility-fixes"></a>
<!-- BEGIN: docs/CUMULATIVE_AUDIT_COMPATIBILITY_FIXES.md -->
### Cumulative audit compatibility fixes

API v1 restored sanitized signatures, quarantine status and error codes with at most two extra queries for the authorized page of up to 500 jobs. Only infected or failed items needed diagnostic text. Limits remained 1 MiB and 1,000 validated signatures. Concurrent changes could briefly require a detail refresh. Successful observation time advanced independently of policy changes. The first regular poll after five minutes checked for external changes to the managed endpoint and wrote only to correct drift. Conflicting controllers remained unsupported. V1–V7 stayed intact. Verification was limited to isolated and static checks without Maven, Docker, databases or ClamAV.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/CUMULATIVE_AUDIT_COMPATIBILITY_FIXES.md)
<!-- END: docs/CUMULATIVE_AUDIT_COMPATIBILITY_FIXES.md -->

<a id="doc-docs-cumulative-audit-remediation-13-35"></a>
<!-- BEGIN: docs/CUMULATIVE_AUDIT_REMEDIATION_13-35.md -->
### Cumulative audit remediation 13-35

Unchanged daemon policies stopped interrupting directory scans and unchanged endpoint candidates skipped write transactions. Real policy changes still invalidated scans. REST monitor uploads gained early global size checks and JSON `413` responses, with post-parse limits retained. Default file and request limits became `2047MB` and `2048MB`, with at least 64 KiB of headroom required for new settings. Existing overrides needed review. API v1 used paged scalar summaries, with authorized page diagnostics restored separately. V7 added job and audit retention indexes for timestamp/ID paging in batches of 500 while preserving records with existing files. Backups were advised because index creation could lock writes. Only isolated Java and static, source and browser checks ran. Full Maven, vendor migrations, real ClamAV and PostgreSQL query plans remained unverified. No GitHub release was made.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/CUMULATIVE_AUDIT_REMEDIATION_13-35.md)
<!-- END: docs/CUMULATIVE_AUDIT_REMEDIATION_13-35.md -->

<a id="doc-docs-daemon-configuration-validation"></a>
<!-- BEGIN: docs/DAEMON_CONFIGURATION_VALIDATION.md -->
### Daemon configuration validation

Java 17 packaged the JAR with 192 of 197 Maven cases passing, including 43 focused checks of file observation, endpoint synchronization, path policies, scan admission, protocol handling and admin UI. Five real Unix socket cases were skipped due to host restrictions. Four simulated DOM checks, syntax, six-language and source checks passed. Missing Playwright halted the browser gate. Scripted protocol tests left live ClamD, FreshClam, ClamdTop, socket permissions and reloads for deployment testing. Docker, external databases and deployed monitoring were also untested.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/DAEMON_CONFIGURATION_VALIDATION.md)
<!-- END: docs/DAEMON_CONFIGURATION_VALIDATION.md -->

<a id="doc-docs-docker-build-validation"></a>
<!-- BEGIN: docs/DOCKER_BUILD_VALIDATION.md -->
### Docker build validation

The six reported Docker build errors involved OIDC static mocking and missing dashboards. The build copied dashboards before Maven verification and loaded test-scoped Mockito as an inline JVM agent. All seven focused cases passed. Java 17 on the full tree and Java 21 with only Docker’s build inputs each passed 206 cases and skipped five restricted Unix socket cases. The packaged JAR excluded test agents and Mockito. No Docker engine was available to verify the complete image, runtime packages or container startup.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/DOCKER_BUILD_VALIDATION.md)
<!-- END: docs/DOCKER_BUILD_VALIDATION.md -->

<a id="doc-docs-full-build-fix-notes"></a>
<!-- BEGIN: docs/FULL_BUILD_FIX_NOTES.md -->
### Full build fix notes

The Phase 0 snapshot based on 2.3.6 added an HTML request header to the anonymous dashboard smoke test, preserved HTTP Basic and included local-build Compose settings. Security rules reserved REST monitor summaries for viewers and above, with other monitor routes restricted to operators and admins. The supplied source lacked the newer controller, tests and JavaScript. `CLAMAV_REST_*` could not enable that monitor, so this archive was unsuitable as a replacement for a working 2.3.9-kosz.2 installation. Only static inspection ran.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/FULL_BUILD_FIX_NOTES.md)
<!-- END: docs/FULL_BUILD_FIX_NOTES.md -->

<a id="doc-docs-issue-25-audit-fix"></a>
<!-- BEGIN: docs/ISSUE_25_AUDIT_FIX.md -->
### Issue #25 audit fix

Long audit fields could produce an HTTP 500 after work had already succeeded. `AuditService` bounded every string to its schema limit, preserved nulls and surrogate pairs and included truncated scan user agents. A separate `REQUIRES_NEW` writer flushed events independently. Write failures became bounded warnings, so audit completeness depended on monitoring logs. MockMvc coverage left live proxy and connector header limits untested. Maven and H2, PostgreSQL, MySQL and MariaDB acceptance were recommended. Schema and retention stayed unchanged.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/ISSUE_25_AUDIT_FIX.md)
<!-- END: docs/ISSUE_25_AUDIT_FIX.md -->

<a id="doc-docs-issue-26-input-validation"></a>
<!-- BEGIN: docs/ISSUE_26_INPUT_VALIDATION.md -->
### Issue #26 input validation

The local candidate normalized new local names to lowercase `[a-z0-9._-]{3,64}`, rejected case-insensitive duplicates and invalid roles, and required passwords of at least 12 Java characters and at most 72 UTF-8 bytes. Additional engines required valid TCP hosts and ports, while the default retained Unix sockets. Limits became 1–64 concurrent scans, 1–2,147,483,648 upload bytes and 5–3,600 seconds between watch polls. Custom storage paths had to be absolute, normalized, existing, writable and non-overlapping, with no final symlink. Relative defaults remained supported. Isolated Java checks used doubles. Full Maven, HTTP and database integration remained untested.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/ISSUE_26_INPUT_VALIDATION.md)
<!-- END: docs/ISSUE_26_INPUT_VALIDATION.md -->

<a id="doc-docs-issue-27-changed-files"></a>
<!-- BEGIN: docs/ISSUE_27_CHANGED_FILES.md -->
### Issue #27 changed files

The beta changed session and `clamav_lang` cookie defaults to Secure with HttpOnly and validated SameSite settings, added an explicit development HTTP override and set `Referrer-Policy` to `no-referrer`. It added servlet and locale cookie tests and corrected forwarded-header guidance. Prior audit, input validation, session revocation, scanning, Docker and migration behavior stayed unchanged. Static checks, catalogs, JSON parsing, source privacy and archive integrity checks ran. Maven, Spring, JAR-dependent checks and live NGINX cookie handling remained unverified.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/ISSUE_27_CHANGED_FILES.md)
<!-- END: docs/ISSUE_27_CHANGED_FILES.md -->

<a id="doc-docs-ldap-configuration-validation"></a>
<!-- BEGIN: docs/LDAP_CONFIGURATION_VALIDATION.md -->
### LDAP configuration validation

Java 17 packaged the JAR and all 112 Maven cases passed. The 25 new cases covered nine property aliases, filter escaping and nested groups, legacy JSON, secret rotation and the admin UI. Existing settings without a filter retained their lookup, with no migration changes. Structural, six-language and syntax checks passed. Surefire loaded Byte Buddy at startup for tests. Spring routes, local login and H2 were real, while directory calls used mocks. Live directory role mapping and recovery, Docker, external databases and browser fixtures remained untested.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/LDAP_CONFIGURATION_VALIDATION.md)
<!-- END: docs/LDAP_CONFIGURATION_VALIDATION.md -->

<a id="doc-docs-mcp-validation"></a>
<!-- BEGIN: docs/MCP_VALIDATION.md -->
### MCP validation

Maven packaged the JAR with 206 passes and five Unix socket skips. Go passed 25 top-level tests and 18 subtests under race detection, vet and module verification. All six binaries built. The Linux client exercised five tools and three resources via Spring, H2, verified TLS and synthetic ClamD with Basic/CSRF and scoped Bearer credentials. Local HTTP authentication, origin and host restrictions, request limits and file confinement passed. Each bridge shared one upstream identity and used a separate static HTTP token. Other platforms, desktop clients, GitHub CI, browser acceptance, live detection, external databases and production OAuth or proxy deployments remained untested.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/MCP_VALIDATION.md)
<!-- END: docs/MCP_VALIDATION.md -->

<a id="doc-docs-metrics-validation"></a>
<!-- BEGIN: docs/METRICS_VALIDATION.md -->
### Metrics validation

All 153 Maven cases passed, including 24 new cases for metric names and labels, counters, histograms, daemon telemetry, outage clearing, time zones, dashboards and access control. Scrapes required a valid token even in an admin session. All 23 dashboard and nine alert expressions parsed. Structural, catalog and syntax checks passed. Daemon telemetry came from fixtures. Live scraping and rule evaluation, Grafana rendering, Docker and external databases remained unverified. Missing Playwright blocked the combined browser gate.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/METRICS_VALIDATION.md)
<!-- END: docs/METRICS_VALIDATION.md -->

<a id="doc-docs-oidc-configuration-validation"></a>
<!-- BEGIN: docs/OIDC_CONFIGURATION_VALIDATION.md -->
### OIDC configuration validation

All 129 Maven cases passed, including 17 new cases for four Spring environment variables, precedence, lazy discovery, scope validation and persistence, role mapping and UI behavior. Local login worked with an unreachable issuer. Redirects included the expected callback, state, scopes and client ID. Existing JSON held scopes without migrations. Structure, locale and syntax checks passed. Discovery used a mock. Live token exchange, ID-token validation, logout, Docker and external databases remained untested. Missing Playwright stopped the combined gate.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/OIDC_CONFIGURATION_VALIDATION.md)
<!-- END: docs/OIDC_CONFIGURATION_VALIDATION.md -->

<a id="doc-docs-phase0-build-fix-2"></a>
<!-- BEGIN: docs/PHASE0_BUILD_FIX_2.md -->
### Phase 0 build fix 2

The supplied build logged two failures in 30 tests. Viewers could access `/api-reports` and the dashboard lacked the `rest-api.js` hook. The baseline restricted reports and subpaths to operators and admins and added a viewer-denial regression. The 2.3.6-derived source lacked the newer REST, report and native ClamdTop modules. A reconciliation tool applied both fixes to a copy of the newer tree and required the real script. Old image startup logs did not verify this build. Docker and Maven integration were unavailable.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/PHASE0_BUILD_FIX_2.md)
<!-- END: docs/PHASE0_BUILD_FIX_2.md -->

<a id="doc-docs-phase1-build-fix-01"></a>
<!-- BEGIN: docs/PHASE1_BUILD_FIX_01.md -->
### Phase 1 build fix 01

The Docker log reported seven errors in 53 tests. Six traced to separate H2 contexts competing over the same bootstrap password file. Two integration classes received explicit test credentials while production bootstrap safeguards stayed unchanged. The seventh involved a null request URI. Audit classification treated missing URIs as browser traffic and retained distinct API and token handling. Regression assertions covered transport and endpoint metadata. Source and archive checks ran, with Maven and Docker verification outstanding.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/PHASE1_BUILD_FIX_01.md)
<!-- END: docs/PHASE1_BUILD_FIX_01.md -->

<a id="doc-docs-phase2-buildfix02"></a>
<!-- BEGIN: docs/PHASE2_BUILDFIX02.md -->
### Phase 2 build fix 02

Two errors in 59 tests led to an H2 fixture using Spring `ScriptUtils` to parse SQL comments safely and removal of a redundant component scan that bypassed JPA test filters. Regression coverage excluded the web controller and scan service from the JPA slice. V1 and V2 migrations, schema and application behavior stayed unchanged. Maven, Docker and vendor integration needed host verification. The report advised backing up H2 and configuration, reserving baselining for validated legacy schemas and rotating the older running container’s default credentials.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/PHASE2_BUILDFIX02.md)
<!-- END: docs/PHASE2_BUILDFIX02.md -->

<a id="doc-docs-phase3-build-fix-01"></a>
<!-- BEGIN: docs/PHASE3_BUILD_FIX_01.md -->
### Phase 3 build fix 01

One of 70 tests failed when emergency local login succeeded during an OIDC outage but logout returned HTTP 204. The final logout handler moved after OAuth2 setup. Local and LDAP users redirected to `/login?logout`, with provider logout reserved for OIDC principals in provider mode. Regression tests covered missing CSRF, successful redirects, session invalidation and local-only logout. No tests ran in the packaging environment.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/PHASE3_BUILD_FIX_01.md)
<!-- END: docs/PHASE3_BUILD_FIX_01.md -->

<a id="doc-docs-phase4-six-language-build-fix-02"></a>
<!-- BEGIN: docs/PHASE4_SIX_LANGUAGE_BUILD_FIX_02.md -->
### Phase 4 six language build fix 02

Both `ScanMetricsTest` cases explicitly closed registries in `finally` to fix compilation. Maven copied only the unfiltered example properties file, avoiding binary truststore decoding and accidental copying of runtime secrets. Docker excluded `conf/` from the build context and retained its runtime mount. Static checks, an isolated Java 21 compilation, XML parsing, ZIP integrity and unchanged-file comparison passed. Full Maven, Docker, LDAP login and scan acceptance remained outstanding. Existing deployment settings and databases were to be preserved.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/PHASE4_SIX_LANGUAGE_BUILD_FIX_02.md)
<!-- END: docs/PHASE4_SIX_LANGUAGE_BUILD_FIX_02.md -->

<a id="doc-docs-phase4-validation-report"></a>
<!-- BEGIN: docs/PHASE4_VALIDATION_REPORT.md -->
### Phase 4 validation report

Structural checks passed for the build descriptor, dashboards, monitoring YAML, read-only configuration and token-protected metrics. Isolated Java 21 checks with stubs caught a metrics import error and exercised parsing, redaction and disabled discovery. A 1440 px Chromium fixture confirmed sidebar alignment, report ordering and the language selector. Archive checks passed. Real Maven/JUnit, Spring rendering, Docker, ClamdTop, LDAP/OIDC, PostgreSQL and deployed monitoring remained unverified. Suggested live checks included scrape authorization, single-count scan completion and telemetry during daemon outages.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/PHASE4_VALIDATION_REPORT.md)
<!-- END: docs/PHASE4_VALIDATION_REPORT.md -->

<a id="doc-docs-release-audit-v2-0-0"></a>
<!-- BEGIN: docs/RELEASE_AUDIT_V2_0_0.md -->
### Release audit v2.0.0

The operator’s log confirmed 95 Maven passes, no skips, an executable JAR and H2 migrations through V4 on identical Java source. Packaging and CI changes pointed example Compose at `clamav-server`, ran the EICAR script through Bash, added static and locale checks and offered an optional Docker build gate. Runtime acceptance remained pending for Docker, HTTPS, identity, scanning, PostgreSQL persistence and monitoring. The report advised retaining deployment-specific files. A later privacy note recorded removal of tracked runtime properties and encrypted webhook migration before plaintext cleanup.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/RELEASE_AUDIT_V2_0_0.md)
<!-- END: docs/RELEASE_AUDIT_V2_0_0.md -->

<a id="doc-docs-rest-build-fix"></a>
<!-- BEGIN: docs/REST_BUILD_FIX.md -->
### REST build fix

Four failures traced to an obsolete combined-page integration test and a disconnected mock. Its replacement covered separate `/api-scan` and `/api-reports` pages, authentication, CSRF, statistics and webhook retry through a mocked external bridge. Filter, date and pagination validation ran before external requests, with `format` reserved for local export. Layout, scan methods, schema and Compose settings stayed unchanged. The archive was inspected and integrity checked. A fresh extraction was advised to avoid stale tests. Maven, Docker and live REST, EICAR and ClamdTop checks remained outstanding.

[Original record](https://github.com/Kosztyk/clamv-webui/blob/24d3f070193e84689f40f2d21ded020e66b712f6/docs/REST_BUILD_FIX.md)
<!-- END: docs/REST_BUILD_FIX.md -->

[Back to contents](#contents)
