# iov-harness

> 以 **iov-cloud** 的车辆/终端绑定业务为背景，按“**双契约 + 三闸门 + 一页规则**”搭出的
> 可运行最小 Java 微服务仓库。
>
> 不是 iov-cloud 的生产代码，也不复制其框架；只复用真实业务语义：
> `VIN`、终端编码、`bindTerminal`/`unbindTerminal`、终端占用、绑定历史。

---

## 1. 这是什么

两个 Spring Boot 服务：

```text
vehicle-service (8080)                 terminal-service (8081)
  车辆查询 / 绑定 / 解绑  ───────────▶   终端占用 / 释放（按 requestId 幂等）
  幂等表 / 条件更新 / 绑定历史            终端库存 / 状态机 / 操作记录
             │
             └────────── contracts/openapi/*.yaml ◀── web/ 生成 TS 类型并 typecheck
```

一条真实的主线：

```text
UNBOUND ──bind──▶ BINDING ──remote bind──▶ BOUND
   ▲                  │                       │
   └──── 失败回滚 ─────┘                       │
                                              │
BOUND ──unbind──▶ UNBINDING ──remote release──▶ UNBOUND
   ▲                  │
   └──── 失败回滚 ─────┘
```

关键点：

- 远程调用**不在数据库事务内**。
- 写接口要求 `Idempotency-Key`；重复请求回放首次结果；处理中返回 409。
- 状态流转用 `UPDATE ... WHERE status = ?` 条件更新，不“先查后改”。
- 终端服务按 `requestId` 幂等；同 key 重试不会重复占用/释放。
- 金额规则保留 `BigDecimal` 红线（本切片没有金额字段）。

---

## 2. 5 分钟跑通

### 依赖

- JDK 17（已用 OpenJDK 17 验证）
- Maven 3.9.x（仓库带 `mvnw` / `mvnw.cmd`；也可用本机 Maven）
- Node 20+、pnpm（只有前端消费者需要）
- Python 3.10+、PyYAML（harness 脚本需要）

### 构建

```bash
# Windows
mvnw.cmd -q -DskipTests package

# macOS / Linux
./mvnw -q -DskipTests package
```

> 没有 Maven Wrapper 下载权限时，用本机 `mvn` 代替。
> 公司网络需要镜像时，在 `~/.m2/settings.xml` 配自己的 mirror；仓库不绑定私有源。

### 在 IntelliJ IDEA 里启动

本项目使用 Java 17。若 IDEA 报：

```text
java: -source 8 中不支持 记录
（请使用 -source 16 或更高版本以启用 记录）
```

说明 IDEA 的模块编译级别还是 8（不是代码问题）。按顺序处理：

1. `File → Project Structure → Project`：SDK 选 JDK 17，Language level 选 17。
2. Maven 工具窗口 → `Reload All Maven Projects`。  
   POM 已显式声明 `maven.compiler.source/target/release=17`，reload 后模块级别会更新。
3. `Settings → Build, Execution, Deployment → Compiler → Java Compiler`：  
   Project bytecode version 选 17；如果模块有覆盖，逐个改成 17。
4. 仍然不行：关闭 IDEA，删除 `.idea/`（已被 gitignore），重新 `Open` 根目录并导入 Maven 项目。
5. 最稳的验证方式：用终端 `mvnw.cmd -q test`，不依赖 IDEA 的构建配置。

### 启动两个服务

```bash
# 终端 1
java -jar services/terminal-service/target/terminal-service-1.0.0-SNAPSHOT.jar

# 终端 2
java -jar services/vehicle-service/target/vehicle-service-1.0.0-SNAPSHOT.jar
```

Windows PowerShell 也可以：

```powershell
Start-Process java -ArgumentList '-jar','services/terminal-service/target/terminal-service-1.0.0-SNAPSHOT.jar'
Start-Process java -ArgumentList '-jar','services/vehicle-service/target/vehicle-service-1.0.0-SNAPSHOT.jar'
```

健康检查：

```bash
curl http://localhost:8081/actuator/health
curl http://localhost:8080/actuator/health
```

Swagger：

- vehicle: <http://localhost:8080/swagger-ui.html>
- terminal: <http://localhost:8081/swagger-ui.html>

### 绑定 / 解绑

```bash
curl -X PUT http://localhost:8080/api/v1/vehicles/VIN-DEMO-0001/terminal \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-bind-1" \
  -d '{"terminalCode":"T-1001"}'

curl http://localhost:8080/api/v1/vehicles/VIN-DEMO-0001

curl -X DELETE http://localhost:8080/api/v1/vehicles/VIN-DEMO-0001/terminal \
  -H "Idempotency-Key: demo-unbind-1"
```

重复发送同一个 `Idempotency-Key`，会返回首次结果，不会重复操作终端。

种子数据：

| VIN | 服务状态 | 终端 |
|---|---|---|
| VIN-DEMO-0001 | HAS_OPENED | 未绑定（可演示绑定） |
| VIN-DEMO-0002 | NOT_OPEN | 未绑定 |
| VIN-DEMO-0003 | HAS_OPENED | T-1003（已绑定） |
| VIN-DEMO-0004 | SUSPENDED | 未绑定 |

终端：`T-1001`/`T-1002` 可用，`T-1003` 已绑定 `VIN-DEMO-0003`，`T-1004` 禁用。

---

## 3. Harness：三道闸门

```bash
# 全量：Maven 测试 + 契约 lint + 前端消费者 typecheck；写 evidence
python harness/verify.py

# 模块级（本仓库同样跑两个服务；小仓库不做过度的测试选择）
python harness/verify.py --changed

# 契约 lint
python harness/contract_lint.py

# 查看当前任务上下文
python harness/context.py
```

### 3.1 Scope 闸门

`.claude/settings.json` 在每次 `Edit|Write` 后调用 `harness/guard.py`：

- 没有 `docs/tasks/active.yaml` → 阻断。
- 写入不在 `allowed_paths` → 阻断。
- 写 `harness/**`、`.claude/**`、CI、任务卡 → 阻断（需 `allow_harness_change: true`）。
- 任务声明 `contract_impact: none` 却改 `contracts/**` → 阻断。
- 改 `pom.xml` / `web/package.json` 但未授权依赖变更 → 阻断。
- 手改 `web/src/api/*.generated.ts` → 阻断。

手动验证：

```bash
# 期望 exit 2
echo '{"tool_name":"Write","tool_input":{"file_path":"pom.xml"}}' | python harness/guard.py

# 期望 exit 0
echo '{"tool_name":"Write","tool_input":{"file_path":"services/vehicle-service/src/main/java/com/sealevel/iov/vehicle/api/VehicleView.java"}}' | python harness/guard.py
```

### 3.2 Quality 闸门

`harness/verify.py`：

1. `mvn test`（两个服务；Surefire XML 计数）。
2. `python harness/contract_lint.py`（operationId、200、Idempotency-Key、examples 存在且合法）。
3. `python harness/check_generated.py`（`contract:gen` 后生成的 TS 是否与 spec 一致）。
4. `node .../tsc -p web/tsconfig.json`（前端消费者类型检查）。
5. 密钥扫描（简单规则；CI 可替换为 gitleaks）。
6. 写 `.harness/latest.json` 与 `.harness/evidence/<task>/<fingerprint>.json`。

**工具缺失 = 失败**。不会因为 `mvn`/`tsc` 找不到就判绿。

### 3.3 Evidence 闸门

`harness/evidence.py` 在 Claude Code `Stop` 时执行：

- 没有证据 / 指纹不匹配 / 测试失败 / 代码改动但测试为 0 → `exit 2`。
- 第二次 Stop（`stop_hook_active=true`）为防死循环放行，但写 `.harness/UNVERIFIED`；
  CI/PR 应检查该标记。

手动验证：

```bash
echo '{}' | python harness/evidence.py; echo "EXIT=$?"
```

---

## 4. 双契约

### 4.1 任务卡

`docs/tasks/active.yaml` 定义：

- `risk`：S/M/L
- `allowed_paths`：写入白名单
- `must_touch`：必须一起改的文件
- `contract_impact`：`none | additive | breaking`
- `acceptance`：验收命令
- `allow_harness_change` / `allow_dependency_change`：默认 false

当前任务 `IOV-102` 是“车辆列表支持服务状态筛选”（additive，M 级）。

### 4.2 OpenAPI

- `contracts/openapi/vehicle.v1.yaml`
- `contracts/openapi/terminal.v1.yaml`
- `contracts/examples/**`：后端契约测试、Mock、前端类型检查共用
- `contracts/errors.yaml`：错误码目录，只增不改

前端：

```bash
pnpm -C web install
pnpm -C web contract:gen
pnpm -C web typecheck
pnpm -C web mock        # http://127.0.0.1:4010
```

如果后端把 `terminalCode` 改名/改类型，`web/src/contract-smoke.ts` 会 typecheck 失败。

---

## 5. 测试与质量

```bash
mvnw.cmd -q test          # 23 个测试
python harness/verify.py  # 同一批 + 契约 lint + 前端 typecheck
```

测试分层：

| 层 | 位置 | 覆盖 |
|---|---|---|
| 服务/状态机 | `VehicleBindingServiceTest` | 幂等、远端失败回滚、解绑历史、参数校验 |
| HTTP | `VehicleApiTest` | 绑定/回放/解绑、缺 header、非法筛选 |
| 终端幂等 | `TerminalBindingServiceTest` | 绑定/解绑幂等、禁用终端、requestId 复用 |
| 架构 | `ArchitectureTest` | api 不依赖 infra、domain 不依赖外层、事务位置 |
| 契约 | `*ContractAlignmentTest` | 生成 spec 与提交的 contract 的 operation/状态码对齐 |
| 消费者 | `web/src/contract-smoke.ts` | 生成 TS 类型的字段/可空性 |

> 说明：本环境 JDK 的 Mockito inline mock maker 需要 self-attach，受限环境下不可用；
> 测试使用手写 `FakeTerminalClient`，比 Mockito 更直观，也不依赖 agent attach。

---

## 6. 目录

```text
iov-harness/
├── AGENTS.md                     # 常驻规则（≤80 行）
├── CLAUDE.md                     # @AGENTS.md + Claude 适配
├── docs/tasks/active.yaml        # 任务卡
├── docs/adr/001-terminal-binding.md
├── docs/runbook.md
├── docs/demo-script.md
├── contracts/
│   ├── openapi/*.yaml
│   ├── examples/**
│   └── errors.yaml
├── services/vehicle-service
├── services/terminal-service
├── libs/platform-common          # ApiResponse / ErrorCode / TraceId
├── harness/                      # guard / verify / evidence / context / contract lint
├── .claude/                      # settings.json + 3 skills
├── web/                          # 生成 TS 类型 + contract smoke + mock
├── scripts/                      # 本地启动 / 冒烟脚本
└── .github/workflows/ci.yml
```

---

## 7. 设计取舍

| 取舍 | 选择 | 放弃 |
|---|---|---|
| 范围控制 | 任务卡 `allowed_paths` | 全局路径白名单 / 提示词自觉 |
| 架构检查 | ArchUnit | grep 包名 |
| 契约 | spec-as-code + 生成 client | 手写第二份 API 文档 |
| 完成证明 | 工作区指纹 + evidence | 解析聊天记录 |
| 复核 | 按风险分级 | 每个任务都多 Agent |
| 事务 | 本地事务 + 远程调用外置 + 幂等/补偿 | 假装分布式事务不存在 |

更完整的设计推导见 [`docs/design.md`](docs/design.md)（两页版）与 [`docs/adr/001-terminal-binding.md`](docs/adr/001-terminal-binding.md)。

---

## 8. 局限

- H2 + 同步 HTTP 是演示，不是生产最终一致；生产应使用 Outbox/Saga + 补偿任务。
- 契约对齐是结构子集比较，不是形式化证明；关键接口另加契约测试。
- Evidence 是本地文件，不是密码学签名；CI 重新生成 + 受保护路径 + 人工评审兜底。
- Codex 没有等价 hook：以 git hook + CI 为最终闸门，不宣称双工具完全等价。
- 简单密钥扫描只覆盖常见字面量，生产应接 gitleaks/secret manager。

---

## 9. 演示

见 [`docs/demo-script.md`](docs/demo-script.md)。5 分钟版本：

1. 展示一页 `AGENTS.md` + 3 个 Skill + 3 个闸门。
2. `python harness/context.py` 注入任务卡。
3. 绑定/解绑一次，展示幂等回放。
4. 故意改 `pom.xml` → guard `exit 2`。
5. 故意改 spec 字段 → 契约对齐测试失败。
6. 不跑 verify 直接结束 → evidence `exit 2`。
7. 改 `terminalCode` → 前端 typecheck 失败。
