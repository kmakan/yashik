// Контрактные тесты скинов: значения в пределах модели и применение к черновику.
import test from 'node:test';
import assert from 'node:assert/strict';
import { PRESETS, applyPreset } from '../src/features/folders/presets.js';

test('PRESETS: уникальные id, подписи и swatch', () => {
  const ids = new Set();
  for (const p of PRESETS) {
    assert.ok(!ids.has(p.id), 'дубль id ' + p.id);
    ids.add(p.id);
    assert.ok(p.nameKey.startsWith('presets.'));
    assert.match(p.swatch, /^#[0-9A-Fa-f]{6}$/);
  }
  assert.ok(PRESETS.length >= 5);
});

test('PRESETS: значения в пределах ограничений модели', () => {
  for (const p of PRESETS) {
    assert.ok(p.layout.columns >= 1 && p.layout.columns <= 8);
    assert.ok(p.layout.rows >= 0 && p.layout.rows <= 12);
    assert.ok(p.layout.iconSize >= 28 && p.layout.iconSize <= 96);
    assert.ok(p.layout.gapX >= 0 && p.layout.gapX <= 32);
    assert.ok(p.layout.gapY >= 0 && p.layout.gapY <= 32);
    assert.ok(p.layout.padding >= 0 && p.layout.padding <= 32);
    assert.ok(p.shape.radius >= 0 && p.shape.radius <= 64);
    assert.ok(p.shape.bgOpacity >= 0 && p.shape.bgOpacity <= 1);
    assert.ok(p.shape.borderWidth >= 0 && p.shape.borderWidth <= 8);
    assert.ok(p.title.size >= 8 && p.title.size <= 28);
    assert.ok(p.items.labelSize >= 8 && p.items.labelSize <= 20);
    assert.ok(p.icons.scale >= 40 && p.icons.scale <= 160);
    assert.ok(p.icons.opacity >= 0.2 && p.icons.opacity <= 1);
    assert.ok(['auto', 'custom', 'none'].includes(p.icons.tint.mode));
    assert.ok(['adaptive', 'alpha', 'luma'].includes(p.icons.tint.silhouette));
    assert.ok(['transparent', 'theme', 'custom'].includes(p.icons.tintBg.kind));
  }
});

test('applyPreset: применяет скин и не трогает приложения', () => {
  const draft = {
    id: 'f1',
    name: 'Моя папка',
    apps: [{ package: 'a.b', activity: '.Main', label: 'A' }],
    layout: { columns: 1 },
    shape: { kind: 'rounded' },
    title: { visible: false },
    items: { labelColor: '#000000' },
    icons: { tint: {}, tintBg: {}, shape: 'system', scale: 100, opacity: 1 },
  };
  const neon = PRESETS.find((p) => p.id === 'neon');
  applyPreset(draft, neon);
  assert.equal(draft.name, 'Моя папка');
  assert.equal(draft.apps.length, 1);
  assert.equal(draft.layout.columns, 3);
  assert.equal(draft.shape.kind, 'rounded');
  assert.equal(draft.icons.tint.mode, 'custom');
  assert.equal(draft.icons.tint.color, '#BEF264');
  assert.equal(draft.icons.scale, 100);
});
