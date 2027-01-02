package com.zhao.appdrawer;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Cleanly encapsulates Settings, Category Manager, Custom Rules, AI Diff Preview,
 * Backup/Restore, and App Multi-Tag dialogs using theme-aware AlertDialogs.
 */
final class DialogsController {
    interface Host {
        ThemeUtils getThemeUtils();
        PrefsStore getPrefs();
        AppRepository getRepo();
        AiClient getAiClient();
        List<AppItem> getAllApps();
        boolean isAlive();
        void onAppearanceChanged();
        void onDataChanged(boolean refreshWidgets);
        void requestExportDocument();
        void requestImportDocument();
        void toggleEdgeService(boolean enable);
        void enterMultiSelect(AppItem initial);
        void triggerAiClassify();
        void runLocalRuleReclassify();
        void requestPickCategoryIcon(String catName);
        void requestPickCustomWallpaper();
        void clearCustomWallpaper();
        void clearIconCache();
    }

    private final MainActivity activity;
    private final Host host;

    DialogsController(MainActivity activity, Host host) {
        this.activity = activity;
        this.host = host;
    }

    private AlertDialog.Builder builder() {
        return new AlertDialog.Builder(activity, host.getThemeUtils().dialogThemeRes());
    }

    private TextView sectionLabel(String text) {
        ThemeUtils th = host.getThemeUtils();
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setTextColor(th.colorAccent);
        tv.setPadding(0, th.dp(activity, 14), 0, th.dp(activity, 4));
        return tv;
    }

    private TextView subLabel(String text) {
        ThemeUtils th = host.getThemeUtils();
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTextColor(th.colorSub);
        tv.setPadding(0, th.dp(activity, 8), 0, th.dp(activity, 2));
        return tv;
    }

    private EditText field(String hint, String value, boolean secret) {
        ThemeUtils th = host.getThemeUtils();
        EditText et = new EditText(activity);
        et.setHint(hint);
        et.setText(value == null ? "" : value);
        et.setSingleLine(true);
        et.setTextSize(14);
        et.setTextColor(th.colorText);
        et.setHintTextColor(th.colorSub);
        if (secret) {
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        return et;
    }

    private LinearLayout dialogContainer() {
        ThemeUtils th = host.getThemeUtils();
        LinearLayout ll = new LinearLayout(activity);
        ll.setOrientation(LinearLayout.VERTICAL);
        int h = th.dp(activity, 20);
        int v = th.dp(activity, 10);
        ll.setPadding(h, v, h, v);
        return ll;
    }

    // ---- 1. Settings Sheet (delegated to modular SettingsSheetHelper) ----
    void showSettings() {
        SettingsSheetHelper.showSettingsSheet(activity, host, this);
    }

    // ---- 2. Overflow / More Tools Sheet (delegated to modular SettingsSheetHelper) ----
    void showMoreMenu() {
        SettingsSheetHelper.showMoreMenuSheet(activity, host, this);
    }

    // ---- 2b. Optional Sponsor / Donation Dialog ----
    void showSponsorDialog() {
        ThemeUtils th = host.getThemeUtils();
        LinearLayout box = dialogContainer();

        TextView note = new TextView(activity);
        note.setText(activity.getString(R.string.sponsor_note));
        note.setTextSize(13.5f);
        note.setTextColor(th.colorText);
        note.setLineSpacing(th.dp(activity, 2), 1.15f);
        note.setPadding(0, 0, 0, th.dp(activity, 12));
        box.addView(note);

        int count = 0;
        int wechatQr = activity.getResources().getIdentifier("qr_wechat", "drawable", activity.getPackageName());
        if (wechatQr != 0) {
            box.addView(actionButton(t("打开微信赞赏 / 收款码", "WeChat Tip QR"), v -> showQrDialog(t("微信支持", "WeChat Support"), wechatQr)));
            count++;
        }
        int alipayQr = activity.getResources().getIdentifier("qr_alipay", "drawable", activity.getPackageName());
        if (alipayQr != 0) {
            box.addView(actionButton(t("打开支付宝赞赏 / 收款码", "Alipay Tip QR"), v -> showQrDialog(t("支付宝支持", "Alipay Support"), alipayQr)));
            count++;
        }
        String sponsorGithub = activity.getString(R.string.sponsor_github_url);
        String sponsorLabel = sponsorGithub.contains("github.com/sponsors") ? "GitHub Sponsors" : t("前往 GitHub 支持项目", "Support on GitHub");
        count += addSponsorLinkButton(box, sponsorLabel, sponsorGithub);
        count += addSponsorLinkButton(box, t("爱发电支持", "Afdian"), activity.getString(R.string.sponsor_afdian_url));
        count += addSponsorLinkButton(box, "Buy Me a Coffee", activity.getString(R.string.sponsor_coffee_url));
        count += addSponsorLinkButton(box, t("前往 GitHub 仓库点 Star", "Star on GitHub"), activity.getString(R.string.github_repo_url));

        if (count == 0) {
            TextView hint = new TextView(activity);
            hint.setText(t("当前为未配置链接的开源模板构建。\n\n如果你是作者，发布前只需：\n1. 在 res/values/strings.xml 中填写 GitHub / 爱发电 / Buy Me a Coffee 链接；\n2. 可选：放入 res/drawable/qr_wechat.webp（或 .png）与 qr_alipay.webp（或 .jpg），重新构建即可自动显示赞赏码。\n（留空则不会显示任何无效链接。）", "No sponsor links are configured in this template build. Fill in strings.xml before releasing."));
            hint.setTextSize(12.5f);
            hint.setTextColor(th.colorSub);
            hint.setLineSpacing(th.dp(activity, 2), 1.12f);
            box.addView(hint);
        }

        ScrollView sv = new ScrollView(activity);
        sv.addView(box);
        builder().setTitle(t("支持作者 / 请喝杯咖啡", "Support the Developer"))
                .setView(sv)
                .setPositiveButton(t("知道了", "OK"), null)
                .show();
    }

    private TextView presetChip(String text) {
        ThemeUtils th = host.getThemeUtils();
        TextView tv = new TextView(activity);
        tv.setText(text);
        tv.setTextSize(12);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setPadding(th.dp(activity, 8), th.dp(activity, 8), th.dp(activity, 8), th.dp(activity, 8));
        return tv;
    }

    private LinearLayout.LayoutParams presetChipLp(ThemeUtils th, boolean trailingGap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (trailingGap) lp.rightMargin = th.dp(activity, 6);
        return lp;
    }

    private void stylePresetChip(TextView chip, boolean active, ThemeUtils th) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(th.dp(activity, 999f));
        if (active) {
            bg.setColor(Color.argb(th.night ? 70 : 28, 26, 115, 232));
            bg.setStroke(Math.max(1, th.dp(activity, 1.4f)), th.colorAccent);
            chip.setTextColor(th.night ? Color.parseColor("#93C5FD") : th.colorAccent);
        } else {
            bg.setColor(th.night ? Color.argb(30, 255, 255, 255) : Color.argb(14, 15, 23, 42));
            bg.setStroke(Math.max(1, th.dp(activity, 0.8f)), th.night ? 0x26FFFFFF : 0x1A0F172A);
            chip.setTextColor(th.colorSub);
        }
        chip.setBackground(bg);
    }

    private Button actionButton(String text, View.OnClickListener listener) {
        ThemeUtils th = host.getThemeUtils();
        Button b = new Button(activity);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(th.colorText);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = th.dp(activity, 8);
        b.setLayoutParams(lp);
        b.setOnClickListener(listener);
        return b;
    }

    private int addSponsorLinkButton(LinearLayout box, String label, String rawUrl) {
        String url = rawUrl == null ? "" : rawUrl.trim();
        if (!url.startsWith("https://") && !url.startsWith("http://")) return 0;
        box.addView(actionButton(label, v -> openExternalUrl(url)));
        return 1;
    }

    private void showQrDialog(String title, int drawableResId) {
        ThemeUtils th = host.getThemeUtils();
        LinearLayout box = dialogContainer();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        android.widget.ImageView iv = new android.widget.ImageView(activity);
        iv.setImageResource(drawableResId);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        int width = th.dp(activity, 250);
        box.addView(iv, new LinearLayout.LayoutParams(width, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView tip = subLabel(t("可截图后在对应 App 中扫一扫，感谢支持！", "Screenshot and scan in the corresponding app. Thank you!"));
        tip.setGravity(Gravity.CENTER);
        box.addView(tip);
        ScrollView sv = new ScrollView(activity);
        sv.addView(box);
        builder().setTitle(title)
                .setView(sv)
                .setPositiveButton(t("关闭", "Close"), null)
                .show();
    }

    void openExternalUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Throwable e) {
            toast(t("无法打开链接：", "Cannot open link: ") + url);
        }
    }

    // ---- 2.5 No-Key Friendly Fallback & Free Key Guide ----
    void showNoApiKeyGuide() {
        builder().setTitle(t("未填写 API Key · 仍可免费使用", "No API Key · Still Works Offline"))
                .setMessage(t("软件已内置本地离线规则，不填 Key 也已自动分好大部分常见应用。\n\n如需用 AI 对剩余小众应用做精细多标签分类：\n• 可直接免费领取一个 API Key（硅基流动 / 魔搭 / Gemini，1 分钟搞定）\n• 或先点「用本地规则重分」立即刷新",
                        "Built-in offline rules already sort most common apps without an API key.\n\nTo refine niche apps with AI:\n• Grab a free API key (Gemini / SiliconFlow / ModelScope) or use local Ollama\n• Or tap Re-sort Offline to refresh immediately."))
                .setPositiveButton(t("免费领 Key", "Free Key Guide"), (d, w) -> showFreeKeyProvidersDialog())
                .setNeutralButton(t("用本地规则重分", "Re-sort Offline"), (d, w) -> host.runLocalRuleReclassify())
                .setNegativeButton(t("去填 Key", "Open Settings"), (d, w) -> showSettings())
                .show();
    }

    void showFreeKeyProvidersDialog() {
        ThemeUtils th = host.getThemeUtils();
        LinearLayout box = dialogContainer();

        TextView intro = new TextView(activity);
        intro.setText(t("以下服务均提供免费额度，点击即可打开官网领 Key，或一键切好对应预设：", "These providers offer free tiers or run locally with no key:"));
        intro.setTextSize(13f);
        intro.setTextColor(th.colorText);
        intro.setPadding(0, 0, 0, th.dp(activity, 10));
        box.addView(intro);

        addFreeProviderCard(box,
                t("1. 硅基流动 SiliconFlow（国内推荐）", "1. SiliconFlow"),
                t("注册送免费体验额度，7B/8B 模型长期免费、国内直连极快。", "Free starter quota and free 7B/8B models with fast latency."),
                3, "https://cloud.siliconflow.cn/");
        addFreeProviderCard(box,
                t("2. 魔搭 ModelScope（零门槛）", "2. ModelScope"),
                t("绑定账号每日免费 API 调用次数，国内直连无需特殊网络。", "Daily free API calls with an account."),
                4, "https://modelscope.cn/my/myaccesstoken");
        addFreeProviderCard(box,
                "3. Google Gemini（AI Studio）",
                t("官方提供免费额度层（gemini-3.1-flash-lite），适合有网络环境。", "Official free tier (gemini-3.1-flash-lite) via Google AI Studio."),
                0, "https://aistudio.google.com/apikey");
        addFreeProviderCard(box,
                t("4. 本地 Ollama（完全免 Key）", "4. Local Ollama (No Key)"),
                t("局域网连电脑本地模型，零费用、零数据外传。", "Connect to your local machine — zero cost, fully offline."),
                5, "https://ollama.com/");

        ScrollView sv = new ScrollView(activity);
        sv.addView(box);
        builder().setTitle(t("1 分钟免费获取 API Key", "Get a Free API Key"))
                .setView(sv)
                .setPositiveButton(t("关闭", "Close"), null)
                .show();
    }

    private void addFreeProviderCard(LinearLayout parent, String title, String desc, int providerIdx, String url) {
        ThemeUtils th = host.getThemeUtils();
        PrefsStore prefs = host.getPrefs();
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(th.dp(activity, 12), th.dp(activity, 10), th.dp(activity, 12), th.dp(activity, 10));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(th.dp(activity, 12f));
        bg.setColor(th.night ? Color.argb(36, 255, 255, 255) : Color.argb(14, 15, 23, 42));
        bg.setStroke(Math.max(1, th.dp(activity, 0.8f)), th.night ? 0x26FFFFFF : 0x1A0F172A);
        card.setBackground(bg);

        TextView tvTitle = new TextView(activity);
        tvTitle.setText(title);
        tvTitle.setTextSize(14f);
        tvTitle.setTextColor(th.colorText);
        card.addView(tvTitle);

        TextView tvDesc = new TextView(activity);
        tvDesc.setText(desc);
        tvDesc.setTextSize(12f);
        tvDesc.setTextColor(th.colorSub);
        tvDesc.setPadding(0, th.dp(activity, 3), 0, th.dp(activity, 8));
        card.addView(tvDesc);

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button openBtn = new Button(activity);
        openBtn.setText(t("打开官网领 Key", "Open Console"));
        openBtn.setAllCaps(false);
        openBtn.setOnClickListener(v -> openExternalUrl(url));
        row.addView(openBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button pickBtn = new Button(activity);
        pickBtn.setText(t("选用此预设", "Use Preset"));
        pickBtn.setAllCaps(false);
        pickBtn.setTextColor(th.colorAccent);
        pickBtn.setOnClickListener(v -> {
            prefs.saveAiConfig(
                    providerIdx,
                    AiClient.PROVIDER_BASES[providerIdx],
                    AiClient.PROVIDER_MODELS[providerIdx],
                    prefs.getApiKey(),
                    prefs.getAiInstruction(),
                    prefs.isAiJsonMode(),
                    prefs.isAiIncremental());
            toast(t("已切换到 ", "Switched to ") + I18n.providerName(activity, providerIdx));
            showSettings();
        });
        row.addView(pickBtn, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(row);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = th.dp(activity, 8);
        parent.addView(card, lp);
    }

    // ---- 2.6 Onboarding, Illustrated Guide & Update Checker ----
    void showGuideChooser() {
        String[] items = {
                t("查看 4 步新手引导（应用内速览）", "Replay 4-step quick tour"),
                t("打开在线图文教程（含 4 张高清图卡）", "Open online user guide")
        };
        builder().setTitle(t("使用教程", "User Guide"))
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        showOnboardingGuide(true);
                    } else {
                        String repo = activity.getString(R.string.github_repo_url).trim();
                        if (repo.isEmpty()) repo = "https://github.com/feiflyfly/SmartAppDrawer";
                        openExternalUrl(repo + "/blob/main/docs/USER_GUIDE.md");
                    }
                })
                .setNegativeButton(t("关闭", "Close"), null)
                .show();
    }

    void showOnboardingGuide(boolean replay) {
        OnboardingSheetHelper.show(activity, host, this, replay);
    }

    void checkForUpdates() {
        String repo = activity.getString(R.string.github_repo_url).trim();
        if (repo.isEmpty()) repo = "https://github.com/feiflyfly/SmartAppDrawer";
        final String releasesPage = repo + "/releases";
        final String currentVer = getAppVersionName();

        AlertDialog loading = builder().setTitle(t("检查更新", "Check for Updates"))
                .setMessage(t("正在连接 GitHub 查询最新版本…", "Checking GitHub Releases…"))
                .setNegativeButton(t("取消", "Cancel"), null)
                .show();

        new Thread(() -> {
            String apiUrl = "https://api.github.com/repos/feiflyfly/SmartAppDrawer/releases/latest";
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(apiUrl).openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "SmartAppDrawer/" + currentVer);
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    throw new RuntimeException("HTTP " + code);
                }
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
                JSONObject obj = new JSONObject(sb.toString());
                String tag = obj.optString("tag_name", "").trim();
                String htmlUrl = obj.optString("html_url", releasesPage);
                String body = obj.optString("body", "").trim();
                String apkUrl = "";
                JSONArray assets = obj.optJSONArray("assets");
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a != null && a.optString("name", "").endsWith(".apk")) {
                            apkUrl = a.optString("browser_download_url", "");
                            break;
                        }
                    }
                }
                final String finalTag = tag;
                final String finalDownload = apkUrl.isEmpty() ? htmlUrl : apkUrl;
                final String finalPage = htmlUrl;
                final String shortNotes = body.length() > 360 ? body.substring(0, 360) + "…" : body;
                final boolean newer = isNewerVersion(tag, currentVer);

                activity.runOnUiThread(() -> {
                    if (!host.isAlive() || !loading.isShowing()) return;
                    loading.dismiss();
                    if (newer) {
                        builder().setTitle(t("发现新版本 ", "Update Available: ") + finalTag)
                                .setMessage(I18n.isZh(activity) ? ("当前版本：v" + currentVer + "\n最新版本：" + finalTag + (shortNotes.isEmpty() ? "" : "\n\n更新内容：\n" + shortNotes)) : ("Current: v" + currentVer + "\nLatest: " + finalTag + (shortNotes.isEmpty() ? "" : "\n\nNotes:\n" + shortNotes)))
                                .setPositiveButton(t("前往下载更新", "Download"), (d, w) -> openExternalUrl(finalDownload))
                                .setNeutralButton(t("查看发布页", "Release Page"), (d, w) -> openExternalUrl(finalPage))
                                .setNegativeButton(t("暂不更新", "Later"), null)
                                .show();
                    } else {
                        builder().setTitle(t("已是最新版本", "Up to Date"))
                                .setMessage(I18n.isZh(activity) ? ("当前版本 v" + currentVer + " 已是最新（GitHub 最新：" + finalTag + "）。") : ("You are on the latest version v" + currentVer + " (GitHub: " + finalTag + ")."))
                                .setNeutralButton(t("打开 Releases 页面", "Open Releases"), (d, w) -> openExternalUrl(finalPage))
                                .setPositiveButton(t("知道了", "OK"), null)
                                .show();
                    }
                });
            } catch (Throwable e) {
                activity.runOnUiThread(() -> {
                    if (!host.isAlive() || !loading.isShowing()) return;
                    loading.dismiss();
                    builder().setTitle(t("检查更新失败", "Update Check Failed"))
                            .setMessage(I18n.isZh(activity) ? ("无法连接到 GitHub（" + e.getMessage() + "）。\n你也可以直接在浏览器打开 Releases 页面查看最新安装包。") : ("Could not reach GitHub (" + e.getMessage() + ").\nYou can open the Releases page in your browser."))
                            .setPositiveButton(t("打开 Releases 页面", "Open Releases"), (d, w) -> openExternalUrl(releasesPage))
                            .setNegativeButton(t("关闭", "Close"), null)
                            .show();
                });
            } finally {
                if (conn != null) {
                    try { conn.disconnect(); } catch (Throwable ignored) {}
                }
            }
        }, "check-update").start();
    }

    private static boolean isNewerVersion(String remoteTag, String localVer) {
        String r = remoteTag == null ? "" : remoteTag.replaceFirst("^[vV]", "").trim();
        String l = localVer == null ? "" : localVer.replaceFirst("^[vV]", "").trim();
        if (r.isEmpty()) return false;
        String[] rp = r.split("\\.");
        String[] lp = l.split("\\.");
        int len = Math.max(rp.length, lp.length);
        for (int i = 0; i < len; i++) {
            int rv = i < rp.length ? parseIntSafe(rp[i]) : 0;
            int lv = i < lp.length ? parseIntSafe(lp[i]) : 0;
            if (rv != lv) return rv > lv;
        }
        return false;
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9].*$", ""));
        } catch (Throwable e) {
            return 0;
        }
    }

    private String getAppVersionName() {
        try {
            return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (Throwable e) {
            return "2.1.6";
        }
    }

    // ---- 3. App Multi-Tag Picker ----
    void showTagEditor(List<AppItem> targets, Runnable onDone) {
        if (targets == null || targets.isEmpty()) return;
        PrefsStore prefs = host.getPrefs();
        List<String> allCats = prefs.getCategoryOrder(host.getRepo().getRuleEngine(), host.getAllApps());
        allCats.remove(RuleEngine.TAB_ALL);
        allCats.remove(RuleEngine.TAB_COMMON);
        allCats.remove(RuleEngine.TAB_RECENT);
        allCats.remove(RuleEngine.TAB_HIDDEN);

        boolean[] checked = new boolean[allCats.size()];
        if (targets.size() == 1) {
            AppItem single = targets.get(0);
            for (int i = 0; i < allCats.size(); i++) {
                checked[i] = single.hasCategory(allCats.get(i));
            }
        }
        String title = targets.size() == 1
                ? (I18n.isZh(activity) ? ("编辑「" + targets.get(0).label + "」标签（可多选）") : ("Edit labels for " + targets.get(0).label))
                : (I18n.isZh(activity) ? ("将选中的 " + targets.size() + " 个应用设为分类") : ("Set labels for " + targets.size() + " apps"));

        builder().setTitle(title)
                .setMultiChoiceItems(I18n.displayCategories(activity, allCats), checked, (d, which, isC) -> checked[which] = isC)
                .setNeutralButton(t("＋ 新建分类", "+ New Category"), (d, w) -> promptNewCategory(name -> {
                    prefs.unDismissCategory(name);
                    List<String> order = prefs.getCategoryOrder(host.getRepo().getRuleEngine(), host.getAllApps());
                    if (!order.contains(name)) {
                        order.add(name);
                        prefs.saveCategoryOrder(order);
                    }
                    for (AppItem a : targets) {
                        Set<String> next = new LinkedHashSet<>(a.tags);
                        if (next.size() == 1 && next.contains(RuleEngine.CAT_OTHER)) next.clear();
                        next.add(name);
                        prefs.setManualTags(a.pkg, new ArrayList<>(next));
                    }
                    host.getRepo().reResolveAllCategories(host.getAllApps());
                    host.onDataChanged(true);
                    toast(t("已加入「" + name + "」", "Added to " + I18n.displayCategory(activity, name)));
                    if (onDone != null) onDone.run();
                }))
                .setPositiveButton(t("保存", "Save"), (d, w) -> {
                    List<String> chosen = new ArrayList<>();
                    for (int i = 0; i < allCats.size(); i++) {
                        if (checked[i]) chosen.add(allCats.get(i));
                    }
                    if (chosen.isEmpty()) chosen.add(RuleEngine.CAT_OTHER);
                    for (AppItem a : targets) {
                        prefs.setManualTags(a.pkg, chosen);
                    }
                    host.getRepo().reResolveAllCategories(host.getAllApps());
                    host.onDataChanged(true);
                    toast(targets.size() == 1
                            ? targets.get(0).label + " → " + String.join(" · ", I18n.displayCategories(activity, chosen))
                            : (I18n.isZh(activity) ? ("已更新 " + targets.size() + " 个应用") : ("Updated " + targets.size() + " apps")));
                    if (onDone != null) onDone.run();
                })
                .setNegativeButton(t("取消", "Cancel"), null)
                .show();
    }

    // ---- 4. Category Manager ----
    void showCategoryManager() {
        PrefsStore prefs = host.getPrefs();
        List<String> order = prefs.getCategoryOrder(host.getRepo().getRuleEngine(), host.getAllApps());
        String[] items = new String[order.size() + 1];
        for (int i = 0; i < order.size(); i++) {
            String cat = order.get(i);
            int count = 0;
            for (AppItem a : host.getAllApps()) {
                if (!a.hidden && a.hasCategory(cat)) count++;
            }
            items[i] = I18n.displayCategory(activity, cat) + (I18n.isZh(activity) ? ("（" + count + "）") : (" (" + count + ")"));
        }
        items[order.size()] = t("＋ 新建分类…", "+ New category…");

        builder().setTitle(t("分类管理", "Manage Categories"))
                .setItems(items, (d, which) -> {
                    if (which == order.size()) {
                        promptNewCategory(name -> {
                            prefs.unDismissCategory(name);
                            if (!order.contains(name)) order.add(name);
                            prefs.saveCategoryOrder(order);
                            host.onDataChanged(true);
                            toast(t("已新建分类：", "Created category: ") + name);
                            showCategoryManager();
                        });
                    } else {
                        showSingleCategoryActions(order, which);
                    }
                })
                .setNegativeButton(t("关闭", "Close"), null)
                .show();
    }

    void showSingleCategoryActionsByName(String cat) {
        if (cat == null) return;
        PrefsStore prefs = host.getPrefs();
        List<String> order = prefs.getCategoryOrder(host.getRepo().getRuleEngine(), host.getAllApps());
        int idx = order.indexOf(cat);
        if (idx < 0) {
            order.add(cat);
            idx = order.size() - 1;
        }
        showSingleCategoryActions(order, idx);
    }

    private void showSingleCategoryActions(List<String> order, int index) {
        String cat = order.get(index);
        PrefsStore prefs = host.getPrefs();
        int count = 0;
        for (AppItem a : host.getAllApps()) {
            if (!a.hidden && a.hasCategory(cat)) count++;
        }
        List<String> opts = new ArrayList<>();
        String catDisp = I18n.displayCategory(activity, cat);
        String optIcon = t("设置分类图标（内置 / 相册图片）", "Set icon (built-in / gallery)");
        String optAi = I18n.isZh(activity) ? ("用 AI 细分重排此分类（" + count + " 个）") : ("Refine with AI (" + count + ")");
        String optDel = t("一键删除分类（重复项仅移除标签，其余归「其他」）", "Delete category (keep multi-tagged apps)");
        String optRename = t("重命名", "Rename");
        String optMerge = t("合并到其他分类…", "Merge into another…");
        String optUp = t("上移一位", "Move up");
        String optDown = t("下移一位", "Move down");
        opts.add(optIcon);
        if (count > 0) opts.add(optAi);
        if (!RuleEngine.CAT_OTHER.equals(cat)) opts.add(optDel);
        opts.add(optRename);
        opts.add(optMerge);
        if (index > 0) opts.add(optUp);
        if (index < order.size() - 1) opts.add(optDown);

        builder().setTitle(I18n.isZh(activity) ? ("管理「" + catDisp + "」（" + count + "）") : ("Manage \"" + catDisp + "\" (" + count + ")"))
                .setItems(opts.toArray(new String[0]), (d, which) -> {
                    String pick = opts.get(which);
                    if (pick.equals(optIcon)) {
                        showCategoryIconPicker(cat);
                    } else if (pick.equals(optAi)) {
                        activity.startAiClassifyForCategory(cat);
                    } else if (pick.equals(optDel)) {
                        int n = prefs.dissolveCategory(cat, host.getRepo().getRuleEngine(), host.getAllApps());
                        host.getRepo().reResolveAllCategories(host.getAllApps());
                        host.onDataChanged(true);
                        toast(I18n.isZh(activity) ? ("已删除「" + catDisp + "」（涉及 " + n + " 个应用，重复项保留原分类）") : ("Deleted \"" + catDisp + "\" (" + n + " apps updated)"));
                    } else if (pick.equals(optRename)) {
                        EditText et = field(t("新名称（1-12字）", "New name (1-12 chars)"), cat, false);
                        builder().setTitle(t("重命名「" + catDisp + "」", "Rename \"" + catDisp + "\""))
                                .setView(et)
                                .setPositiveButton(t("确定", "OK"), (d2, w2) -> {
                                    String nn = et.getText().toString().trim();
                                    if (!RuleEngine.isValidCategory(nn)) {
                                        toast(t("名称需为 1-12 字，且不能是保留标签", "Name must be 1-12 chars and not reserved"));
                                        return;
                                    }
                                    prefs.renameCategory(cat, nn, host.getRepo().getRuleEngine(), host.getAllApps());
                                    host.getRepo().reResolveAllCategories(host.getAllApps());
                                    host.onDataChanged(true);
                                    toast(t("已重命名为：", "Renamed to: ") + nn);
                                })
                                .setNegativeButton(t(t("取消", "Cancel"), "Cancel"), null)
                                .show();
                    } else if (pick.equals(optMerge)) {
                        List<String> targets = new ArrayList<>(order);
                        targets.remove(cat);
                        if (targets.isEmpty()) targets.add(RuleEngine.CAT_OTHER);
                        builder().setTitle(t("将「" + catDisp + "」内应用移至：", "Move apps from \"" + catDisp + "\" to:"))
                                .setItems(I18n.displayCategories(activity, targets), (d2, w2) -> {
                                    String target = targets.get(w2);
                                    prefs.deleteOrMergeCategory(cat, target, host.getRepo().getRuleEngine(), host.getAllApps());
                                    host.getRepo().reResolveAllCategories(host.getAllApps());
                                    host.onDataChanged(true);
                                    toast(t("已合并至：", "Merged into: ") + I18n.displayCategory(activity, target));
                                })
                                .setNegativeButton(t(t("取消", "Cancel"), "Cancel"), null)
                                .show();
                    } else if (pick.equals(optUp)) {
                        Collections.swap(order, index, index - 1);
                        prefs.saveCategoryOrder(order);
                        host.onDataChanged(false);
                        showCategoryManager();
                    } else if (pick.equals(optDown)) {
                        Collections.swap(order, index, index + 1);
                        prefs.saveCategoryOrder(order);
                        host.onDataChanged(false);
                        showCategoryManager();
                    }
                })
                .setNegativeButton(t("返回", "Back"), (d, w) -> showCategoryManager())
                .show();
    }

    void showCategoryIconPicker(String catName) {
        ThemeUtils th = host.getThemeUtils();
        PrefsStore prefs = host.getPrefs();
        LinearLayout box = dialogContainer();

        String curSpec = prefs.getCategoryIconSpec(catName);
        String activeVec = curSpec.startsWith(CategoryIcons.PREFIX_VEC)
                ? curSpec.substring(CategoryIcons.PREFIX_VEC.length())
                : (curSpec.isEmpty() ? CategoryIcons.defaultVecForCategory(catName) : "");

        // Current preview row
        LinearLayout prevRow = new LinearLayout(activity);
        prevRow.setOrientation(LinearLayout.HORIZONTAL);
        prevRow.setGravity(Gravity.CENTER_VERTICAL);
        prevRow.setPadding(0, 0, 0, th.dp(activity, 10));
        android.widget.ImageView prevIv = new android.widget.ImageView(activity);
        prevIv.setImageDrawable(CategoryIcons.loadDrawable(activity, curSpec, catName, th.colorAccent));
        prevRow.addView(prevIv, new LinearLayout.LayoutParams(th.dp(activity, 36), th.dp(activity, 36)));
        TextView prevTxt = new TextView(activity);
        prevTxt.setText(I18n.isZh(activity) ? ("当前「" + catName + "」图标（轻点下方图标即可更换）") : ("Icon for \"" + I18n.displayCategory(activity, catName) + "\" (tap below to change)"));
        prevTxt.setTextSize(13f);
        prevTxt.setTextColor(th.colorSub);
        prevTxt.setPadding(th.dp(activity, 12), 0, 0, 0);
        prevRow.addView(prevTxt, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(prevRow);

        final AlertDialog[] dlgRef = new AlertDialog[1];

        // 4-column built-in vector icon grid
        int cols = 4;
        int total = CategoryIcons.BUILTIN_NAMES.length;
        for (int r = 0; r < total; r += cols) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = th.dp(activity, 6);

            for (int c = 0; c < cols; c++) {
                int idx = r + c;
                if (idx >= total) {
                    row.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));
                    continue;
                }
                final String vecName = CategoryIcons.BUILTIN_NAMES[idx];
                final String label = I18n.iconLabel(activity, idx);
                boolean isSel = vecName.equals(activeVec);

                LinearLayout tile = new LinearLayout(activity);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(th.dp(activity, 4), th.dp(activity, 8), th.dp(activity, 4), th.dp(activity, 8));
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(th.dp(activity, 12f));
                if (isSel) {
                    bg.setColor(Color.argb(th.night ? 70 : 28, 26, 115, 232));
                    bg.setStroke(Math.max(1, th.dp(activity, 1.5f)), th.colorAccent);
                } else {
                    bg.setColor(th.night ? Color.argb(26, 255, 255, 255) : Color.argb(12, 15, 23, 42));
                }
                tile.setBackground(bg);

                android.widget.ImageView iv = new android.widget.ImageView(activity);
                iv.setImageDrawable(CategoryIcons.loadDrawable(
                        activity, CategoryIcons.PREFIX_VEC + vecName, catName,
                        isSel ? th.colorAccent : th.colorText));
                tile.addView(iv, new LinearLayout.LayoutParams(th.dp(activity, 24), th.dp(activity, 24)));

                TextView tv = new TextView(activity);
                tv.setText(label);
                tv.setTextSize(10.5f);
                tv.setSingleLine(true);
                tv.setGravity(Gravity.CENTER);
                tv.setTextColor(isSel ? th.colorAccent : th.colorSub);
                LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                tvLp.topMargin = th.dp(activity, 4);
                tile.addView(tv, tvLp);

                tile.setOnClickListener(v -> {
                    prefs.setCategoryIconSpec(catName, CategoryIcons.PREFIX_VEC + vecName);
                    if (prefs.getTabDisplayMode() == 0) {
                        prefs.setTabDisplayMode(1);
                    }
                    host.onDataChanged(false);
                    toast(I18n.isZh(activity) ? ("已将「" + catName + "」设为" + label) : ("Set icon for " + I18n.displayCategory(activity, catName) + " to " + label));
                    if (dlgRef[0] != null) dlgRef[0].dismiss();
                });

                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (c < cols - 1) tLp.rightMargin = th.dp(activity, 6);
                row.addView(tile, tLp);
            }
            box.addView(row, rLp);
        }

        ScrollView sv = new ScrollView(activity);
        sv.addView(box);
        dlgRef[0] = builder().setTitle(I18n.isZh(activity) ? ("设置「" + catName + "」图标") : ("Icon: " + I18n.displayCategory(activity, catName)))
                .setView(sv)
                .setPositiveButton(t("从相册选图", "From Gallery"), (d, w) -> {
                    if (prefs.getTabDisplayMode() == 0) {
                        prefs.setTabDisplayMode(1);
                    }
                    host.requestPickCategoryIcon(catName);
                })
                .setNeutralButton(t("恢复默认", "Default"), (d, w) -> {
                    prefs.setCategoryIconSpec(catName, "");
                    host.onDataChanged(false);
                    toast(t("已恢复「" + catName + "」默认图标", "Reset icon for " + I18n.displayCategory(activity, catName)));
                })
                .setNegativeButton(t("关闭", "Close"), null)
                .show();
    }

    interface NameCallback { void onName(String name); }

    private void promptNewCategory(NameCallback cb) {
        EditText et = field(t("分类名称（1-12字）", "Category name (1-12 chars)"), "", false);
        builder().setTitle(t("新建分类", "New Category"))
                .setView(et)
                .setPositiveButton(t("确定", "OK"), (d, w) -> {
                    String name = RuleEngine.normalizeCategory(et.getText().toString().trim());
                    if (!RuleEngine.isValidCategory(name)) {
                        toast(t("名称需为 1-12 字，且不能叫全部/常用/最近/已隐藏", "Name must be 1-12 chars and not reserved"));
                        return;
                    }
                    cb.onName(name);
                })
                .setNegativeButton(t("取消", "Cancel"), null)
                .show();
    }

    // ---- 5. Custom Local Keyword Rules ----
    void showCustomRulesDialog() {
        PrefsStore prefs = host.getPrefs();
        Map<String, String> rules = new LinkedHashMap<>(prefs.getCustomRules());
        List<String> keys = new ArrayList<>(rules.keySet());
        String[] items = new String[keys.size() + 1];
        for (int i = 0; i < keys.size(); i++) {
            String k = keys.get(i);
            items[i] = (I18n.isZh(activity) ? ("「" + k + "」") : ("\"" + k + "\"")) + " → " + I18n.displayCategory(activity, rules.get(k));
        }
        items[keys.size()] = t("＋ 新增关键词规则…", "+ Add keyword rule…");

        builder().setTitle(t("自定义本地规则（高于内置规则）", "Custom Local Rules"))
                .setItems(items, (d, which) -> {
                    if (which == keys.size()) {
                        LinearLayout box = dialogContainer();
                        box.addView(subLabel(t("应用名或包名包含关键词", "App name or package contains keyword")));
                        EditText kwEt = field(t("例如：lab / 实验室 / bank", "e.g. lab / bank / mail"), "", false);
                        box.addView(kwEt);
                        box.addView(subLabel(t("自动归入分类", "Assign to category")));
                        EditText catEt = field(t("例如：科研工具 / 金融银行", "e.g. Research / Finance"), "", false);
                        box.addView(catEt);
                        builder().setTitle(t("新增本地规则", "Add Local Rule"))
                                .setView(box)
                                .setPositiveButton(t("添加", "Add"), (d2, w2) -> {
                                    String kw = kwEt.getText().toString().trim();
                                    String cat = RuleEngine.normalizeCategory(catEt.getText().toString().trim());
                                    if (kw.isEmpty() || !RuleEngine.isValidCategory(cat)) {
                                        toast(t("请输入有效关键词和 1-12 字分类名", "Enter a keyword and 1-12 char category"));
                                        return;
                                    }
                                    rules.put(kw, cat);
                                    prefs.saveCustomRules(rules);
                                    host.getRepo().reResolveAllCategories(host.getAllApps());
                                    host.onDataChanged(true);
                                    toast(t("已添加规则", "Rule added"));
                                })
                                .setNegativeButton(t("取消", "Cancel"), null)
                                .show();
                    } else {
                        String rmKey = keys.get(which);
                        builder().setTitle(t("删除规则", "Delete Rule"))
                                .setMessage(t("确认删除「" + rmKey + " → " + rules.get(rmKey) + "」？", "Delete rule \"" + rmKey + " → " + I18n.displayCategory(activity, rules.get(rmKey)) + "\"?"))
                                .setPositiveButton(t("删除", "Delete"), (d2, w2) -> {
                                    rules.remove(rmKey);
                                    prefs.saveCustomRules(rules);
                                    host.getRepo().reResolveAllCategories(host.getAllApps());
                                    host.onDataChanged(true);
                                    toast(t("已删除", "Deleted"));
                                })
                                .setNegativeButton(t("取消", "Cancel"), null)
                                .show();
                    }
                })
                .setNegativeButton(t("关闭", "Close"), null)
                .show();
    }

    // ---- 6. AI Diff Preview & Selective Multi-Tag Apply ----
    void showAiDiffPreview(Map<String, List<String>> proposed, Map<String, AppItem> appByPkg) {
        if (!host.isAlive()) return;
        PrefsStore prefs = host.getPrefs();
        List<String> existingCats = prefs.getCategoryOrder(host.getRepo().getRuleEngine(), host.getAllApps());

        List<String> pkgs = new ArrayList<>();
        List<String> lines = new ArrayList<>();
        Set<String> newCats = new LinkedHashSet<>();
        int multiCount = 0;

        for (Map.Entry<String, List<String>> e : proposed.entrySet()) {
            AppItem item = appByPkg.get(e.getKey());
            if (item == null || item.manualLocked) continue;
            List<String> nextTags = e.getValue();
            if (nextTags == null || nextTags.isEmpty()) continue;
            Set<String> nextSet = new LinkedHashSet<>(nextTags);
            if (item.tags.equals(nextSet) && item.primaryCategory.equals(nextTags.get(0))) continue;
            pkgs.add(e.getKey());
            if (nextSet.size() > 1) multiCount++;
            boolean hasNew = false;
            for (String t : nextSet) {
                if (!existingCats.contains(t)) {
                    newCats.add(t);
                    hasNew = true;
                }
            }
            lines.add(item.label + (I18n.isZh(activity) ? "：" : ": ")
                    + I18n.formatTags(activity, item) + " → "
                    + String.join(" · ", I18n.displayCategories(activity, new ArrayList<>(nextSet)))
                    + (hasNew ? t(" [新]", " [NEW]") : ""));
        }

        if (pkgs.isEmpty()) {
            builder().setTitle(t("AI 分类完成", "AI Sort Complete"))
                    .setMessage(t("AI 认为当前所有待分类应用均已在合适类别中，无需变更。", "AI found no changes needed for the selected apps."))
                    .setPositiveButton(t("知道了", "OK"), null)
                    .show();
            return;
        }

        ThemeUtils th = host.getThemeUtils();
        boolean[] selected = new boolean[pkgs.size()];
        for (int i = 0; i < selected.length; i++) selected[i] = true;

        LinearLayout container = dialogContainer();
        TextView summary = new TextView(activity);
        StringBuilder sb = new StringBuilder(I18n.isZh(activity) ? ("共 " + pkgs.size() + " 项建议变更") : (pkgs.size() + " suggested change(s)"));
        if (multiCount > 0) sb.append(I18n.isZh(activity) ? ("（含 " + multiCount + " 个跨类重复应用）") : (" (" + multiCount + " multi-tagged)"));
        if (!newCats.isEmpty()) sb.append(I18n.isZh(activity) ? "\n将新建细分分类：" : "\nNew categories: ").append(String.join(I18n.isZh(activity) ? "、" : ", ", newCats));
        summary.setText(sb.toString());
        summary.setTextSize(13);
        summary.setTextColor(th.colorSub);
        summary.setPadding(0, 0, 0, th.dp(activity, 8));
        container.addView(summary);

        CheckBox[] boxes = new CheckBox[pkgs.size()];
        for (int i = 0; i < pkgs.size(); i++) {
            CheckBox cb = new CheckBox(activity);
            cb.setText(lines.get(i));
            cb.setTextColor(th.colorText);
            cb.setTextSize(13);
            cb.setChecked(true);
            final int idx = i;
            cb.setOnCheckedChangeListener((b, c) -> selected[idx] = c);
            boxes[i] = cb;
            container.addView(cb);
        }

        ScrollView sv = new ScrollView(activity);
        sv.addView(container);

        AlertDialog dialog = builder().setTitle(t("预览 AI 精细分类变更", "Preview AI Changes"))
                .setView(sv)
                .setNeutralButton(t("全选/反选", "Toggle All"), null)
                .setPositiveButton(t("应用选中", "Apply Selected"), (d, w) -> {
                    Map<String, List<String>> toApply = new LinkedHashMap<>();
                    for (int i = 0; i < pkgs.size(); i++) {
                        if (selected[i]) {
                            toApply.put(pkgs.get(i), proposed.get(pkgs.get(i)));
                        }
                    }
                    if (toApply.isEmpty()) {
                        toast(t("未选中任何变更", "No changes selected"));
                        return;
                    }
                    prefs.saveAiSnapshot(toApply.keySet());
                    prefs.batchSetAiTags(toApply);
                    host.getRepo().reResolveAllCategories(host.getAllApps());
                    host.onDataChanged(true);
                    toast(I18n.isZh(activity) ? ("已应用 " + toApply.size() + " 项变更（可在「更多」中撤销）") : ("Applied " + toApply.size() + " changes (undo in More Tools)"));
                })
                .setNegativeButton(t("放弃", "Discard"), null)
                .show();
        // Wire toggle-all without dismissing dialog
        Button neutral = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
        if (neutral != null) {
            neutral.setOnClickListener(v -> {
                boolean anyUnchecked = false;
                for (boolean b : selected) if (!b) anyUnchecked = true;
                for (int i = 0; i < boxes.length; i++) {
                    boxes[i].setChecked(anyUnchecked);
                }
            });
        }
    }

    // ---- 7. Backup / Restore ----
    void showBackupDialog() {
        String[] opts = {
                t("导出配置到 JSON 文件（不含 API Key）", "Export backup JSON file (no API key)"),
                t("复制配置 JSON 到剪贴板", "Copy backup JSON to clipboard"),
                t("从 JSON 文件导入恢复", "Import backup JSON file"),
                t("粘贴 JSON 文本恢复", "Paste JSON to restore")
        };
        builder().setTitle(t("备份与恢复", "Backup & Restore"))
                .setItems(opts, (d, which) -> {
                    if (which == 0) {
                        host.requestExportDocument();
                    } else if (which == 1) {
                        String json = host.getPrefs().exportBackupJson();
                        ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("appdrawer_backup", json));
                            toast(t("配置 JSON 已复制到剪贴板（不含 API Key）", "Backup JSON copied (API key excluded)"));
                        }
                    } else if (which == 2) {
                        host.requestImportDocument();
                    } else {
                        EditText et = field(t("在此粘贴导出的 JSON", "Paste exported JSON here"), "", false);
                        et.setSingleLine(false);
                        et.setMinLines(4);
                        builder().setTitle(t("粘贴 JSON 恢复", "Paste JSON to Restore"))
                                .setView(et)
                                .setPositiveButton(t("恢复", "Restore"), (d2, w2) -> {
                                    if (host.getPrefs().importBackupJson(et.getText().toString())) {
                                        host.getRepo().reResolveAllCategories(host.getAllApps());
                                        host.onAppearanceChanged();
                                        toast(t("已恢复配置", "Backup restored"));
                                    } else {
                                        toast(t("JSON 格式无效", "Invalid JSON format"));
                                    }
                                })
                                .setNegativeButton(t("取消", "Cancel"), null)
                                .show();
                    }
                })
                .setNegativeButton(t("关闭", "Close"), null)
                .show();
    }

    boolean isVpnActive() {
        try {
            android.net.ConnectivityManager cm =
                    (android.net.ConnectivityManager) activity.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            android.net.Network net = cm.getActiveNetwork();
            if (net == null) return false;
            android.net.NetworkCapabilities caps = cm.getNetworkCapabilities(net);
            return caps != null && caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private String t(String zh, String en) { return I18n.t(activity, zh, en); }

    private void toast(String msg) {
        Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show();
    }
}
