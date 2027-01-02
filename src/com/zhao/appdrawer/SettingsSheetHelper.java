package com.zhao.appdrawer;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Modern grouped card-based bottom sheet for Settings (4 tabs: 外观 / 规则 / 把手 / AI)
 * and overflow More Tools menu. Zero third-party dependencies (pure Android SDK).
 */
final class SettingsSheetHelper {

    private SettingsSheetHelper() {}

    static void showSettingsSheet(Activity activity, DialogsController.Host host, DialogsController dialogs) {
        final ThemeUtils th = host.getThemeUtils();
        final PrefsStore prefs = host.getPrefs();
        final AppRepository repo = host.getRepo();
        final boolean zh = I18n.isZh(activity);
        final String ver = getVersionName(activity);

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        // Outer sheet container (top-rounded surface matching system light/dark mode)
        final LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable sheetBg = new GradientDrawable();
        int sheetColor = th.night ? Color.parseColor("#111827") : Color.parseColor("#F4F6FA");
        sheetBg.setColor(sheetColor);
        float topR = th.dp(activity, 22f);
        sheetBg.setCornerRadii(new float[]{topR, topR, topR, topR, 0, 0, 0, 0});
        sheetBg.setStroke(Math.max(1, th.dp(activity, 0.7f)),
                th.night ? Color.argb(46, 255, 255, 255) : Color.argb(18, 15, 23, 42));
        sheet.setBackground(sheetBg);

        // Grab handle
        View grab = new View(activity);
        GradientDrawable grabBg = new GradientDrawable();
        grabBg.setColor(th.night ? 0x44FFFFFF : 0x260F172A);
        grabBg.setCornerRadius(th.dp(activity, 99f));
        grab.setBackground(grabBg);
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(th.dp(activity, 36), th.dp(activity, 4));
        gLp.gravity = Gravity.CENTER_HORIZONTAL;
        gLp.topMargin = th.dp(activity, 10);
        gLp.bottomMargin = th.dp(activity, 6);
        sheet.addView(grab, gLp);

        // Header row: title + version badge + close button
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(th.dp(activity, 18), th.dp(activity, 4), th.dp(activity, 14), th.dp(activity, 10));

        TextView title = new TextView(activity);
        title.setText(zh ? "设置" : "Settings");
        title.setTextSize(20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(th.colorText);
        header.addView(title);

        TextView verPill = new TextView(activity);
        verPill.setText("v" + ver);
        verPill.setTextSize(11);
        verPill.setTextColor(th.colorAccent);
        verPill.setPadding(th.dp(activity, 8), th.dp(activity, 2), th.dp(activity, 8), th.dp(activity, 2));
        GradientDrawable vpBg = new GradientDrawable();
        vpBg.setColor(Color.argb(th.night ? 46 : 26,
                Color.red(th.colorAccent), Color.green(th.colorAccent), Color.blue(th.colorAccent)));
        vpBg.setCornerRadius(th.dp(activity, 99f));
        verPill.setBackground(vpBg);
        LinearLayout.LayoutParams vpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vpLp.leftMargin = th.dp(activity, 8);
        header.addView(verPill, vpLp);

        View headerSpacer = new View(activity);
        header.addView(headerSpacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView closeBtn = new TextView(activity);
        closeBtn.setText("✕");
        closeBtn.setTextSize(15);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setTextColor(th.colorSub);
        closeBtn.setBackground(th.borderlessRipple(99f, activity));
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        header.addView(closeBtn, new LinearLayout.LayoutParams(th.dp(activity, 34), th.dp(activity, 34)));
        sheet.addView(header);

        // 4-tab segmented pill bar
        LinearLayout segWrap = new LinearLayout(activity);
        segWrap.setOrientation(LinearLayout.HORIZONTAL);
        segWrap.setPadding(th.dp(activity, 4), th.dp(activity, 4), th.dp(activity, 4), th.dp(activity, 4));
        GradientDrawable segBg = new GradientDrawable();
        segBg.setColor(th.night ? Color.parseColor("#1D2636") : Color.parseColor("#E6ECF5"));
        segBg.setCornerRadius(th.dp(activity, 13f));
        segWrap.setBackground(segBg);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.leftMargin = th.dp(activity, 16);
        swLp.rightMargin = th.dp(activity, 16);
        swLp.bottomMargin = th.dp(activity, 10);
        sheet.addView(segWrap, swLp);

        String[] tabNames = zh ? new String[]{"外观", "规则", "把手", "AI"} : new String[]{"Look", "Rules", "Handle", "AI"};
        TextView[] tabBtns = new TextView[tabNames.length];
        LinearLayout[] tabPages = new LinearLayout[tabNames.length];

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        FrameLayout pageHolder = new FrameLayout(activity);
        pageHolder.setPadding(th.dp(activity, 14), th.dp(activity, 2), th.dp(activity, 14), th.dp(activity, 16));
        scroll.addView(pageHolder);
        sheet.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        for (int i = 0; i < tabNames.length; i++) {
            final int idx = i;
            TextView tb = new TextView(activity);
            tb.setText(tabNames[i]);
            tb.setTextSize(13.5f);
            tb.setGravity(Gravity.CENTER);
            tb.setPadding(0, th.dp(activity, 8), 0, th.dp(activity, 8));
            tabBtns[i] = tb;
            segWrap.addView(tb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            LinearLayout page = new LinearLayout(activity);
            page.setOrientation(LinearLayout.VERTICAL);
            page.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
            tabPages[i] = page;
            pageHolder.addView(page, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            tb.setOnClickListener(v -> {
                switchTab(activity, th, tabBtns, tabPages, idx);
                scroll.scrollTo(0, 0);
            });
        }
        switchTab(activity, th, tabBtns, tabPages, 0);

        // ============================================================
        // TAB 0: 外观 (Appearance & Smartisan Grid)
        // ============================================================
        LinearLayout pLook = tabPages[0];

        // Card 1: Presets & Theme
        LinearLayout presetCard = cardGroup(activity, th, zh ? "快捷挡位与主题" : "Presets & Theme");
        TextView presetStatus = subText(activity, th, zh ? "当前挡位：锤子宫格 · 默认推荐" : "Preset: Smartisan Grid (Default)");
        presetCard.addView(presetStatus);

        LinearLayout presetRow = new LinearLayout(activity);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        prLp.topMargin = th.dp(activity, 8);
        prLp.bottomMargin = th.dp(activity, 10);
        presetCard.addView(presetRow, prLp);

        TextView pBest = presetChip(activity, th, zh ? "锤子宫格" : "Grid");
        TextView pWall = presetChip(activity, th, zh ? "壁纸透视" : "Frosted");
        TextView pPure = presetChip(activity, th, zh ? "纯透壁纸" : "Clear");
        TextView pFlat = presetChip(activity, th, zh ? "极简纯净" : "Minimal");
        presetRow.addView(pBest, chipLp(activity, th, true));
        presetRow.addView(pWall, chipLp(activity, th, true));
        presetRow.addView(pPure, chipLp(activity, th, true));
        presetRow.addView(pFlat, chipLp(activity, th, false));

        presetCard.addView(fieldLabel(activity, th, zh ? "浅色 / 深色模式" : "Appearance Mode"));
        Spinner themeSpinner = styledSpinner(activity, th, new String[]{
                zh ? "跟随系统（自动切换）" : "Follow system", zh ? "始终浅色模式" : "Always light", zh ? "始终深色模式" : "Always dark"});
        themeSpinner.setSelection(prefs.getThemeMode());
        presetCard.addView(themeSpinner);
        pLook.addView(presetCard);

        // Card 2: Grid & Smartisan tiles
        LinearLayout gridCard = cardGroup(activity, th, zh ? "宫格卡片与图标" : "Grid & Icons");
        gridCard.addView(fieldLabel(activity, th, zh ? "应用网格样式" : "Card Style"));
        Spinner appCardStyleSpinner = styledSpinner(activity, th, new String[]{
                zh ? "锤子宫格（默认，无缝细线透视）" : "Smartisan Grid (default, hairline)", zh ? "圆角微卡（10dp 独立小卡片）" : "Rounded micro-cards (10dp)"});
        appCardStyleSpinner.setSelection(prefs.getAppCardStyle());
        gridCard.addView(appCardStyleSpinner);

        TextView appCardAlphaVal = valueBadge(activity, th, prefs.getAppCardAlpha() + "%");
        SeekBar appCardAlphaBar = new SeekBar(activity);
        appCardAlphaBar.setMax(100);
        appCardAlphaBar.setProgress(prefs.getAppCardAlpha());
        gridCard.addView(sliderHeader(activity, th, zh ? "格子不透明度（纯透 ↔ 磨砂 ↔ 实心）" : "Tile opacity (clear ↔ glass ↔ solid)", appCardAlphaVal));
        gridCard.addView(appCardAlphaBar);

        gridCard.addView(fieldLabel(activity, th, zh ? "网格列数" : "Grid Columns"));
        Spinner colsSpinner = styledSpinner(activity, th, new String[]{
                zh ? "自动适配（手机 / 折叠屏 / 平板）" : "Auto (phone / fold / tablet)", zh ? "3 列" : "3 cols", zh ? "4 列" : "4 cols", zh ? "5 列" : "5 cols", zh ? "6 列" : "6 cols"});
        int savedCols = prefs.getGridCols();
        colsSpinner.setSelection(savedCols >= 3 && savedCols <= 6 ? savedCols - 2 : 0);
        gridCard.addView(colsSpinner);

        final List<IconPackHelper.IconPackInfo> installedPacks = IconPackHelper.scanInstalledIconPacks(activity);
        final List<String> packPkgs = new ArrayList<>();
        final List<String> packLabels = new ArrayList<>();
        packPkgs.add("");
        packLabels.add(zh ? "系统默认（优先读取桌面图标）" : "System default (prefer launcher icons)");
        String curPack = prefs.getAppIconPack();
        int curPackIdx = 0;
        for (IconPackHelper.IconPackInfo info : installedPacks) {
            packPkgs.add(info.packageName);
            packLabels.add(info.label);
            if (info.packageName.equals(curPack)) curPackIdx = packPkgs.size() - 1;
        }
        gridCard.addView(fieldLabel(activity, th, zh ? ("第三方图标包（" + (installedPacks.isEmpty() ? "未检测到已安装包" : "已检测到 " + installedPacks.size() + " 个") + "）") : ("Icon Packs (" + (installedPacks.isEmpty() ? "none found" : installedPacks.size() + " found") + ")")));
        Spinner iconPackSpinner = styledSpinner(activity, th, packLabels.toArray(new String[0]));
        iconPackSpinner.setSelection(curPackIdx);
        gridCard.addView(iconPackSpinner);
        TextView packTip = subText(activity, th, zh ? "支持 ADW / Nova / Lawnchair / SmartLauncher / OnePlus 等标准 .apk 图标包。" : "Supports standard ADW / Nova / Lawnchair / SmartLauncher / OnePlus icon packs.");
        packTip.setPadding(0, th.dp(activity, 5), 0, 0);
        gridCard.addView(packTip);
        pLook.addView(gridCard);

        // Card 3: Background & Blur
        LinearLayout glassCard = cardGroup(activity, th, zh ? "液态玻璃与壁纸模糊" : "Glass & Wallpaper Blur");
        Switch glassSw = styledSwitch(activity, th, zh ? "液态玻璃高光效果" : "Frosted glass highlights", prefs.isGlassOn());
        glassCard.addView(glassSw);

        TextView frostVal = valueBadge(activity, th, prefs.getFrost() + "%");
        SeekBar frostBar = new SeekBar(activity);
        frostBar.setMax(100);
        frostBar.setProgress(prefs.getFrost());
        frostBar.setEnabled(prefs.isGlassOn());
        glassCard.addView(sliderHeader(activity, th, zh ? "卡片 / 顶栏磨砂强度" : "Frost intensity", frostVal));
        glassCard.addView(frostBar);

        TextView bgAlphaVal = valueBadge(activity, th, prefs.getBgAlpha() + "%");
        SeekBar bgAlphaBar = new SeekBar(activity);
        bgAlphaBar.setMax(100);
        bgAlphaBar.setProgress(prefs.getBgAlpha());
        glassCard.addView(sliderHeader(activity, th, zh ? "背景不透明度（<100% 透出壁纸）" : "Backdrop opacity (<100% shows wallpaper)", bgAlphaVal));
        glassCard.addView(bgAlphaBar);

        // Local offline StackBlur wallpaper (shared across 壁纸透视 & 纯透壁纸; 100% opaque, zero glitches)
        final boolean hasCustomWall = WallpaperBlurHelper.exists(activity);
        final boolean[] customWallDraft = { prefs.isCustomWallpaperEnabled() && hasCustomWall };

        TextView customWallStatus = subText(activity, th, customWallDraft[0]
                ? (zh ? "本地壁纸：已启用（壁纸透视 / 纯透通用，零残影 / 零黑底）" : "Local wallpaper: active (shared across Frosted & Clear)")
                : (hasCustomWall
                    ? (zh ? "本地壁纸：已缓存（切到壁纸透视 / 纯透自动复用，无需重选）" : "Local wallpaper: cached (reused automatically)")
                    : (zh ? "本地壁纸：未选择（选一次图全预设通用，彻底去桌面残影与黑底）" : "Local wallpaper: not set (pick once for ghost-free blur & clear)")));
        customWallStatus.setPadding(0, th.dp(activity, 8), 0, th.dp(activity, 6));
        glassCard.addView(customWallStatus);

        LinearLayout wallBtnRow = new LinearLayout(activity);
        wallBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView pickWallBtn = ghostButton(activity, th,
                hasCustomWall ? (zh ? "更换本地壁纸" : "Change wallpaper") : (zh ? "选择本地壁纸（推荐）" : "Pick local wallpaper"), th.colorAccent);
        pickWallBtn.setOnClickListener(v -> {
            dialog.dismiss();
            host.requestPickCustomWallpaper();
        });
        LinearLayout.LayoutParams pwLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f);
        if (hasCustomWall) pwLp.rightMargin = th.dp(activity, 8);
        wallBtnRow.addView(pickWallBtn, pwLp);

        if (hasCustomWall) {
            TextView clearWallBtn = ghostButton(activity, th, zh ? "清除壁纸" : "Clear", th.colorDanger);
            clearWallBtn.setOnClickListener(v -> {
                dialog.dismiss();
                host.clearCustomWallpaper();
            });
            wallBtnRow.addView(clearWallBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.9f));
        }
        glassCard.addView(wallBtnRow);

        Switch wallpaperSw = styledSwitch(activity, th, zh ? "系统实时壁纸透明（部分 ROM 不保留模糊）" : "Live system wallpaper (ROM-dependent blur)", prefs.isWallpaperBg());
        glassCard.addView(wallpaperSw);

        TextView blurVal = valueBadge(activity, th, prefs.getBlurRadius() + "px");
        SeekBar blurBar = new SeekBar(activity);
        blurBar.setMax(120);
        blurBar.setProgress(prefs.getBlurRadius());
        blurBar.setEnabled(customWallDraft[0] || (prefs.isWallpaperBg() && Build.VERSION.SDK_INT >= 31));
        glassCard.addView(sliderHeader(activity, th,
                customWallDraft[0]
                        ? (zh ? "壁纸模糊半径（本地离线高斯模糊）" : "Blur radius (offline StackBlur)")
                        : (Build.VERSION.SDK_INT >= 31 ? (zh ? "壁纸模糊半径（系统实时 · 视 ROM 支持）" : "Blur radius (live system blur)") : (zh ? "壁纸模糊半径（选本地壁纸后可用）" : "Blur radius (pick local wallpaper)")),
                blurVal));
        glassCard.addView(blurBar);
        pLook.addView(glassCard);

        // Card 4: Display & Side Rail
        LinearLayout railCard = cardGroup(activity, th, zh ? "显示与右侧分类栏" : "Display & Category Rail");
        railCard.addView(fieldLabel(activity, th, zh ? "分类栏显示样式" : "Rail Style"));
        Spinner tabDisplaySpinner = styledSpinner(activity, th, new String[]{
                zh ? "仅文字（默认）" : "Text only (default)", zh ? "图标 + 文字" : "Icon + text", zh ? "纯图标极简模式" : "Icon only"});
        tabDisplaySpinner.setSelection(prefs.getTabDisplayMode());
        railCard.addView(tabDisplaySpinner);

        Switch hideNamesSw = styledSwitch(activity, th, zh ? "隐藏应用名称（仅显示图标）" : "Hide app labels (icons only)", prefs.isHideNames());
        Switch hideTabCountsSw = styledSwitch(activity, th, zh ? "隐藏分类栏应用数量" : "Hide category counts", prefs.isHideTabCounts());
        Switch hideEmptySw = styledSwitch(activity, th, zh ? "隐藏空分类（搭配细分分类更清爽）" : "Hide empty categories", prefs.isHideEmptyCats());
        railCard.addView(hideNamesSw);
        railCard.addView(hideTabCountsSw);
        railCard.addView(hideEmptySw);

        TextView resetVisualBtn = ghostButton(activity, th, zh ? "恢复默认外观（锤子宫格）" : "Reset appearance to default", th.colorAccent);
        LinearLayout.LayoutParams rvbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rvbLp.topMargin = th.dp(activity, 8);
        railCard.addView(resetVisualBtn, rvbLp);
        pLook.addView(railCard);

        // Wire Appearance Presets
        Runnable refreshPresetState = () -> {
            boolean g = glassSw.isChecked();
            int f = frostBar.getProgress();
            int ba = bgAlphaBar.getProgress();
            boolean w = wallpaperSw.isChecked();
            int b = blurBar.getProgress();
            boolean hn = hideNamesSw.isChecked();
            boolean htc = hideTabCountsSw.isChecked();
            int tdm = tabDisplaySpinner.getSelectedItemPosition();
            int acs = appCardStyleSpinner.getSelectedItemPosition();
            int aca = appCardAlphaBar.getProgress();
            boolean he = hideEmptySw.isChecked();
            int colPos = colsSpinner.getSelectedItemPosition();

            boolean isBest = !customWallDraft[0]
                    && g == PrefsStore.DEFAULT_GLASS_ON
                    && f == PrefsStore.DEFAULT_GLASS_FROST
                    && ba == PrefsStore.DEFAULT_BG_ALPHA
                    && w == PrefsStore.DEFAULT_WALLPAPER_BG
                    && b == PrefsStore.DEFAULT_BLUR_RADIUS
                    && hn == PrefsStore.DEFAULT_HIDE_NAMES
                    && htc == PrefsStore.DEFAULT_HIDE_TAB_COUNTS
                    && tdm == PrefsStore.DEFAULT_TAB_DISPLAY_MODE
                    && acs == PrefsStore.DEFAULT_APP_CARD_STYLE
                    && aca == PrefsStore.DEFAULT_APP_CARD_ALPHA
                    && he == PrefsStore.DEFAULT_HIDE_EMPTY_CATS
                    && colPos == 0;
            boolean isWall = g && f == 54 && ba == 58 && (customWallDraft[0] || w) && b == 48 && acs == 0 && aca == 28 && !hn && !htc && he && colPos == 0;
            boolean isPure = !g && ba == 0 && (customWallDraft[0] || w) && b == 0 && acs == 0 && aca == 0 && !hn && !htc && he && colPos == 0;
            boolean isFlat = !customWallDraft[0] && !g && ba == 100 && !w && acs == 0 && aca == 100 && !hn && !htc && he && colPos == 0;

            stylePresetChip(activity, th, pBest, isBest);
            stylePresetChip(activity, th, pWall, isWall);
            stylePresetChip(activity, th, pPure, isPure);
            stylePresetChip(activity, th, pFlat, isFlat);
            if (isBest) {
                presetStatus.setText(zh ? "当前挡位：锤子宫格 · 默认推荐" : "Preset: Smartisan Grid (Default)");
            } else if (isWall) {
                presetStatus.setText(customWallDraft[0]
                        ? (zh ? "当前挡位：壁纸透视（本地离线模糊 · 零残影 / 零黑底）" : "Preset: Frosted (local offline blur)")
                        : (zh ? "当前挡位：壁纸透视（系统壁纸 · 选本地壁纸更稳）" : "Preset: Frosted (system wallpaper)"));
            } else if (isPure) {
                presetStatus.setText(customWallDraft[0]
                        ? (zh ? "当前挡位：纯透壁纸（本地原图 · 零残影 / 零蒙版）" : "Preset: Pure Transparent (local image)")
                        : (zh ? "当前挡位：纯透壁纸（系统壁纸 · 选本地壁纸彻底去残影）" : "Preset: Pure Transparent (system wallpaper)"));
            } else if (isFlat) {
                presetStatus.setText(zh ? "当前挡位：极简纯净（实心瓷砖）" : "Preset: Minimal (solid tiles)");
            } else if (customWallDraft[0]) {
                presetStatus.setText(zh ? "当前挡位：自定义（本地共享壁纸）" : "Preset: Custom (shared local wallpaper)");
            } else {
                presetStatus.setText(zh ? "当前挡位：自定义" : "Preset: Custom");
            }
            customWallStatus.setText(customWallDraft[0]
                    ? (zh ? "本地壁纸：已启用（壁纸透视 / 纯透通用，零残影 / 零黑底）" : "Local wallpaper: active (shared across Frosted & Clear)")
                    : (hasCustomWall
                        ? (zh ? "本地壁纸：已缓存（切到壁纸透视 / 纯透自动复用，无需重选）" : "Local wallpaper: cached (reused automatically)")
                        : (zh ? "本地壁纸：未选择（选一次图全预设通用，彻底去桌面残影与黑底）" : "Local wallpaper: not set (pick once for ghost-free blur & clear)")));
        };

        Runnable applyBestPreset = () -> {
            customWallDraft[0] = false;
            themeSpinner.setSelection(PrefsStore.DEFAULT_THEME_MODE);
            glassSw.setChecked(PrefsStore.DEFAULT_GLASS_ON);
            frostBar.setProgress(PrefsStore.DEFAULT_GLASS_FROST);
            appCardStyleSpinner.setSelection(PrefsStore.DEFAULT_APP_CARD_STYLE);
            appCardAlphaBar.setProgress(PrefsStore.DEFAULT_APP_CARD_ALPHA);
            bgAlphaBar.setProgress(PrefsStore.DEFAULT_BG_ALPHA);
            wallpaperSw.setChecked(PrefsStore.DEFAULT_WALLPAPER_BG);
            blurBar.setProgress(PrefsStore.DEFAULT_BLUR_RADIUS);
            hideNamesSw.setChecked(PrefsStore.DEFAULT_HIDE_NAMES);
            hideTabCountsSw.setChecked(PrefsStore.DEFAULT_HIDE_TAB_COUNTS);
            tabDisplaySpinner.setSelection(PrefsStore.DEFAULT_TAB_DISPLAY_MODE);
            hideEmptySw.setChecked(PrefsStore.DEFAULT_HIDE_EMPTY_CATS);
            colsSpinner.setSelection(0);
            blurBar.setEnabled(wallpaperSw.isChecked() && Build.VERSION.SDK_INT >= 31);
            refreshPresetState.run();
        };
        pBest.setOnClickListener(v -> applyBestPreset.run());
        pWall.setOnClickListener(v -> {
            customWallDraft[0] = hasCustomWall;
            glassSw.setChecked(true);
            frostBar.setProgress(54);
            appCardStyleSpinner.setSelection(0);
            appCardAlphaBar.setProgress(28);
            bgAlphaBar.setProgress(58);
            wallpaperSw.setChecked(true);
            blurBar.setProgress(48);
            hideNamesSw.setChecked(false);
            hideTabCountsSw.setChecked(false);
            hideEmptySw.setChecked(true);
            colsSpinner.setSelection(0);
            blurBar.setEnabled(hasCustomWall || Build.VERSION.SDK_INT >= 31);
            refreshPresetState.run();
        });
        pPure.setOnClickListener(v -> {
            customWallDraft[0] = hasCustomWall;
            glassSw.setChecked(false);
            frostBar.setProgress(PrefsStore.DEFAULT_GLASS_FROST);
            appCardStyleSpinner.setSelection(0);
            appCardAlphaBar.setProgress(0);
            bgAlphaBar.setProgress(0);
            wallpaperSw.setChecked(true);
            blurBar.setProgress(0);
            hideNamesSw.setChecked(false);
            hideTabCountsSw.setChecked(false);
            hideEmptySw.setChecked(true);
            colsSpinner.setSelection(0);
            blurBar.setEnabled(hasCustomWall || Build.VERSION.SDK_INT >= 31);
            refreshPresetState.run();
        });
        pFlat.setOnClickListener(v -> {
            customWallDraft[0] = false;
            glassSw.setChecked(false);
            frostBar.setProgress(PrefsStore.DEFAULT_GLASS_FROST);
            appCardStyleSpinner.setSelection(0);
            appCardAlphaBar.setProgress(100);
            bgAlphaBar.setProgress(100);
            wallpaperSw.setChecked(false);
            blurBar.setProgress(0);
            hideNamesSw.setChecked(false);
            hideTabCountsSw.setChecked(false);
            hideEmptySw.setChecked(true);
            colsSpinner.setSelection(0);
            blurBar.setEnabled(false);
            refreshPresetState.run();
        });
        resetVisualBtn.setOnClickListener(v -> {
            applyBestPreset.run();
            toast(activity, zh ? "已恢复「锤子宫格」默认外观，点击保存生效" : "Default look restored. Tap Save to apply.");
        });

        glassSw.setOnCheckedChangeListener((b, c) -> { frostBar.setEnabled(c); refreshPresetState.run(); });
        wallpaperSw.setOnCheckedChangeListener((b, c) -> {
            blurBar.setEnabled(customWallDraft[0] || (c && Build.VERSION.SDK_INT >= 31));
            refreshPresetState.run();
        });
        hideNamesSw.setOnCheckedChangeListener((b, c) -> refreshPresetState.run());
        hideTabCountsSw.setOnCheckedChangeListener((b, c) -> refreshPresetState.run());
        hideEmptySw.setOnCheckedChangeListener((b, c) -> refreshPresetState.run());
        bindSimpleSeek(frostBar, frostVal, "%", refreshPresetState);
        bindSimpleSeek(appCardAlphaBar, appCardAlphaVal, "%", refreshPresetState);
        bindSimpleSeek(bgAlphaBar, bgAlphaVal, "%", refreshPresetState);
        bindSimpleSeek(blurBar, blurVal, "px", refreshPresetState);
        AdapterView.OnItemSelectedListener spinRefresh = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { refreshPresetState.run(); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        };
        colsSpinner.setOnItemSelectedListener(spinRefresh);
        tabDisplaySpinner.setOnItemSelectedListener(spinRefresh);
        appCardStyleSpinner.setOnItemSelectedListener(spinRefresh);
        refreshPresetState.run();

        // ============================================================
        // TAB 1: 规则 (Offline Rule Ecosystem & Management)
        // ============================================================
        LinearLayout pRules = tabPages[1];
        RuleEngine eng = repo.getRuleEngine();
        boolean usingRemote = repo.isUsingRemoteRules();
        String ruleStatus = zh ? (eng.getCategoryCount() + " 类 · " + eng.getExceptionCount() + " 条特例 · " + eng.getTokenCount() + " 条关键词") : (eng.getCategoryCount() + " categories · " + eng.getExceptionCount() + " exceptions · " + eng.getTokenCount() + " tokens");
        if (usingRemote) {
            long ts = prefs.getRemoteRulesSyncMs();
            String dateStr = ts > 0 ? new SimpleDateFormat("MM-dd HH:mm", Locale.ROOT).format(new Date(ts)) : (zh ? "已同步" : "Synced");
            ruleStatus += zh ? ("\n来源：云端词典（" + dateStr + "）") : ("\nSource: Cloud dictionary (" + dateStr + ")");
        } else {
            ruleStatus += zh ? "\n来源：安装包内置词典（免 Key 断网秒分类）" : "\nSource: Built-in dictionary (offline, no key)";
        }

        LinearLayout ecoCard = cardGroup(activity, th, zh ? "离线规则引擎（双引擎核心）" : "Offline Rule Engine");
        TextView ruleStatsTxt = subText(activity, th, ruleStatus);
        ruleStatsTxt.setPadding(0, 0, 0, th.dp(activity, 8));
        ecoCard.addView(ruleStatsTxt);
        addActionRow(activity, th, ecoCard, zh ? "同步在线规则词典" : "Sync online rules", zh ? "手动拉取最新规则 · 零后台流量" : "Manual HTTPS fetch · zero background traffic", () -> {
            dialog.dismiss();
            RuleEcoHelper.showRuleSyncDialog(activity, host);
        }, true);
        addActionRow(activity, th, ecoCard, zh ? "贡献我的分类规则" : "Contribute my rules", zh ? "勾选手动修改的应用一键投稿社区" : "Submit selected manual tags to GitHub", () -> {
            dialog.dismiss();
            RuleEcoHelper.showContributeRulesDialog(activity, host);
        }, false);
        pRules.addView(ecoCard);

        LinearLayout manageCard = cardGroup(activity, th, zh ? "本地管理与数据" : "Management & Data");
        addActionRow(activity, th, manageCard, zh ? "分类管理" : "Manage categories", zh ? "新增 / 重命名 / 合并 / 排序分类与换图标" : "Add, rename, merge, reorder, and set icons", () -> {
            dialog.dismiss();
            dialogs.showCategoryManager();
        }, true);
        addActionRow(activity, th, manageCard, zh ? "自定义本地关键词规则" : "Custom local rules", zh ? "最高优先级覆盖内置与云端词典" : "Highest priority overrides", () -> {
            dialog.dismiss();
            dialogs.showCustomRulesDialog();
        }, true);
        addActionRow(activity, th, manageCard, zh ? "备份与恢复配置（JSON）" : "Backup & restore (JSON)", zh ? "导出或导入分类与外观设置（不含 Key）" : "Export/import settings & tags (no API key)", () -> {
            dialog.dismiss();
            dialogs.showBackupDialog();
        }, false);
        pRules.addView(manageCard);

        LinearLayout helpCard = cardGroup(activity, th, zh ? "教程与版本" : "Guide & Updates");
        addActionRow(activity, th, helpCard, zh ? "使用教程" : "User guide", zh ? "应用内 4 步新手引导 / 在线图文指南" : "4-step quick tour / online guide", () -> {
            dialog.dismiss();
            dialogs.showGuideChooser();
        }, true);
        addActionRow(activity, th, helpCard, zh ? "检查更新" : "Check for updates", zh ? "查询 GitHub Releases 最新签名版" : "Check latest GitHub Release", () -> {
            dialog.dismiss();
            dialogs.checkForUpdates();
        }, false);
        pRules.addView(helpCard);

        // ============================================================
        // TAB 2: 把手 (Edge Handle & Permissions)
        // ============================================================
        LinearLayout pEdge = tabPages[2];

        LinearLayout permCard = cardGroup(activity, th, zh ? "系统权限与防误杀" : "Permissions & Keep-Alive");
        boolean hasUsage = UsageHelper.hasUsagePermission(activity);
        addActionRow(activity, th, permCard,
                hasUsage ? (zh ? "✓ 已授权「使用情况访问」" : "✓ Usage Access granted") : (zh ? "授权「使用情况访问」" : "Grant Usage Access"),
                zh ? "提升「常用 / 最近」智能排序准确度" : "Improves Frequent / Recent ranking",
                () -> UsageHelper.openUsageSettings(activity), true);
        addActionRow(activity, th, permCard,
                zh ? "防后台误杀（允许后台运行）" : "Prevent background kill",
                zh ? "在系统耗电管理中设为「无限制」防止侧滑把手被清理" : "Set battery usage to Unrestricted",
                () -> {
                    toast(activity, zh ? "请在「耗电管理 / 自启动」中允许后台运行" : "Allow unrestricted background usage in Battery settings");
                    try {
                        activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + activity.getPackageName())));
                    } catch (Throwable ignored) {}
                }, false);
        pEdge.addView(permCard);

        LinearLayout edgeCard = cardGroup(activity, th, zh ? "边缘侧滑把手" : "Floating Edge Handle");
        Switch edgeSw = styledSwitch(activity, th, zh ? "启用屏幕边缘侧滑呼出把手" : "Enable floating edge handle",
                prefs.isEdgeEnabled() && Settings.canDrawOverlays(activity));
        edgeCard.addView(edgeSw);

        FrameLayout edgePreviewBox = new FrameLayout(activity);
        GradientDrawable prevBg = new GradientDrawable();
        prevBg.setColor(th.night ? Color.parseColor("#0D121B") : Color.parseColor("#E9EFF7"));
        prevBg.setStroke(Math.max(1, th.dp(activity, 0.8f)), th.night ? 0x33FFFFFF : 0x1A0F172A);
        prevBg.setCornerRadius(th.dp(activity, 12f));
        edgePreviewBox.setBackground(prevBg);
        LinearLayout.LayoutParams epLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, th.dp(activity, 88));
        epLp.topMargin = th.dp(activity, 8);
        epLp.bottomMargin = th.dp(activity, 8);
        edgeCard.addView(edgePreviewBox, epLp);

        TextView edgePreviewTxt = new TextView(activity);
        edgePreviewTxt.setTextSize(12);
        edgePreviewTxt.setTextColor(th.colorSub);
        edgePreviewTxt.setGravity(Gravity.CENTER);
        edgePreviewBox.addView(edgePreviewTxt, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View edgePreviewPill = new View(activity);
        edgePreviewBox.addView(edgePreviewPill, new FrameLayout.LayoutParams(th.dp(activity, 5), th.dp(activity, 40)));

        edgeCard.addView(fieldLabel(activity, th, zh ? "停靠边缘" : "Edge Side"));
        Spinner sideSpinner = styledSpinner(activity, th, new String[]{
                zh ? "右侧边缘（推荐右手）" : "Right edge", zh ? "左侧边缘（左手握持）" : "Left edge"});
        sideSpinner.setSelection(prefs.getEdgeSide() == 1 ? 1 : 0);
        edgeCard.addView(sideSpinner);

        edgeCard.addView(fieldLabel(activity, th, zh ? "把手色块颜色" : "Handle Color"));
        Spinner colorSpinner = styledSpinner(activity, th, I18n.edgeColorLabels(activity));
        colorSpinner.setSelection(prefs.getEdgeColorIdx());
        edgeCard.addView(colorSpinner);

        TextView yVal = valueBadge(activity, th, prefs.getEdgeYPct() + "%");
        SeekBar yBar = new SeekBar(activity);
        yBar.setMax(70);
        yBar.setProgress(Math.max(0, prefs.getEdgeYPct() - 15));
        edgeCard.addView(sliderHeader(activity, th, zh ? "垂直位置（单手推荐 60–68%）" : "Vertical position (60–68% recommended)", yVal));
        edgeCard.addView(yBar);

        TextView alphaVal = valueBadge(activity, th, prefs.getEdgeAlphaPct() + "%");
        SeekBar alphaBar = new SeekBar(activity);
        alphaBar.setMax(100);
        alphaBar.setProgress(prefs.getEdgeAlphaPct());
        edgeCard.addView(sliderHeader(activity, th, zh ? "色块透明度（0% 完全隐形热区）" : "Pill opacity (0% = invisible hit zone)", alphaVal));
        edgeCard.addView(alphaBar);

        TextView hVal = valueBadge(activity, th, prefs.getEdgeHeightDp() + "dp");
        SeekBar hBar = new SeekBar(activity);
        hBar.setMax(164);
        hBar.setProgress(Math.max(0, prefs.getEdgeHeightDp() - 36));
        edgeCard.addView(sliderHeader(activity, th, zh ? "把手长度" : "Handle length", hVal));
        edgeCard.addView(hBar);

        TextView wVal = valueBadge(activity, th, prefs.getEdgeWidthDp() + "dp");
        SeekBar wBar = new SeekBar(activity);
        wBar.setMax(18);
        wBar.setProgress(Math.max(0, prefs.getEdgeWidthDp() - 2));
        edgeCard.addView(sliderHeader(activity, th, zh ? "把手粗细（触摸热区保底 16dp）" : "Handle thickness (16dp min touch area)", wVal));
        edgeCard.addView(wBar);

        TextView resetEdgeBtn = ghostButton(activity, th, zh ? "恢复单手舒适默认（右缘 · 64% · 88×5dp）" : "Reset handle default (right · 64% · 88×5dp)", th.colorAccent);
        LinearLayout.LayoutParams rebLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rebLp.topMargin = th.dp(activity, 8);
        edgeCard.addView(resetEdgeBtn, rebLp);
        pEdge.addView(edgeCard);

        Runnable refreshEdgePreview = () -> {
            boolean isLeft = sideSpinner.getSelectedItemPosition() == 1;
            int yPct = yBar.getProgress() + 15;
            int aPct = alphaBar.getProgress();
            int hDp = hBar.getProgress() + 36;
            int wDp = wBar.getProgress() + 2;
            int cIdx = colorSpinner.getSelectedItemPosition();

            yVal.setText(yPct + "%");
            alphaVal.setText(aPct + "%");
            hVal.setText(hDp + "dp");
            wVal.setText(wDp + "dp");

            int scaledH = th.dp(activity, Math.max(16f, hDp * 0.42f));
            int visW = th.dp(activity, wDp);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(visW, scaledH);
            lp.gravity = (isLeft ? Gravity.START : Gravity.END) | Gravity.CENTER_VERTICAL;
            int maxShift = th.dp(activity, 22f);
            lp.topMargin = Math.round(((yPct - 50) / 35f) * maxShift);
            edgePreviewPill.setLayoutParams(lp);

            GradientDrawable bg = new GradientDrawable();
            bg.setColor(EdgeSidebarService.resolveColor(cIdx, aPct));
            float r = Math.min(visW, th.dp(activity, 8f));
            bg.setCornerRadii(isLeft
                    ? new float[]{0, 0, r, r, r, r, 0, 0}
                    : new float[]{r, r, 0, 0, 0, 0, r, r});
            edgePreviewPill.setBackground(bg);
            edgePreviewTxt.setText(zh ? ("实时预览：" + (isLeft ? "左缘" : "右缘") + " " + yPct + "% · 透明度 " + aPct + "%\n长度 " + hDp + "dp · 宽度 " + wDp + "dp" + (aPct == 0 ? "（隐形热区）" : "")) : ("Preview: " + (isLeft ? "Left" : "Right") + " " + yPct + "% · Alpha " + aPct + "%\n" + hDp + "dp × " + wDp + "dp" + (aPct == 0 ? " (invisible)" : "")));
        };

        AdapterView.OnItemSelectedListener edgeSpinListener = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { refreshEdgePreview.run(); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        };
        sideSpinner.setOnItemSelectedListener(edgeSpinListener);
        colorSpinner.setOnItemSelectedListener(edgeSpinListener);
        SeekBar.OnSeekBarChangeListener edgeSeek = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) { refreshEdgePreview.run(); }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        };
        yBar.setOnSeekBarChangeListener(edgeSeek);
        alphaBar.setOnSeekBarChangeListener(edgeSeek);
        hBar.setOnSeekBarChangeListener(edgeSeek);
        wBar.setOnSeekBarChangeListener(edgeSeek);
        resetEdgeBtn.setOnClickListener(v -> {
            sideSpinner.setSelection(PrefsStore.DEFAULT_EDGE_SIDE);
            colorSpinner.setSelection(PrefsStore.DEFAULT_EDGE_COLOR);
            yBar.setProgress(PrefsStore.DEFAULT_EDGE_Y_PCT - 15);
            alphaBar.setProgress(PrefsStore.DEFAULT_EDGE_ALPHA_PCT);
            hBar.setProgress(PrefsStore.DEFAULT_EDGE_HEIGHT_DP - 36);
            wBar.setProgress(PrefsStore.DEFAULT_EDGE_WIDTH_DP - 2);
            refreshEdgePreview.run();
            toast(activity, zh ? "已恢复单手舒适默认位置与外观，点击保存生效" : "Handle defaults restored. Tap Save to apply.");
        });
        refreshEdgePreview.run();

        // ============================================================
        // TAB 3: AI (Optional LLM Classification Engine)
        // ============================================================
        LinearLayout pAi = tabPages[3];

        LinearLayout aiCard = cardGroup(activity, th, zh ? "大模型接口配置（可选 · 免 Key 也可正常用）" : "AI Endpoint (Optional · BYOK)");
        aiCard.addView(fieldLabel(activity, th, zh ? "服务商预设" : "Provider Preset"));
        Spinner provSpinner = styledSpinner(activity, th, I18n.providerNames(activity));
        provSpinner.setSelection(prefs.getAiProvider());
        aiCard.addView(provSpinner);

        aiCard.addView(fieldLabel(activity, th, zh ? "接口地址（Base URL）" : "Base URL"));
        EditText baseEt = styledField(activity, th, "https://…/v1", prefs.getAiBase(), false);
        aiCard.addView(baseEt);

        aiCard.addView(fieldLabel(activity, th, zh ? "模型名称" : "Model Name"));
        EditText modelEt = styledField(activity, th, "model name", prefs.getAiModel(), false);
        aiCard.addView(modelEt);

        aiCard.addView(fieldLabel(activity, th, zh ? "API Key（Keystore 硬件加密，本地 Ollama 可留空）" : "API Key (Keystore encrypted; blank for Ollama)"));
        EditText keyEt = styledField(activity, th, zh ? "sk-… 或留空" : "sk-… or leave blank", prefs.getApiKey(), true);
        aiCard.addView(keyEt);

        LinearLayout aiBtnRow = new LinearLayout(activity);
        aiBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams abrLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        abrLp.topMargin = th.dp(activity, 10);
        aiCard.addView(aiBtnRow, abrLp);

        TextView freeKeyBtn = ghostButton(activity, th, zh ? "1分钟免费领 Key" : "Free Key Guide", th.colorAccent);
        freeKeyBtn.setOnClickListener(v -> dialogs.showFreeKeyProvidersDialog());
        LinearLayout.LayoutParams fkbLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        fkbLp.rightMargin = th.dp(activity, 8);
        aiBtnRow.addView(freeKeyBtn, fkbLp);

        TextView testBtn = ghostButton(activity, th, I18n.t(activity, "测试连接", "Test Connection"), th.colorText);
        aiBtnRow.addView(testBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        testBtn.setOnClickListener(v -> runDiagTest(activity, host, dialogs, testBtn, baseEt, modelEt, keyEt));
        pAi.addView(aiCard);

        LinearLayout behaviorCard = cardGroup(activity, th, zh ? "分类策略与自定义诉求" : "Behavior & Custom Prompt");
        Switch jsonModeSw = styledSwitch(activity, th, zh ? "启用 JSON Mode（不支持时自动降级）" : "Enable JSON Mode (auto fallback)", prefs.isAiJsonMode());
        Switch incSw = styledSwitch(activity, th, zh ? "默认增量分类（仅处理新增或「其他」）" : "Incremental sort by default", prefs.isAiIncremental());
        behaviorCard.addView(jsonModeSw);
        behaviorCard.addView(incSw);

        behaviorCard.addView(fieldLabel(activity, th, zh ? "自定义分类诉求（可选）" : "Custom Instruction (Optional)"));
        EditText instEt = styledField(activity, th,
                zh ? "例如：把科研/实验室应用单独分一类；Google 工具都放 Google系列" : "e.g. Put research apps in Lab; keep Google tools in Google",
                prefs.getAiInstruction(), false);
        instEt.setSingleLine(false);
        instEt.setMinLines(2);
        instEt.setGravity(Gravity.TOP | Gravity.START);
        behaviorCard.addView(instEt);
        pAi.addView(behaviorCard);

        LinearLayout privacyCard = cardGroup(activity, th, zh ? "隐私边界说明" : "Privacy Summary");
        TextView note = subText(activity, th,
                zh ? ("• 仅在你主动点击「AI 分类」时将待分类应用名称和包名发送至你选择的接口。\n• API Key 经 Android Keystore (AES-256-GCM) 加密存储，不进入云备份与导出 JSON。\n• 远程接口默认强制 HTTPS，仅 localhost / 127.0.0.1 允许 HTTP。") : ("• App names & package IDs are sent only when you tap AI Sort, solely to your chosen endpoint.\n• API keys use Android Keystore (AES-256-GCM) and are excluded from backups/exports.\n• Remote endpoints require HTTPS; HTTP is allowed only for localhost / 127.0.0.1."));
        privacyCard.addView(note);
        pAi.addView(privacyCard);

        final boolean[] firstSelect = {true};
        provSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (firstSelect[0]) {
                    firstSelect[0] = false;
                    return;
                }
                if (!AiClient.PROVIDER_BASES[pos].isEmpty() || !AiClient.PROVIDER_MODELS[pos].isEmpty()) {
                    baseEt.setText(AiClient.PROVIDER_BASES[pos]);
                    modelEt.setText(AiClient.PROVIDER_MODELS[pos]);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        // ============================================================
        // Sticky Bottom Action Bar (always reachable!)
        // ============================================================
        View divider = new View(activity);
        divider.setBackgroundColor(th.night ? 0x1FFFFFFF : 0x140F172A);
        sheet.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));

        LinearLayout footer = new LinearLayout(activity);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(th.dp(activity, 16), th.dp(activity, 10), th.dp(activity, 16), th.dp(activity, 14));
        footer.setBackgroundColor(th.night ? Color.parseColor("#111827") : Color.parseColor("#F4F6FA"));

        TextView cancelBtn = ghostButton(activity, th, zh ? I18n.t(activity, "取消", "Cancel") : "Cancel", th.colorSub);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(0, th.dp(activity, 44), 1f);
        cbLp.rightMargin = th.dp(activity, 10);
        footer.addView(cancelBtn, cbLp);

        TextView saveBtn = new TextView(activity);
        saveBtn.setText(zh ? "保存设置" : "Save");
        saveBtn.setTextSize(14.5f);
        saveBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        saveBtn.setTextColor(Color.WHITE);
        saveBtn.setGravity(Gravity.CENTER);
        saveBtn.setBackground(th.accentGradientPillDrawable(activity, 12f, true));
        saveBtn.setOnClickListener(v -> {
            int colPos = colsSpinner.getSelectedItemPosition();
            int cols = colPos == 0 ? 0 : colPos + 2;
            prefs.saveAppearance(
                    glassSw.isChecked(),
                    frostBar.getProgress(),
                    bgAlphaBar.getProgress(),
                    wallpaperSw.isChecked(),
                    blurBar.getProgress(),
                    hideNamesSw.isChecked(),
                    hideTabCountsSw.isChecked(),
                    tabDisplaySpinner.getSelectedItemPosition(),
                    themeSpinner.getSelectedItemPosition(),
                    cols,
                    hideEmptySw.isChecked());
            prefs.setCustomWallpaperEnabled(customWallDraft[0]);

            int packSel = iconPackSpinner.getSelectedItemPosition();
            String newPack = (packSel >= 0 && packSel < packPkgs.size()) ? packPkgs.get(packSel) : "";
            boolean packChanged = !newPack.equals(prefs.getAppIconPack());
            prefs.setAppCardAndPack(
                    appCardStyleSpinner.getSelectedItemPosition(),
                    appCardAlphaBar.getProgress(),
                    newPack);
            if (packChanged) host.clearIconCache();

            prefs.saveAiConfig(
                    provSpinner.getSelectedItemPosition(),
                    baseEt.getText().toString(),
                    modelEt.getText().toString(),
                    keyEt.getText().toString(),
                    instEt.getText().toString(),
                    jsonModeSw.isChecked(),
                    incSw.isChecked());

            boolean wantEdge = edgeSw.isChecked();
            prefs.setEdgeConfig(
                    wantEdge,
                    sideSpinner.getSelectedItemPosition(),
                    yBar.getProgress() + 15,
                    alphaBar.getProgress(),
                    hBar.getProgress() + 36,
                    wBar.getProgress() + 2,
                    colorSpinner.getSelectedItemPosition());
            if (wantEdge && !Settings.canDrawOverlays(activity)) {
                toast(activity, zh ? "请先授予悬浮窗权限以开启边缘侧滑把手" : "Grant Overlay permission to enable the edge handle");
                try {
                    activity.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + activity.getPackageName())));
                } catch (Throwable ignored) {}
            } else {
                host.toggleEdgeService(wantEdge);
            }
            dialog.dismiss();
            toast(activity, zh ? "已保存设置" : "Settings saved");
            host.onAppearanceChanged();
        });
        footer.addView(saveBtn, new LinearLayout.LayoutParams(0, th.dp(activity, 44), 1.6f));
        sheet.addView(footer);

        dialog.setContentView(sheet);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            int sheetWidth = Math.min(dm.widthPixels, th.dp(activity, 560));
            int sheetHeight = Math.round(dm.heightPixels * 0.88f);
            w.setLayout(sheetWidth, sheetHeight);
            w.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams wlp = w.getAttributes();
            wlp.dimAmount = th.night ? 0.62f : 0.36f;
            w.setAttributes(wlp);
        }
        dialog.show();
    }

    /**
     * Sleek grouped card-based bottom sheet replacing the plain AlertDialog.setItems More menu.
     */
    static void showMoreMenuSheet(Activity activity, DialogsController.Host host, DialogsController dialogs) {
        final ThemeUtils th = host.getThemeUtils();
        final PrefsStore prefs = host.getPrefs();
        final RuleEngine eng = host.getRepo().getRuleEngine();
        final boolean zh = I18n.isZh(activity);
        final String ver = getVersionName(activity);

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout sheet = new LinearLayout(activity);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(th.night ? Color.parseColor("#111827") : Color.parseColor("#F4F6FA"));
        float topR = th.dp(activity, 22f);
        sheetBg.setCornerRadii(new float[]{topR, topR, topR, topR, 0, 0, 0, 0});
        sheetBg.setStroke(Math.max(1, th.dp(activity, 0.7f)),
                th.night ? Color.argb(46, 255, 255, 255) : Color.argb(18, 15, 23, 42));
        sheet.setBackground(sheetBg);

        View grab = new View(activity);
        GradientDrawable grabBg = new GradientDrawable();
        grabBg.setColor(th.night ? 0x44FFFFFF : 0x260F172A);
        grabBg.setCornerRadius(th.dp(activity, 99f));
        grab.setBackground(grabBg);
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(th.dp(activity, 36), th.dp(activity, 4));
        gLp.gravity = Gravity.CENTER_HORIZONTAL;
        gLp.topMargin = th.dp(activity, 10);
        gLp.bottomMargin = th.dp(activity, 6);
        sheet.addView(grab, gLp);

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(th.dp(activity, 18), th.dp(activity, 4), th.dp(activity, 14), th.dp(activity, 10));
        TextView title = new TextView(activity);
        title.setText(zh ? "更多工具" : "More Tools");
        title.setTextSize(19);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(th.colorText);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView closeBtn = new TextView(activity);
        closeBtn.setText("✕");
        closeBtn.setTextSize(15);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setTextColor(th.colorSub);
        closeBtn.setBackground(th.borderlessRipple(99f, activity));
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        header.addView(closeBtn, new LinearLayout.LayoutParams(th.dp(activity, 34), th.dp(activity, 34)));
        sheet.addView(header);

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(th.dp(activity, 14), 0, th.dp(activity, 14), th.dp(activity, 18));
        scroll.addView(body);
        sheet.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Group 1: 分类与规则生态
        LinearLayout g1 = cardGroup(activity, th, zh ? "分类与规则生态" : "Categories & Rules");
        addActionRow(activity, th, g1, zh ? "分类管理" : "Manage categories", zh ? "增删 / 改名 / 合并 / 排序与换图标" : "Add, rename, merge, reorder, and set icons", () -> {
            dialog.dismiss();
            dialogs.showCategoryManager();
        }, true);
        addActionRow(activity, th, g1, zh ? "同步在线规则词典" : "Sync online rules", zh ? "手动拉取最新词典 · 零后台流量" : "Manual HTTPS fetch · zero background traffic", () -> {
            dialog.dismiss();
            RuleEcoHelper.showRuleSyncDialog(activity, host);
        }, true);
        addActionRow(activity, th, g1, zh ? "贡献我的分类规则" : "Contribute my rules", zh ? "勾选手动修改的应用一键投稿社区" : "Submit selected manual tags to GitHub", () -> {
            dialog.dismiss();
            RuleEcoHelper.showContributeRulesDialog(activity, host);
        }, true);
        addActionRow(activity, th, g1, zh ? "自定义本地关键词规则" : "Custom local rules", zh ? "最高优先级关键词映射" : "Highest priority keyword overrides", () -> {
            dialog.dismiss();
            dialogs.showCustomRulesDialog();
        }, true);
        addActionRow(activity, th, g1, zh ? "批量多选管理应用" : "Batch multi-select", zh ? "一次为多个应用添加/修改标签" : "Tag, hide, or reset multiple apps at once", () -> {
            dialog.dismiss();
            host.enterMultiSelect(null);
        }, false);
        body.addView(g1);

        // Group 2: AI 与数据
        LinearLayout g2 = cardGroup(activity, th, zh ? "AI 与数据" : "AI & Data");
        if (prefs.hasAiSnapshot()) {
            addActionRow(activity, th, g2, zh ? "撤销上次 AI 分类结果" : "Undo last AI run", zh ? "一键回滚到上一次分类前状态" : "Restore previous categories", () -> {
                dialog.dismiss();
                int n = prefs.undoLastAiSnapshot();
                host.getRepo().reResolveAllCategories(host.getAllApps());
                host.onDataChanged(true);
                toast(activity, zh ? ("已回滚 " + n + " 个应用的 AI 分类") : ("Rolled back " + n + " apps"));
            }, true);
        }
        addActionRow(activity, th, g2, zh ? "全量 AI 重新分类" : "Re-sort all with AI", zh ? "忽略增量缓存，重新精细归类（保留手动锁定）" : "Re-classify all unlocked apps", () -> {
            dialog.dismiss();
            new AlertDialog.Builder(activity, th.dialogThemeRes())
                    .setTitle(zh ? "全量 AI 分类" : "Full AI Re-sort")
                    .setMessage(zh ? "将把所有非手动锁定的应用发送给 AI 重新精细归类（允许一应用多类重复出现，并传入已知应用纠错提示；手动锁定不会被覆盖）。" : "Sends all unlocked apps to your configured AI endpoint for multi-tag sorting. Manual labels are kept.")
                    .setPositiveButton(zh ? "开始" : "Start", (d, w) -> {
                        if (activity instanceof MainActivity) {
                            ((MainActivity) activity).startAiClassify(false);
                        }
                    })
                    .setNegativeButton(I18n.t(activity, "取消", "Cancel"), null)
                    .show();
        }, true);
        addActionRow(activity, th, g2, zh ? "清空 AI 缓存" : "Clear AI cache", zh ? "恢复使用最新离线规则词典" : "Revert unlocked apps to offline rules", () -> {
            dialog.dismiss();
            new AlertDialog.Builder(activity, th.dialogThemeRes())
                    .setTitle(zh ? "清空 AI 缓存" : "Clear AI Cache")
                    .setMessage(zh ? "将清除所有 AI 分类缓存，恢复使用最新离线规则（手动锁定过的分类会保留）。" : "Clears all cached AI tags and reverts unlocked apps to offline rules. Manual labels stay locked.")
                    .setPositiveButton(zh ? "清空并恢复" : "Clear", (d, w) -> {
                        int n = prefs.clearAllAiCache();
                        host.getRepo().reResolveAllCategories(host.getAllApps());
                        host.onDataChanged(true);
                        toast(activity, zh ? ("已恢复离线规则（清理 " + n + " 项缓存）") : ("Reverted to offline rules (" + n + " cleared)"));
                    })
                    .setNegativeButton(I18n.t(activity, "取消", "Cancel"), null)
                    .show();
        }, true);
        addActionRow(activity, th, g2, zh ? "备份与恢复配置（JSON）" : "Backup & restore (JSON)", zh ? "导出或导入设置与分类（不含 API Key）" : "Export/import settings & tags (no API key)", () -> {
            dialog.dismiss();
            dialogs.showBackupDialog();
        }, false);
        body.addView(g2);

        // Group 3: 帮助与关于
        LinearLayout g3 = cardGroup(activity, th, zh ? "帮助与关于" : "Help & About");
        addActionRow(activity, th, g3, zh ? "使用教程" : "User guide", zh ? "应用内 4 步新手引导 / 在线图文指南" : "4-step quick tour / online guide", () -> {
            dialog.dismiss();
            dialogs.showGuideChooser();
        }, true);
        addActionRow(activity, th, g3, zh ? "检查更新" : "Check for updates", zh ? "GitHub Releases 最新签名版检测" : "Check latest GitHub Release", () -> {
            dialog.dismiss();
            dialogs.checkForUpdates();
        }, true);
        addActionRow(activity, th, g3, zh ? "支持作者 / 请喝杯咖啡" : "Support development", zh ? "自愿支持，无广告无弹窗" : "Optional tip · no ads or popups", () -> {
            dialog.dismiss();
            dialogs.showSponsorDialog();
        }, true);
        addActionRow(activity, th, g3, (zh ? "关于 智能分类抽屉 v" : "About Smart Drawer v") + ver, zh ? "零第三方依赖 · 双引擎极轻量插件" : "Zero dependencies · dual-engine drawer", () -> {
            dialog.dismiss();
            new AlertDialog.Builder(activity, th.dialogThemeRes())
                    .setTitle((zh ? "智能分类抽屉 v" : "Smart Drawer v") + ver)
                    .setMessage(zh ? ("纯原生 Java 11 · 零第三方依赖 · 极轻量应用分类增强插件\n\n• 双引擎：免 Key 离线词典（" + eng.getCategoryCount() + " 类 / " + eng.getExceptionCount() + " 特例 / " + eng.getTokenCount() + " 关键词）+ 可选大模型 AI 细分类\n• 手动云端词典同步（jsDelivr / GitHub Raw，零后台）+ 一键规则投稿\n• 锤子宫格无缝细线卡片 + 第三方图标包适配\n• 24 枚内置矢量分类图标 + 自定义相册图标\n• 单手边缘把手防后台误杀 + 微信/支付宝自愿支持入口") : ("Pure native Java 11 · zero third-party dependencies\n\n• Dual engine: offline dictionary (" + eng.getCategoryCount() + " cats / " + eng.getExceptionCount() + " exceptions / " + eng.getTokenCount() + " tokens) + optional BYOK AI\n• Manual HTTPS rule sync (jsDelivr / GitHub Raw) + opt-in contribution\n• Smartisan hairline grid + third-party icon packs\n• 24 built-in vector category icons + gallery images\n• Ergonomic floating edge handle + Android Keystore AES-256-GCM"))
                    .setNeutralButton(zh ? "使用教程" : "User Guide", (d, w) -> dialogs.showGuideChooser())
                    .setPositiveButton(I18n.t(activity, "知道了", "OK"), null)
                    .show();
        }, false);
        body.addView(g3);

        dialog.setContentView(sheet);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            int sheetWidth = Math.min(dm.widthPixels, th.dp(activity, 560));
            w.setLayout(sheetWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams wlp = w.getAttributes();
            wlp.dimAmount = th.night ? 0.62f : 0.36f;
            w.setAttributes(wlp);
        }
        dialog.show();
    }

    // ---- Isolated 4-stage AI connection test ----
    private static void runDiagTest(Activity activity, DialogsController.Host host,
                                    DialogsController dialogs, TextView testBtn,
                                    EditText baseEt, EditText modelEt, EditText keyEt) {
        final ThemeUtils th = host.getThemeUtils();
        String base = baseEt.getText().toString().trim();
        String model = modelEt.getText().toString().trim();
        String key = keyEt.getText().toString().trim();
        if (base.isEmpty() || model.isEmpty()) {
            toast(activity, I18n.t(activity, "请先填写接口地址和模型", "Enter Base URL and Model first"));
            return;
        }
        testBtn.setEnabled(false);
        final long t0 = System.currentTimeMillis();
        final boolean zh = I18n.isZh(activity);
        final AtomicReference<String> stage = new AtomicReference<>(zh ? "准备中" : "Preparing");
        final AtomicBoolean done = new AtomicBoolean(false);
        final Handler h = new Handler(Looper.getMainLooper());
        final AiClient testClient = new AiClient();
        final boolean vpnActive = dialogs.isVpnActive();

        final Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (done.get() || !host.isAlive()) return;
                long secs = (System.currentTimeMillis() - t0) / 1000L;
                if (secs >= 38) {
                    if (done.compareAndSet(false, true)) {
                        testClient.cancelAsync();
                        testBtn.setEnabled(true);
                        testBtn.setText(I18n.t(activity, "测试连接", "Test Connection"));
                        new AlertDialog.Builder(activity, th.dialogThemeRes())
                                .setTitle(zh ? "连接测试超时" : "Connection Test Timed Out")
                                .setMessage(zh ? ("VPN状态：" + (vpnActive ? "已检测到 VPN" : "未检测到 VPN") + "\n卡住阶段：" + stage.get() + "（已超过 38s）\n\n建议切换 VPN 节点或检查分流规则，或改用 DeepSeek / 通义千问 / 硅基流动。") : ("VPN: " + (vpnActive ? "Detected" : "Not detected") + "\nStuck at: " + stage.get() + " (>38s)\n\nCheck proxy/VPN routing or try another provider."))
                                .setPositiveButton(I18n.t(activity, "知道了", "OK"), null).show();
                    }
                    return;
                }
                testBtn.setText((zh ? "测试中 " : "Testing ") + secs + "s…");
                h.postDelayed(this, 500);
            }
        };
        h.post(tick);

        new Thread(() -> {
            String msg;
            try {
                msg = testClient.diagnoseConnection(base, model, key, vpnActive, stage::set);
            } catch (Throwable t) {
                msg = (zh ? "测试异常：" : "Test error: ") + (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName());
            }
            final String finalMsg = msg;
            activity.runOnUiThread(() -> {
                if (!done.compareAndSet(false, true)) return;
                h.removeCallbacksAndMessages(null);
                if (!host.isAlive()) return;
                testBtn.setEnabled(true);
                testBtn.setText(I18n.t(activity, "测试连接", "Test Connection"));
                new AlertDialog.Builder(activity, th.dialogThemeRes())
                        .setTitle(zh ? "连接诊断结果" : "Connection Diagnostics")
                        .setMessage(finalMsg)
                        .setPositiveButton(I18n.t(activity, "知道了", "OK"), null)
                        .show();
            });
        }, "ai-diag-test").start();
    }

    // ---- Lightweight UI primitives (zero third-party deps) ----
    private static void switchTab(Activity a, ThemeUtils th, TextView[] btns, LinearLayout[] pages, int active) {
        for (int i = 0; i < btns.length; i++) {
            boolean sel = (i == active);
            pages[i].setVisibility(sel ? View.VISIBLE : View.GONE);
            btns[i].setTextColor(sel ? th.colorAccent : th.colorSub);
            btns[i].setTypeface(Typeface.create("sans-serif-medium", sel ? Typeface.BOLD : Typeface.NORMAL));
            if (sel) {
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(th.night ? Color.parseColor("#2A364B") : Color.WHITE);
                bg.setCornerRadius(th.dp(a, 10f));
                bg.setStroke(Math.max(1, th.dp(a, 0.5f)), th.night ? 0x2AFFFFFF : 0x120F172A);
                btns[i].setBackground(bg);
            } else {
                btns[i].setBackground(null);
            }
        }
    }

    private static LinearLayout cardGroup(Activity a, ThemeUtils th, String headerTitle) {
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        int ph = th.dp(a, 14);
        int pv = th.dp(a, 12);
        card.setPadding(ph, pv, ph, pv);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(th.night ? Color.parseColor("#1A2332") : Color.WHITE);
        bg.setCornerRadius(th.dp(a, 14f));
        bg.setStroke(Math.max(1, th.dp(a, 0.6f)), th.night ? 0x24FFFFFF : 0x140F172A);
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = th.dp(a, 10);
        card.setLayoutParams(lp);

        TextView t = new TextView(a);
        t.setText(headerTitle);
        t.setTextSize(12);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setTextColor(th.colorAccent);
        t.setPadding(0, 0, 0, th.dp(a, 6));
        card.addView(t);
        return card;
    }

    private static void addActionRow(Activity a, ThemeUtils th, LinearLayout parent,
                                     String title, String subtitle, Runnable onClick, boolean dividerBelow) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(th.dp(a, 4), th.dp(a, 10), th.dp(a, 4), th.dp(a, 10));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(th.dp(a, 10f));
        row.setBackground(new RippleDrawable(ColorStateList.valueOf(th.colorRipple), null, mask));
        row.setOnClickListener(v -> onClick.run());

        LinearLayout texts = new LinearLayout(a);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView tv = new TextView(a);
        tv.setText(title);
        tv.setTextSize(14);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setTextColor(th.colorText);
        texts.addView(tv);

        TextView sub = new TextView(a);
        sub.setText(subtitle);
        sub.setTextSize(11.5f);
        sub.setTextColor(th.colorSub);
        sub.setPadding(0, th.dp(a, 2), 0, 0);
        texts.addView(sub);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView arrow = new TextView(a);
        arrow.setText("›");
        arrow.setTextSize(18);
        arrow.setTextColor(th.colorSub);
        arrow.setPadding(th.dp(a, 8), 0, th.dp(a, 2), 0);
        row.addView(arrow);
        parent.addView(row);

        if (dividerBelow) {
            View div = new View(a);
            div.setBackgroundColor(th.night ? 0x1AFFFFFF : 0x100F172A);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 1);
            dLp.leftMargin = th.dp(a, 4);
            dLp.rightMargin = th.dp(a, 4);
            parent.addView(div, dLp);
        }
    }

    private static TextView fieldLabel(Activity a, ThemeUtils th, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(12.5f);
        tv.setTextColor(th.colorSub);
        tv.setPadding(0, th.dp(a, 8), 0, th.dp(a, 3));
        return tv;
    }

    private static TextView subText(Activity a, ThemeUtils th, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(12f);
        tv.setLineSpacing(th.dp(a, 2), 1f);
        tv.setTextColor(th.colorSub);
        return tv;
    }

    private static LinearLayout sliderHeader(Activity a, ThemeUtils th, String label, TextView badge) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, th.dp(a, 8), 0, th.dp(a, 2));
        TextView l = new TextView(a);
        l.setText(label);
        l.setTextSize(12.5f);
        l.setTextColor(th.colorText);
        l.setSingleLine(true);
        l.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(badge);
        return row;
    }

    private static TextView valueBadge(Activity a, ThemeUtils th, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setTextColor(th.colorAccent);
        tv.setPadding(th.dp(a, 7), th.dp(a, 1.5f), th.dp(a, 7), th.dp(a, 1.5f));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(th.night ? 44 : 24,
                Color.red(th.colorAccent), Color.green(th.colorAccent), Color.blue(th.colorAccent)));
        bg.setCornerRadius(th.dp(a, 99f));
        tv.setBackground(bg);
        return tv;
    }

    private static void bindSimpleSeek(SeekBar bar, TextView badge, String unit, Runnable onChange) {
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                badge.setText(p + unit);
                onChange.run();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
    }

    private static Switch styledSwitch(Activity a, ThemeUtils th, String text, boolean checked) {
        Switch sw = new Switch(a);
        sw.setText(text);
        sw.setTextSize(13.5f);
        sw.setTextColor(th.colorText);
        sw.setChecked(checked);
        sw.setPadding(0, th.dp(a, 8), 0, th.dp(a, 8));
        return sw;
    }

    private static Spinner styledSpinner(Activity a, ThemeUtils th, String[] items) {
        Spinner sp = new Spinner(a);
        ArrayAdapter<String> ad = new ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, items);
        sp.setAdapter(ad);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(th.night ? Color.parseColor("#243044") : Color.parseColor("#F1F5FA"));
        bg.setCornerRadius(th.dp(a, 10f));
        bg.setStroke(Math.max(1, th.dp(a, 0.5f)), th.night ? 0x26FFFFFF : 0x140F172A);
        sp.setBackground(bg);
        sp.setPadding(th.dp(a, 6), th.dp(a, 2), th.dp(a, 6), th.dp(a, 2));
        return sp;
    }

    private static EditText styledField(Activity a, ThemeUtils th, String hint, String value, boolean secret) {
        EditText et = new EditText(a);
        et.setHint(hint);
        et.setText(value == null ? "" : value);
        et.setSingleLine(true);
        et.setTextSize(13.5f);
        et.setTextColor(th.colorText);
        et.setHintTextColor(th.colorSub);
        int ph = th.dp(a, 12);
        int pv = th.dp(a, 10);
        et.setPadding(ph, pv, ph, pv);
        if (secret) {
            et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(th.night ? Color.parseColor("#243044") : Color.parseColor("#F1F5FA"));
        bg.setCornerRadius(th.dp(a, 10f));
        bg.setStroke(Math.max(1, th.dp(a, 0.5f)), th.night ? 0x26FFFFFF : 0x140F172A);
        et.setBackground(bg);
        return et;
    }

    private static TextView ghostButton(Activity a, ThemeUtils th, String text, int textColor) {
        TextView btn = new TextView(a);
        btn.setText(text);
        btn.setTextSize(13);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setTextColor(textColor);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(th.dp(a, 10), th.dp(a, 10), th.dp(a, 10), th.dp(a, 10));
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(th.night ? Color.parseColor("#243044") : Color.parseColor("#EEF2F8"));
        fill.setCornerRadius(th.dp(a, 10f));
        fill.setStroke(Math.max(1, th.dp(a, 0.5f)), th.night ? 0x24FFFFFF : 0x140F172A);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(th.dp(a, 10f));
        btn.setBackground(new RippleDrawable(ColorStateList.valueOf(th.colorRipple), fill, mask));
        return btn;
    }

    private static TextView presetChip(Activity a, ThemeUtils th, String text) {
        TextView tv = new TextView(a);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(th.dp(a, 4), th.dp(a, 8), th.dp(a, 4), th.dp(a, 8));
        return tv;
    }

    private static LinearLayout.LayoutParams chipLp(Activity a, ThemeUtils th, boolean gapRight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (gapRight) lp.rightMargin = th.dp(a, 5);
        return lp;
    }

    private static void stylePresetChip(Activity a, ThemeUtils th, TextView chip, boolean active) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(th.dp(a, 10f));
        if (active) {
            bg.setColor(Color.argb(th.night ? 70 : 30,
                    Color.red(th.colorAccent), Color.green(th.colorAccent), Color.blue(th.colorAccent)));
            bg.setStroke(Math.max(1, th.dp(a, 1.2f)), th.colorAccent);
            chip.setTextColor(th.colorAccent);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        } else {
            bg.setColor(th.night ? Color.parseColor("#243044") : Color.parseColor("#EEF2F8"));
            bg.setStroke(Math.max(1, th.dp(a, 0.6f)), th.night ? 0x20FFFFFF : 0x120F172A);
            chip.setTextColor(th.colorSub);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        chip.setBackground(bg);
    }

    private static String getVersionName(Activity a) {
        try {
            return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "2.5.0";
        }
    }

    private static void toast(Activity a, String msg) {
        Toast.makeText(a, msg, Toast.LENGTH_SHORT).show();
    }
}
