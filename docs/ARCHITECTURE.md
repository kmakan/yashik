# Архитектура Ящика

Стек: **Tauri 2 + Rust + Vue 3 (JS)** — как во всех наших Android-приложениях.
Android-виджет — нативная часть Kotlin (иначе на Android нельзя: виджет
`AppWidgetProvider` с `RemoteViews` — отдельный от WebView процесс/компонент).

## Слои

```
┌──────────────────────────────────────────────────────────────┐
│ Vue 3 (src/)                                                 │
│  App.vue + app/registry.js ── каркас и вкладки               │
│  features/<name>/ ────────── фичи (независимы)               │
│  core/ ───────────────────── api, native-мост, состояние     │
│  ui/ ─────────────────────── общие примитивы и превью        │
└───────────────▲───────────────────────────┬──────────────────┘
                │ invoke (Tauri commands)   │ window.YashikNative (JS-мост)
┌───────────────┴───────────────────────────▼──────────────────┐
│ Rust                                                         │
│  src-tauri/ ── команды, состояние, пути (тонкий слой)        │
│  crates/yashik-model ── модель, лимиты, нормализация         │
│  crates/yashik-theme ── HEX, контраст, палитра, resolve_tint │
│  crates/yashik-store ── folders.json: атомарная запись, CRUD │
└───────────────┬───────────────────────────▲──────────────────┘
                │ folders.json              │ чтение того же файла
┌───────────────▼───────────────────────────┴──────────────────┐
│ Android (android/ → gen/android, Kotlin)                     │
│  FolderWidgetProvider ── фон/форма/имя (bitmap), RemoteViews │
│  FolderWidgetService ── GridView-коллекция (прокрутка, клики)│
│  IconTinting ── силуэты и тонировка иконок                   │
│  NativeBridge ── список приложений, иконки, тема, pin, sync  │
│  MainActivity ── TauriActivity + JS-мост                     │
└──────────────────────────────────────────────────────────────┘
```

## Правила модульности (проверяются гейтом)

1. **Фичи не импортируют друг друга.** `src/features/<name>/**` может
   импортировать только `vue`, пакеты, свои файлы и общие слои
   `src/core`, `src/ui`, `src/locales`, `src/themes`.
2. Единственное место, знающее все фичи, — `src/app/registry.js`.
3. Фича отдаёт наружу `{ id, order, titleKey, icon, view }`; общение с другими
   фичами — только через общий `ctx` (`provide/inject`): `state`, `api`,
   `native`, `t`, `notify`, действия хранилища. Никаких прямых зависимостей.
4. Общие примитивы (слайдер, сегменты, поле цвета, `TintPicker`,
   `WidgetPreview`) живут в `src/ui/`, а не в одной из фич.
5. Rust-ядро разбито на крейты по ответственности:
   - `yashik-model` — данные и нормализация (без файлов и Android);
   - `yashik-theme` — цвета и правила тонировки;
   - `yashik-store` — файл `folders.json` и операции над каталогом.
   Правила не дублируются в UI: окончательная нормализация — в Rust.
6. **Контракт с Android — один файл** `folders.json` (camelCase), который
   пишет Rust и читает Kotlin. Изменение поля — это изменение модели +
   парсера `YashikConfig.kt` + превью; никакие фичи интерфейса при этом
   не ломаются (у них нет своих копий модели).

Гейты (`npm run build` / `npm run test:contract`):
- `scripts/module-boundary-gate.mjs` — запрет межфичевых импортов;
- `scripts/locale-parity-gate.mjs` — паритет ru/en и существование ключей `t('…')`;
- `scripts/es-target-gate.mjs` — в бандле нет синтаксиса новее ES2018
  (minSdk 24, старый WebView);
- `cargo test --workspace` — 40 тестов модели/темы/хранилища.

## Потоки данных

**Сохранение папки из редактора**
1. Vue правит локальный черновик папки.
2. «Сохранить» → `invoke('save_folder', { folder })`.
3. `yashik-store` нормализует (диапазоны, HEX, дубликаты, сортировку),
   атомарно пишет `folders.json`, возвращает сохранённую папку.
4. `core/store.js` обновляет каталог в памяти, зовёт
   `YashikNative.refreshWidgets()` → Kotlin обновляет все виджеты.

**Отрисовка виджета**
1. `FolderWidgetProvider.updateWidget()` читает `folders.json` и привязку
   `w_<widgetId>` (SharedPreferences), строит `RemoteViews`.
2. Фон/форма/рамка/имя папки рисуются в bitmap (полный контроль над тенью,
   выравниванием, цветом).
3. Сетка приложений — `GridView` через `FolderWidgetService`
   (`RemoteViewsFactory`): иконки тонируются `IconTinting`, клик — `PendingIntent`.
4. Клик по фону/имени → `MainActivity` с `folderId` → JS открывает редактор.

**Цвет иконок**
1. В настройках папки: `mode` = `auto | custom | none`, `color` (HEX),
   `silhouette` = `adaptive | alpha | luma`, `tintBg` = `transparent | theme | custom`.
2. `auto` → Kotlin читает `system_accent1_*`/`system_neutral1_*` (Material You);
   `custom` → HEX из настроек. Rust `resolve_tint` даёт ту же логику для
   предпросмотра в интерфейсе (контраст, фон, CSS).

## Добавление новой фичи (чек-лист)

1. `src/features/<name>/index.js` + `...View.vue`; импортировать только общие слои.
2. Прописать в `src/app/registry.js` (это единственная правка вне папки фичи).
3. Новые ключи — в `src/locales/ru.js` и `en.js` (паритет проверит гейт).
4. Если нужны новые данные — поле в `yashik-model` + нормализация в сторе +
   тест; для виджета — чтение в `YashikConfig.kt`.

## Почему Android-код лежит в `android/`, а не в `gen/android/`

`gen/android` генерируется `npx tauri android init` и в git не хранится.
Наша нативная часть — в `android/` (обычные Kotlin/XML файлы), а
`scripts/android-sync.sh` идемпотентно копирует её в `gen/android` и патчит
`AndroidManifest.xml` (receiver+service+`<queries>`) и `build.gradle.kts`
(подпись из env). После `android init` или обновления Tauri достаточно
запустить `scripts/android-sync.sh` (это же делает `scripts/build-apk.sh`).
