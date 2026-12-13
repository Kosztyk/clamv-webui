# Building the Web UI container

Build from the [v2.1.1 source](releases/v2.1.1.md) with `--pull` and scan the resulting local image. Replacing the source archive leaves existing images unchanged.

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
See [proxy TLS configuration](REVERSE_PROXY_TLS.md) for issues #11 and #13.

Issue #12 is also built into the source: asynchronous, bounded webhook delivery,
finite timeouts and private-address filtering. See [webhook configuration](WEBHOOK_RESILIENCE.md)
for optional operator tuning; the defaults need no build helper.

See [Update and verify](UPDATE_AND_VERIFY.md) for the complete existing-deployment
procedure and copyable runtime checks, including local HTTPS with a self-signed
certificate. [Release notes](releases/v2.1.1.md) summarize compatibility
and the optional settings.

The build stage uses Maven 3.10.0 with JDK 26, targets Java 21 and runs
`mvn verify` including tests. CI checks the packaged application bytecode and
the running Java version. The Java 21 runtime contains the application, native
`clamdtop` and its PTY helper. Java, Maven and Go are not required on the Docker
host. Build the [standalone CLI/MCP executables](CLI.md) separately or use the signed release binaries.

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
existing external database using the [setup steps](CONFIGURATION_CENTER.md).

An existing deployment should retain its own Compose environment,
external database settings, endpoint configuration, secrets and volume mounts.
Do not replace runtime settings or delete `conf`/`data` to update application
source.

The runtime uses UID/GID `10001:10001`. Before updating an existing installation,
prepare its bind-mounted folders using the
[non-root permission migration](NON_ROOT_CONTAINER.md). Image ownership does not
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

## Maven verification failures corrected on 30 October 2026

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
verification step. See `DOCKER_BUILD_VALIDATION.md` for the checks run on this
corrected package.
