<script setup>
// Управление виджетами Android: закрепить папку, список активных виджетов, обновить.
import { computed, inject, ref } from 'vue';

const ctx = inject('yashik');
const t = ctx.t;
const state = ctx.state;

const selectedFolderId = ref('');
const pinMessage = ref('');
const pinError = ref(false);

const folders = computed(function () {
  if (!state.catalog) return [];
  return state.catalog.folders;
});

const effectiveFolderId = computed(function () {
  if (selectedFolderId.value) return selectedFolderId.value;
  if (folders.value.length > 0) return folders.value[0].id;
  return '';
});

function folderName(id) {
  const f = ctx.findFolder(id);
  return f ? f.name : t('widgets.unknownFolder');
}

async function pin() {
  if (!effectiveFolderId.value) return;
  pinMessage.value = '';
  pinError.value = false;
  try {
    const res = await ctx.pinFolder(effectiveFolderId.value);
    if (res && res.requested) {
      pinMessage.value = t('widgets.requested');
      // лаунчер создаёт виджет после подтверждения в своём диалоге —
      // обновляем список чуть позже, иначе счётчик остаётся прежним
      setTimeout(function () { ctx.refreshWidgetList(); }, 2500);
      setTimeout(function () { ctx.refreshWidgetList(); }, 6000);
    } else if (res && res.supported === false && res.reason !== 'desktop') {
      pinMessage.value = t('widgets.unsupported');
      pinError.value = true;
    }
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  }
}

async function refresh() {
  await ctx.refreshWidgets();
  await ctx.refreshWidgetList();
  ctx.notify(t('widgets.refreshed'), 'ok');
}
</script>

<template>
  <div>
    <h2 style="margin: 4px 0 4px; font-size: 17px">{{ t('widgets.title') }}</h2>
    <p class="hint">{{ t('widgets.subtitle') }}</p>

    <div v-if="!ctx.native.isAndroid" class="card" style="margin-top: 12px">
      <p class="hint" style="margin: 0">{{ t('widgets.desktopOnly') }}</p>
    </div>

    <div class="section">
      <div class="section-title">{{ t('widgets.pin') }}</div>
      <div class="card">
        <div class="field">
          <span class="field-label">{{ t('widgets.pin.select') }}</span>
          <select v-model="selectedFolderId" class="field-select" :disabled="folders.length === 0">
            <option v-for="f in folders" :key="f.id" :value="f.id">{{ f.name }}</option>
          </select>
        </div>
        <button
          class="btn primary"
          type="button"
          style="width: 100%; margin-top: 10px"
          :disabled="!ctx.native.isAndroid || !effectiveFolderId"
          @click="pin"
        >
          + {{ t('widgets.pin.button') }}
        </button>
        <p v-if="pinMessage" class="hint" :class="{ 'field-error': pinError }" style="margin-top: 8px">
          {{ pinMessage }}
        </p>
      </div>
    </div>

    <div class="section">
      <div class="row between">
        <div class="section-title" style="margin: 0">
          {{ t('widgets.pinned.count', { n: state.widgets.length }) }}
        </div>
        <button class="btn small" type="button" :disabled="!ctx.native.isAndroid" @click="refresh">
          {{ t('widgets.refresh') }}
        </button>
      </div>
      <div class="card" style="margin-top: 8px">
        <div v-if="state.widgets.length === 0" class="hint">{{ t('widgets.pinned.empty') }}</div>
        <div v-for="w in state.widgets" :key="w.widgetId" class="row between" style="padding: 4px 0">
          <span class="badge">{{ t('widgets.widgetId', { id: w.widgetId }) }}</span>
          <span class="small dim">{{ t('widgets.folder') }}: {{ folderName(w.folderId) }}</span>
        </div>
      </div>
    </div>

    <div class="section">
      <div class="section-title">{{ t('widgets.howto.title') }}</div>
      <div class="card">
        <ol class="hint" style="margin: 0; padding-left: 18px">
          <li>{{ t('widgets.howto.1') }}</li>
          <li>{{ t('widgets.howto.2') }}</li>
          <li>{{ t('widgets.howto.3') }}</li>
          <li>{{ t('widgets.howto.4') }}</li>
        </ol>
        <p class="hint" style="margin-bottom: 0">{{ t('widgets.note') }}</p>
      </div>
    </div>
  </div>
</template>
