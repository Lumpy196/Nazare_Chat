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

Currently Week 2 complete, entering Week 3 (SSE streaming):
- SecondaryProviderAdapter: DeepSeek API non-streaming chain fully working
- CopilotProviderAdapter: stub (`nonStreamChat()` throws `NotImplementedError`)
- Chat UI: sending / success / error / retrying (weak-network auto-retry)
- ChatViewModel: full MVI with NetworkMonitor auto-retry, Regenerate, Cancel, SwitchProvider
- Room database: 5 entity tables + DAOs, persistence verified across restarts
- AuthManager: EncryptedSharedPreferences (Android Keystore + AES-256-GCM)
- SettingsScreen: provider switching + token config with save confirmation + status indicator
- App navigation: ModalNavigationDrawer sidebar (Chat / History / Settings)

## Key Conventions

- Credentials never in BuildConfig, SharedPreferences, or plaintext logs — use `AuthManager`
- Exponential backoff via `RetryPolicy`: 1s, 2s, 4s, max 3 retries; AuthFailed and ProtocolError do not auto-retry
- `requestId` propagated through all layers via `RequestId` coroutine context element
- `Result<T>` (Success/Error/Loading) is the return type for async operations
- ADB on-device test artifacts (screenshots, UI dumps, logs, screen recordings, etc.) are archived under `A:\Project\nazare_test_screenshots`, organized as `<date>_<sprint>_<scenario>` subdirectories, e.g. `2026-05-11_w2d5_network-retry/`
- Screen recording via scrcpy (MediaProjection API, works on ColorOS where `screenrecord` is unavailable): `scrcpy -dNr <output.mp4> --time-limit <seconds>` (use `-d` for USB device, `-N` no-display, `-r` record)
