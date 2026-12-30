package com.vault.yashik

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.TypedValue
import android.widget.RemoteViews
import android.widget.RemoteViewsService

// Сетка приложений виджета: GridView-коллекция (прокрутка, клики по иконкам).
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
        apps = if (f != null) sortApps(f.apps, f.sort) else emptyList()
    }

    private fun sortApps(list: List<WidgetApp>, sort: String): List<WidgetApp> {
        return when (sort) {
            "name" -> list.sortedBy { it.label.ifEmpty { it.pkg }.lowercase() }
            "nameDesc" -> list.sortedByDescending { it.label.ifEmpty { it.pkg }.lowercase() }
            else -> list
        }
    }

    override fun getCount(): Int = apps.size

    override fun getViewAt(position: Int): RemoteViews {
        val f = folder
        if (f == null || position < 0 || position >= apps.size) {
            return RemoteViews(ctx.packageName, R.layout.widget_item_icon)
        }
        val app = apps[position]
        val layoutId = if (f.showLabels) {
            if (f.labelShadow) R.layout.widget_item_label_shadow else R.layout.widget_item_label_plain
        } else {
            R.layout.widget_item_icon
        }
        val rv = RemoteViews(ctx.packageName, layoutId)
        val density = ctx.resources.displayMetrics.density
        val sizePx = (f.iconSizeDp * density).toInt().coerceIn(24, 256)
        val bmp = IconTinting.render(ctx, app.pkg, app.activity, f.iconSpec(), sizePx, accent, surface)
        if (bmp != null) {
            rv.setImageViewBitmap(R.id.yashik_item_icon, bmp)
        } else {
            rv.setImageViewResource(R.id.yashik_item_icon, android.R.drawable.sym_def_app_icon)
        }
        if (f.showLabels) {
            rv.setTextViewText(R.id.yashik_item_label, app.label.ifEmpty { app.pkg })
            rv.setTextColor(R.id.yashik_item_label, f.labelColor)
            rv.setTextViewTextSize(R.id.yashik_item_label, TypedValue.COMPLEX_UNIT_SP, f.labelSizeSp)
        }
        val hpad = (f.gapXDp * density / 2f).toInt()
        val vpad = (f.gapYDp * density / 2f).toInt()
        rv.setViewPadding(R.id.yashik_item_root, hpad, vpad, hpad, vpad)
        rv.setOnClickPendingIntent(R.id.yashik_item_root, launchIntent(app, position))
        return rv
    }

    private fun launchIntent(app: WidgetApp, position: Int): PendingIntent {
        var intent: Intent? = null
        if (app.activity.isNotEmpty()) {
            intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.pkg, app.activity)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
        }
        if (intent == null) {
            intent = ctx.packageManager.getLaunchIntentForPackage(app.pkg)
        }
        if (intent == null) {
            intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.pkg, app.activity)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        return PendingIntent.getActivity(
            ctx,
            widgetId * 1000 + position,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 3

    override fun hasStableIds(): Boolean = false

    override fun getItemId(position: Int): Long = position.toLong()
}
