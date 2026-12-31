<script setup>
// Глобальные настройки цвета иконок + живой пример на реальных иконках (Android)
// или на буквах-заглушках (десктоп).
import { computed, inject, reactive, ref, watch } from 'vue';
import TintPicker from '../../ui/TintPicker.vue';
import WidgetPreview from '../../ui/WidgetPreview.vue';

const ctx = inject('yashik');
const t = ctx.t;
const state = ctx.state;

function currentSettings() {
  return state.catalog && state.catalog.settings ? state.catalog.settings : null;
}

const base = currentSettings() || {};
const draft = reactive({
  defaultTint: JSON.parse(JSON.stringify(base.defaultTint || { mode: 'auto', color: '#A6C8FF', silhouette: 'adaptive' })),
  defaultTintBg: JSON.parse(JSON.stringify(base.defaultTintBg || { kind: 'theme', color: '#273141', opacity: 1 })),
});
const resolved = ref(null);
const dirty = ref(false);
const saving = ref(false);

const sampleApps = computed(function () {
  const apps = ctx.native.listApps() || [];
  const pick = [];
  for (let i = 0; i < apps.length && pick.length < 6; i++) {
    pick.push({ package: apps[i].package, activity: apps[i].activity, label: apps[i].label });
  }
  const letters = ['A', 'B', 'C', 'D', 'E', 'F'];
  for (let i = 0; pick.length < 6; i++) {
    pick.push({ package: 'demo.app' + i, activity: '', label: letters[pick.length % letters.length] });
  }
  return pick;
});

const sampleFolder = computed(function () {
  return {
    id: 'sample',
    name: t('tint.preview'),
    apps: sampleApps.value,
    layout: { columns: 3, rows: 0, iconSize: 48, gapX: 8, gapY: 8, padding: 8, sort: 'manual', showLabels: false },
    shape: { kind: 'rounded', radius: 24, bgColor: '#273141', bgOpacity: 0.82, borderWidth: 0, borderColor: '#FFFFFF', borderOpacity: 0.2 },
    title: { visible: true, position: 'top', color: '#FFFFFF', size: 13, shadow: true, align: 'left' },
    items: { labelColor: '#FFFFFF', labelSize: 10, labelShadow: true },
    icons: {
      tint: draft.defaultTint,
      tintBg: draft.defaultTintBg,
      shape: 'system',
      scale: 100,
      opacity: 1,
    },
  };
});

watch(
  draft,
  function () {
    dirty.value = true;
  },
  { deep: true }
);

function updateResolved() {
  ctx
    .resolveTint(JSON.parse(JSON.stringify(draft.defaultTint)), JSON.parse(JSON.stringify(draft.defaultTintBg)))
    .then(function (r) {
      resolved.value = r;
    });
}

watch(
  function () {
    return [draft.defaultTint, draft.defaultTintBg, state.systemTheme];
  },
  function () {
    updateResolved();
  },
  { deep: true }
);

updateResolved();

function onTint(v) {
  draft.defaultTint = v;
}
function onBg(v) {
  draft.defaultTintBg = v;
}

async function save() {
  const settings = currentSettings();
  if (!settings) return;
  saving.value = true;
  try {
    const next = JSON.parse(JSON.stringify(settings));
    next.defaultTint = JSON.parse(JSON.stringify(draft.defaultTint));
    next.defaultTintBg = JSON.parse(JSON.stringify(draft.defaultTintBg));
    await ctx.saveSettings(next);
    // Применить ко всем существующим папкам: кнопка «Применить» должна менять
    // иконки в виджетах сразу, а не только у папок, созданных позже.
    const folders = state.catalog && state.catalog.folders ? state.catalog.folders.slice() : [];
    for (const folder of folders) {
      const copy = JSON.parse(JSON.stringify(folder));
      copy.icons.tint = JSON.parse(JSON.stringify(draft.defaultTint));
      copy.icons.tintBg = JSON.parse(JSON.stringify(draft.defaultTintBg));
      await ctx.saveFolder(copy);
    }
    dirty.value = false;
    ctx.notify(t('tint.saved'), 'ok');
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  } finally {
    saving.value = false;
  }
}
</script>

<template>
  <div>
    <h2 style="margin: 4px 0 4px; font-size: 17px">{{ t('tint.title') }}</h2>
    <p class="hint">{{ t('tint.subtitle') }}</p>

    <div class="section">
      <div class="section-title">{{ t('editor.section.preview') }}</div>
      <WidgetPreview :folder="sampleFolder" :resolved="resolved" />
    </div>

    <div class="section">
      <div class="card">
        <TintPicker :tint="draft.defaultTint" :bg="draft.defaultTintBg" @update:tint="onTint" @update:bg="onBg" />
      </div>
    </div>

    <div class="section">
      <button class="btn primary" type="button" style="width: 100%" :disabled="saving" @click="save">
        {{ saving ? t('common.loading') : t('tint.apply') }}
      </button>
      <p class="hint" style="margin-top: 8px">{{ t('settings.defaultTint.hint') }}</p>
    </div>
  </div>
</template>
