# 隐私政策（Privacy Policy）

> **最后更新日期**：2027-01-01  
> **适用应用**：智能分类抽屉 / SmartAppDrawer（包名 `com.zhao.appdrawer`）  
> **开源仓库**：[feiflyfly/SmartAppDrawer](https://github.com/feiflyfly/SmartAppDrawer)

SmartAppDrawer 是一款**纯原生、零第三方依赖、无广告、无统计 SDK、无自建后端服务器**的开源 Android 应用。你可以在本仓库完整审计每一行源代码。

---

## 1. 声明的权限与用途

以下清单与 [AndroidManifest.xml](AndroidManifest.xml) 完全一致：

| 权限 | 用途 | 是否必需 |
| :--- | :--- | :--- |
| `QUERY_ALL_PACKAGES` | 扫描并列出手机中已安装的可启动应用（应用抽屉核心能力） | 是 |
| `INTERNET` / `ACCESS_NETWORK_STATE` | 仅在你**主动点击**「AI 分类」「测试连接」「同步在线规则词典」或「检查更新」时发起请求；测试连接时会检测当前是否处于 VPN 状态 | 按需 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | 仅在你主动启用「边缘侧滑把手」时，以低优先级静默前台服务（无声无震动）降低被系统后台误杀的概率 | 可选 |
| `REQUEST_DELETE_PACKAGES` | 在长按应用菜单中调用系统卸载确认框 | 可选 |
| `PACKAGE_USAGE_STATS` | 仅在你手动授予「使用情况访问」后，在**本机**计算「常用 / 最近」智能排序权重（指数衰减） | 可选 |
| `SYSTEM_ALERT_WINDOW` | 仅在你手动授予悬浮窗权限并开启开关后，显示屏幕边缘侧滑呼出把手 | 可选 |

> 本地壁纸选择走系统照片选择器 URI 读取并缓存在应用私有目录，无需申请存储读取权限。

---

## 2. 全部联网行为与发送的数据边界

本应用**无任何后台静默联网、无遥测上报、无崩溃收集 SDK**。所有出站网络请求仅发生在以下 3 个由你手动触发的场景中：

### 2.1 AI 智能分类与连接测试（[AiClient.java](src/com/zhao/appdrawer/AiClient.java)）

仅在你主动点击「AI 分类」时，向**你自己配置**的 OpenAI 兼容接口（`POST <Base URL>/chat/completions`）发送以下 JSON 字段：

- `model`：你选择的模型名称
- `temperature`：固定 `0.1`（Gemini OpenAI 兼容端点除外，按官方建议留空）
- `stream`：分类时为 `true`（SSE 流式），测试连接时为 `false`
- `reasoning_effort`：仅对 Gemini OpenAI 兼容端点按模型设置（`gemini-3.1-flash-lite` 为 `minimal`，其余为 `low`）
- `response_format`：`{"type":"json_object"}`（开启 JSON Mode 且服务商支持时）
- `messages`：单条 `user` 消息，包含：
  - 当前已有分类名称列表（`knownCategories`）
  - 你填写的自定义分类诉求（`userInstruction`，可选）
  - 当前批次待分类应用的 **包名 (`pkg`)**、**显示名称 (`label`)**，以及本地高置信度规则提示（可选，格式 `已知:<分类>`）
- 请求头：`Authorization: Bearer <API Key>`（如填写）

在「设置 → 测试连接」时，应用会执行 DNS 解析、TCP/TLS 握手、`GET <Base URL>/models`（Gemini 使用 `x-goog-api-key` 请求头，其余使用 `Authorization: Bearer`），并发送一条仅含文本 `请只回复：OK` 的 `POST` 请求——**测试连接不会发送你的任何应用列表**。

### 2.2 在线规则词典同步（[RuleEcoHelper.java](src/com/zhao/appdrawer/RuleEcoHelper.java)）

仅在你主动点击「立即同步」时，以只读 **HTTPS GET** 拉取公开词典（优先 `cdn.jsdelivr.net`，失败回退 `raw.githubusercontent.com`，上限 512KB，`User-Agent: SmartAppDrawer-RuleSync`）。**不会上传任何本机应用列表或个人配置。**

### 2.3 检查更新（[DialogsController.java](src/com/zhao/appdrawer/DialogsController.java)）

仅在你主动点击「检查更新」时，向 `https://api.github.com/repos/feiflyfly/SmartAppDrawer/releases/latest` 发送只读 **HTTPS GET** 请求（`User-Agent: SmartAppDrawer/<版本号>`）。**不会上传任何本机应用列表或个人配置。**

### 2.4 主动贡献分类规则（可选）

当你主动使用「贡献我的分类规则」时，应用仅会**打开你的外部浏览器**并跳转至预填好的 GitHub Issue 页面，内容**仅包含你手动勾选**的应用名称、包名与分类标签，由你确认后再提交，应用本身不会自动发送。

### 明确不会发送到任何地方的数据

- 设备唯一标识（IMEI、Android ID、OAID、序列号等）
- 手机号、通讯录、短信、通话记录、位置信息
- 照片、相册、壁纸文件
- 系统应用使用频率 / 时长（`UsageStats` 仅在本地计算排序）
- 抽屉内启动次数、最近打开时间
- 你置顶或隐藏的应用列表（`pinned_pkgs`、`hidden_pkgs`）
- 你的本地自定义关键词规则（`custom_rules`）
- 你的 API Key（仅作为请求头发送给你**自行指定**的模型服务商端点，不会发往开发者或第三方）

---

## 3. 本地存储、加密与备份规则

- **API Key 硬件加密**（[SecretStore.java](src/com/zhao/appdrawer/SecretStore.java)）：使用 **Android Keystore（AES-256-GCM，alias `appdrawer_aes_master_v2`）** 加密后独立存储于 `appdrawer_secrets.xml`（`MODE_PRIVATE`）。若从早期 v1.3 升级，旧版明文 Key 会在迁移时加密并立即清除。
- **系统云备份排除**（[backup_rules.xml](res/xml/backup_rules.xml) / [data_extraction_rules.xml](res/xml/data_extraction_rules.xml)）：
  - `full-backup-content` 与 `cloud-backup` 均排除了 `appdrawer_secrets.xml` 和 `appdrawer.xml`。
  - `device-transfer` 排除了 `appdrawer_secrets.xml`。
- **JSON 导出备份**（[PrefsStore.java](src/com/zhao/appdrawer/PrefsStore.java)）：`exportBackupJson()` 仅导出外观、把手、排序、分类顺序、手动/AI 标签、自定义关键词规则与内置矢量分类图标规格，**不会导出 API Key，也不会导出本机应用启动次数 / 最近打开时间**。

---

## 4. 网络传输安全

依据 [network_security_config.xml](res/xml/network_security_config.xml)：

- 全局默认禁止明文 HTTP（`<base-config cleartextTrafficPermitted="false" />`），所有远程接口强制 **HTTPS**。
- 仅对本机调试 / 本地推理端点放行 HTTP：`localhost`、`127.0.0.1`、`10.0.2.2`（例如本地 Ollama / LM Studio / 模拟器）。

---

## 5. 数据删除与控制

你可以随时完全删除本应用存储的全部数据：

- **清除 API Key**：进入「设置 → AI」，清空 API Key 输入框并点击「保存设置」，加密密文与 IV 会立即从 `appdrawer_secrets.xml` 移除。
- **清除 AI 分类缓存**：进入「⋯ 更多工具」选择清空 AI 缓存，或使用「撤销上次 AI 分类结果」回滚。
- **恢复内置规则词典**：在「同步在线规则词典」弹窗中点击「恢复内置」即可删除本地缓存的 `remote_rules.json`。
- **清除本地壁纸**：在「设置 → 外观」点击「清除壁纸」。
- **彻底删除全部数据**：在 Android 系统「应用信息 → 存储空间 → 清除数据」或直接卸载本应用。

---

## 6. 联系方式

如对本隐私政策或源码中的数据流有疑问，请通过 [GitHub Issues](https://github.com/feiflyfly/SmartAppDrawer/issues) 联系维护者。

> 英文版请见 [PRIVACY.en.md](PRIVACY.en.md)。
