// Мост к нативной Android-части (window.YashikNative, добавляется в MainActivity).
// На десктопе/в браузере моста нет — возвращаем безопасные заглушки, чтобы
// интерфейс работал и показывал честное «только Android».

export function createNative() {
  const b = typeof window !== 'undefined' ? window.YashikNative : null;
  const onAndroid = !!b;

  function asJson(text, fallback) {
    try {
      return JSON.parse(text);
    } catch (e) {
      return fallback;
    }
  }

  return {
    isAndroid: onAndroid,
    listApps() {
      if (!b) return [];
      return asJson(b.listApps(), []);
    },
    iconDataUrl(pkg, activity, sizePx) {
      if (!b) return '';
      try {
        return b.iconDataUrl(pkg, activity, sizePx || 96) || '';
      } catch (e) {
        return '';
      }
    },
    silhouetteDataUrl(pkg, activity, sizePx, silhouette) {
      if (!b || !b.silhouetteDataUrl) return '';
      try {
        return b.silhouetteDataUrl(pkg, activity, sizePx || 96, silhouette || 'adaptive') || '';
      } catch (e) {
        return '';
      }
    },
    themeColors() {
      if (!b) {
        return { accent: '#A6C8FF', surface: '#273141', isNight: true, available: false };
      }
      return asJson(b.themeColors(), { accent: '#A6C8FF', surface: '#273141', isNight: true, available: false });
    },
    setLightSystemBars(light) {
      if (!b || !b.setLightSystemBars) return;
      try {
        b.setLightSystemBars(!!light);
      } catch (e) {
        // не критично
      }
    },
    windowInsets() {
      if (!b || !b.windowInsets) return { top: 0, bottom: 0, left: 0, right: 0 };
      return asJson(b.windowInsets(), { top: 0, bottom: 0, left: 0, right: 0 });
    },
    refreshWidgets() {
      if (b) b.refreshWidgets();
    },
    setActiveFolder(id) {
      if (b) b.setActiveFolder(id || '');
    },
    pinWidget(folderId) {
      if (!b) return { supported: false, requested: false, reason: 'desktop' };
      return asJson(b.pinWidget(folderId || ''), { supported: false, requested: false });
    },
    listWidgets() {
      if (!b) return [];
      return asJson(b.listWidgets(), []);
    },
    takeLaunchFolder() {
      if (!b || !b.takeLaunchFolder) return '';
      try {
        return b.takeLaunchFolder() || '';
      } catch (e) {
        return '';
      }
    },
    takeLaunchScreen() {
      if (!b || !b.takeLaunchScreen) return false;
      try {
        return !!b.takeLaunchScreen();
      } catch (e) {
        return false;
      }
    },
    launchApp(pkg, activity) {
      if (!b || !b.launchApp) return;
      try {
        b.launchApp(pkg, activity || '');
      } catch (e) {
        // приложение удалено — молча
      }
    },
  };
}
