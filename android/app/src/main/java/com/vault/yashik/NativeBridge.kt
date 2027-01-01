package com.vault.yashik

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.webkit.JavascriptInterface
import androidx.core.view.WindowInsetsControllerCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

// JS-мост window.YashikNative. Методы синхронные и возвращают JSON-строки:
// список приложений, иконки, цвета темы, закрепление и обновление виджетов.
class NativeBridge(private val activity: Activity) {
    private val ctx: Context get() = activity.applicationContext
    private val iconCache = ConcurrentHashMap<String, String>()
    private val main = Handler(Looper.getMainLooper())

    private data class Item(val pkg: String, val activity: String, val label: String)

    @JavascriptInterface
    fun setLightSystemBars(light: Boolean) {
        main.post {
            try {
                val w = activity.window ?: return@post
                val c = WindowInsetsControllerCompat(w, w.decorView)
                c.isAppearanceLightStatusBars = light
                c.isAppearanceLightNavigationBars = light
            } catch (e: Throwable) {
                // не критично: панели просто останутся системного цвета
            }
        }
    }

    @JavascriptInterface
    fun windowInsets(): String {
        val d = ctx.resources.displayMetrics.density
        val o = JSONObject()
        o.put("top", ScreenInsets.topPx / d)
        o.put("bottom", ScreenInsets.bottomPx / d)
        o.put("left", ScreenInsets.leftPx / d)
        o.put("right", ScreenInsets.rightPx / d)
        return o.toString()
    }

    @JavascriptInterface
    fun listApps(): String {
        val pm = ctx.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(launcher, 0)
        val seen = HashSet<String>()
        val items = ArrayList<Item>()
        for (ri in resolved) {
            val pkg = ri.activityInfo.packageName
            if (pkg == ctx.packageName) continue
            val act = ri.activityInfo.name
            if (!seen.add(pkg + "/" + act)) continue
            val label = try {
                ri.loadLabel(pm).toString()
            } catch (e: Throwable) {
                pkg
            }
            items.add(Item(pkg, act, label))
        }
        items.sortBy { it.label.lowercase() }
        val arr = JSONArray()
        for (item in items) {
            val o = JSONObject()
            o.put("package", item.pkg)
            o.put("activity", item.activity)
            o.put("label", item.label)
            arr.put(o)
        }
        return arr.toString()
    }

    @JavascriptInterface
    fun iconDataUrl(pkg: String, activityName: String, sizePx: Int): String {
        val size = sizePx.coerceIn(24, 256)
        val key = pkg + "/" + activityName + "/" + size
        val cached = iconCache[key]
        if (cached != null) return cached
        val drawable = IconTinting.loadIcon(ctx, pkg, activityName) ?: return ""
        return try {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            val bos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
            val url = "data:image/png;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
            bmp.recycle()
            if (iconCache.size > 300) iconCache.clear()
            iconCache[key] = url
            url
        } catch (e: Throwable) {
            ""
        }
    }

    @JavascriptInterface
    fun silhouetteDataUrl(pkg: String, activityName: String, sizePx: Int, silhouette: String): String {
        val size = sizePx.coerceIn(24, 256)
        val key = "sil|" + pkg + "/" + activityName + "/" + size + "/" + silhouette
        val cached = iconCache[key]
        if (cached != null) return cached
        if (IconTinting.loadIcon(ctx, pkg, activityName) == null) return ""
        val bmp = IconTinting.maskBitmap(ctx, pkg, activityName, silhouette, size) ?: return ""
        return try {
            val bos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
            bmp.recycle()
            val url = "data:image/png;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
            if (iconCache.size > 400) iconCache.clear()
            iconCache[key] = url
            url
        } catch (e: Throwable) {
            ""
        }
    }

    @JavascriptInterface
    fun themeColors(): String {
        val o = JSONObject()
        o.put("accent", YashikColors.toHex(YashikColors.themeAccent(ctx)))
        o.put("surface", YashikColors.toHex(YashikColors.themeSurface(ctx)))
        o.put("isNight", YashikColors.isNight(ctx))
        o.put("available", Build.VERSION.SDK_INT >= 31)
        return o.toString()
    }

    @JavascriptInterface
    fun refreshWidgets() {
        main.post {
            try {
                IconTinting.clearCache()
                FolderWidgetProvider.updateAll(ctx)
            } catch (e: Throwable) {
                // виджет не добавлен — не ошибка
            }
        }
    }

    @JavascriptInterface
    fun setActiveFolder(folderId: String) {
        WidgetPrefs.setActiveFolder(ctx, folderId)
    }

    @JavascriptInterface
    fun pinWidget(folderId: String): String {
        val o = JSONObject()
        var requested = false
        var supported = false
        try {
            val mgr = AppWidgetManager.getInstance(ctx)
            supported = mgr.isRequestPinAppWidgetSupported
            if (supported) {
                if (folderId.isNotEmpty()) WidgetPrefs.setActiveFolder(ctx, folderId)
                val provider = ComponentName(ctx, FolderWidgetProvider::class.java)
                requested = mgr.requestPinAppWidget(provider, null, null)
            }
        } catch (e: Throwable) {
            o.put("error", e.message ?: "pin failed")
        }
        o.put("supported", supported)
        o.put("requested", requested)
        return o.toString()
    }

    @JavascriptInterface
    fun listWidgets(): String {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, FolderWidgetProvider::class.java))
        val arr = JSONArray()
        for (id in ids) {
            val o = JSONObject()
            o.put("widgetId", id)
            o.put("folderId", WidgetPrefs.folderFor(ctx, id) ?: "")
            arr.put(o)
        }
        return arr.toString()
    }

    @JavascriptInterface
    fun takeLaunchFolder(): String {
        // 1) из intent (холодный старт по клику в виджете)
        val intent = activity.intent
        if (intent != null) {
            val id = intent.getStringExtra(FolderWidgetProvider.EXTRA_FOLDER_ID) ?: ""
            if (id.isNotEmpty()) {
                intent.removeExtra(FolderWidgetProvider.EXTRA_FOLDER_ID)
                MainActivity.pendingScreen = intent.getBooleanExtra(FolderWidgetProvider.EXTRA_OPEN_SCREEN, false)
                intent.removeExtra(FolderWidgetProvider.EXTRA_OPEN_SCREEN)
                return id
            }
        }
        // 2) отложенный onNewIntent, пришедший до готовности WebView
        val pending = MainActivity.pendingFolderId
        if (pending.isNotEmpty()) {
            MainActivity.pendingFolderId = ""
            return pending
        }
        return ""
    }

    /// true — открыть полноэкранную папку (тап по пустому месту виджета),
    /// false — обычный редактор (кнопка «Редактировать» / вкладка «Папки»).
    @JavascriptInterface
    fun takeLaunchScreen(): Boolean {
        val screen = MainActivity.pendingScreen
        MainActivity.pendingScreen = false
        return screen
    }

    /// Запуск приложения из полноэкранной папки (тот же путь, что у клика по
    /// иконке в виджете).
    @JavascriptInterface
    fun launchApp(pkg: String, activityName: String) {
        main.post {
            try {
                var launch: Intent? = null
                if (activityName.isNotEmpty()) {
                    launch = Intent(Intent.ACTION_MAIN).apply {
                        addCategory(Intent.CATEGORY_LAUNCHER)
                        component = ComponentName(pkg, activityName)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                    }
                }
                if (launch == null) {
                    launch = ctx.packageManager.getLaunchIntentForPackage(pkg)
                }
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(launch)
                }
            } catch (e: Throwable) {
                // приложение удалено — молча
            }
        }
    }
}
