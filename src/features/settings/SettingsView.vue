<script setup>
// Настройки приложения. Каждое изменение сохраняется сразу (save_settings).
import { computed, inject } from 'vue';

const ctx = inject('yashik');
const t = ctx.t;
const state = ctx.state;

const settings = computed(function () {
  return state.catalog && state.catalog.settings ? state.catalog.settings : null;
});

const langOptions = computed(function () {
  return [
    { value: 'ru', label: 'Русский' },
    { value: 'en', label: 'English' },
  ];
});

const themeOptions = computed(function () {
  return [
    { value: 'system', label: t('settings.theme.system') },
    { value: 'dark', label: t('settings.theme.dark') },
    { value: 'light', label: t('settings.theme.light') },
  ];
});

async function patch(part) {
  if (!settings.value) return;
  try {
    const next = Object.assign({}, JSON.parse(JSON.stringify(settings.value)), part);
    await ctx.saveSettings(next);
    ctx.notify(t('settings.saved'), 'ok');
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  }
}
</script>

<template>
  <div v-if="settings">
    <h2 style="margin: 4px 0 10px; font-size: 17px">{{ t('settings.title') }}</h2>

    <div class="section">
      <div class="card">
        <div class="field">
          <span class="field-label">{{ t('settings.language') }}</span>
          <div class="segmented">
            <button
              v-for="o in langOptions"
              :key="o.value"
              type="button"
              :class="{ active: settings.language === o.value }"
              @click="patch({ language: o.value })"
            >
              {{ o.label }}
            </button>
          </div>
        </div>
        <div class="field">
          <span class="field-label">{{ t('settings.uiTheme') }}</span>
          <div class="segmented">
            <button
              v-for="o in themeOptions"
              :key="o.value"
              type="button"
              :class="{ active: settings.uiTheme === o.value }"
              @click="patch({ uiTheme: o.value })"
            >
              {{ o.label }}
            </button>
          </div>
        </div>
        <label class="row between" style="margin-top: 12px; cursor: pointer">
          <span style="font-size: 13px">{{ t('settings.refreshOnSave') }}</span>
          <input
            type="checkbox"
            :checked="settings.refreshWidgetsOnSave"
            style="width: 20px; height: 20px; accent-color: var(--accent)"
            @change="patch({ refreshWidgetsOnSave: $event.target.checked })"
          />
        </label>
      </div>
    </div>

    <div class="section">
      <div class="section-title">{{ t('settings.defaultTint') }}</div>
      <div class="card">
        <p class="hint" style="margin-top: 0">{{ t('settings.defaultTint.hint') }}</p>
        <button class="btn" type="button" @click="ctx.setTab('tint')">{{ t('tint.title') }} →</button>
      </div>
    </div>

    <div class="section">
      <div class="section-title">{{ t('settings.about') }}</div>
      <div class="card">
        <p class="hint" style="margin-top: 0">{{ t('settings.about.text') }}</p>
        <div class="row between small" style="padding: 3px 0">
          <span class="muted">{{ t('settings.version') }}</span>
          <span class="mono">{{ state.version }}</span>
        </div>
        <div class="row between small" style="padding: 3px 0">
          <span class="muted">{{ t('settings.platform') }}</span>
          <span class="mono">{{ state.platform }}</span>
        </div>
        <div class="small" style="padding: 3px 0">
          <span class="muted">{{ t('settings.storePath') }}</span>
          <div class="mono" style="word-break: break-all; margin-top: 2px">{{ state.storePath }}</div>
        </div>
      </div>
    </div>
  </div>
  <div v-else class="hint">{{ t('common.loading') }}</div>
</template>
