package com.vault.yashik

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.util.Log
import android.util.TypedValue
import android.widget.RemoteViews

// Провайдер виджета-папки. Рисует фон (форма/цвет/рамка/имя) в bitmap и
// отдаёт сетку приложений через FolderWidgetService (GridView-коллекция).
class FolderWidgetProvider : AppWidgetProvider() {
    companion object {
        const val ACTION_REFRESH = "com.vault.yashik.action.REFRESH"
        const val ACTION_OPEN_FOLDER = "com.vault.yashik.action.OPEN_FOLDER"
        const val EXTRA_FOLDER_ID = "folderId"
        /// Короткий тап по пустому месту виджета открывает полноэкранную папку
        /// (как в системных папках лаунчера), а не редактор.
        const val EXTRA_OPEN_SCREEN = "openScreen"
        private const val TAG = "YashikWidget"

        fun component(ctx: Context): ComponentName = ComponentName(ctx, FolderWidgetProvider::class.java)

        fun updateAll(ctx: Context) {
            IconTinting.clearCache()
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(component(ctx))
            for (id in ids) updateWidget(ctx, mgr, id)
        }

        /// Папка виджета: привязка w_<id> → активная папка → первая папка каталога.
        fun resolveFolder(ctx: Context, widgetId: Int): WidgetFolder? {
            val mapped = WidgetPrefs.folderFor(ctx, widgetId)
            val active = WidgetPrefs.activeFolder(ctx)
            return YashikConfig.folderById(ctx, mapped)
                ?: YashikConfig.folderById(ctx, active)
                ?: YashikConfig.firstFolder(ctx)
        }

        fun updateWidget(ctx: Context, mgr: AppWidgetManager, widgetId: Int) {
            try {
                val folder = resolveFolder(ctx, widgetId)
                if (folder == null) {
                    mgr.updateAppWidget(widgetId, placeholderViews(ctx))
                    return
                }
                WidgetPrefs.setFolderFor(ctx, widgetId, folder.id)

                val density = ctx.resources.displayMetrics.density
                val metrics = ctx.resources.displayMetrics
                val opts = mgr.getAppWidgetOptions(widgetId)
                val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 120).coerceAtLeast(60)
                val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120).coerceAtLeast(60)
                val wPx = (wDp * density).toInt().coerceAtLeast(64).coerceAtMost(1600)
                val hPx = (hDp * density).toInt().coerceAtLeast(64).coerceAtMost(2000)

                val titleVisible = folder.titleVisible && folder.name.isNotEmpty()
                val titleHeightPx = if (titleVisible) {
                    (folder.titleSizeSp * metrics.scaledDensity * 1.45f).toInt().coerceAtLeast(12)
                } else {
                    0
                }

                val rv = RemoteViews(ctx.packageName, R.layout.widget_folder)
                rv.setImageViewBitmap(R.id.yashik_bg, renderBackground(ctx, folder, wPx, hPx, density))

                val pad = (folder.paddingDp * density).toInt()
                val padBottomDp = if (folder.paddingBottomDp >= 0) folder.paddingBottomDp else folder.paddingDp
                val padBottom = (padBottomDp * density).toInt()
                val topPad = pad + if (titleVisible && folder.titlePosition != "bottom") titleHeightPx else 0
                val bottomPad = padBottom + if (titleVisible && folder.titlePosition == "bottom") titleHeightPx else 0

                val accent = YashikColors.themeAccent(ctx)
                val surface = YashikColors.themeSurface(ctx)
                val iconPx = (folder.iconSizeDp * density).toInt().coerceAtLeast(1)
                val gapXPx = (folder.gapXDp * density).toInt().coerceAtLeast(0)
                val gapYPx = (folder.gapYDp * density).toInt().coerceAtLeast(0)
                // Колонок — не больше, чем иконок. При AUTO_FIT их выходило больше
                // (например 6 при 4 иконках), и при растянутом в ширину виджете
                // иконки жались к левому краю. Задав numColumns ровно по числу
                // иконок, получаем равномерное распределение по ряду.
                val autoCols = if (folder.autoGrid) {
                    val avail = wPx - pad * 2
                    Math.max(1, ((avail + gapXPx).toFloat() / (iconPx + gapXPx)).toInt())
                } else {
                    folder.columns.coerceAtLeast(1)
                }
                val cols = if (folder.autoGrid) Math.min(autoCols, Math.max(1, folder.apps.size)) else autoCols
                // Сетка = «Колонок» × «Рядов» равных ячеек, иконка — в ЦЕНТРЕ
                // своей ячейки (как в системной папке лаунчера).
                val rows = Math.max(1, rowsFor(folder, cols))
                val rowH = iconPx + labelHeightPx(folder, density, metrics)
                val availH = hPx - topPad - bottomPad
                val cellH = ((availH - (rows - 1) * gapYPx) / rows).coerceAtLeast(1)

                // Статическая коллекция (API 31+): элементы едут прямо в RemoteViews,
                // без RemoteViewsService — виджет обновляется как обычная картинка и
                // не залипает на кэше адаптера лаунчера.
                // С 0.2.30 элемент в статической коллекции = ВСЯ ячейка (высота cellH,
                // ширина = колонка), а не только иконка: GridView глотает касания мимо
                // элементов, поэтому пустое место ячейки раньше вообще не реагировало.
                // Теперь тап мимо иконки приходит в элемент -> открывает папку на весь
                // экран, тап по самой иконке запускает приложение.
                val staticItems = FolderGrid.staticItems(ctx, folder, accent, surface, cellH, gapXPx, gapYPx, cols, rows)
                val cellMode = staticItems != null
                if (staticItems != null) {
                    val builder = RemoteViews.RemoteCollectionItems.Builder()
                        .setHasStableIds(true)
                        .setViewTypeCount(3)
                    for (i in staticItems.indices) builder.addItem(i.toLong(), staticItems[i])
                    rv.setRemoteAdapter(R.id.yashik_grid, builder.build())
                } else {
                    val serviceIntent = Intent(ctx, FolderWidgetService::class.java).apply {
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                        data = Uri.parse("yashik://widget/" + widgetId)
                    }
                    rv.setRemoteAdapter(widgetId, R.id.yashik_grid, serviceIntent)
                }
                rv.setEmptyView(R.id.yashik_grid, R.id.yashik_empty)
                val templateIntent = Intent(ctx, WidgetClickReceiver::class.java).apply {
                    action = WidgetClickReceiver.ACTION_CLICK
                }
                var templateFlags = PendingIntent.FLAG_UPDATE_CURRENT
                if (android.os.Build.VERSION.SDK_INT >= 31) templateFlags = templateFlags or PendingIntent.FLAG_MUTABLE
                rv.setPendingIntentTemplate(
                    R.id.yashik_grid,
                    PendingIntent.getBroadcast(ctx, 0, templateIntent, templateFlags)
                )
                if (folder.autoGrid) {
                    rv.setInt(R.id.yashik_grid, "setColumnWidth", iconPx)
                }
                rv.setInt(R.id.yashik_grid, "setNumColumns", cols)
                if (cellMode) {
                    // Между колонками — padding элемента (hSpacing=0): «дырок» в сетке,
                    // куда тап проваливается, не остаётся.
                    rv.setInt(R.id.yashik_grid, "setHorizontalSpacing", 0)
                    // Между рядами — не spacing GridView, а bottomGap внутри элемента
                    // (у последнего ряда 0): иначе полоса между рядами — мёртвая зона.
                    rv.setInt(R.id.yashik_grid, "setVerticalSpacing", 0)
                    rv.setViewPadding(R.id.yashik_content, pad, topPad, pad, bottomPad)
                } else {
                    // Старый путь (Android <12 / папки больше 20 приложений): элемент
                    // wrap_content, свободную высоту ячейки отдаём в spacing и top.
                    rv.setInt(R.id.yashik_grid, "setHorizontalSpacing", gapXPx)
                    val spacing = (cellH + gapYPx - rowH).coerceAtLeast(0)
                    val topExtra = ((cellH - rowH) / 2).coerceAtLeast(0)
                    rv.setInt(R.id.yashik_grid, "setVerticalSpacing", spacing)
                    rv.setViewPadding(R.id.yashik_content, pad, topPad + topExtra, pad, bottomPad)
                }

                rv.setOnClickPendingIntent(R.id.yashik_root, openScreenIntent(ctx, folder.id, widgetId))

                mgr.updateAppWidget(widgetId, rv)
                mgr.notifyAppWidgetViewDataChanged(widgetId, R.id.yashik_grid)
                // Лаунчер применяет RemoteViews асинхронно и часто теряет первый
                // notify — повторяем отложенно, иначе иконки коллекции остаются
                // прежними до переустановки приложения.
                val h = android.os.Handler(android.os.Looper.getMainLooper())
                for (d in longArrayOf(400L, 1200L)) {
                    h.postDelayed({
                        try {
                            mgr.notifyAppWidgetViewDataChanged(widgetId, R.id.yashik_grid)
                        } catch (t: Throwable) {
                        }
                    }, d)
                }
                // Повторная полная попытка (updateAppWidget + notify): если лаунчер
                // отбросил первое применение, вторая попытка подхватывает новые иконки.
                for (d in longArrayOf(1500L, 3200L)) {
                    h.postDelayed({
                        try {
                            mgr.updateAppWidget(widgetId, rv)
                            mgr.notifyAppWidgetViewDataChanged(widgetId, R.id.yashik_grid)
                        } catch (t: Throwable) {
                        }
                    }, d)
                }
            } catch (e: Throwable) {
                Log.e(TAG, "updateWidget(" + widgetId + "): " + e.message)
            }
        }

        /// layout.rows — фиксированный размер папки (например 2×3): сетка держит
        /// столько рядов, сколько задано, даже если приложений меньше; лишние
        /// приложения листаются. 0 — по содержимому.
        private fun rowsFor(folder: WidgetFolder, cols: Int): Int {
            val n = folder.apps.size
            if (n == 0) return 0
            val computed = (n + cols - 1) / cols
            return Math.max(computed, folder.rows)
        }

        private fun labelHeightPx(folder: WidgetFolder, density: Float, metrics: android.util.DisplayMetrics): Int {
            return if (folder.showLabels) {
                (folder.labelSizeSp * metrics.scaledDensity * 1.35f + 2f * density).toInt()
            } else 0
        }

        /// Касание пустого места в виджете: открыть полноэкранную папку.
        private fun openScreenIntent(ctx: Context, folderId: String, widgetId: Int): PendingIntent {
            val intent = Intent(ctx, MainActivity::class.java).apply {
                action = ACTION_OPEN_FOLDER
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_FOLDER_ID, folderId)
                putExtra(EXTRA_OPEN_SCREEN, true)
            }
            return PendingIntent.getActivity(
                ctx,
                300000 + widgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun openEditorIntent(ctx: Context, folderId: String, widgetId: Int): PendingIntent {
            val intent = Intent(ctx, MainActivity::class.java).apply {
                action = ACTION_OPEN_FOLDER
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_FOLDER_ID, folderId)
            }
            return PendingIntent.getActivity(
                ctx,
                200000 + widgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun placeholderViews(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_placeholder)
            rv.setOnClickPendingIntent(R.id.yashik_root, openEditorIntent(ctx, "", 0))
            return rv
        }

        /// Фон виджета: форма + цвет + рамка + имя папки (с тенью/выравниванием).
        /// Имя рисуется в bitmap, потому что TextView в RemoteViews не умеет
        /// setShadowLayer/setGravity-альтернативы — так настройки работают точно.
        private fun renderBackground(ctx: Context, f: WidgetFolder, w: Int, h: Int, density: Float): Bitmap {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)

            if (f.shapeKind != "none" && f.bgOpacity > 0f) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                paint.style = Paint.Style.FILL
                paint.color = YashikColors.withAlpha(f.bgColor, f.bgOpacity)
                canvas.drawPath(backgroundPath(f.shapeKind, w, h, f.radiusDp * density), paint)
            }
            if (f.borderWidthDp > 0 && f.borderOpacity > 0f) {
                val border = Paint(Paint.ANTI_ALIAS_FLAG)
                border.style = Paint.Style.STROKE
                border.strokeWidth = f.borderWidthDp * density
                border.color = YashikColors.withAlpha(f.borderColor, f.borderOpacity)
                canvas.drawPath(backgroundPath(f.shapeKind, w, h, f.radiusDp * density), border)
            }
            if (f.titleVisible && f.name.isNotEmpty()) {
                val scaled = ctx.resources.displayMetrics.scaledDensity
                val tp = Paint(Paint.ANTI_ALIAS_FLAG)
                tp.textSize = f.titleSizeSp * scaled
                tp.color = f.titleColor
                tp.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                if (f.titleShadow) {
                    tp.setShadowLayer(4f * density, 0f, 1f * density, Color.argb(170, 0, 0, 0))
                }
                val pad = f.paddingDp * density
                val fm = tp.fontMetrics
                tp.textAlign = when (f.titleAlign) {
                    "center" -> Paint.Align.CENTER
                    "right" -> Paint.Align.RIGHT
                    else -> Paint.Align.LEFT
                }
                val x = when (f.titleAlign) {
                    "center" -> w / 2f
                    "right" -> (w - pad).coerceAtLeast(0f)
                    else -> pad
                }
                val baseline = if (f.titlePosition == "bottom") {
                    h - pad - fm.descent
                } else {
                    pad - fm.ascent
                }
                val avail = (w - 2f * pad).coerceAtLeast(10f)
                canvas.drawText(ellipsize(f.name, tp, avail), x, baseline, tp)
            }
            return bmp
        }

        private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
            if (paint.measureText(text) <= maxWidth) return text
            var s = text
            while (s.length > 1 && paint.measureText(s + "…") > maxWidth) {
                s = s.substring(0, s.length - 1)
            }
            return s + "…"
        }

        private fun backgroundPath(kind: String, w: Int, h: Int, radiusPx: Float): Path {
            val path = Path()
            val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
            val minSide = minOf(w, h).toFloat()
            when (kind) {
                "circle" -> path.addOval(rect, Path.Direction.CW)
                "pill" -> path.addRoundRect(rect, h / 2f, h / 2f, Path.Direction.CW)
                "pin" -> {
                    // Метка: капля — круг сверху во всю ширину и острый конец вниз.
                    val wf = w.toFloat()
                    val hf = h.toFloat()
                    val r = wf / 2f
                    val cy = r
                    path.addOval(RectF(0f, 0f, wf, 2f * r), Path.Direction.CW)
                    val tail = Path()
                    val k = r * 0.62f
                    tail.moveTo(wf / 2f - k, cy + r * 0.72f)
                    tail.quadTo(wf / 2f - k * 0.35f, cy + r * 0.98f, wf / 2f, hf)
                    tail.quadTo(wf / 2f + k * 0.35f, cy + r * 0.98f, wf / 2f + k, cy + r * 0.72f)
                    tail.close()
                    path.op(tail, Path.Op.UNION)
                }
                "squircle" -> {
                    val r = maxOf(radiusPx * 1.35f, minSide * 0.28f).coerceAtMost(minSide / 2f)
                    path.addRoundRect(rect, r, r, Path.Direction.CW)
                }
                "rounded" -> {
                    val r = radiusPx.coerceAtMost(minSide / 2f)
                    path.addRoundRect(rect, r, r, Path.Direction.CW)
                }
                else -> path.addRect(rect, Path.Direction.CW)
            }
            return path
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) updateWidget(context, appWidgetManager, id)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle?
    ) {
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) WidgetPrefs.remove(context, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            updateAll(context)
        }
    }
}
