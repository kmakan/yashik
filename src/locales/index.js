// Локализация: ru/en, реактивная смена языка без перезагрузки.
import { reactive } from 'vue';
import ru from './ru.js';
import en from './en.js';

const DICTS = { ru, en };

export function createI18n(initial) {
  const box = reactive({ locale: DICTS[initial] ? initial : 'ru' });

  function setLocale(loc) {
    box.locale = DICTS[loc] ? loc : 'ru';
  }

  function t(key, params) {
    const dict = DICTS[box.locale] || ru;
    let text = dict[key];
    if (text === undefined) text = ru[key];
    if (text === undefined) return key;
    if (params) {
      const keys = Object.keys(params);
      for (let i = 0; i < keys.length; i++) {
        const k = keys[i];
        text = text.split('{' + k + '}').join(String(params[k]));
      }
    }
    return text;
  }

  return { box, setLocale, t };
}

export { DICTS };
