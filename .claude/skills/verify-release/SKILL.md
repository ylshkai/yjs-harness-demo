---
name: verify-release
description: 交付前选择测试、读取失败、生成证据并做发布检查。当准备说“完成”、测试失败/不稳定、或判断测试是否足够时加载。
---

# verify-release

## 何时加载

- 准备说“完成/可以交付”
- 测试失败、偶发失败、不确定测够没
- 需要写发布/回滚说明

## 测试阶梯

1. 单元/服务：状态机、幂等分支、远端失败。
2. 集成：`@SpringBootTest` + H2，事务/条件更新/Repository。
3. 契约：Springdoc 生成 spec 与 `contracts/openapi` 对齐；examples 可解析。
4. 架构：ArchUnit 检查分层、依赖方向、`@Transactional` 位置。
5. 消费者：`web/src/contract-smoke.ts` 对生成类型做 typecheck。
6. HTTP：`@SpringBootTest(webEnvironment=RANDOM_PORT)` + `TestRestTemplate`（可补）。

## 命令

```bash
python harness/verify.py --changed
python harness/verify.py
python harness/contract_lint.py
node web/node_modules/typescript/bin/tsc -p web/tsconfig.json
```

禁止：`-DskipTests` 交付；测试失败后只重跑单个用例直到绿；改 CI 让检查通过。

## 失败处理

1. 读第一个失败，不读最后一行。
2. 复现：同命令、同输入；确认是代码/测试/环境。
3. 一次只改一个假设；连续 2 次同一处失败 → 停手，回到契约/设计。
4. 禁止：删测试、放宽断言、加 `Thread.sleep`、`@Disabled`、改 CI。
5. 环境缺失（Maven/JDK/Node）→ 明确报告“未验证”，不得判通过。

## 证据

`python harness/verify.py` 生成 `.harness/latest.json` 与 `.harness/evidence/<task>/<fingerprint>.json`：

- 工作区指纹、命令、测试数/失败数、契约 hash。
- Stop gate 只认当前指纹；改一行代码，旧证据自动失效。
- 交付必须贴 evidence 路径，不贴“测试应该过了”。

## 发布检查

- [ ] 数据库迁移可回滚（expand/contract）
- [ ] 新错误码/超时/重试/降级对前端可见
- [ ] 日志有 traceId，指标有成功率/延迟/失败原因
- [ ] 特性开关默认关闭；回滚不需要重新发版
- [ ] 变更说明：用户影响、契约影响、回滚步骤

## 反模式

- 用覆盖率数字代替行为断言。
- 为了“全绿”跳过/删除用例。
- 只测 happy path；不测重复调用和并发。
- 在 hook 里做语义判断；在提示词里写“必须测试”。
- 把“测试通过”建立在控制台最后一行，而不是 Surefire XML/退出码。

## 完成检查

- [ ] 新增/修改的每个业务分支有测试
- [ ] 断言业务结果，能因业务错误而失败
- [ ] 重复调用/并发有覆盖
- [ ] 全量 verify 通过，evidence 指纹匹配
- [ ] 交付说明含测试命令、通过数、evidence、遗留风险
