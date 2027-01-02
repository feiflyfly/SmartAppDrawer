# 贡献指南（Contributing Guide）

感谢你关注 **SmartAppDrawer（智能分类抽屉）**！哪怕只是一条应用分类规则、一个拼写修正或一次真机兼容性反馈，都能帮助项目变得更好。

---

## 贡献方式

1. **补充 / 纠正离线分类规则**（门槛最低、价值最高）
   - 在应用内长按修改分类后，可点「⋯ 更多工具 → 贡献我的分类规则」一键生成预填 Issue 或复制 JSON 片段。
   - 也可使用 [规则补充 Issue 模板](.github/ISSUE_TEMPLATE/rule_submission.yml)（或原有 [rule_request.md](.github/ISSUE_TEMPLATE/rule_request.md)），或直接提交修改 `assets/default_rules.json` 的 PR。
2. **报告 Bug / 反馈 ROM 兼容性**
   - 使用 [Bug 反馈模板](.github/ISSUE_TEMPLATE/bug_report.yml)，附上机型、Android 版本、ROM 版本与复现步骤。
   - 欢迎实测 Pixel / HyperOS / One UI / OriginOS / HarmonyOS 后通过 PR 更新 `README.md` 与 `README.en.md` 中的 ROM 兼容性矩阵。
3. **提交代码 / 文档 / 翻译改进**
   - 例如新的 OpenAI 兼容预设、性能优化、无障碍标签、英文文案或文档润色。

---

## 核心工程约束（请务必遵守）

- **零第三方依赖**：运行时仅使用标准 Android SDK（Java 11，API 26–35），**不要引入 Gradle、Kotlin、Retrofit、OkHttp、Gson、Glide 或 Compose**。
- **保持体积克制**：避免添加未压缩大图或冗余资源。
- **保护隐私与兼容性**：
  - 严禁提交真实 API Key、`.jks` / `.keystore` 签名文件、密码或个人设备隐私数据。
  - API Key 必须继续经 `SecretStore`（Android Keystore AES-256-GCM）存储，不得写入 `appdrawer.xml` 或 JSON 导出备份。
  - 修改 `PrefsStore` 配置项时请保持对旧版偏好与 JSON 导入/导出的向后兼容。

---

## 本地环境与验证命令

### 环境要求

- **JDK 11+**
- **Android SDK**（`build-tools 35.0.0`、`platforms/android-35`）
- **Python 3**（用于离线规则校验）

### 1. 校验离线规则词典（与 CI 完全一致）

```bash
python3 scripts/validate_rules.py assets/default_rules.json
```

规则 PR 规范：
- `assets/default_rules.json` 必须为合法 UTF-8 JSON，且通过 `validate_rules.py`（0 errors）。
- 新增分类名推荐 **2–4 字**（不超过 12 字），避免与已有分类同义分裂（如已有「外卖」勿再建「外卖配送」）。
- 精准特例尽量匹配完整包名，避免裸泛词（如单独的 `"github"`）误伤其他应用。

### 2. 运行纯 JVM 核心单元测试（与 CI 完全一致）

以下指令直接摘自 [.github/workflows/ci.yml](.github/workflows/ci.yml)（`org.json` 仅用于 JVM 测试，**不打包进 APK**）：

```bash
mkdir -p /tmp/test_lib
curl -fsSL https://repo1.maven.org/maven2/org/json/json/20240303/json-20240303.jar \
  -o /tmp/test_lib/org-json.jar

mkdir -p /tmp/test_classes
javac -cp /tmp/test_lib/org-json.jar -d /tmp/test_classes \
  src/com/zhao/appdrawer/PinyinHelper.java \
  src/com/zhao/appdrawer/RuleEngine.java \
  src/com/zhao/appdrawer/AppItem.java \
  src/com/zhao/appdrawer/AiClient.java \
  tests/CoreLogicTest.java
java -cp /tmp/test_classes:/tmp/test_lib/org-json.jar \
  com.zhao.appdrawer.CoreLogicTest
```

### 3. 构建签名 APK（需自备本地签名密码）

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
export APP_KS_PASS="你的本地签名密码"
export APP_KS_ALIAS="appdrawer"   # 可选，默认 appdrawer
./build.sh
```

> `./build.sh` 不内置任何默认密码；本地生成测试用 keystore 时，请勿将其提交到 Git。

---

## Commit 规范与提交流程

推荐遵循 [Conventional Commits](https://www.conventionalcommits.org/)：

- `feat(ai): ...` / `feat(ui): ...` — 新功能
- `fix(blur): ...` / `fix(rules): ...` — Bug 修复
- `docs: ...` — 文档与 README
- `ci(community): ...` — 工作流、Issue/PR 模板与校验脚本
- `test: ...` — 单元测试

提交 PR 前请确认：
1. `validate_rules.py` 与 `CoreLogicTest` 全部通过（如修改了代码或规则）；
2. 若修改了 Java 源码或资源，`./build.sh` 可正常打包签名；
3. 按 [PR 模板](.github/PULL_REQUEST_TEMPLATE.md) 简述变更内容与自测结果。
