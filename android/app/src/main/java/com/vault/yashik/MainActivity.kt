package com.vault.yashik

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.webkit.WebView
import androidx.activity.enableEdgeToEdge
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/// Отступы системных панелей в пикселях. WebView рисует под статус-баром
/// (edge-to-edge), а css env(safe-area-inset-*) в Android WebView не работает,
/// поэтому интерфейс спрашивает отступы у натива через JS-мост.
object ScreenInsets {
    @Volatile var topPx: Int = 0
    @Volatile var bottomPx: Int = 0
    @Volatile var leftPx: Int = 0
    @Volatile var rightPx: Int = 0
}

class MainActivity : TauriActivity() {
    private var webViewRef: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val root = window.decorView
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            ScreenInsets.leftPx = bars.left
            ScreenInsets.topPx = bars.top
            ScreenInsets.rightPx = bars.right
            ScreenInsets.bottomPx = bars.bottom
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    override fun onWebViewCreate(webView: WebView) {
        super.onWebViewCreate(webView)
        webViewRef = webView
        try {
            webView.addJavascriptInterface(NativeBridge(this), "YashikNative")
        } catch (e: Throwable) {
            Log.e("Yashik", "JS bridge failed: " + e.message)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val folderId = intent.getStringExtra(FolderWidgetProvider.EXTRA_FOLDER_ID) ?: ""
        if (folderId.isNotEmpty()) {
            intent.removeExtra(FolderWidgetProvider.EXTRA_FOLDER_ID)
            val wv = webViewRef
            if (wv != null) {
                val safe = folderId.replace("'", "")
                val js = "window.__yashikOpenFolder && window.__yashikOpenFolder('" + safe + "')"
                wv.post { wv.evaluateJavascript(js, null) }
            }
        }
    }

    override fun onDestroy() {
        webViewRef = null
        super.onDestroy()
    }
}
