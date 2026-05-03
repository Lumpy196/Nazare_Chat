# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

An Android (Kotlin) AI chat assistant that calls LLM provider APIs directly from the client — no self-hosted gateway. Copilot API is the first provider target, with a secondary provider slot reserved.

Read `AI-客户端架构设计.md` for the full architecture design document.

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
  core-provider/                # AuthManager (DataStore), ProviderRepository
feature/
  feature-chat/                 # ChatScreen, ChatViewModel (MVI), SendMessageUseCase, ChatRepository
  feature-history/              # HistoryScreen, HistoryViewModel
  feature-settings/             # SettingsScreen, SettingsViewModel, SwitchProviderUseCase
build-logic/                    # Gradle convention plugins (android-library, -application, -hilt, -compose)
```

## Architecture

- **Pattern**: MVI — `ChatIntent → ChatViewModel → ChatUiState + ChatSideEffect`
- **ChatProvider interface**: two implementations — `CopilotProviderAdapter` (stub) and `SecondaryProviderAdapter` (stub)
- **DI**: `ProviderFactory` uses Dagger `@IntoMap` with custom `@ProviderKey` annotation to bind adapters
- **Call chain**: `ChatScreen → ChatViewModel → SendMessageUseCase → ChatRepository → ProviderFactory → ChatProvider`

## Sprint Status

Currently Sprint A:
- Copilot non-streaming chain scaffolded but `CopilotProviderAdapter.nonStreamChat()` throws `NotImplementedError`
- Chat UI has 3 states: sending, success, error
- ChatViewModel handles SendMessage with correct MVI state transitions
- Room database has all 5 entity tables + DAOs
- AuthManager uses EncryptedDataStore for token storage
- App navigation wired with bottom bar (Chat / History / Settings)

## Key Conventions

- Credentials never in BuildConfig, SharedPreferences, or plaintext logs — use `AuthManager`
- Exponential backoff via `RetryPolicy`: 1s, 2s, 4s, max 3 retries; AuthFailed and ProtocolError do not auto-retry
- `requestId` propagated through all layers via `RequestId` coroutine context element
- `Result<T>` (Success/Error/Loading) is the return type for async operations
