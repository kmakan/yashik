// Вызовы Rust-команд Tauri. Единственное место, где интерфейс знает имена команд.

import { invoke } from '@tauri-apps/api/core';

export function createApi() {
  return {
    bootstrap() {
      return invoke('bootstrap');
    },
    createFolder(name) {
      return invoke('create_folder', { name: name || '' });
    },
    saveFolder(folder) {
      return invoke('save_folder', { folder });
    },
    deleteFolder(id) {
      return invoke('delete_folder', { id });
    },
    duplicateFolder(id) {
      return invoke('duplicate_folder', { id });
    },
    reorderFolders(ids) {
      return invoke('reorder_folders', { ids });
    },
    saveSettings(settings) {
      return invoke('save_settings', { settings });
    },
    exportData() {
      return invoke('export_data');
    },
    importData(json) {
      return invoke('import_data', { json });
    },
    resetData() {
      return invoke('reset_data');
    },
    normalizeColor(input) {
      return invoke('normalize_color', { input });
    },
    resolveTint(spec, bg, themeAccent, themeSurface) {
      return invoke('resolve_tint', {
        spec,
        bg,
        themeAccent,
        themeSurface,
      });
    },
    paletteColors() {
      return invoke('palette_colors');
    },
    tones(accent) {
      return invoke('tones', { accent });
    },
  };
}
