<script setup>
// Булев переключатель с подписью.
defineProps({
  label: { type: String, default: '' },
  modelValue: { type: Boolean, default: false },
});
const emit = defineEmits(['update:modelValue']);
</script>

<template>
  <label class="row between" style="margin-top: 10px; gap: 12px; cursor: pointer">
    <span class="field-label" style="font-size: 13px; color: var(--text)">{{ label }}</span>
    <input
      type="checkbox"
      :checked="modelValue"
      style="width: 20px; height: 20px; accent-color: var(--accent)"
      @change="emit('update:modelValue', $event.target.checked)"
    />
  </label>
</template>
