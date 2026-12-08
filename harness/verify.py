"""Verify task contract and emit evidence. Never a green path when tools are missing."""
from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.stderr.reconfigure(encoding="utf-8", errors="replace")

from lib.git_state import contract_hash, fingerprint  # noqa: E402
from lib.task import changed_files, has_code_changes, load_task  # noqa: E402


def maven_command() -> list[str]:
    explicit = os.environ.get("MAVEN_CMD")
    if explicit:
        return [explicit]
    found = shutil.which("mvn")
    if found:
        return [found]
    if os.name == "nt":
        wrapper = ROOT / "mvnw.cmd"
        if wrapper.exists():
            return [str(wrapper)]
    wrapper = ROOT / "mvnw"
    if wrapper.exists():
        return [str(wrapper)]
    raise RuntimeError("mvn/mvnw not found. Install Maven or set MAVEN_CMD.")


def run(command: list[str], label: str) -> dict:
    print(f"[verify] {label}: {' '.join(command)}")
    started = time.time()
    result = subprocess.run(
        command, cwd=ROOT, capture_output=True, text=True,
        encoding="utf-8", errors="replace", check=False
    )
    duration = round(time.time() - started, 1)
    if result.returncode != 0:
        print(result.stdout[-4000:])
        print(result.stderr[-4000:], file=sys.stderr)
        raise RuntimeError(f"{label} failed with exit code {result.returncode}")
    return {
        "cmd": " ".join(command),
        "exit": result.returncode,
        "durationSec": duration,
    }


def run_optional_python(script: str, label: str) -> dict:
    return run([sys.executable, str(ROOT / "harness" / script)], label)


def surefire_totals() -> dict:
    totals = {"run": 0, "failures": 0, "errors": 0, "skipped": 0}
    for path in (ROOT / "services").glob("*/target/surefire-reports/TEST-*.xml"):
        try:
            root = ET.parse(path).getroot()
        except (ET.ParseError, OSError):
            continue
        totals["run"] += int(root.attrib.get("tests", 0))
        totals["failures"] += int(root.attrib.get("failures", 0))
        totals["errors"] += int(root.attrib.get("errors", 0))
        totals["skipped"] += int(root.attrib.get("skipped", 0))
    return totals


def scan_secrets(files: list[str]) -> None:
    pattern = re.compile(
        r"(password|secret|token|api[_-]?key)\s*[:=]\s*['\"][^'\"]{8,}['\"]",
        re.IGNORECASE,
    )
    allowed = ("application.yml", "application-test.yml", "README.md", ".md")
    hits = []
    for rel in files:
        if rel.endswith(allowed):
            continue
        path = ROOT / rel
        if not path.is_file() or path.stat().st_size > 512_000:
            continue
        try:
            text = path.read_text(encoding="utf-8", errors="replace")
        except OSError:
            continue
        for line_no, line in enumerate(text.splitlines(), 1):
            if pattern.search(line) and "example" not in line.lower():
                hits.append(f"{rel}:{line_no}")
    if hits:
        raise RuntimeError("possible hardcoded secret: " + ", ".join(hits))


def node_command() -> str:
    explicit = os.environ.get("NODE_CMD")
    if explicit:
        return explicit
    found = shutil.which("node")
    if not found:
        raise RuntimeError("node not found. Install Node or set NODE_CMD.")
    return found


def node_version() -> str:
    try:
        result = subprocess.run(
            [node_command(), "--version"], capture_output=True, text=True, check=False
        )
        return result.stdout.strip() or "unknown"
    except (RuntimeError, OSError):
        return "missing"


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--changed", action="store_true", help="module-level run; same modules in this small repo")
    args = parser.parse_args()

    task = load_task()
    if not task:
        print("[verify] no active task card", file=sys.stderr)
        return 1

    files = changed_files()
    touches_implementation = any(
        "/src/test/" not in path
        and not path.startswith(("docs/", "harness/", ".claude/", ".github/", ".githooks/"))
        for path in files
    )
    if files and touches_implementation and task.get("must_touch"):
        missing = [path for path in task["must_touch"] if path not in files]
        if missing:
            print("[verify] FAILED: must_touch files were not changed: " + ", ".join(missing),
                  file=sys.stderr)
            return 1

    commands = []
    try:
        mvn = maven_command()
        commands.append(run([*mvn, "-B", "-q", "test"], "maven test"))
        commands.append(run_optional_python("contract_lint.py", "contract lint"))
        commands.append(run_optional_python("check_generated.py", "generated client freshness"))

        tsc = ROOT / "web" / "node_modules" / "typescript" / "bin" / "tsc"
        if not tsc.exists():
            raise RuntimeError("web/node_modules/typescript not found; run pnpm -C web install")
        commands.append(run([node_command(), str(tsc), "-p", str(ROOT / "web" / "tsconfig.json")],
                            "frontend consumer typecheck"))

        scan_secrets(files)
    except (RuntimeError, OSError) as exc:
        print(f"[verify] FAILED: {exc}", file=sys.stderr)
        return 1

    totals = surefire_totals()
    if totals["run"] == 0:
        print("[verify] FAILED: no Surefire tests were executed", file=sys.stderr)
        return 1
    if totals["failures"] or totals["errors"]:
        print(f"[verify] FAILED: {totals}", file=sys.stderr)
        return 1

    task_id = str(task.get("id", "unknown"))
    fp = fingerprint()
    evidence = {
        "task": task_id,
        "fingerprint": fp,
        "generatedAt": datetime.now(timezone.utc).isoformat(),
        "mode": "changed" if args.changed else "full",
        "commands": commands,
        "tests": totals,
        "contract": {"specHash": contract_hash()},
        "changedFiles": files,
        "toolVersions": {
            "java": os.environ.get("JAVA_HOME", "unknown"),
            "node": node_version(),
        },
    }
    out_dir = ROOT / ".harness" / "evidence" / task_id
    out_dir.mkdir(parents=True, exist_ok=True)
    out_path = out_dir / f"{fp.replace(':', '-')}.json"
    out_path.write_text(json.dumps(evidence, ensure_ascii=False, indent=2), encoding="utf-8")
    latest = ROOT / ".harness" / "latest.json"
    latest.parent.mkdir(parents=True, exist_ok=True)
    latest.write_text(json.dumps(evidence, ensure_ascii=False, indent=2), encoding="utf-8")
    unverified = ROOT / ".harness" / "UNVERIFIED"
    if unverified.exists():
        unverified.unlink()

    print(f"[verify] OK task={task_id} tests={totals['run']} failures={totals['failures']} "
          f"fingerprint={fp[:19]}...")
    print(f"[verify] evidence={out_path.relative_to(ROOT).as_posix()}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
