"""Scope gate for Claude Code PostToolUse(Edit|Write|MultiEdit)."""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))
sys.stdout.reconfigure(encoding="utf-8", errors="replace")
sys.stderr.reconfigure(encoding="utf-8", errors="replace")

from lib.task import (  # noqa: E402
    is_dependency_file,
    is_generated,
    load_task,
    normalize,
    path_allowed,
    protected_reason,
)


def block(message: str) -> None:
    print(f"[HARNESS BLOCK] {message}", file=sys.stderr)
    raise SystemExit(2)


def main() -> int:
    try:
        payload = json.load(sys.stdin)
    except json.JSONDecodeError:
        return 0
    tool_input = payload.get("tool_input") or {}
    raw_path = tool_input.get("file_path") or tool_input.get("path") or ""
    rel = normalize(raw_path)
    if rel is None:
        if raw_path:
            block(f"写入落在仓库外：{raw_path}")
        return 0

    task = load_task()
    if task is None:
        block("没有 docs/tasks/active.yaml；先创建任务卡，再改代码。")

    if is_generated(rel):
        block(f"{rel} 是生成文件；请运行 pnpm -C web contract:gen，不要手改。")

    reason = protected_reason(rel)
    if reason and not task.get("allow_harness_change", False):
        block(f"{reason}：{rel}。要改 harness/CI，单开任务并人工审批。")

    if rel.startswith("contracts/") and task.get("contract_impact", "none") == "none":
        block(f"{rel} 属于接口契约，但任务声明 contract_impact=none。")

    if is_dependency_file(rel) and not task.get("allow_dependency_change", False):
        block(f"{rel} 是依赖/构建文件；任务未授权依赖变更（allow_dependency_change=false）。")

    if not path_allowed(rel, list(task.get("allowed_paths", []))):
        block(f"{rel} 不在任务卡 allowed_paths 内；请缩小改动，或由人更新任务卡。")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
