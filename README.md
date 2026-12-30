# Ящик (Yashik)

**Папки на главном экране Android с настоящей тонировкой иконок.**
Tauri 2 + Rust + Vue 3 (JS), Android-виджет — нативный Kotlin.

Репозитории: GitHub `https://github.com/kmakan/yashik` · GitVerse `https://gitverse.ru/maksim/yashik`.

Скачать APK: `https://github.com/kmakan/yashik/releases/download/v0.1.0/yashik-0.2.2.apk`
(зеркало: `https://gitverse.ru/maksim/yashik/releases/download/v0.1.0/yashik-0.2.2.apk`).

## Скриншоты

| Редактор папки | Виджет на главном экране |
|---|---|
| ![Редактор папки](docs/screenshots/editor.png) | ![Виджет](docs/screenshots/widget.png) |

Виджет на Motorola Edge 70 Max (Android 17, Material You): акцент темы
применён к иконкам Adobe Scan, AppSend и ARK; у AmneziaWG полноформатный
`foreground`, поэтому сработал фолбэк на оригинальную иконку вместо
сплошного квадрата.

## Зачем

[Folder Widget — Large Folders](https://play.google.com/store/apps/details?id=pub.hanks.appfolderwidget)
умеет красить иконки **только** через слой `monochrome` адаптивной иконки
(Android 13+). У игр, банков, терминалов и многих других приложений этого
слоя нет — они остаются цветными (проверено на телефоне 29.12.2026).
Ящик красит **любую** иконку и даёт три способа выбрать цвет:

- **как в теме** — акцент Material You из системных палитр Android 12+
  (`system_accent1_*`), следует обоям, как системный лаунчер;
- **из палитры** — 18 готовых тонов;
- **свой HEX** — с мгновенной проверкой (3/6 цифр, `#` не обязателен).

Силуэт для тонировки: `adaptive` (monochrome, иначе передний план),
`alpha` (по прозрачности — как fallback лаунчера Moto), `luma` (по яркости,
с авто-инверсией для светлых иконок). Если слой даёт сплошной квадрат
(полноформатный `foreground`), Ящик сам пробует яркость всего значка, а если
и она однородна — показывает оригинальную иконку вместо бессмысленного
квадрата. Под иконкой — прозрачный фон, поверхность темы или свой цвет
с прозрачностью.

## Возможности v0.2.5

**Скины оформления**
- готовые пресеты папки одним нажатием: Material You, Стекло, Минимал, Неон,
  Классика — задают сетку, фон, рамку, заголовок, подписи и цвет иконок,
  не трогая список приложений;
- своё оформление настраивается тонко: сетка, форма, цвета, тени, иконки.

**Папка-виджет**
- сетка: колонки автоматически по ширине виджета (растянули широко — значки
  встают в одну строку, сжали до узкого — в одну колонку; переключатель
  «Колонки по размеру виджета») либо вручную 1–8; до 60 приложений, лишние
  значки прокручиваются внутри виджета;
- размер иконок 28–96 dp, отступы между колонками/рядами, внутренний отступ;
- сортировка: вручную / по имени (А→Я, Я→А);
- форма фона: скруглённый прямоугольник, сквиркл, круг, капсула, без фона;
  радиус, цвет, прозрачность, рамка (толщина/цвет/прозрачность);
- имя папки: показать/скрыть, сверху/снизу, цвет, размер, тень,
  выравнивание (рисуется в bitmap виджета — настройки работают точно);
- подписи приложений: показать/скрыть, цвет, размер, тень;
- иконки: цвет (тема/палитра/HEX/без изменений), силуэт, фон под иконкой,
  форма — раздел «Иконки» → «Форма иконок» (системная, скруглённая, сквиркл,
  круг, как есть), масштаб 40–160%,
  прозрачность.

**Приложение**
- несколько папок, дублирование, перестановка, удаление;
- выбор приложений: поиск по названию/пакету, добавление всех, порядок;
- живой предпросмотр папки (с настоящими иконками на Android);
- вкладка «Виджет»: закрепление папки на главном экране
  (`requestPinAppWidget`), список виджетов, обновление вручную;
- экспорт/импорт всех настроек в JSON, сброс;
- язык интерфейса ru/en, тема system/dark/light;
- клик по имени папки в виджете открывает её редактор;
- клик по иконке запускает приложение через `PendingIntent`-шаблон и
  fill-in intent (работает на Android 12+ и лаунчерах, ругающих
  `setOnClickPendingIntent` в коллекциях);
- смена настроек папки (скин, цвет, форма) применяется к виджету сразу после
  «Сохранить» — без переустановки: data-URI intent-а адаптера обновляется на
  каждую перерисовку, иначе лаунчер переиспользует старый `RemoteViewsAdapter`
  и держит прежние иконки.

**Архитектура** — модульная, см. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md):
фичи в `src/features/*` не импортируют друг друга (гейт
`scripts/module-boundary-gate.mjs`), ядро разделено на крейты
`yashik-model` / `yashik-theme` / `yashik-store`, контракт с Android —
один файл `folders.json` (ADR-001, ADR-002).

Исследование конкурентов и фичсет — [docs/RESEARCH.md](docs/RESEARCH.md).

### Что исправлено в v0.2.5

- **Светлая тема: иконки статус-бара и навигации больше не сливаются с фоном.**
  WebView сообщает нативу выбранную тему (`YashikNative.setLightSystemBars`),
  MainActivity переключает `isAppearanceLightStatusBars`/`NavigationBars` через
  `WindowInsetsControllerCompat`; при теме «Как в системе» слушается
  `prefers-color-scheme`.

### Что исправлено в v0.2.4

- **Шапка приложения больше не уезжает под статус-бар.** Android WebView в
  edge-to-edge не отдаёт `env(safe-area-inset-*)` (возвращает 0), и при
  прокрутке текст оказывался под часами/иконками статус-бара. Теперь
  `MainActivity` отдаёт отступы системных панелей через мост
  (`YashikNative.windowInsets()`), интерфейс пишет их в CSS-переменную
  `--inset-top`, а шапка закреплена (`position: sticky`) с фоном темы и
  `padding-top: calc(14px + var(--inset-top))` — контент прокручивается под
  шапкой и не попадает в зону статус-бара.

### Что исправлено в v0.2.3

- **Ползунок «Строк» убран**: `GridView` в Android не имеет метода `setNumRows`, и при
  значении больше нуля виджет ломался — лаунчер писал «Не удается загрузить виджет»
  (`RemoteViews$ActionException: view: android.widget.GridView doesn't have method:
  setNumRows(int)`). Теперь высота сетки всегда по содержимому, лишние значки
  прокручиваются; поле `layout.rows` в JSON осталось для совместимости и игнорируется.

## Установка

APK в каждом релизе (GitHub Releases / GitVerse Releases):
`yashik-<версия>.apk` (arm64, release, подписан). Установка на телефон —
открыть APK; или `adb install -r yashik-0.2.2.apk`.

После установки:
1. Открыть «Ящик» → «Папки» → «Новая папка» → выбрать приложения и оформить.
2. Вкладка «Виджет» → выбрать папку → «Добавить виджет» → подтвердить на экране.
   Если лаунчер не поддерживает закрепление: долгое нажатие на рабочем столе →
   «Виджеты» → «Ящик».
3. Размер/положение — за угол виджета; содержимое — в редакторе папки.

Приложения-внутри выбираются из списка установленных (запрос
`QUERY_ALL_PACKAGES` не нужен — используется `<queries>` по intent MAIN/LAUNCHER).

## Сборка

Нужны JDK 17, Android SDK (platform 35+, build-tools 35+), NDK 27, Node 20+,
Rust stable.

```bash
npm install
npm run build            # гейты + vite build + ES2018-гейт
cargo test --workspace   # 40 тестов ядра (model/theme/store)

# однократно: keystore для подписи (в git не попадает)
mkdir -p ~/.local/share/yashik
KEYPASS=$(openssl rand -hex 24)
keytool -genkeypair -keystore ~/.local/share/yashik/yashik-release.keystore \
  -alias yashik -keyalg RSA -keysize 4096 -validity 10950 \
  -storepass "$KEYPASS" -keypass "$KEYPASS" \
  -dname "CN=Yashik, OU=Vault, O=Vault, L=Moscow, C=RU"
printf '%s' "$KEYPASS" > ~/.local/share/yashik/keystore-pass.txt
chmod 600 ~/.local/share/yashik/*

npx tauri android init   # генерирует src-tauri/gen/android (в git не хранится)
bash scripts/build-apk.sh  # sync android/ → build → гейт ассетов → ~/Downloads/yashik-<ver>.apk
```

`scripts/android-sync.sh` идемпотентно копирует нативную часть из `android/` в
`gen/android` и патчит манифест (receiver, service, `<queries>`) и
`build.gradle.kts` (подпись из env `YASHIK_KEYSTORE` / `YASHIK_KEYSTORE_PASS`).
После обновления Tauri или повторного `android init` достаточно снова его запустить.

## Тесты и гейты

```bash
npm run test:contract   # node:test + границы модулей + паритет словарей + ES2018
npm run test:rust       # cargo test --workspace
npm test                # всё вместе + сборка фронта
```

## Структура

```
crates/yashik-model   модель каталога, лимиты, нормализация
crates/yashik-theme   HEX, контраст, палитра, resolve_tint
crates/yashik-store   folders.json: атомарная запись, CRUD, импорт/экспорт
src-tauri/            Tauri 2: команды, состояние, конфиг, иконки
src/app/registry.js   единственное место, знающее все фичи
src/features/         folders (включая скины presets.js), tint, widgets, backup, settings
src/core/             api (invoke), native (JS-мост), store (состояние), hex
src/ui/               примитивы и WidgetPreview/TintPicker
android/              Kotlin-виджет, тонировка, JS-мост, layout/xml
scripts/              гейты, sync android, сборка APK
docs/                 RESEARCH, ARCHITECTURE, ADR-001, ADR-002
```

## Ограничения v0.1.0 и планы

- Нет уведомлений-точек (нужен `NotificationListenerService`), шорткатов
  (контакты, закладки, URL, shell) и вложенных папок.
- Виджет — один на папку; привязка хранится в SharedPreferences, при
  добавлении из меню виджетов берётся «активная» папка.
- Неподдерживаемый лаунчер: закрепление из приложения недоступно, только вручную.

Планы v0.3: шорткаты (URL/контакты/закладки) и вложенные папки, уведомления-точки,
вкладка «О виджетах» с отдельным редактором привязок, редактирование скинов.

## Лицензия

MIT.
