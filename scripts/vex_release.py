#!/usr/bin/env python3
"""Generate and validate the release-scoped OpenVEX statement for CVE-2026-107891.

Require the actual Alpine package identities from the release SBOMs.
The fixed status records the remediation without a not_affected exception.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
from urllib.parse import parse_qs, urlsplit
import re
import sys

CONTEXT = "https://openvex.dev/ns/v0.2.0"
PREDICATE_TYPE = CONTEXT
CVE = "CVE-2026-107891"
PACKAGE = "musl"
PACKAGE_VERSION = "1.2.6-r7"
ALPINE_BRANCH = "3.25"
STATUS = "fixed"
AUTHOR = "https://github.com/Kosztyk/clamv-webui"
ADVISORY = "https://secdb.alpinelinux.org/v3.25/main.json"
ALLOWED_IMAGES = {
    "ghcr.io/kosztyk/clamav-web-client",
    "docker.io/kosztyk/clamav-web-client",
}
DIGEST_RE = re.compile(r"sha256:[0-9a-f]{64}\Z")
VERSION_RE = re.compile(r"[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z][0-9A-Za-z.-]*)?\Z")


class VexError(ValueError):
    pass


def _require(ok: bool, message: str) -> None:
    if not ok:
        raise VexError(message)


def _timestamp(value: str | None) -> str:
    if value:
        try:
            parsed = datetime.fromisoformat(value.replace("Z", "+00:00"))
        except ValueError as exc:
            raise VexError("timestamp must be ISO-8601") from exc
        _require(parsed.tzinfo is not None, "timestamp must include a timezone")
        return parsed.astimezone(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")
    return datetime.now(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")


def _image_product(image: str, version: str, digest: str) -> str:
    # Docker Scout 1.26+ requires the image digest as the pkg:docker version.
    # For non-Docker-Hub registries, keep the registry in repository_url rather
    # than in the PURL package path so Scout can match the SBOM product.
    _ = version  # Version is validated separately and retained in release evidence.
    registry, repository = image.split('/', 1)
    base = f"pkg:docker/{repository}@{digest}"
    return base if registry == "docker.io" else f"{base}?repository_url={registry}"


def verified_package_versions(directory: Path) -> dict[str, str]:
    """Read the actual musl revision for each platform from Trivy CycloneDX."""
    versions = {}
    for platform, arch in (("amd64", "x86_64"), ("arm64", "aarch64")):
        path = directory / f"sbom-{platform}.cdx.json"
        try:
            sbom = json.loads(path.read_text())
        except (OSError, json.JSONDecodeError) as exc:
            raise VexError(f"cannot read SBOM for {platform}") from exc
        _require(isinstance(sbom, dict) and sbom.get("bomFormat") == "CycloneDX", "expected CycloneDX")
        parts = sbom.get("components")
        _require(isinstance(parts, list), "missing SBOM components")
        matches = [p for p in parts if isinstance(p, dict) and p.get("name") == PACKAGE]
        _require(len(matches) == 1, f"expected one musl package for {platform}")
        version = matches[0].get("version", "")
        purl = urlsplit(matches[0].get("purl", ""))
        _require(purl.scheme == "pkg" and purl.path == f"apk/alpine/musl@{version}", "wrong musl package")
        qualifiers = parse_qs(purl.query)
        _require(qualifiers.get("arch") == [arch], "wrong musl architecture")
        distro = qualifiers.get("distro", [])
        _require(len(distro) == 1 and re.fullmatch(r"3[.]25(?:[.][0-9]+)?", distro[0]), "wrong Alpine release")
        versions[arch] = version
    _package_products(versions)
    return versions


def _package_products(versions: dict[str, str]) -> list[dict[str, str]]:
    products = []
    for arch in ("x86_64", "aarch64"):
        revision = versions.get(arch)
        match = re.fullmatch(r"1[.]2[.]6-r([0-9]+)", revision) if isinstance(revision, str) else None
        _require(match and int(match[1]) >= int(PACKAGE_VERSION.split("-r")[1]),
                 "expected a reviewed Alpine 3.25 musl version at least 1.2.6-r7")
        products.append({"@id": f"pkg:apk/alpine/{PACKAGE}@{revision}"
                                f"?arch={arch}&os_name=alpine&os_version={ALPINE_BRANCH}"})
    return products


def build_document(image: str, digest: str, version: str, timestamp: str | None = None,
                   *, versions: dict[str, str]) -> dict:
    _require(image in ALLOWED_IMAGES, f"unsupported image repository: {image}")
    _require(DIGEST_RE.fullmatch(digest) is not None, "invalid sha256 image digest")
    _require(VERSION_RE.fullmatch(version) is not None, "invalid release version")
    ts = _timestamp(timestamp)
    components = _package_products(versions)
    token = hashlib.sha256(f"{image}\n{digest}\n{version}\n{CVE}\n{components}".encode()).hexdigest()
    return {
        "@context": CONTEXT,
        "@id": f"https://github.com/Kosztyk/clamv-webui/security/vex/{CVE}/{token}",
        "author": AUTHOR,
        "timestamp": ts,
        "version": 1,
        "statements": [
            {
                "vulnerability": {"name": CVE},
                "products": [
                    {
                        "@id": _image_product(image, version, digest),
                        "subcomponents": components,
                    }
                ],
                "status": STATUS,
                "action_statement": (
                    "Alpine Linux 3.25 includes the fix for CVE-2026-107891 in musl "
                    "1.2.6-r6. This release requires 1.2.6-r7 or later on both platforms. "
                    "Alpine security database at " + ADVISORY
                ),
                "timestamp": ts,
            }
        ],
    }


def validate_document(doc: dict, *, image: str | None = None, digest: str | None = None, version: str | None = None) -> None:
    _require(isinstance(doc, dict), "VEX document must be an object")
    _require(doc.get("@context") == CONTEXT, "unexpected OpenVEX context")
    _require(doc.get("author") == AUTHOR, "unexpected VEX author")
    _require(doc.get("version") == 1, "unexpected VEX document version")
    _require(isinstance(doc.get("@id"), str) and doc["@id"].startswith(AUTHOR + "/security/vex/"), "invalid VEX document id")
    _timestamp(doc.get("timestamp"))
    statements = doc.get("statements")
    _require(isinstance(statements, list) and len(statements) == 1, "exactly one VEX statement is required")
    statement = statements[0]
    _require(statement.get("vulnerability", {}).get("name") == CVE, "wrong vulnerability")
    _require(statement.get("status") == STATUS, "expected fixed status")
    _require("justification" not in statement, "fixed records cannot claim a not_affected justification")
    action = statement.get("action_statement", "")
    _require("Alpine Linux 3.25" in action and ADVISORY in action, "missing Alpine 3.25 fix evidence")
    products = statement.get("products")
    _require(isinstance(products, list) and len(products) == 1, "exactly one image product is required")
    product = products[0]
    components = product.get("subcomponents")
    _require(isinstance(components, list) and len(components) == 2, "expected two musl components")
    versions = {}
    for arch, part in zip(("x86_64", "aarch64"), components):
        _require(isinstance(part, dict) and isinstance(part.get("@id"), str), "invalid musl component")
        versions[arch] = part["@id"].partition("@")[2].partition("?")[0]
    _require(components == _package_products(versions), "wrong Alpine 3.25 musl identities")
    if any(value is not None for value in (image, digest, version)):
        _require(all(value is not None for value in (image, digest, version)), "image, digest and version must be validated together")
        _require(image in ALLOWED_IMAGES, f"unsupported image repository: {image}")
        _require(DIGEST_RE.fullmatch(digest or "") is not None, "invalid expected digest")
        _require(VERSION_RE.fullmatch(version or "") is not None, "invalid expected version")
        _require(product.get("@id") == _image_product(image or "", version or "", digest or ""), "VEX product does not match release image digest")


def load_and_validate(path: Path, *, sbom_dir: Path | None = None, image: str | None = None, digest: str | None = None, version: str | None = None) -> dict:
    try:
        doc = json.loads(path.read_text())
    except (OSError, json.JSONDecodeError) as exc:
        raise VexError(f"cannot read VEX document: {exc}") from exc
    validate_document(doc, image=image, digest=digest, version=version)
    if sbom_dir is not None:
        products = _package_products(verified_package_versions(sbom_dir))
        _require(doc["statements"][0]["products"][0]["subcomponents"] == products,
                 "VEX musl revisions differ from the actual SBOMs")
    return doc


def main() -> int:
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest="command", required=True)

    generate = sub.add_parser("generate")
    generate.add_argument("--image", required=True)
    generate.add_argument("--digest", required=True)
    generate.add_argument("--version", required=True)
    generate.add_argument("--timestamp")
    generate.add_argument("--sbom-dir", type=Path, required=True)
    generate.add_argument("--output", type=Path, required=True)

    validate = sub.add_parser("validate")
    validate.add_argument("--file", type=Path, required=True)
    validate.add_argument("--image")
    validate.add_argument("--digest")
    validate.add_argument("--version")

    args = parser.parse_args()
    try:
        if args.command == "generate":
            doc = build_document(args.image, args.digest, args.version, args.timestamp,
                                 versions=verified_package_versions(args.sbom_dir))
            args.output.parent.mkdir(parents=True, exist_ok=True)
            args.output.write_text(json.dumps(doc, indent=2, sort_keys=False) + "\n")
            validate_document(doc, image=args.image, digest=args.digest, version=args.version)
            print(f"PASS: generated release-scoped OpenVEX for {CVE}: {args.output}")
        else:
            provided = (args.image, args.digest, args.version)
            if any(value is not None for value in provided) and not all(value is not None for value in provided):
                raise VexError("--image, --digest and --version must be supplied together")
            load_and_validate(args.file, image=args.image, digest=args.digest, version=args.version)
            print(f"PASS: validated release-scoped OpenVEX for {CVE}: {args.file}")
        return 0
    except VexError as exc:
        print(f"VEX VALIDATION FAILED: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
