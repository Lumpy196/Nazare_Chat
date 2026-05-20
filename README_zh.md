# Nazare Assistant

用 Kotlin、Jetpack Compose 和 OkHttp SSE 流式构建的多 Provider AI 聊天客户端。

<p align="center">
  <img src="docs/screenshots/01_chat_streaming.png" width="24%" alt="对话"/>
  <img src="docs/screenshots/02_navigation_drawer.png" width="24%" alt="导航"/>
  <img src="docs/screenshots/03_settings_providers.png" width="24%" alt="设置"/>
  <img src="docs/screenshots/04_history_delete.png" width="24%" alt="历史"/>
</p>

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
