<script setup>
// Сегментный переключатель (2-4 варианта). options: [{ value, label }].
defineProps({
  label: { type: String, default: '' },
  modelValue: { type: String, required: true },
  options: { type: Array, required: true },
});
const emit = defineEmits(['update:modelValue']);

function pick(value) {
  emit('update:modelValue', value);
}
</script>

<template>
  <div class="field">
    <span v-if="label" class="field-label">{{ label }}</span>
    <div class="segmented">
      <button
        v-for="opt in options"
        :key="opt.value"
        type="button"
        :class="{ active: opt.value === modelValue }"
        @click="pick(opt.value)"
      >
        {{ opt.label }}
      </button>
    </div>
  </div>
</template>
