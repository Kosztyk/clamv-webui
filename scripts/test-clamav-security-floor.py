#!/usr/bin/env python3
"""Verify the Web UI’s native monitor and the separate scanner image independently."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1]
SCANNER_VERSION = "1.5.5"
SOURCE_SHA256 = "3f93bf28b193677d09427a19602bf07af30629edbce93fd7f92b92a64e75c027"
SCANNER_DIGEST = "sha256:cc5dfc094ba3afcec914ce00a860e9263d24ac6625131fc69c943cdd2bae5f56"
SCANNER_IMAGE = f"clamav/clamav:{SCANNER_VERSION}@{SCANNER_DIGEST}"

checks = 0
def check(condition, message):
    global checks
    if not condition:
        raise AssertionError(message)
    checks += 1
    print("PASS:", message)

apkbuild = (ROOT / "docker/clamav/APKBUILD").read_text()
check("pkgver=1.4.7" in apkbuild and "pkgrel=0" in apkbuild,
      "native ClamAV package is pinned to 1.4.7-r0")
check("Cisco-Talos/clamav/releases/download/clamav-$pkgver/clamav-$pkgver.tar.gz" in apkbuild,
      "native ClamAV package uses the immutable-version upstream release asset")
check(SOURCE_SHA256 in apkbuild and "clamav-1.4.7.tar.gz" in apkbuild,
      "native ClamAV source is pinned to the publisher release digest")

dockerfile = (ROOT / "Dockerfile").read_text()
for token in [
    "clamav-libs-1.4.7-r0.apk",
    "clamav-1.4.7-r0.apk",
    "'clamav-libs>=1.4.7-r0'",
]:
    check(token in dockerfile, f"Dockerfile enforces {token}")

smoke = (ROOT / "scripts/issue37-smoke.sh").read_text()
check('"clamav-libs>=1.4.7-r0"' in smoke,
      "Docker runtime smoke enforces the installed ClamAV library 1.4.7 security floor")
check('! apk info -e clamav' in dockerfile and '! apk info -e clamav' in smoke,
      "final runtime explicitly rejects the ClamAV meta-package while retaining the 1.4.7 libraries")

pin = json.loads((ROOT / "docs/security/clamd-image-pin.json").read_text())
check(pin["image"] == SCANNER_IMAGE and pin["tag"] == SCANNER_VERSION and pin["digest"] == SCANNER_DIGEST,
      f"default ClamD service pin is the verified official {SCANNER_VERSION} index")
check(pin.get("platforms") == [{"architecture": "amd64", "os": "linux"}],
      "scanner pin documents only the platform verified by the Docker smoke job")

for rel in [
    "Dockerfile.clamd", ".env.example", "docker-compose.yml",
    "examples/compose/shared-paths.override.yaml", "examples/compose/standalone-h2.yaml",
]:
    text = (ROOT / rel).read_text()
    check("clamav/clamav:1.4.7" not in text, f"{rel} has no stale scanner image")
    check(SCANNER_IMAGE in text, f"{rel} uses the verified ClamAV {SCANNER_VERSION} scanner pin")

# Historical validation records may truthfully mention 1.4.6. Build/runtime sources may not.
for rel in [
    "Dockerfile", "Dockerfile.clamd", ".env.example", "docker-compose.yml",
    "docker/clamav/APKBUILD", "scripts/issue37-smoke.sh",
    "scripts/test-clamd-compose-isolation.py",
    "examples/compose/shared-paths.override.yaml", "examples/compose/standalone-h2.yaml",
]:
    check("1.4.6" not in (ROOT / rel).read_text(), f"{rel} has no stale ClamAV 1.4.6 runtime pin")

print(f"ClamAV security-floor checks passed ({checks} checks)")
