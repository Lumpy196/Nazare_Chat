# Nazare Assistant

A multi-provider AI chat client built with Kotlin, Jetpack Compose, and OkHttp SSE streaming — calls LLM APIs directly from device, no backend required.

<p align="center">
  <img src="docs/screenshots/01_chat_streaming.png" width="24%" alt="Chat"/>
  <img src="docs/screenshots/02_navigation_drawer.png" width="24%" alt="Navigation"/>
  <img src="docs/screenshots/03_settings_providers.png" width="24%" alt="Settings"/>
  <img src="docs/screenshots/04_history_delete.png" width="24%" alt="History"/>
</p>

## Architecture

```mermaid
graph TD
    subgraph UI["Compose UI"]
        Chat["ChatScreen"]
        History["HistoryScreen"]
        Settings["SettingsScreen"]
    end

    subgraph Domain["feature-chat (MVI)"]
        VM["ChatViewModel<br/>StateFlow + Channel"]
        UC["StreamMessageUseCase"]
        Repo["ChatRepository"]
    end

    subgraph Network["core-network"]
        Factory["ProviderFactory<br/>@IntoMap"]
        DS["DeepSeekAdapter"]
        ZP["ZhipuAdapter"]
        CL["AnthropicAdapter"]
        Auth["AuthInterceptor<br/>per-request, stateless"]
        Retry["RetryPolicy<br/>1s/2s/4s"]
    end

    Chat -->|"Intent"| VM
    VM --> UC --> Repo --> Factory
    Factory --> DS & ZP & CL
    DS & ZP & CL -->|"SSE / HTTPS"| API["api.deepseek.com<br/>open.bigmodel.cn<br/>api.anthropic.com"]
```

## Module Dependencies

```mermaid
graph LR
    app["app"] --> fChat["feature-chat"]
    app --> fHist["feature-history"]
    app --> fConf["feature-settings"]
    fChat --> net["core-network"]
    fChat --> db["core-database"]
    fChat --> com["core-common"]
    fChat --> prov["core-provider"]
    fHist --> db
    fConf --> prov
    net --> model["core-model (pure Kotlin)"]
    db --> model
```

Direction: `feature → core` only. No upward or circular dependencies.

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
