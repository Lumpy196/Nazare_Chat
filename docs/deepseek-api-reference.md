# DeepSeek API 参考文档

> DeepSeek 提供**官方公开 API**，完全兼容 OpenAI SDK，无需逆向工程。适合作为项目的 Secondary Provider。

## 1. 认证

### 1.1 API Key 获取

1. 注册 [platform.deepseek.com](https://platform.deepseek.com)
2. 充值最低 $2（否则返回 `402 Insufficient Balance`）
3. 在 API Keys 页面创建 key（推荐项目级 key 而非账户级）
4. 新用户赠送 500 万免费 tokens

### 1.2 请求头

```
Authorization: Bearer <DEEPSEEK_API_KEY>
Content-Type: application/json
```

仅需 Bearer token，无需 OAuth、无需多层 token 交换。这是与 Copilot API 最大的差异——DeepSeek 是标准 SaaS API，认证极简。

### 1.3 Android 端存储

```kotlin
// AuthManager.saveToken("deepseek", apiKey)
// AuthInterceptor.setToken(apiKey)
// 单层 token，无需刷新逻辑
```

---

## 2. API 端点

### 2.1 Base URL

```
https://api.deepseek.com
```

### 2.2 端点列表

| 方法 | 路径 | 说明 |
|------|------|------|
| `POST` | `/v1/chat/completions` | 聊天补全（OpenAI 兼容） |
| `POST` | `/chat/completions` | 同上，短路径 |
| `POST` | `/beta/completions` | FIM 文本补全（Beta） |
| `POST` | `/anthropic/v1/messages` | Anthropic Messages API 兼容 |

### 2.3 OpenAI SDK 兼容

可直接使用 OpenAI SDK，仅需修改 `base_url`：

```python
from openai import OpenAI
client = OpenAI(
    api_key="sk-xxx",
    base_url="https://api.deepseek.com"
)
```

对于 Android/Kotlin，这意味着可直接使用 Retrofit + OpenAI 格式的请求/响应模型。

---

## 3. Chat Completions API

### 3.1 端点

```
POST https://api.deepseek.com/v1/chat/completions
```

### 3.2 请求体

```json
{
  "model": "deepseek-v4-pro",
  "messages": [
    { "role": "system", "content": "You are a helpful assistant." },
    { "role": "user", "content": "Hello!" }
  ],
  "stream": false,
  "temperature": 1.0,
  "top_p": 1.0,
  "max_tokens": 4096,
  "thinking": { "type": "disabled" }
}
```

### 3.3 完整参数列表

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `model` | string | **是** | 模型 ID |
| `messages` | array | **是** | `[{role, content}]` 对话历史 |
| `stream` | boolean | 否 | 启用 SSE 流式输出 |
| `temperature` | float (0-2) | 否 | 采样温度，**推荐 1.0**（不要套用 GPT 的 0.7） |
| `top_p` | float (0-1) | 否 | Nucleus sampling，**推荐 1.0** |
| `max_tokens` | int (1-131072) | 否 | 最大输出 token |
| `stop` | string/array | 否 | 最多 4 个停止词 |
| `frequency_penalty` | float (-2.0 to 2.0) | 否 | 重复 token 惩罚 |
| `presence_penalty` | float (-2.0 to 2.0) | 否 | 重复主题惩罚 |
| `thinking` | object | 否 | `{"type": "enabled"}` 或 `{"type": "disabled"}` |
| `thinking_mode` | string | 否 | `non-thinking`, `thinking`, `thinking_max` |
| `reasoning_effort` | string | 否 | `high`, `medium`, `low` |
| `response_format` | object | 否 | `{"type": "json_object"}` 开启 JSON 模式 |
| `tools` | array | 否 | Function calling 工具定义（OpenAI 兼容） |
| `tool_choice` | string/object | 否 | `"none"`, `"auto"`, `"required"` |

### 3.4 非流式响应

```json
{
  "id": "chatcmpl-xxx",
  "object": "chat.completion",
  "created": 1718500000,
  "model": "deepseek-v4-pro",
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
    "total_tokens": 23,
    "prompt_tokens_details": {
      "cached_tokens": 0
    }
  }
}
```

**特殊字段**: `usage.prompt_tokens_details.cached_tokens` — DeepSeek 支持自动上下文缓存，缓存命中的输入 token 费用为原价 1/10。

### 3.5 流式响应 (SSE)

与 OpenAI 格式完全相同：

```
data: {"id":"chatcmpl-xxx","object":"chat.completion.chunk","created":1718500000,"model":"deepseek-v4-pro","choices":[{"index":0,"delta":{"content":"Hello"},"finish_reason":null}]}

data: {"id":"chatcmpl-xxx","object":"chat.completion.chunk","created":1718500000,"model":"deepseek-v4-pro","choices":[{"index":0,"delta":{"content":"!"},"finish_reason":null}]}

data: [DONE]
```

**解析规则**:
1. 以 `\n` 分割缓冲区
2. 跳过空行和 `data: [DONE]`
3. `data: ` 前缀行 → JSON.parse
4. 累积 `choices[0].delta.content`
5. 首 chunk 包含 `delta.role: "assistant"`（thinking 模式下首 chunk 为 `delta.thinking_content`）
6. 末 chunk 的 `finish_reason` 为 `"stop"` 或 `"length"`

**V4 特殊**: 当 `thinking` 启用时，delta 中会先出现 `thinking_content` 字段（思维链），再出现 `content` 字段（最终回答）。

### 3.6 Android 数据类映射

```kotlin
// 请求映射 — 与 Copilot 几乎相同，仅差异在 model 名称和 thinking 字段
fun ChatRequest.toDeepSeekBody(): JsonObject {
    val body = mutableMapOf(
        "model" to model,
        "messages" to messages.map {
            mapOf("role" to it.role.name.lowercase(), "content" to it.content)
        },
        "stream" to false,
        "temperature" to temperature,
        "top_p" to topP,
        "max_tokens" to maxTokens
    )
    return JsonObject(body)
}

// 响应映射 — 与 Copilot 完全相同
fun DeepSeekResponse.toChatResult(): ChatResult { ... }
```

---

## 4. 模型

### 4.1 当前模型（2026年4月）

| 模型 ID | 架构 | 上下文 | 最大输出 | Thinking | 定位 |
|---------|------|--------|---------|-----------|------|
| `deepseek-v4-pro` | 1.6T 总参 / 49B 激活 | 1M | 384K | 支持 | 旗舰，最强推理 |
| `deepseek-v4-flash` | 284B 总参 / 13B 激活 | 1M | 384K | 支持 | 轻量高效，替代 V3 |

### 4.2 即将废弃的旧模型名

| 旧名称 | 映射到 | 废弃日期 |
|--------|--------|----------|
| `deepseek-chat` | `deepseek-v4-flash` (non-thinking) | 2026-07-24 |
| `deepseek-reasoner` | `deepseek-v4-flash` (thinking) | 2026-07-24 |

> **建议**：新项目直接使用 `deepseek-v4-flash` 和 `deepseek-v4-pro`，不要依赖旧名称。

### 4.3 模型对比

| 维度 | V4-Flash | V4-Pro |
|------|----------|--------|
| 参数规模 | 284B / 13B 激活 | 1.6T / 49B 激活 |
| 推理深度 | 中 | 极强 (thinking_max) |
| 响应速度 | 快 | 较慢 |
| 价格 | 极低 | 当前 2.5 折优惠 |
| 适用场景 | 日常对话、代码生成 | 复杂推理、数学、大项目分析 |

### 4.4 定价（人民币/百万 tokens）

| 模型 | 输入（缓存命中） | 输入（缓存未命中） | 输出 |
|------|-----------------|-------------------|------|
| `deepseek-v4-flash` | ¥0.02 | ¥1.00 | ¥2.00 |
| `deepseek-v4-pro` | ¥0.025 (2.5折) | ¥3.00 (2.5折) | ¥6.00 (2.5折) |

- V4-Pro 2.5 折优惠延期至 **2026年5月31日**（原价：输入 ¥12，输出 ¥24）
- 缓存命中价格仅为缓存未命中的 **1/50 ~ 1/100**
- 北京时间 **00:30-08:30** 优惠时段，负载更低

---

## 5. 错误处理

### 5.1 HTTP 错误码映射

| HTTP | 错误类型 | 含义 | 项目 ChatError 映射 |
|------|---------|------|---------------------|
| 400 | `invalid_request_error` | 参数错误（如 token 超限） | `PROTOCOL_ERROR` |
| 401 | `authentication_error` | API Key 无效 | `AUTH_FAILED` |
| 402 | `insufficient_balance` | 余额不足 | `AUTH_FAILED` |
| 422 | `invalid_request_error` | 参数格式问题 | `PROTOCOL_ERROR` |
| 429 | `rate_limit_exceeded` | 请求限流 | `RATE_LIMITED` |
| 500 | `server_error` | 服务器内部错误 | `PROVIDER_UNAVAILABLE` |
| 503 | `server_overloaded` | 服务器繁忙 | `PROVIDER_UNAVAILABLE` |

### 5.2 错误响应体

```json
{
  "error": {
    "message": "Invalid request: prompt exceeds max length",
    "type": "invalid_request_error",
    "param": "prompt",
    "code": "context_length_exceeded"
  }
}
```

### 5.3 限流特点

- **动态限流**：没有固定的 X RPM 硬限制，基于系统总负载 + 用户短期用量动态调整
- 突发高频请求或高峰期可能触发 429 或 503
- 建议：指数退避重试 1s/2s/4s（项目已有的 `RetryPolicy` 完全匹配）

### 5.4 重试策略与项目适配

```kotlin
// DeepSeek 的限流模型与项目 RetryPolicy 完全兼容
// 可重试: 429 (RATE_LIMITED), 500/503 (PROVIDER_UNAVAILABLE), 超时 (NETWORK_ERROR)
// 不可重试: 401/402 (AUTH_FAILED), 400/422 (PROTOCOL_ERROR)
fun shouldRetry(error: ChatError): Boolean = when (error) {
    ChatError.AUTH_FAILED, ChatError.PROTOCOL_ERROR -> false
    else -> true
}
```

---

## 6. FIM 补全（Beta）

### 6.1 端点

```
POST https://api.deepseek.com/beta/completions
```

### 6.2 功能说明

Fill-In-the-Middle：给定前缀 (`prompt`) 和后缀 (`suffix`)，模型生成中间内容。适合 IDE 代码补全场景。

### 6.3 请求示例

```json
{
  "model": "deepseek-v4-pro",
  "prompt": "def fibonacci(n):\n    ",
  "suffix": "\n    return result",
  "max_tokens": 256,
  "temperature": 0.2
}
```

---

## 7. Function Calling

### 7.1 工具定义

完全兼容 OpenAI tool calling 格式：

```json
{
  "model": "deepseek-v4-pro",
  "messages": [{"role": "user", "content": "北京今天几度？"}],
  "tools": [
    {
      "type": "function",
      "function": {
        "name": "get_weather",
        "description": "获取指定城市的当前天气",
        "parameters": {
          "type": "object",
          "properties": {
            "city": {"type": "string"},
            "unit": {"type": "string", "enum": ["celsius", "fahrenheit"]}
          },
          "required": ["city"]
        }
      }
    }
  ],
  "tool_choice": "auto"
}
```

### 7.2 JSON 模式

```json
{
  "model": "deepseek-v4-pro",
  "messages": [
    {"role": "system", "content": "输出 JSON 格式的用户信息"},
    {"role": "user", "content": "姓名张三，年龄25"}
  ],
  "response_format": {"type": "json_object"}
}
```

要求：system/user prompt 中必须包含 "json" 字样。

---

## 8. DeepSeek 与 Copilot 对比

| 维度 | DeepSeek | Copilot |
|------|----------|---------|
| API 类型 | 官方公开 SaaS API | 逆向私有 API |
| 认证 | 单个 API Key (Bearer) | OAuth Device Flow → 两层 token |
| SDK 兼容 | OpenAI SDK 直接可用 | 需自建 HTTP 层 |
| 限流 | 动态，较宽松 | 激进，非 IDE UA 被严格限制 |
| 稳定性 | 有 SLA 保障 | 随时可能变化 |
| 价格 | V4-Flash ¥1/百万输入 token | 需 Copilot 订阅 ($10-39/月) |
| 模型选择 | V4 系列 | GPT + Claude + Gemini 全系 |
| 上下文 | 1M tokens | 模型相关 (128K-1M) |
| 推荐角色 | **Primary Provider**（首选） | Secondary / 备用 |

---

## 9. SecondaryProviderAdapter 实现要点

DeepSeek 更适合作为 `SecondaryProviderAdapter` 的首个真实实现：

```kotlin
// core/network/.../SecondaryProviderAdapter.kt
@Singleton
class SecondaryProviderAdapter @Inject constructor(
    private val authManager: AuthManager,  // 读取 DeepSeek API Key
    private val okHttpClient: OkHttpClient
) : ChatProvider {

    override val id: ProviderId = ProviderId.SECONDARY

    private val apiBaseUrl = "https://api.deepseek.com"

    // 比 Copilot 简单：单层 token，OpenAI-兼容格式
    override suspend fun nonStreamChat(request: ChatRequest): ChatResult {
        val apiKey = authManager.getToken("deepseek") ?: throw AuthException()
        // POST /v1/chat/completions
        // Authorization: Bearer $apiKey
        // body: OpenAI-兼容 JSON
    }
}
```

**为什么 DeepSeek 适合先实现**：
1. 标准 API — 无需处理 OAuth device flow
2. OpenAI 兼容 — Retrofit + Gson 直接映射
3. 文档完善 — 官方维护，不会突然变更
4. 价格低 — 开发测试成本极小

---

## 10. 参考资料

- [DeepSeek API 官方文档](https://api-docs.deepseek.com/zh-cn/)
- [DeepSeek 平台](https://platform.deepseek.com)
- [错误码参考](https://api-docs.deepseek.com/zh-cn/quick_start/error_codes)
- [JSON Output 指南](https://api-docs.deepseek.com/guides/json_mode)
- [FIM Completion Beta](https://api-docs.deepseek.com/api/create-completion)
- [V4 API 发布公告](https://api-docs.deepseek.com/zh-cn/updates)
