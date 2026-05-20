# Nazare Assistant

用 Kotlin、Jetpack Compose 和 OkHttp SSE 流式构建的多 Provider AI 聊天客户端 — 从设备直连大模型，不依赖后端。

<p align="center">
  <img src="docs/screenshots/01_chat_streaming.png" width="24%" alt="对话"/>
  <img src="docs/screenshots/02_navigation_drawer.png" width="24%" alt="导航"/>
  <img src="docs/screenshots/03_settings_providers.png" width="24%" alt="设置"/>
  <img src="docs/screenshots/04_history_delete.png" width="24%" alt="历史"/>
</p>

## 架构

```mermaid
graph TD
    subgraph UI["Compose 界面层"]
        Chat["ChatScreen · 对话"]
        History["HistoryScreen · 历史"]
        Settings["SettingsScreen · 设置"]
    end

    subgraph Domain["feature-chat · MVI 业务层"]
        VM["ChatViewModel<br/>StateFlow + Channel"]
        UC["StreamMessageUseCase"]
        Repo["ChatRepository"]
    end

    subgraph Network["core-network · 网络层"]
        Factory["ProviderFactory<br/>@IntoMap 多 Provider 注册"]
        DS["DeepSeekAdapter"]
        ZP["ZhipuAdapter"]
        CL["AnthropicAdapter"]
        Auth["AuthInterceptor<br/>无状态 · 每请求独立注入"]
        Retry["RetryPolicy<br/>指数退避 1s/2s/4s"]
    end

    Chat -->|"Intent 意图"| VM
    VM --> UC --> Repo --> Factory
    Factory --> DS & ZP & CL
    DS & ZP & CL -->|"SSE / HTTPS"| API["api.deepseek.com<br/>open.bigmodel.cn<br/>api.anthropic.com"]
```

## 模块依赖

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
    net --> model["core-model · 纯 Kotlin"]
    db --> model
```

单向依赖：`feature → core`，无反向或循环依赖。

## 功能

- **多 Provider 切换**：DeepSeek / 智谱 GLM / Claude，在设置中一键切换
- **实时流式输出**：SSE 逐 token 显示，打字指示器 + 停止按钮
- **对话管理**：新建对话 / 滑动删除 / 确认弹窗 / 时间戳
- **Token 用量显示**：每次回复后展示 prompt/completion token 统计
- **模型参数配置**：每 Provider 独立配置 Model、Temperature、Max-Tokens
- **自动回退**：主 Provider 不可用时自动切换到备用 Provider
- **Material 3**：ModalNavigationDrawer 侧边导航 · 浅色/深色主题 · 消息渐入动画

## 快速开始

```bash
git clone https://github.com/Lumpy196/nazarchat.git
cd nazarchat
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

在设置页手动配置 API Key，或通过 ADB 注入测试 token（仅 Debug 版）：

```bash
adb shell "echo 'DEEPSEEK=sk-xxx' > /data/local/tmp/nazare_test_tokens.properties"
```

## 环境要求

- Android 12+ (API 31) &middot; JDK 17+
- DeepSeek 或智谱 API Key

## 贡献指南

请阅读 [CONTRIBUTING](CONTRIBUTING.md)，并遵守
[Code of Conduct](CODE_OF_CONDUCT.md)。

## 安全报告

请通过 GitHub Security Advisories 私密报告安全问题：
https://github.com/Lumpy196/Nazare_Chat/security/advisories

## 开源协议

Apache 2.0 — 详见 [LICENSE](LICENSE)

> [English](README.md)
