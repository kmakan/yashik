package com.vault.yashik

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService

// Сетка приложений виджета через RemoteViewsService: путь для Android < 12
// (нет RemoteCollectionItems) и для больших папок, не влезающих в статический
// список. На API 31+ и папках до FolderGrid.STATIC_MAX виджет отдаётся
// статической коллекцией из FolderWidgetProvider (без сервиса).
class FolderWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        return FolderViewsFactory(applicationContext, widgetId)
    }
}

class FolderViewsFactory(private val ctx: Context, private val widgetId: Int) : RemoteViewsService.RemoteViewsFactory {
    private var folder: WidgetFolder? = null
    private var apps: List<WidgetApp> = emptyList()
    private var accent: Int = YashikColors.FALLBACK_ACCENT_NIGHT
    private var surface: Int = YashikColors.FALLBACK_SURFACE_NIGHT

    override fun onCreate() {}

    override fun onDataSetChanged() {
        reload()
    }

    override fun onDestroy() {}

    private fun reload() {
        val f = FolderWidgetProvider.resolveFolder(ctx, widgetId)
        folder = f
        accent = YashikColors.themeAccent(ctx)
        surface = YashikColors.themeSurface(ctx)
        apps = if (f != null) FolderGrid.sortApps(f.apps, f.sort) else emptyList()
    }

    override fun getCount(): Int = apps.size

    override fun getViewAt(position: Int): RemoteViews {
        val f = folder
        if (f == null || position < 0 || position >= apps.size) {
            return RemoteViews(ctx.packageName, R.layout.widget_item_icon)
        }
        return FolderGrid.itemViews(ctx, f, apps[position], accent, surface)
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 3

    override fun hasStableIds(): Boolean = false

    override fun getItemId(position: Int): Long = position.toLong()
}
