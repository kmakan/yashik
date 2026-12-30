// Темы интерфейса Ящика: только CSS-переменные, без логики.
// Палитра согласована с иконкой приложения (#273141 / #A6C8FF).

const BASE = Object.freeze({
  '--font-sans': "system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif",
  '--radius-lg': '14px',
  '--radius-md': '10px',
  '--radius-sm': '7px',
  '--radius-full': '9999px',
});

export const THEMES = Object.freeze({
  dark: {
    vars: Object.assign({}, BASE, {
      'color-scheme': 'dark',
      '--bg': '#0d1117',
      '--bg-elev': '#161d27',
      '--bg-elev-2': '#1e2836',
      '--bg-input': '#111925',
      '--bg-hover': '#223043',
      '--border': 'rgba(166, 200, 255, 0.14)',
      '--border-strong': 'rgba(166, 200, 255, 0.3)',
      '--text': '#e8eef7',
      '--text-dim': '#93a4ba',
      '--text-muted': '#66788f',
      '--accent': '#A6C8FF',
      '--accent-strong': '#7FB0FF',
      '--accent-contrast': '#0d1626',
      '--accent-soft': 'rgba(166, 200, 255, 0.14)',
      '--danger': '#ff8f8f',
      '--danger-soft': 'rgba(255, 143, 143, 0.14)',
      '--ok': '#7ee2a8',
      '--warn': '#f3c96b',
      '--shadow': '0 8px 24px rgba(0, 0, 0, 0.45)',
    }),
  },
  light: {
    vars: Object.assign({}, BASE, {
      'color-scheme': 'light',
      '--bg': '#f4f6fa',
      '--bg-elev': '#ffffff',
      '--bg-elev-2': '#eef2f8',
      '--bg-input': '#ffffff',
      '--bg-hover': '#e4ebf5',
      '--border': 'rgba(25, 45, 80, 0.12)',
      '--border-strong': 'rgba(25, 45, 80, 0.26)',
      '--text': '#14202f',
      '--text-dim': '#4b5d75',
      '--text-muted': '#7a8aa0',
      '--accent': '#2f6fd0',
      '--accent-strong': '#1f59b0',
      '--accent-contrast': '#ffffff',
      '--accent-soft': 'rgba(47, 111, 208, 0.12)',
      '--danger': '#c0392b',
      '--danger-soft': 'rgba(192, 57, 43, 0.1)',
      '--ok': '#1e8e4e',
      '--warn': '#a36b00',
      '--shadow': '0 8px 24px rgba(20, 32, 47, 0.12)',
    }),
  },
});

export function applyTheme(mode) {
  let resolved = mode;
  if (!resolved || resolved === 'system') {
    let prefersDark = true;
    try {
      prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
    } catch (e) {
      prefersDark = true;
    }
    resolved = prefersDark ? 'dark' : 'light';
  }
  if (!THEMES[resolved]) resolved = 'dark';
  const vars = THEMES[resolved].vars;
  const root = document.documentElement;
  root.setAttribute('data-theme', resolved);
  const keys = Object.keys(vars);
  for (let i = 0; i < keys.length; i++) {
    root.style.setProperty(keys[i], vars[keys[i]]);
  }
  return resolved;
}
