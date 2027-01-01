// Скины (пресеты оформления) одной папки: сетка, форма, заголовок, подписи,
// иконки. Чистые данные без импортов других фич — применяются к черновику
// редактора целиком по одному нажатию.

export const PRESETS = [
  {
    id: 'material',
    nameKey: 'presets.material',
    swatch: '#A6C8FF',
    layout: { columns: 3, rows: 0, iconSize: 48, gapX: 8, gapY: 8, padding: 8, sort: 'manual', showLabels: false },
    shape: { kind: 'squircle', radius: 28, bgColor: '#273141', bgOpacity: 0.82, borderWidth: 0, borderColor: '#FFFFFF', borderOpacity: 0.2 },
    title: { visible: true, position: 'top', color: '#FFFFFF', size: 13, shadow: true, align: 'left' },
    items: { labelColor: '#FFFFFF', labelSize: 10, labelShadow: true },
    icons: {
      tint: { mode: 'auto', color: '#A6C8FF', silhouette: 'adaptive' },
      tintBg: { kind: 'theme', color: '#273141', opacity: 1 },
      shape: 'system',
      scale: 100,
      opacity: 1,
    },
  },
  {
    id: 'glass',
    nameKey: 'presets.glass',
    swatch: '#7DD3FC',
    layout: { columns: 3, rows: 0, iconSize: 48, gapX: 8, gapY: 10, padding: 10, sort: 'manual', showLabels: false },
    shape: { kind: 'rounded', radius: 32, bgColor: '#161D27', bgOpacity: 0.45, borderWidth: 1, borderColor: '#FFFFFF', borderOpacity: 0.25 },
    title: { visible: true, position: 'top', color: '#FFFFFF', size: 13, shadow: true, align: 'center' },
    items: { labelColor: '#FFFFFF', labelSize: 10, labelShadow: true },
    icons: {
      tint: { mode: 'auto', color: '#A6C8FF', silhouette: 'adaptive' },
      tintBg: { kind: 'transparent', color: '#273141', opacity: 1 },
      shape: 'system',
      scale: 100,
      opacity: 1,
    },
  },
  {
    id: 'minimal',
    nameKey: 'presets.minimal',
    swatch: '#FFFFFF',
    layout: { columns: 4, rows: 0, iconSize: 44, gapX: 6, gapY: 10, padding: 4, sort: 'manual', showLabels: true },
    shape: { kind: 'none', radius: 24, bgColor: '#000000', bgOpacity: 0, borderWidth: 0, borderColor: '#FFFFFF', borderOpacity: 0.2 },
    title: { visible: true, position: 'bottom', color: '#FFFFFF', size: 12, shadow: true, align: 'center' },
    items: { labelColor: '#FFFFFF', labelSize: 10, labelShadow: true },
    icons: {
      tint: { mode: 'auto', color: '#A6C8FF', silhouette: 'alpha' },
      tintBg: { kind: 'transparent', color: '#273141', opacity: 1 },
      shape: 'system',
      scale: 100,
      opacity: 1,
    },
  },
  {
    id: 'neon',
    nameKey: 'presets.neon',
    swatch: '#BEF264',
    layout: { columns: 3, rows: 0, iconSize: 50, gapX: 8, gapY: 8, padding: 10, sort: 'manual', showLabels: false },
    shape: { kind: 'rounded', radius: 28, bgColor: '#0B1020', bgOpacity: 0.75, borderWidth: 2, borderColor: '#BEF264', borderOpacity: 0.9 },
    title: { visible: true, position: 'top', color: '#BEF264', size: 13, shadow: false, align: 'center' },
    items: { labelColor: '#BEF264', labelSize: 10, labelShadow: false },
    icons: {
      tint: { mode: 'custom', color: '#BEF264', silhouette: 'adaptive' },
      tintBg: { kind: 'transparent', color: '#273141', opacity: 1 },
      shape: 'system',
      scale: 100,
      opacity: 1,
    },
  },
  {
    id: 'classic',
    nameKey: 'presets.classic',
    swatch: '#273141',
    layout: { columns: 3, rows: 0, iconSize: 48, gapX: 8, gapY: 6, padding: 8, sort: 'name', showLabels: true },
    shape: { kind: 'rounded', radius: 20, bgColor: '#273141', bgOpacity: 0.9, borderWidth: 0, borderColor: '#FFFFFF', borderOpacity: 0.2 },
    title: { visible: true, position: 'bottom', color: '#FFFFFF', size: 12, shadow: true, align: 'center' },
    items: { labelColor: '#FFFFFF', labelSize: 10, labelShadow: true },
    icons: {
      tint: { mode: 'none', color: '#A6C8FF', silhouette: 'adaptive' },
      tintBg: { kind: 'transparent', color: '#273141', opacity: 1 },
      shape: 'system',
      scale: 100,
      opacity: 1,
    },
  },
];

// Накладывает скин на черновик папки: apps/name/id не трогает.
export function applyPreset(draft, preset) {
  if (!draft || !preset) return draft;
  copyInto(draft.layout, preset.layout);
  // скин задаёт общий отступ — нижний снова равен ему
  draft.layout.paddingBottom = preset.layout.padding;
  copyInto(draft.shape, preset.shape);
  copyInto(draft.title, preset.title);
  copyInto(draft.items, preset.items);
  copyInto(draft.icons.tint, preset.icons.tint);
  copyInto(draft.icons.tintBg, preset.icons.tintBg);
  draft.icons.shape = preset.icons.shape;
  draft.icons.scale = preset.icons.scale;
  draft.icons.opacity = preset.icons.opacity;
  return draft;
}

function copyInto(target, source) {
  if (!target || !source) return;
  const keys = Object.keys(source);
  for (let i = 0; i < keys.length; i++) {
    target[keys[i]] = source[keys[i]];
  }
}
