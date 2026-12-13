# Build and deploy ClamAV Web UI v2.1.1

The [v2.1.1 release](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.1) full-source ZIP includes the Java application, templates, static assets, database migrations, monitoring dashboards, [CLI/MCP source](cli/README.md) and documentation. The JAR and platform binaries are separate build artifacts. Building from an extracted ZIP still requires access to the build dependencies and container images.

Use a new directory for the source. Keep a live deployment's Compose file, settings and data separate. For a first installation on Linux amd64, follow [the quick start](README.md#quick-start-with-the-bundled-scanner). For an existing installation, see [Update and verify](docs/UPDATE_AND_VERIFY.md) for the upgrade procedure and local HTTPS tests.

## Configuration methods

Use [the minimum named-volume Compose](docker-compose.minimal.yaml) for GUI-managed application settings, or [the Compose environment example](docker-compose.environment.yaml) for deployment-managed core connections. Both are explained with first-run recovery-token and login steps in [README](README.md#configure-the-app-with-configuration-center). Existing deployments should retain their original mounts and SQL connection. To publish source, use [the included GitHub script and guide](docs/PUBLISHING.md).

## Normal Docker build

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
  [webhook policy](docs/WEBHOOK_RESILIENCE.md).

No deployment script is required. HTTPS, token validity, scope enforcement and
revocation checks remain active. Remove or replace old explicit `framework`
overrides in Compose, command-line settings and saved Configuration Center
settings; higher-priority deployment configuration still overrides defaults.
Use `none` for direct access, or follow the proxy opt-in below.

## Update an existing deployment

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

Check that the existing bind mounts are writable by UID/GID 10001. If permissions need adjusting, follow [non-root deployment and permission migration](docs/NON_ROOT_CONTAINER.md) for your storage type. The Docker image cannot change a bind mount's host permissions.

From the existing Compose deployment directory, recreate only the UI service:

```bash
docker compose config --quiet
docker compose up -d --no-deps --no-build --force-recreate clamav-web-client
docker compose logs -f clamav-web-client
```

Substitute your actual service name. The newly built image must exist on that
Docker host. Upgrading from 2.1.0 requires no additional Flyway migration, baseline or account reset. For a v1 database follow the [database migration guide](docs/PHASE2_DATABASE_PORTABILITY.md). After restarting, check login, existing jobs and a new scan. For OIDC, verify the issuer matches discovery metadata exactly and that the provider supplies a subject.

## First installation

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

## ClamD network and filesystem isolation

The default scanner has no published host port and no mount of the Web UI's application data. The Web UI connects to `clamav-server:3310` over the Compose network and sends uploads with INSTREAM. Keep unauthenticated ClamD traffic on a trusted network. Updating only the Web UI leaves a separately managed scanner unchanged.

For native upload filenames, use [the native path overlay](docker-compose.native-path.yml). Set `CLAMAV_BASE_IMAGE` to a verified digest, prepare `data/uploads` for UID/GID 10001, and follow [production scanning](docs/PRODUCTION_SCANNING.md) to verify shared access before enabling native mode. Only the upload directory needs to be shared read-only at `/app/data/uploads`. Sharing the whole data directory would expose the H2 database and bootstrap credentials. Remove old broad mounts and host port mappings from the original Compose file before recreating the scanner.

For server-path scans and watched directories, see [the shared paths example](examples/compose/shared-paths.override.yaml) and [ClamD isolation](docs/CLAMD_ISOLATION.md). The optional [external REST scanner](INTEGRATION.md) uses a separate HTTP service. Its `CLAMAV_REST_URL` is empty by default.

## Reverse proxy deployment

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
See [safe proxy deployment and migration](docs/REVERSE_PROXY_TLS.md).

## Optional existing-deployment helper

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

## Verification

Check the [release workflow](RELEASE.md) and the [GitHub Actions runs](https://github.com/Kosztyk/clamv-webui/actions) for the exact release commit. After deploying, verify the displayed version, database access, scanner status and a test scan. Check any external identities and integrations you use.

[Configuration Center validation](docs/CONFIGURATION_CENTER_VALIDATION.md), [post-audit validation](POST_AUDIT_FIXES_VALIDATION_RESULTS.md) and [quarantine transaction tests](QUARANTINE_TX_VALIDATION.md) record earlier test runs. Each report covers only the build and environment it identifies.

## Daemon timeouts and scheduler capacity

The bundled scheduler uses four threads so a slow daemon metrics poll does not serialize configuration polling, watcher checks, job gauges and queue reconciliation. TCP and Unix health snapshots have a shared five-second budget; DNS/connect work is capped at three seconds within it. INSTREAM and MULTISCAN use a separate 24-hour total scan budget, with bounded stalled writes and replies capped at 4 MiB. The Web UI requires complete NUL-terminated scan replies over TCP and Unix sockets. If scans fail, check ClamD's stream limits and whether the connection closed before a complete verdict arrived.

These are startup deployment settings. Defaults work without adding environment entries; optional overrides are:

```yaml
environment:
  CLAMAV_CLIENT_CONNECT_TIMEOUT: "3s"
  CLAMAV_CLIENT_COMMAND_TIMEOUT: "5s"
  CLAMAV_CLIENT_SCAN_TIMEOUT: "24h"
  SPRING_TASK_SCHEDULING_POOL_SIZE: "4"
```

Recreate the application after changing them. Connect/command durations must be 1 ms–1 minute, the scan duration 1 ms–7 days, and the pool size 4–64; invalid values fail startup. Health failures return promptly instead of consuming the scan budget. These settings are separate from the optional REST scanner's HTTP timeouts and from `clamd.conf` limits. See [timeout behavior and tests](docs/CLAMD_TIMEOUTS.md).

## Upload retention and private native scan inputs

Clean uploaded copies are deleted by default after completion; infected copies are quarantined or deleted. Configure the 24-hour upload retention and optional job/audit history limits under **Configuration Center → Scanning → Upload cleanup and history**. See [complete settings and upgrade steps](docs/UPLOAD_RETENTION.md).

POSIX uploads use `0700` directories and `0600` files. For native upload scanning, the optional overlay builds a scanner with UID/GID 10001 to match the Web UI. A separately managed daemon needs matching access to read private uploads. INSTREAM works without a shared mount.

## Browser session limits and account revocation (issue #22)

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
See [complete behavior, WebSocket handling and verification](docs/SESSION_REVOCATION.md).

## Bounded login and scan throttling (issue #23)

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
migration is added. See [identity rules and verification](docs/BOUNDED_LIMITERS.md).

## Scan path privacy and alias compatibility (issue #24)

Rebuild/recreate the app to apply lexical root screening before any untrusted
target lookup and canonical containment afterward. No setting or schema change is
required. Configured root aliases remain usable through their configured or real
spelling. Arbitrary aliases outside all configured/canonical roots are denied;
submit the canonical in-root path or the configured root spelling instead.

Missing and forbidden paths share a generic validation error. Restricted Bearer
path denials use one 403 status, including missing targets, so private filesystem
existence cannot be inferred from those errors. Diagnose root mounts/permissions
on the host when needed. See [behavior and tests](docs/SCAN_PATH_PRIVACY.md).
