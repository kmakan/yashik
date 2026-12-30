// ГЕЙТ МОДУЛЬНОЙ АРХИТЕКТУРЫ YASHIK.
//
// Правило: фичи в src/features/<name>/ независимы. Файл фичи может
// импортировать только:
//   * vue / пакеты,
//   * собственные файлы (./, ../<same-feature>),
//   * общие слои: src/core, src/ui, src/locales, src/themes.
// Запрещено:
//   * импорт из другой фичи (src/features/<other>/...),
//   * импорт реестра фич (src/app/registry.js) и App.vue,
//   * импорт из нативных/сборочных каталогов.
// Так правка одной фичи физически не может сломать другую: связь только через
// ctx (provide/inject) и реестр.
//
// Запуск: node scripts/module-boundary-gate.mjs
import { readdirSync, statSync, readFileSync, existsSync } from 'node:fs';
import path from 'node:path';

const HERE = import.meta.dirname;
const ROOT = path.resolve(HERE, '..');
const SRC = path.join(ROOT, 'src');
const FEATURES = path.join(SRC, 'features');
const SHARED = ['core', 'ui', 'locales', 'themes', 'app'];

const IMPORT_RE = /(?:^|\n)\s*import\s+(?:[\s\S]*?\s+from\s+)?['"]([^'"]+)['"]/g;
const EXPORT_FROM_RE = /(?:^|\n)\s*export\s+[\s\S]*?\s+from\s+['"]([^'"]+)['"]/g;
const DYNAMIC_RE = /import\(\s*['"]([^'"]+)['"]\s*\)/g;

function collect(dir, out) {
  for (const name of readdirSync(dir)) {
    const full = path.join(dir, name);
    const st = statSync(full);
    if (st.isDirectory()) collect(full, out);
    else if (/\.(js|vue)$/.test(name)) out.push(full);
  }
  return out;
}

function importsOf(code) {
  const found = [];
  for (const re of [IMPORT_RE, EXPORT_FROM_RE, DYNAMIC_RE]) {
    re.lastIndex = 0;
    let m;
    while ((m = re.exec(code)) !== null) {
      const spec = m[1];
      // импорты из шаблона Vue (строки в <script setup> уже покрыты)
      found.push(spec);
    }
  }
  return found;
}

const featureNames = existsSync(FEATURES)
  ? readdirSync(FEATURES).filter((n) => statSync(path.join(FEATURES, n)).isDirectory())
  : [];

const violations = [];
const files = collect(FEATURES, []);

for (const file of files) {
  const rel = path.relative(SRC, file);
  const parts = rel.split(path.sep); // features, <name>, ...
  const self = parts[1];
  const code = readFileSync(file, 'utf8');
  for (const spec of importsOf(code)) {
    if (!spec.startsWith('.')) continue; // внешние пакеты (vue, @tauri-apps/...)
    const resolved = path.resolve(path.dirname(file), spec);
    const relResolved = path.relative(SRC, resolved);
    if (relResolved.startsWith('..') || path.isAbsolute(relResolved)) {
      violations.push({ file: rel, spec, reason: 'выход за пределы src/' });
      continue;
    }
    const rparts = relResolved.split(path.sep);
    if (rparts[0] === 'features') {
      const target = rparts[1];
      if (target !== self) {
        violations.push({ file: rel, spec, reason: 'импорт из чужой фичи: ' + target });
      }
    } else if (rparts[0] === 'app') {
      violations.push({ file: rel, spec, reason: 'фича не имеет права читать реестр фич' });
    } else if (rparts[0] === 'App.vue') {
      violations.push({ file: rel, spec, reason: 'фича не имеет права импортировать App.vue' });
    } else if (SHARED.indexOf(rparts[0]) < 0) {
      violations.push({ file: rel, spec, reason: 'неизвестный общий слой: ' + rparts[0] });
    }
  }
}

if (violations.length > 0) {
  console.error('✗ Границы модулей Yashik нарушены:');
  for (const v of violations) {
    console.error('  ' + v.file + ' → ' + v.spec + '  (' + v.reason + ')');
  }
  process.exit(1);
}

console.log(
  'Границы модулей Yashik: ' + files.length + ' файлов фич (' + featureNames.length + ' фич: ' +
    featureNames.join(', ') + ') — межфичевых импортов нет'
);
