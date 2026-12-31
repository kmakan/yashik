<script setup>
// Выбор одного варианта из списка. Каждый вариант — отдельная строка во всю
// ширину: подписи не слипаются и не переносятся внахлёст (раньше кнопки шли
// в один flex-ряд и длинные названия наезжали друг на друга).
// options: [{ value, label, shape?, hint? }]
//   shape — ключ превью формы (rounded | squircle | circle | pill | none |
//   system | original | pin): слева от подписи рисуется образец формы.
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
    <div class="opt-list" role="radiogroup" :aria-label="label">
      <button
        v-for="opt in options"
        :key="opt.value"
        type="button"
        role="radio"
        :aria-checked="opt.value === modelValue"
        :class="['opt-row', { active: opt.value === modelValue }]"
        @click="pick(opt.value)"
      >
        <span v-if="opt.shape" class="opt-swatch" aria-hidden="true">
          <span :class="['opt-shape', 'opt-shape--' + opt.shape]"></span>
        </span>
        <span class="opt-text">
          <span class="opt-label">{{ opt.label }}</span>
          <span v-if="opt.hint" class="opt-hint">{{ opt.hint }}</span>
        </span>
        <span class="opt-dot" aria-hidden="true"></span>
      </button>
    </div>
  </div>
</template>
