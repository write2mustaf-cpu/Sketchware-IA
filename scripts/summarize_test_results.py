#!/usr/bin/env python3
"""Summarise JUnit XML results into the GitHub Actions job summary."""

from __future__ import annotations

import sys
import xml.etree.ElementTree as ET
from pathlib import Path

SUMMARY_FILE = Path(__import__("os").environ.get("GITHUB_STEP_SUMMARY", "/dev/stdout"))


def main() -> int:
    directory = Path(sys.argv[1] if len(sys.argv) > 1 else "app/build/test-results/testDebugUnitTest")
    files = sorted(directory.glob("TEST-*.xml")) if directory.is_dir() else []

    totals = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    durations = 0.0
    failed: list[str] = []

    for file in files:
        root = ET.parse(file).getroot()
        for key in totals:
            totals[key] += int(root.get(key, 0))
        durations += float(root.get("time", 0.0))
        for case in root.iter("testcase"):
            if case.find("failure") is not None or case.find("error") is not None:
                failed.append(f"{case.get('classname')}.{case.get('name')}")

    passed = totals["tests"] - totals["failures"] - totals["errors"] - totals["skipped"]

    lines = [
        "### Unit tests",
        "",
        f"- Suites: **{len(files)}**",
        f"- Tests: **{totals['tests']}**",
        f"- Passed: **{passed}**",
        f"- Failed: **{totals['failures']}**",
        f"- Errors: **{totals['errors']}**",
        f"- Skipped: **{totals['skipped']}**",
        f"- Duration: **{durations:.1f}s**",
    ]

    if failed:
        lines += ["", "#### Failing tests", ""]
        lines += [f"- `{name}`" for name in failed[:50]]

    if not files:
        lines += ["", "_No JUnit XML reports were produced._"]

    output = "\n".join(lines) + "\n"
    print(output)
    with SUMMARY_FILE.open("a", encoding="utf-8") as handle:
        handle.write(output)

    return 1 if (totals["failures"] or totals["errors"] or not files) else 0


if __name__ == "__main__":
    sys.exit(main())
