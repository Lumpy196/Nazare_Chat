# Nazare Assistant

A multi-provider AI chat client built with Kotlin, Jetpack Compose, and OkHttp SSE streaming.

<p align="center">
  <img src="docs/screenshots/01_chat_streaming.png" width="24%" alt="Chat"/>
  <img src="docs/screenshots/02_navigation_drawer.png" width="24%" alt="Navigation"/>
  <img src="docs/screenshots/03_settings_providers.png" width="24%" alt="Settings"/>
  <img src="docs/screenshots/04_history_delete.png" width="24%" alt="History"/>
</p>

## Features

- **Multi-Provider**: DeepSeek, ZhiPu GLM, Claude — switch in Settings
- **Real-time Streaming**: SSE streaming with typing indicator and stop button
- **Conversations**: History with swipe-to-delete, timestamps, token usage display
- **Model Config**: Per-provider model, temperature, max-tokens tuning
- **Auto-Fallback**: Network errors automatically switch to backup provider
- **Material 3**: ModalNavigationDrawer, light/dark theming, message animations

## Quick Start

```bash
git clone https://github.com/Lumpy196/nazarchat.git
cd nazarchat
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

Configure API keys in Settings, or for automated testing:

```bash
adb shell "echo 'DEEPSEEK=sk-xxx' > /data/local/tmp/nazare_test_tokens.properties"
```

## Requirements

- Android 12+ (API 31) &middot; JDK 17+
- A DeepSeek or ZhiPu API key

## Contributing

Please see [CONTRIBUTING](CONTRIBUTING.md) and follow the
[Code of Conduct](CODE_OF_CONDUCT.md).

## Security

Report vulnerabilities privately via GitHub Security Advisories:
https://github.com/Lumpy196/Nazare_Chat/security/advisories

## License

Apache 2.0 — see [LICENSE](LICENSE)

> [中文文档](README_zh.md)
