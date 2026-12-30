// Фича «Виджет»: закрепление папки на главном экране и список виджетов.
import WidgetsView from './WidgetsView.vue';

export default {
  id: 'widgets',
  order: 30,
  titleKey: 'tab.widgets',
  icon: 'widget',
  view: WidgetsView,
};
