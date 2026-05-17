# 智谱AI BigModel API 参考文档

## 一、API 基础信息

| 项目 | 值 |
|------|-----|
| **Base URL** | `https://open.bigmodel.cn/api/paas/v4` |
| **Chat Completions** | `POST /chat/completions` (拼接为 `/v1` 风格的兼容路径亦可) |
| **协议兼容** | 完全兼容 OpenAI Chat Completions |
| **认证方式** | `Authorization: Bearer {API_KEY}` |
| **API Key 格式** | `sk-` 开头，在 [智谱AI 控制台](https://bigmodel.cn) 获取 |
| **SDK 兼容** | OpenAI SDK ≥ 1.0.0，修改 base_url 即可 |

---

## 二、语言模型矩阵

### 付费模型 (按量计费，统一 Token 总量价格)

| 模型 ID | 定位 | 上下文 | 单价 (元/百万 Tokens) | 流式 |
|------|------|------|------|------|
| `glm-4-plus` | 高智能旗舰 | 128K | 5 | ✅ |
| `glm-4-air-250414` | 高性价比基座 | 128K | 0.5 | ✅ |
| `glm-4-airx` | 极速推理版 | 8K | 10 | ✅ |
| `glm-4-long` | 超长文本 | 1M | 1 | ✅ |
| `glm-4-flashx-250414` | 高速低价 | 128K | 0.1 | ✅ |
| `glm-z1-air` | 推理模型·性价比 | 128K | 0.5 | ✅ |
| `glm-z1-airx` | 推理模型·极速 | 32K | 5 | ✅ |
| `glm-z1-flashx` | 推理模型·高速低价 | 128K | 0.1 | ✅ |

### 免费模型

| 模型 ID | 类型 | 上下文 |
|------|------|------|
| `glm-4-flash-250414` | 语言模型 | 128K |
| `glm-z1-flash` | 推理模型 | 128K |
| `glm-4v-flash` | 视觉理解 | 4K |

### 推荐接入模型 (按优先级)

| 优先级 | 模型 ID | 适用场景 |
|------|------|------|
| **1** | `glm-4-flash-250414` | **默认免费模型**，日常对话首选 |
| **2** | `glm-4-plus` | 复杂推理、高质量生成 |
| **3** | `glm-4-air-250414` | 高性价比，tokens/元最优 |
| **4** | `glm-4-long` | 超长上下文 (1M tokens) |

---

## 三、请求格式

### 非流式请求

```json
POST https://open.bigmodel.cn/api/paas/v4/chat/completions
Content-Type: application/json
Authorization: Bearer sk-your-api-key

{
  "model": "glm-4-flash-250414",
  "messages": [
    {"role": "system", "content": "你是一个有用的助手。"},
    {"role": "user", "content": "你好"}
  ],
  "max_tokens": 4096,
  "temperature": 0.7,
  "top_p": 1.0,
  "stream": false
}
```

### 流式请求 (SSE)

```json
{
  "model": "glm-4-flash-250414",
  "messages": [...],
  "stream": true
}
```

响应格式：`text/event-stream`，每行 `data: {json}\n\n`，兼容 OpenAI SSE 格式。

### 与 DeepSeek 差异

| 参数 | DeepSeek | 智谱 BigModel |
|------|------|------|
| Base URL | `https://api.deepseek.com/v1` | `https://open.bigmodel.cn/api/paas/v4` |
| 默认免费模型 | `deepseek-v4-flash` | `glm-4-flash-250414` |
| 计费方式 | Token 总量 | Token 总量 (不区分输入/输出) |
| Batch API 折扣 | — | 50% off |

---

## 四、响应格式

### 非流式

```json
{
  "id": "chatcmpl-xxx",
  "object": "chat.completion",
  "created": 1700000000,
  "model": "glm-4-flash-250414",
  "choices": [{
    "index": 0,
    "message": {
      "role": "assistant",
      "content": "你好！有什么可以帮助你的？"
    },
    "finish_reason": "stop"
  }],
  "usage": {
    "prompt_tokens": 10,
    "completion_tokens": 8,
    "total_tokens": 18
  }
}
```

### 流式 SSE Chunk

```json
{
  "id": "chatcmpl-xxx",
  "object": "chat.completion.chunk",
  "created": 1700000000,
  "model": "glm-4-flash-250414",
  "choices": [{
    "index": 0,
    "delta": {
      "role": "assistant",
      "content": "你好"
    },
    "finish_reason": null
  }]
}
```

终结 chunk 包含 `"finish_reason": "stop"` 和 `usage` 字段。

---

## 五、速率限制

### 并发限制 (按权益等级)

| 等级 | glm-4-plus | glm-4-air | glm-4-flashx | glm-4-flash |
|------|------|------|------|------|
| **V0** | 50 | 50 | 50 | 50 |
| **V1** | 100 | 100 | 100 | 100 |
| **V2** | 300 | 300 | 300 | 300 |
| **V3** | 500 | 500 | 500 | 500 |

> 限流以 **并发请求数** (同一时刻处理中的请求) 为维度，而非 QPS。

### 错误码

| 错误码 | 含义 | 处理 |
|------|------|------|
| **1302** | 达到速率限制 | 降低并发，指数退避重试 |
| **1305** | 模型访问量过大 | 稍后重试，增加退避间隔 |

### 高峰期

- 工作日 15:00-18:00 限流更严格
- Coding Plan 用户受 5 小时周期额度限制

---

## 六、Gson DTO 映射 (Kotlin)

智谱 API 的请求/响应格式与 DeepSeek (OpenAI 兼容) 相同，现有的 `OpenAiChatRequest` / `OpenAiChatResponse` / `OpenAiStreamChunk` DTO 可**直接复用**，仅需新增 `ProviderId.ZHIPU` 枚举和 adapter。

### 需要新增的 ProviderId

```kotlin
ZHIPU(
    supportsStreaming = true,
    defaultModel = "glm-4-flash-250414",
    availableModels = listOf(
        "glm-4-flash-250414",
        "glm-4-plus",
        "glm-4-air-250414",
        "glm-4-long",
        "glm-z1-flash"
    )
)
```

### 需要新增的 Adapter

```kotlin
// ZhipuProviderAdapter — 与 DeepSeekProviderAdapter 几乎相同
// 差异点:
//   1. base URL: https://open.bigmodel.cn/api/paas/v4
//   2. stream URL: https://open.bigmodel.cn/api/paas/v4/chat/completions
//   3. Auth token: 通过 AuthManager.getToken("ZHIPU") 获取
```

### 需要更新的 NetworkModule

```kotlin
@Provides @IntoMap @ProviderKey(ProviderId.ZHIPU)
fun bindZhipuProvider(adapter: ZhipuProviderAdapter): ChatProvider = adapter
```

### 需要更新的 SettingsScreen

- 新增 ZHIPU 的 RadioButton
- 新增 ZHIPU 的 API token 配置
- 新增 ZHIPU 的模型下拉选择

---

## 七、关键链接

- [定价页](https://bigmodel.cn/pricing)
- [API 文档](https://docs.bigmodel.cn)
- [速率限制](https://docs.bigmodel.cn/cn/api/rate-limit)
- [速率限制查询](https://bigmodel.cn/usercenter/proj-mgmt/rate-limits)
- [用户权益](https://bigmodel.cn/usercenter/equity-mgmt/user-rights)

---

## 八、Token 估算

- 1 token ≈ 1.6 个汉字
- 1 token ≈ 4 个英文字符 (与 DeepSeek 的 `/4` 估算相同)
- 现有 `estimateToken` 的 `content.length / 4` 公式可复用
