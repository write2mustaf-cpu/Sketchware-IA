#!/usr/bin/env python3
"""Guard the identity of the built APK.

The project must keep building an app whose package is ``pro.sketchware`` with
the SDK levels declared in ``app/build.gradle``. A rename, a stray
``applicationIdSuffix`` or a version bump that only lands in one place would
otherwise ship silently, so the CI build fails when the produced APK disagrees
with the source.
"""

from __future__ import annotations

import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

APK = Path(sys.argv[1] if len(sys.argv) > 1 else "app/build/outputs/apk/debug/app-debug.apk")
GRADLE = Path("app/build.gradle")
SUMMARY_FILE = os.environ.get("GITHUB_STEP_SUMMARY")


def emit(text: str) -> None:
    print(text)
    if SUMMARY_FILE:
        Path(SUMMARY_FILE).open("a", encoding="utf-8").write(text)


def gradle_expectations() -> dict[str, str]:
    text = GRADLE.read_text(encoding="utf-8")
    patterns = {
        "package": r'applicationId\s*=?\s*"([^"]+)"',
        "minSdk": r"minSdk\s*=?\s*(\d+)",
        "targetSdk": r"targetSdk\s*=?\s*(\d+)",
        "versionName": r'versionName\s*=?\s*"([^"]+)"',
    }
    values = {}
    for key, pattern in patterns.items():
        match = re.search(pattern, text)
        if match:
            values[key] = match.group(1)
    return values


def find_tool(name: str) -> Path | None:
    roots = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")]
    candidates: list[Path] = []
    for root in filter(None, roots):
        build_tools = Path(root) / "build-tools"
        if build_tools.is_dir():
            candidates += [path / name for path in build_tools.iterdir() if (path / name).is_file()]
    candidates.sort(key=lambda path: path.parent.name, reverse=True)
    if candidates:
        return candidates[0]
    found = shutil.which(name)
    return Path(found) if found else None


def parse_badging(output: str) -> dict[str, str]:
    values: dict[str, str] = {}
    for line in output.splitlines():
        if line.startswith("package:"):
            name = re.search(r"name='([^']*)'", line)
            version = re.search(r"versionName='([^']*)'", line)
            if name:
                values["package"] = name.group(1)
            if version:
                values["versionName"] = version.group(1)
        elif line.startswith(("sdkVersion:", "minSdkVersion:")):
            values["minSdk"] = line.split(":", 1)[1].strip().strip("'")
        elif line.startswith("targetSdkVersion:"):
            values["targetSdk"] = line.split(":", 1)[1].strip().strip("'")
        elif line.startswith("native-code:"):
            values["abis"] = " ".join(re.findall(r"'([^']+)'", line))
    return values


def signature_state(apksigner: Path | None) -> str:
    if apksigner is None:
        return "unknown (apksigner not found)"
    result = subprocess.run(
        [str(apksigner), "verify", "--print-certs", str(APK)],
        capture_output=True,
        text=True,
    )
    if result.returncode != 0:
        return f"invalid ({result.stdout.strip() or result.stderr.strip()})"
    match = re.search(r"Signer #1 certificate DN: (.+)", result.stdout)
    return f"signed — {match.group(1).strip()}" if match else "signed"


def main() -> int:
    if not APK.is_file():
        emit(f"### APK identity\n\nThe APK was not produced: `{APK}`\n")
        return 1

    aapt2 = find_tool("aapt2")
    if aapt2 is None:
        emit("### APK identity\n\n`aapt2` was not found in the Android SDK; cannot verify the APK.\n")
        return 1

    badging = subprocess.run(
        [str(aapt2), "dump", "badging", str(APK)], capture_output=True, text=True
    )
    if badging.returncode != 0:
        emit(f"### APK identity\n\n`aapt2 dump badging` failed:\n\n```\n{badging.stderr.strip()}\n```\n")
        return 1

    actual = parse_badging(badging.stdout)
    expected = gradle_expectations()
    signed = signature_state(find_tool("apksigner"))
    signature_ok = signed.startswith("signed")

    checks = [
        ("package", expected.get("package"), actual.get("package")),
        ("minSdk", expected.get("minSdk"), actual.get("minSdk")),
        ("targetSdk", expected.get("targetSdk"), actual.get("targetSdk")),
        ("versionName", expected.get("versionName"), actual.get("versionName")),
    ]
    mismatches = [
        (label, want, got) for label, want, got in checks if want is not None and want != got
    ]
    problems = [f"{label} is {got!r} but app/build.gradle says {want!r}" for label, want, got in mismatches]
    if not signature_ok:
        problems.append(f"the APK does not carry a valid signature: {signed}")

    lines = [
        "### APK identity",
        "",
        f"`{APK}` · {APK.stat().st_size / (1024 * 1024):.1f} MiB",
        "",
        "| Field | Declared in app/build.gradle | Inside the APK |",
        "| --- | --- | --- |",
    ]
    lines += [
        f"| {label} | `{want}` | `{got}`{' ❌' if want is not None and want != got else ''} |"
        for label, want, got in checks
    ]
    lines += [
        "",
        f"- ABIs: `{actual.get('abis', 'none')}`",
        f"- Signature: {signed}{'' if signature_ok else ' ❌'}",
        "",
        "**Result:** " + ("failed" if problems else "the APK matches the source and is signed"),
    ]
    emit("\n".join(lines) + "\n")

    for problem in problems:
        print(f"::error title=APK verification::{problem}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
