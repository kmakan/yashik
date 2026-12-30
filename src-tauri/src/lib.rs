//! Ящик — оболочка Tauri 2 (десктоп и Android). Вся логика — в крейтах
//! `yashik-model` / `yashik-theme` / `yashik-store`; здесь только команды
//! для Vue-интерфейса.
//!
//! Android-специфика (виджет, список приложений, системный акцент темы) в
//! Tauri не встраивается: её даёт Kotlin-мост `window.YashikNative`, а этот
//! Rust-слой хранит `folders.json`, который читает виджет.

mod commands;

use std::sync::Mutex;
use tauri::Manager;
use yashik_store::Store;

/// Состояние приложения: одно хранилище под мьютексом.
pub struct AppState {
    pub store: Mutex<Store>,
}

/// Каталог данных, который делит Rust и нативный виджет:
/// `<app_data_dir>/yashik/folders.json`.
pub fn config_dir<R: tauri::Runtime>(app: &tauri::AppHandle<R>) -> Result<std::path::PathBuf, String> {
    app.path()
        .app_data_dir()
        .map(|d| d.join("yashik"))
        .map_err(|e| format!("app_data_dir: {e}"))
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    tauri::Builder::default()
        .setup(|app| {
            let dir = config_dir(app.handle())?;
            std::fs::create_dir_all(&dir)?;
            let store = Store::open(dir.join(yashik_store::FILE_NAME))?;
            app.manage(AppState {
                store: Mutex::new(store),
            });
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            commands::bootstrap,
            commands::create_folder,
            commands::save_folder,
            commands::delete_folder,
            commands::duplicate_folder,
            commands::reorder_folders,
            commands::save_settings,
            commands::export_data,
            commands::import_data,
            commands::reset_data,
            commands::normalize_color,
            commands::resolve_tint,
            commands::palette_colors,
            commands::tones,
        ])
        .run(tauri::generate_context!())
        .expect("error while running Yashik");
}
