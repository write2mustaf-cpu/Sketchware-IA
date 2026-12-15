#!/usr/bin/env python3
"""Summarise Android Lint XML output and fail on reported errors."""

from __future__ import annotations

import os
import sys
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

SUMMARY_FILE = Path(os.environ.get("GITHUB_STEP_SUMMARY", "/dev/stdout"))


def main() -> int:
    report = Path(sys.argv[1] if len(sys.argv) > 1 else "app/build/reports/lint-results-debug.xml")

    if not report.is_file():
        message = "### Android Lint\n\n_Lint report was not produced._\n"
        print(message)
        with SUMMARY_FILE.open("a", encoding="utf-8") as handle:
            handle.write(message)
        return 1

    root = ET.parse(report).getroot()
    issues = list(root.iter("issue"))
    severity = Counter(issue.get("severity", "Unknown") for issue in issues)
    by_id = Counter(issue.get("id", "Unknown") for issue in issues)

    lines = [
        "### Android Lint",
        "",
        f"- Total issues: **{len(issues)}**",
        f"- Errors: **{severity.get('Fatal', 0) + severity.get('Error', 0)}**",
        f"- Warnings: **{severity.get('Warning', 0)}**",
        f"- Informational: **{severity.get('Information', 0) + severity.get('Ignore', 0)}**",
    ]

    if by_id:
        lines += ["", "#### Most frequent issue ids", "", "| Issue | Count |", "| --- | --- |"]
        lines += [f"| `{issue_id}` | {count} |" for issue_id, count in by_id.most_common(10)]

    errors = [issue for issue in issues if issue.get("severity") in {"Fatal", "Error"}]
    if errors:
        lines += ["", "#### Errors", ""]
        for issue in errors[:20]:
            location = issue.find("location")
            where = ""
            if location is not None:
                where = f" ({location.get('file')}:{location.get('line')})"
            lines.append(f"- `{issue.get('id')}`: {issue.get('message')}{where}")

    output = "\n".join(lines) + "\n"
    print(output)
    with SUMMARY_FILE.open("a", encoding="utf-8") as handle:
        handle.write(output)

    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
