# Changelog

All notable changes to Nazare Assistant are documented here.  
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

---

## [0.1.1] – 2026-05-19

### Added
- **2-provider chat**: DeepSeek and ZhiPu (GLM-4) — switchable at runtime.
- **SSE streaming**: real-time token display with typing indicator and stop button.
- **Provider auto-fallback**: network/server errors trigger automatic circular provider switching.
- **Conversation management**: create new conversations and swipe-to-delete with confirmation dialog.
- **Provider settings**: model, temperature, maxTokens, and model dropdown in Settings.
- **Secure credential storage**: API keys stored in `EncryptedSharedPreferences` (AES-256-GCM).

## [0.1.0] – 2026-05-19

### Added
- Initial release.
