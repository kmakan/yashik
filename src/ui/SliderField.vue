<script setup>
// Слайдер с подписью и числом. Общий примитив, без бизнес-логики.
import { computed } from 'vue';

const props = defineProps({
  label: { type: String, default: '' },
  modelValue: { type: Number, required: true },
  min: { type: Number, default: 0 },
  max: { type: Number, default: 100 },
  step: { type: Number, default: 1 },
  unit: { type: String, default: '' },
});
const emit = defineEmits(['update:modelValue']);

const shown = computed(function () {
  const v = Number(props.modelValue);
  if (props.step < 1) return Math.round(v * 100) / 100;
  return v;
});

function onInput(ev) {
  emit('update:modelValue', Number(ev.target.value));
}
</script>

<template>
  <div class="field">
    <div class="row between">
      <span class="field-label">{{ label }}</span>
      <span class="slider-value">{{ shown }}{{ unit }}</span>
    </div>
    <div class="slider-row">
      <input
        type="range"
        :min="min"
        :max="max"
        :step="step"
        :value="modelValue"
        @input="onInput"
      />
    </div>
  </div>
</template>
