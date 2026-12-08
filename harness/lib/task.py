"""Load the active task card and path rules."""
from __future__ import annotations

import fnmatch
import subprocess
from pathlib import Path
from typing import Any

import yaml

ROOT = Path(__file__).resolve().parents[2]
TASK_FILE = ROOT / "docs" / "tasks" / "active.yaml"


def repo_root() -> Path:
    return ROOT


def load_task() -> dict[str, Any] | None:
    if not TASK_FILE.exists():
        return None
    with TASK_FILE.open("r", encoding="utf-8") as handle:
        data = yaml.safe_load(handle) or {}
    if not isinstance(data, dict):
        raise ValueError("docs/tasks/active.yaml must be a mapping")
    return data


def normalize(path_text: str) -> str | None:
    if not path_text:
        return None
    path = Path(path_text)
    if not path.is_absolute():
        path = ROOT / path
    try:
        return path.resolve().relative_to(ROOT).as_posix()
    except ValueError:
        return None


def path_allowed(rel: str, patterns: list[str]) -> bool:
    for pattern in patterns:
        pattern = pattern.replace("\\", "/").lstrip("./")
        if pattern.endswith("/**"):
            prefix = pattern[:-3]
            if rel == prefix or rel.startswith(prefix + "/"):
                return True
        elif fnmatch.fnmatch(rel, pattern):
            return True
    return False


def protected_reason(rel: str) -> str | None:
    prefixes = (
        "harness/",
        ".claude/",
        ".githooks/",
        ".github/",
        "docs/tasks/",
    )
    if rel in {"AGENTS.md", "CLAUDE.md"}:
        return "harness/CI/AGENTS 是受保护路径"
    for prefix in prefixes:
        if rel.startswith(prefix):
            return f"{prefix} 是受保护路径"
    return None


def is_dependency_file(rel: str) -> bool:
    return rel in {"pom.xml", "web/package.json", "web/pnpm-lock.yaml"}


def is_generated(rel: str) -> bool:
    return rel.startswith("web/src/api/") and rel.endswith(".generated.ts")


def changed_files() -> list[str]:
    try:
        inside = subprocess.run(
            ["git", "rev-parse", "--is-inside-work-tree"],
            cwd=ROOT, capture_output=True, text=True, check=False
        )
        if inside.returncode != 0:
            return []
        diff = subprocess.run(
            ["git", "diff", "--name-only", "HEAD"],
            cwd=ROOT, capture_output=True, text=True, check=False
        )
        untracked = subprocess.run(
            ["git", "ls-files", "--others", "--exclude-standard"],
            cwd=ROOT, capture_output=True, text=True, check=False
        )
        names = set(filter(None, diff.stdout.splitlines()))
        names.update(filter(None, untracked.stdout.splitlines()))
        return sorted(names)
    except OSError:
        return []


def has_code_changes(files: list[str]) -> bool:
    code_suffixes = (".java", ".xml", ".yml", ".yaml", ".sql", ".ts", ".mjs", ".py")
    return any(path.endswith(code_suffixes) for path in files)
