package com.zhao.appdrawer;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * RemoteViewsService populating a home screen category folder widget.
 */
public class CategoryWidgetService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        return new Factory(getApplicationContext(), id);
    }

    private static final class Factory implements RemoteViewsFactory {
        private final Context ctx;
        private final int widgetId;
        private final PrefsStore prefs;
        private final AppRepository repo;
        private final List<AppItem> items = new ArrayList<>();

        Factory(Context ctx, int widgetId) {
            this.ctx = ctx;
            this.widgetId = widgetId;
            this.prefs = new PrefsStore(ctx);
            this.repo = new AppRepository(ctx, prefs);
        }

        @Override
        public void onCreate() {}

        @Override
        public void onDataSetChanged() {
            items.clear();
            String cat = prefs.getWidgetCategory(widgetId);
            List<AppItem> all = repo.scanApps();
            for (AppItem a : all) {
                if (a.hidden) continue;
                if (RuleEngine.TAB_ALL.equals(cat)) {
                    items.add(a);
                } else if (RuleEngine.TAB_COMMON.equals(cat)) {
                    if (a.smartScore > 0 || a.launchCount > 0 || a.pinned) items.add(a);
                } else if (RuleEngine.TAB_RECENT.equals(cat)) {
                    if (Math.max(a.lastLaunchMs, a.systemLastUsedMs) > 0) items.add(a);
                } else if (a.hasCategory(cat)) {
                    items.add(a);
                }
            }
            if (RuleEngine.TAB_COMMON.equals(cat)) {
                Collections.sort(items, (a, b) -> Double.compare(b.smartScore, a.smartScore));
            } else if (RuleEngine.TAB_RECENT.equals(cat)) {
                Collections.sort(items, (a, b) -> Long.compare(
                        Math.max(b.lastLaunchMs, b.systemLastUsedMs),
                        Math.max(a.lastLaunchMs, a.systemLastUsedMs)));
            }
            if (items.size() > 24) {
                items.subList(24, items.size()).clear();
            }
        }

        @Override
        public void onDestroy() { items.clear(); }

        @Override
        public int getCount() { return items.size(); }

        @Override
        public RemoteViews getViewAt(int position) {
            if (position < 0 || position >= items.size()) return null;
            AppItem item = items.get(position);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_app_item);
            rv.setTextViewText(R.id.widget_app_label, item.label);
            Bitmap bmp = repo.getIconBitmap(item.pkg);
            if (bmp != null) {
                rv.setImageViewBitmap(R.id.widget_app_icon, bmp);
            } else {
                rv.setImageViewResource(R.id.widget_app_icon, android.R.drawable.sym_def_app_icon);
            }
            Intent fill = new Intent();
            fill.putExtra(CategoryWidgetProvider.EXTRA_PKG, item.pkg);
            rv.setOnClickFillInIntent(R.id.widget_item_root, fill);
            return rv;
        }

        @Override
        public RemoteViews getLoadingView() { return null; }

        @Override
        public int getViewTypeCount() { return 1; }

        @Override
        public long getItemId(int position) { return position; }

        @Override
        public boolean hasStableIds() { return false; }
    }
}
