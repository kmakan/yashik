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
        // Ошибка одной иконки не должна срывать обновление всего виджета:
        // раньше исключение в рендере оставляло на экране старую папку целиком.
        val bitmap = try {
            renderDrawable(drawable, spec, sizePx, accent, surface, pkg)
        } catch (t: Throwable) {
            android.util.Log.w("YashikTint", "render " + pkg + ": " + t.message)
            return null
        }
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
        return if (tint != null) renderTinted(d, spec, tint, sizePx, surface, pkg) else renderPlain(d, spec, sizePx, surface)
    }

    private fun renderPlain(d: Drawable, spec: Spec, sizePx: Int, surface: Int): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        // Плитка под иконкой: раньше её рисовал только renderTinted, и при
        // режиме «Без изменений (оригинальные иконки)» настройка «Фон под
        // иконкой» вообще исчезала из редактора — задать цвет было нельзя.
        val bg = when (spec.bgKind) {
            "theme" -> YashikColors.withAlpha(surface, spec.bgOpacity)
            "custom" -> YashikColors.withAlpha(YashikColors.parseHex(spec.bgColorHex, surface), spec.bgOpacity)
            else -> 0
        }
        val hasBg = Color.alpha(bg) > 0
        if (hasBg) {
            val pb = Paint(Paint.ANTI_ALIAS_FLAG)
            pb.color = bg
            canvas.drawPath(iconShapePath(spec.shape, sizePx, sizePx), pb)
        }
        // Оригинал не увеличиваем: при scale > 100 значок обрезается по краям
        // (плотные bitmap-иконки превращаются в цветной квадрат).
        val scale = spec.scale.coerceIn(40, 100) / 100f
        val baseSize = if (hasBg) sizePx * 0.80f else sizePx.toFloat()
        val drawSize = (baseSize * scale).toInt().coerceAtLeast(8)
        val off = ((sizePx - drawSize) / 2).toFloat()
        d.setBounds(0, 0, drawSize, drawSize)
        canvas.save()
        // Обрезка по форме — через clipPath: PorterDuff DST_IN на телефоне
        // маску применял не всегда (замер на 0.2.13: «Круг» давал cov 0.84–1.0
        // вместо 0.785, форма на экране не менялась).
        if (spec.shape != "original") canvas.clipPath(iconShapePath(spec.shape, sizePx, sizePx))
        canvas.translate(off, off)
        d.draw(canvas)
        canvas.restore()
        return applyOpacity(out, spec.opacity)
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
            canvas.drawPath(iconShapePath(spec.shape, sizePx, sizePx), p)
        }

        // Увеличивать сверх 100% имеет смысл только для adaptive-иконок (у них
        // внутри safe zone есть запас полей). Плотная bitmap-иконка при 160%
        // обрезается по краям — как было с AmneziaWG (белый квадрат от буквы).
        val maxScale = if (d is AdaptiveIconDrawable) 1.6f else 1.0f
        val scale = (spec.scale.coerceIn(40, 160) / 100f).coerceAtMost(maxScale)
        val glyphSize = (if (hasBg) sizePx * 0.80f * scale else sizePx * scale).toInt().coerceAtLeast(8)
        // Силуэт: маска обязана быть «силуэтом» — не пустой (3–6 % площади:
        // тонкие обрывки, которые на экране выглядят как «иконка не
        // поменялась») и не сплошным квадратом. Выбираем первую валидную из
        // трёх способов по порядку (выбранный пользователем — первым), иначе
        // резерв — маска с покрытием ближе всего к 0.35.
        val mask = chooseMask(d, spec.silhouette, glyphSize)
        val tinted = tintMask(mask, tint)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.alpha = (255 * spec.opacity.coerceIn(0f, 1f)).toInt()
        val left = ((sizePx - glyphSize) / 2).toFloat()
        // Силуэт тоже режем по форме иконки: раньше «Форма иконок» меняла только
        // плитку под ним, а сам знак оставался прежним (и при масштабе >100 %
        // вылезал за скруглённые углы плитки).
        if (spec.shape != "original") {
            canvas.save()
            canvas.clipPath(iconShapePath(spec.shape, sizePx, sizePx))
            canvas.drawBitmap(tinted, left, left, p)
            canvas.restore()
        } else {
            canvas.drawBitmap(tinted, left, left, p)
        }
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

    /// Допустимое покрытие «силуэта»: ниже — пустая маска (обрывки), выше — сплошной квадрат.
    private const val COV_MIN = 0.12f
    private const val COV_MAX = 0.82f
    /// Силуэт не должен быть сплошным прямоугольником (bbox заполнен весь).
    private const val BBOX_FILL_MAX = 0.90f

    /// Обрезка маски по содержимому и вписывание в кадр: у adaptive-иконок
    /// логотип сидит в safe zone (66 из 108 dp), и маска-foreground даёт
    /// покрытие 3–6 % — на плитке значок виден еле-еле («цвет не поменялся»).
    /// После обрезки силуэт занимает ~90 % кадра.
    /// Оставляет только крупные связные куски силуэта. У Метро Москвы зимняя
    /// иконка — буква «М» плюс мелкие снежинки по всему кадру: из-за них bbox
    /// занимал весь кадр, fitMask не растягивал букву, и силуэт оставался
    /// крошечным (0.065 кадра). Мелочь < 20 % от самого большого куска — шум.
    private fun dropSpeckles(mask: Bitmap): Bitmap {
        val w = mask.width
        val h = mask.height
        val step = 2
        val gw = (w + step - 1) / step
        val gh = (h + step - 1) / step
        val grid = BooleanArray(gw * gh)
        var gy0 = 0
        while (gy0 < gh) {
            var gx0 = 0
            while (gx0 < gw) {
                var on = false
                var dy = 0
                while (dy < step && !on) {
                    var dx = 0
                    while (dx < step && !on) {
                        val x = gx0 * step + dx
                        val y = gy0 * step + dy
                        if (x < w && y < h && Color.alpha(mask.getPixel(x, y)) > 24) on = true
                        dx++
                    }
                    dy++
                }
                grid[gy0 * gw + gx0] = on
                gx0++
            }
            gy0++
        }
        val label = IntArray(gw * gh)
        val sizes = ArrayList<Int>()
        val queue = IntArray(gw * gh)
        var comp = 0
        var maxSize = 0
        var i = 0
        while (i < gw * gh) {
            if (grid[i] && label[i] == 0) {
                comp++
                var head = 0
                var tail = 0
                queue[tail++] = i
                label[i] = comp
                while (head < tail) {
                    val cur = queue[head++]
                    val cx = cur % gw
                    val cy = cur / gw
                    var dy = -1
                    while (dy <= 1) {
                        var dx = -1
                        while (dx <= 1) {
                            val nx = cx + dx
                            val ny = cy + dy
                            if (nx in 0 until gw && ny in 0 until gh) {
                                val ni = ny * gw + nx
                                if (grid[ni] && label[ni] == 0) {
                                    label[ni] = comp
                                    queue[tail++] = ni
                                }
                            }
                            dx++
                        }
                        dy++
                    }
                }
                sizes.add(tail)
                if (tail > maxSize) maxSize = tail
            }
            i++
        }
        if (maxSize == 0) return mask
        val minSize = maxSize * 0.2f
        gy0 = 0
        while (gy0 < gh) {
            var gx0 = 0
            while (gx0 < gw) {
                val lbl = label[gy0 * gw + gx0]
                if (lbl == 0 || sizes[lbl - 1] >= minSize) { gx0++; continue }
                var dy = 0
                while (dy < step) {
                    var dx = 0
                    while (dx < step) {
                        val x = gx0 * step + dx
                        val y = gy0 * step + dy
                        if (x < w && y < h) mask.setPixel(x, y, 0)
                        dx++
                    }
                    dy++
                }
                gx0++
            }
            gy0++
        }
        return mask
    }

    private fun fitMask(mask: Bitmap): Bitmap {
        val w = mask.width
        val h = mask.height
        var minX = w; var minY = h; var maxX = -1; var maxY = -1
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                if (Color.alpha(mask.getPixel(x, y)) > 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                x += 2
            }
            y += 2
        }
        if (maxX < 0) return mask
        val bw = maxX - minX + 1
        val bh = maxY - minY + 1
        if (bw >= w * 0.85f && bh >= h * 0.85f) return mask
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val pad = (w * 0.05f).toInt()
        val scale = Math.min((w - 2 * pad).toFloat() / bw, (h - 2 * pad).toFloat() / bh)
        val dw = (bw * scale).toInt()
        val dh = (bh * scale).toInt()
        val dst = RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f)
        val src = android.graphics.Rect(minX, minY, maxX + 1, maxY + 1)
        c.drawBitmap(mask, src, dst, p)
        return out
    }

    /// Доля непрозрачных пикселей внутри их же ограничивающего прямоугольника:
    /// 1.0 — сплошной квадрат/прямоугольник (это не силуэт: у FixPrice/Дикси
    /// foreground — полноразмерная квадратная плашка, и «По прозрачности»
    /// давала ровный квадрат 0.444 от кадра).
    private fun bboxFill(bmp: Bitmap): Float {
        var opaque = 0
        var minX = bmp.width; var minY = bmp.height; var maxX = -1; var maxY = -1
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                if (Color.alpha(bmp.getPixel(x, y)) > 24) {
                    opaque++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
                x += 2
            }
            y += 2
        }
        if (opaque == 0 || maxX < 0) return 0f
        val w = maxX - minX + 2
        val h = maxY - minY + 2
        return opaque.toFloat() / (w * h / 4f)
    }

    /// Выбор силуэта из трёх способов (выбранный пользователем — первым).
    private fun chooseMask(d: Drawable, preferred: String, glyphSize: Int): Bitmap {
        // «tone» — не силуэт, а окрашенная копия иконки: узнаваемость сохраняется
        // (буквы/рисунок видны полутонами акцента). Ему не нужны проверки
        // покрытия: маска = яркость, поэтому возвращаем сразу.
        if (preferred == "tone") return buildMask(d, "tone", glyphSize)
        val chain = when (preferred) {
            "luma" -> listOf("luma", "adaptive", "alpha")
            "adaptive" -> listOf("adaptive", "luma", "alpha")
            else -> listOf("alpha", "adaptive", "luma")
        }
        var fallback: Bitmap? = null
        var fallbackScore = Float.MAX_VALUE
        for (name in chain) {
            var m = dropSpeckles(buildMask(d, name, glyphSize))
            var cov = coverage(m)
            if (cov < COV_MIN) {
                // fitMask возвращает ТУ ЖЕ маску, если содержимое уже занимает
                // кадр или маска пустая. Раньше её тут же рециклили как
                // «бесполезную» — и в tintMask падало «Can't copy a recycled
                // bitmap»: обновление виджета срывалось целиком и на экране
                // оставались старые приложения и настройки.
                val fitted = fitMask(m)
                val c2 = coverage(fitted)
                if (fitted !== m) {
                    if (c2 > cov) {
                        m.recycle()
                        m = fitted
                        cov = c2
                    } else {
                        fitted.recycle()
                    }
                }
            }
            val fill = bboxFill(m)
            if (cov >= COV_MIN && cov <= COV_MAX && fill <= BBOX_FILL_MAX) {
                if (fallback != null) fallback.recycle()
                return m
            }
            val score = Math.abs(cov - 0.35f)
            if (fallback == null || score < fallbackScore) {
                if (fallback != null) fallback.recycle()
                fallback = m
                fallbackScore = score
            } else {
                m.recycle()
            }
        }
        return fallback!!
    }

    /// Силуэт-маска (белая с альфой), из которой потом получается цвет иконки.
    private fun buildMask(d: Drawable, silhouette: String, size: Int): Bitmap {
        val base: Drawable = if (d is AdaptiveIconDrawable) {
            if (silhouette == "luma" || silhouette == "tone") {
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
        paint.colorFilter = when (silhouette) {
            "luma" -> lumaFilter(raw)
            "tone" -> toneFilter()
            else -> alphaFilter()
        }
        mc.drawBitmap(raw, 0f, 0f, paint)
        raw.recycle()
        return mask
    }

    /// Белая маска по яркости БЕЗ контраст-рампы: полутона сохраняются, и
    /// окрашенная копия иконки остаётся узнаваемой («Силэт → Оттенки темы»).
    /// Раньше «По яркости» прогоняло luma через контраст (clamp((l−0.15)/0.55)),
    /// и от рисунка оставалась грубая клякса — приложение нельзя было угадать.
    private fun toneFilter(): ColorMatrixColorFilter {
        val m = floatArrayOf(
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0f, 0f, 0f, 0f, 255f,
            0.299f, 0.587f, 0.114f, 0f, 0f
        )
        return ColorMatrixColorFilter(ColorMatrix(m))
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

    /// Форма иконки (и плитки под силуэтом): system/rounded — скруглённый квадрат
    /// 22 %, squircle — суперэллипс (n = 4.5, «яблочная» форма: углы скруглены
    /// заметно сильнее и без прямой линии у боков), circle — овал.
    private fun iconShapePath(shape: String, w: Int, h: Int): Path {
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val minSide = minOf(w, h).toFloat()
        val path = Path()
        when (shape) {
            "circle", "system" -> path.addOval(rect, Path.Direction.CW)
            "squircle" -> return squirclePath(rect)
            else -> path.addRoundRect(rect, minSide * 0.22f, minSide * 0.22f, Path.Direction.CW)
        }
        return path
    }

    /// Суперэллипс |x/a|^n + |y/b|^n = 1. RoundRect(32 %) на глаз почти не
    /// отличался от roundRect(22 %) — владелец видел «форма не поменялась».
    private fun squirclePath(rect: RectF, n: Float = 4.5f): Path {
        val path = Path()
        val cx = rect.centerX()
        val cy = rect.centerY()
        val a = rect.width() / 2f
        val b = rect.height() / 2f
        val steps = 128
        for (i in 0 until steps) {
            val t = 2.0 * Math.PI * i / steps
            val ct = Math.cos(t)
            val st = Math.sin(t)
            val sx = if (ct >= 0) 1.0 else -1.0
            val sy = if (st >= 0) 1.0 else -1.0
            val x = cx + (a * sx * Math.pow(Math.abs(ct), 2.0 / n)).toFloat()
            val y = cy + (b * sy * Math.pow(Math.abs(st), 2.0 / n)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }
}
