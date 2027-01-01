package com.vault.yashik

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// Чтение folders.json (его пишет Rust-ядро: <app_data_dir>/yashik/folders.json)
// и состояние виджетов в SharedPreferences. Только данные, без отрисовки.

data class WidgetApp(val pkg: String, val activity: String, val label: String)

data class WidgetFolder(
    val id: String,
    val name: String,
    val apps: List<WidgetApp>,
    // сетка
    val columns: Int,
    val autoGrid: Boolean,
    val rows: Int,
    val iconSizeDp: Int,
    val gapXDp: Int,
    val gapYDp: Int,
    val paddingDp: Int,
    /// Нижний отступ отдельно; -1 = как `paddingDp`.
    val paddingBottomDp: Int,
    val sort: String,
    val showLabels: Boolean,
    // фон и форма
    val shapeKind: String,
    val radiusDp: Int,
    val bgColor: Int,
    val bgOpacity: Float,
    val borderWidthDp: Int,
    val borderColor: Int,
    val borderOpacity: Float,
    // заголовок
    val titleVisible: Boolean,
    val titlePosition: String,
    val titleColor: Int,
    val titleSizeSp: Float,
    val titleShadow: Boolean,
    val titleAlign: String,
    // подписи приложений
    val labelColor: Int,
    val labelSizeSp: Float,
    val labelShadow: Boolean,
    // иконки
    val tintMode: String,
    val tintColorHex: String,
    val silhouette: String,
    val tintBgKind: String,
    val tintBgColorHex: String,
    val tintBgOpacity: Float,
    val iconShape: String,
    val iconScale: Int,
    val iconOpacity: Float
) {
    fun iconSpec(): IconTinting.Spec = IconTinting.Spec(
        mode = tintMode,
        colorHex = tintColorHex,
        silhouette = silhouette,
        bgKind = tintBgKind,
        bgColorHex = tintBgColorHex,
        bgOpacity = tintBgOpacity,
        shape = iconShape,
        scale = iconScale,
        opacity = iconOpacity
    )
}

object YashikConfig {
    const val DIR = "yashik"
    const val FILE = "folders.json"

    fun configFile(ctx: Context): File = File(File(ctx.applicationInfo.dataDir, DIR), FILE)

    fun readRoot(ctx: Context): JSONObject? {
        return try {
            val f = configFile(ctx)
            if (!f.exists()) null else JSONObject(f.readText())
        } catch (e: Throwable) {
            null
        }
    }

    fun folderById(ctx: Context, folderId: String?): WidgetFolder? {
        if (folderId.isNullOrEmpty()) return null
        val root = readRoot(ctx) ?: return null
        val folders = root.optJSONArray("folders") ?: return null
        for (i in 0 until folders.length()) {
            val obj = folders.optJSONObject(i) ?: continue
            if (obj.optString("id", "") == folderId) return parseFolder(obj)
        }
        return null
    }

    fun firstFolder(ctx: Context): WidgetFolder? {
        val root = readRoot(ctx) ?: return null
        val folders = root.optJSONArray("folders") ?: return null
        if (folders.length() == 0) return null
        val obj = folders.optJSONObject(0) ?: return null
        return parseFolder(obj)
    }

    fun parseFolder(obj: JSONObject): WidgetFolder {
        val layout = obj.optJSONObject("layout") ?: JSONObject()
        val shape = obj.optJSONObject("shape") ?: JSONObject()
        val title = obj.optJSONObject("title") ?: JSONObject()
        val items = obj.optJSONObject("items") ?: JSONObject()
        val icons = obj.optJSONObject("icons") ?: JSONObject()
        val tint = icons.optJSONObject("tint") ?: JSONObject()
        val tintBg = icons.optJSONObject("tintBg") ?: JSONObject()

        val apps = ArrayList<WidgetApp>()
        val appArr = obj.optJSONArray("apps") ?: JSONArray()
        for (i in 0 until appArr.length()) {
            val a = appArr.optJSONObject(i) ?: continue
            val pkg = a.optString("package", "").trim()
            if (pkg.isEmpty()) continue
            apps.add(WidgetApp(pkg, a.optString("activity", "").trim(), a.optString("label", "").trim()))
        }

        return WidgetFolder(
            id = obj.optString("id", ""),
            name = obj.optString("name", "").trim(),
            apps = apps,
            columns = layout.optInt("columns", 3).coerceIn(1, 8),
            autoGrid = layout.optBoolean("autoGrid", true),
            rows = layout.optInt("rows", 0).coerceIn(0, 12),
            iconSizeDp = layout.optInt("iconSize", 48).coerceIn(28, 96),
            gapXDp = layout.optInt("gapX", 8).coerceIn(0, 32),
            gapYDp = layout.optInt("gapY", 8).coerceIn(0, 32),
            paddingDp = layout.optInt("padding", 8).coerceIn(0, 32),
            paddingBottomDp = layout.optInt("paddingBottom", -1).let { if (it < 0) -1 else it.coerceIn(0, 32) },
            sort = layout.optString("sort", "manual"),
            showLabels = layout.optBoolean("showLabels", false),
            shapeKind = shape.optString("kind", "rounded"),
            radiusDp = shape.optInt("radius", 24).coerceIn(0, 64),
            bgColor = YashikColors.parseHex(shape.optString("bgColor", ""), 0xFF273141.toInt()),
            bgOpacity = shape.optDouble("bgOpacity", 0.82).toFloat().coerceIn(0f, 1f),
            borderWidthDp = shape.optInt("borderWidth", 0).coerceIn(0, 8),
            borderColor = YashikColors.parseHex(shape.optString("borderColor", ""), 0xFFFFFFFF.toInt()),
            borderOpacity = shape.optDouble("borderOpacity", 0.2).toFloat().coerceIn(0f, 1f),
            titleVisible = title.optBoolean("visible", true),
            titlePosition = title.optString("position", "top"),
            titleColor = YashikColors.parseHex(title.optString("color", ""), 0xFFFFFFFF.toInt()),
            titleSizeSp = title.optInt("size", 13).coerceIn(8, 28).toFloat(),
            titleShadow = title.optBoolean("shadow", true),
            titleAlign = title.optString("align", "left"),
            labelColor = YashikColors.parseHex(items.optString("labelColor", ""), 0xFFFFFFFF.toInt()),
            labelSizeSp = items.optInt("labelSize", 10).coerceIn(8, 20).toFloat(),
            labelShadow = items.optBoolean("labelShadow", true),
            tintMode = tint.optString("mode", "auto"),
            tintColorHex = tint.optString("color", "#A6C8FF"),
            silhouette = tint.optString("silhouette", "adaptive"),
            tintBgKind = tintBg.optString("kind", "theme"),
            tintBgColorHex = tintBg.optString("color", "#273141"),
            tintBgOpacity = tintBg.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
            iconShape = icons.optString("shape", "system"),
            iconScale = icons.optInt("scale", 100).coerceIn(40, 160),
            iconOpacity = icons.optDouble("opacity", 1.0).toFloat().coerceIn(0.2f, 1f)
        )
    }
}

/// Привязка виджетов к папкам: w_<widgetId> = folderId, active_folder = выбранная в UI папка.
object WidgetPrefs {
    private const val FILE = "yashik_widgets"
    private const val KEY_ACTIVE = "active_folder"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun folderFor(ctx: Context, widgetId: Int): String? {
        val v = prefs(ctx).getString("w_" + widgetId, null)
        return if (v.isNullOrEmpty()) null else v
    }

    fun setFolderFor(ctx: Context, widgetId: Int, folderId: String) {
        prefs(ctx).edit().putString("w_" + widgetId, folderId).apply()
    }

    fun remove(ctx: Context, widgetId: Int) {
        prefs(ctx).edit().remove("w_" + widgetId).apply()
    }

    fun activeFolder(ctx: Context): String? {
        val v = prefs(ctx).getString(KEY_ACTIVE, null)
        return if (v.isNullOrEmpty()) null else v
    }

    fun setActiveFolder(ctx: Context, folderId: String) {
        prefs(ctx).edit().putString(KEY_ACTIVE, folderId).apply()
    }
}
