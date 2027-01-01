import { createApp } from 'vue';
import App from './App.vue';
import { FEATURES } from './app/registry.js';
import { createApi } from './core/api.js';
import { createNative } from './core/native.js';
import { createAppState } from './core/store.js';
import { createI18n } from './locales/index.js';
import { createToast } from './ui/toast.js';
import './ui/styles.css';

const api = createApi();
const native = createNative();
const i18n = createI18n('ru');
const toast = createToast();
const store = createAppState({ api, native, i18n, toast });

const ctx = Object.assign({ api, native, i18n, toast, t: i18n.t }, store);

// Повторная загрузка после ошибки (кнопка «Повторить»).
ctx.reload = function () {
  store.state.error = '';
  store.state.ready = false;
  store.boot();
};

const app = createApp(App, { features: FEATURES });
app.provide('yashik', ctx);

// Клик по виджету при уже открытом приложении: MainActivity зовёт эту функцию
// через evaluateJavascript (onNewIntent).
window.__yashikOpenFolder = function (id, screen) {
  if (!id) return;
  if (screen) store.openFolderScreen(id);
  else store.openFolder(id);
};

app.mount('#app');

store.boot();
