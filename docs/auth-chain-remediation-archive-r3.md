# 鉴权链路修复策略归档（R3）

## 1. 归档背景
- 来源：`P0-1 鉴权改造（per-request）` 在严格复评中仍为阻断项。
- 目标：将鉴权链路改造成“每请求实时注入、流式/非流式一致、重试语义一致、可测试可回滚”。
- 关联复评：`docs/strict-review-archive-2026-05-19-r2.md`。

## 2. 问题定义与根因

### 2.1 当前问题
1. `AuthInterceptor` 依赖内部请求头（`X-Nazare-RID`）读取暂存 token，链路脆弱。
2. token 使用一次即移除，与重试机制存在冲突。
3. 流式与非流式路径鉴权入口不一致，导致行为不一致风险。

### 2.2 根因归纳
- 鉴权依赖“共享状态 + 外部协作写入”，而不是“请求上下文自描述”。
- 重试语义未与鉴权生命周期对齐。
- Provider 适配器层缺少统一注入约束。

## 3. 目标架构（To-Be）

### 3.1 设计原则
- 无全局可变 token 状态。
- 每个请求可独立完成鉴权注入。
- 首次请求与重试请求行为一致。
- 流式/非流式路径共用同一鉴权规则。

### 3.2 统一链路
1. 请求构造时仅携带“内部 provider 上下文头”（如 `X-Nazare-Provider`）。
2. `AuthInterceptor` 在 `intercept` 内按 provider 实时从 `AuthManager` 取 token 并注入：
   - OpenAI 兼容 provider：`Authorization: Bearer <token>`
   - Anthropic：`x-api-key: <token>`
3. 注入完成后移除内部上下文头，避免向服务端暴露内部协议。

## 4. 关键改造清单（文件级）
- `core/core-network/src/main/kotlin/com/nazare/assistant/network/AuthInterceptor.kt`
  - 移除 `stagedTokens/stageToken/clearToken` 机制。
  - 改为“读取 provider 上下文 -> 取 token -> 注入鉴权头”。
- `core/core-network/src/main/kotlin/com/nazare/assistant/network/DeepSeekProviderAdapter.kt`
- `core/core-network/src/main/kotlin/com/nazare/assistant/network/ZhipuProviderAdapter.kt`
- `core/core-network/src/main/kotlin/com/nazare/assistant/network/AnthropicProviderAdapter.kt`
  - 流式与非流式统一写入 provider 上下文头。
- `core/core-network/src/main/kotlin/com/nazare/assistant/network/NetworkModule.kt`
  - 统一 client 拦截器顺序；release 保持敏感日志关闭。

## 5. 风险控制与回滚

### 5.1 风险
- 切换期间可能出现 header 兼容问题。
- 旧链路与新链路并存时，可能出现行为分叉。

### 5.2 回滚策略
- 引入临时开关（建议仅保留一个版本周期）：
  - `auth.unified.enabled=true`：新链路
  - `auth.unified.enabled=false`：旧链路应急回退
- 按 provider 灰度启用（DeepSeek -> Zhipu -> Claude）。

## 6. 测试矩阵与验收标准

### 6.1 测试矩阵
- 维度 A（Provider）：DeepSeek / Zhipu / Claude
- 维度 B（通道）：non-stream / stream
- 维度 C（稳定性）：首次成功 / 重试成功 / 重试失败
- 维度 D（并发）：多 provider 并发请求头不串号

### 6.2 验收标准（P0 必过）
1. `./gradlew.bat test` 通过
2. `./gradlew.bat lint` 通过
3. `./gradlew.bat assembleRelease` 通过
4. 鉴权并发与重试一致性测试全部通过
5. 复评状态从 `P0-1 [FAIL]` 变更为 `[PASS]`

## 7. 分阶段实施计划
- P0：统一鉴权注入 + 重试一致性 + 关键单测与CI门禁
- P1：补齐 fallback-success 与流式异常恢复集成测试
- P2：接入 `RequestId + PerformanceTracker` 完整观测闭环

## 8. 复评映射
- 对应阻断项：`docs/strict-review-archive-2026-05-19-r2.md` -> `3.1 Critical`。
- 复评更新点：完成后在 `R3` 复评文档中更新状态与证据。

---
归档日期：2026-05-19
归档文件：`docs/auth-chain-remediation-archive-r3.md`

