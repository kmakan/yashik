package com.vault.yashik

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build

// Тонировка иконок приложений для виджета.
//
// Главное отличие от Folder Widget: силуэт строится не только из
// AdaptiveIconDrawable.getMonochrome() (он есть далеко не у всех приложений),
// но и из переднего плана адаптивной иконки, альфа-канала любой иконки
// и яркости (для иконок с плотным фоном). Цвет — системный акцент Material You,
// выбранный из палитры или HEX из настроек папки.
object IconTinting {
    data class Spec(
        val mode: String,
        val colorHex: String,
        val silhouette: String,
        val bgKind: String,
        val bgColorHex: String,
        val bgOpacity: Float,
        val shape: String,
        val scale: Int,
        val opacity: Float
    )

    private val cache = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean = size > 24
    }

    fun clearCache() {
        synchronized(cache) {
            cache.clear()
        }
    }

    fun loadIcon(ctx: Context, pkg: String, activity: String): Drawable? {
        val pm = ctx.packageManager
        try {
            if (activity.isNotEmpty()) {
                return pm.getActivityIcon(ComponentName(pkg, activity))
            }
        } catch (e: Throwable) {
            // activity переименована/удалена — пробуем иконку приложения
        }
        return try {
            pm.getApplicationIcon(pkg)
        } catch (e: Throwable) {
            null
        }
    }

    fun render(ctx: Context, pkg: String, activity: String, spec: Spec, sizePx: Int, accent: Int, surface: Int): Bitmap? {
        val key = pkg + "/" + activity + "|" + sizePx + "|" + spec.mode + "|" + spec.colorHex + "|" +
            spec.silhouette + "|" + spec.bgKind + "|" + spec.bgColorHex + "|" + spec.bgOpacity + "|" +
            spec.shape + "|" + spec.scale + "|" + spec.opacity + "|" + accent + "|" + surface
        synchronized(cache) {
            val hit = cache[key]
            if (hit != null && !hit.isRecycled) return hit
        }
        val drawable = loadIcon(ctx, pkg, activity) ?: return null
        val bitmap = renderDrawable(drawable, spec, sizePx, accent, surface, pkg)
        synchronized(cache) {
            cache[key] = bitmap
        }
        return bitmap
    }

    private fun renderDrawable(d: Drawable, spec: Spec, sizePx: Int, accent: Int, surface: Int, pkg: String): Bitmap {
        val tint: Int? = when (spec.mode) {
            "none" -> null
            "custom" -> YashikColors.parseHex(spec.colorHex, accent)
            else -> accent
        }
        return if (tint != null) renderTinted(d, spec, tint, sizePx, surface, pkg) else renderPlain(d, spec, sizePx)
    }

    private fun renderPlain(d: Drawable, spec: Spec, sizePx: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        // Оригинал не увеличиваем: при scale > 100 значок обрезается по краям
        // (плотные bitmap-иконки превращаются в цветной квадрат).
        val scale = spec.scale.coerceIn(40, 100) / 100f
        val drawSize = (sizePx * scale).toInt().coerceAtLeast(8)
        val off = ((sizePx - drawSize) / 2).toFloat()
        d.setBounds(0, 0, drawSize, drawSize)
        canvas.save()
        canvas.translate(off, off)
        d.draw(canvas)
        canvas.restore()
        val masked = applyShapeMask(out, spec.shape)
        return applyOpacity(masked, spec.opacity)
    }

    private fun renderTinted(d: Drawable, spec: Spec, tint: Int, sizePx: Int, surface: Int, pkg: String): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val bg = when (spec.bgKind) {
            "theme" -> YashikColors.withAlpha(surface, spec.bgOpacity)
            "custom" -> YashikColors.withAlpha(YashikColors.parseHex(spec.bgColorHex, surface), spec.bgOpacity)
            else -> 0
        }
        val hasBg = Color.alpha(bg) > 0
        if (hasBg) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = bg
            canvas.drawPath(bgShapePath(spec.shape, sizePx), p)
        }

        // Увеличивать сверх 100% имеет смысл только для adaptive-иконок (у них
        // внутри safe zone есть запас полей). Плотная bitmap-иконка при 160%
        // обрезается по краям — как было с AmneziaWG (белый квадрат от буквы).
        val maxScale = if (d is AdaptiveIconDrawable) 1.6f else 1.0f
        val scale = (spec.scale.coerceIn(40, 160) / 100f).coerceAtMost(maxScale)
        val glyphSize = (if (hasBg) sizePx * 0.80f * scale else sizePx * scale).toInt().coerceAtLeast(8)
        var mask = buildMask(d, spec.silhouette, glyphSize)
        // Если слой дал сплошной квадрат (полноформатный foreground / фон без
        // прозрачности) — пробуем яркость всего значка, иначе показываем оригинал.
        val maskCoverage = coverage(mask)
        if (maskCoverage > 0.80f) {
            if (spec.silhouette == "luma") {
                mask.recycle()
                return renderPlain(d, spec, sizePx)
            }
            val alt = buildMask(d, "luma", glyphSize)
            if (coverage(alt) < 0.85f) {
                mask.recycle()
                mask = alt
            } else {
                mask.recycle()
                alt.recycle()
                return renderPlain(d, spec, sizePx)
            }
        }
        val tinted = tintMask(mask, tint)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.alpha = (255 * spec.opacity.coerceIn(0f, 1f)).toInt()
        val left = ((sizePx - glyphSize) / 2).toFloat()
        canvas.drawBitmap(tinted, left, left, p)
        mask.recycle()
        tinted.recycle()
        return out
    }

    /// Маска-силуэт для предпросмотра в интерфейсе (белая с альфой).
    fun maskBitmap(ctx: Context, pkg: String, activity: String, silhouette: String, sizePx: Int): Bitmap? {
        val d = loadIcon(ctx, pkg, activity) ?: return null
        return buildMask(d, silhouette, sizePx.coerceIn(16, 256))
    }

    private fun coverage(bmp: Bitmap): Float {
        var opaque = 0
        var total = 0
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                total++
                if (Color.alpha(bmp.getPixel(x, y)) > 24) opaque++
                x += 3
            }
            y += 3
        }
        return if (total == 0) 0f else opaque.toFloat() / total
    }

    /// Силуэт-маска (белая с альфой), из которой потом получается цвет иконки.
    private fun buildMask(d: Drawable, silhouette: String, size: Int): Bitmap {
        val base: Drawable = if (d is AdaptiveIconDrawable) {
            if (silhouette == "luma") {
                d
            } else {
                val mono: Drawable? = if (Build.VERSION.SDK_INT >= 33) d.monochrome else null
                if (mono != null) mono else d.foreground
            }
        } else {
            d
        }
        val raw = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(raw)
        base.setBounds(0, 0, size, size)
        base.draw(c)

        val mask = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val mc = Canvas(mask)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.colorFilter = if (silhouette == "luma") lumaFilter(raw) else alphaFilter()
        mc.drawBitmap(raw, 0f, 0f, paint)
        raw.recycle()
        return mask
    }

    /// Белый силуэт по альфе исходной иконки.
    private fun alphaFilter(): ColorMatrixColorFilter {
        val m = floatArrayOf(
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
        return ColorMatrixColorFilter(ColorMatrix(m))
    }

    /// Силуэт по яркости: светлые пиксели дают альфу; для светлого фона — инверсия.
    private fun lumaFilter(raw: Bitmap): ColorMatrixColorFilter {
        var sum = 0.0
        var n = 0
        var y = 0
        while (y < raw.height) {
            var x = 0
            while (x < raw.width) {
                val px = raw.getPixel(x, y)
                if (Color.alpha(px) > 24) {
                    sum += 0.299 * Color.red(px) + 0.587 * Color.green(px) + 0.114 * Color.blue(px)
                    n++
                }
                x += 4
            }
            y += 4
        }
        val mean = if (n > 0) sum / n / 255.0 else 0.0
        val invert = mean > 0.5
        val lr = 0.299f
        val lg = 0.587f
        val lb = 0.114f
        // Контраст: яркость ниже 0.15 — фон (прозрачно), выше 0.70 — силуэт.
        // Без этого тёмный фон (#202020, luma ~0.12) давал alpha ~32 и маска
        // считалась «сплошным квадратом» (AmneziaWG превращался в белый квадрат).
        val lo = 0.15f
        val hi = 0.70f
        val k = (if (invert) -1f else 1f) / (hi - lo)
        val off = (if (invert) hi else -lo) / (hi - lo) * 255f
        val m = floatArrayOf(
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            k * lr, k * lg, k * lb, 0f, off
        )
        return ColorMatrixColorFilter(ColorMatrix(m))
    }

    private fun tintMask(mask: Bitmap, tint: Int): Bitmap {
        val out = mask.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        c.drawColor(tint, PorterDuff.Mode.SRC_IN)
        return out
    }

    private fun applyOpacity(bitmap: Bitmap, opacity: Float): Bitmap {
        if (opacity >= 0.999f) return bitmap
        val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.alpha = (255 * opacity.coerceIn(0f, 1f)).toInt()
        c.drawBitmap(bitmap, 0f, 0f, p)
        return out
    }

    /// Обрезка иконки по форме: system/rounded (22%), squircle (32%), circle, original (без маски).
    private fun applyShapeMask(bitmap: Bitmap, shape: String): Bitmap {
        if (shape == "original") return bitmap
        val w = bitmap.width
        val h = bitmap.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(bitmap, 0f, 0f, null)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.WHITE
        // DST_IN: оставляем пиксели иконки только внутри формы (SRC_IN заменил бы
        // их цвет на белый — «Без изменений» рисовал сплошные белые значки).
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        c.drawPath(iconShapePath(shape, w, h), p)
        return out
    }

    private fun iconShapePath(shape: String, w: Int, h: Int): Path {
        val path = Path()
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val minSide = minOf(w, h).toFloat()
        when (shape) {
            "circle" -> path.addOval(rect, Path.Direction.CW)
            "squircle" -> path.addRoundRect(rect, minSide * 0.32f, minSide * 0.32f, Path.Direction.CW)
            else -> path.addRoundRect(rect, minSide * 0.22f, minSide * 0.22f, Path.Direction.CW)
        }
        return path
    }

    private fun bgShapePath(shape: String, size: Int): Path {
        val path = Path()
        val rect = RectF(0f, 0f, size.toFloat(), size.toFloat())
        when (shape) {
            "circle" -> path.addOval(rect, Path.Direction.CW)
            "squircle" -> path.addRoundRect(rect, size * 0.32f, size * 0.32f, Path.Direction.CW)
            else -> path.addRoundRect(rect, size * 0.22f, size * 0.22f, Path.Direction.CW)
        }
        return path
    }
}
