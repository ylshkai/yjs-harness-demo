# 5 分钟演示脚本

> 目标：让评审看到“这不是文档，是能拦住的流水线”。
> 前提：两个服务已启动，`python harness/verify.py` 已通过。

## 0:00–0:40 问题

“AI 写 Java，问题不是不会写，而是：不了解项目、范围失控、规范漂移、假装验证过、前端最后才知道契约变了。
提示词解决不了确定性问题，所以我把约束做成任务卡 + 契约 + 三道闸门。”

## 0:40–1:20 一页规则 + 三个 Skill

打开：

- `AGENTS.md`（一页）
- `.claude/skills/`（3 个）
- `harness/`（3 个 Claude 入口 + verify）

一句话：

> Agents 管分工，Skills 管规范，Hooks 管验证；规则只有一份。

## 1:20–2:10 任务卡 + 上下文

```bash
python harness/context.py
```

展示：

- 当前任务 `IOV-103`，risk M，contract additive；
- 4 条 allowed_paths；
- evidence 状态。

说明：任务卡同时是范围、上下文、并行分区和审计记录；Agent 不能改它给自己扩权。

## 2:10–3:10 真实业务 + 幂等

```bash
curl -X PUT http://localhost:8080/api/v1/vehicles/VIN-DEMO-0001/terminal \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-bind-1" \
  -d '{"terminalCode":"T-1001"}'

# 同一 key 再发一次：返回首次结果，终端不会重复操作
curl -X PUT http://localhost:8080/api/v1/vehicles/VIN-DEMO-0001/terminal \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-bind-1" \
  -d '{"terminalCode":"T-1001"}'

curl http://localhost:8081/api/v1/terminals/T-1001
```

讲：状态机、条件更新、远程调用在事务外、requestId 幂等。

## 3:10–3:50 失败演示 1：Scope 闸门

```bash
echo '{"tool_name":"Write","tool_input":{"file_path":"pom.xml"}}' | python harness/guard.py
echo "EXIT=$?"
```

预期：`exit 2`，提示依赖变更未授权。
再演示允许路径：

```bash
echo '{"tool_name":"Write","tool_input":{"file_path":"services/vehicle-service/src/main/java/com/sealevel/iov/vehicle/api/VehicleView.java"}}' | python harness/guard.py
echo "EXIT=$?"
```

预期：`exit 0`。

## 3:50–4:20 失败演示 2：Evidence 闸门

先确认有证据，再制造一个“没验证就结束”：

```powershell
# 备份并移走证据（仅演示）
Move-Item .harness/latest.json .harness/latest.json.bak
echo '{}' | python harness/evidence.py
echo "EXIT=$?"
Move-Item .harness/latest.json.bak .harness/latest.json
```

预期：`exit 2`，提示运行 `python harness/verify.py`。

## 4:20–4:50 失败演示 3：契约漂移

改 spec 字段（不改 Java 实现；演示后恢复）：

```powershell
Copy-Item contracts/openapi/vehicle.v1.yaml contracts/openapi/vehicle.v1.yaml.bak
(Get-Content contracts/openapi/vehicle.v1.yaml) -replace 'terminalCode:','terminalNo:' |
  Set-Content contracts/openapi/vehicle.v1.yaml
mvnw.cmd -q -pl services/vehicle-service -am test "-Dtest=VehicleContractAlignmentTest" "-Dsurefire.failIfNoSpecifiedTests=false"
echo "EXIT=$?"
Move-Item -Force contracts/openapi/vehicle.v1.yaml.bak contracts/openapi/vehicle.v1.yaml
```

预期：契约对齐测试失败，因为生成 spec 的 Vehicle 字段和
`contracts/openapi/vehicle.v1.yaml` 不一致。
（如果改的是 DTO 而忘了改 spec，同样的 schema 对齐断言会失败；前提是代码能编译。）

## 4:50–5:00 失败演示 4：前端消费者

```bash
# 改 spec 字段（演示后 git checkout）
pnpm -C web contract:gen
pnpm -C web typecheck
```

如果把 `terminalCode` 改成 `terminalNo`，`web/src/contract-smoke.ts` 会 typecheck 失败。
（更安全的演示：只在临时分支做，演示后 `git checkout -- contracts web/src/api`。）

## 收尾

> “这套东西的价值不是提示词更长，而是让 AI 的产出从‘看起来对’变成
> 有边界、有契约、有证据的对。规则一页、契约两份、闸门三道。”

## 预期提问

| 问题 | 回答 |
|---|---|
| 这不就是 lint？ | lint 只查代码形态；这里还有任务范围、契约对齐、消费者 typecheck、证据指纹 |
| 为什么不多用 Agent？ | 小任务固定成本 > 收益；M 自审，L 才独立评审 |
| 怎么防 AI 改 hook？ | 受保护路径 + 任务卡人工确认 + CI 重新生成证据 |
| Codex 没 hook 怎么办？ | 以 git hook + CI 为最终闸门；不宣称等价 |
| 怎么证明真实执行？ | evidence 指纹 + Surefire XML 计数，不解析聊天记录 |
