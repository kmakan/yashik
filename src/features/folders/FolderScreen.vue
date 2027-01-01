<script setup>
// Полноэкранная папка: открывается коротким тапом по пустому месту виджета
// (как системная папка лаунчера). Иконки фиксированного стандартного размера
// (48 dp — размер иконки по умолчанию), сетка 4 колонки; если приложений
// больше, чем помещается, содержимое прокручивается.
import { computed, inject } from 'vue';

const ctx = inject('yashik');
const t = ctx.t;
const state = ctx.state;

const ICON_PX = 48; // стандартный размер иконки (дефолт 48 dp)
const ICON_RENDER_PX = 192; // растровый размер для чёткости

const folder = computed(function () {
  if (!state.screenFolderId) return null;
  return ctx.findFolder(state.screenFolderId);
});

const apps = computed(function () {
  return folder.value ? folder.value.apps : [];
});

function iconUrl(app) {
  return ctx.native.iconDataUrl(app.package, app.activity || '', ICON_RENDER_PX);
}

function launch(app) {
  ctx.native.launchApp(app.package, app.activity || '');
}

function edit() {
  const id = state.screenFolderId;
  ctx.closeFolderScreen();
  if (id) ctx.openFolder(id);
}
</script>

<template>
  <div v-if="folder" class="fscreen">
    <div class="fscreen-bar">
      <span class="fscreen-name">{{ folder.name }}</span>
      <div class="fscreen-btns">
        <button class="btn small" type="button" @click="edit">{{ t('folders.edit') }}</button>
        <button class="btn small" type="button" @click="ctx.closeFolderScreen()">{{ t('common.close') }}</button>
      </div>
    </div>
    <div class="fscreen-body">
      <div class="fscreen-grid">
        <button
          v-for="app in apps"
          :key="app.package + '|' + (app.activity || '')"
          class="fscreen-cell"
          type="button"
          @click="launch(app)"
        >
          <img class="fscreen-icon" :src="iconUrl(app)" :width="ICON_PX" :height="ICON_PX" alt="" />
          <span class="fscreen-label">{{ app.label }}</span>
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.fscreen {
  position: fixed;
  left: 0;
  right: 0;
  top: 0;
  bottom: 0;
  z-index: 45;
  display: flex;
  flex-direction: column;
  background: var(--bg);
  /* Не залезаем на верхнюю шторку: начинаем ниже статус-бара */
  padding-top: var(--inset-top, 0px);
  padding-bottom: var(--inset-bottom, 0px);
}
.fscreen-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 12px 16px 8px;
}
.fscreen-name {
  font-size: 17px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.fscreen-btns {
  display: flex;
  gap: 6px;
  flex: 0 0 auto;
}
.fscreen-body {
  flex: 1 1 auto;
  overflow-y: auto;
  -webkit-overflow-scrolling: touch;
  padding: 4px 10px 16px;
}
.fscreen-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  row-gap: 14px;
  column-gap: 4px;
}
.fscreen-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  background: transparent;
  border: 0;
  padding: 6px 2px;
  color: inherit;
  font: inherit;
  cursor: pointer;
}
.fscreen-cell:active {
  background: var(--bg-hover);
  border-radius: 12px;
}
.fscreen-icon {
  display: block;
}
.fscreen-label {
  font-size: 11px;
  line-height: 1.2;
  color: var(--text-dim);
  max-width: 100%;
  text-align: center;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
