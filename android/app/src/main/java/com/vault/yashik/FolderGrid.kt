package com.vault.yashik

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.TypedValue
import android.widget.RemoteViews

// Элементы сетки папки виджета. Одна и та же разметка используется и
// статической коллекцией (RemoteCollectionItems, API 31+), и сервисом
// RemoteViewsService (старые версии Android / большие папки).
object FolderGrid {
    /// Сколько элементов кладём статически в RemoteViews. Битмапы иконок
    /// едут в IPC, поэтому папки больше лимита остаются на сервисе.
    const val STATIC_MAX = 20

    fun sortApps(list: List<WidgetApp>, sort: String): List<WidgetApp> {
        return when (sort) {
            "name" -> list.sortedBy { it.label.ifEmpty { it.pkg }.lowercase() }
            "nameDesc" -> list.sortedByDescending { it.label.ifEmpty { it.pkg }.lowercase() }
            else -> list
        }
    }

    fun itemLayout(f: WidgetFolder): Int {
        return if (f.showLabels) {
            if (f.labelShadow) R.layout.widget_item_label_shadow else R.layout.widget_item_label_plain
        } else {
            R.layout.widget_item_icon
        }
    }

    fun itemViews(ctx: Context, f: WidgetFolder, app: WidgetApp, accent: Int, surface: Int,
                  cellH: Int = 0, gapXPx: Int = 0): RemoteViews {
        val rv = RemoteViews(ctx.packageName, itemLayout(f))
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
        val launchApp = Intent().apply {
            putExtra(WidgetClickReceiver.EXTRA_PKG, app.pkg)
            putExtra(WidgetClickReceiver.EXTRA_ACTIVITY, app.activity)
        }
        if (cellH > 0 && Build.VERSION.SDK_INT >= 31) {
            // Ячейка целиком — элемент сетки: пустое место ячейки открывает папку
            // на весь экран, а тап по иконке запускает приложение.
            rv.setViewLayoutHeight(R.id.yashik_item_root, cellH.toFloat(), TypedValue.COMPLEX_UNIT_PX)
            // Иконка — в ЦЕНТРЕ ячейки (и по вертикали тоже): высота элемента теперь
            // равна ячейке, а не иконке, поэтому гравитацию задаём явно.
            rv.setInt(R.id.yashik_item_root, "setGravity", android.view.Gravity.CENTER)
            if (gapXPx > 0) rv.setViewPadding(R.id.yashik_item_root, gapXPx / 2, 0, gapXPx / 2, 0)
            val openFolder = Intent().apply {
                action = FolderWidgetProvider.ACTION_OPEN_FOLDER
                putExtra(FolderWidgetProvider.EXTRA_FOLDER_ID, f.id)
                putExtra(FolderWidgetProvider.EXTRA_OPEN_SCREEN, true)
            }
            rv.setOnClickFillInIntent(R.id.yashik_item_root, openFolder)
            rv.setOnClickFillInIntent(R.id.yashik_item_icon, launchApp)
        } else {
            rv.setOnClickFillInIntent(R.id.yashik_item_root, launchApp)
        }
        return rv
    }

    /// Статический список элементов для `setRemoteAdapter(viewId, RemoteCollectionItems)`.
    /// null — если платформа старее API 31 или приложений больше STATIC_MAX
    /// (тогда виджет идёт прежним путём через FolderWidgetService).
    fun staticItems(ctx: Context, f: WidgetFolder, accent: Int, surface: Int,
                    cellH: Int = 0, gapXPx: Int = 0): ArrayList<RemoteViews>? {
        if (Build.VERSION.SDK_INT < 31) return null
        val apps = sortApps(f.apps, f.sort)
        if (apps.size > STATIC_MAX) return null
        val out = ArrayList<RemoteViews>(apps.size)
        for (a in apps) out.add(itemViews(ctx, f, a, accent, surface, cellH, gapXPx))
        return out
    }
}
