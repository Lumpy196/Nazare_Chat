# Changelog

All notable changes to Nazare Assistant are documented here.  
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

---

## [0.1.0] – 2026-05-19

### Added
- **3-provider chat**: DeepSeek, ZhiPu (GLM-4), and Claude (Anthropic) — switchable at runtime.
- **SSE streaming**: real-time token-by-token display with typing indicator and stop button.
- **Provider auto-fallback**: network/server errors trigger automatic circular provider switching.
- **Conversation management**: create new conversations, swipe-to-delete with confirmation dialog.
- **Message timestamps**: HH:mm display on every message bubble.
- **Provider configuration**: model, temperature, and maxTokens configurable per provider in Settings.
- **Model selector**: dropdown populated from each provider's available model list.
- **Token usage display**: input/output token counts shown after each response.
- **Secure credential storage**: API keys stored in `EncryptedSharedPreferences` (AES-256-GCM); never written to logs or `BuildConfig`.
- **Retry policy**: exponential back-off (1 s / 2 s / 4 s, max 3 retries); `AuthFailed` and `ProtocolError` are not retried.
- **Room persistence**: conversations and messages are stored locally and survive process death.
- **MVI architecture**: `ChatIntent → ChatViewModel → ChatUiState + ChatSideEffect` across all feature modules.
- **~77 unit tests** covering streaming, error mapping, retry policy, provider factory, and use cases.
