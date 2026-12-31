<script setup>
// Каркас: шапка, текущая фича, нижние вкладки, тосты. Ни одного правила про
// папки/цвета — только навигация и тема (ADR-001).
import { computed, inject, nextTick, onMounted, ref, watch } from 'vue';
import IconGlyph from './ui/IconGlyph.vue';
import ConfirmDialog from './ui/ConfirmDialog.vue';
import { applyTheme } from './themes/index.js';

const props = defineProps({
  features: { type: Array, required: true },
});

const ctx = inject('yashik');
const t = ctx.t;
const state = ctx.state;

const current = computed(function () {
  for (let i = 0; i < props.features.length; i++) {
    if (props.features[i].id === state.tab) return props.features[i];
  }
  return props.features[0];
});

const currentView = computed(function () {
  return current.value ? current.value.view : null;
});

const uiTheme = computed(function () {
  if (state.catalog && state.catalog.settings) return state.catalog.settings.uiTheme;
  return 'system';
});

function applySystemBars() {
  try {
    const light = document.documentElement.getAttribute('data-theme') === 'light';
    ctx.native.setLightSystemBars(light);
  } catch (e) {
    // на десктопе моста нет
  }
}

watch(uiTheme, function (mode) {
  applyTheme(mode);
  applySystemBars();
});

// Отступы системных панелей: Android WebView не поддерживает
// env(safe-area-inset-*), поэтому берём пиксели из натива и отдаём в CSS.
function applyInsets() {
  try {
    const ins = ctx.native.windowInsets();
    const st = document.documentElement.style;
    st.setProperty('--inset-top', (Number(ins.top) || 0) + 'px');
    st.setProperty('--inset-bottom', (Number(ins.bottom) || 0) + 'px');
  } catch (e) {
    // не критично: на десктопе моста нет
  }
  applyTabbar();
}

// Высота таб-бара → CSS-переменная --tabs-h: нижний отступ контента считается
// от реальной высоты (шрифт, инсеты, ландшафт), чтобы кнопки «Применить» /
// «Сохранить» внизу страницы не уходили под вкладки. В редакторе папки вкладок
// нет — переменная 0.
const tabsEl = ref(null);
function applyTabbar() {
  try {
    const el = tabsEl.value;
    const h = el ? el.offsetHeight : 0;
    document.documentElement.style.setProperty('--tabs-h', Math.max(0, Math.round(h)) + 'px');
  } catch (e) {
    // не критично
  }
}

watch(
  function () {
    return state.openFolderId;
  },
  function () {
    nextTick(applyTabbar);
  }
);

onMounted(function () {
  applyTheme(uiTheme.value);
  applySystemBars();
  applyInsets();
  window.addEventListener('resize', applyInsets);
  window.addEventListener('orientationchange', applyInsets);
  setTimeout(applyInsets, 400);
  nextTick(applyTabbar);
  try {
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    mq.addEventListener('change', function () {
      applyTheme(uiTheme.value);
      applySystemBars();
    });
  } catch (e) {
    // старый WebView без addEventListener у matchMedia
  }
});
</script>

<template>
  <div class="app-shell">
    <header class="app-header">
      <div class="app-brand">
        <span class="app-title">{{ t('app.name') }}</span>
        <span class="app-tagline">{{ t('app.tagline') }}</span>
      </div>
      <span class="app-version">v{{ state.version }}</span>
    </header>

    <main class="app-main">
      <div v-if="!state.ready" class="hint" style="padding: 30px; text-align: center">
        {{ t('common.loading') }}
      </div>

      <div v-else-if="state.error" class="card" style="margin-top: 14px">
        <div class="field-error">{{ t('common.error') }}: {{ state.error }}</div>
        <button class="btn" type="button" style="margin-top: 10px" @click="ctx.reload()">{{ t('common.retry') }}</button>
      </div>

      <component v-else-if="currentView" :is="currentView" />
    </main>

    <!-- В редакторе папки вкладки скрыты: кнопки «Сохранить папку»/«Удалить» не
         должны оказываться под таб-баром (тап уходил в переключение вкладки). -->
    <nav v-if="!state.openFolderId" ref="tabsEl" class="app-tabs">
      <button
        v-for="feature in features"
        :key="feature.id"
        type="button"
        class="app-tab"
        :class="{ active: feature.id === state.tab }"
        @click="ctx.setTab(feature.id)"
      >
        <span class="app-tab-icon"><IconGlyph :name="feature.icon" /></span>
        <span class="app-tab-label">{{ t(feature.titleKey) }}</span>
      </button>
    </nav>

    <ConfirmDialog />

    <div class="toast-wrap">
      <div
        v-for="item in ctx.toast.box.items"
        :key="item.id"
        class="toast"
        :class="item.kind"
      >
        {{ item.text }}
      </div>
    </div>
  </div>
</template>
