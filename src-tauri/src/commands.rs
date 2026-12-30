//! Tauri-команды для Vue-интерфейса. Тонкий слой: валидация и правила
//! живут в крейтах ядра, здесь только доступ к состоянию и сериализация.

use serde::Serialize;
use tauri::State;
use yashik_model::{Catalog, Folder, Settings, TintBg, TintSpec};
use yashik_store::ImportReport;
use yashik_theme::{PaletteColor, ResolvedTint};

use crate::AppState;

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Bootstrap {
    pub catalog: Catalog,
    pub palette: Vec<PaletteColor>,
    pub store_path: String,
    pub version: String,
    pub platform: String,
}

fn lock<'a>(state: &'a State<'_, AppState>) -> Result<std::sync::MutexGuard<'a, yashik_store::Store>, String> {
    state
        .store
        .lock()
        .map_err(|_| "хранилище занято (ошибка предыдущей операции)".to_string())
}

/// Начальное состояние: каталог, палитра, путь к файлу, версия, платформа.
#[tauri::command]
pub fn bootstrap(state: State<'_, AppState>) -> Result<Bootstrap, String> {
    let store = lock(&state)?;
    Ok(Bootstrap {
        catalog: store.catalog().clone(),
        palette: yashik_theme::palette(),
        store_path: store.path().display().to_string(),
        version: env!("CARGO_PKG_VERSION").to_string(),
        platform: std::env::consts::OS.to_string(),
    })
}

#[tauri::command]
pub fn create_folder(state: State<'_, AppState>, name: Option<String>) -> Result<Folder, String> {
    lock(&state)?
        .create_folder(name.as_deref())
        .map_err(|e| e.to_string())
}

#[tauri::command]
pub fn save_folder(state: State<'_, AppState>, folder: Folder) -> Result<Folder, String> {
    lock(&state)?.save_folder(folder).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn delete_folder(state: State<'_, AppState>, id: String) -> Result<bool, String> {
    lock(&state)?.delete_folder(&id).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn duplicate_folder(state: State<'_, AppState>, id: String) -> Result<Folder, String> {
    lock(&state)?.duplicate_folder(&id).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn reorder_folders(state: State<'_, AppState>, ids: Vec<String>) -> Result<(), String> {
    lock(&state)?.reorder_folders(&ids).map_err(|e| e.to_string())
}

#[tauri::command]
pub fn save_settings(state: State<'_, AppState>, settings: Settings) -> Result<Settings, String> {
    lock(&state)?
        .set_settings(settings)
        .map_err(|e| e.to_string())
}

#[tauri::command]
pub fn export_data(state: State<'_, AppState>) -> Result<String, String> {
    lock(&state)?.export_json().map_err(|e| e.to_string())
}

#[tauri::command]
pub fn import_data(state: State<'_, AppState>, json: String) -> Result<ImportReport, String> {
    lock(&state)?
        .import_json(&json)
        .map_err(|e| e.to_string())
}

#[tauri::command]
pub fn reset_data(state: State<'_, AppState>) -> Result<(), String> {
    lock(&state)?.reset().map_err(|e| e.to_string())
}

/// Проверить и нормализовать цвет: `a6c8ff` → `#A6C8FF` или человеческая ошибка.
#[tauri::command]
pub fn normalize_color(input: String) -> Result<String, String> {
    yashik_theme::normalize_hex(&input)
}

/// Разрешить настройки тонировки в конкретные цвета (с учётом темы системы).
#[tauri::command]
pub fn resolve_tint(
    spec: TintSpec,
    bg: TintBg,
    theme_accent: String,
    theme_surface: String,
) -> ResolvedTint {
    yashik_theme::resolve_tint(&spec, &bg, &theme_accent, &theme_surface)
}

#[tauri::command]
pub fn palette_colors() -> Vec<PaletteColor> {
    yashik_theme::palette()
}

#[tauri::command]
pub fn tones(accent: String) -> Result<Vec<String>, String> {
    yashik_theme::tones(&accent)
}
