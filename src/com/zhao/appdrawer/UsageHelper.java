package com.zhao.appdrawer;

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Process;
import android.provider.Settings;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Optional UsageStatsManager integration for real system-wide frequency & recency scoring.
 * Uses exponential time decay so recently-used apps naturally bubble to the top of "常用/最近".
 */
public final class UsageHelper {
    private static final long THIRTY_DAYS_MS = 30L * 24L * 3600L * 1000L;
    private static final long HALF_LIFE_MS = 7L * 24L * 3600L * 1000L;

    private UsageHelper() {}

    public static boolean hasUsagePermission(Context ctx) {
        try {
            AppOpsManager appOps = (AppOpsManager) ctx.getSystemService(Context.APP_OPS_SERVICE);
            if (appOps == null) return false;
            int mode;
            if (Build.VERSION.SDK_INT >= 29) {
                mode = appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName());
            } else {
                mode = appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.getPackageName());
            }
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void openUsageSettings(Context ctx) {
        try {
            Intent intent = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Throwable ignored) {}
    }

    public static Map<String, UsageStats> queryRecentStats(Context ctx) {
        Map<String, UsageStats> map = new HashMap<>();
        if (!hasUsagePermission(ctx)) return map;
        try {
            UsageStatsManager usm = (UsageStatsManager) ctx.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return map;
            long now = System.currentTimeMillis();
            List<UsageStats> stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - THIRTY_DAYS_MS, now);
            if (stats == null) return map;
            for (UsageStats s : stats) {
                if (s == null || s.getPackageName() == null) continue;
                UsageStats prev = map.get(s.getPackageName());
                if (prev == null || s.getLastTimeUsed() > prev.getLastTimeUsed()) {
                    map.put(s.getPackageName(), s);
                }
            }
        } catch (Throwable ignored) {}
        return map;
    }

    /**
     * Computes a time-decayed score combining local drawer launches and optional system usage time.
     */
    public static double computeSmartScore(AppItem item, long nowMs) {
        double score = 0.0;
        if (item.launchCount > 0) {
            double ageMs = Math.max(0L, nowMs - item.lastLaunchMs);
            double decay = item.lastLaunchMs > 0 ? Math.pow(0.5, ageMs / HALF_LIFE_MS) : 0.35;
            score += item.launchCount * (1.0 + 2.0 * decay);
        }
        if (item.systemForegroundMs > 0) {
            double minutes = item.systemForegroundMs / 60000.0;
            double ageMs = Math.max(0L, nowMs - item.systemLastUsedMs);
            double decay = item.systemLastUsedMs > 0 ? Math.pow(0.5, ageMs / HALF_LIFE_MS) : 0.1;
            score += Math.log1p(minutes) * 2.5 * (0.3 + decay);
        }
        return score;
    }
}
