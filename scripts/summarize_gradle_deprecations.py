#!/usr/bin/env python3
"""Summarise Gradle deprecation warnings.

Gradle ends a build with "Deprecated Gradle features were used in this build,
making it incompatible with Gradle 10" and refuses to name them unless
--warning-mode all is active. This turns that log into a short, reviewable list
so the warnings stop being invisible in a green build.
"""

from __future__ import annotations

import os
import re
import sys
from pathlib import Path

SUMMARY_FILE = Path(os.environ.get("GITHUB_STEP_SUMMARY", "/dev/stdout"))
ANSI = re.compile(r"\x1b\[[0-9;]*m")
TIMESTAMP = re.compile(r"^\d{4}-\d\d-\d\dT[\d:.]+Z\s*")
DEPRECATION = re.compile(r"deprecat", re.IGNORECASE)
# Lines that talk about the warning system rather than about a deprecated feature.
BOILERPLATE = (
    "--warning-mode",
    "Deprecated Gradle features were used in this build",
    "command_line_warnings",
    "problems-report.html",
)
MAX_LISTED = 25


STACK_FRAME = re.compile(r"^(at\s|\s+at\s)|[\w$.]+\([\w$.]+\.java:\d+\)$")


def normalise(line: str) -> str:
    line = TIMESTAMP.sub("", ANSI.sub("", line)).strip()
    return re.sub(r"\s+", " ", line)


def deprecations(log: Path) -> list[str]:
    seen: list[str] = []
    for raw in log.read_text(encoding="utf-8", errors="replace").splitlines():
        line = normalise(raw)
        if not line or not DEPRECATION.search(line):
            continue
        if any(marker in line for marker in BOILERPLATE):
            continue
        # Gradle's own logger appears in stack traces; a frame is not a finding.
        if STACK_FRAME.search(line):
            continue
        if line not in seen:
            seen.append(line)
    return seen


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: summarize_gradle_deprecations.py <gradle-log>", file=sys.stderr)
        return 2

    log = Path(sys.argv[1])
    if not log.is_file():
        lines = ["### Gradle deprecations", "", "Gradle log was not produced."]
    else:
        found = deprecations(log)
        lines = ["### Gradle deprecations", ""]
        if not found:
            lines.append("No deprecation warnings reported.")
        else:
            lines.append(f"**{len(found)}** distinct deprecation warning(s):")
            lines.append("")
            lines += [f"{index}. `{text}`" for index, text in enumerate(found[:MAX_LISTED], 1)]
            if len(found) > MAX_LISTED:
                lines.append("")
                lines.append(f"…and {len(found) - MAX_LISTED} more (see the build-reports artifact).")

    report = "\n".join(lines) + "\n"
    print(report)
    with SUMMARY_FILE.open("a", encoding="utf-8") as handle:
        handle.write(report)
    return 0


if __name__ == "__main__":
    sys.exit(main())
