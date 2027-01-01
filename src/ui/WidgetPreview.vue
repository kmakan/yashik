<script setup>
// Живой предпросмотр папки-виджета: сетка, фон, форма, подписи, тонировка.
// Тонировка в превью повторяет нативную: цветной слой маской из иконки (альфа)
// + фон под иконкой. Точный результат на устройстве рисует Kotlin-рендерер.
import { computed, inject } from 'vue';
import { hexAlpha, argbToCss } from '../core/hex.js';

const ctx = inject('yashik');
const t = ctx.t;

const props = defineProps({
  folder: { type: Object, required: true },
  resolved: { type: Object, default: null },
});

const iconCache = {};
function iconUrl(app) {
  const key = app.package + '/' + app.activity;
  if (iconCache[key] === undefined) {
    let url = '';
    try {
      url = ctx.native.iconDataUrl(app.package, app.activity, 96);
    } catch (e) {
      url = '';
    }
    iconCache[key] = url;
  }
  return iconCache[key];
}

const maskCache = {};
// Маска-силуэт с устройства (как реально красит виджет). На десктопе пусто —
// превью откатывается к CSS-маске по иконке.
function silhouetteUrl(app) {
  const silhouette = icons.value.tint.silhouette || 'adaptive';
  const key = app.package + '/' + app.activity + '/' + silhouette;
  if (maskCache[key] === undefined) {
    let url = '';
    try {
      url = ctx.native.silhouetteDataUrl(app.package, app.activity, 96, silhouette) || '';
    } catch (e) {
      url = '';
    }
    maskCache[key] = url || iconUrl(app);
  }
  return maskCache[key];
}

const apps = computed(function () {
  const list = props.folder.apps || [];
  if (props.folder.layout.sort === 'name' || props.folder.layout.sort === 'nameDesc') {
    const sorted = list.slice();
    const desc = props.folder.layout.sort === 'nameDesc';
    sorted.sort(function (a, b) {
      const ka = String(a.label || a.package).toLowerCase();
      const kb = String(b.label || b.package).toLowerCase();
      if (ka < kb) return desc ? 1 : -1;
      if (ka > kb) return desc ? -1 : 1;
      return 0;
    });
    return sorted;
  }
  return list;
});

const layout = computed(function () {
  return props.folder.layout;
});
const shape = computed(function () {
  return props.folder.shape;
});
const icons = computed(function () {
  return props.folder.icons;
});

const padPx = computed(function () {
  return Number(layout.value.padding) + 6;
});

const padBottomPx = computed(function () {
  const pb = layout.value.paddingBottom;
  const n = pb === undefined || pb === null ? layout.value.padding : pb;
  return Number(n) + 6;
});

const boxStyle = computed(function () {
  const s = shape.value;
  const style = {
    padding: padPx.value + 'px ' + padPx.value + 'px ' + padBottomPx.value + 'px ' + padPx.value + 'px',
    background: 'transparent',
    border: '0 solid transparent',
    boxShadow: '0 10px 26px rgba(0, 0, 0, 0.35)',
  };
  if (s.kind !== 'none') {
    style.background = hexAlpha(s.bgColor, s.bgOpacity);
    if (s.borderWidth > 0) {
      style.border = s.borderWidth + 'px solid ' + hexAlpha(s.borderColor, s.borderOpacity);
    }
  }
  if (s.kind === 'rounded') style.borderRadius = s.radius + 'px';
  else if (s.kind === 'squircle') style.borderRadius = Math.round(s.radius * 1.35) + 'px';
  else if (s.kind === 'circle') style.borderRadius = '50%';
  else if (s.kind === 'pill') style.borderRadius = '999px';
  else style.borderRadius = '0';
  if (s.kind === 'pin') {
    // Метка: капля (круг + острый конец вниз), как пин на карте.
    const pin =
      'url("data:image/svg+xml;utf8,<svg xmlns=\'http://www.w3.org/2000/svg\'' +
      ' viewBox=\'0 0 100 130\' preserveAspectRatio=\'none\'>' +
      '<path d=\'M50 0a50 50 0 0 1 50 50c0 32-22 55-50 80C22 105 0 82 0 50A50 50 0 0 1 50 0z\' fill=\'%23000\'/>' +
      '</svg>")';
    style.WebkitMaskImage = pin;
    style.maskImage = pin;
    style.WebkitMaskSize = '100% 100%';
    style.maskSize = '100% 100%';
    style.WebkitMaskRepeat = 'no-repeat';
    style.maskRepeat = 'no-repeat';
  }
  return style;
});

const gridStyle = computed(function () {
  const l = layout.value;
  const cols = Number(l.columns) || 1;
  return {
    display: 'grid',
    gridTemplateColumns: 'repeat(' + cols + ', ' + l.iconSize + 'px)',
    columnGap: l.gapX + 'px',
    rowGap: l.gapY + 'px',
    justifyItems: 'center',
    alignItems: 'start',
  };
});

const titleStyle = computed(function () {
  const ti = props.folder.title;
  const style = {
    color: ti.color,
    fontSize: ti.size + 'px',
    textAlign: ti.align,
    textShadow: ti.shadow ? '0 1px 3px rgba(0,0,0,0.65)' : 'none',
  };
  return style;
});

function iconBoxStyle() {
  const l = layout.value;
  const size = Math.round((l.iconSize * Number(icons.value.scale || 100)) / 100);
  const shape = icons.value.shape;
  let radius = '22%';
  if (shape === 'circle' || shape === 'system') radius = '50%';
  else if (shape === 'squircle') radius = '30%';
  const style = {
    width: size + 'px',
    height: size + 'px',
    opacity: Number(icons.value.opacity == null ? 1 : icons.value.opacity),
    borderRadius: radius,
    overflow: 'hidden',
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    flex: '0 0 auto',
  };
  return style;
}

function iconShapeStyle() {
  const s = icons.value.shape;
  if (s === 'circle' || s === 'system') return { borderRadius: '50%' };
  if (s === 'rounded') return { borderRadius: '22%' };
  if (s === 'squircle') return { borderRadius: '30%' };
  return { borderRadius: '22%' };
}

function tintEnabled() {
  return !!(props.resolved && props.resolved.enabled && props.resolved.color);
}

function iconBgColor() {
  if (!tintEnabled()) return 'transparent';
  if (!props.resolved.background) return 'transparent';
  return argbToCss(props.resolved.background);
}

function tintColor() {
  return props.resolved && props.resolved.color ? props.resolved.color : '#A6C8FF';
}

function labelStyle() {
  const it = props.folder.items;
  return {
    fontSize: it.labelSize + 'px',
    color: it.labelColor,
    textShadow: it.labelShadow ? '0 1px 2px rgba(0,0,0,0.7)' : 'none',
  };
}

function onImgError(ev) {
  ev.target.style.display = 'none';
}

defineExpose({ iconCache });
</script>

<template>
  <div class="preview-stage">
    <div class="widget-box" :style="boxStyle">
      <div
        v-if="folder.title.visible && folder.title.position === 'top'"
        class="widget-title"
        :style="titleStyle"
      >
        {{ folder.name || t('editor.title.new') }}
      </div>

      <div v-if="apps.length === 0" class="widget-empty" :style="{ width: layout.columns * layout.iconSize + 'px', minHeight: layout.iconSize + 'px' }">
        {{ t('editor.apps.empty') }}
      </div>

      <div v-else :style="gridStyle">
        <div v-for="app in apps" :key="app.package + '/' + app.activity" class="widget-item">
          <div :style="Object.assign({}, iconBoxStyle(), tintEnabled() ? { background: iconBgColor() } : iconShapeStyle())">
            <template v-if="tintEnabled()">
              <div
                v-if="silhouetteUrl(app)"
                :style="{
                  width: '78%',
                  height: '78%',
                  background: tintColor(),
                  WebkitMaskImage: 'url(' + silhouetteUrl(app) + ')',
                  maskImage: 'url(' + silhouetteUrl(app) + ')',
                  WebkitMaskSize: 'contain',
                  maskSize: 'contain',
                  WebkitMaskRepeat: 'no-repeat',
                  maskRepeat: 'no-repeat',
                  WebkitMaskPosition: 'center',
                  maskPosition: 'center',
                }"
              ></div>
              <span v-else class="small" :style="{ color: tintColor(), fontWeight: 700 }">{{ (app.label || app.package || '?').slice(0, 1).toUpperCase() }}</span>
            </template>
            <template v-else>
              <img
                v-if="iconUrl(app)"
                :src="iconUrl(app)"
                alt=""
                style="width: 100%; height: 100%; object-fit: contain"
                @error="onImgError"
              />
              <span v-else class="small muted" style="font-weight: 700">{{ (app.label || app.package || '?').slice(0, 1).toUpperCase() }}</span>
            </template>
          </div>
          <div v-if="layout.showLabels" class="widget-item-label" :style="labelStyle()">
            {{ app.label || app.package }}
          </div>
        </div>
      </div>

      <div
        v-if="folder.title.visible && folder.title.position === 'bottom'"
        class="widget-title"
        :style="titleStyle"
      >
        {{ folder.name || t('editor.title.new') }}
      </div>
    </div>
  </div>
</template>
