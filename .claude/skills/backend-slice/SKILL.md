---
name: backend-slice
description: 在 iov-harness 的 Java/Spring Boot 微服务中实现一个垂直用例。当新增/修改接口、状态流转、幂等、事务或测试时加载。
---

# backend-slice

## 何时加载

- 新增/修改一个 HTTP 接口或业务用例
- 调整终端绑定/解绑状态机、幂等、事务边界
- 补单元/集成/HTTP 测试

## 输入

- `docs/tasks/active.yaml`
- `contracts/openapi/vehicle.v1.yaml` 或 `terminal.v1.yaml`
- 最近邻的一个 Controller / Application Service / Test

## 输出

一个可独立验证的垂直切片：契约一致、实现、测试、evidence。

## 步骤

1. **定位**：读契约 operation + examples + 最近邻实现；列出复用点。不要全仓搜索。
2. **定规则**：用 5 行写清状态机/不变量/失败语义；列出 5 个测试：正常、边界、非法、下游失败、重复调用。
3. **契约**：先改 `contracts/openapi` + examples；`python harness/contract_lint.py`；确认 additive。
4. **实现**（每步可编译）：
   - `api/`：record DTO + `@Valid`；Controller 只校验、调用、`ApiResponse.ok`。
   - `application/`：业务规则 + `@Transactional`；远程调用放在事务外。
   - `domain/`：实体/枚举/状态机；不依赖 Web。
   - `infra/`：JPA Repository 条件更新；HTTP Client 超时与错误映射。
5. **测试**：
   - 单元/服务：状态机、幂等分支、远端失败回滚；
   - 集成：`@SpringBootTest` + H2，验证条件更新与历史；
   - HTTP：`@SpringBootTest(webEnvironment=RANDOM_PORT)` + `TestRestTemplate`；
   - 并发：同 key/同车辆两请求，只有一个生效（CountDownLatch，不用 sleep）。
6. **验证**：`python harness/verify.py --changed`；失败先读第一个根因。
7. **交付**：文件清单 + 契约 delta + 测试计数 + evidence 路径 + 风险。

## 本项目固定写法

```java
return ApiResponse.ok(VehicleView.from(entity));
throw new BusinessException(ErrorCode.VEHICLE_ALREADY_BOUND, "vehicle already bound");
```

- 绑定状态机：`UNBOUND -> BINDING -> BOUND`，失败回 `UNBOUND`。
- 解绑状态机：`BOUND -> UNBINDING -> UNBOUND`，失败回 `BOUND`；下游按 `requestId` 幂等。
- 幂等表：`idempotency_record`，`IN_PROGRESS/SUCCEEDED/FAILED`；成功回放，处理中 409。
- 条件更新：`update ... where status=:expected`，受影响行数为 0 即冲突。
- 终端内部接口用 `requestId`；对外写接口用 `Idempotency-Key`。
- 对外金额/时间：本项目无金额；时间统一 `Instant`。

## 禁止

- Controller 注入 Repository / 写业务分支 / `try-catch` 拼错误。
- Service 返回 Entity；远程调用放在 `@Transactional` 内。
- `double` 金额（保留红线）、`new Date()`、`System.out`、空 catch。
- 改任务卡外文件；为了让测试绿而 skip/删断言。
- 引入新依赖（需 L 级任务卡 + 人工确认）。

## 完成检查

- [ ] 契约/examples/实现一致
- [ ] 5 类场景覆盖，断言业务结果
- [ ] 重复调用/并发有测试
- [ ] `python harness/verify.py --changed` 通过
- [ ] 没有范围外改动
