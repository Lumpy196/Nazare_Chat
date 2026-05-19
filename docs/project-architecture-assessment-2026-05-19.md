# Nazare Assistant 项目评估结论归档（2026-05-19）

## 1. 评估目标与范围
- 目标：对项目当前代码架构与工程质量做发布前评估，形成可执行整改清单。
- 范围：`app`、`core/*`、`feature/*` 及关键构建配置。
- 重点链路：`ChatViewModel -> UseCase -> ChatRepository -> ProviderFactory -> ProviderAdapter(SSE/Non-Stream)`。

## 2. 评估证据（抽样）
- 模块与依赖：`settings.gradle.kts`、`app/build.gradle.kts`、`core/core-network/build.gradle.kts`、`feature/feature-chat/build.gradle.kts`
- 核心实现：
  - `feature/feature-chat/src/main/kotlin/com/nazare/assistant/feature/chat/ChatViewModel.kt`
  - `feature/feature-chat/src/main/kotlin/com/nazare/assistant/feature/chat/ChatRepository.kt`
  - `core/core-network/src/main/kotlin/com/nazare/assistant/network/ProviderFactory.kt`
  - `core/core-network/src/main/kotlin/com/nazare/assistant/network/DeepSeekProviderAdapter.kt`
  - `core/core-network/src/main/kotlin/com/nazare/assistant/network/ZhipuProviderAdapter.kt`
  - `core/core-network/src/main/kotlin/com/nazare/assistant/network/AnthropicProviderAdapter.kt`
- 安全与数据：
  - `core/core-provider/src/main/kotlin/com/nazare/assistant/provider/AuthManager.kt`
  - `core/core-network/src/main/kotlin/com/nazare/assistant/network/AuthInterceptor.kt`
  - `core/core-network/src/main/kotlin/com/nazare/assistant/network/NetworkModule.kt`
  - `core/core-database/src/main/kotlin/com/nazare/assistant/database/DatabaseModule.kt`
  - `core/core-database/src/main/kotlin/com/nazare/assistant/database/AppMigrations.kt`
- 测试样本：
  - `feature/feature-chat/src/test/kotlin/com/nazare/assistant/feature/chat/ChatViewModelTest.kt`
  - `feature/feature-chat/src/test/kotlin/com/nazare/assistant/feature/chat/ChatRepositoryTest.kt`
  - `core/core-network/src/test/kotlin/com/nazare/assistant/network/RetryPolicyTest.kt`
  - `core/core-network/src/test/kotlin/com/nazare/assistant/network/ProviderFactoryTest.kt`
- 验证执行：`./gradlew.bat test`（本次执行结果：`BUILD SUCCESSFUL`）

## 3. 维度评分（100 分制）
- 架构设计（20%）：84
- 代码质量（20%）：76
- 测试质量（15%）：82
- 安全与合规（15%）：62
- 性能与稳定性（10%）：78
- 可维护性与工程化（10%）：70
- 发布就绪度（10%）：68

**综合评分：75/100**

## 4. 总体结论
- 项目已具备较成熟主干能力（模块化 + MVI + 多 Provider + 流式 SSE + fallback/retry）。
- 当前状态适合内测/灰度，不建议直接大范围发布。
- 主要短板在安全基线、工程化门禁和数据升级策略。

## 5. 关键风险（按严重度）

### 高风险
1. 全局可变 token 存在并发串号风险
   - 位置：`core/core-network/src/main/kotlin/com/nazare/assistant/network/AuthInterceptor.kt`
   - 表现：`AuthInterceptor` 单例通过 `setToken()` 修改共享状态，不同 Provider 并发时可能混用鉴权头。

2. 网络日志可能暴露敏感信息
   - 位置：`core/core-network/src/main/kotlin/com/nazare/assistant/network/NetworkModule.kt`
   - 表现：`HttpLoggingInterceptor.Level.HEADERS` 在全局启用，可能记录 `Authorization` / `x-api-key`。

3. 测试 token 回退路径未与 debug 严格隔离
   - 位置：`core/core-provider/src/main/kotlin/com/nazare/assistant/provider/AuthManager.kt`
   - 表现：从 `/data/local/tmp/nazare_test_tokens.properties` 读取明文 token，需确保仅测试环境可用。

### 中高风险
4. 数据库升级策略存在潜在清库风险
   - 位置：`core/core-database/src/main/kotlin/com/nazare/assistant/database/DatabaseModule.kt`
   - 表现：`fallbackToDestructiveMigration()` 与空 migration 并存，版本升级可能导致数据丢失。

### 中风险
5. 当前 Provider 选择未持久化
   - 位置：`core/core-provider/src/main/kotlin/com/nazare/assistant/provider/ProviderRepository.kt`
   - 表现：仅内存变量，重启后恢复默认 Provider。

6. 可观测能力未闭环
   - 位置：`core/core-observability/src/main/kotlin/com/nazare/assistant/observability/PerformanceTracker.kt`
   - 表现：`trackDuration()` 尚未接入后端/落盘，`RequestId` 追踪未形成全链路治理。

## 6. 优先级整改清单（建议）

### P0（发布前必须）
1. 移除 `AuthInterceptor.setToken()` 全局状态，改为“每请求注入 token”。
2. Release 关闭敏感网络日志或对鉴权头做脱敏。
3. 将测试 token 读取逻辑限制到 `BuildConfig.DEBUG`。
4. 去除发布版 `fallbackToDestructiveMigration()`，补齐真实 migration。

### P1（1-2 个迭代）
1. Provider 选择持久化（Room/加密存储）。
2. 为 SSE 异常、fallback、配置切换补充集成测试。
3. 建立 CI 门禁（`test + lint`），并引入静态扫描（detekt/ktlint）。

### P2（持续优化）
1. 统一日志规范（业务日志、性能日志、错误日志分层）。
2. 增加基线性能度量（TTFT、吞吐、失败率）并固化回归阈值。
3. 逐步补齐 UI 自动化测试与发布检查清单。

## 7. 建议发布策略
- 阶段 1：完成 P0 后进入小流量灰度。
- 阶段 2：P1 完成后扩大灰度范围。
- 阶段 3：P2 持续执行，建立长期质量治理闭环。

---
归档说明：本文档为 2026-05-19 的快照评估结果，后续可按迭代版本追加“复评记录”。


## 8. 严格复评记录（2026-05-19）

### 8.1 复评元信息
- 复评日期：2026-05-19
- 复评方式：严格评审（代码抽样 + 构建门禁实跑）
- 基线文档：本文件第 1~7 节
- 重点链路：`ChatViewModel -> StreamMessageUseCase -> ChatRepository -> ProviderFactory -> ProviderAdapter`

### 8.2 复评结论摘要
- 结论：当前状态仍不满足发布门禁，建议继续内测/灰度，不建议直接大规模发布。
- 复评分（严格口径）：71/100
- 本次门禁执行结果：
  - `[PASS]` `./gradlew.bat test`
  - `[FAIL]` `./gradlew.bat lint`
  - `[FAIL]` `./gradlew.bat assembleRelease`

### 8.3 关键项状态（P0/P1/P2）

| 项目 | 级别 | 状态 | 结论 | 证据 |
|------|------|------|------|------|
| P0-1 鉴权改造（per-request） | 高 | `[FAIL]` | `AuthInterceptor` 依赖 `X-Nazare-RID` 取 token，但请求链路未稳定注入该 header；流式请求也未统一注入鉴权头 | `core/core-network/src/main/kotlin/com/nazare/assistant/network/AuthInterceptor.kt`、`core/core-network/src/main/kotlin/com/nazare/assistant/network/DeepSeekProviderAdapter.kt`、`core/core-network/src/main/kotlin/com/nazare/assistant/network/ZhipuProviderAdapter.kt` |
| P0-2 Release 日志泄露 | 高 | `[PARTIAL]` | `NetworkModule` 已按 debug/release 区分日志级别，release 为 `NONE` | `core/core-network/src/main/kotlin/com/nazare/assistant/network/NetworkModule.kt` |
| P0-3 测试 token 隔离 | 高 | `[PASS]` | 已增加 debuggable 守卫，release 不走 `/data/local/tmp` 回退 | `core/core-provider/src/main/kotlin/com/nazare/assistant/provider/AuthManager.kt` |
| P0-4 Migration 安全 | 中高 | `[PARTIAL]` | destructive migration 已限制 debug，但 migration 仍为空实现（当前 schema v1 风险低，后续升版需补齐） | `core/core-database/src/main/kotlin/com/nazare/assistant/database/DatabaseModule.kt`、`core/core-database/src/main/kotlin/com/nazare/assistant/database/AppMigrations.kt` |
| P1-1 Provider 持久化 | 中 | `[PASS]` | provider 选择已落入加密存储并在启动恢复 | `core/core-provider/src/main/kotlin/com/nazare/assistant/provider/ProviderRepository.kt`、`core/core-provider/src/main/kotlin/com/nazare/assistant/provider/AuthManager.kt` |
| P1-2 集成测试覆盖 | 中 | `[PARTIAL]` | 有 DeepSeek 集成测试，但 SSE 异常/跨 provider fallback 端到端覆盖仍不足 | `core/core-network/src/test/kotlin/com/nazare/assistant/network/DeepSeekApiIntegrationTest.kt` |
| P1-3 CI 门禁 | 中 | `[FAIL]` | 未发现工作流配置，未形成 PR 自动门禁 | 未发现 `.github/workflows/*` |
| P2-2 可观测闭环 | 低 | `[FAIL]` | `PerformanceTracker.trackDuration()` 仍为 TODO，RequestId 未形成链路治理 | `core/core-observability/src/main/kotlin/com/nazare/assistant/observability/PerformanceTracker.kt` |

### 8.4 新增阻断问题（本次复评新增）
1. `[BLOCKED]` Release 构建失败（R8 缺类）
   - 现象：`minifyReleaseWithR8` 失败，缺失 `com.google.errorprone.annotations.*`
   - 证据：`app/build/outputs/mapping/release/missing_rules.txt`
2. `[BLOCKED]` Lint 门禁失败（网络状态权限）
   - 现象：`NetworkMonitor` 使用 `ConnectivityManager` API 触发 `MissingPermission`
   - 证据：`core/core-common/build/intermediates/lint_intermediate_text_report/debug/lintReportDebug/lint-results-debug.txt`、`core/core-common/src/main/kotlin/com/nazare/assistant/common/NetworkMonitor.kt`、`app/src/main/AndroidManifest.xml`
3. `[FAIL]` fallback 成功后 UI 未同步 assistant 内容
   - 现象：fallback 成功仅落库，未回写 `_uiState.messages`
   - 证据：`feature/feature-chat/src/main/kotlin/com/nazare/assistant/feature/chat/ChatViewModel.kt`

### 8.5 后续动作（进入下一轮复评前）
1. 修复 P0-1 鉴权注入链路，并增加并发 + 重试一致性测试。
2. 修复 `lint` 与 `assembleRelease` 阻断项，保证发布门禁可连续通过。
3. 补足 fallback 成功态 UI 更新测试，避免“界面与数据库状态不一致”。
4. 落地 CI（至少 `test + lint + assembleRelease`）并纳入 PR 必过策略。

### 8.6 关联修复策略文档
- 鉴权链路修复策略归档（R3）：`docs/auth-chain-remediation-archive-r3.md`


