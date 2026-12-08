---
name: contract-sync
description: 以 OpenAPI 为唯一契约，完成前后端并行开发、Mock、TypeScript 客户端生成与破坏性变更控制。当新增/修改接口、字段、错误码或前端联调时加载。
---

# contract-sync

## 何时加载

- 新增/修改接口、字段、错误码、分页/响应结构
- 前端要开始联调，但后端还没部署
- 需要判断一次改动是不是 breaking

## 唯一真源

- `contracts/openapi/vehicle.v1.yaml`
- `contracts/openapi/terminal.v1.yaml`
- `contracts/examples/**`：后端测试、Mock、前端类型检查共用
- `contracts/errors.yaml`：错误码只增不改

不维护手写第二份 API 文档；Swagger 页面只是生成物。

## 变更流程

1. 改 spec：operation、schema、错误响应、example。
2. `python harness/contract_lint.py`
3. 生成：`pnpm -C web contract:gen` → `web/src/api/*.generated.ts`；禁止手改。
4. Mock：`pnpm -C web mock`（读同一批 examples，http://127.0.0.1:4010）。
5. 实现后端；`python harness/verify.py` 跑契约对齐测试。
6. `pnpm -C web typecheck`：消费者编译通过才算契约可用。

## 兼容规则

| 变更 | 判定 | 做法 |
|---|---|---|
| 新增可选字段/接口 | 兼容 | v1 内直接加 |
| 新增必填字段 | 破坏 | 先可选 + 默认值，下个版本再必填 |
| 重命名/删除/改类型 | 破坏 | v2 路径，或新旧字段并存 + 弃用期 |
| 改错误码语义 | 破坏 | 只增不改；新旧码兼容期 |
| 改分页/错误 envelope | 破坏 | 版本化，禁止静默改 |

## 前端交付包

- spec 链接 + 变更摘要（additive/breaking）
- Mock 启动命令 + 示例数据
- 生成的 TS 类型版本 + 重新生成命令
- 错误码表 + 未知错误码兜底
- `traceId` 位置、CORS/鉴权说明
- 破坏性变更的弃用时间

## 本项目约定

- 成功 `code="0"`；失败 `code` 非 0，HTTP 状态真实。
- 列表 `data` 是 `PageResponse`，不是裸数组。
- 写接口 `Idempotency-Key`；前端每次用户提交生成 UUID，重试复用同一个。
- 字段 camelCase；时间 ISO-8601 UTC；金额 string decimal（预留规则）。
- 内部终端接口按 `requestId` 幂等，不对外暴露。

## 禁止

- 用手写 Markdown 当第二份契约；用 Swagger 页面当唯一契约。
- 手改 `web/src/api/*.generated.ts`。
- 在 v1 内删字段、改类型、改错误码语义。
- Mock 数据与 examples 不一致。
- 改契约不通知前端。

## 完成检查

- [ ] contract lint 通过；diff 已标注 breaking
- [ ] examples 覆盖成功 + 主要错误
- [ ] `pnpm -C web contract:gen` 后 `pnpm -C web typecheck` 通过
- [ ] Mock 能启动；字段与 spec 一致
- [ ] 前端拿到交付包，不需要读后端代码
