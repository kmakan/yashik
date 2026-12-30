// Модальное подтверждение внутри приложения.
// window.confirm() в Android WebView показывает кнопки на языке системы
// («CANCEL»/«OK» даже при русском интерфейсе), поэтому свой диалог.

import { reactive } from 'vue';

export const confirmBox = reactive({
  open: false,
  text: '',
  ok: '',
  resolve: null,
});

// Показать диалог и вернуть Promise<boolean>: true — пользователь подтвердил.
export function askConfirm(text, okLabel) {
  return new Promise(function (resolve) {
    confirmBox.text = text || '';
    confirmBox.ok = okLabel || '';
    confirmBox.resolve = resolve;
    confirmBox.open = true;
  });
}

// Закрыть диалог (клик по кнопке или фону).
export function answerConfirm(value) {
  const resolve = confirmBox.resolve;
  confirmBox.open = false;
  confirmBox.resolve = null;
  if (resolve) resolve(!!value);
}
