#!/usr/bin/env python3
"""Regenerate docs/DOWNLOADS.md from the repository's real GitHub Releases.

Every number in the generated page (file names, sizes, SHA-256 digests, download
counts) comes from the GitHub API, so the download centre can never drift away
from what is actually published.
"""

from __future__ import annotations

import json
import os
import re
import sys
import urllib.error
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUTPUT = ROOT / "docs" / "DOWNLOADS.md"

REPO = os.environ.get("GITHUB_REPOSITORY", "write2mustaf-cpu/Sketchware-IA")
API = f"https://api.github.com/repos/{REPO}/releases"

ABI_PATTERN = re.compile(r"arm64-v8a|armeabi-v7a|armv7|arm64|x86_64|x86|(?<![a-z0-9])arm(?![a-z0-9])")
ABI_ALIASES = {
    "arm64-v8a": "arm64-v8a",
    "arm64": "arm64-v8a",
    "armeabi-v7a": "armeabi-v7a",
    "armv7": "armeabi-v7a",
    "x86_64": "x86_64",
    "x86": "x86",
    "arm": "arm",
}
KIB = 1024
MIB = 1024 * 1024


def fetch_releases() -> list[dict]:
    request = urllib.request.Request(API + "?per_page=100", headers={"Accept": "application/vnd.github+json"})
    token = os.environ.get("GITHUB_TOKEN")
    if token:
        request.add_header("Authorization", f"Bearer {token}")
    with urllib.request.urlopen(request, timeout=60) as response:
        return json.load(response)


def human_size(size: int) -> str:
    if size < KIB:
        return f"{size} B"
    if size < MIB:
        return f"{size / KIB:.1f} KiB"
    return f"{size / MIB:.1f} MiB"


def parse_abis(name: str) -> str:
    if "universal" in name:
        return "all ABIs"
    found: list[str] = []
    for token in ABI_PATTERN.findall(name):
        abi = ABI_ALIASES[token]
        if abi not in found:
            found.append(abi)
    return " + ".join(found) if found else "—"


def parse_variant(name: str) -> str:
    lowered = name.lower()
    for variant in ("lite", "strong", "hardened"):
        if variant in lowered:
            return variant
    return "standard"


def parse_build(name: str) -> str:
    match = re.search(r"-(\d{2})-[a-z]", name)
    return match.group(1) if match else "—"


def apk_assets(release: dict) -> list[dict]:
    return [asset for asset in release["assets"] if asset["name"].lower().endswith(".apk")]


def fetch_metadata(release: dict) -> dict[str, dict]:
    """An APK's real ABIs live inside the archive, not in its name, so the build publishes them."""
    asset = next((item for item in release["assets"] if item["name"] == "apk-metadata.json"), None)
    if not asset:
        return {}
    request = urllib.request.Request(asset["browser_download_url"])
    token = os.environ.get("GITHUB_TOKEN")
    if token:
        request.add_header("Authorization", f"Bearer {token}")
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            return json.load(response).get("assets") or {}
    except (urllib.error.URLError, urllib.error.HTTPError, ValueError):
        return {}


def asset_rows(release: dict, metadata: dict[str, dict]) -> list[str]:
    rows = []
    for asset in sorted(apk_assets(release), key=lambda item: item["name"]):
        digest = (asset.get("digest") or "").removeprefix("sha256:") or "—"
        meta = metadata.get(asset["name"]) or {}
        rows.append(
            "| {build} | {variant} | {abis} | {size} | `{sha}` | [تنزيل]({url}) |".format(
                build=str(meta.get("run") or parse_build(asset["name"])),
                variant=meta.get("variant") or parse_variant(asset["name"]),
                abis=" + ".join(meta.get("abis") or []) or parse_abis(asset["name"]),
                size=human_size(asset["size"]),
                sha=digest[:16] + ("…" if len(digest) > 16 else ""),
                url=asset["browser_download_url"],
            )
        )
    return rows



def android_requirements() -> dict[str, str]:
    """Read the real SDK levels from the module build script."""
    values = {"min": "26", "target": "36", "compile": "37", "version": ""}
    gradle = Path("app/build.gradle")
    if not gradle.is_file():
        return values
    text = gradle.read_text(encoding="utf-8")
    for key, pattern in (("min", r"minSdk\s*=?\s*(\d+)"),
                         ("target", r"targetSdk\s*=?\s*(\d+)"),
                         ("compile", r"compileSdk\s*=?\s*(\d+)")):
        match = re.search(pattern, text)
        if match:
            values[key] = match.group(1)
    version = re.search(r'versionName\s*=?\s*"([^"]+)"', text)
    if version:
        values["version"] = version.group(1)
    return values


def source_assets(release: dict) -> list[tuple[str, str]]:
    tag = release["tag_name"]
    base = f"https://github.com/{REPO}/archive/refs/tags/{tag}"
    return [("Source code (zip)", f"{base}.zip"), ("Source code (tar.gz)", f"{base}.tar.gz")]


def render(releases: list[dict]) -> str:
    if not releases:
        return "# مركز التنزيلات · Download Center\n\n_لا توجد إصدارات منشورة بعد._\n"

    latest = next((release for release in releases if not release["draft"]), releases[0])
    latest_assets = apk_assets(latest)
    total_size = sum(asset["size"] for asset in latest_assets)
    total_downloads = sum(asset["download_count"] for asset in latest_assets)
    checksums = next((asset for asset in latest["assets"] if "SHA256" in asset["name"].upper()), None)
    sdk = android_requirements()

    lines = [
        "# مركز التنزيلات · Download Center",
        "",
        "> تُحدَّث هذه الصفحة تلقائياً من بيانات GitHub Releases الحقيقية عبر "
        "[`scripts/update_downloads.py`](../scripts/update_downloads.py).",
        "> This page is generated automatically from the real GitHub Releases API.",
        "",
        "## أحدث إصدار · Latest release",
        "",
        f"### [`{latest['tag_name']}`]({latest['html_url']})",
        "",
        "| البند | القيمة |",
        "| --- | --- |",
        f"| الاسم · Name | {latest['name'] or latest['tag_name']} |",
        f"| تاريخ النشر · Published | {latest['published_at'][:10]} |",
        f"| عدد ملفات APK · APKs | {len(latest_assets)} |",
        f"| الحجم الكلي · Total size | {human_size(total_size)} |",
        f"| التنزيلات · Downloads | {total_downloads} |",
        f"| أقل إصدار أندرويد · Minimum Android | API {sdk['min']} |",
        f"| الإصدار المستهدف · Target SDK | API {sdk['target']} |",
        f"| إصدار البناء · Compile SDK | API {sdk['compile']} |",
        *([f"| إصدار موقّع كامل · Signed release | [`{signed['tag_name']}`]({signed['html_url']}) |"]
          if (signed := next((item for item in releases if has_checksums(item)), None)) else []),
        "",
        "### ملفات APK · APK files",
        "",
        "| # | النوع · Variant | المعماريات · ABIs | الحجم · Size | SHA-256 | التنزيل · Download |",
        "| --- | --- | --- | --- | --- | --- |",
    ]
    metadata = fetch_metadata(latest)
    lines += asset_rows(latest, metadata)
    single_abis = (
        [meta.get("abis") or [] for meta in metadata.values()]
        if len(latest_assets) == 1
        else []
    )
    if single_abis and len(single_abis[0]) > 1:
        lines += [
            "",
            "**الملف الوحيد يحتوي كل المعماريات · The single file contains every ABI**",
            "",
            f"`{' + '.join(single_abis[0])}` — نزّله مباشرة، لا حاجة للاختيار.",
        ]
    else:
        lines += [
            "",
            "**كيف تختار الملف؟ · How to pick a file**",
            "",
            "- `arm64-v8a` — معظم الهواتف الحديثة (64-bit ARM).",
            "- `armeabi-v7a` — أجهزة 32-bit ARM الأقدم.",
            "- `x86_64` / `x86` — المحاكيات وأجهزة Chromebook.",
            "- الملف الذي يحتوي عدة معماريات يعمل على كلٍّ منها، لكن حجمه أكبر.",
        ]

    lines += [
        "",
        "## ملفات المصدر والبناء · Source and build files",
        "",
        "| الملف · File | الرابط · Link |",
        "| --- | --- |",
        *[f"| {label} | [تنزيل · Download]({url}) |" for label, url in source_assets(latest)],
        *([f"| {checksums['name']} | [تنزيل · Download]({checksums['browser_download_url']}) |"] if checksums else []),
        f"| شجرة المشروع · Repository tree | [main](https://github.com/{REPO}/tree/main) |",
        "",
        "تعليمات إعادة البناء الكاملة في [دليل البناء](BUILD.md) · "
        "[Build guide](BUILD.md).",
        "",
        "## التحقق من سلامة الملفات · Verify file integrity",
        "",
    ]

    if checksums:
        lines += [
            "نزّل ملف البصمات من صفحة الإصدار ثم تحقّق:",
            "",
            "```bash",
            "sha256sum -c SHA256SUMS.txt",
            "```",
            "",
            f"ملف البصمات: [SHA256SUMS.txt]({checksums['browser_download_url']}) "
            f"({human_size(checksums['size'])})",
        ]
    else:
        lines += [
            "هذا الإصدار لا ينشر `SHA256SUMS.txt`، فاحسب البصمة وقارنها بالقيمة الكاملة:",
            "",
            "```bash",
            "sha256sum <الملف المنزّل>",
            "```",
            "",
        ]
        for asset in latest_assets:
            digest = (asset.get("digest") or "").removeprefix("sha256:")
            if digest:
                lines.append(f"- `{asset['name']}` → `{digest}`")

    lines += [
        "",
        "## الإصدارات السابقة · Previous releases",
        "",
        "| الإصدار | التاريخ | ملفات APK | الحجم | التنزيلات | الصفحة |",
        "| --- | --- | --- | --- | --- | --- |",
    ]

    listed = 0
    for release in releases:
        assets = apk_assets(release)
        if not assets:
            continue
        if listed >= 30:
            break
        listed += 1
        size = sum(asset["size"] for asset in assets)
        downloads = sum(asset["download_count"] for asset in assets)
        lines.append(
            f"| `{release['tag_name']}` | {release['published_at'][:10]} | {len(assets)} | "
            f"{human_size(size)} | {downloads} | [فتح]({release['html_url']}) |"
        )

    lines += [
        "",
        f"[عرض جميع الإصدارات · Browse all releases](https://github.com/{REPO}/releases)",
    ]

    lines += [
        "",
        "---",
        "",
        f"_آخر تحديث تلقائي · Last generated: {datetime.now(timezone.utc).strftime('%Y-%m-%d %H:%M UTC')}_",
        "",
    ]
    return "\n".join(lines)


README = ROOT / "README.md"
README_START = "<!-- downloads:start -->"
README_END = "<!-- downloads:end -->"
PREFERRED_ABIS = ["arm64-v8a", "armeabi-v7a", "x86_64", "x86"]


def render_readme_block(release: dict, releases: list[dict]) -> str:
    """Compact, always-current download table embedded in README.md."""
    assets = apk_assets(release)
    chosen = []
    for abi in PREFERRED_ABIS:
        for asset in assets:
            if parse_abis(asset["name"]) == abi and asset not in chosen:
                chosen.append(asset)
                break
    if not chosen:
        chosen = assets[:4]

    total_size = sum(asset["size"] for asset in assets)
    lines = [
        f"**أحدث إصدار موقّع · Latest signed release:** [`{release['tag_name']}`]({release['html_url']}) — "
        f"{len(assets)} ملف APK · {human_size(total_size)} · {release['published_at'][:10]}",
        "",
        "| المعمارية · ABI | الحجم · Size | SHA-256 | التنزيل · Download |",
        "| --- | --- | --- | --- |",
    ]
    for asset in chosen:
        digest = (asset.get("digest") or "").removeprefix("sha256:") or "—"
        abi = parse_abis(asset["name"])
        if abi == "—":
            abi = "غير محدّد · unspecified"
        lines.append(
            f"| `{abi}` | {human_size(asset['size'])} | "
            f"`{digest[:12]}` | [تنزيل · Download]({asset['browser_download_url']}) |"
        )

    sdk = android_requirements()
    seen: list[str] = []
    for asset in assets:
        for token in ABI_PATTERN.findall(asset["name"]):
            abi = ABI_ALIASES[token]
            if abi not in seen:
                seen.append(abi)
    abis = [abi for abi in PREFERRED_ABIS if abi in seen]
    sources = " · ".join(f"[{label}]({url})" for label, url in source_assets(release))
    checksums = next((asset for asset in release["assets"] if "SHA256" in asset["name"].upper()), None)
    if checksums:
        sources += f" · [SHA256SUMS.txt]({checksums['browser_download_url']})"
    requirements = f"Android API {sdk['min']}+ · target API {sdk['target']}"
    if abis:
        requirements += " · " + " / ".join(abis)
    lines += [
        "",
        f"**المتطلبات · Requirements:** {requirements}",
        f"**المصدر · Source:** {sources}",
    ]

    newest = next((item for item in releases if item is not release and not item["draft"]), None)
    if newest is not None:
        lines.append(
            f"**أحدث بناء تلقائي · Latest automated build:** "
            f"[`{newest['tag_name']}`]({newest['html_url']}) · {newest['published_at'][:10]}"
        )
    lines += [
        "",
        "[كل الملفات والإصدارات مع البصمات الكاملة · All files and releases →](docs/DOWNLOADS.md)",
    ]
    return "\n".join(lines)


def has_checksums(release: dict) -> bool:
    names = [asset["name"].upper() for asset in release["assets"]]
    return any("SHA256" in name for name in names) and len(apk_assets(release)) >= 2


def update_readme(release: dict, releases: list[dict]) -> bool:
    if not README.is_file():
        return False
    text = README.read_text(encoding="utf-8")
    if README_START not in text or README_END not in text:
        return False
    head, rest = text.split(README_START, 1)
    _, tail = rest.split(README_END, 1)
    block = f"{README_START}\n{render_readme_block(release, releases)}\n{README_END}"
    updated = head + block + tail
    if updated == text:
        return False
    README.write_text(updated, encoding="utf-8")
    return True


def main() -> int:
    try:
        releases = fetch_releases()
    except (urllib.error.URLError, urllib.error.HTTPError) as error:
        print(f"Could not reach the GitHub API: {error}", file=sys.stderr)
        return 1

    releases = sorted(
        (release for release in releases if not release["draft"]),
        key=lambda release: release["published_at"] or release["created_at"],
        reverse=True,
    )
    content = render(releases)
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)

    previous = OUTPUT.read_text(encoding="utf-8") if OUTPUT.is_file() else ""
    changed = previous.strip() != content.strip()
    if changed:
        OUTPUT.write_text(content, encoding="utf-8")
        print(f"Wrote {OUTPUT.relative_to(ROOT)} ({len(releases)} releases).")

    highlight = next((item for item in releases if has_checksums(item)), None) or releases[0]
    if releases and update_readme(highlight, releases):
        print("Updated the download block in README.md.")

    if not changed:
        print("docs/DOWNLOADS.md is already up to date.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
