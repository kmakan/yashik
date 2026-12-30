package com.vault.yashik

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent

// Клик по иконке приложения внутри виджета. На Android 12+ клики в
// коллекциях (GridView) делаются через fill-in intent + общий шаблон
// PendingIntent («Cannot SetOnClickResponse for collection item» иначе),
// поэтому запуск делает этот receiver, а не RemoteViews.setOnClickPendingIntent.
class WidgetClickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pkg = intent.getStringExtra(EXTRA_PKG) ?: return
        if (pkg.isEmpty()) return
        val activity = intent.getStringExtra(EXTRA_ACTIVITY) ?: ""
        var launch: Intent? = null
        if (activity.isNotEmpty()) {
            launch = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(pkg, activity)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
        }
        if (launch == null) {
            launch = try {
                context.packageManager.getLaunchIntentForPackage(pkg)
            } catch (e: Throwable) {
                null
            }
        }
        if (launch == null && activity.isNotEmpty()) {
            launch = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(pkg, activity)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
        if (launch != null) {
            try {
                context.startActivity(launch)
            } catch (e: Throwable) {
                // приложение удалено — молча
            }
        }
    }

    companion object {
        const val ACTION_CLICK = "com.vault.yashik.action.CLICK"
        const val EXTRA_PKG = "pkg"
        const val EXTRA_ACTIVITY = "activity"
    }
}
