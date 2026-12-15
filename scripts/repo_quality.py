#!/usr/bin/env python3
"""Repository quality gate.

Checks that keep the project healthy without compiling it: configuration files
must parse, source packages must match their directory, documentation links must
resolve, and build outputs must stay out of version control.
"""

from __future__ import annotations

import json
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SUMMARY_FILE = Path(os.environ.get("GITHUB_STEP_SUMMARY", "/dev/stdout"))

SKIP_DIRS = {".git", "build", ".gradle", ".idea", "node_modules", "assets", "screenshots",
             "screenshots_game_engine", "atualizacao_game_engine_2d", "tools"}

CONFLICT_MARKERS = re.compile(r"^(<<<<<<< |>>>>>>> |=======$)", re.MULTILINE)
PACKAGE_PATTERN = re.compile(r"^\s*package\s+([\w.]+)\s*;?\s*$", re.MULTILINE)
BOLD_OPENER = re.compile(r"(?<![\s*])\*\*(\[|`|\*)")


def tracked_files(suffixes: tuple[str, ...]) -> list[Path]:
    found: list[Path] = []
    for directory, dirnames, filenames in os.walk(ROOT):
        dirnames[:] = [name for name in dirnames if name not in SKIP_DIRS]
        for filename in filenames:
            if filename.endswith(suffixes):
                found.append(Path(directory) / filename)
    return found


def strict_yaml_loader():
    """PyYAML keeps the last of two identical keys; GitHub rejects the whole file.

    A workflow that parses locally but carries a duplicate key is never executed,
    so the check has to be as strict as the platform.
    """
    import yaml

    class StrictLoader(yaml.SafeLoader):
        pass

    def construct_mapping(loader, node, deep=False):
        mapping = {}
        for key_node, value_node in node.value:
            key = loader.construct_object(key_node, deep=deep)
            if key in mapping:
                raise yaml.constructor.ConstructorError(
                    None,
                    None,
                    f"duplicate key {key!r} at line {key_node.start_mark.line + 1}",
                    key_node.start_mark,
                )
            mapping[key] = loader.construct_object(value_node, deep=deep)
        return mapping

    StrictLoader.add_constructor(yaml.resolver.BaseResolver.DEFAULT_MAPPING_TAG, construct_mapping)
    return StrictLoader


def check_yaml(problems: list[str]) -> int:
    try:
        import yaml
    except ImportError:  # pragma: no cover - the workflow installs PyYAML
        problems.append("PyYAML is not installed, cannot validate YAML files")
        return 0

    loader = strict_yaml_loader()
    checked = 0
    for file in tracked_files((".yml", ".yaml")):
        checked += 1
        try:
            yaml.load(file.read_text(encoding="utf-8"), Loader=loader)
        except yaml.YAMLError as error:
            problems.append(f"invalid YAML in {file.relative_to(ROOT)}: {error}")
    return checked


def check_json(problems: list[str]) -> int:
    checked = 0
    for file in tracked_files((".json",)):
        checked += 1
        try:
            json.loads(file.read_text(encoding="utf-8"))
        except json.JSONDecodeError as error:
            problems.append(f"invalid JSON in {file.relative_to(ROOT)}: {error}")
    return checked


def check_conflict_markers(problems: list[str]) -> int:
    checked = 0
    for file in tracked_files((".java", ".kt", ".xml", ".gradle", ".md", ".py", ".yml", ".yaml", ".toml")):
        checked += 1
        try:
            text = file.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue
        if CONFLICT_MARKERS.search(text):
            problems.append(f"merge conflict marker in {file.relative_to(ROOT)}")
    return checked


def check_packages(problems: list[str]) -> int:
    checked = 0
    for file in tracked_files((".java", ".kt")):
        parts = file.relative_to(ROOT).parts
        if "java" not in parts and "kotlin" not in parts:
            continue
        anchor = parts.index("java") if "java" in parts else parts.index("kotlin")
        expected = ".".join(parts[anchor + 1:-1])
        if not expected:
            continue
        checked += 1
        match = PACKAGE_PATTERN.search(file.read_text(encoding="utf-8", errors="ignore"))
        if match is None:
            problems.append(f"{file.relative_to(ROOT)} has no package declaration")
        elif match.group(1) != expected:
            problems.append(
                f"{file.relative_to(ROOT)} declares package {match.group(1)} but lives in {expected}"
            )
    return checked


def check_readme_links(problems: list[str]) -> int:
    readme = ROOT / "README.md"
    if not readme.is_file():
        problems.append("README.md is missing")
        return 0

    text = readme.read_text(encoding="utf-8")
    checked = 0
    targets = re.findall(r"!\[[^\]]*\]\(([^)\s]+)\)", text)
    targets += re.findall(r"(?<!!)\[[^\]]*\]\(([^)\s)]+)\)", text)
    for target in targets:
        if target.startswith(("http://", "https://", "mailto:", "#")):
            continue
        path = target.split("#", 1)[0]
        if not path:
            continue
        checked += 1
        if not (ROOT / path).exists():
            problems.append(f"README.md links to missing path: {target}")
    return checked


def check_markdown_emphasis(problems: list[str]) -> int:
    """Flag bold markers that CommonMark will not render.

    Arabic prose puts a letter straight before the marker ("و**[…]**"), and a `**`
    followed by `[` only opens emphasis when a space or punctuation precedes it.
    GitHub then shows the asterisks literally, which is invisible to every other
    check because the file is valid Markdown.
    """
    checked = 0
    documents = [ROOT / name for name in ("README.md", "CONTRIBUTING.md", "SECURITY.md", "CODE_OF_CONDUCT.md")]
    documents += sorted((ROOT / "docs").glob("*.md"))
    for document in documents:
        if not document.is_file():
            continue
        in_fence = False
        for number, line in enumerate(document.read_text(encoding="utf-8").splitlines(), 1):
            if line.lstrip().startswith("```"):
                in_fence = not in_fence
                continue
            if in_fence:
                continue
            checked += 1
            if BOLD_OPENER.search(line):
                problems.append(
                    f"{document.relative_to(ROOT)}:{number} has a ** that cannot open emphasis "
                    "(add a space before it)"
                )
    return checked


def check_no_build_outputs(problems: list[str]) -> int:
    checked = 0
    for relative in ("app/build", "build", ".gradle", ".idea", "local.properties"):
        if (ROOT / relative).exists():
            problems.append(f"build output present in the working tree: {relative}")
        checked += 1

    for pattern in ("*.apk", "*.aar", "*.ap_"):
        for path in ROOT.glob(pattern):
            problems.append(f"packaged binary committed: {path.name}")
            checked += 1
    return checked


FORM_ITEM_TYPES = {"markdown", "input", "textarea", "dropdown", "checkboxes"}


def check_issue_templates(problems: list[str]) -> int:
    """GitHub silently hides an issue form whose schema is wrong, so validate it here."""
    directory = ROOT / ".github/ISSUE_TEMPLATE"
    if not directory.is_dir():
        problems.append(".github/ISSUE_TEMPLATE is missing")
        return 0
    try:
        import yaml
    except ImportError:  # pragma: no cover - the workflow installs PyYAML
        problems.append("PyYAML is not installed, cannot validate issue templates")
        return 0

    checked = 0
    for file in sorted(directory.glob("*.yml")):
        checked += 1
        try:
            data = yaml.safe_load(file.read_text(encoding="utf-8"))
        except yaml.YAMLError as error:
            problems.append(f"{file.name} is not valid YAML: {error}")
            continue
        if not isinstance(data, dict):
            problems.append(f"{file.name} is not a mapping")
            continue

        if file.name == "config.yml":
            for link in data.get("contact_links") or []:
                missing = [key for key in ("name", "url", "about") if key not in link]
                if missing:
                    problems.append(f"{file.name} contact link is missing {', '.join(missing)}")
            continue

        for key in ("name", "description", "body"):
            if key not in data:
                problems.append(f"{file.name} has no {key}")
        for index, item in enumerate(data.get("body") or []):
            kind = item.get("type")
            if kind not in FORM_ITEM_TYPES:
                problems.append(f"{file.name} body[{index}] has unsupported type {kind!r}")
            attributes = item.get("attributes") or {}
            if kind != "markdown" and not attributes.get("label"):
                problems.append(f"{file.name} body[{index}] has no label")
            if kind != "markdown" and not item.get("id"):
                problems.append(f"{file.name} body[{index}] has no id")
    return checked


def check_workflows(problems: list[str]) -> int:
    directory = ROOT / ".github/workflows"
    if not directory.is_dir():
        problems.append(".github/workflows is missing")
        return 0

    checked = 0
    for file in sorted(directory.glob("*.yml")):
        checked += 1
        text = file.read_text(encoding="utf-8")
        if "permissions:" not in text:
            problems.append(f"{file.name} does not declare explicit permissions")
        if "runs-on:" not in text:
            problems.append(f"{file.name} has no runs-on")
    return checked


def main() -> int:
    problems: list[str] = []
    stats = {
        "YAML files": check_yaml(problems),
        "JSON files": check_json(problems),
        "source files scanned": check_conflict_markers(problems),
        "packages verified": check_packages(problems),
        "README links verified": check_readme_links(problems),
        "Markdown lines scanned": check_markdown_emphasis(problems),
        "repository files scanned": check_no_build_outputs(problems),
        "workflows validated": check_workflows(problems),
        "issue templates validated": check_issue_templates(problems),
    }

    lines = ["### Code quality", "", "| Check | Count |", "| --- | --- |"]
    lines += [f"| {name} | {count} |" for name, count in stats.items()]

    if problems:
        lines += ["", f"#### Problems ({len(problems)})", ""]
        lines += [f"- {problem}" for problem in problems[:50]]

    output = "\n".join(lines) + "\n"
    print(output)
    with SUMMARY_FILE.open("a", encoding="utf-8") as handle:
        handle.write(output)

    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
