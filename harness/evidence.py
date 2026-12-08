"""Stop gate: require fresh evidence for the current worktree."""
from __future__ import annotations

import json
import sys
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.stderr.reconfigure(encoding="utf-8", errors="replace")

from lib.git_state import fingerprint  # noqa: E402
from lib.task import changed_files, has_code_changes, load_task  # noqa: E402


def main() -> int:
    try:
        payload = json.load(sys.stdin)
    except json.JSONDecodeError:
        payload = {}
    stop_active = bool(payload.get("stop_hook_active"))
    task = load_task()
    if not task:
        print("[HARNESS BLOCK] no active task card", file=sys.stderr)
        return 2 if not stop_active else 0

    latest = ROOT / ".harness" / "latest.json"
    reason = None
    if not latest.exists():
        reason = "没有验证证据"
    else:
        try:
            evidence = json.loads(latest.read_text(encoding="utf-8"))
        except (OSError, json.JSONDecodeError):
            reason = "证据文件不可读"
            evidence = {}
        if reason is None:
            if evidence.get("task") != task.get("id"):
                reason = "证据属于另一个任务"
            elif evidence.get("fingerprint") != fingerprint():
                reason = "工作区已变化，证据过期"
            elif evidence.get("tests", {}).get("failures", 0) or evidence.get("tests", {}).get("errors", 0):
                reason = "测试有失败"
            elif has_code_changes(changed_files()) and evidence.get("tests", {}).get("run", 0) == 0:
                reason = "代码有改动但没有测试执行记录"

    if reason is None:
        print(f"[HARNESS OK] evidence fresh for {task.get('id')}")
        return 0

    if stop_active:
        marker = ROOT / ".harness" / "UNVERIFIED"
        marker.parent.mkdir(parents=True, exist_ok=True)
        marker.write_text(
            f"{datetime.now(timezone.utc).isoformat()} {task.get('id')} {reason}\n",
            encoding="utf-8",
        )
        print(f"[HARNESS WARN] {reason}; wrote .harness/UNVERIFIED and allowed stop to avoid a loop.",
              file=sys.stderr)
        return 0

    print(f"[HARNESS BLOCK] {reason}. Run: python harness/verify.py", file=sys.stderr)
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
