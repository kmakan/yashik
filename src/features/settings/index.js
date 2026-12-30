// Фича «Настройки»: язык, тема интерфейса, поведение и «О приложении».
import SettingsView from './SettingsView.vue';

export default {
  id: 'settings',
  order: 50,
  titleKey: 'tab.settings',
  icon: 'settings',
  view: SettingsView,
};
