<script setup>
// Редактор цвета иконок: режим (тема / свой цвет / без изменений), палитра,
// HEX с проверкой, силуэт и фон под иконкой. Общий для фичи «Иконки» и
// редактора папки (поэтому лежит в ui/, а не в одной из фич).
import { computed, inject } from 'vue';
import SegmentedField from './SegmentedField.vue';
import ColorField from './ColorField.vue';
import SliderField from './SliderField.vue';

const ctx = inject('yashik');
const t = ctx.t;

const props = defineProps({
  tint: { type: Object, required: true },
  bg: { type: Object, required: true },
});
const emit = defineEmits(['update:tint', 'update:bg']);

function patchTint(part) {
  emit('update:tint', Object.assign({}, props.tint, part));
}
function patchBg(part) {
  emit('update:bg', Object.assign({}, props.bg, part));
}

const modeOptions = computed(function () {
  return [
    { value: 'auto', label: t('tint.mode.auto') },
    { value: 'custom', label: t('tint.mode.custom') },
    { value: 'none', label: t('tint.mode.none') },
  ];
});

const silhouetteOptions = computed(function () {
  return [
    { value: 'tone', label: t('tint.silhouette.tone') },
    { value: 'adaptive', label: t('tint.silhouette.adaptive') },
    { value: 'alpha', label: t('tint.silhouette.alpha') },
    { value: 'luma', label: t('tint.silhouette.luma') },
  ];
});

const bgOptions = computed(function () {
  return [
    { value: 'transparent', label: t('tint.bg.transparent') },
    { value: 'theme', label: t('tint.bg.theme') },
    { value: 'custom', label: t('tint.bg.custom') },
  ];
});

const systemAccent = computed(function () {
  return ctx.state.systemTheme.accent;
});

function pickSwatch(hex) {
  patchTint({ mode: 'custom', color: hex });
}
</script>

<template>
  <div>
    <SegmentedField
      :label="t('tint.mode')"
      :model-value="tint.mode"
      :options="modeOptions"
      @update:model-value="patchTint({ mode: $event })"
    />

    <div v-if="tint.mode === 'auto'" class="hint" style="margin-top: 8px">
      {{ t('tint.auto.hint') }}
      <div class="row" style="margin-top: 6px; gap: 8px">
        <span class="color-preview" :style="{ background: systemAccent }"></span>
        <span class="small dim">{{ t('tint.auto.detected', { hex: systemAccent }) }}</span>
      </div>
      <div v-if="!ctx.state.systemTheme.available" class="small muted" style="margin-top: 4px">
        {{ t('tint.themeUnavailable') }}
      </div>
    </div>

    <div v-if="tint.mode !== 'none'" class="field" style="margin-top: 10px">
      <span class="field-label">{{ t('tint.palette') }}</span>
      <div class="swatches">
        <button
          v-for="c in ctx.state.palette"
          :key="c.hex"
          type="button"
          class="swatch"
          :class="{ active: tint.mode === 'custom' && tint.color.toUpperCase() === c.hex }"
          :style="{ background: c.hex }"
          :title="c.name"
          @click="pickSwatch(c.hex)"
        ></button>
      </div>
    </div>

    <template v-if="tint.mode === 'custom'">
      <ColorField
        :label="t('tint.custom.color')"
        :model-value="tint.color"
        :placeholder="t('tint.hex.placeholder')"
        :invalid-text="t('tint.hex.invalid')"
        :ok-text="t('tint.hex.valid', { hex: tint.color.toUpperCase() })"
        @update:model-value="patchTint({ color: $event })"
      />
      <p class="hint">{{ t('tint.subtitle') }}</p>
    </template>

    <template v-if="tint.mode !== 'none'">
      <SegmentedField
        :label="t('tint.silhouette')"
        :model-value="tint.silhouette"
        :options="silhouetteOptions"
        @update:model-value="patchTint({ silhouette: $event })"
      />
      <p class="hint">{{ t('tint.silhouette.hint') }}</p>
    </template>

    <!-- Фон под иконкой не зависит от режима цвета: плитка рисуется и под
         оригинальными иконками, поэтому выбор цвета есть всегда. -->
    <SegmentedField
      :label="t('tint.bg.kind')"
      :model-value="bg.kind"
      :options="bgOptions"
      @update:model-value="patchBg({ kind: $event })"
    />
    <ColorField
      v-if="bg.kind === 'custom'"
      :label="t('tint.bg.color')"
      :model-value="bg.color"
      :placeholder="t('tint.hex.placeholder')"
      :invalid-text="t('tint.hex.invalid')"
      @update:model-value="patchBg({ color: $event })"
    />
    <SliderField
      v-if="bg.kind !== 'transparent'"
      :label="t('tint.bg.opacity')"
      :model-value="bg.opacity"
      :min="0.1"
      :max="1"
      :step="0.05"
      @update:model-value="patchBg({ opacity: $event })"
    />
  </div>
</template>
