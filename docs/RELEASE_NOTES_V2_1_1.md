# ClamAV Web UI 2.1.1 upgrade and verification

[Downloads](https://github.com/Kosztyk/clamv-webui/releases/tag/v2.1.1) · [Changelog](../CHANGELOG.md) · [Installation](../README.md) · [Operations](UPDATE_AND_VERIFY.md)

## Before upgrading

The upgrade from 2.1.0 introduces no new Flyway migration, API v1 route change or mandatory configuration setting. Keep your current database type and connection settings. Do not enable a Flyway baseline for an already managed database.

1. Pause scheduled scans and wait for active jobs to finish. Record the current image digest or JAR version. Back up the database and the matching `conf/` and `data/` directories, including the encryption key. Store backups outside the source tree.
2. Keep the existing deployment file, private environment values, TLS configuration, volume paths and permissions. Extract the new source into a separate directory. Keep the current deployment available until verification finishes.
3. For single sign-on, check the configured OIDC issuer against discovery metadata and confirm users have a subject identifier. Verify that LDAP certificates cover the hostname used for StartTLS.
4. Choose the [deployment method](../SERVER_DEPLOYMENT.md) appropriate for your installation. Use Java 21 for the server JAR. A source build needs cached or downloadable dependencies and base images.

## Verify the files

Download the full-source ZIP and `SHA256SUMS` from the same release. On Linux, run these commands from the download directory.

```bash
grep '  clamav-webui-v2.1.1-full-source.zip$' SHA256SUMS | sha256sum -c -
unzip clamav-webui-v2.1.1-full-source.zip
cd clamav-webui-v2.1.1
sha256sum --quiet -c SOURCE_MANIFEST.sha256
python3 scripts/check-versions.py --tag v2.1.1
```

For the six CLI builds, verify the [signed checksum manifest](ISSUE54_CLI_QUALITY_SIGNED_RELEASE.md) against the exact release tag. The GitHub downloads cover the source, JAR and CLI. Check registry evidence separately before using a prebuilt image.

## Scanner compatibility

The default Compose scanner is pinned to a Linux amd64 ClamAV 1.5.5 image. The Web UI's native `clamdtop` monitor and the separate scanner have independent versions. For an external scanner, keep your current endpoint and update the scanner separately. If you override `CLAMAV_BASE_IMAGE`, verify the architecture and digest before deployment.

The Web UI uses ClamAV client 2.3.0. Malformed or incomplete responses are scan errors. Check the daemon logs and transport if a job fails. Only a completed clean verdict establishes a clean result. If you use path scanning, keep the same paths visible to the daemon and the Web UI. See [production scanning](PRODUCTION_SCANNING.md).

## After restart

- Verify the displayed version, sign-in and your normal authentication provider. Check saved settings, tokens, endpoints and job history.
- Confirm the daemon is healthy. Scan a known clean file through your usual upload or API route and check the result, history and cleanup. Test quarantine and notifications in an isolated test deployment.
- Check CLI or MCP clients that use the API. Supply whole numbers for numeric endpoint IDs.
- If verification fails, stop new jobs, retain redacted logs and restore the previous image or JAR. Restore matching database, configuration and data backups together if state has changed. See [rollback guidance](../RELEASE.md#5-rollback-yank-or-withdraw).
