# 整改清单 & Sprint D 开发计划

> 基于 `project-architecture-assessment-2026-05-19.md`（综合评分 75/100）

## Sprint D-1：发布前整改（P0 — 4 项）

### D-1.1 修复 AuthInterceptor 全局可变 token 并发串号风险

**文件**: `AuthInterceptor.kt`, 3 个 Adapter
**方案**: 移除 `setToken()` 全局状态，改为 adapter 内直接构造带鉴权的 OkHttp Request
**验收**: 并发请求测试通过，token 不串号

### D-1.2 Release 网络日志脱敏

**文件**: `NetworkModule.kt`
**方案**: `HttpLoggingInterceptor.Level.HEADERS` 仅在 `BuildConfig.DEBUG` 启用；Release 使用 `Level.BASIC` 或引入自定义 Logger 抹除 `Authorization`/`x-api-key` 头部
**验收**: Release APK 的 logcat 不含 API key 明文

### D-1.3 测试 token 回退路径隔离

**文件**: `AuthManager.kt`
**方案**: `getTestToken()` 增加 `BuildConfig.DEBUG` 守卫
**验收**: Release 版不读取 `/data/local/tmp/` 文件

### D-1.4 数据库 migration 修复

**文件**: `DatabaseModule.kt`, 新增 `AppMigrations.kt`
**方案**: 移除 `fallbackToDestructiveMigration()`，补齐当前 schema version 的真实 migration 路径
**验收**: 安装新版不丢失现有数据

---

## Sprint D-2：工程化加固（P1 — 3 项）

### D-2.1 Provider 选择持久化

**文件**: `ProviderRepository.kt`, `AuthManager.kt`
**方案**: 将 `currentProvider` 写入 EncryptedSharedPreferences，重启后恢复
**验收**: 选择 ZhiPu → 杀进程重启 → 仍为 ZhiPu

### D-2.2 集成测试补充

**文件**: 新增 `*IntegrationTest.kt`
- SSE 异常恢复测试
- Provider fallback 端到端测试
- 配置切换前后请求路径验证
**验收**: 新增测试数 > 5

### D-2.3 CI 门禁

**文件**: `.github/workflows/ci.yml`（新增）
- `./gradlew test` 全部通过
- `./gradlew lint` 无新增问题
**验收**: PR 自动触发 CI

---

## Sprint D-3：体验与监控（P2 — 3 项）

### D-3.1 日志规范统一

**文件**: `LogTags.kt`, 各 adapter
- `NAZARE_API`: 网络请求/响应
- `NAZARE_RENDER`: UI 状态变更
- `NAZARE_PERF`: 性能指标
- `NAZARE_SEC`: 安全事件
**验收**: 所有日志使用统一标签前缀

### D-3.2 性能基线度量

**文件**: `PerformanceTracker.kt`
- 固化 TTFT 阈值（<2s 绿 / <5s 黄 / >5s 红）
- 失败率实时计算
**验收**: logcat 可输出性能摘要

### D-3.3 版本发布检查清单

**文件**: `docs/release-checklist.md`（新增）
- P0 全部通过
- 真机冒烟（3 provider × Chat/History/Settings 3 屏）
- APK 签名校验

---

## 整改追踪表

| ID | 级别 | 问题 | 状态 |
|------|------|------|------|
| P0-1 | 高风险 | AuthInterceptor 并发串号 | 🔲 |
| P0-2 | 高风险 | Release 日志泄密 | 🔲 |
| P0-3 | 高风险 | 测试 token 未隔离 | 🔲 |
| P0-4 | 中高 | 数据库 migration 缺失 | 🔲 |
| P1-1 | 中 | Provider 未持久化 | 🔲 |
| P1-2 | 中 | 集成测试不足 | 🔲 |
| P1-3 | 中 | 无 CI 门禁 | 🔲 |
| P2-1 | 低 | 日志规范不统一 | 🔲 |
| P2-2 | 低 | 性能基线缺失 | 🔲 |
| P2-3 | 低 | 无发布检查清单 | 🔲 |

## 里程碑

| 里程碑 | 内容 | 目标分数 |
|------|------|------|
| M1: P0 完成 | D-1.1~D-1.4 | 75 → 85 |
| M2: P1 完成 | D-2.1~D-2.3 | 85 → 90 |
| M3: P2 完成 | D-3.1~D-3.3 | 90 → 93 |
