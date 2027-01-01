//! Модель конфигурации папок Yashik.
//!
//! Здесь ТОЛЬКО данные и правила их нормализации. Никаких файлов, Tauri или
//! Android API: этот крейт компилируется и тестируется на хосте и переиспользуется
//! и в приложении, и в будущих инструментах (экспорт, миграции).
//!
//! Все поля сериализуются в camelCase, потому что тот же JSON читает нативная
//! Android-часть (виджет) и Vue-интерфейс.

use std::fmt;

pub const SCHEMA_VERSION: u32 = 1;

/// Пределы числовых настроек. Один источник правды для UI и нормализации:
/// Rust-ядро отбрасывает значения вне диапазона, а не падает.
pub mod limits {
    pub const COLUMNS_MIN: u32 = 1;
    pub const COLUMNS_MAX: u32 = 8;
    pub const ROWS_MAX: u32 = 12;
    pub const ICON_SIZE_MIN: u32 = 28;
    pub const ICON_SIZE_MAX: u32 = 96;
    pub const GAP_MIN: u32 = 0;
    pub const GAP_MAX: u32 = 32;
    pub const PADDING_MAX: u32 = 32;
    pub const RADIUS_MAX: u32 = 64;
    pub const BORDER_MAX: u32 = 8;
    pub const TITLE_SIZE_MIN: u32 = 8;
    pub const TITLE_SIZE_MAX: u32 = 28;
    pub const LABEL_SIZE_MIN: u32 = 8;
    pub const LABEL_SIZE_MAX: u32 = 20;
    pub const ICON_SCALE_MIN: u32 = 40;
    pub const ICON_SCALE_MAX: u32 = 160;
    pub const MAX_APPS_PER_FOLDER: usize = 60;
}

/// Полная конфигурация приложения (один файл `folders.json`).
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Catalog {
    pub version: u32,
    pub settings: Settings,
    pub folders: Vec<Folder>,
}

impl Default for Catalog {
    fn default() -> Self {
        Catalog {
            version: SCHEMA_VERSION,
            settings: Settings::default(),
            folders: Vec::new(),
        }
    }
}

/// Глобальные настройки приложения.
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Settings {
    /// `ru` | `en`
    pub language: String,
    /// `system` | `dark` | `light`
    pub ui_theme: String,
    /// Цвет иконок по умолчанию для новых папок.
    pub default_tint: TintSpec,
    /// Фон под тонированными иконками по умолчанию.
    pub default_tint_bg: TintBg,
    /// Автоматически чистить кэш иконок виджета при сохранении папки.
    pub refresh_widgets_on_save: bool,
}

impl Default for Settings {
    fn default() -> Self {
        Settings {
            language: "ru".into(),
            ui_theme: "system".into(),
            default_tint: TintSpec::default(),
            default_tint_bg: TintBg::default(),
            refresh_widgets_on_save: true,
        }
    }
}

/// Описание цвета иконок: автоматически из темы, свой цвет (палитра/HEX), без изменений.
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct TintSpec {
    /// `auto` (акцент системы), `custom` (поле `color`), `none`
    pub mode: String,
    /// HEX цвета при `custom`: `#A6C8FF` (допускается ввод без `#` и `#RGB`).
    pub color: String,
    /// Откуда брать силуэт: `adaptive` (monochrome/foreground adaptive-иконки,
    /// иначе альфа), `alpha`, `luma` (по яркости — для иконок с плотным фоном).
    pub silhouette: String,
}

impl Default for TintSpec {
    fn default() -> Self {
        TintSpec {
            mode: "auto".into(),
            color: "#A6C8FF".into(),
            silhouette: "adaptive".into(),
        }
    }
}

/// Фон под тонированной иконкой.
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct TintBg {
    /// `transparent` | `theme` (поверхность темы) | `custom`
    pub kind: String,
    pub color: String,
    /// 0.0..=1.0
    pub opacity: f32,
}

impl Default for TintBg {
    fn default() -> Self {
        TintBg {
            kind: "theme".into(),
            color: "#273141".into(),
            opacity: 1.0,
        }
    }
}

/// Папка: приложения + оформление.
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Folder {
    pub id: String,
    pub name: String,
    pub apps: Vec<FolderApp>,
    pub layout: Layout,
    pub shape: Shape,
    pub title: Title,
    pub items: ItemStyle,
    pub icons: IconStyle,
    pub created_at: u64,
    pub updated_at: u64,
}

impl Default for Folder {
    fn default() -> Self {
        Folder {
            id: String::new(),
            name: String::new(),
            apps: Vec::new(),
            layout: Layout::default(),
            shape: Shape::default(),
            title: Title::default(),
            items: ItemStyle::default(),
            icons: IconStyle::default(),
            created_at: 0,
            updated_at: 0,
        }
    }
}

/// Приложение внутри папки (или ярлык другого типа в будущем).
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct FolderApp {
    pub package: String,
    pub activity: String,
    #[serde(default)]
    pub label: String,
}

impl Default for FolderApp {
    fn default() -> Self {
        FolderApp {
            package: String::new(),
            activity: String::new(),
            label: String::new(),
        }
    }
}

/// Сетка и подписи иконок внутри папки.
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Layout {
    /// Число колонок при ручной сетке (`auto_grid = false`).
    pub columns: u32,
    /// Колонки считаются по ширине виджета (растянули широко — значки в одну
    /// строку, сжали — в одну колонку). При true `columns` не используется.
    pub auto_grid: bool,
    /// 0 = высота под содержимое (прокрутка).
    pub rows: u32,
    pub icon_size: u32,
    pub gap_x: u32,
    pub gap_y: u32,
    /// Внутренний отступ содержимого от края фона.
    pub padding: u32,
    /// Нижний отступ отдельно (0..32); `None` = как `padding`.
    #[serde(skip_serializing_if = "Option::is_none")]
    pub padding_bottom: Option<u32>,
    /// `manual` | `name` | `nameDesc`
    pub sort: String,
    /// Показывать подписи приложений под иконками.
    pub show_labels: bool,
}

impl Default for Layout {
    fn default() -> Self {
        Layout {
            columns: 3,
            auto_grid: true,
            rows: 0,
            icon_size: 48,
            gap_x: 8,
            gap_y: 8,
            padding: 8,
            padding_bottom: None,
            sort: "manual".into(),
            show_labels: false,
        }
    }
}

/// Форма и фон виджета.
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Shape {
    /// `rounded` | `squircle` | `circle` | `pill` | `pin` | `none`
    pub kind: String,
    pub radius: u32,
    pub bg_color: String,
    pub bg_opacity: f32,
    pub border_width: u32,
    pub border_color: String,
    pub border_opacity: f32,
}

impl Default for Shape {
    fn default() -> Self {
        Shape {
            kind: "rounded".into(),
            radius: 24,
            bg_color: "#273141".into(),
            bg_opacity: 0.82,
            border_width: 0,
            border_color: "#FFFFFF".into(),
            border_opacity: 0.2,
        }
    }
}

/// Заголовок папки (имя внутри виджета).
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Title {
    pub visible: bool,
    /// `top` | `bottom`
    pub position: String,
    pub color: String,
    pub size: u32,
    pub shadow: bool,
    /// `left` | `center` | `right`
    pub align: String,
}

impl Default for Title {
    fn default() -> Self {
        Title {
            visible: true,
            position: "top".into(),
            color: "#FFFFFF".into(),
            size: 13,
            shadow: true,
            align: "left".into(),
        }
    }
}

/// Подписи приложений под иконками.
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct ItemStyle {
    pub label_color: String,
    pub label_size: u32,
    pub label_shadow: bool,
}

impl Default for ItemStyle {
    fn default() -> Self {
        ItemStyle {
            label_color: "#FFFFFF".into(),
            label_size: 10,
            label_shadow: true,
        }
    }
}

/// Оформление иконок приложений.
#[derive(Debug, Clone, PartialEq, serde::Serialize, serde::Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct IconStyle {
    pub tint: TintSpec,
    pub tint_bg: TintBg,
    /// `system` | `rounded` | `squircle` | `circle` | `original`
    pub shape: String,
    /// Масштаб иконки в процентах (40..160).
    pub scale: u32,
    /// Прозрачность иконки (0.2..1.0).
    pub opacity: f32,
}

impl Default for IconStyle {
    fn default() -> Self {
        IconStyle {
            tint: TintSpec::default(),
            tint_bg: TintBg::default(),
            shape: "system".into(),
            scale: 100,
            opacity: 1.0,
        }
    }
}

/// Ошибка валидации папки/каталога.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ValidationError {
    EmptyName,
    EmptyId,
    TooManyApps(usize),
    DuplicateId(String),
}

impl fmt::Display for ValidationError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            ValidationError::EmptyName => write!(f, "у папки должно быть имя"),
            ValidationError::EmptyId => write!(f, "у папки должен быть id"),
            ValidationError::TooManyApps(n) => {
                write!(f, "в папке {n} приложений, максимум {}", limits::MAX_APPS_PER_FOLDER)
            }
            ValidationError::DuplicateId(id) => write!(f, "папка с id {id} уже есть"),
        }
    }
}

impl std::error::Error for ValidationError {}

fn clamp(v: u32, lo: u32, hi: u32) -> u32 {
    v.max(lo).min(hi)
}

fn clamp01(v: f32) -> f32 {
    if v.is_nan() {
        0.0
    } else {
        v.max(0.0).min(1.0)
    }
}

fn pick(v: &str, allowed: &[&str], fallback: &str) -> String {
    if allowed.contains(&v) {
        v.to_string()
    } else {
        fallback.to_string()
    }
}

impl TintSpec {
    /// Нормализует перечисления и режим.
    pub fn normalize(&mut self) {
        self.mode = pick(&self.mode, &["auto", "custom", "none"], "auto");
        self.silhouette = pick(&self.silhouette, &["tone", "adaptive", "alpha", "luma"], "adaptive");
        self.color = self.color.trim().to_string();
        if self.color.is_empty() {
            self.color = TintSpec::default().color;
        }
    }
}

impl TintBg {
    pub fn normalize(&mut self) {
        self.kind = pick(&self.kind, &["transparent", "theme", "custom"], "theme");
        self.color = self.color.trim().to_string();
        if self.color.is_empty() {
            self.color = TintBg::default().color;
        }
        self.opacity = clamp01(self.opacity);
    }
}

impl Layout {
    pub fn normalize(&mut self) {
        self.columns = clamp(self.columns, limits::COLUMNS_MIN, limits::COLUMNS_MAX);
        self.rows = clamp(self.rows, 0, limits::ROWS_MAX);
        self.icon_size = clamp(self.icon_size, limits::ICON_SIZE_MIN, limits::ICON_SIZE_MAX);
        self.gap_x = clamp(self.gap_x, limits::GAP_MIN, limits::GAP_MAX);
        self.gap_y = clamp(self.gap_y, limits::GAP_MIN, limits::GAP_MAX);
        self.padding = clamp(self.padding, 0, limits::PADDING_MAX);
        if let Some(pb) = self.padding_bottom {
            self.padding_bottom = Some(clamp(pb, 0, limits::PADDING_MAX));
        }
        self.sort = pick(&self.sort, &["manual", "name", "nameDesc"], "manual");
    }
}

impl Shape {
    pub fn normalize(&mut self) {
        self.kind = pick(
            &self.kind,
            &["rounded", "squircle", "circle", "pill", "pin", "none"],
            "rounded",
        );
        self.radius = clamp(self.radius, 0, limits::RADIUS_MAX);
        self.border_width = clamp(self.border_width, 0, limits::BORDER_MAX);
        self.bg_opacity = clamp01(self.bg_opacity);
        self.border_opacity = clamp01(self.border_opacity);
    }
}

impl Title {
    pub fn normalize(&mut self) {
        self.position = pick(&self.position, &["top", "bottom"], "top");
        self.align = pick(&self.align, &["left", "center", "right"], "left");
        self.size = clamp(self.size, limits::TITLE_SIZE_MIN, limits::TITLE_SIZE_MAX);
    }
}

impl ItemStyle {
    pub fn normalize(&mut self) {
        self.label_size = clamp(
            self.label_size,
            limits::LABEL_SIZE_MIN,
            limits::LABEL_SIZE_MAX,
        );
    }
}

impl IconStyle {
    pub fn normalize(&mut self) {
        self.tint.normalize();
        self.tint_bg.normalize();
        self.shape = pick(
            &self.shape,
            &["system", "rounded", "squircle", "circle", "original"],
            "system",
        );
        self.scale = clamp(self.scale, limits::ICON_SCALE_MIN, limits::ICON_SCALE_MAX);
        self.opacity = self.opacity.clamp(0.2, 1.0);
    }
}

impl Folder {
    /// Создаёт папку с настройками по умолчанию. `id` присваивает хранилище.
    pub fn new_default(name: impl Into<String>) -> Folder {
        Folder {
            name: name.into(),
            ..Folder::default()
        }
    }

    /// Нормализует числовые диапазоны и перечисления, чистит список приложений
    /// (дубликаты, пустые package, превышение лимита).
    pub fn normalize(&mut self) {
        self.name = self.name.trim().to_string();
        let mut seen = std::collections::HashSet::new();
        let mut apps = Vec::with_capacity(self.apps.len());
        for mut app in self.apps.drain(..) {
            app.package = app.package.trim().to_string();
            app.activity = app.activity.trim().to_string();
            app.label = app.label.trim().to_string();
            if app.package.is_empty() {
                continue;
            }
            let key = format!("{}/{}", app.package, app.activity);
            if seen.insert(key) {
                apps.push(app);
            }
            if apps.len() >= limits::MAX_APPS_PER_FOLDER {
                break;
            }
        }
        self.apps = apps;
        if self.layout.sort == "name" || self.layout.sort == "nameDesc" {
            let desc = self.layout.sort == "nameDesc";
            self.apps.sort_by(|a, b| {
                let ka = a.label.to_lowercase();
                let kb = b.label.to_lowercase();
                if desc {
                    kb.cmp(&ka)
                } else {
                    ka.cmp(&kb)
                }
            });
        }
        self.layout.normalize();
        self.shape.normalize();
        self.title.normalize();
        self.items.normalize();
        self.icons.normalize();
    }

    /// Проверка после нормализации. Цвета проверяет слой темы/хранилища.
    pub fn validate(&self) -> Result<(), ValidationError> {
        if self.id.trim().is_empty() {
            return Err(ValidationError::EmptyId);
        }
        if self.name.is_empty() {
            return Err(ValidationError::EmptyName);
        }
        if self.apps.len() > limits::MAX_APPS_PER_FOLDER {
            return Err(ValidationError::TooManyApps(self.apps.len()));
        }
        Ok(())
    }
}

impl Catalog {
    pub fn normalize(&mut self) {
        self.version = SCHEMA_VERSION;
        self.settings.language = pick(&self.settings.language, &["ru", "en"], "ru");
        self.settings.ui_theme = pick(&self.settings.ui_theme, &["system", "dark", "light"], "system");
        self.settings.default_tint.normalize();
        self.settings.default_tint_bg.normalize();
        let mut seen = std::collections::HashSet::new();
        for f in self.folders.iter_mut() {
            f.normalize();
        }
        self.folders.retain(|f| !f.id.is_empty() && seen.insert(f.id.clone()));
    }

    pub fn folder(&self, id: &str) -> Option<&Folder> {
        self.folders.iter().find(|f| f.id == id)
    }

    pub fn folder_mut(&mut self, id: &str) -> Option<&mut Folder> {
        self.folders.iter_mut().find(|f| f.id == id)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn defaults_are_valid_json_and_roundtrip() {
        let c = Catalog::default();
        let text = serde_json::to_string(&c).unwrap();
        assert!(text.contains("\"schemaVersion\"") == false);
        assert!(text.contains("\"version\":1"));
        let back: Catalog = serde_json::from_str(&text).unwrap();
        assert_eq!(c, back);
    }

    #[test]
    fn camel_case_field_names_for_android_and_vue() {
        let f = Folder::new_default("Игры");
        let v = serde_json::to_value(&f).unwrap();
        let layout = &v["layout"];
        assert!(layout.get("iconSize").is_some());
        assert!(layout.get("gapX").is_some());
        assert!(layout.get("autoGrid").is_some());
        assert!(v["icons"]["tint"]["mode"] == "auto");
        assert!(v["icons"]["tintBg"]["kind"] == "theme");
        assert!(v["title"]["visible"] == true);
    }

    #[test]
    fn missing_fields_get_defaults_on_load() {
        let old = r#"{"version":1,"folders":[{"id":"a","name":"A","apps":[{"package":"p"}]}]}"#;
        let mut c: Catalog = serde_json::from_str(old).unwrap();
        c.normalize();
        let f = &c.folders[0];
        assert_eq!(f.layout.columns, 3);
        assert!(f.layout.auto_grid);
        assert_eq!(f.shape.kind, "rounded");
        assert_eq!(f.icons.tint.mode, "auto");
        assert_eq!(f.apps[0].label, "");
    }

    #[test]
    fn out_of_range_values_are_clamped_not_rejected() {
        let mut f = Folder::new_default("x");
        f.layout.columns = 999;
        f.layout.icon_size = 1;
        f.layout.gap_x = 1000;
        f.shape.bg_opacity = 7.5;
        f.title.size = 0;
        f.icons.scale = 10000;
        f.icons.opacity = -1.0;
        f.icons.tint.mode = "weird".into();
        f.icons.shape = "star".into();
        f.normalize();
        assert_eq!(f.layout.columns, limits::COLUMNS_MAX);
        assert_eq!(f.layout.icon_size, limits::ICON_SIZE_MIN);
        assert_eq!(f.layout.gap_x, limits::GAP_MAX);
        assert_eq!(f.shape.bg_opacity, 1.0);
        assert_eq!(f.title.size, limits::TITLE_SIZE_MIN);
        assert_eq!(f.icons.scale, limits::ICON_SCALE_MAX);
        assert_eq!(f.icons.opacity, 0.2);
        assert_eq!(f.icons.tint.mode, "auto");
        assert_eq!(f.icons.shape, "system");
    }

    #[test]
    fn apps_are_deduped_and_empty_packages_dropped() {
        let mut f = Folder::new_default("x");
        f.apps = vec![
            FolderApp { package: "a".into(), activity: "A".into(), label: "A".into() },
            FolderApp { package: "a".into(), activity: "A".into(), label: "A2".into() },
            FolderApp { package: "  ".into(), activity: "B".into(), label: "B".into() },
            FolderApp { package: "b".into(), activity: "B".into(), label: "B".into() },
        ];
        f.normalize();
        assert_eq!(f.apps.len(), 2);
        assert_eq!(f.apps[0].label, "A");
    }

    #[test]
    fn sort_by_name_is_applied_on_normalize() {
        let mut f = Folder::new_default("x");
        f.layout.sort = "name".into();
        f.apps = vec![
            FolderApp { package: "z".into(), activity: "Z".into(), label: "Яблоко".into() },
            FolderApp { package: "a".into(), activity: "A".into(), label: "Арбуз".into() },
            FolderApp { package: "b".into(), activity: "B".into(), label: "Банан".into() },
        ];
        f.normalize();
        let labels: Vec<&str> = f.apps.iter().map(|a| a.label.as_str()).collect();
        assert_eq!(labels, vec!["Арбуз", "Банан", "Яблоко"]);
        f.layout.sort = "nameDesc".into();
        f.normalize();
        let labels: Vec<&str> = f.apps.iter().map(|a| a.label.as_str()).collect();
        assert_eq!(labels, vec!["Яблоко", "Банан", "Арбуз"]);
    }

    #[test]
    fn apps_are_truncated_to_limit() {
        let mut f = Folder::new_default("x");
        for i in 0..(limits::MAX_APPS_PER_FOLDER + 15) {
            f.apps.push(FolderApp {
                package: format!("p{i}"),
                activity: format!("A{i}"),
                label: String::new(),
            });
        }
        f.normalize();
        assert_eq!(f.apps.len(), limits::MAX_APPS_PER_FOLDER);
    }

    #[test]
    fn validate_requires_id_and_name() {
        let mut f = Folder::new_default("x");
        assert_eq!(f.validate(), Err(ValidationError::EmptyId));
        f.id = "1".into();
        f.name = "  ".into();
        f.normalize();
        assert_eq!(f.validate(), Err(ValidationError::EmptyName));
        f.name = "Игры".into();
        assert_eq!(f.validate(), Ok(()));
    }

    #[test]
    fn catalog_drops_duplicate_folder_ids() {
        let mut c = Catalog::default();
        let mut a = Folder::new_default("A");
        a.id = "same".into();
        let mut b = Folder::new_default("B");
        b.id = "same".into();
        let mut empty = Folder::default();
        empty.name = "no id".into();
        c.folders = vec![a, b, empty];
        c.normalize();
        assert_eq!(c.folders.len(), 1);
        assert_eq!(c.folders[0].name, "A");
    }
}
