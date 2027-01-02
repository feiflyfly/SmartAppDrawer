package com.zhao.appdrawer;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;

/**
 * Home screen category folder widget displaying scrollable app icons & launching directly.
 */
public class CategoryWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_WIDGET_LAUNCH = "com.zhao.appdrawer.ACTION_WIDGET_LAUNCH";
    public static final String EXTRA_PKG = "extra_pkg";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            updateWidget(context, manager, id);
        }
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        PrefsStore prefs = new PrefsStore(context);
        for (int id : appWidgetIds) {
            prefs.removeWidgetCategory(id);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_WIDGET_LAUNCH.equals(intent.getAction())) {
            String pkg = intent.getStringExtra(EXTRA_PKG);
            if (pkg != null && !pkg.isEmpty()) {
                Intent launch = context.getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        context.startActivity(launch);
                        new PrefsStore(context).recordLaunch(pkg);
                    } catch (Throwable ignored) {}
                }
            }
        }
    }

    public static void updateWidget(Context context, AppWidgetManager manager, int appWidgetId) {
        PrefsStore prefs = new PrefsStore(context);
        String cat = prefs.getWidgetCategory(appWidgetId);

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_category);
        views.setTextViewText(R.id.widget_title, I18n.displayCategory(context, cat));

        Intent openDrawer = new Intent(context, MainActivity.class);
        openDrawer.putExtra("tab", cat);
        openDrawer.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPi = PendingIntent.getActivity(
                context, appWidgetId, openDrawer,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_header, openPi);

        Intent svc = new Intent(context, CategoryWidgetService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        views.setRemoteAdapter(R.id.widget_grid, svc);
        views.setEmptyView(R.id.widget_grid, R.id.widget_empty);

        Intent launchTemplate = new Intent(context, CategoryWidgetProvider.class);
        launchTemplate.setAction(ACTION_WIDGET_LAUNCH);
        PendingIntent launchPi = PendingIntent.getBroadcast(
                context, appWidgetId, launchTemplate,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
        views.setPendingIntentTemplate(R.id.widget_grid, launchPi);

        manager.updateAppWidget(appWidgetId, views);
        manager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_grid);
    }

    public static void refreshAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        ComponentName cn = new ComponentName(context, CategoryWidgetProvider.class);
        int[] ids = mgr.getAppWidgetIds(cn);
        for (int id : ids) {
            updateWidget(context, mgr, id);
        }
    }
}
