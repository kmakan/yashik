// Фича «Иконки»: глобальный цвет иконок по умолчанию (для новых папок).
import TintView from './TintView.vue';

export default {
  id: 'tint',
  order: 20,
  titleKey: 'tab.tint',
  icon: 'palette',
  view: TintView,
};
