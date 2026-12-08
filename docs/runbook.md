# Runbook

## 端口与进程

| 服务 | 端口 | 启动类 |
|---|---|---|
| terminal-service | 8081 | `com.sealevel.iov.terminal.TerminalApplication` |
| vehicle-service | 8080 | `com.sealevel.iov.vehicle.VehicleApplication` |

## 启动

```bash
# 构建
mvnw.cmd -q -DskipTests package        # Windows
./mvnw -q -DskipTests package          # macOS/Linux

# 先启终端，再启车辆（车辆启动时不调用终端，顺序不强制）
java -jar services/terminal-service/target/terminal-service-1.0.0-SNAPSHOT.jar
java -jar services/vehicle-service/target/vehicle-service-1.0.0-SNAPSHOT.jar
```

Windows 一键启动：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/start-local.ps1
```

> 请在普通交互式 PowerShell 窗口运行；从 CI/一次性 shell 调用时，某些环境会在父进程退出时
> 一并结束子进程。此时改用两个独立窗口分别 `java -jar`。

停止：`Ctrl+C` 对应窗口，或 `Get-Process java | Stop-Process`（确认没有别的 Java 进程）。

## 健康检查

```bash
curl http://localhost:8081/actuator/health
curl http://localhost:8080/actuator/health
curl http://localhost:8080/v3/api-docs
curl http://localhost:8081/v3/api-docs
```

## 冒烟脚本

两个服务都启动后：

```bash
python scripts/smoke.py
```

它会：

1. 如果 `VIN-DEMO-0001` 已绑定，先解绑；
2. 绑定 `T-1001`，重复同一 `Idempotency-Key`；
3. 检查车辆/终端状态；
4. 解绑，确认终端回到 `AVAILABLE`。

## 常用手工调用

```bash
# 车辆列表 + 服务状态筛选
curl "http://localhost:8080/api/v1/vehicles?serviceStatus=HAS_OPENED&page=0&size=20"

# 车辆详情
curl http://localhost:8080/api/v1/vehicles/VIN-DEMO-0003

# 可用终端
curl "http://localhost:8081/api/v1/terminals?status=AVAILABLE"

# 绑定（重复请求复用同一个 Idempotency-Key）
curl -X PUT http://localhost:8080/api/v1/vehicles/VIN-DEMO-0001/terminal \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: demo-bind-1" \
  -d '{"terminalCode":"T-1001"}'

# 解绑
curl -X DELETE http://localhost:8080/api/v1/vehicles/VIN-DEMO-0001/terminal \
  -H "Idempotency-Key: demo-unbind-1"

# 绑定历史
curl http://localhost:8080/api/v1/vehicles/VIN-DEMO-0001/terminal-history
```

## 数据重置

H2 是内存库，重启两个进程即可重置：

```bash
# 停止两个 java 进程后重新启动
```

种子数据在：

- `services/terminal-service/src/main/resources/db/migration/V2__seed.sql`
- `services/vehicle-service/src/main/resources/db/migration/V2__seed.sql`

## Harness 命令

```bash
python harness/context.py
python harness/contract_lint.py
python harness/verify.py
python harness/verify.py --changed

# Scope 闸门（手动）
echo '{"tool_name":"Write","tool_input":{"file_path":"pom.xml"}}' | python harness/guard.py

# Evidence 闸门（手动）
echo '{}' | python harness/evidence.py
```

环境变量（在受限网络/自定义 Maven 仓库时有用）：

| 变量 | 作用 |
|---|---|
| `MAVEN_CMD` | Maven 可执行文件完整路径；默认 `mvnw.cmd`/`mvnw`/`mvn` |
| `MAVEN_OPTS` | 传给 Maven JVM，例如 `-Dmaven.repo.local=...` |
| `MAVEN_ARGS` | Maven 3.9 参数，例如 `-s C:\path\settings.xml` |
| `NODE_CMD` | Node 可执行文件完整路径；默认 PATH 中的 `node` |
| `JAVA_HOME` | JDK 17 路径 |

## Troubleshooting

| 现象 | 处理 |
|---|---|
| IDEA 报 `-source 8 中不支持 记录` | Project SDK/Language level 改 17；Maven 面板 Reload；Compiler bytecode target 改 17；仍不行删除 `.idea/` 重开 |
| `mvnw` 下载失败 | 安装 Maven 3.9.x，设置 `MAVEN_CMD`，或用本机 `mvn` |
| `mvn` 权限拒绝 `.m2` | 设置 `MAVEN_OPTS=-Dmaven.repo.local=<仓库内可写目录>` |
| `web/node_modules/typescript` 不存在 | `pnpm -C web install` |
| Python `yaml` 缺失 | `python -m pip install pyyaml` |
| 端口占用 | 改 `application.yml` 的 `server.port`，同步改 `terminal.base-url` 与前端 mock 端口 |
| 绑定返回 409 `T0409` | 终端已被占用/禁用；换 `T-1001`/`T-1002`，或重启服务重置数据 |
| 绑定返回 503 `A0503` | terminal-service 未启动/超时；检查 8081 和 `/actuator/health` |
| 证据过期 | 重新运行 `python harness/verify.py` |
| 证据缺失但不想阻断演示 | 不要手改证据；按失败演示说明先跑 verify |

## 日志与 traceId

- 每个请求响应带 `traceId`；响应头 `X-Request-Id` 回显。
- 日志 pattern 带 `[traceId=...]`；vehicle-service 调用 terminal-service 时透传 `X-Request-Id`。
- 报障时提供 `traceId`，可跨两个服务 grep。
