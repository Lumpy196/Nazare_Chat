# Sprint E — 严格复评整改（2026-05-19 复评 71/100）

> 基于 `project-architecture-assessment-2026-05-19.md` 第 8 节复评记录

## 阻断项（必须修复才能发布）

### E-1 Release R8 构建失败
- **现象**: `minifyReleaseWithR8` 缺 `com.google.errorprone.annotations.*`
- **文件**: `app/build.gradle.kts` → 添加 `implementation("com.google.errorprone:error_prone_annotations:2.23.0")`
- **验收**: `./gradlew assembleRelease` 成功

### E-2 Lint 权限门禁失败
- **现象**: `NetworkMonitor` 用 `ConnectivityManager` 触发 `MissingPermission`
- **文件**: `AndroidManifest.xml` → 添加 `<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"/>`
- **验收**: `./gradlew lint` 无 MissingPermission 错误

### E-3 Fallback 成功后 UI 未同步
- **现象**: fallback 成功只写 DB，`_uiState.messages` 仍为流式占位空文本
- **文件**: `ChatViewModel.kt` streamMessageInternal catch → fallback 成功后回写 messages
- **验收**: 回退场景 UI 正确显示回退结果

## 遗留修复项

### E-4 P0-1 鉴权注入一致性
- Retrofit 非流式请求未注入 `X-Nazare-RID` header
- **文件**: 3 个 adapter → Retrofit 调用前 stageToken，finally 中 clearToken
- **验收**: 并发场景测试通过

### E-5 CI 门禁文件确认
- 已创建 `.github/workflows/ci.yml` 但复评未发现（可能路径或格式问题）
- **验收**: workflow 文件存在且语法正确

## 执行顺序（单线程，不可跳步）
1. E-2 (lint)
2. E-1 (R8)
3. E-3 (fallback UI)
4. E-4 (P0-1 鉴权)
5. E-5 (CI 确认)
6. 构建 + 测试 + 实机
