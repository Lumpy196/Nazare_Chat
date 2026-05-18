# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

An Android (Kotlin) AI chat assistant that calls LLM provider APIs directly from the client — no self-hosted gateway. Copilot API is the first provider target, with a secondary provider slot reserved.

Read `AI-客户端架构设计.md` for the full architecture design document. Read `docs/design-constraints.md` for UI design constraints (color, typography, spacing, animation, accessibility).

## Tech Stack

- **UI**: Jetpack Compose + Material 3
- **DI**: Hilt (Dagger)
- **Networking**: Retrofit + OkHttp (SSE for streaming in Sprint B)
- **DB**: Room
- **Async**: Kotlin Coroutines + Flow
- **Build**: Gradle Kotlin DSL + Version Catalog
- **Min SDK**: 31, **Target SDK**: 35
- **Package**: `com.nazare.assistant`

## Build Commands

```bash
./gradlew assembleDebug          # build debug APK
./gradlew assembleRelease        # build release APK
./gradlew test                   # run all unit tests
./gradlew :feature:feature-chat:testDebug  # run tests for specific module
```

## Module Structure

```
app/                            # Application shell, Hilt entry point, Compose nav host
core/
  core-model/                   # Pure Kotlin: domain entities (ChatRequest, ChatError, etc.)
  core-common/                  # Android lib: Result<T>, DispatcherProvider, extensions
  core-network/                 # ChatProvider interface, ProviderFactory, adapters, retry, auth
  core-database/                # Room entities, DAOs, AppDatabase
  core-observability/           # NazareLogger, PerformanceTracker, coroutine RequestId
  core-provider/                # AuthManager (EncryptedSharedPreferences), ProviderRepository
feature/
  feature-chat/                 # ChatScreen, ChatViewModel (MVI), SendMessageUseCase, ChatRepository
  feature-history/              # HistoryScreen, HistoryViewModel
  feature-settings/             # SettingsScreen, SettingsViewModel, SwitchProviderUseCase
build-logic/                    # Gradle convention plugins (android-library, -application, -hilt, -compose)
```

## Architecture

- **Pattern**: MVI — `ChatIntent → ChatViewModel → ChatUiState + ChatSideEffect`
- **ChatProvider interface**: two implementations — `CopilotProviderAdapter` (stub) and `SecondaryProviderAdapter` (DeepSeek API, full non-streaming)
- **DI**: `ProviderFactory` uses Dagger `@IntoMap` with custom `@ProviderKey` annotation to bind adapters
- **Call chain**: `ChatScreen → ChatViewModel → SendMessageUseCase → ChatRepository → ProviderFactory → ChatProvider`

## Sprint Status

Week 3 complete. All planned features delivered:
- SSE streaming: DeepSeek + ZhiPu + Claude full streaming chain with typing indicator, stop button, token usage display
- 3 Provider: DeepSeek/ZhiPu/Claude
- Provider auto-fallback: network/server errors trigger automatic provider switching (circular `ProviderId.next()`)
- Conversation management: new conversation, swipe-to-delete with confirmation dialog
- Message timestamps: HH:mm display on each message bubble
- AI provider config: model/temperature/maxTokens configurable per provider in Settings
- Model dropdown selector: ExposedDropdownMenuBox populated from ProviderId.availableModels
- Unit tests: ~77 tests covering streaming, error mapping, retry policy, provider factory, use cases
- Architecture score: 89/100, all TD items cleared

## Testing

### Unit Tests
```bash
./gradlew test                   # run all unit tests
```

### ADB On-Device Testing
- MCP server: `android-adb` (npx android-debug-bridge-mcp) — tap, text, screenshot, UI dump
- Test artifacts archived under `A:\Project\nazare_test_screenshots`
- Screen recording via scrcpy: `scrcpy -dNr <output.mp4> --time-limit <seconds>`

```bash
# Logcat streaming verification
adb logcat -s NAZARE_API:V NAZARE_RENDER:V -d

# Automated test token injection (survives pm clear)
adb shell "echo 'DEEPSEEK=sk-xxx' > /data/local/tmp/nazare_test_tokens.properties"
```

## Key Conventions

- Credentials never in BuildConfig, SharedPreferences, or plaintext logs — use `AuthManager`
- Exponential backoff via `RetryPolicy`: 1s, 2s, 4s, max 3 retries; AuthFailed and ProtocolError do not auto-retry
- `requestId` propagated through all layers via `RequestId` coroutine context element
- `Result<T>` (Success/Error/Loading) is the return type for async operations
- API keys in `local.properties` (gitignored) — never in source code
