package com.vault.yashik

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.webkit.WebView
import androidx.activity.enableEdgeToEdge

class MainActivity : TauriActivity() {
    private var webViewRef: WebView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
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
