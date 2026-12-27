package com.zhao.appdrawer;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Optional floating edge handle that lets users swipe inward or tap from any screen
 * to open the smart app drawer (requires explicit SYSTEM_ALERT_WINDOW permission).
 */
public class EdgeSidebarService extends Service {
    private WindowManager wm;
    private View handleView;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        rebuildHandle();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        removeHandle();
        super.onDestroy();
    }

    private void removeHandle() {
        if (wm != null && handleView != null) {
            try { wm.removeView(handleView); } catch (Throwable ignored) {}
            handleView = null;
        }
    }

    private void rebuildHandle() {
        removeHandle();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (wm == null) return;

        PrefsStore prefs = new PrefsStore(this);
        boolean isLeft = prefs.getEdgeSide() == 1;
        int yPct = prefs.getEdgeYPct();
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int widthPx = Math.round(10 * dm.density);
        int heightPx = Math.round(120 * dm.density);
        int yOffset = Math.round((dm.heightPixels * (yPct / 100f)) - dm.heightPixels / 2f);

        View bar = new View(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(145, 14, 124, 134));
        float r = 6 * dm.density;
        bg.setCornerRadii(isLeft
                ? new float[]{0, 0, r, r, r, r, 0, 0}
                : new float[]{r, r, 0, 0, 0, 0, r, r});
        bar.setBackground(bg);
        bar.setContentDescription("呼出智能分类抽屉");

        int type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                widthPx, heightPx, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        lp.gravity = (isLeft ? Gravity.START : Gravity.END) | Gravity.CENTER_VERTICAL;
        lp.y = yOffset;

        bar.setOnTouchListener(new View.OnTouchListener() {
            float downX;
            boolean launched;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    downX = e.getRawX();
                    launched = false;
                    return true;
                }
                if (e.getAction() == MotionEvent.ACTION_MOVE && !launched) {
                    float dx = e.getRawX() - downX;
                    if ((isLeft && dx > 36 * dm.density) || (!isLeft && dx < -36 * dm.density)) {
                        launched = true;
                        openDrawer();
                    }
                    return true;
                }
                if (e.getAction() == MotionEvent.ACTION_UP && !launched) {
                    openDrawer();
                    return true;
                }
                return false;
            }
        });

        try {
            wm.addView(bar, lp);
            handleView = bar;
        } catch (Throwable ignored) {}
    }

    private void openDrawer() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        intent.putExtra("focus_search", false);
        try {
            startActivity(intent);
        } catch (Throwable ignored) {}
    }
}
