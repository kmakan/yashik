// Реестр фич — ЕДИНСТВЕННОЕ место, которое знает все фичи.
// Порядок вкладок задаётся полем order. Фичи не импортируют друг друга.
import folders from '../features/folders/index.js';
import tint from '../features/tint/index.js';
import widgets from '../features/widgets/index.js';
import backup from '../features/backup/index.js';
import settings from '../features/settings/index.js';

export const FEATURES = [folders, tint, widgets, backup, settings]
  .slice()
  .sort(function (a, b) {
    return a.order - b.order;
  });
