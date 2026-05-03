# GitHub Copilot API 参考文档

> **重要声明**: GitHub Copilot 没有公开的、官方支持的独立 Chat API。本文档基于社区逆向工程和开源代理项目整理。对于生产环境，优先考虑 2026 年 4 月发布的 **Copilot SDK**（公开预览）。

## 1. 认证流程

### 1.1 整体链路

```
Device Flow → GitHub OAuth Token (gho_xxx)
  → 验证订阅 → GET /copilot_internal/user
  → 换取 Copilot JWT → GET /copilot_internal/v2/token
  → 调用 AI API → Bearer Copilot JWT
```

### 1.2 Step 1: 获取设备码

```bash
curl -X POST 'https://github.com/login/device/code' \
  -H 'accept: application/json' \
  -H 'content-type: application/json' \
  -d '{
    "client_id": "Iv1.b507a08c87ecfe98",
    "scope": "read:user"
  }'
```

**响应**:
```json
{
  "device_code": "xxx",
  "user_code": "ABCD-1234",
  "verification_uri": "https://github.com/login/device",
  "expires_in": 900,
  "interval": 5
}
```

用户需打开 `verification_uri` 并输入 `user_code` 完成授权。

### 1.3 Step 2: 轮询获取 Access Token

```bash
curl -X POST 'https://github.com/login/oauth/access_token' \
  -H 'accept: application/json' \
  -H 'content-type: application/json' \
  -d '{
    "client_id": "Iv1.b507a08c87ecfe98",
    "device_code": "YOUR_DEVICE_CODE",
    "grant_type": "urn:ietf:params:oauth:grant-type:device_code"
  }'
```

**响应**:
```json
{
  "access_token": "gho_xxxxxxxxxxxx",
  "token_type": "bearer",
  "scope": "read:user"
}
```

轮询间隔 5 秒，device_code 有效期 15 分钟。

### 1.4 Step 3: 验证 Copilot 订阅资格

```bash
curl -X GET 'https://api.github.com/copilot_internal/user' \
  -H 'authorization: token gho_xxx'
```

返回用户是否拥有 Copilot 订阅（Free/Pro/Pro+/Enterprise）。

### 1.5 Step 4: 换取 Copilot JWT

```bash
curl -X GET 'https://api.github.com/copilot_internal/v2/token' \
  -H 'authorization: token gho_xxx'
```

**响应**:
```json
{
  "token": "eyJhbGci...copilot-jwt...",
  "expires_at": 1718600000,
  "endpoints": {
    "api": "https://api.githubcopilot.com",
    "origin_tracker": "https://origin-tracker.githubusercontent.com"
  }
}
```

- Copilot JWT 是短期令牌（约 30 分钟），需定时刷新
- `endpoints.api` 是后续 AI 请求的 base URL

### 1.6 Token 生命周期管理

```
                    ┌─────────────┐
                    │  Device     │
                    │  Flow       │  ← 用户一次性交互
                    └──────┬──────┘
                           │
                    ┌──────▼──────┐
                    │ OAuth Token │  ← 长期有效 (gho_xxx)
                    └──────┬──────┘
                           │ 每 ~25 分钟刷新
                    ┌──────▼──────┐
                    │ Copilot JWT │  ← 短期 (~30min)
                    └──────┬──────┘
                           │
                    ┌──────▼──────┐
                    │   AI API    │
                    └─────────────┘
```

Token 存储策略（Android）:
- OAuth Token → `EncryptedDataStore` (持久化, `AuthManager`)
- Copilot JWT → 内存缓存 + 定时器自动刷新
- 不存储明文 token 到 SharedPreferences 或日志

---

## 2. API 端点

### 2.1 Base URL

| 账户类型 | Base URL |
|----------|----------|
| Individual / Free | `https://api.individual.githubcopilot.com` |
| 通用（推荐） | `https://api.githubcopilot.com` |
| Business | `https://api.business.githubcopilot.com` |
| Enterprise | `https://api.githubcopilot.com` |

### 2.2 端点列表

| 方法 | 路径 | 说明 |
|------|------|------|
| `GET` | `/models` | 获取可用模型列表 |
| `POST` | `/chat/completions` | 非流式聊天补全 |
| `POST` | `/chat/completions` (stream) | 流式聊天补全 (SSE) |
| `POST` | `/v1/chat/completions` | 同上，OpenAI 兼容路径 |
| `POST` | `/embeddings` | 文本向量化 |

---

## 3. Chat Completions API

### 3.1 必须的请求头

```kotlin
// core/network/.../AuthInterceptor.kt 需要设置:
val headers = mapOf(
    "authorization" to "Bearer $copilotJwt",
    "content-type" to "application/json",
    "user-agent" to "GitHubCopilotChat/0.17.2024062801",
    "editor-version" to "vscode/1.104.1",
    "editor-plugin-version" to "copilot-chat/0.17.2024062801",
    "Copilot-Integration-Id" to "vscode-chat"
)
```

**关键**: 不使用类 IDE 的 User-Agent 会导致更激进的限流。

### 3.2 请求体

```json
{
  "model": "gpt-4.1",
  "messages": [
    { "role": "system", "content": "You are a helpful assistant." },
    { "role": "user", "content": "Hello!" }
  ],
  "stream": false,
  "temperature": 0.7,
  "top_p": 1.0,
  "max_tokens": 4096
}
```

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `model` | string | 是 | 模型 ID（见第 5 节） |
| `messages` | array | 是 | 对话历史，格式 `{role, content}` |
| `stream` | boolean | 否 | 启用 SSE 流式输出（默认 false） |
| `temperature` | number | 否 | 采样温度 0-2 |
| `top_p` | number | 否 | nucleus sampling |
| `max_tokens` | integer | 否 | 最大输出 token 数 |

### 3.3 非流式响应

```json
{
  "id": "chatcmpl-xxx",
  "object": "chat.completion",
  "created": 1718500000,
  "model": "gpt-4.1",
  "choices": [
    {
      "index": 0,
      "message": {
        "role": "assistant",
        "content": "Hello! How can I help you today?"
      },
      "finish_reason": "stop"
    }
  ],
  "usage": {
    "prompt_tokens": 15,
    "completion_tokens": 8,
    "total_tokens": 23
  }
}
```

### 3.4 流式响应 (SSE)

**Content-Type**: `text/event-stream`

**单个 chunk**:
```
data: {"id":"chatcmpl-xxx","object":"chat.completion.chunk","created":1718500000,"model":"gpt-4.1","choices":[{"index":0,"delta":{"content":"Hello"},"finish_reason":null}]}

```

**结束标记**:
```
data: [DONE]

```

**解析规则**:
1. 按 `\n` 分割缓冲区
2. 跳过空行和 `data: [DONE]`
3. 对 `data: ` 开头的行，去掉前缀后 JSON.parse
4. 累加 `choices[0].delta.content`
5. 首 chunk 包含 `delta.role: "assistant"`
6. 末 chunk 的 `finish_reason` 为 `"stop"` 或 `"length"`

### 3.5 模型到 Android 数据类的映射

```kotlin
// 请求映射 (CopilotProviderAdapter.nonStreamChat)
fun ChatRequest.toApiBody(): JsonObject {
    return JsonObject(mapOf(
        "model" to model,
        "messages" to messages.map { mapOf("role" to it.role.name.lowercase(), "content" to it.content) },
        "stream" to false,
        "temperature" to temperature,
        "top_p" to topP,
        "max_tokens" to maxTokens
    ))
}

// 响应映射
fun ApiResponse.toChatResult(): ChatResult {
    val choice = choices.first()
    return ChatResult(
        message = ChatMessage(
            role = ChatRole.ASSISTANT,
            content = choice.message.content
        ),
        tokenUsage = TokenUsage(
            promptTokens = usage.promptTokens,
            completionTokens = usage.completionTokens,
            totalTokens = usage.totalTokens
        )
    )
}
```

---

## 4. 错误处理

### 4.1 HTTP 错误码映射

| HTTP | 错误代码 | 含义 | 项目 ChatError 映射 |
|------|---------|------|---------------------|
| 401 | — | Token 无效或过期 | `AUTH_FAILED` |
| 403 | `"forbidden"` | 无权限访问此端点 | `AUTH_FAILED` |
| 429 | `"rate_limited"` | 速率限制 | `RATE_LIMITED` |
| 429 | `"user_global_rate_limited:pro"` | 5 小时会话限制 | `RATE_LIMITED` |
| 5xx | — | 服务器错误 | `PROVIDER_UNAVAILABLE` |
| 超时 | — | 连接/读取超时 | `NETWORK_ERROR` |
| SSE 中断 | — | 流式传输中连接断开 | `PROTOCOL_ERROR` |

### 4.2 错误响应体

```json
{
  "error": {
    "message": "Rate limit exceeded. Please review our Terms of Service.",
    "code": "rate_limited"
  }
}
```

### 4.3 限流策略

| 计划 | 月 Chat 额度 | 说明 |
|------|-------------|------|
| Free | 50 次 | + 2000 行内补全 |
| Pro | 300 次 Premium | 基础模型无限 |
| Pro+ | 1,500 次 Premium | 基础模型无限 |

- Premium 请求消耗：Claude Opus 系列、GPT-4.5/5 系列、Agent 模式
- 基础模型（GPT-4.1、GPT-4o、GPT-5 mini）: 无限 Chat
- 计数器每月 1 日 0:00 UTC 重置
- 5 小时会话硬限制: `user_global_rate_limited:pro`

### 4.4 Android 端重试策略

```kotlin
// 对照 RetryPolicy
// 不可重试: AUTH_FAILED (401/403), PROTOCOL_ERROR
// 可重试: RATE_LIMITED (延迟后), NETWORK_ERROR, PROVIDER_UNAVAILABLE
fun shouldRetry(error: ChatError): Boolean = when (error) {
    ChatError.AUTH_FAILED, ChatError.PROTOCOL_ERROR -> false
    else -> true
}
```

---

## 5. 可用模型

### 5.1 推荐使用（含限流状态）

| 模型 | 类型 | 上下文 | 说明 |
|------|------|--------|------|
| `gpt-4.1` | 基础 | 128K | 默认推荐，无限 Chat，通用编程 |
| `gpt-4o` | 基础 | 128K | 多模态支持 |
| `gpt-5-mini` | 基础 | 128K | GPT-5 轻量，无限 Chat |
| `gpt-5` | Premium (1x) | 128K | 深度推理 |
| `claude-sonnet-4` | Premium (1x) | 128K | 结构化推理 |
| `claude-opus-4.5` | Premium (10x) | 200K | 最强推理 |
| `claude-haiku-4.5` | Premium (0.33x) | 128K | 高性价比快响 |
| `gemini-2.5-pro` | Premium (1x) | 128K | Google 深度推理 |

### 5.2 获取模型列表

```bash
curl 'https://api.githubcopilot.com/models' \
  -H 'authorization: Bearer COPILOT_JWT'
```

---

## 6. Copilot SDK（官方，2026年4月公开预览）

### 6.1 概述

GitHub 在 2026 年 4 月 2 日发布了 Copilot SDK，是目前**唯一官方支持**的 Copilot 编程集成方式。

- **不是原始 API** — 是一个 Agent 框架
- **支持语言**: Node.js/TypeScript, Python, Go, .NET, Java
- **核心能力**: 工具调用、流式输出、多轮会话、文件操作、BYOK
- **BYOK 模式**: 可使用自己的 OpenAI/Anthropic/Azure 等 API Key

### 6.2 与直接调 API 的对比

| 维度 | 直接调 API | Copilot SDK |
|------|-----------|-------------|
| 官方支持 | 否 | 是 |
| 稳定性 | 随时可能变 | 有版本管理 |
| 限流 | 激进（非 IDE 被限） | 按文档正常限制 |
| 灵活性 | 完全控制 | SDK 框架约束 |
| Android 适用 | 自实现 HTTP | 无 JVM SDK（待发布） |

### 6.3 Android 项目策略

目前 Copilot SDK 没有 JVM/Kotlin 版本，因此：
- **短期**: 使用本文档的 HTTP 直连方式
- **中期**: 关注 Copilot SDK JVM 版本发布
- **长期**: 通过 `ChatProvider` 接口抽象，SDK 发布后新增 `CopilotSDKAdapter` 即可无损切换

---

## 7. 安全注意事项

1. **OAuth Token 长期有效** — 必须存储在 Android Keystore + EncryptedDataStore，不落盘明文
2. **Copilot JWT 短期有效** — 仅内存缓存，每次启动重新换取
3. **日志脱敏** — 不记录完整 token 前缀 (`gho_`)，只记录后 4 位用于调试
4. **请求头中的 User-Agent** — 需模拟 VS Code，否则被限流更激进
5. **设备码授权** — 首次登录需要用户在浏览器输入 code，App 内需引导此流程（WebView 或 Chrome Custom Tab）

---

## 8. 参考资料

- [GitHub Copilot 可用模型列表](https://docs.github.com/en/copilot/reference/ai-models)
- [Copilot SDK 公开预览公告](https://github.blog/changelog/2026-04-02-copilot-sdk-in-public-preview/)
- [Copilot Agent LLM 端点文档](https://docs.github.com/en/enterprise-cloud@latest/copilot/how-tos/use-copilot-extensions/build-a-copilot-agent/use-copilots-llm)
- [Copilot REST API (管理用)](https://docs.github.com/en/rest/copilot?apiVersion=2026-03-10)
- [github-copilot-proxy 社区项目](https://github.com/dcai/github-copilot-proxy)
- [copilot-api-node20 社区项目](https://www.npmjs.com/package/copilot-api-node20)
