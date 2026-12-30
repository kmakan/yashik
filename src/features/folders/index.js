// Фича «Папки»: список папок и редактор. Публичный API фичи — только этот index.js.
import FoldersView from './FoldersView.vue';

export default {
  id: 'folders',
  order: 10,
  titleKey: 'tab.folders',
  icon: 'folder',
  view: FoldersView,
};
