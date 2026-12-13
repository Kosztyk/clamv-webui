# ClamAV Web UI v2.1.1 and the external REST scanner

The optional REST integration connects the Web UI to one compatible external scanner, such as `clamav-rest-api:1.6.13-kosz.1`. Direct ClamD scanning and the Web UI's own `/api/v1` work independently. Leave the external REST URL blank if you use only ClamD.

## What is integrated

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

## Connect the scanner

Start with [the deployment guide](SERVER_DEPLOYMENT.md) or an existing Web UI installation. The default Compose configuration leaves the REST URL unset. Use either of the following methods.

### Configure through the Web UI

Open **Configuration Center → Connections → External REST scanner**. Enable the integration, enter an HTTPS URL reachable from the Web UI container and set the API key if the scanner requires one. Match the scanner's authentication header and form field. Review and apply the changes, then restart the Web UI. The server handles scanner requests and stores GUI-managed credentials encrypted. Preserve the `conf/` volume and its key.

### Configure through Compose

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

### Verify the connection

Sign in as an operator or administrator and open **API Reports**. With the root Compose file, the UI is at `http://127.0.0.1:8081/` on the Docker host. Check the scanner status and submit a small test file via **API Scan**. Confirm that the job appears in REST history. Keep direct ClamD endpoints on the daemon's socket or TCP port.

## Make ClamdTop and API scans match

ClamdTop still connects directly to clamd TCP port 3310. Configure the selected endpoint under **Endpoints** to the same host/port as `CLAMD_IP`/`CLAMD_PORT` in the REST API. Existing endpoint records are stored in the GUI database: changing `CLAMAV_HOST` alone does not change an existing record.

The API's `/stats` contains application job statistics, not daemon threads, RAM or all daemon activity. Native ClamdTop supplies those live daemon metrics. API scans use `INSTREAM`, so the daemon may display a stream rather than the original upload filename; API job details show filenames and detections. A short scan may finish between ClamdTop refreshes.

## Reports and retention

- Job filters: status, sync/async mode, infected/clean, exact request ID, creation-time range. Date inputs use your browser timezone; daily report buckets use UTC.
- Generate analytics and CSV/JSON exports use the **applied** filters and **terminal** jobs only. Select completed/failed or all statuses for history reports; queued/running filters produce no terminal results.
- Lifetime dashboard totals come from `/stats`. Reports use `/history` and can only describe retained jobs, governed by API `APP_HISTORY_LIMIT` and `APP_HISTORY_DAYS`.
- Reports show included and matching retained job counts. The default cap is 5,000 jobs with a bounded collection time; partial reports are explicitly labelled. Narrow the date range to collect fewer records. JSON includes coverage metadata; CSV exposes it through response headers and a GUI download message.
- CSV has one row per file, including signatures and errors; spreadsheet formula prefixes are neutralized.
- Reports are live snapshots, not a durable audit archive. Retention changes and jobs finishing during collection can change coverage. Save exports if you need longer history.
- Failed jobs may contain successful or infected file results from before the failure. Reports count those files without treating the overall job as completed/clean.
- Progress measures completed files. It is not ClamAV's internal percentage, and a failed job can remain below 100%.

## Uploads, notifications and audit

API uploads are streamed from the GUI's disk-backed multipart storage to `/asyncscan`. No full upload is loaded into a Java byte array. GUI upload/request limits and API size/file-count/queue limits both apply. Files can be scanned without sharing the GUI upload directory with clamd.

The browser's initial percentage measures transfer to the GUI. The GUI then waits for API acceptance; after a `202` response the job runs independently and appears in history even if the browser closes. If an upload times out, check API jobs before resubmitting to avoid duplicates.

The webhook selector lists server-configured IDs from `/webhooks`. Blank uses the API's default webhook if one is configured. Destination URLs and signing secrets are not exposed. The GUI can retry failed deliveries; it does not configure destinations or receive webhook callbacks. Five-second polling updates jobs; engine/signature information refreshes once per minute while visible.

GUI operators/admins can read API filenames/history, upload and retry webhooks. Viewers receive aggregate API summaries and health only. New mutation routes retain CSRF protection. The GUI audit records actions taken through this integration. The API does not supply the submitting GUI user/IP for jobs sent by external clients; their `request_id` is shown as a correlation field, not a verified identity.

## Optional environment variables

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

See the [field reference](docs/CONFIGURATION_REFERENCE.md) for path overrides and restart requirements. A key sent over non-loopback HTTP is blocked by default. See [REST transport security](docs/ISSUE40_REST_TRANSPORT_SECURITY.md) before upgrading a deployment with a plaintext scanner URL.

## Build and test from source

Use Java 21 and Maven from the repository root.

```bash
mvn -B -ntp clean verify
```

The Dockerfile builds on JDK 26 with Maven 3.10.0 and runs the application on Java 21. See [Docker build and verification](docs/DOCKER_BUILD.md).
