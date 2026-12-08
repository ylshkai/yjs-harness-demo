# CLAUDE.md — Claude Code 适配层

@AGENTS.md

## Claude Code 专属路径

- Skills：`.claude/skills/*/SKILL.md`（由 `AGENTS.md` 的加载路由按需读取）
- Hooks：`.claude/settings.json`（SessionStart / PostToolUse / Stop）
- 任务卡：`docs/tasks/active.yaml`
- 交付前：`python harness/verify.py`，并确认 `.harness/latest.json` 指纹匹配

> 不要在本文件重复 AGENTS.md 的规则；规则只维护一份，避免漂移。
