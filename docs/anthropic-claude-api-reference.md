# Anthropic Claude Messages API 参考文档

## 一、与 OpenAI 协议的差异

**Claude API 不兼容 OpenAI 格式**。需要独立的 DTO。

| 维度 | OpenAI/DeepSeek/智谱 | Anthropic Claude |
|------|------|------|
| **Endpoint** | `POST /v1/chat/completions` | `POST /v1/messages` |
| **Base URL** | `api.deepseek.com` / `open.bigmodel.cn` | `api.anthropic.com` |
| **认证 Header** | `Authorization: Bearer sk-xxx` | `x-api-key: sk-ant-xxx` |
| **必选 Header** | 无额外 | `anthropic-version: 2023-06-01` |
| **System 提示** | `messages[0].role = "system"` | 顶层 `"system"` 字段 |
| **max_tokens** | 可选 | **必填** |
| **响应格式** | `choices[0].message.content` (字符串) | `content[0].text` (数组，可含多种块类型) |
| **流式事件** | `delta.content` (字符串) | `content_block_delta.delta.text` (多层嵌套) |
| **工具调用** | `tool_calls` 数组 | `content[]` 中的 `tool_use` 块 |
| **思考过程** | ❌ | ✅ `thinking` 块 (Opus/Sonnet) |
| **图片支持** | `image_url` | `content[]` 中的 `image` 块 (base64) |

---

## 二、API 基础信息

| 项目 | 值 |
|------|-----|
| **官方 Base URL** | `https://api.anthropic.com` |
| **Messages Endpoint** | `POST /v1/messages` |
| **认证方式** | `x-api-key: {API_KEY}` 或 `Authorization: Bearer {API_KEY}` |
| **API Key 格式** | `sk-ant-api03-` 开头 |
| **必选版本头** | `anthropic-version: 2023-06-01` |
| **协议兼容** | **不兼容 OpenAI** — 需独立 DTO |

---

## 三、模型矩阵

### 当前旗舰 (2026年4月)

| 模型 | API ID | 上下文 | 最大输出 | 输入价格 | 输出价格 |
|------|------|------|------|------|------|
| **Opus 4.7** | `claude-opus-4-7` | 1M | 128K | $5/1M | $25/1M |
| **Sonnet 4.6** | `claude-sonnet-4-6` | 1M | 64K | $3/1M | $15/1M |
| **Haiku 4.5** | `claude-haiku-4-5-20251001` | 200K | 64K | $1/1M | $5/1M |
| **Opus 4.5** | `claude-opus-4-5` | 200K | 32K | $5/1M | $25/1M |
| **Sonnet 4** | `claude-sonnet-4` | 1M | 64K | $3/1M | $15/1M |

### 推荐选择

| 场景 | 模型 |
|------|------|
| 日常编码/对话 | **Sonnet 4.6** — Opus 级智能，Sonnet 价格 |
| 复杂架构/深度推理 | **Opus 4.7** — 最强旗舰 |
| 低成本高频 | **Haiku 4.5** — $1/$5 |

---

## 四、请求格式

### 非流式

```json
POST https://api.anthropic.com/v1/messages
x-api-key: sk-ant-api03-xxx
anthropic-version: 2023-06-01
Content-Type: application/json

{
  "model": "claude-sonnet-4-6",
  "max_tokens": 4096,
  "temperature": 0.7,
  "system": "你是一个有用的助手。",
  "messages": [
    {"role": "user", "content": "你好"}
  ]
}
```

### 流式请求

```json
{
  "model": "claude-sonnet-4-6",
  "max_tokens": 4096,
  "stream": true,
  "messages": [...]
}
```

---

## 五、响应格式

### 非流式响应

```json
{
  "id": "msg_xxx",
  "type": "message",
  "role": "assistant",
  "model": "claude-sonnet-4-6",
  "content": [
    {
      "type": "text",
      "text": "你好！有什么可以帮助你的？"
    }
  ],
  "stop_reason": "end_turn",
  "stop_sequence": null,
  "usage": {
    "input_tokens": 10,
    "output_tokens": 8
  }
}
```

### 流式 SSE 事件序列

```
event: message_start
data: {"type":"message_start","message":{"id":"msg_xxx","model":"claude-sonnet-4-6","role":"assistant",...}}

event: content_block_start
data: {"type":"content_block_start","index":0,"content_block":{"type":"text","text":""}}

event: content_block_delta
data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"你好"}}

event: content_block_delta
data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"！"}}

event: content_block_stop
data: {"type":"content_block_stop","index":0}

event: message_delta
data: {"type":"message_delta","delta":{"stop_reason":"end_turn"},"usage":{"output_tokens":8}}

event: message_stop
data: {"type":"message_stop"}
```

### 关键差异 vs OpenAI SSE

| | OpenAI/DeepSeek SSE | Anthropic SSE |
|------|------|------|
| **文本来源** | `choices[0].delta.content` | `delta.text` (需先判断 `text_delta` 类型) |
| **事件类型** | 隐式 (`finish_reason=stop`→结束) | 显式 (`message_start→content_block_start/delta/stop→message_delta→message_stop`) |
| **结束判断** | `finish_reason: "stop"` | `message_stop` 事件 |
| **Token 用量** | 最后 chunk 的 `usage` | `message_start` 的 `input_tokens` + `message_delta` 的 `output_tokens` |

---

## 六、Kotlin DTO 设计

### 需要新建的 DTO (不可复用 OpenAI DTO)

```kotlin
// 请求体
data class AnthropicMessageRequest(
    val model: String,
    val maxTokens: Int,
    val temperature: Double = 0.7,
    val system: String? = null,
    val messages: List<AnthropicMessage>,
    val stream: Boolean = false
)

data class AnthropicMessage(
    val role: String,  // "user" | "assistant"
    val content: String
)

// 非流式响应
data class AnthropicMessageResponse(
    val id: String,
    val type: String,
    val role: String,
    val model: String,
    val content: List<AnthropicContentBlock>,
    val stopReason: String?,
    val usage: AnthropicUsage
)

data class AnthropicContentBlock(
    val type: String,   // "text" | "tool_use" | "thinking"
    val text: String?   // null for non-text blocks
)

data class AnthropicUsage(
    val inputTokens: Int,
    val outputTokens: Int
)

// 流式事件
sealed class AnthropicStreamEvent {
    data class MessageStart(val message: AnthropicStreamMessage) : AnthropicStreamEvent()
    data class ContentBlockStart(val index: Int, val contentBlock: AnthropicContentBlock) : AnthropicStreamEvent()
    data class ContentBlockDelta(val index: Int, val delta: AnthropicDelta) : AnthropicStreamEvent()
    data class ContentBlockStop(val index: Int) : AnthropicStreamEvent()
    data class MessageDelta(val delta: AnthropicMessageDelta, val usage: AnthropicUsage?) : AnthropicStreamEvent()
    data object MessageStop : AnthropicStreamEvent()
}

data class AnthropicDelta(
    val type: String,     // "text_delta" | "input_json_delta" | "thinking_delta"
    val text: String?,
    val partialJson: String?,
    val thinking: String?
)
```

### SSE 解析逻辑差异

现有 `DeepSeekProviderAdapter.streamChat()` 逐行读 `data:` → Gson 解析 → emit `ChatDelta`/`ChatDone`。

Claude 需要改为：逐行读 `event:` + `data:` → 按事件类型分派 → 只在 `text_delta` 时 emit `ChatDelta` → `message_stop` 时 emit `ChatDone`。

---

## 七、接入量估算

| 层 | 新增文件 | 估计行数 |
|------|------|------|
| DTO | `AnthropicMessages.kt` (请求+响应+事件) | ~80 行 |
| API Service | `AnthropicApiService.kt` (Retrofit 接口) | ~15 行 |
| Adapter | `AnthropicProviderAdapter.kt` | ~180 行 (SSE 解析更复杂) |
| NetworkModule | 修改: +service +@IntoMap | ~10 行 |
| NetworkConstants | 修改: +ANTHROPIC_BASE_URL | ~3 行 |
| ProviderId | 修改: +CLAUDE 枚举 | ~8 行 |
| **合计** | **4 新建 + 3 修改** | **~300 行** |

### 与接入智谱的对比

| | 智谱 | Claude |
|------|------|------|
| DTO 复用 | ✅ (OpenAI) | ❌ (需新建) |
| Adapter 代码 | ~150 行 (复刻 DeepSeek) | ~180 行 (SSE 逻辑不同) |
| 接入难度 | 低 | **中** |
| 流式 SSE | 同 DeepSeek | 需独立解析 |

---

## 八、速率限制

| 套餐 | RPM | TPM 输入 | TPM 输出 |
|------|------|------|------|
| **Build Tier 1** | 50 | 20,000 | 8,000 |
| **Build Tier 2** | 1,000 | 40,000 | 16,000 |
| **Build Tier 3** | 2,000 | 80,000 | 32,000 |
| **Build Tier 4** | 4,000 | 160,000 | 64,000 |
| **Scale Tier** | 5,000+ | 400,000+ | 160,000+ |

- 错误码 429 → 速率限制，指数退避重试
- 错误码 529 → 服务过载，增加退避

## 九、关键链接

- [Anthropic API 文档](https://docs.anthropic.com)
- [模型概览](https://platform.claude.com/docs/en/about-claude/models/overview)
- [Messages API 参考](https://docs.anthropic.com/en/api/messages)
- [流式指南](https://docs.anthropic.com/en/api/messages-streaming)
