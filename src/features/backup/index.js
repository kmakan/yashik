// Фича «Бэкап»: экспорт/импорт JSON и сброс.
import BackupView from './BackupView.vue';

export default {
  id: 'backup',
  order: 40,
  titleKey: 'tab.backup',
  icon: 'backup',
  view: BackupView,
};
