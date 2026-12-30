#!/usr/bin/env python3
"""Патч AndroidManifest.xml сгенерированного Tauri-проекта: receiver виджета,
service коллекции и <queries> для списка приложений. Идемпотентно."""
import sys

RECEIVER = """
        <receiver
            android:name=".FolderWidgetProvider"
            android:exported="true"
            android:label="@string/yashik_widget_label">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
                <action android:name="com.vault.yashik.action.REFRESH" />
            </intent-filter>
            <meta-data
                android:name="android.appwidget.provider"
                android:resource="@xml/yashik_widget_info" />
        </receiver>

        <service
            android:name=".FolderWidgetService"
            android:permission="android.permission.BIND_REMOTEVIEWS"
            android:exported="false" />
"""

CLICK_RECEIVER = """
        <receiver
            android:name=".WidgetClickReceiver"
            android:exported="false" />
"""

QUERIES = """
    <queries>
        <intent>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LAUNCHER" />
        </intent>
    </queries>
"""


def main():
    path = sys.argv[1]
    with open(path, "r", encoding="utf-8") as f:
        text = f.read()
    changed = False
    if "WidgetClickReceiver" not in text:
        if "</application>" not in text:
            sys.exit("в манифесте нет </application>: " + path)
        text = text.replace("</application>", CLICK_RECEIVER + "    </application>", 1)
        changed = True
    if "FolderWidgetProvider" not in text:
        if "</application>" not in text:
            sys.exit("в манифесте нет </application>: " + path)
        text = text.replace("</application>", RECEIVER + "    </application>", 1)
        changed = True
    if "android.permission.INTERNET" in text:
        # Приложение работает только локально: данные и виджет не ходят в сеть.
        # Разрешение INTERNET приходит из шаблона Tauri — убираем, чтобы магазины
        # и пользователи видели: доступа в интернет нет.
        lines = text.splitlines(keepends=True)
        text = "".join(l for l in lines if "android.permission.INTERNET" not in l)
        changed = True
    if "<queries>" not in text:
        if "</manifest>" not in text:
            sys.exit("в манифесте нет </manifest>: " + path)
        text = text.replace("</manifest>", QUERIES + "</manifest>", 1)
        changed = True
    if changed:
        with open(path, "w", encoding="utf-8") as f:
            f.write(text)
        print("manifest patched: " + path)
    else:
        print("manifest already patched: " + path)


if __name__ == "__main__":
    main()
