// Гейт словарей: ru.js и en.js должны иметь одинаковые ключи, а все литералы
// t('ключ') в src/ — существовать в обоих словарях.
// Запуск: node scripts/locale-parity-gate.mjs
import { readdirSync, statSync, readFileSync } from 'node:fs';
import path from 'node:path';

const HERE = import.meta.dirname;
const ROOT = path.resolve(HERE, '..');
const SRC = path.join(ROOT, 'src');

function keysOf(file) {
  const code = readFileSync(file, 'utf8');
  const re = /^\s*'([a-zA-Z0-9_.-]+)'\s*:/gm;
  const set = new Set();
  let m;
  while ((m = re.exec(code)) !== null) set.add(m[1]);
  return set;
}

const ru = keysOf(path.join(SRC, 'locales', 'ru.js'));
const en = keysOf(path.join(SRC, 'locales', 'en.js'));

const problems = [];
for (const k of ru) if (!en.has(k)) problems.push('нет в en.js: ' + k);
for (const k of en) if (!ru.has(k)) problems.push('нет в ru.js: ' + k);

function collect(dir, out) {
  for (const name of readdirSync(dir)) {
    const full = path.join(dir, name);
    const st = statSync(full);
    if (st.isDirectory()) collect(full, out);
    else if (/\.(js|vue)$/.test(name)) out.push(full);
  }
  return out;
}

const USED_RE = /\bt\(\s*'([a-zA-Z0-9_.-]+)'/g;
for (const file of collect(SRC, [])) {
  if (file.indexOf(path.sep + 'locales' + path.sep) >= 0) continue;
  const code = readFileSync(file, 'utf8');
  let m;
  USED_RE.lastIndex = 0;
  while ((m = USED_RE.exec(code)) !== null) {
    const key = m[1];
    if (ru.has(key) === false) {
      problems.push(path.relative(ROOT, file) + ': ключ «' + key + '» отсутствует в ru.js');
    }
  }
}

if (problems.length > 0) {
  console.error('✗ Словари Yashik не сходятся:');
  for (const p of problems) console.error('  ' + p);
  process.exit(1);
}

console.log('Словари Yashik: ru=' + ru.size + ', en=' + en.size + ' ключей, литералы t() существуют');
