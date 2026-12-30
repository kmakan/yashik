<script setup>
// Экспорт/импорт каталога папок в JSON (тот же формат, что folders.json).
import { inject, onMounted, ref } from 'vue';
import { askConfirm } from '../../ui/confirm.js';

const ctx = inject('yashik');
const t = ctx.t;

const exported = ref('');
const importText = ref('');
const busy = ref(false);

async function loadExport() {
  try {
    exported.value = await ctx.exportData();
  } catch (e) {
    exported.value = '';
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  }
}

onMounted(loadExport);

async function copyExport() {
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(exported.value);
    } else {
      const ta = document.createElement('textarea');
      ta.value = exported.value;
      document.body.appendChild(ta);
      ta.select();
      document.execCommand('copy');
      document.body.removeChild(ta);
    }
    ctx.notify(t('toast.copied'), 'ok');
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  }
}

async function doImport() {
  if (!importText.value.trim() || busy.value) return;
  busy.value = true;
  try {
    const report = await ctx.importData(importText.value);
    ctx.notify(t('backup.import.done', { n: report.folders }), 'ok');
    importText.value = '';
    await loadExport();
  } catch (e) {
    ctx.notify(t('backup.import.error', { error: String(e) }), 'error');
  } finally {
    busy.value = false;
  }
}

async function resetAll() {
  if (!(await askConfirm(t('backup.reset.confirm'), t('common.delete')))) return;
  try {
    await ctx.resetData();
    await loadExport();
    ctx.notify(t('toast.deleted'), 'ok');
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  }
}
</script>

<template>
  <div>
    <h2 style="margin: 4px 0 10px; font-size: 17px">{{ t('backup.title') }}</h2>

    <div class="section">
      <div class="section-title">{{ t('backup.export') }}</div>
      <div class="card">
        <p class="hint" style="margin-top: 0">{{ t('backup.export.hint') }}</p>
        <div class="code-block">{{ exported }}</div>
        <button class="btn" type="button" style="margin-top: 10px" @click="copyExport">
          {{ t('backup.copy') }}
        </button>
      </div>
    </div>

    <div class="section">
      <div class="section-title">{{ t('backup.import') }}</div>
      <div class="card">
        <p class="hint" style="margin-top: 0">{{ t('backup.import.hint') }}</p>
        <textarea
          v-model="importText"
          class="field-textarea"
          spellcheck="false"
          placeholder='{"version":1,"folders":[...]}'
        ></textarea>
        <button class="btn primary" type="button" style="margin-top: 10px" :disabled="busy || !importText.trim()" @click="doImport">
          {{ t('backup.import.button') }}
        </button>
      </div>
    </div>

    <div class="section">
      <div class="section-title">{{ t('backup.reset') }}</div>
      <div class="card">
        <button class="btn danger" type="button" @click="resetAll">{{ t('backup.reset') }}</button>
      </div>
    </div>
  </div>
</template>
