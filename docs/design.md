# 设计说明（2 页版）

> 给评审/面试官看的短版；完整工程细节见仓库 `README.md`、`docs/runbook.md` 与 `docs/adr/`。

## 1. 问题：AI 写 Java 的失败模式

| 失败模式 | 典型表现 | 光靠提示词为什么不行 |
|---|---|---|
| 不了解项目 | 改 Controller 不知道统一响应；重复造已有 Service | 上下文缺失，模型只能猜 |
| 范围失控 | 加一个接口顺手改 12 个文件、升依赖 | 模型没有“任务边界”概念 |
| 规范漂移 | 这次用 `@RestControllerAdvice`，下次 Controller 里 `try/catch` | 规则散落在多轮对话，没有强制点 |
| 假验证 | 说“测试应该过了”，实际没跑 | 模型倾向于输出“看起来完成” |
| 前后端断裂 | 字段改名，前端联调时才发现 | 没有契约消费者，靠通知不可靠 |

结论：**提示词解决“知不知道”，解决不了“做没做到”。**

## 2. 方案：双契约 + 三闸门 + 一页规则

```text
任务卡（范围/风险/验收/契约影响）
        │
        ▼
AGENTS.md（≤80 行）+ 1 个 Skill（按需）
        │
        ▼
垂直切片实现 ──[Scope]── 越界/受保护/生成文件 → exit 2
        │
        ▼
./harness/verify ──[Quality]── 编译/测试/ArchUnit/契约/示例
        │
        ▼
evidence（工作区指纹 + 测试计数）──[Evidence]── 过期/缺失 → exit 2
        │
        ▼
PR / CI ── 前端消费者 typecheck + 契约 diff
```

### 2.1 双契约

1. **任务卡** `docs/tasks/<id>.yaml`
   - `risk`、`allowed_paths`、`must_touch`、`contract_impact`、`acceptance`、`review`。
   - 同时解决：范围控制、上下文注入、并行分区、审计留痕。
   - 任务卡本身受保护；Agent 不能改范围给自己扩权。

2. **接口契约** `contracts/openapi/*.yaml`
   - 唯一真源；不再手写第二份 API 文档。
   - 示例 `contracts/examples/**` 同时给后端测试、Prism Mock、前端类型测试用。
   - 生成 TS client；后端仓库里跑消费者 typecheck，破坏性变更合并前就红。

### 2.2 三闸门

| 闸门 | 时机 | 检查 | 失败 |
|---|---|---|---|
| Scope | 每次写入 | 路径、受保护文件、契约开关、依赖开关、生成文件 | exit 2，回灌具体路径 |
| Quality | 切片/提交/CI | 编译、单测、切片、集成、ArchUnit、契约对齐、示例、密钥 | 非 0，不写证据 |
| Evidence | 结束前 | 当前工作区指纹是否有通过证据；代码改动是否有测试 | exit 2，给出重跑命令 |

**为什么 Quality 不挂在每次编辑上？**
一次 5–20 秒，编辑 20 次就是几分钟纯等待，Agent 会开始绕过。把它放在切片边界和交付边界。

### 2.3 一页规则 + 三个 Skill

- `AGENTS.md` ≤ 80 行：技术栈事实、8 条红线、任务协议、加载路由、风险分级、Done。
- 3 个 Skill，按需加载，每个 ≤ 100 行：
  - `backend-slice`：一个用例怎么落地（分层、事务、幂等、测试）。
  - `contract-sync`：spec 变更、生成 client、Mock、兼容规则。
  - `verify-release`：测试阶梯、失败处理、证据、发布检查。

## 3. 与两份样例的差异

| 维度 | 样例 A（极简） | 样例 B（重治理） | 本方案 |
|---|---|---|---|
| 常驻规则 | 38 行，只有角色表 | 226 行 | ≤ 80 行，含任务协议 |
| Hook | 脚本未接线；Maven 缺失即成功 | 真接线；但约 900 行 | 3 个 Claude 入口 + 1 个 verify；失败关闭 |
| 范围控制 | 无 | 全局路径白名单，等于没有 | 每任务任务卡 + 受保护路径 |
| 架构检查 | 无 | grep 分层/事务 | ArchUnit + 依赖方向 |
| 契约 | Swagger + Result | 324 行手写文档 + springdoc | spec-as-code + 生成 client + 消费者 CI |
| 证据 | 无 | 指纹戳 + 解析聊天记录 | 指纹 + 机器生成的 evidence |
| 评审 | 角色表 | 3 角色 + 调度降级 | 按风险分级；L 才独立评审 |
| 前端协作 | 看 Swagger | 手写 API 文档 + Mock Profile | spec 同源生成 client/Mock，破坏性变更 CI 拦 |

**本方案的核心判断：**
规则不是越多越好；能被机器确定执行的规则才有价值。把“范围”和“契约”前置，把“证据”后置，中间只留一页规则。

## 4. Java 落地

```text
order-platform/
├── contracts/openapi + examples + errors
├── services/order-service        # 下单、详情、列表、取消
├── services/inventory-service    # 预占、释放、库存查询
├── libs/platform-common          # ApiResponse, ErrorCode, TraceId
├── harness/                      # guard/verify/evidence
├── .claude/                      # settings + 3 skills
├── web/                          # 生成 client + Prism Mock + typecheck
└── docs/tasks + adr + runbook
```

业务主线：

- 下单：本地 `PENDING` + 幂等记录 → 事务外预占库存 → 条件更新 `CONFIRMED`。
- 取消：`CONFIRMED → CANCELLING` → 事务外释放 → `CANCELLED`；失败可重试。
- 幂等键 + 条件更新 + 并发测试；不把远程调用放进本地事务。
- 金额 `BigDecimal`，对外 string decimal；时间 `Instant`；错误码只增不改。

## 5. 怎么用

### 一次任务

```text
1. /task "增加订单详情接口"          → 任务卡
2. 确认 risk / allowed_paths / contract_impact / acceptance
3. Agent 先给 ≤10 行计划
4. 垂直切片实现，每片 verify --changed
5. 结束前 ./harness/verify           → evidence
6. 交付：改动 + 契约影响 + 测试计数 + evidence + 遗留风险
```

### 前后端

```bash
# 后端合并 spec 后
pnpm contract:gen
pnpm mock          # Prism，读同一份 spec
pnpm -C web typecheck
```

前端只需要 spec、Mock 命令、错误码、traceId 位置；不需要等后端部署。

### Claude Code / Codex

- Claude：`CLAUDE.md` 引用 `AGENTS.md`；hooks 在 `.claude/settings.json`；skills 在 `.claude/skills/`。
- Codex：自动读 `AGENTS.md`；无等价 hook 时手动读 Skill、结束前跑 `verify`；CI/git hook 是最终闸门。
- 不宣称双工具完全等价；差异写清楚。

## 6. 怎么证明

四个故意失败演示：

1. 改 `pom.xml` / `harness/**` → Scope 闸门 exit 2。
2. 改 DTO 不改 spec → 契约对齐测试失败。
3. 没跑 verify 就说完成 → Evidence 闸门 exit 2。
4. 把 `orderNo` 改名 → 前端消费者 typecheck 失败。

指标（跑 5 个任务后填真实数字）：

| 指标 | 目标 |
|---|---|
| S / M 任务 lead time | < 15 / < 60 min |
| Guard p95 | < 300 ms |
| 改动级 verify | < 60 s |
| 全量 verify | < 3 min |
| 首次 verify 通过率 | > 80% |
| 契约漂移 | 0 |
| 前端 Mock 启动 | < 10 min |

## 7. 边界

- H2 + 同步 HTTP 是演示，不是生产最终一致；生产用 Outbox/Saga，写在 L 级 ADR。
- 契约对齐是结构比较，不是形式化证明；关键 operation 另加契约测试。
- 证据是本地文件，不是密码学签名；CI 重新生成 + 受保护路径 + 人工评审兜底。
- Codex 没有等价 hook 时，约束弱于 Claude；以 CI 为最终闸门，不夸大。
- 任务卡需要人确认范围，多一步操作；用 `/task` 生成草稿、S 级一行卡来抵消。

## 8. 一句话

> 这套 harness 不追求“更长的提示词”，而是让 AI 的产出从“看起来对”变成
> **有边界、有契约、有证据的对**；规则一页、契约两份、闸门三道，小任务快，大任务稳。

