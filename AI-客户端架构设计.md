---
tags:
  - 项目实战
  - AI-Chat-App
  - Android客户端
  - AI架构
created: 2026-04-27
updated: 2026-04-27
---

# AI 客户端架构设计（Android）

#AI架构 #Android客户端 #AI-Chat-App

[[MOC-项目实战|← 返回项目实战]]

## 1. 背景与目标

本方案仅关注 Android 客户端，不依赖自建服务端网关。AI 能力通过调用大模型供应商 API 实现，当前优先接入 Copilot 对应 API，并预留第二供应商扩展位。

目标：
- 建立可扩展的 Provider 抽象层，避免业务层绑定单一供应商。
- 保证聊天主链路稳定可用，先非流式打通，再演进到流式。
- 确保凭据安全、错误可控、状态可恢复、行为可观测。

## 2. 范围与边界

包含：
- Android 客户端分层架构与模块边界。
- Provider 接入策略、错误映射、流式链路、重试与回退。
- 本地存储、凭据安全、日志与最小验收标准。

不包含：
- 自建服务端网关、统一鉴权限流平台、多租户后台治理。

## 3. 非功能目标（首期）

- 首 Token 延迟（P95）：<= 2.5s（弱网场景可放宽）。
- 完整响应延迟（P95）：<= 15s（与 prompt 长度相关）。
- Crash-Free：>= 99.5%。
- 弱网恢复：请求中断后可继续生成或重新生成。
- 安全目标：凭据不明文落库，不进入普通日志。

## 4. 总体架构

### 4.1 模块结构

```text
project-root/
├── app/
├── core/
│   ├── core-common/          # 通用工具、Result、Dispatcher
│   ├── core-model/           # ChatRequest/ChatMessage/ChatError 等领域模型
│   ├── core-network/         # Retrofit/OkHttp/SSE 解析、重试与超时
│   ├── core-database/        # Room: Conversation/Message/RequestLog
│   ├── core-observability/   # 日志、性能埋点、requestId 追踪
│   └── core-provider/        # Provider 抽象、Factory、AuthStrategy
├── feature/
│   ├── feature-chat/         # 聊天主链路
│   ├── feature-history/      # 历史会话
│   └── feature-settings/     # Provider 与凭据配置
└── build-logic/
```

### 4.2 分层职责

- Presentation（MVI）：Intent -> Reducer -> UiState -> SideEffect。
- Domain（UseCase）：SendMessage、ObserveStreamingReply、SwitchProvider、EstimateTokenCost。
- Data（Repository）：聚合 RemoteProviderDataSource 与 LocalConversationDataSource。

### 4.3 调用链

```text
ChatScreen
  -> ChatViewModel
  -> SendMessageUseCase
  -> ChatRepository
  -> ProviderFactory.select(currentProvider)
  -> CopilotProviderAdapter / SecondaryProviderAdapter
  -> Result<ChatDelta|ChatDone|ChatError>
  -> UiState 更新 + Room 持久化
```

## 5. Provider 接入设计

### 5.1 统一接口

```kotlin
interface ChatProvider {
    val id: ProviderId
    suspend fun nonStreamChat(request: ChatRequest): ChatResult
    fun streamChat(request: ChatRequest): kotlinx.coroutines.flow.Flow<ChatEvent>
    fun estimateToken(request: ChatRequest): Int
    fun mapError(throwable: Throwable): ChatError
}
```

```kotlin
enum class ProviderId {
    COPILOT,
    SECONDARY
}
```

### 5.2 适配器实现

- CopilotProviderAdapter：首个生产实现，覆盖非流式与流式。
- SecondaryProviderAdapter：最小占位实现，保证架构可切换。

### 5.3 选择与回退

- ProviderFactory 根据设置页配置返回当前 provider。
- 回退策略（可选开关）：主 provider 失败时切换到备用 provider，仅对幂等重试开启。

## 6. 数据与状态设计

### 6.1 Room 表（首期）

- ConversationEntity：会话元信息（title、updatedAt、providerId）。
- MessageEntity：消息明细（role、content、status、createdAt）。
- ProviderConfigEntity：当前 provider、模型、温度、topP 等参数。
- RequestLogEntity：requestId、耗时、错误分类、token 统计。
- TokenBudgetEntity：日预算与已用量。

### 6.2 MVI 状态模型

- ChatIntent：SendMessage、Regenerate、Cancel、SwitchProvider。
- ChatUiState：messages、sending、streaming、error、activeProvider。
- ChatSideEffect：Toast、导航、授权提示、重试提示。

## 7. 错误模型与映射

| 统一错误 | 典型来源 | UI 行为 |
|---|---|---|
| AuthFailed | 401/403 | 引导前往设置页更新凭据 |
| RateLimited | 429 | 展示限流提示与稍后重试 |
| NetworkError | 超时/断网 | 展示重试入口 |
| ProviderUnavailable | 5xx/供应商故障 | 可触发备用 provider |
| ProtocolError | SSE 解析异常/字段缺失 | 记录日志并提示重试 |

## 8. 流式与非流式链路

### 8.1 非流式（Sprint A）

1. 用户发送消息。
2. 本地先写入 user 消息。
3. 调用 nonStreamChat 获取完整 assistant 回复。
4. 成功后写入 assistant 消息并刷新 UI。

### 8.2 流式（Sprint B）

1. 调用 streamChat 返回 Flow<ChatEvent>。
2. chunk 到达即增量更新最后一条 assistant 消息。
3. 收到 done 后标记完成。
4. 用户取消时终止 Flow 和网络请求并释放资源。

### 8.3 重试规则

- 仅幂等请求自动重试。
- 指数退避：1s、2s、4s（最多 3 次）。
- AuthFailed 与 ProtocolError 默认不自动重试。

## 9. 安全与凭据管理

- 凭据写入 Android Keystore + EncryptedDataStore。
- 禁止硬编码密钥到代码、BuildConfig 或普通 SharedPreferences。
- 日志脱敏：不记录完整 token 与完整消息正文。
- requestId 全链路透传，便于问题定位。

## 10. 迭代计划

### Sprint A（当前）

- Copilot 单 provider 非流式链路。
- 聊天页三态（发送中、成功、失败）。
- Conversation/Message 持久化。
- Provider 凭据配置入口与安全存储。

### Sprint B

- 流式 SSE 接入。
- 统一错误映射与可取消请求。
- 基础重试与弱网恢复。

### Sprint C

- 第二 provider 接入。
- ProviderFactory 切换与手动回退。

### Sprint D

- Token 预算治理。
- 可观测面板与回归测试补齐。

## 11. 验收标准（最小可交付）

- 发送消息可稳定得到回复（至少非流式）。
- 应用重启后可恢复最近会话历史。
- 401/429/网络异常有明确用户反馈。
- 设置页切换 provider 后新请求按新 provider 生效。
- 单测覆盖 SendMessageUseCase 与 ChatViewModel 状态流转。

## 12. 风险与替代路径

- 风险：Copilot 客户端授权链路受限。
- 预案：启用 SecondaryProvider 作为临时主通道，仅替换 Adapter，不改业务层接口。

## 13. 关联文档

- [[MOC-项目实战]]
- [[ADR-索引]]
- [[ADR-005-AI-客户端直连模型API]]
- [[ADR-006-多供应商接入策略]]
- [[AI协作记录]]

---

[[MOC-项目实战|← 返回项目实战]]
