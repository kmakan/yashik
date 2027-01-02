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
                  cellH: Int = 0, gapXPx: Int = 0, bottomGap: Int = 0): RemoteViews {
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
            // bottomGap — «отступ между рядами» внутри элемента (у последнего ряда 0),
            // поэтому между рядами нет мёртвой полосы GridView.
            cellGeometry(rv, cellH, gapXPx, bottomGap)
            rv.setOnClickFillInIntent(R.id.yashik_item_root, openFolderFillIn(f))
            rv.setOnClickFillInIntent(R.id.yashik_item_icon, launchApp)
        } else {
            rv.setOnClickFillInIntent(R.id.yashik_item_root, launchApp)
        }
        return rv
    }

    /// Пустой элемент сетки — ячейка без приложения (последний неполный ряд):
    /// тап по ней тоже открывает папку на весь экран, иначе там «дырка».
    fun fillerViews(ctx: Context, f: WidgetFolder, cellH: Int, gapXPx: Int, bottomGap: Int): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_item_icon)
        if (cellH > 0 && Build.VERSION.SDK_INT >= 31) {
            cellGeometry(rv, cellH, gapXPx, bottomGap)
            rv.setOnClickFillInIntent(R.id.yashik_item_root, openFolderFillIn(f))
        }
        return rv
    }

    private fun cellGeometry(rv: RemoteViews, cellH: Int, gapXPx: Int, bottomGap: Int) {
        rv.setViewLayoutHeight(R.id.yashik_item_root, (cellH + bottomGap).toFloat(), TypedValue.COMPLEX_UNIT_PX)
        // Иконка — в ЦЕНТРЕ ячейки (и по вертикали тоже): высота элемента — ячейка,
        // а не иконка, поэтому гравитацию задаём явно.
        rv.setInt(R.id.yashik_item_root, "setGravity", android.view.Gravity.CENTER)
        rv.setViewPadding(R.id.yashik_item_root, gapXPx / 2, 0, gapXPx / 2, bottomGap)
    }

    private fun openFolderFillIn(f: WidgetFolder): Intent = Intent().apply {
        action = FolderWidgetProvider.ACTION_OPEN_FOLDER
        putExtra(FolderWidgetProvider.EXTRA_FOLDER_ID, f.id)
        putExtra(FolderWidgetProvider.EXTRA_OPEN_SCREEN, true)
    }

    /// Статический список элементов для `setRemoteAdapter(viewId, RemoteCollectionItems)`.
    /// null — если платформа старее API 31 или приложений больше STATIC_MAX
    /// (тогда виджет идёт прежним путём через FolderWidgetService).
    fun staticItems(ctx: Context, f: WidgetFolder, accent: Int, surface: Int,
                    cellH: Int = 0, gapXPx: Int = 0, gapYPx: Int = 0,
                    cols: Int = 0, rows: Int = 0): ArrayList<RemoteViews>? {
        if (Build.VERSION.SDK_INT < 31) return null
        val apps = sortApps(f.apps, f.sort)
        if (apps.size > STATIC_MAX) return null
        // Ячеек в сетке может быть больше, чем приложений (неполный последний ряд).
        // Добиваем пустыми элементами: иначе эти клетки — мёртвая зона GridView,
        // и «свободное место папки» там не открывает папку на весь экран.
        val total = if (cols > 0 && rows > 0) cols * rows else apps.size
        if (total > STATIC_MAX) return null
        val out = ArrayList<RemoteViews>(total)
        for (i in 0 until total) {
            val row = if (cols > 0) i / cols else 0
            val bottomGap = if (rows > 0 && row < rows - 1) gapYPx else 0
            if (i < apps.size) {
                out.add(itemViews(ctx, f, apps[i], accent, surface, cellH, gapXPx, bottomGap))
            } else {
                out.add(fillerViews(ctx, f, cellH, gapXPx, bottomGap))
            }
        }
        return out
    }
}
