# 设计约束文档

基于 ChatGPT、DeepSeek、Claude 三款主流 AI 聊天产品移动端设计模式提炼。

## 1. 设计原则

| # | 原则 | 说明 |
|---|------|------|
| 1 | **内容优先** | 消息是核心，界面 chrome 最小化。不堆砌装饰元素 |
| 2 | **人机区分** | 用户消息与 AI 消息在视觉上有明确差异——位置、容器、颜色三个维度至少两个不同 |
| 3 | **极客风格** | 克制装饰：去掉不必要的分割线、圆角、阴影。选中态用全填充矩形，控件边缘与容器边缘齐平。扁平、干净、信息密度适中 |
| 4 | **对称性** | 控件四周有边界时，上下边距保持一致。不对称间距会产生视觉失衡感 |
| 5 | **即时反馈** | 每个交互都有清晰状态：发送中（动画）、已完成（静态）、失败（错误样式+重试入口） |
| 6 | **无障碍基线** | 触控目标 ≥ 48dp，对比度 ≥ 4.5:1，所有交互元素有 contentDescription |

## 2. 全局布局

### 2.1 App Shell

```
┌─────────────────────────┐
│  Top App Bar    [☰]     │  48-56dp，左侧汉堡菜单图标
├─────────────────────────┤
│                          │
│  内容区                   │  主体区域
│                          │
└─────────────────────────┘

侧栏（ModalNavigationDrawer）：
┌──────────────┐
│  Nazare       │
│  ─────────── │
│  📝 Chat     │
│  🕐 History  │
│  ⚙ Settings  │
└──────────────┘
```

- 点击左上角汉堡图标或左滑打开侧栏
- 选中导航项后侧栏自动关闭
- 不使用底部导航栏——释放屏幕底部空间，消除键盘弹起时的布局冲突

### 2.2 页面标题

| 页面 | 标题 |
|------|------|
| Chat | Chat |
| History | History |
| Settings | Settings |

### 2.3 内容最大宽度

- Phone: `fillMaxWidth`
- Tablet/wide: `max = 680dp`，居中

## 3. 色彩系统

完全依赖 Material 3 token，禁止硬编码 hex。

### 3.1 ColorScheme 完整性要求

必须定义的角色（除 `primary`/`onPrimary` 等基础角色外）：

| 角色 | 用途 |
|------|------|
| `primaryContainer` / `onPrimaryContainer` | 用户消息气泡 |
| `secondaryContainer` / `onSecondaryContainer` | AI 消息容器 |
| `surface` / `onSurface` | 页面背景 / 主文字 |
| `surfaceContainer` | 导航栏 / 输入区背景 |
| `surfaceContainerHighest` | 聊天气泡悬停态 |
| `outlineVariant` | 分隔线、输入框边框 |
| `error` / `onError` | 错误状态 |

### 3.2 模式要求

- 必须支持 Light / Dark 双模式
- Android 12+ 支持 Dynamic Color（用户壁纸调色）
- 离线模式使用静态 `lightColorScheme`/`darkColorScheme`

## 4. 排版

### 4.1 字重规则

| 角色 | 大小 | 字重 | 行高 | 用途 |
|------|------|------|------|------|
| `bodyLarge` | 16sp | 400 | 24sp | 消息正文 |
| `bodyMedium` | 14sp | 400 | 20sp | 次要信息文字 |
| `bodySmall` | 12sp | 400 | 16sp | 时间戳、状态标签 |
| `titleMedium` | 16sp | 500 | 24sp | 页面标题、段落标题 |
| `titleSmall` | 14sp | 500 | 20sp | 卡片标题 |
| `labelSmall` | 11sp | 500 | 16sp | 标签、徽标 |

### 4.2 字体族

- 使用系统默认（`Typography()` 无自定义字体）
- AI 回复使用等宽字体渲染代码块

## 5. 形状

| 元素 | 圆角 | 说明 |
|------|------|------|
| 用户消息气泡 | `topStart=12dp, topEnd=4dp, bottomStart=12dp, bottomEnd=12dp` | 右侧小尾巴 |
| AI 消息容器 | `topStart=4dp, topEnd=12dp, bottomStart=12dp, bottomEnd=12dp` | 左侧小尾巴 |
| 输入框 | 8dp（`shape.small`） | MD3 OutlinedTextField |
| 按钮 | 全圆角（`shape.full`） | 发送按钮 |
| 卡片 | 12dp（`shape.medium`） | 历史记录列表项 |
| 导航栏 | 0dp（直边） | |

## 6. 间距

| 元素 | 间距 |
|------|------|
| 消息左右边距 | 16dp |
| 消息上下间距 | 4dp |
| 消息气泡内边距 | 12dp |
| 输入区外边距 | 8dp |
| 章节标题上下间距 | 16dp |
| 列表项上下间距 | 12dp |
| 导航栏 + 内容 | Scaffold 默认 padding |

## 7. 消息气泡规范

### 7.1 样式

```
用户消息:
  ┌──────────────────────────────┐
  │ 对齐：右                       │
  │ 容器：primaryContainer        │
  │ 文字：onPrimaryContainer      │
  │ 圆角：右侧小尾巴               │
  └──────────────────────────────┘

AI 消息:
┌──────────────────────────────┐
│ 对齐：左                       │
│ 容器：透明（无背景色）          │
│ 文字：onSurface               │
│ 可选：AI 头像（32x32dp 圆形）  │
└──────────────────────────────┘
```

### 7.2 消息状态

| 状态 | 视觉 |
|------|------|
| 发送中 | spinner（18dp）+ "发送中..." 灰色小字 |
| 已发送 | 无额外标记 |
| 发送失败 | 消息变红 + 重试按钮 |
| AI 生成中 | 弹跳点动画（三个点） |
| AI 已完成 | 静态文字 |

## 8. 输入区

```
┌──────────────────────────────┐
│ ┌────────────────────┐ [▶]  │
│ │ 输入消息...         │       │
│ └────────────────────┘       │
│  8dp padding                 │
└──────────────────────────────┘
```

- 类型：`OutlinedTextField`
- placeholder：浅色文字 "输入消息..."
- 发送按钮：`IconButton`，无输入时禁用（灰色），有输入时使用主题色

### 8.1 键盘适配

```
键盘收起:                        键盘弹起:
┌──────────────────┐            ┌──────────────────┐
│  TopAppBar       │            │  TopAppBar       │
├──────────────────┤            ├──────────────────┤
│ 消息列表          │            │ 消息列表          │
│ (可滚动)          │            │ (自动滚到底)      │
│                  │            │                  │
├──────────────────┤            ├──────────────────┤
│ ┌──────────┐ [▶] │            │ ┌──────────┐ [▶] │
│ │输入消息.. │     │            │ │输入消息.. │     │
│ └──────────┘     │            │ └──────────┘     │
├──────────────────┤            ├──────────────────┤
│ 导航栏            │            │      键盘         │
└──────────────────┘            └──────────────────┘
```

**规则：**

1. **输入行紧贴键盘**：仅 `Row` 使用 `.imePadding()`，`Column` 和 `LazyColumn` 不使用

2. **Scaffold 排除 IME insets**：`contentWindowInsets = WindowInsets.systemBars`
   - 默认 `ScaffoldDefaults.contentWindowInsets` 包含 IME，导致 `innerPadding` 已含键盘高度
   - 手动叠加 `.imePadding()` 会产生双倍偏移（第一次来自 Scaffold，第二次来自 modifier）
   - 排除后 Scaffold 仅处理 systemBars，IME 由页面内 `.imePadding()` 单独管理

3. **不使用内层 `Scaffold`**：ChatScreen 已在外层 Scaffold 内，内层 Scaffold 的 `paddingValues` 会与键盘 insets 冲突

3. **输入区对称内边距**：`padding(horizontal = 16.dp, vertical = 12.dp)`，保持上下一致

4. 键盘弹起时消息列表自动滚底（`animateScrollToItem`）

## 9. 页面特定规范

### 9.1 Chat 页

- 消息列表自动滚到最新（`animateScrollToItem`）
- 空状态：居中显示引导语——标题 + 副标题
- 加载状态：spinner 在列表底部
- 错误状态：红色错误文字 + 重试图标按钮
- 重试/弱网恢复中：独立 spinner + "网络恢复，正在重试..."

### 9.2 History 页

- 列表项：标题（单行省略）+ 时间戳（`yyyy-MM-dd HH:mm`）
- 空状态：居中引导文字
- 分隔线：`HorizontalDivider`，颜色为 `outlineVariant`
- 点击进入对应对话

### 9.3 Settings 页

- Provider 选择：RadioButton 列表
- Token 输入：`OutlinedTextField`，placeholder 提示当前状态
- 保存按钮：`TextButton`
- 保存反馈："已保存" 绿色文字 2 秒自动消失
- Token 状态标签：`labelSmall`，主题色/错误色

## 10. 动效

| 场景 | 动效 | 时长 |
|------|------|------|
| 页面切换 | `fadeIn` / `fadeOut` | 300ms |
| 消息出现 | 无动画（立即出现） | — |
| AI 打字中 | 弹跳点动画 | 循环 |
| 发送按钮状态 | 颜色过渡 | 200ms |
| 滚动到最新 | `animateScrollToItem` | 平滑 |
| 保存确认出现/消失 | 淡入淡出 | 200ms / 2s 后消失 |

## 11. 无障碍

- 所有图标按钮：`contentDescription` 不为空
- 消息列表项：`semantics { contentDescription = "角色: 内容" }`
- 导航标签：文本可见 + `contentDescription` 同步
- 触控目标：≥ 48dp（IconButton 默认满足）
- 颜色对比度：正文 ≥ 4.5:1，大文字 ≥ 3:1

## 12. 设计审查清单

每次 UI 变更完成后，逐项核对：

- [ ] 所有颜色来自 `MaterialTheme.colorScheme`，无硬编码 `Color(0xFF...)`
- [ ] Light/Dark 双模式均可用
- [ ] TopAppBar 标题正确，无遗漏
- [ ] 空状态有引导文字，非白屏
- [ ] 加载中/错误状态有明确反馈
- [ ] `contentDescription` 无遗漏
- [ ] 触控目标 ≥ 48dp
- [ ] 消息气泡间距一致
- [ ] 内容最大宽度约束（`widthIn(max = 680.dp)`）
- [ ] 页面切换有过渡动效（`fadeIn`/`fadeOut`）
- [ ] 键盘弹起时仅输入行上浮，消息列表高度不变（§8.1）
