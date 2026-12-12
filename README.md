# 抖音续火花cc · 抖音procc（douyinspark）

<p align="center">
  <a href="https://github.com/tiantong007/io.github.tiantong007.douyinspark"><img src="https://img.shields.io/badge/源码仓库-douyinspark-181717?logo=github" alt="源码仓库"></a>
  <a href="https://github.com/Xposed-Modules-Repo/io.github.tiantong007.douyinspark"><img src="https://img.shields.io/badge/A版-抖音续火花cc-2f81f7" alt="A版仓库"></a>
  <a href="https://github.com/Xposed-Modules-Repo/io.github.tiantong007.douyinpro"><img src="https://img.shields.io/badge/B版-抖音procc-d73a4a" alt="B版仓库"></a>
  <a href="https://github.com/tiantong007/io.github.tiantong007.douyinspark/stargazers"><img src="https://img.shields.io/github/stars/tiantong007/io.github.tiantong007.douyinspark?style=social" alt="Star"></a>
  <a href="https://github.com/tiantong007/io.github.tiantong007.douyinspark/issues"><img src="https://img.shields.io/github/issues/tiantong007/io.github.tiantong007.douyinspark" alt="Issue"></a>
</p>

抖音「自动续火花」LSPosed 模块，一套代码出两个包：**A 版 抖音续火花cc（只续火花）** 与 **B 版 抖音procc（续火花 + 81 工具 + MCP）**。给抖音判定今天还没互动的会话，自动发一条你自己写的私信，每会话每天最多一条。

<!-- version-anchor: v3.6.22 (306022) -->
**v3.6.22**（versionCode 306022）· Android 9+ / Root / LSPosed 2.x · 全 ABI 通用

一套代码出两个包：**lite = 抖音续火花cc（只续火花）· full = 抖音procc（+81 工具 · MCP）**

| 包 | 应用名 | 产物 | 内容 |
|---|---|---|---|
| **A 版（lite）** | 抖音续火花cc | [`release/douyinspark.apk`](release/douyinspark.apk) | 只续火花，干净、无工具层、无接口 |
| **B 版（full / MCP 版）** | 抖音procc | [`release/douyinpro.apk`](release/douyinpro.apk) | 续火花 + 81 个抖音工具（私信/评论/发布/数据库…）+ 本机调试接口（REST/MCP） |

两包**签名相同、包名各自独立**（lite=`io.github.tiantong007.douyinspark`，full=`io.github.tiantong007.douyinpro`），**可同时安装**；同时安装时 lite 自动让位、不重复发续火花，配置需各自导出/导入。

**只需要续火花，推荐装 A 版；需要 81 个工具、本机 HTTP 或 MCP 接口，装 B 版（MCP 版）。**

## 界面原型

两版各有独立可点原型，截图即入口：

**A 版 · 抖音续火花cc**（[网页在线预览](https://tiantong007.github.io/io.github.tiantong007.douyinspark/ui/index.html)）

<p align="center">
  <a href="https://tiantong007.github.io/io.github.tiantong007.douyinspark/ui/index.html"><img src="https://raw.githubusercontent.com/tiantong007/io.github.tiantong007.douyinspark/main/docs/ui/preview-status.png" width="380" alt="A版 状态看板"></a>
  <a href="https://tiantong007.github.io/io.github.tiantong007.douyinspark/ui/index.html"><img src="https://raw.githubusercontent.com/tiantong007/io.github.tiantong007.douyinspark/main/docs/ui/preview-drawer.png" width="380" alt="A版 侧边栏"></a>
  <a href="https://tiantong007.github.io/io.github.tiantong007.douyinspark/ui/index.html"><img src="https://raw.githubusercontent.com/tiantong007/io.github.tiantong007.douyinspark/main/docs/ui/preview-settings.png" width="380" alt="A版 设置页"></a>
</p>

<p align="center"><sub>状态看板 · 侧边栏 · 设置页（点击进入 A 版可点原型）</sub></p>

**B 版 · 抖音procc（MCP）**（[网页在线预览](https://tiantong007.github.io/io.github.tiantong007.douyinspark/ui/index-b.html)）

<p align="center">
  <a href="https://tiantong007.github.io/io.github.tiantong007.douyinspark/ui/index-b.html"><img src="https://raw.githubusercontent.com/tiantong007/io.github.tiantong007.douyinspark/main/docs/ui/preview-status.png" width="380" alt="B版 状态看板"></a>
  <a href="https://tiantong007.github.io/io.github.tiantong007.douyinspark/ui/index-b.html"><img src="https://raw.githubusercontent.com/tiantong007/io.github.tiantong007.douyinspark/main/docs/ui/preview-drawer-b.png" width="380" alt="B版 侧边栏"></a>
  <a href="https://tiantong007.github.io/io.github.tiantong007.douyinspark/ui/index-b.html"><img src="https://raw.githubusercontent.com/tiantong007/io.github.tiantong007.douyinspark/main/docs/ui/preview-tools.png" width="380" alt="B版 工具台"></a>
  <a href="https://tiantong007.github.io/io.github.tiantong007.douyinspark/ui/index-b.html"><img src="https://raw.githubusercontent.com/tiantong007/io.github.tiantong007.douyinspark/main/docs/ui/preview-debug.png" width="380" alt="B版 调试页"></a>
</p>

<p align="center"><sub>状态看板 · 侧边栏 · 工具台 · 调试（点击进入 B 版可点原型）</sub></p>

原型与原生 App 的同步规则见 [docs/UI与原型同步规范.md](docs/UI与原型同步规范.md)。

## 精简版改造（本分支）

本分支把续火花逻辑精简为「选好友 → 每天发一次 → 发过就跳过」，去掉了按抖音火花状态判定、时间窗、规则、补发重试、模板脚本等复杂判据，专治「经常好几天不发」：

- **触发**：抖音每次进入前台 / 每天到点唤醒时都检查一遍；不再卡「闹钟前后 N 分钟」的窗口。
- **候选**：只发用户在主页打开的开关对应的好友；完全不再看抖音返回的 `state`/`days`/`hasSpark` 等状态——这些状态经常读不到或误判成「已燃」，是漏发主因。
- **文案**：主页/设置里填一句固定文案（默认「续火花～」），对所有选中好友统一发送；不再需要给每个人配模板脚本（以前没配脚本会被当成「没有文案」跳过）。
- **去重**：按 `conversationId + 日期` 记录，今天发过的当天不再发；当天没发出去的（IM 未就绪 / 发送失败）会在下次检查时重试。
- **界面**：只保留「好友」「设置」两页，规则 / 补发 / 关系 / 媒体 / 模板 / 工具台 / 调试页全部隐藏。
- **已移除**：只在设定时间检查、检查范围窗口、连续失败中止、随机间隔、表情/宏/沙箱脚本、补发重试闹钟。

> 配置字段 `dailyMessage` 已加入 `SparkConfig` 与 `ConfigCodec`（lite/full 通用）；旧的 `forcedRenew` 集合复用为「选中好友」。

## 它能做什么

- **自动续火花**：五档分类（全部 / 已燃 / 待互动 / 待发 / 无火花）；第二行发送名单（自动发送 / 不发送）。
- **真实状态驱动**：徽章永远显示抖音真实状态（已燃 / 待发 / 待互动 / N 天后消失 / 重燃中 / 无火花），规则只决定「谁被自动续」，绝不改写真实状态。
- **可自定义规则**：续待发 / 续待重燃 / 待重燃门槛 / 火花最少天数 / 群聊续火花 / 允许发送时段 / 发送间隔 / 失败上限 / 单条超时。
- **定时唤醒**：每天到点拉起抖音，发完关掉。默认「自动」：有 root 就先直接启动界面，失败再回退抖音 provider 拉起后台进程；「仅 root」失败即报错、不回退；「仅免 root」只走 provider（需抖音「自启动」为允许）。15 分钟 JobScheduler 兜底；重装应用后需在 KernelSU / Magisk 里重新授权。
- **唤醒权限自检**：设置页逐项检测精确闹钟、电池优化、本应用自启动、抖音自启动（读系统 appops），每行可直达系统页；「测试唤醒」立即跑一次并显示走的是 root 还是免 root 通道。
- **执行与补发**：任务跑完可回原应用 / 关抖音 / 留抖音；运行期静音；待互动可按条数/间隔/轮数补发。
- **模板**：内置 2 个，自定义支持继承（跟随父模板）与克隆。
- **零联网**（A 版不申请 INTERNET）：头像表情由抖音进程取好推过来，表情图运行时缓存。

## B 版（MCP 版）额外能力

- **81 个工具**：私信 11 / 账号 9 / 视频 6 / 搜索 2 / 评论 6 / 互动 3 / 发布 3 / 数据库 4 / 通知 2 / 系统 2 / 逆向调试 33。清单见 [docs/工具目录.md](docs/工具目录.md)。
- **本机 HTTP**：抖音进程内起 `127.0.0.1:19320`——`GET /api` 列表、`POST /api/{工具名}` 调用、`/mcp` 给 AI 客户端。
- **App 内「工具台 / 调试」两页**：工具台按分组列出全部工具；调试页显示接口地址、宿主存活、快照数、工具数、curl 示例。
- **AutoJs 只读接口**：ContentProvider `<applicationId>.config`（lite=`io.github.tiantong007.douyinspark.config`、full=`io.github.tiantong007.douyinpro.config`），见 [docs/接口契约.md](docs/接口契约.md)。

## 安装

1. 装 APK（A 或 B，二选一）。
2. LSPosed 里启用，勾作用域「抖音」。
3. **强制停止抖音再打开**。
4. 打开模块 App 一次，看「设置 → 运行日志」有内容即接通。
5. **设置 → 定时唤醒 → 唤醒权限**：确认「精确闹钟 / 电池不限制 / 本应用自启动 / 抖音自启动」四项都显示已开启，缺哪项点进去开；最后点「测试唤醒」，提示「已拉起抖音」即通。

覆盖安装不丢配置；换签名或卸载会丢（配置在 App 私有目录，可 root 备份）。

## 从源码构建

```powershell
# 环境：JAVA_HOME / ANDROID_HOME / 签名口令（见 keystore/local.env.ps1）
.\build.ps1 -Flavor lite     # → release\douyinspark.apk
.\build.ps1 -Flavor full     # → release\douyinpro.apk
```

构建前跑一致性检查：

```bash
python tools/gen_tools_catalog.py     # 扫描源码生成工具清单（改了工具就跑）
python tools/check_consistency.py     # 命名/版本锚点/文档一致性
python tools/make-self-ui.py          # 由 index.html 生成 index-b.html
```

## 文档

| 文档 | 内容 |
|---|---|
| [docs/接口契约.md](docs/接口契约.md) | Provider / REST / MCP / 工具清单 |
| [docs/工具目录.md](docs/工具目录.md) | 81 个工具（自动生成） |
| [docs/UI与原型同步规范.md](docs/UI与原型同步规范.md) | 原生与网页原型如何保持一致 |
| [docs/Git与文档管理.md](docs/Git与文档管理.md) | 哪些进仓库、哪些只留本地 |
| [docs/ui/状态徽章规则.md](docs/ui/状态徽章规则.md) | 火花状态、徽章铁律、排序与续火花规则 |

## 已知限制

- 配置字段在 `SparkConfig`、`ConfigCodec`、`ConfigProvider` 三处同步；新增或删除字段时要一起改，否则 UI 与宿主可能读到不同的规则。
- 原生设置页与网页原型是两套实现，只保证效果一致，不做长期强制同步；改 UI 时两边都要手动对齐。

## 致谢

- [yfishyon/doumcp](https://github.com/yfishyon/doumcp)：B 版的工具命名与参数、部分抖音 IM 协议和表情交互参考了该项目的公开实现（Apache-2.0）。本项目与 doumcp 无隶属关系。
- [WorldMargin/SparkFlame](https://github.com/WorldMargin/SparkFlame)：本项目 v1.5.x 阶段基于该项目（Apache-2.0）二次开发，后续调度与注入层已重写。感谢其早期工作。

## 许可

Apache-2.0，见 [LICENSE](LICENSE)。

## 命名约定

- 包名统一前缀 `com.tiantong.spark`：`core-spark`（业务/UI）、`tools`（工具层）、`shell`（入口）。
- **跨层不允许同名类**。工具层与宿主层同类概念一律加 `Tool` 前缀区分，例如：
  - 宿主层 `HostRuntime / ModLog / Reflect / DouToastHelper` ↔ 工具层 `ToolHostRuntime / ToolModLog / ToolReflect / ToolToast`
  - 宿主层 `ImBridge / ImMsgBridge / ImUserBridge / AccountBridge` ↔ 工具层 `ImToolBridge / ImMsgToolBridge / ImUserToolBridge / AccountToolBridge`
- 新增文件前先过三问（是否必要 / 是否已有同类 / 是否落到正确模块）。

