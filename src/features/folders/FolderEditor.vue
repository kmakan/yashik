<script setup>
// Редактор папки: всё оформление одной папки. Состояние — локальный черновик,
// наружу уходит только по «Сохранить» (одна команда Rust save_folder).
import { computed, inject, onMounted, reactive, ref, watch } from 'vue';
import { askConfirm } from '../../ui/confirm.js';
import AppPicker from './AppPicker.vue';
import WidgetPreview from '../../ui/WidgetPreview.vue';
import TintPicker from '../../ui/TintPicker.vue';
import SliderField from '../../ui/SliderField.vue';
import SegmentedField from '../../ui/SegmentedField.vue';
import ToggleField from '../../ui/ToggleField.vue';
import ColorField from '../../ui/ColorField.vue';
import { PRESETS, applyPreset } from './presets.js';

const ctx = inject('yashik');
const t = ctx.t;

const props = defineProps({
  folder: { type: Object, required: true },
});

const MAX_APPS = 60;
const draft = reactive(JSON.parse(JSON.stringify(props.folder)));
// Нижний отступ по умолчанию равен общему (в JSON его может не быть).
if (draft.layout.paddingBottom === undefined || draft.layout.paddingBottom === null) {
  draft.layout.paddingBottom = draft.layout.padding;
}
const resolved = ref(null);
const pickerOpen = ref(false);
const dirty = ref(false);
const saving = ref(false);
const appIcons = reactive({});

const iconKeys = computed(function () {
  return draft.apps.map(function (a) {
    return a.package + '/' + a.activity;
  });
});

function loadAppIcons() {
  if (!ctx.native.isAndroid) return;
  let i = 0;
  const list = draft.apps.slice();
  function chunk() {
    const end = Math.min(i + 8, list.length);
    for (; i < end; i++) {
      const app = list[i];
      const k = app.package + '/' + app.activity;
      if (appIcons[k] === undefined) {
        let url = '';
        try {
          url = ctx.native.iconDataUrl(app.package, app.activity, 96);
        } catch (e) {
          url = '';
        }
        appIcons[k] = url;
      }
    }
    if (i < list.length) setTimeout(chunk, 0);
  }
  chunk();
}

onMounted(function () {
  loadAppIcons();
  updateResolved();
});

watch(
  draft,
  function () {
    dirty.value = true;
  },
  { deep: true }
);

watch(
  function () {
    return [draft.icons.tint, draft.icons.tintBg, ctx.state.systemTheme];
  },
  function () {
    updateResolved();
  },
  { deep: true }
);

// Пока нижний отступ не трогали отдельно, он повторяет общий.
function onPaddingInput(v) {
  const prev = draft.layout.padding;
  draft.layout.padding = v;
  const pb = draft.layout.paddingBottom;
  if (pb === undefined || pb === null || pb === prev) draft.layout.paddingBottom = v;
}

function updateResolved() {
  ctx.resolveTint(JSON.parse(JSON.stringify(draft.icons.tint)), JSON.parse(JSON.stringify(draft.icons.tintBg))).then(function (r) {
    resolved.value = r;
  });
}

const shapeKindOptions = computed(function () {
  return [
    { value: 'rounded', label: t('editor.shape.rounded'), shape: 'rounded' },
    { value: 'squircle', label: t('editor.shape.squircle'), shape: 'squircle' },
    { value: 'circle', label: t('editor.shape.circle'), shape: 'circle' },
    { value: 'pill', label: t('editor.shape.pill'), shape: 'pill' },
    { value: 'pin', label: t('editor.shape.pin'), shape: 'pin' },
    { value: 'none', label: t('editor.shape.none'), shape: 'none' },
  ];
});

const sortOptions = computed(function () {
  return [
    { value: 'manual', label: t('editor.sort.manual') },
    { value: 'name', label: t('editor.sort.name') },
    { value: 'nameDesc', label: t('editor.sort.nameDesc') },
  ];
});

const titlePosOptions = computed(function () {
  return [
    { value: 'top', label: t('editor.title.top') },
    { value: 'bottom', label: t('editor.title.bottom') },
  ];
});

const alignOptions = computed(function () {
  return [
    { value: 'left', label: t('editor.align.left') },
    { value: 'center', label: t('editor.align.center') },
    { value: 'right', label: t('editor.align.right') },
  ];
});

const iconShapeOptions = computed(function () {
  return [
    { value: 'system', label: t('tint.shape.system'), shape: 'system' },
    { value: 'rounded', label: t('tint.shape.rounded'), shape: 'rounded' },
    { value: 'squircle', label: t('tint.shape.squircle'), shape: 'squircle' },
    { value: 'circle', label: t('tint.shape.circle'), shape: 'circle' },
    { value: 'original', label: t('tint.shape.original'), shape: 'original' },
  ];
});

function onTint(value) {
  draft.icons.tint = value;
  updateResolved();
}

function onTintBg(value) {
  draft.icons.tintBg = value;
  updateResolved();
}

function addApp(app) {
  if (draft.apps.length >= MAX_APPS) {
    ctx.notify(t('editor.apps.max', { max: MAX_APPS }), 'error');
    return;
  }
  draft.apps.push(app);
  if (Object.keys(appIcons).length === 0) loadAppIcons();
  ctx.notify(t('editor.apps.added', { n: 1 }), 'ok');
}

function removeApp(idx) {
  draft.apps.splice(idx, 1);
}

function moveApp(idx, dir) {
  const to = idx + dir;
  if (to < 0 || to >= draft.apps.length) return;
  const item = draft.apps.splice(idx, 1)[0];
  draft.apps.splice(to, 0, item);
  // «По имени» при сохранении пересортировывает список заново (Rust-модель),
  // и ручное перемещение терялось. Первое же ↑/↓ переключает на «Вручную».
  if (draft.layout.sort !== 'manual') {
    draft.layout.sort = 'manual';
    ctx.notify(t('editor.sort.autoManual'), 'ok');
  }
}

function addAllMissing() {
  const have = {};
  for (let i = 0; i < draft.apps.length; i++) {
    have[draft.apps[i].package + '/' + draft.apps[i].activity] = true;
  }
  let n = 0;
  const all = ctx.native.listApps();
  for (let i = 0; i < all.length; i++) {
    if (draft.apps.length >= MAX_APPS) break;
    const k = all[i].package + '/' + all[i].activity;
    if (!have[k]) {
      draft.apps.push({ package: all[i].package, activity: all[i].activity, label: all[i].label || '' });
      have[k] = true;
      n++;
    }
  }
  if (n > 0) ctx.notify(t('editor.apps.added', { n: n }), 'ok');
  pickerOpen.value = false;
}

async function save() {
  if (saving.value) return;
  saving.value = true;
  try {
    const plain = JSON.parse(JSON.stringify(draft));
    await ctx.saveFolder(plain);
    ctx.notify(t('editor.saved'), 'ok');
    ctx.closeFolder();
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  } finally {
    saving.value = false;
  }
}

async function removeFolder() {
  if (!(await askConfirm(t('editor.deleteConfirm', { name: draft.name || '?' }), t('common.delete')))) return;
  try {
    await ctx.deleteFolder(draft.id);
    ctx.notify(t('toast.deleted'), 'ok');
    ctx.closeFolder();
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  }
}

function close() {
  ctx.closeFolder();
}

function useSkin(preset) {
  applyPreset(draft, preset);
  ctx.notify(t('presets.applied', { name: t(preset.nameKey) }), 'ok');
}
</script>

<template>
  <div>
    <div class="row between" style="margin: 2px 0 8px; gap: 8px">
      <button class="btn small ghost" type="button" @click="close">← {{ t('editor.back') }}</button>
      <span v-if="dirty" class="badge">{{ t('editor.unsaved') }}</span>
    </div>

    <div class="row between" style="margin-bottom: 6px; gap: 8px">
      <h2 style="margin: 0; font-size: 17px; min-width: 0; overflow: hidden; text-overflow: ellipsis">
        {{ draft.name || t('editor.title.new') }}
      </h2>
      <span class="chip">{{ draft.apps.length }} / {{ MAX_APPS }}</span>
    </div>

    <!-- Предпросмотр -->
    <div class="section">
      <div class="section-title">{{ t('editor.section.preview') }}</div>
      <WidgetPreview :folder="draft" :resolved="resolved" />
    </div>

    <!-- Скины -->
    <div class="section">
      <div class="section-title">{{ t('presets.title') }}</div>
      <div class="card">
        <div class="row wrap" style="gap: 8px">
          <button
            v-for="preset in PRESETS"
            :key="preset.id"
            class="btn small"
            type="button"
            :title="t(preset.nameKey)"
            @click="useSkin(preset)"
          >
            <span class="color-preview" :style="{ background: preset.swatch, marginRight: '6px' }"></span>{{ t(preset.nameKey) }}
          </button>
        </div>
        <p class="hint" style="margin-top: 8px">{{ t('presets.hint') }}</p>
      </div>
    </div>

    <!-- Основное -->
    <div class="section">
      <div class="section-title">{{ t('editor.section.main') }}</div>
      <div class="card">
        <div class="field">
          <span class="field-label">{{ t('editor.name') }}</span>
          <input
            v-model="draft.name"
            class="field-input"
            type="text"
            maxlength="60"
            :placeholder="t('editor.name.placeholder')"
          />
        </div>
      </div>
    </div>

    <!-- Приложения -->
    <div class="section">
      <div class="section-title">{{ t('editor.section.apps') }}</div>
      <div class="card">
        <div class="row wrap" style="gap: 8px">
          <button class="btn" type="button" @click="pickerOpen = !pickerOpen">
            {{ pickerOpen ? t('common.close') : '+ ' + t('editor.apps.add') }}
          </button>
          <button v-if="ctx.native.isAndroid && pickerOpen" class="btn small ghost" type="button" @click="addAllMissing">
            {{ t('editor.apps.addAll') }}
          </button>
        </div>
        <div v-if="!ctx.native.isAndroid" class="hint" style="margin-top: 8px">
          {{ t('editor.apps.notAndroid') }}
        </div>

        <AppPicker
          v-if="pickerOpen"
          :selected="draft.apps"
          @add="addApp"
          @close="pickerOpen = false"
        />

        <div v-if="draft.apps.length === 0" class="hint" style="margin-top: 10px">
          {{ t('editor.apps.empty') }}
        </div>
        <p v-if="draft.apps.length > 1 && draft.layout.sort !== 'manual'" class="hint" style="margin-top: 8px">
          {{ t('editor.sort.locked') }}
        </p>
        <div v-if="draft.apps.length > 0" class="app-list" style="margin-top: 10px">
          <div v-for="(app, idx) in draft.apps" :key="app.package + '/' + app.activity" class="app-row">
            <img v-if="appIcons[app.package + '/' + app.activity]" class="app-icon" :src="appIcons[app.package + '/' + app.activity]" alt="" />
            <span v-else class="app-icon placeholder">{{ (app.label || app.package || '?').slice(0, 1).toUpperCase() }}</span>
            <div class="grow">
              <div class="app-label">{{ app.label || app.package }}</div>
              <div class="app-pkg">{{ app.package }}</div>
            </div>
            <button class="btn small icon" type="button" :title="t('common.up')" :disabled="idx === 0" @click="moveApp(idx, -1)">↑</button>
            <button class="btn small icon" type="button" :title="t('common.down')" :disabled="idx === draft.apps.length - 1" @click="moveApp(idx, 1)">↓</button>
            <button class="btn small danger icon" type="button" :title="t('editor.apps.remove')" @click="removeApp(idx)">✕</button>
          </div>
        </div>
      </div>
    </div>

    <!-- Сетка -->
    <div class="section">
      <div class="section-title">{{ t('editor.section.grid') }}</div>
      <div class="card">
        <ToggleField v-model="draft.layout.autoGrid" :label="t('editor.autoGrid')" />
        <p v-if="draft.layout.autoGrid" class="hint">{{ t('editor.autoGrid.hint') }}</p>
        <SliderField v-if="!draft.layout.autoGrid" v-model="draft.layout.columns" :label="t('editor.columns')" :min="1" :max="8" :step="1" />
        <SliderField v-model="draft.layout.rows" :label="t('editor.rows')" :min="0" :max="12" :step="1" />
        <p class="hint">{{ t('editor.rows.hint') }}</p>
        <SliderField v-model="draft.layout.iconSize" :label="t('editor.iconSize')" :min="28" :max="96" :step="2" />
        <SliderField v-model="draft.layout.gapX" :label="t('editor.gapX')" :min="0" :max="32" :step="1" />
        <SliderField v-model="draft.layout.gapY" :label="t('editor.gapY')" :min="0" :max="32" :step="1" />
        <SliderField
          :model-value="draft.layout.padding"
          :label="t('editor.padding')"
          :min="0"
          :max="32"
          :step="1"
          @update:model-value="onPaddingInput"
        />
        <SliderField v-model="draft.layout.paddingBottom" :label="t('editor.paddingBottom')" :min="0" :max="32" :step="1" />
        <SegmentedField v-model="draft.layout.sort" :label="t('editor.sort')" :options="sortOptions" />
        <ToggleField v-model="draft.layout.showLabels" :label="t('editor.showLabels')" />
      </div>
    </div>

    <!-- Фон и форма -->
    <div class="section">
      <div class="section-title">{{ t('editor.section.shape') }}</div>
      <div class="card">
        <SegmentedField v-model="draft.shape.kind" :label="t('editor.shapeKind')" :options="shapeKindOptions" />
        <SliderField v-model="draft.shape.radius" :label="t('editor.radius')" :min="0" :max="64" :step="1" />
        <ColorField v-model="draft.shape.bgColor" :label="t('editor.bgColor')" :placeholder="t('tint.hex.placeholder')" :invalid-text="t('tint.hex.invalid')" />
        <SliderField v-model="draft.shape.bgOpacity" :label="t('editor.bgOpacity')" :min="0" :max="1" :step="0.05" />
        <SliderField v-model="draft.shape.borderWidth" :label="t('editor.borderWidth')" :min="0" :max="8" :step="1" />
        <ColorField v-model="draft.shape.borderColor" :label="t('editor.borderColor')" :placeholder="t('tint.hex.placeholder')" :invalid-text="t('tint.hex.invalid')" />
        <SliderField v-model="draft.shape.borderOpacity" :label="t('editor.borderOpacity')" :min="0" :max="1" :step="0.05" />
      </div>
    </div>

    <!-- Заголовок -->
    <div class="section">
      <div class="section-title">{{ t('editor.section.title') }}</div>
      <div class="card">
        <ToggleField v-model="draft.title.visible" :label="t('editor.titleVisible')" />
        <SegmentedField v-model="draft.title.position" :label="t('editor.titlePosition')" :options="titlePosOptions" />
        <ColorField v-model="draft.title.color" :label="t('editor.titleColor')" :placeholder="t('tint.hex.placeholder')" :invalid-text="t('tint.hex.invalid')" />
        <SliderField v-model="draft.title.size" :label="t('editor.titleSize')" :min="8" :max="28" :step="1" />
        <SegmentedField v-model="draft.title.align" :label="t('editor.titleAlign')" :options="alignOptions" />
        <ToggleField v-model="draft.title.shadow" :label="t('editor.titleShadow')" />
      </div>
    </div>

    <!-- Подписи приложений -->
    <div class="section">
      <div class="section-title">{{ t('editor.section.labels') }}</div>
      <div class="card">
        <ColorField v-model="draft.items.labelColor" :label="t('editor.labelColor')" :placeholder="t('tint.hex.placeholder')" :invalid-text="t('tint.hex.invalid')" />
        <SliderField v-model="draft.items.labelSize" :label="t('editor.labelSize')" :min="8" :max="20" :step="1" />
        <ToggleField v-model="draft.items.labelShadow" :label="t('editor.labelShadow')" />
      </div>
    </div>

    <!-- Иконки -->
    <div class="section">
      <div class="section-title">{{ t('editor.section.icons') }}</div>
      <div class="card">
        <TintPicker :tint="draft.icons.tint" :bg="draft.icons.tintBg" @update:tint="onTint" @update:bg="onTintBg" />
        <div class="divider"></div>
        <SegmentedField v-model="draft.icons.shape" :label="t('tint.iconShape')" :options="iconShapeOptions" />
        <SliderField v-model="draft.icons.scale" :label="t('tint.scale')" :min="40" :max="160" :step="5" unit="%" />
        <SliderField v-model="draft.icons.opacity" :label="t('tint.opacity')" :min="0.2" :max="1" :step="0.05" />
      </div>
    </div>

    <!-- Действия -->
    <div class="section">
      <div class="row wrap" style="gap: 8px">
        <button class="btn primary grow" type="button" :disabled="saving" @click="save">
          {{ saving ? t('common.loading') : t('editor.save') }}
        </button>
        <button class="btn danger" type="button" @click="removeFolder">
          {{ t('common.delete') }}
        </button>
      </div>
      <p class="hint" style="margin-top: 8px">{{ t('widgets.howto.4') }}</p>
    </div>
  </div>
</template>
