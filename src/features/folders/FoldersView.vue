<script setup>
// Список папок: карточки, действия, создание. Редактор — отдельный компонент.
import { computed, inject } from 'vue';
import { askConfirm } from '../../ui/confirm.js';
import FolderEditor from './FolderEditor.vue';
import FolderScreen from './FolderScreen.vue';

const ctx = inject('yashik');
const t = ctx.t;
const state = ctx.state;

const folders = computed(function () {
  if (!state.catalog) return [];
  return state.catalog.folders;
});

const editing = computed(function () {
  if (!state.openFolderId) return null;
  return ctx.findFolder(state.openFolderId);
});

const tintCaption = computed(function () {
  return function (folder) {
    const mode = folder.icons.tint.mode;
    if (mode === 'custom') return folder.icons.tint.color;
    if (mode === 'none') return t('tint.mode.none');
    return t('tint.mode.auto');
  };
});

async function createFolder() {
  try {
    const folder = await ctx.createFolder(t('folders.defaultName'));
    ctx.openFolder(folder.id);
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  }
}

async function pin(folder) {
  try {
    const res = await ctx.pinFolder(folder.id);
    if (res && res.requested) {
      ctx.notify(t('widgets.requested'), 'ok');
    } else if (res && res.supported === false && res.reason !== 'desktop') {
      ctx.notify(t('widgets.unsupported'), 'error');
    }
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  }
}

async function duplicate(folder) {
  try {
    await ctx.duplicateFolder(folder.id);
    ctx.notify(t('toast.duplicated'), 'ok');
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  }
}

async function remove(folder) {
  if (!(await askConfirm(t('folders.delete.confirm', { name: folder.name }), t('common.delete')))) return;
  try {
    await ctx.deleteFolder(folder.id);
    ctx.notify(t('toast.deleted'), 'ok');
  } catch (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  }
}

function move(folder, dir) {
  const ids = folders.value.map(function (f) {
    return f.id;
  });
  const idx = ids.indexOf(folder.id);
  const to = idx + dir;
  if (idx < 0 || to < 0 || to >= ids.length) return;
  ids.splice(idx, 1);
  ids.splice(to, 0, folder.id);
  ctx.reorderFolders(ids).catch(function (e) {
    ctx.notify(t('toast.error', { error: String(e) }), 'error');
  });
}
</script>

<template>
  <div>
    <FolderScreen v-if="state.screenFolderId" />
    <FolderEditor v-if="editing" :folder="editing" />

    <template v-else>
      <div class="row between" style="margin: 4px 0 10px">
        <h2 style="margin: 0; font-size: 17px">{{ t('folders.title') }}</h2>
        <button class="btn primary" type="button" @click="createFolder">
          + {{ t('folders.new') }}
        </button>
      </div>

      <div v-if="folders.length === 0" class="card empty-state">
        <h3>{{ t('folders.empty.title') }}</h3>
        <p class="hint">{{ t('folders.empty.text') }}</p>
        <button class="btn primary" type="button" style="margin-top: 8px" @click="createFolder">
          + {{ t('folders.new') }}
        </button>
      </div>

      <div v-for="(folder, idx) in folders" :key="folder.id" class="card folder-card">
        <div class="folder-card-body">
          <div class="row between" style="gap: 8px">
            <span class="folder-card-name">{{ folder.name }}</span>
            <span class="chip">{{ t('folders.count', { n: folder.apps.length }) }}</span>
          </div>
          <div class="row wrap" style="gap: 6px">
            <span class="badge">{{ folder.layout.columns }}×{{ folder.layout.rows || '∞' }}</span>
            <span class="chip">
              <span class="swatch" style="width: 10px; height: 10px; border: 0" :style="{ background: folder.icons.tint.mode === 'custom' ? folder.icons.tint.color : (folder.icons.tint.mode === 'auto' ? state.systemTheme.accent : 'transparent') }"></span>
              {{ tintCaption(folder) }}
            </span>
          </div>
          <div class="folder-card-actions">
            <button class="btn small primary" type="button" @click="ctx.openFolder(folder.id)">
              {{ t('folders.edit') }}
            </button>
            <button class="btn small" type="button" @click="pin(folder)">
              {{ t('folders.pin') }}
            </button>
            <button class="btn small" type="button" @click="duplicate(folder)">
              {{ t('folders.duplicate') }}
            </button>
            <button class="btn small icon" type="button" :title="t('common.up')" :disabled="idx === 0" @click="move(folder, -1)">↑</button>
            <button class="btn small icon" type="button" :title="t('common.down')" :disabled="idx === folders.length - 1" @click="move(folder, 1)">↓</button>
            <button class="btn small danger" type="button" @click="remove(folder)">
              {{ t('common.delete') }}
            </button>
          </div>
        </div>
      </div>
    </template>
  </div>
</template>
