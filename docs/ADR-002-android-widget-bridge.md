# ADR-002: Android-виджет и связь с Tauri-приложением

**Статус:** принято, 30.12.2026.

## Контекст

Android не позволяет рисовать папки на домашнем экране из обычного
приложения: нужен `AppWidgetProvider` с `RemoteViews`. При этом стек
приложения — Tauri 2 + Rust + Vue; логика и настройки живут в Rust, UI во Vue.

## Решение

1. **Единственный контракт — файл `folders.json`** в
   `<app_data_dir>/yashik/folders.json` (`/data/user/0/com.vault.yashik/yashik/folders.json`).
   Rust пишет атомарно (tmp + rename), Kotlin читает при каждом обновлении.
   Формат — camelCase, общий для Rust-модели, Vue и Kotlin-парсера.
2. **Нативный слой — Kotlin в `android/`** (копируется в `gen/android`
   скриптом `scripts/android-sync.sh`):
   - `FolderWidgetProvider` — фон/форма/рамка/имя (рисуются в bitmap для
     точной тени и выравнивания), связывает `RemoteViews` с коллекцией;
   - `FolderWidgetService` — `GridView`-коллекция: сетка с прокруткой,
     клики по приложениям через `PendingIntent`;
   - `IconTinting` — силуэты (`adaptive`/`alpha`/`luma`) и тонировка;
   - `MainActivity` (наследник `TauriActivity`) добавляет `window.YashikNative`.
3. **Мост `window.YashikNative`** (синхронный, JSON-строки):
   `listApps`, `iconDataUrl`, `themeColors`, `refreshWidgets`,
   `setActiveFolder`, `pinWidget`, `listWidgets`, `takeLaunchFolder`.
   На десктопе моста нет — `core/native.js` отдаёт безопасные заглушки,
   интерфейс показывает «только Android».
4. **Привязка виджета к папке:** `SharedPreferences` `yashik_widgets`:
   `w_<widgetId>` → id папки; при отсутствии — `active_folder` (ставится при
   закреплении/выборе), иначе первая папка. `onDeleted` чистит ключ.
5. **Закрепление:** `AppWidgetManager.requestPinAppWidget` (Android 8+);
   если лаунчер не поддерживает — показываем инструкцию добавить вручную.
6. **Обновление:** после сохранения папки Vue зовёт `refreshWidgets()` →
   Kotlin чистит кэш иконок и делает `updateAppWidget` + `notifyAppWidgetViewDataChanged`.

## Почему не Flutter/нативный UI и не «Tauri-плагин»

- Требование стека — Tauri+Rust+Vue; Tauri-плагин с Kotlin-командой добавил
  бы отдельный Gradle-модуль и хрупкую связку версий Tauri, тогда как
  `MainActivity` с `addJavascriptInterface` — проверенный в Vault путь.
- Виджет всё равно обязан быть нативным; держим его максимально тонким:
  без бизнес-логики, только чтение готового JSON и отрисовка.

## Последствия

- Логика (лимиты, HEX, палитра, контраст, сортировка) не дублируется в Kotlin:
  Kotlin нормализует только значения для отрисовки (fallback при кривом HEX).
- Тесты ядра — на хосте (`cargo test`), нативный рендер проверяется на
  устройстве (скриншот + установка виджета).
- `gen/android` остаётся генерируемым: после `tauri android init` запускается
  `scripts/android-sync.sh`.
