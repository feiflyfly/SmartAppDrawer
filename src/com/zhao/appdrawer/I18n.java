package com.zhao.appdrawer;

import android.content.Context;
import android.content.res.Configuration;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Lightweight zero-dependency localization helper (Simplified Chinese + English).
 * Follows the active system / per-app locale automatically while keeping all stored
 * category IDs, custom rules, and JSON backup keys canonically unchanged.
 */
public final class I18n {
    private static final Map<String, String> CAT_EN = new HashMap<>();

    static {
        // Virtual tabs
        CAT_EN.put(RuleEngine.TAB_ALL, "All");
        CAT_EN.put(RuleEngine.TAB_COMMON, "Frequent");
        CAT_EN.put(RuleEngine.TAB_RECENT, "Recent");
        CAT_EN.put(RuleEngine.TAB_HIDDEN, "Hidden");

        // 28 built-in offline categories
        CAT_EN.put("社交聊天", "Social");
        CAT_EN.put("外卖", "Delivery");
        CAT_EN.put("餐饮美食", "Dining");
        CAT_EN.put("买菜生鲜", "Groceries");
        CAT_EN.put("购物支付", "Shopping");
        CAT_EN.put("金融银行", "Finance");
        CAT_EN.put("出行地图", "Transit");
        CAT_EN.put("快递物流", "Shipping");
        CAT_EN.put("政务社保", "Gov & ID");
        CAT_EN.put("缴费通信", "Bills");
        CAT_EN.put("运动健康", "Health");
        CAT_EN.put("求职招聘", "Jobs");
        CAT_EN.put("房产租房", "Housing");
        CAT_EN.put("数码社区", "Tech");
        CAT_EN.put("视频音乐", "Media");
        CAT_EN.put("浏览器", "Browser");
        CAT_EN.put("网络代理", "Proxy");
        CAT_EN.put("密码安全", "Security");
        CAT_EN.put("网盘存储", "Cloud");
        CAT_EN.put("摄影修图", "Photo");
        CAT_EN.put("办公学习", "Work & Study");
        CAT_EN.put("AI助手", "AI");
        CAT_EN.put("游戏", "Games");
        CAT_EN.put("生活服务", "Lifestyle");
        CAT_EN.put("工具", "Tools");
        CAT_EN.put("系统", "System");
        CAT_EN.put("Google系列", "Google");
        CAT_EN.put(RuleEngine.CAT_OTHER, "Other");
    }

    private static final String[] PROVIDER_NAMES_EN = {
            "Gemini",
            "DeepSeek",
            "Qwen (DashScope)",
            "SiliconFlow",
            "ModelScope",
            "Local Ollama (No Key)",
            "xAI Grok",
            "Custom OpenAI-compatible"
    };

    private static final String[] EDGE_COLOR_LABELS_EN = {
            "Google Blue (Default)", "Soft Gray", "Teal", "Coral Red", "Obsidian"
    };

    private static final String[] ICON_LABELS_EN = {
            "Social", "Dining", "Groceries", "Shopping",
            "Finance", "Maps", "Delivery", "Gov",
            "Bills", "Health", "Jobs", "Housing",
            "Browser", "AI Spark", "Media", "Games",
            "Reading", "Camera", "Cloud", "Tools",
            "Frequent", "Recent", "All Grid", "Hidden"
    };

    private I18n() {}

    public static Locale currentLocale(Context ctx) {
        if (ctx != null) {
            try {
                Configuration cfg = ctx.getResources().getConfiguration();
                if (!cfg.getLocales().isEmpty()) {
                    Locale loc = cfg.getLocales().get(0);
                    if (loc != null) return loc;
                }
            } catch (Throwable ignored) {}
        }
        return Locale.getDefault();
    }

    public static boolean isZh(Context ctx) {
        Locale loc = currentLocale(ctx);
        String lang = loc == null ? "" : loc.getLanguage();
        return "zh".equalsIgnoreCase(lang);
    }

    public static String t(Context ctx, String zh, String en) {
        return isZh(ctx) ? zh : en;
    }

    public static String displayCategory(Context ctx, String canonical) {
        if (canonical == null) return "";
        if (isZh(ctx)) return canonical;
        String mapped = CAT_EN.get(canonical);
        return mapped != null ? mapped : canonical;
    }

    public static String[] displayCategories(Context ctx, java.util.List<String> canonicals) {
        String[] out = new String[canonicals.size()];
        for (int i = 0; i < canonicals.size(); i++) {
            out[i] = displayCategory(ctx, canonicals.get(i));
        }
        return out;
    }

    public static String formatTags(Context ctx, AppItem app) {
        if (app == null || app.tags == null || app.tags.isEmpty()) {
            return displayCategory(ctx, RuleEngine.CAT_OTHER);
        }
        if (isZh(ctx)) return app.formattedTags();
        StringBuilder sb = new StringBuilder();
        for (String tag : app.tags) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(displayCategory(ctx, tag));
        }
        return sb.toString();
    }

    public static String[] providerNames(Context ctx) {
        return isZh(ctx) ? AiClient.PROVIDER_NAMES : PROVIDER_NAMES_EN;
    }

    public static String providerName(Context ctx, int idx) {
        String[] names = providerNames(ctx);
        int safe = Math.max(0, Math.min(names.length - 1, idx));
        return names[safe];
    }

    public static String[] edgeColorLabels(Context ctx) {
        return isZh(ctx) ? EdgeSidebarService.COLOR_LABELS : EDGE_COLOR_LABELS_EN;
    }

    public static String iconLabel(Context ctx, int idx) {
        String[] arr = isZh(ctx) ? CategoryIcons.BUILTIN_LABELS : ICON_LABELS_EN;
        if (idx < 0 || idx >= arr.length) return "";
        return arr[idx];
    }

    /**
     * Pure-string helper for resolving canonical category names back in JVM unit tests or code.
     */
    public static String englishCategoryOrSelf(String canonical) {
        if (canonical == null) return "";
        String mapped = CAT_EN.get(canonical);
        return mapped != null ? mapped : canonical;
    }
}
