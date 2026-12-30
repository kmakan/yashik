// Мини-тосты (не фича, общий UI-примитив).

import { reactive } from 'vue';

export function createToast() {
  const box = reactive({ items: [] });
  let seq = 1;
  function show(text, kind) {
    const id = seq++;
    box.items.push({ id, text, kind: kind || 'info' });
    setTimeout(function () {
      for (let i = 0; i < box.items.length; i++) {
        if (box.items[i].id === id) {
          box.items.splice(i, 1);
          break;
        }
      }
    }, 2600);
  }
  return { box, show };
}
