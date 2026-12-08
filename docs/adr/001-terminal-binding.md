# ADR-001: 车辆-终端绑定的一致性方案

- 状态：Accepted
- 背景：iov-cloud 的 `VehicleController.bindTerminal` / `unBindTerminal` 需要同时更新
  车辆（`terminal_id`/`terminal_code`）与终端（`bindVehicleStatus`/`vehicleId`）。
  两个服务各有数据库，不能用一个本地事务覆盖。

## 决策

1. **拆成两个服务**：vehicle-service 持有车辆与绑定历史；terminal-service 持有终端库存与占用。
   终端只通过内部 HTTP 接口被 vehicle-service 调用。
2. **状态机 + 条件更新**：
   - 绑定：`UNBOUND -> BINDING -> BOUND`；失败回 `UNBOUND`。
   - 解绑：`BOUND -> UNBINDING -> UNBOUND`；失败回 `BOUND`。
   - 每次流转用 `UPDATE ... WHERE status = :expected`，受影响行数为 0 即冲突。
3. **幂等**：
   - 对外：`Idempotency-Key`；vehicle-service 的 `idempotency_record` 保存
     `IN_PROGRESS/SUCCEEDED/FAILED` 与首次响应；成功回放，处理中 409。
   - 内部：terminal-service 的 `terminal_operation.request_id` 唯一；
     相同 requestId 返回首次结果，不同 terminal/vin 复用则 409。
4. **远程调用在本地事务外**：
   - `VehicleBindingTxService` 只负责本地事务；
   - `VehicleBindingService` 编排 `begin -> remote call -> confirm/fail`；
   - 任何 `@Transactional` 方法都不包 `TerminalClient` 调用。
5. **失败方向安全**：
   - 绑定失败：车辆回 `UNBOUND`，终端未被占用（或已补偿）。
   - 解绑失败：车辆回 `BOUND`，终端仍占用；重试安全。
   - `UNBINDING`/`BINDING` 是可重入状态，依赖下游 requestId 幂等。

## 残留窗口

- “终端已绑定成功、车辆 confirm 尚未落库”存在一个窄窗口。
  本切片不实现 Outbox/定时补偿；失败时记录日志并保留 `BINDING`/`UNBINDING` 状态，
  由后续重试或人工对账收敛。
- 生产化方案：Outbox + 补偿任务 + 对账指标（`binding_stuck_total`），
  或改为“先本地 PENDING + 事件驱动”的 Saga。

## 放弃的方案

| 方案 | 为什么不选 |
|---|---|
| 分布式事务/XA | 两个服务、两个数据源，成本和可用性不匹配；演示也不需要 |
| 在本地事务里调远程接口 | 远程副作用不可回滚，长事务占用连接 |
| 先查后改 | 并发下会双绑；必须条件更新/唯一约束 |
| 终端直接读 vehicle 库 | 破坏服务数据所有权 |

## 后果

- 优点：可演示、可测试、失败方向清楚；幂等和并发有明确落点。
- 代价：需要接受最终一致和补偿；多一个 `requestId` 契约。
- 监控：绑定/解绑成功率、409/503 比例、`BINDING`/`UNBINDING` 存量与停留时长。
