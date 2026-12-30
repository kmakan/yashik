//! Хранилище Yashik: один JSON-файл `folders.json` (его же читает Android-виджет).
//!
//! Правила:
//! * запись атомарная (tmp + rename), чтобы виджет никогда не увидел полуфайл;
//! * любое изменение сначала нормализуется (диапазоны, HEX-цвета), потом пишется;
//! * ошибка записи не оставляет «грязное» состояние в памяти — мутации
//!   возвращают ошибку до изменения либо откатывают его.

use std::fs;
use std::io::Write;
use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};

use serde::{Deserialize, Serialize};
use yashik_model::{Catalog, Folder, Settings, ValidationError};
use yashik_theme::normalize_hex;

pub const FILE_NAME: &str = "folders.json";

#[derive(Debug)]
pub enum StoreError {
    Io(std::io::Error),
    Json(serde_json::Error),
    Validation(ValidationError),
    NotFound(String),
}

impl std::fmt::Display for StoreError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            StoreError::Io(e) => write!(f, "файл: {e}"),
            StoreError::Json(e) => write!(f, "JSON: {e}"),
            StoreError::Validation(e) => write!(f, "{e}"),
            StoreError::NotFound(id) => write!(f, "папка {id} не найдена"),
        }
    }
}

impl std::error::Error for StoreError {}

impl From<std::io::Error> for StoreError {
    fn from(e: std::io::Error) -> Self {
        StoreError::Io(e)
    }
}
impl From<serde_json::Error> for StoreError {
    fn from(e: serde_json::Error) -> Self {
        StoreError::Json(e)
    }
}
impl From<ValidationError> for StoreError {
    fn from(e: ValidationError) -> Self {
        StoreError::Validation(e)
    }
}

/// Результат импорта.
#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ImportReport {
    pub folders: usize,
    pub settings: bool,
}

fn now() -> u64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs())
        .unwrap_or(0)
}

fn new_id() -> String {
    uuid::Uuid::new_v4().simple().to_string()
}

/// Нормализовать одно цветовое поле к `#RRGGBB`, при ошибке — значение по умолчанию.
fn fix_color(field: &mut String, fallback: &str) {
    match normalize_hex(field) {
        Ok(v) => *field = v,
        Err(_) => *field = fallback.to_string(),
    }
}

/// Нормализация цветов папки (диапазоны уже нормализовал `Folder::normalize`).
fn fix_folder_colors(folder: &mut Folder) {
    let def_shape = yashik_model::Shape::default();
    fix_color(&mut folder.shape.bg_color, &def_shape.bg_color);
    fix_color(&mut folder.shape.border_color, &def_shape.border_color);

    let def_title = yashik_model::Title::default();
    fix_color(&mut folder.title.color, &def_title.color);

    let def_items = yashik_model::ItemStyle::default();
    fix_color(&mut folder.items.label_color, &def_items.label_color);

    let def_tint = yashik_model::TintSpec::default();
    fix_color(&mut folder.icons.tint.color, &def_tint.color);

    let def_bg = yashik_model::TintBg::default();
    fix_color(&mut folder.icons.tint_bg.color, &def_bg.color);
}

fn fix_settings_colors(settings: &mut Settings) {
    let def_tint = yashik_model::TintSpec::default();
    fix_color(&mut settings.default_tint.color, &def_tint.color);
    let def_bg = yashik_model::TintBg::default();
    fix_color(&mut settings.default_tint_bg.color, &def_bg.color);
}

/// Хранилище каталога папок.
pub struct Store {
    path: PathBuf,
    catalog: Catalog,
}

impl Store {
    /// Открыть (или создать) хранилище по пути. Родительский каталог создаётся.
    pub fn open(path: impl AsRef<Path>) -> Result<Store, StoreError> {
        let path = path.as_ref().to_path_buf();
        if let Some(parent) = path.parent() {
            fs::create_dir_all(parent)?;
        }
        let mut catalog = if path.exists() {
            let text = fs::read_to_string(&path)?;
            if text.trim().is_empty() {
                Catalog::default()
            } else {
                serde_json::from_str::<Catalog>(&text)?
            }
        } else {
            Catalog::default()
        };
        catalog.normalize();
        fix_settings_colors(&mut catalog.settings);
        for f in catalog.folders.iter_mut() {
            fix_folder_colors(f);
        }
        let store = Store { path, catalog };
        // Файл должен существовать сразу: виджет читает его независимо от приложения.
        if !store.path.exists() {
            store.write_to_disk()?;
        }
        Ok(store)
    }

    pub fn path(&self) -> &Path {
        &self.path
    }

    pub fn catalog(&self) -> &Catalog {
        &self.catalog
    }

    fn write_to_disk(&self) -> Result<(), StoreError> {
        let json = serde_json::to_string_pretty(&self.catalog)?;
        let tmp = self.path.with_extension("json.tmp");
        {
            let mut f = fs::File::create(&tmp)?;
            f.write_all(json.as_bytes())?;
            f.sync_all()?;
        }
        fs::rename(&tmp, &self.path)?;
        Ok(())
    }

    fn commit(&mut self, next: Catalog) -> Result<(), StoreError> {
        let prev = std::mem::replace(&mut self.catalog, next);
        match self.write_to_disk() {
            Ok(()) => Ok(()),
            Err(e) => {
                self.catalog = prev;
                Err(e)
            }
        }
    }

    /// Создать папку с настройками по умолчанию и именем.
    pub fn create_folder(&mut self, name: Option<&str>) -> Result<Folder, StoreError> {
        let mut folder = Folder::new_default(match name {
            Some(n) if !n.trim().is_empty() => n.trim(),
            _ => "Новая папка",
        });
        folder.id = new_id();
        let t = now();
        folder.created_at = t;
        folder.updated_at = t;
        folder.icons.tint = self.catalog.settings.default_tint.clone();
        folder.icons.tint_bg = self.catalog.settings.default_tint_bg.clone();
        folder.normalize();
        fix_folder_colors(&mut folder);
        folder.validate()?;
        let mut next = self.catalog.clone();
        next.folders.push(folder.clone());
        self.commit(next)?;
        Ok(folder)
    }

    /// Создать/обновить папку. Пустой id — новая папка; чужой/неизвестный id — ошибка.
    pub fn save_folder(&mut self, mut folder: Folder) -> Result<Folder, StoreError> {
        folder.normalize();
        fix_folder_colors(&mut folder);
        if folder.name.is_empty() {
            folder.name = "Папка".to_string();
        }
        let t = now();
        let mut next = self.catalog.clone();
        if folder.id.is_empty() {
            folder.id = new_id();
            folder.created_at = t;
            folder.updated_at = t;
            folder.validate()?;
            next.folders.push(folder.clone());
        } else {
            let idx = next
                .folders
                .iter()
                .position(|f| f.id == folder.id)
                .ok_or_else(|| StoreError::NotFound(folder.id.clone()))?;
            folder.created_at = next.folders[idx].created_at;
            folder.updated_at = t;
            folder.validate()?;
            next.folders[idx] = folder.clone();
        }
        self.commit(next)?;
        Ok(folder)
    }

    /// Дублировать папку (новый id, имя с « (копия)»).
    pub fn duplicate_folder(&mut self, id: &str) -> Result<Folder, StoreError> {
        let src = self
            .catalog
            .folder(id)
            .cloned()
            .ok_or_else(|| StoreError::NotFound(id.to_string()))?;
        let mut copy = src;
        copy.id = new_id();
        copy.name = format!("{} (копия)", copy.name);
        let t = now();
        copy.created_at = t;
        copy.updated_at = t;
        let mut next = self.catalog.clone();
        next.folders.push(copy.clone());
        self.commit(next)?;
        Ok(copy)
    }

    /// Удалить папку.
    pub fn delete_folder(&mut self, id: &str) -> Result<bool, StoreError> {
        let mut next = self.catalog.clone();
        let before = next.folders.len();
        next.folders.retain(|f| f.id != id);
        if next.folders.len() == before {
            return Ok(false);
        }
        self.commit(next)?;
        Ok(true)
    }

    /// Переставить папки в заданном порядке. Неизвестные id игнорируются,
    /// пропущенные папки добавляются в конец.
    pub fn reorder_folders(&mut self, ids: &[String]) -> Result<(), StoreError> {
        let mut next = self.catalog.clone();
        let mut ordered = Vec::with_capacity(next.folders.len());
        for id in ids {
            if let Some(pos) = next.folders.iter().position(|f| &f.id == id) {
                ordered.push(next.folders.remove(pos));
            }
        }
        ordered.extend(next.folders.drain(..));
        next.folders = ordered;
        self.commit(next)
    }

    /// Обновить глобальные настройки.
    pub fn set_settings(&mut self, mut settings: Settings) -> Result<Settings, StoreError> {
        let mut probe = Catalog {
            version: self.catalog.version,
            settings: settings.clone(),
            folders: Vec::new(),
        };
        probe.normalize();
        fix_settings_colors(&mut probe.settings);
        settings = probe.settings;
        let mut next = self.catalog.clone();
        next.settings = settings.clone();
        self.commit(next)?;
        Ok(settings)
    }

    /// Экспорт каталога в JSON (pretty).
    pub fn export_json(&self) -> Result<String, StoreError> {
        Ok(serde_json::to_string_pretty(&self.catalog)?)
    }

    /// Импорт бэкапа: заменяет каталог целиком после валидации.
    pub fn import_json(&mut self, json: &str) -> Result<ImportReport, StoreError> {
        let mut imported: Catalog = serde_json::from_str(json)?;
        // Пустые id получают новые ДО нормализации: normalize отбрасывает папки без id.
        for f in imported.folders.iter_mut() {
            if f.id.trim().is_empty() {
                f.id = new_id();
            }
        }
        imported.normalize();
        fix_settings_colors(&mut imported.settings);
        for f in imported.folders.iter_mut() {
            fix_folder_colors(f);
            if f.name.is_empty() {
                f.name = "Папка".to_string();
            }
        }
        let report = ImportReport {
            folders: imported.folders.len(),
            settings: true,
        };
        self.commit(imported)?;
        Ok(report)
    }

    /// Сброс к пустому каталогу с настройками по умолчанию.
    pub fn reset(&mut self) -> Result<(), StoreError> {
        let mut fresh = Catalog::default();
        fresh.normalize();
        self.commit(fresh)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use yashik_model::FolderApp;

    fn tmp_store() -> (tempfile::TempDir, Store) {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join("yashik").join(FILE_NAME);
        let store = Store::open(&path).unwrap();
        (dir, store)
    }

    #[test]
    fn open_creates_file_with_default_catalog() {
        let (_dir, store) = tmp_store();
        assert!(store.path().exists());
        let text = fs::read_to_string(store.path()).unwrap();
        let parsed: Catalog = serde_json::from_str(&text).unwrap();
        assert_eq!(parsed.version, 1);
        assert!(parsed.folders.is_empty());
    }

    #[test]
    fn create_and_reopen_keeps_folder() {
        let (dir, mut store) = tmp_store();
        let f = store.create_folder(Some("Игры")).unwrap();
        assert!(!f.id.is_empty());
        assert_eq!(f.name, "Игры");
        assert_eq!(f.icons.tint.mode, "auto");

        let store2 = Store::open(dir.path().join("yashik").join(FILE_NAME)).unwrap();
        assert_eq!(store2.catalog().folders.len(), 1);
        assert_eq!(store2.catalog().folders[0].name, "Игры");
        assert_eq!(store2.catalog().folders[0].icons.tint, f.icons.tint);
    }

    #[test]
    fn create_folder_without_name_gets_default() {
        let (_dir, mut store) = tmp_store();
        let f = store.create_folder(None).unwrap();
        assert_eq!(f.name, "Новая папка");
        let f2 = store.create_folder(Some("   ")).unwrap();
        assert_eq!(f2.name, "Новая папка");
    }

    #[test]
    fn save_new_folder_assigns_id_and_timestamps() {
        let (_dir, mut store) = tmp_store();
        let mut f = Folder::new_default("Работа");
        f.apps.push(FolderApp { package: "org.telegram".into(), activity: "A".into(), label: "Telegram".into() });
        let saved = store.save_folder(f).unwrap();
        assert!(!saved.id.is_empty());
        assert!(saved.created_at > 0);
        assert_eq!(saved.updated_at, saved.created_at);
        assert_eq!(store.catalog().folders.len(), 1);
    }

    #[test]
    fn save_existing_updates_but_keeps_created_at() {
        let (_dir, mut store) = tmp_store();
        let created = store.create_folder(Some("A")).unwrap();
        let mut edit = created.clone();
        edit.name = "B".into();
        let saved = store.save_folder(edit).unwrap();
        assert_eq!(saved.id, created.id);
        assert_eq!(saved.name, "B");
        assert_eq!(saved.created_at, created.created_at);
        assert!(saved.updated_at >= saved.created_at);
        assert_eq!(store.catalog().folders.len(), 1);
    }

    #[test]
    fn save_unknown_id_is_an_error_and_does_not_change_catalog() {
        let (_dir, mut store) = tmp_store();
        let mut f = Folder::new_default("Ghost");
        f.id = "missing".into();
        let err = store.save_folder(f).unwrap_err();
        assert!(matches!(err, StoreError::NotFound(_)));
        assert!(store.catalog().folders.is_empty());
    }

    #[test]
    fn bad_colors_are_replaced_by_defaults() {
        let (_dir, mut store) = tmp_store();
        let mut f = Folder::new_default("Цвет");
        f.shape.bg_color = "not-a-color".into();
        f.title.color = "#12".into();
        f.icons.tint.color = "zzz".into();
        f.icons.tint_bg.color = "".into();
        f.items.label_color = "#abc".into();
        let saved = store.save_folder(f).unwrap();
        assert_eq!(saved.shape.bg_color, yashik_model::Shape::default().bg_color);
        assert_eq!(saved.title.color, yashik_model::Title::default().color);
        assert_eq!(saved.icons.tint.color, yashik_model::TintSpec::default().color);
        assert_eq!(saved.icons.tint_bg.color, yashik_model::TintBg::default().color);
        assert_eq!(saved.items.label_color, "#AABBCC");
    }

    #[test]
    fn create_uses_default_tint_from_settings() {
        let (_dir, mut store) = tmp_store();
        let mut s = store.catalog().settings.clone();
        s.default_tint.mode = "custom".into();
        s.default_tint.color = "#ff8800".into();
        store.set_settings(s).unwrap();
        let f = store.create_folder(Some("X")).unwrap();
        assert_eq!(f.icons.tint.mode, "custom");
        assert_eq!(f.icons.tint.color, "#FF8800");
    }

    #[test]
    fn settings_normalized_and_normalized_colors_persisted() {
        let (_dir, mut store) = tmp_store();
        let mut s = store.catalog().settings.clone();
        s.language = "fr".into();
        s.ui_theme = "neon".into();
        s.default_tint.color = "a6c8ff".into();
        s.default_tint.mode = "bad".into();
        let saved = store.set_settings(s).unwrap();
        assert_eq!(saved.language, "ru");
        assert_eq!(saved.ui_theme, "system");
        assert_eq!(saved.default_tint.color, "#A6C8FF");
        assert_eq!(saved.default_tint.mode, "auto");
    }

    #[test]
    fn duplicate_folder_copies_fields_with_new_id() {
        let (_dir, mut store) = tmp_store();
        let f = store.create_folder(Some("Игры")).unwrap();
        let copy = store.duplicate_folder(&f.id).unwrap();
        assert_ne!(copy.id, f.id);
        assert_eq!(copy.name, "Игры (копия)");
        assert_eq!(copy.layout, f.layout);
        assert_eq!(store.catalog().folders.len(), 2);
        assert!(matches!(store.duplicate_folder("nope").unwrap_err(), StoreError::NotFound(_)));
    }

    #[test]
    fn delete_folder_removes_only_target() {
        let (_dir, mut store) = tmp_store();
        let a = store.create_folder(Some("A")).unwrap();
        let b = store.create_folder(Some("B")).unwrap();
        assert!(store.delete_folder(&a.id).unwrap());
        assert!(!store.delete_folder(&a.id).unwrap());
        assert_eq!(store.catalog().folders.len(), 1);
        assert_eq!(store.catalog().folders[0].id, b.id);
    }

    #[test]
    fn reorder_folders_puts_listed_first_and_keeps_rest() {
        let (_dir, mut store) = tmp_store();
        let a = store.create_folder(Some("A")).unwrap();
        let b = store.create_folder(Some("B")).unwrap();
        let c = store.create_folder(Some("C")).unwrap();
        store
            .reorder_folders(&[c.id.clone(), "unknown".into(), a.id.clone()])
            .unwrap();
        let names: Vec<&str> = store.catalog().folders.iter().map(|f| f.name.as_str()).collect();
        assert_eq!(names, vec!["C", "A", "B"]);
        let _ = b;
    }

    #[test]
    fn export_import_roundtrip_replaces_catalog() {
        let (_dir, mut store) = tmp_store();
        store.create_folder(Some("A")).unwrap();
        store.create_folder(Some("B")).unwrap();
        let backup = store.export_json().unwrap();
        assert!(backup.contains("\"folders\""));

        let (_dir2, mut other) = tmp_store();
        other.create_folder(Some("Old")).unwrap();
        let report = other.import_json(&backup).unwrap();
        assert_eq!(report.folders, 2);
        let names: Vec<&str> = other.catalog().folders.iter().map(|f| f.name.as_str()).collect();
        assert_eq!(names, vec!["A", "B"]);
    }

    #[test]
    fn import_rejects_broken_json_and_keeps_state() {
        let (_dir, mut store) = tmp_store();
        store.create_folder(Some("Keep")).unwrap();
        let err = store.import_json("{ not json").unwrap_err();
        assert!(matches!(err, StoreError::Json(_)));
        assert_eq!(store.catalog().folders.len(), 1);
        assert_eq!(store.catalog().folders[0].name, "Keep");
    }

    #[test]
    fn import_normalizes_and_generates_missing_ids() {
        let (_dir, mut store) = tmp_store();
        let json = r#"{"version":1,"folders":[{"id":"","name":"A","apps":[],"shape":{"bgColor":"oops"}}]}"#;
        let report = store.import_json(json).unwrap();
        assert_eq!(report.folders, 1);
        let f = &store.catalog().folders[0];
        assert!(!f.id.is_empty());
        assert_eq!(f.shape.bg_color, yashik_model::Shape::default().bg_color);
        assert_eq!(f.layout.columns, 3);
    }

    #[test]
    fn reset_clears_folders_but_keeps_valid_defaults() {
        let (_dir, mut store) = tmp_store();
        store.create_folder(Some("A")).unwrap();
        store.reset().unwrap();
        assert!(store.catalog().folders.is_empty());
        assert_eq!(store.catalog().settings.language, "ru");
    }

    #[test]
    fn empty_file_is_tolerated_as_default() {
        let dir = tempfile::tempdir().unwrap();
        let path = dir.path().join(FILE_NAME);
        fs::write(&path, "").unwrap();
        let store = Store::open(&path).unwrap();
        assert!(store.catalog().folders.is_empty());
    }

    #[test]
    fn writes_are_atomic_no_tmp_left_behind() {
        let (dir, mut store) = tmp_store();
        store.create_folder(Some("A")).unwrap();
        let tmp = dir.path().join("yashik").join("folders.json.tmp");
        assert!(!tmp.exists());
        let text = fs::read_to_string(store.path()).unwrap();
        let parsed: Catalog = serde_json::from_str(&text).unwrap();
        assert_eq!(parsed.folders.len(), 1);
    }
}
