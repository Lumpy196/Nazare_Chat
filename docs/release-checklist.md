# 发布检查清单

## P0 安全门禁
- [ ] AuthInterceptor 无全局可变 token（per-request 注入）
- [ ] Release APK 的 logcat 不含 HTTP 鉴权头明文
- [ ] 测试 token 路径（`/data/local/tmp`）Release 版不可达
- [ ] 数据库 `fallbackToDestructiveMigration()` 仅 Debug 启用

## 真机冒烟
- [ ] DeepSeek: 发送消息 → 流式回复 + token 用量显示
- [ ] ZhiPu: 切换 provider → 配置 token → 发送消息 → 流式回复
- [ ] Chat / History / Settings 三屏导航正常
- [ ] 删除对话 → 确认弹窗 → 返回空状态
- [ ] 发送消息 → 时间戳显示
- [ ] Settings 页键盘弹出时布局上移

## 构建与测试
- [ ] `./gradlew test` — 全部通过
- [ ] `./gradlew lint` — 无新增错误
- [ ] `./gradlew assembleRelease` — 构建成功
- [ ] APK 签名校验通过

## 架构评分
- [ ] 评分 ≥ 90/100
