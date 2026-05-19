# Nazare Assistant 严格复评结论归档（R2，2026-05-19）

## 0. 归档目的
- 目的：对“修复后”版本进行严格复评，并形成可追溯的发布判定依据。
- 范围：`app`、`core/*`、`feature/*`、构建门禁与关键链路。
- 链路：`ChatViewModel -> StreamMessageUseCase -> ChatRepository -> ProviderFactory -> ProviderAdapter`。

## 1. 执行摘要
- 结论：当前版本较上轮有明显改进，但仍存在发布阻断项，不建议直接发布。
- 严格口径评分：78/100。
- 建议发布策略：继续灰度/内测，完成 P0 鉴权链路闭环后再进入下一轮发布评审。

## 2. 门禁实跑结果（本次）
- `[PASS]` `./gradlew.bat test`
- `[PASS]` `./gradlew.bat lint`
- `[PASS]` `./gradlew.bat assembleRelease`

> 说明：以上结论基于本次本地实跑输出。

## 3. 关键评审结论（按严重度）

### 3.1 Critical
1. 鉴权注入链路仍未形成闭环（发布阻断）
   - 现象：`AuthInterceptor` 仅在请求带 `X-Nazare-RID` 时注入 token；当前代码未见请求侧稳定注入该 header。
   - 风险：请求可能不携带鉴权头，导致功能不稳定或认证失败。
   - 证据：
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/AuthInterceptor.kt`
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/DeepSeekApiService.kt`
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/ZhipuApiService.kt`
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/AnthropicApiService.kt`
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/DeepSeekProviderAdapter.kt`
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/ZhipuProviderAdapter.kt`

### 3.2 High
1. 重试与 token 一次性移除机制存在设计冲突
   - 现象：拦截器读取 token 时即 `remove`；重试策略会重复发起请求。
   - 风险：重试阶段可能丢失 token，造成“首请求/重试行为不一致”。
   - 证据：
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/AuthInterceptor.kt`
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/RetryPolicy.kt`

### 3.3 Medium
1. CI 门禁未落地
   - 现象：未发现 `.github/workflows/*`。
   - 风险：PR 无自动门禁，质量回归不可控。
2. fallback 成功态缺少回归测试
   - 现象：代码已修复 UI 回写，但测试未覆盖 fallback-success 场景。
   - 证据：
     - `feature/feature-chat/src/main/kotlin/com/nazare/assistant/feature/chat/ChatViewModel.kt`
     - `feature/feature-chat/src/test/kotlin/com/nazare/assistant/feature/chat/ChatViewModelTest.kt`
3. 可观测闭环未落地
   - 现象：`PerformanceTracker.trackDuration()` 仍为 TODO；`RequestId` 未形成有效链路治理。
   - 证据：
     - `core/core-observability/src/main/kotlin/com/nazare/assistant/observability/PerformanceTracker.kt`
     - `core/core-observability/src/main/kotlin/com/nazare/assistant/observability/RequestId.kt`

## 4. 已验证修复项
- `[PASS]` 网络状态权限与 lint 阻断已修复：
  - `app/src/main/AndroidManifest.xml`
  - `core/core-common/src/main/kotlin/com/nazare/assistant/common/NetworkMonitor.kt`
- `[PASS]` Release 构建阻断已修复（`assembleRelease` 通过）。
- `[PASS]` fallback 成功后 UI 回写逻辑已补齐（代码层面）。

## 5. 复评判定
- 发布判定：`[BLOCKED]`
- 阻断原因：P0 鉴权注入链路未闭环（Critical）。

## 6. 下一步（进入 R3 前）
1. 完成鉴权链路重构：统一“每请求注入 token”方案并补充并发/重试一致性测试。
2. 增加 fallback-success 自动化测试，覆盖 UI 与落库一致性。
3. 落地 CI：至少 `test + lint + assembleRelease` 作为 PR 必过门禁。
4. 补齐可观测链路：`RequestId` 贯穿 + `trackDuration` 真正落盘/上报。

## 7. 关联策略归档
- 鉴权修复策略归档：`docs/auth-chain-remediation-archive-r3.md`

---
归档时间：2026-05-19
归档文件：`docs/strict-review-archive-2026-05-19-r2.md`

