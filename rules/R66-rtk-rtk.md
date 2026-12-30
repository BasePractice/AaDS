---
okf_version: 0.2
format: 2
type: Rule
number: R66
kind: agent
group: recommended
state: active
title: "rtk: команды через rtk, экономия и восстановление"
author: agent
model: rtk/glm
source: task
source_ref: "ANAL-227, инвентаризация ANAL-211"
common: true
version: 1
global: true
generated:
  by: agent/rtk/glm
  at: 2026-11-05T16:49:45Z
published: 2026-11-05T16:49:45Z
created: 2026-11-05T16:49:37Z
updated: 2026-11-05T16:49:45Z
anal:
  project: 0
  id: 4916
  version: 1
checksum: sha256:779085ef627b57f315faa80bdfcc7cd4f0158e8b70a1702e6258920d99960706
---

На машине установлен `rtk`: плагин сессии переписывает команды оболочки так, что чтение файлов и поиск идут через него, а не через `cat`/`grep` целиком — это экономит токены.

- Переписывание уже включено плагином сессии; руками ничего ставить не надо.
- Экономию по текущему дереву смотрит `rtk gain -p`, восстановление обрезанного вывода — `rtk recall`: если вывод команды обрезан с пометкой `rtk recall`, полное содержимое берётся этой командой, а не повтором с другими флагами.
- Отключить переписывание на случай отладки — `RTK_DISABLED=1` в окружении команды.
- `rtk` не переписывает ворота и сторожа: `scripts/check_*.py`, `events-watch.py` и прочие скрипты проекта запускаются как есть, подмены их вывода нет.
