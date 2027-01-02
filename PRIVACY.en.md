# Privacy Policy

> **Last updated**: 2027-01-01  
> **App**: SmartAppDrawer (`com.zhao.appdrawer`)  
> **Source repository**: [feiflyfly/SmartAppDrawer](https://github.com/feiflyfly/SmartAppDrawer)

SmartAppDrawer is an open-source, **pure-native Android app with zero third-party dependencies, no ads, no analytics SDK, and no developer-operated backend**. You can audit every line of source code in this repository.

---

## 1. Declared Permissions & Purpose

This table matches [AndroidManifest.xml](AndroidManifest.xml) verbatim:

| Permission | Purpose | Required |
| :--- | :--- | :--- |
| `QUERY_ALL_PACKAGES` | Scan and display launchable apps installed on the device (core drawer function) | Yes |
| `INTERNET` / `ACCESS_NETWORK_STATE` | Used **only** when you manually trigger "AI Classify", "Test Connection", "Sync Online Rules", or "Check Updates"; connection diagnostics also checks whether a VPN is active | On demand |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Used **only** when you enable the optional floating edge handle, running a silent low-priority foreground notification to prevent aggressive background killing | Optional |
| `REQUEST_DELETE_PACKAGES` | Launches the system uninstall confirmation dialog from the long-press menu | Optional |
| `PACKAGE_USAGE_STATS` | Used **only locally** after you manually grant Usage Access, to compute time-decayed "Frequent / Recent" ranking scores | Optional |
| `SYSTEM_ALERT_WINDOW` | Used **only** after you manually grant Overlay permission and toggle on the floating edge handle | Optional |

> Picking a local custom wallpaper uses the system picker URI and caches a copy inside app-private storage — no storage permission is requested.

---

## 2. All Network Activity & Data Boundaries

SmartAppDrawer makes **zero background network requests**, includes **no telemetry or crash-reporting SDK**, and only contacts the network in 3 user-initiated actions:

### 2.1 AI Classification & Connection Test ([AiClient.java](src/com/zhao/appdrawer/AiClient.java))

Only when you tap **AI Classify**, the app sends a `POST <Base URL>/chat/completions` request to **the endpoint you configured** with:

- `model`: your selected model ID
- `temperature`: `0.1` (omitted for the Gemini OpenAI-compatible endpoint per Google docs)
- `stream`: `true` (SSE streaming) for classification; `false` for connection testing
- `reasoning_effort`: set only for the Gemini OpenAI-compatible endpoint (`minimal` for `gemini-3.1-flash-lite`, otherwise `low`)
- `response_format`: `{"type":"json_object"}` when JSON Mode is enabled and supported
- `messages`: a single `user` message containing:
  - existing category names (`knownCategories`)
  - your optional custom instruction (`userInstruction`)
  - for each app in the batch: **package name (`pkg`)**, **display label (`label`)**, and an optional high-confidence local rule hint (`已知:<category>`)
- Header: `Authorization: Bearer <API Key>` (when provided)

When you tap **Test Connection** (`diagnoseConnection`), the app runs DNS, TCP/TLS handshake, `GET <Base URL>/models` (`x-goog-api-key` for Gemini, `Authorization: Bearer` otherwise), and one `POST` containing only the prompt `"请只回复：OK"` — **your installed app list is NOT sent during connection tests**.

### 2.2 Online Rule Dictionary Sync ([RuleEcoHelper.java](src/com/zhao/appdrawer/RuleEcoHelper.java))

Only when you tap **Sync Now**, the app performs a read-only **HTTPS GET** for the public `assets/default_rules.json` file (`cdn.jsdelivr.net` primary, `raw.githubusercontent.com` fallback, 512 KB cap, `User-Agent: SmartAppDrawer-RuleSync`). **No local app list or settings are uploaded.**

### 2.3 Update Check ([DialogsController.java](src/com/zhao/appdrawer/DialogsController.java))

Only when you tap **Check for Updates**, the app performs a read-only **HTTPS GET** to `https://api.github.com/repos/feiflyfly/SmartAppDrawer/releases/latest` (`User-Agent: SmartAppDrawer/<version>`). **No local app list or settings are uploaded.**

### 2.4 Opt-in Rule Contribution

When you choose **Contribute Rules**, the app opens **your external browser** with a pre-filled GitHub Issue URL containing **only the apps you explicitly checked** (app name, package name, and tags). Nothing is uploaded automatically.

### Data Explicitly NOT Sent Anywhere

- Device identifiers (IMEI, Android ID, OAID, serial number)
- Phone number, contacts, SMS, call logs, or location
- Photos, gallery contents, or wallpaper files
- System app usage stats / foreground duration (`UsageStats` stays strictly on-device)
- Drawer launch counts and last-launched timestamps
- Pinned or hidden app sets (`pinned_pkgs`, `hidden_pkgs`)
- Local custom keyword rules (`custom_rules`)
- Your API key (sent solely as an auth header to the endpoint **you** configured)

---

## 3. Local Storage, Encryption & Backup Exclusions

- **Hardware-backed API key encryption** ([SecretStore.java](src/com/zhao/appdrawer/SecretStore.java)): API keys are encrypted via **Android Keystore (AES-256-GCM, alias `appdrawer_aes_master_v2`)** and stored separately in `appdrawer_secrets.xml` (`MODE_PRIVATE`). Legacy plaintext keys from v1.3 are automatically migrated and removed.
- **Cloud backup exclusions** ([backup_rules.xml](res/xml/backup_rules.xml) / [data_extraction_rules.xml](res/xml/data_extraction_rules.xml)):
  - `full-backup-content` and `cloud-backup` exclude both `appdrawer_secrets.xml` and `appdrawer.xml`.
  - `device-transfer` excludes `appdrawer_secrets.xml`.
- **JSON export/import** ([PrefsStore.java](src/com/zhao/appdrawer/PrefsStore.java)): `exportBackupJson()` exports appearance, handle, sort, category order, manual/AI tags, custom keyword rules, and built-in vector category icon specs. It **never exports API keys** and does not export launch counts or last-launched timestamps.

---

## 4. Network Security

Per [network_security_config.xml](res/xml/network_security_config.xml):

- Cleartext HTTP is disabled globally (`<base-config cleartextTrafficPermitted="false" />`); remote endpoints must use **HTTPS**.
- Cleartext HTTP is permitted **only** for `localhost`, `127.0.0.1`, and `10.0.2.2` (for local Ollama / LM Studio / emulators).

---

## 5. Data Deletion & User Control

- **Remove your API key**: clear the API Key field in *Settings → AI* and tap *Save*. The ciphertext and IV are immediately removed from `appdrawer_secrets.xml`.
- **Clear AI cache / Undo**: use *More Tools → Undo last AI run* or clear the AI classification cache.
- **Reset synced rules**: tap *Restore Built-in* in the *Rule Dictionary Sync* dialog to delete `remote_rules.json`.
- **Clear local wallpaper**: tap *Clear Wallpaper* in *Settings → Appearance*.
- **Delete everything**: clear app data in Android Settings or uninstall SmartAppDrawer.

---

## 6. Contact

For questions about this policy or data handling, open an issue at [GitHub Issues](https://github.com/feiflyfly/SmartAppDrawer/issues).

> Chinese version: [PRIVACY.md](PRIVACY.md).
