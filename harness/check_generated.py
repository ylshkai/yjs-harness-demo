"""Fail if the committed generated TS clients are stale relative to the specs."""
from __future__ import annotations

import os
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.stderr.reconfigure(encoding="utf-8", errors="replace")


def node() -> str:
    explicit = os.environ.get("NODE_CMD")
    if explicit:
        return explicit
    found = shutil.which("node")
    if not found:
        raise SystemExit("node not found; set NODE_CMD")
    return found


def pnpm_command() -> list[str]:
    pnpm_js = os.environ.get("PNPM_JS")
    if pnpm_js:
        return [node(), pnpm_js]
    found = shutil.which("pnpm")
    if found:
        return [found]
    raise SystemExit("pnpm not found; install pnpm or set PNPM_JS")


def main() -> int:
    env = os.environ.copy()
    env["PATH"] = str(Path(node()).parent) + os.pathsep + env.get("PATH", "")
    result = subprocess.run(
        [*pnpm_command(), "-C", "web", "contract:gen"],
        cwd=ROOT, capture_output=True, text=True, encoding="utf-8", errors="replace", env=env
    )
    if result.returncode != 0:
        print(result.stdout[-2000:])
        print(result.stderr[-3000:], file=sys.stderr)
        return 1
    diff = subprocess.run(
        ["git", "diff", "--exit-code", "--", "web/src/api"],
        cwd=ROOT, capture_output=True, text=True, encoding="utf-8", errors="replace"
    )
    if diff.returncode != 0:
        print("[generated-check] generated clients were stale and have been refreshed.", file=sys.stderr)
        print("Review/commit web/src/api/*.generated.ts, then rerun verify.", file=sys.stderr)
        print(diff.stdout[-3000:], file=sys.stderr)
        return 1
    print("[generated-check] OK generated clients match specs")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
