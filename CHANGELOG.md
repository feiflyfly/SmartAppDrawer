# Changelog

All notable changes to **SmartAppDrawer（智能分类抽屉）** are documented in this file.  
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and tags follow [Semantic Versioning](https://semver.org/).

> All published APKs (`v2.1.3–v2.8.0`) are signed with the same official release certificate (SHA-256: `fe6ef58a4bc345445764cc4c77541f630c1bb333d918db525de6007f6f42c80e`) and support in-place upgrades.

## [Unreleased]

## [v2.8.0] - 2027-01-02 (`versionCode 41`)

### Added
- **Automatic system-language switching (English + Simplified Chinese)**:
  - Default `res/values/strings.xml` switched to English with `res/values-zh/strings.xml` for Simplified Chinese (app name, Quick Settings tile, widget label/layout/empty states, shortcuts, and sponsor note).
  - Zero-dependency `I18n.java` helper mapping all 4 virtual tabs, 28 built-in categories, 8 AI provider names, 5 edge handle colors, and 24 built-in icon labels while keeping canonical stored category IDs, custom rules, and JSON backup keys unchanged.
  - Localized `MainActivity`, `SettingsSheetHelper` (4 tabs + More Tools + diagnostics), `OnboardingSheetHelper` (4 steps), `DialogsController`, `RuleEcoHelper`, `EdgeSidebarService` notifications, `WidgetConfigActivity`, `CategoryWidgetProvider`, and `AiClient` connection diagnostics / errors.

### Release Verification
- APK: `智能分类抽屉-v2.8.0.apk` (`254,459` bytes / `248 KB`)
- SHA-256: `00b4d8453d1d9402e763fd16ebab5baf04f6ada84a0a7b03c57fbc0952748d57`

---

## [v2.7.0] - 2027-01-02 (`versionCode 40`)

### Added
- First-class **xAI Grok** AI provider preset (`https://api.x.ai/v1`, default model `grok-4.3`, expanding presets from 7 to 8) with `isXaiEndpoint()` helper, diagnostic hint, backwards-compatible provider index migration (`6 → 7` for legacy Custom OpenAI users), JSON backup import guard, and 5 new unit tests (`78` total passing).
- `PRIVACY.md`, `PRIVACY.en.md`, `CHANGELOG.md`, and `CONTRIBUTING.md` community/security documentation.
- ROM compatibility matrix, "Why no Gradle?" engineering note, dynamic Shields.io badges (Release / dynamic total Downloads / CI / License / Android 8.0+), and structured GitHub Issue templates (`.github/ISSUE_TEMPLATE/bug_report.yml`, `rule_submission.yml`, `config.yml`).

### Changed
- Unified APK size wording across READMEs to match the exact GitHub Release artifact (`232 KB` / `238,075 bytes`).
- Upgraded `README.en.md` overview with a compact 5-column engineering metrics table and highlights.

### Release Verification
- APK: `智能分类抽屉-v2.7.0.apk` (`238,075` bytes / `232 KB`)
- SHA-256: `094f8d77712f98b90cbe99bb2979655f3f136b34d0f4a835885ba8b94b791215`

---

## [v2.6.8] - 2026-12-31 (`versionCode 39`)

### Added
- **「纯透壁纸」(Pure Transparent Wallpaper) preset**: expanded quick presets to `锤子宫格 | 壁纸透视 | 纯透壁纸 | 极简纯净`. Zero mask, zero gradient, zero blur, zero borders/hairlines; white labels with dark drop shadows for readability on busy wallpapers.
- **Shared local wallpaper engine**: upgraded `WallpaperBlurHelper` into a unified opaque engine for both 「壁纸透视」 (`r=48` offline StackBlur) and 「纯透壁纸」 (`r=0` sharp original) — pick an image once and switch presets instantly via `loadCachedOnly` without re-picking.
- **4-step bottom-sheet onboarding (`OnboardingSheetHelper`)**: replaced the legacy 3-step text dialog with swipeable grouped cards, `1/4` badge, capsule indicator, directional transition animation, and one-tap actions.

### Fixed
- **ColorOS / OnePlus 15T ghosting & flash mitigation**: verified via `diagA` / `diagB2` device tests that opaque local wallpaper eliminates cold-start white flash, launcher clock/icon bleed-through, `+1.77s` snapshot overlay, and black-halo glow; system-wallpaper fallback uses `windowIsTranslucent="true"` + dynamic `setTranslucent(...)` and a 220ms reveal transition.

### Release Verification
- APK: `智能分类抽屉-v2.6.8.apk` (`238,075` bytes / `232 KB`)
- SHA-256: `e4d71dc12096309e3e1b73a3af47e4ec0c82e095797e93979b49cb89863cc895`

---

## [v2.6.3] - 2026-12-30 (`versionCode 34`)

### Added
- **Offline StackBlur wallpaper engine (`v2.6.0`)**: zero-dep, storage-permission-free `WallpaperBlurHelper` (~11ms at 420×910, 100% opaque).
- **120Hz smooth background transitions (`v2.6.1`)**: added `CrossfadeBackgroundDrawable` (220ms cubic ease-out) and synced mask scaling in `CenterCropTintDrawable`.
- **Per-frame clear grid (`v2.6.2`)**: added `ClearGridView` (`PorterDuff.Mode.SRC` / explicit `CLEAR`) to eliminate immediate-scroll double-icon ghosting.
- **Modular 4-tab Settings & More Tools sheets (`v2.5.0`)**: extracted `SettingsSheetHelper` with grouped cards (`外观 / 规则 / 把手 / AI`), live badges, and sticky save bar.
- **Android 12+ cross-window blur guard (`v2.5.2`)**: `CrossWindowBlurEnabledListener` enforces a soft backdrop floor when system blur is disabled.

### Fixed
- Eliminated warm-launch rescan flicker and deferred mid-scroll refreshes while preserving window state (`v2.6.3`).
- Eliminated cold-start SplashScreen icon leak via transparent `values-v31` / `values-night-v31` theme (`v2.5.3`).
- Permanently removed `FLAG_BLUR_BEHIND` to fix ColorOS warm-launch black background and 48px halo glow (`v2.5.4–v2.5.6`).

### Release Verification
- APK: `229,883` bytes (`225 KB`)
- SHA-256: `26bcd8932517565468e2613d8a3a71c0d44142b578bdad18357b09b16c0e232f`

---

## [v2.4.0] - 2026-12-30 (`versionCode 23`)

### Added
- **Manual-only online rule dictionary sync (`RuleEcoHelper`)**: HTTPS sync of `assets/default_rules.json` (`cdn.jsdelivr.net` → `raw.githubusercontent.com` fallback), SHA-256 check, strict JSON/regex validation, atomic save, hot reload, and one-tap restore to built-in rules.
- **Opt-in rule contribution**: select manually adjusted apps to open a pre-filled GitHub Issue or copy a JSON `exceptions` snippet.
- **CI gatekeeping**: added zero-dep validator `scripts/validate_rules.py` and `.github/workflows/ci.yml` running rule checks and `CoreLogicTest` on `push` / `pull_request`.

### Changed
- Aligned README and onboarding wording around the honest dual-engine positioning (`28 categories / 99 exceptions / 724 keyword/regex tokens` offline + optional BYOK/Ollama AI).

### Release Verification
- APK: `213,499` bytes (`209 KB`)

---

## [v2.3.0] - 2026-12-29 (`versionCode 22`)

### Added
- **Smartisan OS–inspired seamless hairline grid** (new default): zero-gap grid with `1px` bevel highlights/dividers, `12dp` outer corner clip, `44dp` icons with centered labels, and adjustable tile opacity (`0%–100%`, default `38%`), alongside optional `10dp` micro-cards.
- **Expanded third-party icon pack support**: added extended Intent filters & Android 11+ `<queries>` declarations (ADW / Nova / Lawnchair / SmartLauncher / OnePlus), `res/xml/appfilter.xml` + `assets/appfilter.xml`, dynamic `<calendar>` icons, and deterministic `iconback`/`iconmask`/`iconupon`/`scale` fallbacks.

### Fixed
- **Oval icon / thick border bug**: removed accidental `ConstantState.newDrawable(getResources())` scaling that multiplied pixel corners and strokes by `densityDpi / 160` (3×–3.5×).
- **Wallpaper-blur scroll ghosting**: consolidated translucent window background drawing and triggered `DecorView` invalidation on scroll.
- Shortened Settings preset chip labels so they no longer truncate.

### Release Verification
- APK: `205,307` bytes (`201 KB`)

---

## [v2.2.3] - 2026-12-29 (`versionCode 21`)

### Added
- **Expanded offline rule dictionary**: grew from 25 to **28 categories** (added `网络代理`, `密码安全`, `网盘存储`) with 100+ new exact app exceptions and multi-tag rules.
- **Custom category icons**: 24 built-in Material-style vector icons, local gallery image picker (cropped to `128×128` rounded WebP), and 3 rail display modes (text-only / icon+text / icon-only).
- **Community templates**: added `.github/ISSUE_TEMPLATE/rule_request.md` and `.github/PULL_REQUEST_TEMPLATE.md`.
- **App card opacity slider (`0%–100%`)** with `10dp` rounded square corners and `LauncherApps` icon loading priority.

### Changed
- **Smooth 60/120fps scrolling**: moved icon decoding to pure-memory `LruCache` + background threads and cached card/badge `Drawable.ConstantState`.
- Improved rule priority (`网络代理` / `密码安全` / `网盘存储` / `浏览器` before `数码社区`) and narrowed `github` matching to `com.github.android`.

### Release Verification
- APK: `201,211` bytes (`197 KB`)

---

## [v2.1.6] - 2026-12-28 (`versionCode 15`)

### Added
- Liquid-glass backdrop and card highlights with **Background Opacity (`0%–100%`)** slider and quick visual presets.
- **Follow System Light / Dark theme** setting (Follow System / Always Light / Always Dark).
- Toggle to **hide category app counts** on the side rail.
- **In-app Update Checker** (`⋯ → 检查更新`, queries GitHub Releases).
- First-run **3-step interactive onboarding** and online illustrated user guide (`docs/USER_GUIDE.md` + 4 quick-start cards).

### Fixed
- Eliminated wallpaper-blur scroll flicker by removing conflicting `FLAG_BLUR_BEHIND` and disabling `GridView` / `ScrollView` edge glow and drawing cache.

### Release Verification
- APK: `170,744` bytes (`167 KB`)
- SHA-256: `2354c48540d0f9e810acd7bfbce82f8749d044d445feb0a4724e8dfa399dc0c8`

---

## [v2.1.5] - 2026-12-28 (`versionCode 14`)

### Added
- **No-API-Key friendly onboarding**: tapping `AI 分类` without a key now opens a guide with one-tap offline rule reclassification and a **1-Minute Free Key** provider picker (SiliconFlow, ModelScope, Google Gemini, local Ollama).
- **Edge handle foreground keep-alive**: upgraded `EdgeSidebarService` to a silent low-priority `specialUse` foreground service with a quick link to system battery/background settings.

### Fixed
- Disabled `GridView` default scrolling cache (`cacheColorHint` transparent), enforced `PixelFormat.TRANSLUCENT` and `setDimAmount(0f)` to eliminate white blocks and ghosting under wallpaper blur.

### Release Verification
- APK: `166,648` bytes (`163 KB`)
- SHA-256: `a27bf8f1c392f12df48ed130de9a5c5a508b87383c997717b4f08bc10dd69cdf`

---

## [v2.1.4] - 2026-12-27 (`versionCode 13`)

### Added
- **Global search by default**: typing in the search bar searches across all non-hidden apps regardless of the active category tab (on `已隐藏`, searches hidden apps only).
- **Visual presets & one-tap restore**: added `视觉最佳（默认）/ 壁纸毛玻璃 / 极简纯净` chips and restore button.
- **Ergonomic edge handle overhaul**: new default right-thumb arc (`right 64%`, `35%` opacity, `88×5dp`, `16dp` minimum touch zone), live preview box, 5 color swatches, opacity/length/width sliders, and JSON backup inclusion.
- Wired official repository and sponsor links (`feiflyfly/SmartAppDrawer`).

### Changed
- **41% APK size reduction** (`271 KB → 159 KB`) by compressing bundled QR codes from PNG/JPG (`158 KB`) to WebP (`33 KB`).

### Release Verification
- APK: `162,552` bytes (`159 KB`)
- SHA-256: `9e579a508845f10449cd8f1b31996e4dc66012e2e32fe160f9b8780f94205178`

---

## [v2.1.3] - 2026-12-27 (`versionCode 12`)

### Added
- Initial public GitHub release of the zero-dependency Java 11 Android smart app drawer.
- Fine-grained multi-label classification (`一应用多标签`), streaming 3-way concurrent OpenAI-compatible AI client with 7 built-in presets, 4-stage DNS/TCP/TLS/HTTP diagnostics, Google four-color vector UI, Android 12+ wallpaper blur, Quick Settings tile, category widget, edge floating handle, JSON backup/restore, and Android Keystore AES-256-GCM API key encryption.

### Release Verification
- APK: `277,238` bytes (`271 KB`)
- SHA-256: `10d459ea2082ae591a9e0710a1303e0b997c4741d518e02ddfa7891d3cad98d9`
