# 三周开发计划

## 当前状态摘要

| 模块 | 状态 |
|------|------|
| 构建系统 | 已完成 — 所有模块使用直接插件声明，版本统一管理 |
| core-model | 已完成 — 11 个领域实体 |
| core-common | 已完成 — Result、DispatcherProvider、Extensions |
| core-network | 骨架存在 — ChatProvider 接口已定义，两个 Adapter 为 stub，RetryPolicy/ErrorMapper/AuthInterceptor 待集成 |
| core-database | 已完成 — 5 张 Room 表 + DAO，未与业务层接驳 |
| core-observability | 骨架存在 — Logger/Tracker/RequestId 已定义，待集成 |
| core-provider | 基础完成 — AuthManager (DataStore) + ProviderRepository |
| feature-chat | 骨架存在 — ChatScreen + ChatViewModel 仅模拟三态流转，未调用真实 API |
| feature-history | 基本完成 — 已接入 ConversationDao Flow |
| feature-settings | 基本完成 — Provider 切换 + Token 保存已有 UI |
| app | 已完成 — Hilt 入口、导航、Material 3 主题 |

---

## 第 1 周：核心链路打通（4/28 – 5/2）

> **目标：发送消息 → 得到 Copilot 真实回复（非流式），三态 UI 完整可用**

### Day 1–2：Copilot API 适配器实现

**文件**: `core/network/.../CopilotProviderAdapter.kt`

- [ ] 研究 Copilot API 的认证方式（OAuth device flow 或 PAT），确定 token 获取流程
- [ ] 实现 `nonStreamChat()` — Retrofit 调用 Copilot chat completions 端点
  ```kotlin
  // 要点：
  // - 使用 OkHttpClient（已在 NetworkModule 提供）
  // - AuthInterceptor 注入 token
  // - 请求体映射：ChatRequest.messages → API messages array
  // - 响应体映射：API response → ChatResult(message, tokenUsage)
  ```
- [ ] 处理 HTTP 错误码，对接 `ErrorMapper`
  - 401/403 → `ChatError.AUTH_FAILED`
  - 429 → `ChatError.RATE_LIMITED`
  - 5xx → `ChatError.PROVIDER_UNAVAILABLE`
  - IOException → `ChatError.NETWORK_ERROR`
- [ ] 单元测试：Mock Retrofit，验证成功/错误路径映射正确

**文件**: `core/network/.../SecondaryProviderAdapter.kt`

- [ ] 保持 stub，留好扩展位

### Day 3：ChatRepository + SendMessageUseCase 重建

**文件**: `feature/chat/.../ChatRepository.kt`（新建）
- [ ] 封装 `ProviderFactory.select()` + `nonStreamChat()` 调用
- [ ] 返回 `Result<ChatResult>`，异常通过 `ErrorMapper` 转为 `ChatError`

**文件**: `feature/chat/.../SendMessageUseCase.kt`（新建）
- [ ] 编排逻辑：构建 ChatRequest → 调用 ChatRepository → 映射结果
- [ ] 注入 `ProviderRepository` 获取当前 provider

### Day 4：ChatViewModel 接驳真实 API

**文件**: `feature/chat/.../ChatViewModel.kt`（重写）
- [ ] 注入 `SendMessageUseCase`
- [ ] `SendMessage` intent 完整流程：
  1. 本地先写入 USER 消息到 UiState
  2. `sending = true`
  3. 调用 `sendMessageUseCase()`
  4. 成功：追加 ASSISTANT 消息，`sending = false`
  5. 失败：`error = chatError`，发送 `ChatSideEffect.ShowToast`
- [ ] `Regenerate` 基础实现（重新发送上一条 user 消息）
- [ ] `Cancel` 释放协程

### Day 5：端到端验证 + ChatScreen 完善

**文件**: `feature/chat/.../ChatScreen.kt`
- [ ] 修复 `MessageBubble` — `alignment` 和 `color` 变量未使用的 bug
- [ ] 错误状态显示重试按钮
- [ ] 三态覆盖：空闲 / 发送中（spinner）/ 失败（错误文字 + 重试）

**验证**:
- [ ] 真机/模拟器部署 APK
- [ ] 发送消息 → 收到 Copilot 回复
- [ ] 断网 → 显示网络错误
- [ ] 错误 token → 显示凭据错误

---

## 第 2 周：持久化与错误治理（5/5 – 5/9）

> **目标：消息持久化、会话恢复、完整错误映射、弱网恢复**

### Day 1–2：Room 持久化集成

**文件**: `feature/chat/.../ChatRepository.kt`（修改）
- [ ] 发送消息前：写入 `MessageEntity`（USER, status=SENDING）
- [ ] 发送成功后：更新 USER 消息 status=SUCCESS，写入 ASSISTANT 消息
- [ ] 发送失败后：更新 USER 消息 status=ERROR
- [ ] 每次新会话自动创建 `ConversationEntity`

**文件**: `feature/chat/.../ChatViewModel.kt`（修改）
- [ ] `init` 时从 Room 加载最近会话（通过 ConversationDao）
- [ ] 切换到历史会话时恢复消息

**文件**: `feature/history/.../HistoryScreen.kt`
- [ ] 列表项显示会话标题、最后更新时间
- [ ] 点击进入该会话的聊天界面

### Day 3：错误处理完善

**文件**: `feature/chat/.../ChatViewModel.kt`
- [ ] 每种 `ChatError` → 对应的 `ChatSideEffect`：
  | ChatError | SideEffect |
  |---|---|
  | AUTH_FAILED | ShowToast + NavigateToSettings |
  | RATE_LIMITED | ShowRetryPrompt |
  | NETWORK_ERROR | ShowRetryPrompt |
  | PROVIDER_UNAVAILABLE | ShowRetryPrompt（可切备用） |
  | PROTOCOL_ERROR | ShowToast |
  | UNKNOWN | ShowToast |

**文件**: `feature/chat/.../ChatScreen.kt`
- [ ] 处理 `ChatSideEffect`：Toast、自动跳转设置页、重试提示

### Day 4：RetryPolicy 集成

**文件**: `core/network/.../RetryPolicy.kt`（已有）
- [ ] 在 `ChatRepository` 中调用 `RetryPolicy.execute()`
- [ ] `shouldRetry` 逻辑：排除 AuthFailed 和 ProtocolError
- [ ] 指数退避 1s / 2s / 4s 已实现，确认正确

### Day 5：弱网恢复 + 周验证

- [ ] 断网后恢复 → 自动重试
- [ ] 请求超时 → 重试并显示进度
- [ ] 完整场景测试：正常/断网/劣质网络/错误凭据/限流

---

## 第 3 周：流式 + 第二 Provider（5/12 – 5/16）

> **目标：SSE 流式输出、第二 Provider 可切换、单元测试覆盖核心逻辑**

### Day 1–2：SSE 流式接入

**文件**: `core/network/.../CopilotProviderAdapter.kt`
- [ ] 实现 `streamChat()` — 使用 OkHttp SSE 或 Retrofit `@Streaming`
- [ ] 解析 SSE 事件 → 发射 `ChatEvent.ChatDelta`
- [ ] 流结束 → 发射 `ChatEvent.ChatDone`

**文件**: `feature/chat/.../ChatViewModel.kt`
- [ ] 新增 `streaming` 状态
- [ ] `Flow<ChatEvent>.collect`：每个 delta 增量更新最后一条 assistant 消息
- [ ] done 时标记 `streaming = false`
- [ ] cancel 时 `flowCollectorJob.cancel()` + 释放网络请求

**文件**: `feature/chat/.../ChatScreen.kt`
- [ ] streaming 状态下消息气泡显示打字中动画（三个点跳动）
- [ ] 流式时发送按钮变为停止按钮

### Day 3：第二 Provider + Factory 切换

**文件**: `core/network/.../SecondaryProviderAdapter.kt`
- [ ] 实现 `nonStreamChat()` — 接入第二供应商 API（如 OpenAI 兼容接口）
- [ ] Token 估算逻辑

**文件**: `feature/settings/.../SettingsScreen.kt`
- [ ] 验证 provider 切换后新请求走新 adapter（已有切换逻辑，需测试）

**文件**: `core/network/.../ProviderFactory.kt`
- [ ] 自动回退逻辑（开关控制）：主 provider 5xx/超时 → 自动切备用

### Day 4：单元测试

- [ ] `SendMessageUseCaseTest` — Mock ChatRepository，验证成功/错误路径
- [ ] `ChatViewModelTest` — 验证状态流转：
  - 初始状态
  - 发送消息后 sending=true, messages 包含 user
  - 成功后 sending=false, messages 包含 assistant
  - 失败后 sending=false, error 非空
- [ ] `ErrorMapperTest` — 各 HTTP code → ChatError 映射
- [ ] `RetryPolicyTest` — 重试次数、退避时间、不可重试异常
- [ ] `ProviderFactoryTest` — 选择正确 adapter

### Day 5：集成验证 + 文档

- [ ] 完整流程回归测试
- [ ] 更新 CLAUDE.md 反映最新状态
- [ ] 记录已知问题与后续 Sprint C/D 待办

---

## 验收标准（三周末尾）

对应设计文档第 11 节：

- [x] 发送消息可稳定得到回复（非流式 Week 1，流式 Week 3）
- [x] 应用重启后可恢复最近会话历史（Week 2）
- [x] 401/429/网络异常有明确用户反馈（Week 2）
- [x] 设置页切换 provider 后新请求按新 provider 生效（Week 3）
- [x] 单测覆盖 SendMessageUseCase 与 ChatViewModel 状态流转（Week 3）

---
	
## Sprint C：Copilot 真实接入 + requestId 全链路 + 稳定性增强

### Day 1：Copilot 真实实现
- 研究 Copilot API 认证方式（OAuth device flow 或 PAT）
- 实现 `CopilotProviderAdapter.nonStreamChat()` + `streamChat()`
- 移除 AuthException stub 行为

### Day 2：requestId 全链路透传
- ChatViewModel → UseCase → Repository → Adapter 全程传递 requestId
- logcat 按 requestId 过滤支持
- ATP_API log 自动附带 requestId

### Day 3：稳定性增强
- 流式超时自动降级到非流式
- 并发发送请求队列（限流）
- Room 数据库 WAL 模式优化

### Day 4：测试补充
- AnthropicProviderAdapter streamChat 测试
- ZhipuProviderAdapter 测试
- End-to-end 回归脚本

### Day 5：文档 & 版本
- API 文档更新
- 升级 CLAUDE.md
- 发布 v0.2.0

---

## 已知问题 (Week 3 收尾)

| 问题 | 影响 | 处理 |
|------|------|------|
| Compose UI 自动化测试不稳定 | ADB input text/tap 对 Compose 不可靠 | Sprint C 评估 Kaspresso |
| ZhiPu 完成未自动验证 | ADB 无法通过 UI 切换 provider | Sprint C 加入自动化 |
| Copilot 仍为 stub | 回退到 Copilot 时返回固定文本 | Sprint C Day 1 |

## 风险与预案

| 风险 | 影响 | 预案 |
|------|------|------|
| Copilot API 授权链路受限 | Week 1 阻塞 | 先对接 OpenAI 兼容接口（SecondaryProviderAdapter 先实现），Copilot 改为 secondary |
| SSE 解析复杂度超预期 | Week 3 延迟 | 降级为非流式 only，流式放入 Sprint C |
| Room 迁移问题 | Week 2 延迟 | 使用 `fallbackToDestructiveMigration()` 过渡 |
