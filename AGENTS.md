# AGENTS.md — iov-harness 工程契约（唯一常驻规则）

> 目标：让 AI 的改动**范围可控、契约不漂、结果可验**。
> 只写“会被违反且能被检查”的规则；细节按需加载 Skill，检查由 harness 执行。
> 业务背景：iov-cloud 的车辆/终端绑定域，最小化为 vehicle→terminal 两个 Spring Boot 服务。

## 0. 事实

- Java 17 / Spring Boot 3.4 / Maven Wrapper；模块：`platform-common`、`vehicle-service`(8080)、`terminal-service`(8081)。
- 包结构：`api`（Controller/DTO）→ `application`（用例/事务）→ `domain`（实体/枚举）→ `infra`（JPA/HTTP Client）。
- 契约唯一真源：`contracts/openapi/*.yaml`；示例：`contracts/examples/**`；错误码：`contracts/errors.yaml`。
- 统一响应：`ApiResponse<T>{code,message,data,traceId,timestamp}`；列表 `data` 是 `PageResponse`。
- 任务卡：`docs/tasks/active.yaml`；当前任务 ID 是 `IOV-102`。
- 命令：`python harness/verify.py`（全量）、`python harness/verify.py --changed`（本仓库同样跑全部模块）。

## 1. 八条红线

1. API 变更先改契约与 examples，再改实现；v1 内只做向后兼容的新增。
2. Controller 只做协议转换/校验/包装；不得注入 Repository、写业务分支、`try/catch` 拼错误。
3. Service 持有事务边界；**远程调用不得放在数据库事务内**。
4. Entity 不得出现在 HTTP 契约；对外一律 `api` 层 record/DTO。
5. 写接口必须支持 `Idempotency-Key`；状态流转必须条件更新，不能“先查后改”。
6. 时间用 `Instant`；禁止 `System.out`、空 catch、硬编码密钥。
7. 每个行为变更必须有测试；禁止 skip、空断言、`Thread.sleep`、删除失败用例。
8. 只在任务卡 `allowed_paths` 内改动；禁止顺手重构、升级依赖、改 `harness/**`/`.claude/**`/CI。

## 2. 任务协议

1. 读 `docs/tasks/active.yaml`。没有就停下来，请人创建；不要自己扩范围。
2. 写 ≤10 行计划：改哪些文件、契约 delta、5 个测试场景、最大风险。
3. 按垂直切片实现：一个用例的 Controller → Service → Repository → Test 完整走通。
4. 每个切片跑目标测试；结束前跑 `python harness/verify.py`，拿到 evidence 路径。
5. 交付只说证据：改动、契约影响、测试命令与通过数、evidence 路径、遗留风险。禁止“应该/大概/看起来”。

## 3. 按需加载

| 任务 | 读这个 |
|---|---|
| 加/改一个 Java 用例 | `.claude/skills/backend-slice/SKILL.md` |
| 改 API/DTO/错误码/字段 | `.claude/skills/contract-sync/SKILL.md` |
| 准备交付 / 测试失败 | `.claude/skills/verify-release/SKILL.md` |

## 4. 风险分级

| 级别 | 判定 | 流程 |
|---|---|---|
| S | ≤2 文件，无契约/数据/依赖变化 | 单 Agent；目标测试 + guard |
| M | 契约变更或 3+ 文件或数据变更 | 计划 + 全量 verify + 自审清单 |
| L | 跨服务一致性/迁移/新依赖/破坏性契约 | 1 页 ADR + 独立 Reviewer + 分阶段发布 |

## 5. 完成定义

- [ ] 契约、examples、实现三者一致；破坏性变更已走 v2/弃用流程
- [ ] `python harness/verify.py` 通过；`.harness/latest.json` 指纹与当前工作区一致
- [ ] 前端 `node web/node_modules/typescript/bin/tsc -p web/tsconfig.json` 通过
- [ ] 遗留风险明确，不含“应该没问题”

## 6. 工具适配

- Claude Code：`CLAUDE.md` 引用本文件；hooks 在 `.claude/settings.json`；skills 在 `.claude/skills/`。
- Codex：直接读本文件；无自动 Skill/Hook，按第 3 节手动读、结束前手动跑 `python harness/verify.py`；CI 是最终闸门。
- 正常契约变更按任务卡执行；不得为了“让检查通过”修改 harness/CI 或契约。需要改 harness 时单独开任务并人工审批。
