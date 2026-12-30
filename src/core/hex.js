// Быстрая проверка HEX для полей ввода (та же семантика, что yashik-theme::parse_hex).
// Окончательная нормализация всё равно происходит в Rust при сохранении.

export function parseHex(input) {
  let s = String(input || '').trim();
  if (s.charAt(0) === '#') s = s.slice(1);
  s = s.trim();
  if (s.length === 3) {
    let out = '#';
    for (let i = 0; i < 3; i++) {
      const c = s.charAt(i);
      if (!/^[0-9a-fA-F]$/.test(c)) return null;
      out += c + c;
    }
    return out.toUpperCase();
  }
  if (s.length !== 6) return null;
  if (!/^[0-9a-fA-F]{6}$/.test(s)) return null;
  return '#' + s.toUpperCase();
}

export function isHex(input) {
  return parseHex(input) !== null;
}

// '#RRGGBBAA' → CSS rgba(...) для превью.
export function argbToCss(argb) {
  const s = String(argb || '');
  if (!/^#[0-9a-fA-F]{8}$/.test(s)) {
    if (/^#[0-9a-fA-F]{6}$/.test(s)) return s;
    return 'transparent';
  }
  const a = parseInt(s.slice(1, 3), 16) / 255;
  const r = parseInt(s.slice(3, 5), 16);
  const g = parseInt(s.slice(5, 7), 16);
  const b = parseInt(s.slice(7, 9), 16);
  return 'rgba(' + r + ', ' + g + ', ' + b + ', ' + Math.round(a * 1000) / 1000 + ')';
}

// '#RRGGBB' + opacity → rgba(...) для превью.
export function hexAlpha(hex, opacity) {
  const h = parseHex(hex);
  if (!h) return 'transparent';
  const a = Math.max(0, Math.min(1, Number(opacity)));
  const r = parseInt(h.slice(1, 3), 16);
  const g = parseInt(h.slice(3, 5), 16);
  const b = parseInt(h.slice(5, 7), 16);
  return 'rgba(' + r + ', ' + g + ', ' + b + ', ' + Math.round(a * 1000) / 1000 + ')';
}
