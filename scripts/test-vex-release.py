#!/usr/bin/env python3
"""Offline regression tests for CVE-2026-107891 release VEX generation."""
import importlib.util
import json
from pathlib import Path
import sys
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
SPEC = importlib.util.spec_from_file_location("vex_release", ROOT / "scripts/vex_release.py")
vex = importlib.util.module_from_spec(SPEC)
sys.modules[SPEC.name] = vex
SPEC.loader.exec_module(vex)
DIGEST = "sha256:" + "a" * 64
VERSIONS = {"x86_64": "1.2.6-r7", "aarch64": "1.2.6-r7"}


class VexReleaseTests(unittest.TestCase):
    def test_generates_tightly_scoped_alpine_fix_statement(self):
        doc = vex.build_document(
            "ghcr.io/kosztyk/clamav-web-client", DIGEST, "2.1.0", "2026-11-20T07:00:00Z", versions=VERSIONS
        )
        vex.validate_document(
            doc,
            image="ghcr.io/kosztyk/clamav-web-client",
            digest=DIGEST,
            version="2.1.0",
        )
        statement = doc["statements"][0]
        self.assertEqual(statement["status"], "fixed")
        self.assertNotIn("justification", statement)
        self.assertEqual(
            statement["products"][0]["subcomponents"],
            [
                {
                    "@id": (
                        "pkg:apk/alpine/musl@1.2.6-r7"
                        "?arch=x86_64&os_name=alpine&os_version=3.25"
                    )
                },
                {
                    "@id": (
                        "pkg:apk/alpine/musl@1.2.6-r7"
                        "?arch=aarch64&os_name=alpine&os_version=3.25"
                    )
                },
            ],
        )
        self.assertEqual(statement["products"][0]["@id"], "pkg:docker/kosztyk/clamav-web-client@" + DIGEST + "?repository_url=ghcr.io")


    def test_package_purls_match_scout_1_29_alpine_identity(self):
        doc = vex.build_document(
            "docker.io/kosztyk/clamav-web-client", DIGEST, "2.1.0", "2026-11-20T07:00:00Z", versions=VERSIONS
        )
        components = doc["statements"][0]["products"][0]["subcomponents"]
        self.assertIn(
            {
                "@id": (
                    "pkg:apk/alpine/musl@1.2.6-r7"
                    "?arch=x86_64&os_name=alpine&os_version=3.25"
                )
            },
            components,
        )
        self.assertIn(
            {
                "@id": (
                    "pkg:apk/alpine/musl@1.2.6-r7"
                    "?arch=aarch64&os_name=alpine&os_version=3.25"
                )
            },
            components,
        )

    def test_docker_hub_target_is_supported_but_unrelated_images_are_rejected(self):
        doc = vex.build_document(
            "docker.io/kosztyk/clamav-web-client", DIGEST, "2.1.0", "2026-11-20T07:00:00Z", versions=VERSIONS
        )
        vex.validate_document(
            doc,
            image="docker.io/kosztyk/clamav-web-client",
            digest=DIGEST,
            version="2.1.0",
        )
        with self.assertRaises(vex.VexError):
            vex.build_document("docker.io/example/other", DIGEST, "2.1.0", versions=VERSIONS)

    def test_tampering_status_package_or_digest_fails_closed(self):
        doc = vex.build_document(
            "ghcr.io/kosztyk/clamav-web-client", DIGEST, "2.1.0", "2026-11-20T07:00:00Z", versions=VERSIONS
        )
        for mutation in ("status", "package", "digest"):
            candidate = json.loads(json.dumps(doc))
            if mutation == "status":
                candidate["statements"][0]["status"] = "affected"
            elif mutation == "package":
                candidate["statements"][0]["products"][0]["subcomponents"][0]["@id"] = "pkg:apk/alpine/musl@1.2.6-r2?arch=x86_64&os_name=alpine&os_version=3.25"
            else:
                candidate["statements"][0]["products"][0]["@id"] = candidate["statements"][0]["products"][0]["@id"].replace("a" * 64, "b" * 64)
            with self.subTest(mutation=mutation), self.assertRaises(vex.VexError):
                vex.validate_document(
                    candidate,
                    image="ghcr.io/kosztyk/clamav-web-client",
                    digest=DIGEST,
                    version="2.1.0",
                )

    def test_generation_requires_verified_platforms_and_rejects_stale_versions(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            def put(platform, arch, version, distro):
                purl = f"pkg:apk/alpine/musl@{version}?arch={arch}&distro={distro}"
                component = {"name": "musl", "version": version, "purl": purl}
                (root / f"sbom-{platform}.cdx.json").write_text(json.dumps({
                    "bomFormat": "CycloneDX", "components": [component]
                }))
            put("amd64", "x86_64", "1.2.6-r7", "3.25.1")
            with self.assertRaises(vex.VexError):
                vex.verified_package_versions(root)
            for arch, version, distro in [("aarch64", "1.2.6-r3", "3.25.1"),
                                          ("x86_64", "1.2.6-r7", "3.25.1"),
                                          ("aarch64", "1.2.6-r7", "3.24.4")]:
                put("arm64", arch, version, distro)
                with self.assertRaises(vex.VexError):
                    vex.verified_package_versions(root)
            put("arm64", "aarch64", "1.2.6-r8", "3.25.1")
            versions = vex.verified_package_versions(root)
            doc = vex.build_document("ghcr.io/kosztyk/clamav-web-client", DIGEST, "2.1.1", versions=versions)
            vex.validate_document(doc)
            self.assertIn("1.2.6-r8", doc["statements"][0]["products"][0]["subcomponents"][1]["@id"])

            path = root / "proof.json"
            path.write_text(json.dumps(doc))
            vex.load_and_validate(path, sbom_dir=root)
            put("arm64", "aarch64", "1.2.6-r9", "3.25.1")
            with self.assertRaises(vex.VexError):
                vex.load_and_validate(path, sbom_dir=root)

    def test_cli_round_trip(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "CVE-2026-107891.vex.json"
            doc = vex.build_document(
                "ghcr.io/kosztyk/clamav-web-client", DIGEST, "2.1.0", "2026-11-20T07:00:00Z", versions=VERSIONS
            )
            out.write_text(json.dumps(doc))
            vex.load_and_validate(
                out,
                image="ghcr.io/kosztyk/clamav-web-client",
                digest=DIGEST,
                version="2.1.0",
            )


if __name__ == "__main__":
    unittest.main(verbosity=2)
