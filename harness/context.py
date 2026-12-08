"""Print at most 10 lines of context at session start."""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.stderr.reconfigure(encoding="utf-8", errors="replace")

from lib.git_state import fingerprint  # noqa: E402
from lib.task import changed_files, load_task  # noqa: E402


def main() -> int:
    task = load_task()
    if not task:
        print("HARNESS no active task. Create docs/tasks/active.yaml before editing code.")
        return 0
    changed = changed_files()
    latest = ROOT / ".harness" / "latest.json"
    evidence = "missing"
    if latest.exists():
        try:
            data = json.loads(latest.read_text(encoding="utf-8"))
            evidence = "fresh" if data.get("fingerprint") == fingerprint() else "stale"
        except (OSError, json.JSONDecodeError):
            evidence = "unreadable"
    print(f"TASK {task.get('id')} | risk={task.get('risk')} | {task.get('title')}")
    print(f"GOAL {task.get('goal')}")
    print(f"CONTRACT {task.get('contract_impact')} | review={task.get('review')}")
    print(f"SCOPE {len(task.get('allowed_paths', []))} paths | changed={len(changed)} files")
    print(f"EVIDENCE {evidence} | run python harness/verify.py before finishing")
    print("SKILL backend-slice for Java work; contract-sync for API; verify-release before delivery")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
