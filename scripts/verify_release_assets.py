#!/usr/bin/env python3
"""Verify that published release assets match their SHA-256 checksums.

For the newest release that ships a SHA256SUMS.txt file, every checksum in that
file is compared against the digest GitHub computed for the uploaded asset. A
mismatch, a checksum for a missing file, or an APK that is absent from the
checksum file fails the run, so a corrupted or half-uploaded release never gets
advertised on the download page.
"""

from __future__ import annotations

import json
import os
import sys
import urllib.error
import urllib.request
from pathlib import Path

SUMMARY_FILE = os.environ.get("GITHUB_STEP_SUMMARY")
REPO = os.environ.get("GITHUB_REPOSITORY", "write2mustaf-cpu/Sketchware-IA")
API = f"https://api.github.com/repos/{REPO}/releases"
TOKEN = os.environ.get("GITHUB_TOKEN", "")
CHECKSUM_SUFFIX = "SHA256SUMS"


def emit(text: str) -> None:
    print(text)
    if SUMMARY_FILE:
        Path(SUMMARY_FILE).open("a", encoding="utf-8").write(text)


def request(url: str) -> bytes:
    headers = {"Accept": "application/vnd.github+json", "User-Agent": "sketchware-ia-ci"}
    if TOKEN:
        headers["Authorization"] = f"Bearer {TOKEN}"
    with urllib.request.urlopen(urllib.request.Request(url, headers=headers), timeout=60) as response:
        return response.read()


def releases() -> list[dict]:
    return json.loads(request(f"{API}?per_page=100"))


def find_signed(releases_list: list[dict]) -> dict | None:
    for release in releases_list:
        if release["draft"]:
            continue
        if any(CHECKSUM_SUFFIX in asset["name"].upper() for asset in release["assets"]):
            return release
    return None


def parse_checksums(text: str) -> dict[str, str]:
    checksums: dict[str, str] = {}
    for line in text.splitlines():
        parts = line.split()
        if len(parts) != 2:
            continue
        digest, name = parts[0].lower(), parts[1].lstrip("*")
        checksums[name] = digest
    return checksums


def api_digests(release: dict) -> dict[str, str]:
    return {
        asset["name"]: (asset.get("digest") or "").removeprefix("sha256:").lower()
        for asset in release["assets"]
    }


def main() -> int:
    release = find_signed(releases())
    if release is None:
        emit("### Release integrity\n\n_No release publishes a SHA256SUMS file yet._\n")
        return 0

    checksum_asset = next(
        asset for asset in release["assets"] if CHECKSUM_SUFFIX in asset["name"].upper()
    )
    published = parse_checksums(
        request(checksum_asset["browser_download_url"]).decode("utf-8", "replace")
    )
    digests = api_digests(release)

    missing_files = [name for name in published if name not in digests]
    unlisted_apks = [
        name for name in digests if name.lower().endswith(".apk") and name not in published
    ]
    mismatched = [
        name
        for name, digest in published.items()
        if name in digests and digests[name] and digests[name] != digest
    ]

    lines = [
        "### Release integrity",
        "",
        f"- Release: [`{release['tag_name']}`]({release['html_url']})",
        f"- Files listed in `{checksum_asset['name']}`: **{len(published)}**",
        f"- Files present in the release: **{len(digests)}**",
        f"- Mismatched digests: **{len(mismatched)}**",
        f"- Checksums for missing files: **{len(missing_files)}**",
        f"- APKs missing from the checksum file: **{len(unlisted_apks)}**",
    ]

    if mismatched:
        lines += ["", "#### Mismatched digests", ""]
        lines += [f"- `{name}`: published `{published[name][:16]}…` vs GitHub `{digests[name][:16]}…`" for name in mismatched]
    if missing_files:
        lines += ["", "#### Checksums without a file", ""]
        lines += [f"- `{name}`" for name in missing_files]
    if unlisted_apks:
        lines += ["", "#### APKs without a checksum", ""]
        lines += [f"- `{name}`" for name in unlisted_apks]

    failed = bool(mismatched or missing_files or unlisted_apks)
    lines += ["", "**Result:** " + ("failed" if failed else "all published files match their checksums")]

    emit("\n".join(lines) + "\n")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
