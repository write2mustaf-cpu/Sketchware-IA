#!/usr/bin/env python3
"""Check every external link in the documentation.

Documentation rots silently: a moved release asset or a renamed project page
leaves the front page pointing at a 404 that nobody notices. This runs the same
URL set the readers see and fails when one of them stops resolving.
"""

from __future__ import annotations

import concurrent.futures
import glob
import os
import re
import subprocess
import sys
import time
from pathlib import Path

SUMMARY_FILE = os.environ.get("GITHUB_STEP_SUMMARY")
SOURCES = ["README.md", "CONTRIBUTING.md", "SECURITY.md", *sorted(glob.glob("docs/*.md"))]
URL_PATTERN = re.compile(r"https?://[^\s\)\"<>\]\|]+")
# GitHub renders these only for a signed-in browser session; anonymous requests
# get 404 regardless of whether the templates are valid.
LOGIN_GATED = ("/issues/new", "/issues/new/choose")
RETRY_STATUS = {"000", "429", "500", "502", "503", "504"}


def collect_urls() -> list[str]:
    urls: set[str] = set()
    for path in SOURCES:
        if not Path(path).is_file():
            continue
        text = Path(path).read_text(encoding="utf-8")
        urls.update(match.rstrip(".,;:") for match in URL_PATTERN.findall(text))
    return sorted(urls)


def fetch(url: str, method: str) -> str:
    result = subprocess.run(
        [
            "curl", "-sS", "-o", "/dev/null", "-w", "%{http_code}", "-L",
            "--max-time", "25", "-A", "Mozilla/5.0 (link-check)", f"-X{method}", url,
        ],
        capture_output=True,
        text=True,
    )
    return result.stdout.strip() or "000"


def status_of(url: str) -> str:
    code = fetch(url, "HEAD")
    if code in RETRY_STATUS or not code.startswith("2"):
        code = fetch(url, "GET")
    for attempt in range(2):
        if code not in RETRY_STATUS:
            break
        time.sleep(2 * (attempt + 1))
        code = fetch(url, "GET")
    return code


def main() -> int:
    urls = collect_urls()
    gated = [url for url in urls if any(marker in url for marker in LOGIN_GATED)]
    checked = [url for url in urls if url not in gated]

    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        results = dict(zip(checked, pool.map(status_of, checked)))

    dead = {url: code for url, code in results.items() if not code.startswith("2")}
    lines = [
        "### Link check",
        "",
        f"- documents scanned: **{len(SOURCES)}**",
        f"- external links: **{len(urls)}**",
        f"- reachable: **{len(checked) - len(dead)}**",
        f"- skipped (need a signed-in session): **{len(gated)}**",
        f"- dead: **{len(dead)}**",
    ]
    if dead:
        lines += ["", "| URL | Status |", "| --- | --- |"]
        lines += [f"| {url} | `{code}` |" for url, code in sorted(dead.items())]
    if gated:
        lines += ["", "Login-gated, not verifiable anonymously:", ""]
        lines += [f"- {url}" for url in gated]

    report = "\n".join(lines) + "\n"
    print(report)
    if SUMMARY_FILE:
        Path(SUMMARY_FILE).open("a", encoding="utf-8").write(report)

    for url, code in sorted(dead.items()):
        print(f"::error title=Dead link::{url} → {code}")
    return 1 if dead else 0


if __name__ == "__main__":
    sys.exit(main())
