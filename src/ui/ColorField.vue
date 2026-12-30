<script setup>
// Поле цвета: системный color-picker + ручной HEX с проверкой.
import { computed, ref, watch } from 'vue';
import { parseHex } from '../core/hex.js';

const props = defineProps({
  label: { type: String, default: '' },
  modelValue: { type: String, required: true },
  placeholder: { type: String, default: '' },
  invalidText: { type: String, default: 'HEX' },
  okText: { type: String, default: '' },
});
const emit = defineEmits(['update:modelValue']);

const draft = ref(props.modelValue || '#FFFFFF');
const error = ref('');

watch(
  function () {
    return props.modelValue;
  },
  function (v) {
    draft.value = v || '#FFFFFF';
    error.value = '';
  }
);

const normalized = computed(function () {
  return parseHex(draft.value) || '#000000';
});

function applyHex() {
  const norm = parseHex(draft.value);
  if (!norm) {
    error.value = props.invalidText;
    return false;
  }
  error.value = '';
  draft.value = norm;
  emit('update:modelValue', norm);
  return true;
}

function onColor(ev) {
  const norm = parseHex(ev.target.value) || '#000000';
  draft.value = norm;
  error.value = '';
  emit('update:modelValue', norm);
}

function onHexInput(ev) {
  draft.value = ev.target.value;
  const norm = parseHex(draft.value);
  if (norm) {
    error.value = '';
    emit('update:modelValue', norm);
  } else {
    error.value = props.invalidText;
  }
}
</script>

<template>
  <div class="field">
    <span v-if="label" class="field-label">{{ label }}</span>
    <div class="row">
      <input class="color-input" type="color" :value="normalized" @input="onColor" />
      <input
        class="field-input mono grow"
        type="text"
        spellcheck="false"
        :placeholder="placeholder || '#A6C8FF'"
        :value="draft"
        @input="onHexInput"
        @blur="applyHex"
        @keydown.enter.prevent="applyHex"
      />
    </div>
    <span v-if="error" class="field-error">{{ error }}</span>
    <span v-else-if="okText" class="field-ok">{{ okText }}</span>
  </div>
</template>
