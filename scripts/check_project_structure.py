#!/usr/bin/env python3
"""Fail fast when the repository is missing files the Android build depends on.

This runs before the Gradle jobs so a broken checkout reports a clear message
instead of a Gradle stack trace.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

REQUIRED_FILES = [
    "settings.gradle",
    "build.gradle",
    "gradle.properties",
    "gradlew",
    "gradlew.bat",
    "gradle/wrapper/gradle-wrapper.properties",
    "gradle/wrapper/gradle-wrapper.jar",
    "gradle/libs.versions.toml",
    "gradle/unity-protobuf.gradle",
    "app/build.gradle",
    "app/proguard-rules.pro",
    "app/lint.xml",
    "app/src/main/AndroidManifest.xml",
    "public-stable-ids.txt",
    "LICENSE.md",
    "README.md",
]

REQUIRED_DIRS = [
    "app/src/main/java",
    "app/src/main/res",
    "app/src/test/java",
    ".github/workflows",
]


def fail(messages: list[str]) -> int:
    print("Project structure check failed:\n")
    for message in messages:
        print(f" - {message}")
    return 1


def main() -> int:
    problems: list[str] = []

    for name in REQUIRED_FILES:
        if not (ROOT / name).is_file():
            problems.append(f"missing file: {name}")

    for name in REQUIRED_DIRS:
        if not (ROOT / name).is_dir():
            problems.append(f"missing directory: {name}")

    if problems:
        return fail(problems)

    settings = (ROOT / "settings.gradle").read_text(encoding="utf-8")
    if ":app" not in settings:
        problems.append("settings.gradle does not include the :app module")

    wrapper = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text(encoding="utf-8")
    if "distributionUrl" not in wrapper:
        problems.append("gradle-wrapper.properties has no distributionUrl")

    app_gradle = (ROOT / "app/build.gradle").read_text(encoding="utf-8")
    for key in ("applicationId", "namespace", "compileSdk", "minSdk", "targetSdk"):
        if not re.search(rf"\b{key}\b", app_gradle):
            problems.append(f"app/build.gradle does not declare {key}")

    manifest = (ROOT / "app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
    if "<manifest" not in manifest:
        problems.append("AndroidManifest.xml is not a manifest document")

    if not any((ROOT / "app/src/test/java").rglob("*Test.java")):
        problems.append("no JVM unit tests found under app/src/test/java")

    if problems:
        return fail(problems)

    print("Project structure OK:")
    print(f" - {len(REQUIRED_FILES)} required files present")
    print(f" - {len(REQUIRED_DIRS)} required directories present")
    print(" - :app module wired in settings.gradle")
    return 0


if __name__ == "__main__":
    sys.exit(main())
