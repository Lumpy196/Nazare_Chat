# Nazare Assistant 严格复评结论归档（R4，2026-05-19）

## 0. 归档目的
- 目的：归档“本轮复核”评审结论，作为是否放行发布的依据。
- 范围：`app`、`core/*`、`feature/*`、`.github/workflows/*` 与相关评审文档。
- 关联文档：
  - `docs/strict-review-archive-2026-05-19-r3.md`
  - `docs/auth-chain-remediation-archive-r3.md`

## 1. 执行摘要
- 结论：构建门禁已恢复，但仍有高风险缺陷未关闭，暂不建议放行发布。
- 严格口径评分：81/100。
- 发布判定：`[BLOCKED]`。

## 2. 门禁实跑结果（本次）
- `[PASS]` `./gradlew.bat test`
- `[PASS]` `./gradlew.bat lint`
- `[PASS]` `./gradlew.bat assembleRelease`

> 说明：以上结果基于本地实际执行输出。

## 3. 关键评审发现（按严重度）

### 3.1 High
1. SSE 响应关闭语义存在回归（潜在连接泄漏）
   - 现象：异常分支存在 `throw` 后的 `response.close()` 不可达代码，且未通过 `finally` 统一关闭。
   - 影响：连接池/文件描述符可能累积，占用资源后触发后续请求异常。
   - 证据：
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/ZhipuProviderAdapter.kt`
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/AnthropicProviderAdapter.kt`

2. Claude 协议头兼容性风险（`anthropic-version` 未见稳定注入）
   - 现象：当前链路仅看到 `x-api-key` 注入路径，未见 `anthropic-version` 的统一保障。
   - 影响：在严格校验环境下，Claude 请求可能出现 4xx 或不稳定。
   - 证据：
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/AnthropicProviderAdapter.kt`
     - `core/core-network/src/main/kotlin/com/nazare/assistant/network/AuthInterceptor.kt`

### 3.2 Medium
1. CI 门禁仍未覆盖 `assembleRelease`
   - 现象：工作流仅运行 `test + lint`。
   - 影响：R8/混淆/打包阶段回归无法在 PR 自动阻断。
   - 证据：
     - `.github/workflows/ci.yml`

2. 鉴权重构后测试矩阵不完整
   - 现象：未见 `AuthInterceptor` 专项测试，且缺少三 Provider 对称覆盖。
   - 影响：后续小改动仍可能引入鉴权与连接回归。
   - 证据：
     - `core/core-network/src/test/kotlin/com/nazare/assistant/network/DeepSeekProviderAdapterTest.kt`

## 4. 已验证通过项
- `[PASS]` 网络状态权限与 lint 阻断已修复：
  - `app/src/main/AndroidManifest.xml`
  - `core/core-common/src/main/kotlin/com/nazare/assistant/common/NetworkMonitor.kt`
- `[PASS]` Release 构建链路可用（`assembleRelease` 通过）。
- `[PASS]` fallback 成功后 UI 回写逻辑已补齐（代码层面）：
  - `feature/feature-chat/src/main/kotlin/com/nazare/assistant/feature/chat/ChatViewModel.kt`

## 5. 复评判定
- 发布判定：`[BLOCKED]`
- 阻断原因：SSE 资源关闭回归 + Claude 协议头兼容性风险（均为 High）。

## 6. 下一步（进入下一轮前）
1. 统一修复 SSE 资源释放路径：三家 Adapter 均使用 `finally` 关闭 `response`。
2. 明确并固定 Claude 必需协议头（包含 `anthropic-version`）并补专项测试。
3. CI 增加 `assembleRelease`，形成 `test + lint + assembleRelease` 必过门禁。
4. 补齐 `AuthInterceptor` 与多 Provider 并发/重试一致性测试矩阵。

## 7. 文档关联
- 评估主档：`docs/project-architecture-assessment-2026-05-19.md`
- 上一轮复评：`docs/strict-review-archive-2026-05-19-r3.md`
- 修复策略归档：`docs/auth-chain-remediation-archive-r3.md`

---
归档时间：2026-05-19
归档文件：`docs/strict-review-archive-2026-05-19-r4.md`

