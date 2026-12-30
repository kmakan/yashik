<script setup>
// Выбор приложений из установленных на Android. Список и иконки даёт нативный мост.
import { computed, inject, onMounted, reactive, ref } from 'vue';

const ctx = inject('yashik');
const t = ctx.t;

const props = defineProps({
  selected: { type: Array, default: function () { return []; } },
});
const emit = defineEmits(['add', 'close']);

const MAX_APPS = 60;
const query = ref('');
const allApps = ref([]);
const icons = reactive({});
const loaded = ref(false);

function keyOf(app) {
  return app.package + '/' + app.activity;
}

const selectedKeys = computed(function () {
  const set = {};
  for (let i = 0; i < props.selected.length; i++) {
    set[keyOf(props.selected[i])] = true;
  }
  return set;
});

const filtered = computed(function () {
  const q = query.value.trim().toLowerCase();
  const list = allApps.value;
  if (!q) return list.slice(0, 200);
  return list.filter(function (a) {
    return (
      String(a.label).toLowerCase().indexOf(q) >= 0 ||
      String(a.package).toLowerCase().indexOf(q) >= 0
    );
  }).slice(0, 200);
});

const full = computed(function () {
  return props.selected.length >= MAX_APPS;
});

function loadIcons(list) {
  let i = 0;
  function chunk() {
    const end = Math.min(i + 10, list.length);
    for (; i < end; i++) {
      const app = list[i];
      const k = keyOf(app);
      if (icons[k] === undefined) {
        let url = '';
        try {
          url = ctx.native.iconDataUrl(app.package, app.activity, 96);
        } catch (e) {
          url = '';
        }
        icons[k] = url;
      }
    }
    if (i < list.length) setTimeout(chunk, 0);
  }
  chunk();
}

onMounted(function () {
  try {
    allApps.value = ctx.native.listApps() || [];
  } catch (e) {
    allApps.value = [];
  }
  loaded.value = true;
  loadIcons(allApps.value);
});

function add(app) {
  if (full.value) {
    ctx.notify(t('editor.apps.max', { max: MAX_APPS }), 'error');
    return;
  }
  if (selectedKeys.value[keyOf(app)]) return;
  emit('add', { package: app.package, activity: app.activity, label: app.label || '' });
}
</script>

<template>
  <div class="card" style="margin-top: 10px">
    <div class="row between">
      <strong>{{ t('editor.apps.add') }}</strong>
      <button class="btn small ghost" type="button" @click="emit('close')">{{ t('common.close') }}</button>
    </div>

    <div v-if="!ctx.native.isAndroid" class="hint" style="margin-top: 8px">
      {{ t('editor.apps.notAndroid') }}
    </div>

    <template v-else>
      <div class="field" style="margin-top: 8px">
        <input
          v-model="query"
          class="field-input"
          type="search"
          :placeholder="t('editor.apps.searchPlaceholder')"
        />
      </div>

      <div v-if="!loaded" class="hint">{{ t('common.loading') }}</div>
      <div v-else-if="filtered.length === 0" class="hint">{{ t('editor.apps.empty') }}</div>

      <div class="app-list">
        <div v-for="app in filtered" :key="keyOf(app)" class="app-row">
          <img v-if="icons[keyOf(app)]" class="app-icon" :src="icons[keyOf(app)]" alt="" />
          <span v-else class="app-icon placeholder">{{ (app.label || '?').slice(0, 1) }}</span>
          <div class="grow">
            <div class="app-label">{{ app.label }}</div>
            <div class="app-pkg">{{ app.package }}</div>
          </div>
          <button
            v-if="selectedKeys[keyOf(app)]"
            class="btn small ghost"
            type="button"
            disabled
          >
            ✓ {{ t('editor.apps.inFolder') }}
          </button>
          <button v-else class="btn small" type="button" :disabled="full" @click="add(app)">
            {{ t('common.add') }}
          </button>
        </div>
      </div>
    </template>
  </div>
</template>
