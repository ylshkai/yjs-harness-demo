"""Deterministic worktree fingerprint used by the evidence gate."""
from __future__ import annotations

import hashlib
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def _git(*args: str) -> bytes:
    result = subprocess.run(
        ["git", *args], cwd=ROOT, capture_output=True, check=False
    )
    return result.stdout if result.returncode == 0 else b""


def fingerprint() -> str:
    digest = hashlib.sha256()
    # Bind evidence to the committed baseline as well as the working tree.
    digest.update(_git("rev-parse", "HEAD"))
    digest.update(_git("diff", "HEAD", "--binary"))
    digest.update(_git("diff", "--cached", "--binary"))
    untracked = _git("ls-files", "--others", "--exclude-standard").decode(
        "utf-8", errors="replace"
    )
    for raw in sorted(filter(None, untracked.splitlines())):
        path = ROOT / raw
        if not path.is_file():
            continue
        digest.update(raw.encode("utf-8"))
        try:
            digest.update(path.read_bytes())
        except OSError:
            digest.update(b"<unreadable>")
    return "sha256:" + digest.hexdigest()


def contract_hash() -> str:
    digest = hashlib.sha256()
    files = sorted((ROOT / "contracts").rglob("*.yaml")) + sorted(
        (ROOT / "contracts").rglob("*.json")
    )
    for path in files:
        digest.update(path.relative_to(ROOT).as_posix().encode("utf-8"))
        digest.update(path.read_bytes())
    return "sha256:" + digest.hexdigest()
