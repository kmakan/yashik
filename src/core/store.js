// Реактивное состояние приложения (общее для всех фич). Никакой вёрстки и
// правил протокола: только вызовы api/native и нормализованные данные.

import { reactive } from 'vue';

export function createAppState({ api, native, i18n, toast }) {
  const state = reactive({
    ready: false,
    error: '',
    catalog: null,
    palette: [],
    storePath: '',
    version: '',
    platform: 'web',
    tab: 'folders',
    openFolderId: null,
    screenFolderId: null,
    systemTheme: { accent: '#A6C8FF', surface: '#273141', isNight: true, available: false },
    widgets: [],
    toast: null,
  });

  function notify(text, kind) {
    if (toast) toast.show(text, kind || 'info');
  }

  async function refreshSystemTheme() {
    try {
      const tc = native.themeColors();
      state.systemTheme = {
        accent: tc.accent || '#A6C8FF',
        surface: tc.surface || '#273141',
        isNight: tc.isNight !== false,
        available: !!tc.available,
      };
    } catch (e) {
      // Десктоп/браузер: оставляем значения по умолчанию.
    }
  }

  async function refreshWidgets() {
    if (!native.isAndroid) return;
    try {
      native.refreshWidgets();
    } catch (e) {
      // Виджет не установлен или мост недоступен — не ломаем сохранение.
    }
  }

  async function refreshWidgetList() {
    if (!native.isAndroid) {
      state.widgets = [];
      return;
    }
    try {
      state.widgets = native.listWidgets() || [];
    } catch (e) {
      state.widgets = [];
    }
  }

  async function boot() {
    try {
      const b = await api.bootstrap();
      state.catalog = b.catalog;
      state.palette = b.palette || [];
      state.storePath = b.storePath || '';
      state.version = b.version || '';
      state.platform = b.platform || 'web';
      if (b.catalog && b.catalog.settings) {
        i18n.setLocale(b.catalog.settings.language || 'ru');
      }
      await refreshSystemTheme();
      await refreshWidgetList();
      const launchFolder = native.takeLaunchFolder();
      if (launchFolder) {
        // Холодный старт с виджета: короткий тап по пустому месту открывает
        // полноэкранную папку (screen), обычный вход — редактор.
        if (native.takeLaunchScreen && native.takeLaunchScreen()) {
          state.screenFolderId = launchFolder;
          state.openFolderId = null;
        } else {
          state.openFolderId = launchFolder;
        }
        state.tab = 'folders';
      }
      state.ready = true;
    } catch (e) {
      state.error = String(e && e.message ? e.message : e);
      state.ready = true;
    }
  }

  function findFolder(id) {
    if (!state.catalog) return null;
    for (const f of state.catalog.folders) {
      if (f.id === id) return f;
    }
    return null;
  }

  function replaceFolder(saved) {
    if (!state.catalog) return;
    const list = state.catalog.folders;
    let idx = -1;
    for (let i = 0; i < list.length; i++) {
      if (list[i].id === saved.id) {
        idx = i;
        break;
      }
    }
    if (idx >= 0) list.splice(idx, 1, saved);
    else list.push(saved);
  }

  async function createFolder(name) {
    const folder = await api.createFolder(name || '');
    replaceFolder(folder);
    await refreshWidgets();
    return folder;
  }

  async function saveFolder(folder) {
    const saved = await api.saveFolder(folder);
    replaceFolder(saved);
    if (!state.catalog.settings || state.catalog.settings.refreshWidgetsOnSave !== false) {
      await refreshWidgets();
    }
    await refreshWidgetList();
    return saved;
  }

  async function deleteFolder(id) {
    const removed = await api.deleteFolder(id);
    if (removed && state.catalog) {
      state.catalog.folders = state.catalog.folders.filter(function (f) {
        return f.id !== id;
      });
      if (state.openFolderId === id) state.openFolderId = null;
      await refreshWidgets();
      await refreshWidgetList();
    }
    return removed;
  }

  async function duplicateFolder(id) {
    const copy = await api.duplicateFolder(id);
    replaceFolder(copy);
    await refreshWidgets();
    return copy;
  }

  async function reorderFolders(ids) {
    await api.reorderFolders(ids);
    if (state.catalog) {
      const byId = {};
      for (const f of state.catalog.folders) byId[f.id] = f;
      const next = [];
      for (const id of ids) {
        if (byId[id]) {
          next.push(byId[id]);
          delete byId[id];
        }
      }
      for (const f of state.catalog.folders) {
        if (byId[f.id]) next.push(f);
      }
      state.catalog.folders = next;
    }
  }

  async function saveSettings(settings) {
    const saved = await api.saveSettings(settings);
    if (state.catalog) state.catalog.settings = saved;
    i18n.setLocale(saved.language || 'ru');
    if (saved.refreshWidgetsOnSave !== false) await refreshWidgets();
    return saved;
  }

  async function exportData() {
    return api.exportData();
  }

  async function importData(json) {
    const report = await api.importData(json);
    const b = await api.bootstrap();
    state.catalog = b.catalog;
    state.palette = b.palette || state.palette;
    await refreshWidgets();
    await refreshWidgetList();
    return report;
  }

  async function resetData() {
    await api.resetData();
    const b = await api.bootstrap();
    state.catalog = b.catalog;
    state.openFolderId = null;
    await refreshWidgets();
    await refreshWidgetList();
  }

  async function pinFolder(folderId) {
    if (!native.isAndroid) return { supported: false, requested: false, reason: 'desktop' };
    const res = native.pinWidget(folderId);
    await refreshWidgetList();
    return res;
  }

  async function resolveTint(spec, bg) {
    try {
      return await api.resolveTint(spec, bg, state.systemTheme.accent, state.systemTheme.surface);
    } catch (e) {
      return { enabled: spec.mode !== 'none', color: spec.mode === 'none' ? null : (spec.mode === 'custom' ? spec.color : state.systemTheme.accent), background: null, css: '', mode: spec.mode };
    }
  }

  return {
    state,
    notify,
    boot,
    findFolder,
    createFolder,
    saveFolder,
    deleteFolder,
    duplicateFolder,
    reorderFolders,
    saveSettings,
    exportData,
    importData,
    resetData,
    pinFolder,
    refreshSystemTheme,
    refreshWidgets,
    refreshWidgetList,
    resolveTint,
    setTab(tab) {
      state.tab = tab;
    },
    openFolder(id) {
      state.openFolderId = id;
      state.screenFolderId = null;
      state.tab = 'folders';
    },
    closeFolder() {
      state.openFolderId = null;
    },
    openFolderScreen(id) {
      state.screenFolderId = id;
      state.openFolderId = null;
      state.tab = 'folders';
    },
    closeFolderScreen() {
      state.screenFolderId = null;
    },
  };
}
