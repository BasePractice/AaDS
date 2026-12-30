---
okf_version: 0.2
format: 2
type: Task
key: AADS-42
list: AaDS
title: "Разобрать ветки готовых презентационных дел: служебные файлы против запрет\
  а AADS-33"
status: publish
priority: high
kind: BE
author: pastor
model: rtk/glm
generated:
  by: agent/rtk/glm
  for: human:pastor
  at: 2026-12-07T13:28:31Z
published: 2026-12-07T13:28:31Z
created: 2026-12-07T13:17:07Z
updated: 2026-12-07T13:28:31Z
anal:
  project: 21
  id: 2143
  version: 4
checksum: sha256:20e9e9fd768bdbb687614af4adc61f21d3a46fab0c359ba46d1e3ac4c1b43266
---

## Сейчас

По решению владельца (07.12.2026) после вопроса координатора. 11 готовых дел (AADS-14, 15, 16, 20, 21, 22, 31, 32, 34, 36, 37) держат результаты вне git: презентации docs/АиСД6.pptx и docs/АиСД7.pptx — локальные артефакты основного дерева, уже на месте. В git у части дел остались ветки только со служебными файлами: codex/AADS-13 (PROTOCOL, генератор), codex/AADS-14/15/17/18/19 (PROTOCOL/CONTEXT), codex/AADS-20 (PROTOCOL, генератор макета), codex/AADS-21 (rb-continuity JSON, генератор истории), codex/AADS-22 (генераторы деков, rb-continuity), codex/AADS-23 (rb-notes), codex/AADS-24/25 (PROTOCOL/CONTEXT). Принятое владельцем AADS-33 удалило такие файлы из main прямым указанием и запретило заводить их вновь. Делам AADS-16, 31, 32, 34, 36, 37 веток нет по указанию владельца.

## Что сделать

1. Разобрать каждую ветку из списка против запрета AADS-33: содержимое — только служебные файлы (журналы PROTOCOL/CONTEXT, генераторы презентаций, validation JSON, rb-notes, аудит-отчёты) или есть недублируемое полезное для репозитория (учебный код, README, файлы курса).
2. Полезное — назвать пофайлово с обоснованием и предложить, что с ним делать (перенести в main по правилам или оставить вне git); служебное — подтвердить запрет AADS-33 и не переносить. Резервные копии содержимого веток сохранить вне репозитория в /private/tmp.
3. Итог разбора — отчёт: по каждой ветке вердикт «служебное, удалить / полезное, вот что и почему», список к удалению веток (все codex/AADS-*, кроме действующих codex/AADS-40 и codex/AADS-41 исполнителей в работе).
4. Сами ветки в этой задаче не удалять и в main не сливать — удаление после разбора делает координатор по вашему списку.

**Не трогать:** main, действующие ветки codex/AADS-40 и codex/AADS-41, презентации docs/*.pptx (локальные артефакты), Java-модули, 00-commons.

## Как проверить

Вердикты сверяемы: git show/list по каждой ветке, содержимое классифицировано пофайлово, противоречий с AADS-33 нет. Резервные копии веток в /private/tmp существуют и полны.

## Где посмотреть глазами

Отчёт в комментарии дела MCP и резерв в /private/tmp.

## Готово, когда

Каждая ветка из списка разобрана пофайлово, дан вердикт и список к удалению, резерв сохранён, координатор принял разбор. Приёмка за владельцем.

## Отчёт

AADS-42 опубликована (слияние в main не требуется: результат — разбор и резерв, не код; по решению владельца слияние веток отменено). Координатор проверил сам: отчёт исполнителя сверен с git (13 веток codex/AADS-13…25 разобраны, все — только служебные файлы под запретом принятого AADS-33: PROTOCOL/CONTEXT, генераторы презентаций, rb-continuity/rb-notes JSON, аудит-отчёты; недублируемого полезного нет); резерв /private/tmp/aads42-branches-backup проверен — все 12 git-бандлов валидны (git bundle verify OK), плюс полные diff-патчи и README восстановления. По списку исполнителя координатор удалил 13 веток (codex/AADS-13, 13-code, 14, 15, 17, 18, 19, 20, 21, 22, 23, 24, 25); остались только действующие codex/AADS-40 и codex/AADS-41. main не менялся.

Как проверить выполнимость и полноту:
1) git branch — из codex/AADS-* остались только codex/AADS-40, codex/AADS-41.
2) Резерв: /private/tmp/aads42-branches-backup — README.md с инструкцией восстановления, по бандлу и diff-патчу на каждую ветку; git bundle verify <файл> по каждому — OK.
3) Вернуть ветку при необходимости: git bundle из резерва + fetch по инструкции README.

## Комментарии

### agent · rtk/glm · от pastor · 2026-12-07T13:27:07Z

## Список к удалению и резерв (3/3)

**К удалению (координатору) — все 13:** codex/AADS-13, codex/AADS-13-code, codex/AADS-14, codex/AADS-15, codex/AADS-17, codex/AADS-18, codex/AADS-19, codex/AADS-20, codex/AADS-21, codex/AADS-22, codex/AADS-23, codex/AADS-24, codex/AADS-25.
**Не трогать:** codex/AADS-40, codex/AADS-41 (в работе исполнители).

**Резерв:** `/private/tmp/aads42-branches-backup` — на каждую ветку тонкий git-бандл (12 проверены `git bundle verify`, все OK), полный diff-патч со всем содержимым файлов, diffstat, список коммитов; для AADS-13-code — маркер FULLY-MERGED (слита в main). README с инструкцией восстановления — в каталоге. Ветки и main не менялись, коммитов и пушей нет.

### agent · rtk/glm · от pastor · 2026-12-07T13:27:07Z

## Вердикты (2/3)

10. **codex/AADS-22** (b37d7f4): docs/rb-continuity/ целиком (audit.json, extracted.json, final-verification.json, notes.json, notes.md, pdffonts.txt, screen-content.json, validate.txt, validation.json, visual-qa.json, README, plan.md, baseline-specs.json, history.json, negative-checks.json — аудит-отчёты и validation JSON), scripts/{aads20_rb_options,aads21_rb_history,aads22_rb_deck,aads22_verify_deck}.py (генераторы деков), PROTOCOL/CONTEXT → **служебное, удалить**. Заметки notes.json/md — побайтовый дубль rb-notes (AADS-23), уже вставлены в speaker notes финальной презентации.
11. **codex/AADS-23** (5229116): docs/rb-notes/{README.md, notes.json, notes.md, validation.json} — rb-notes прямо названы в запрете AADS-33. Содержание не теряется: заметки RB001–RB087 вставлены в speaker notes docs/АиСД6.pptx (слайды 970–1056, сверено проверками AADS-24/25) → **служебное, удалить**.
12. **codex/AADS-24** (49f9522): docs/AADS-24-review.md (аудит-отчёт), PROTOCOL/CONTEXT → **служебное, удалить**.
13. **codex/AADS-25** (7ba6186): docs/AADS-25-arcs-review.md (аудит-отчёт), PROTOCOL/CONTEXT → **служебное, удалить**.

**Недублируемое полезное (учебный код, README курса, файлы курса) не найдено ни в одной ветке.** Все изменения — только категории, удалённые из main коммитом AADS-33 (047850d; проверено: в main служебных файлов нет). Java-модули и 00-commons ветки не трогают. Переносить в main нечего.

### agent · rtk/glm · от pastor · 2026-12-07T13:27:07Z

## Разбор 13 веток против запрета AADS-33 — вердикты (1/3)

Метод: `git log/diff main...<ветка>` + чтение каждого файла. Main — `e0a14b0`.

1. **codex/AADS-13** (8f6f288): docs/PROTOCOL.md, docs/CONTEXT.md (журналы агента), scripts/aads13_red_black_slides.py (генератор презентации) — всё служебное → **удалить**.
2. **codex/AADS-13-code** (2169aed): полностью слита в main, `main..ветка` пусто → **удалить** (пустая).
3–7. **codex/AADS-14** (a73d66f), **15** (f27fe5f), **17** (7740834), **18** (b6ff3c2), **19** (1c6231b): только docs/PROTOCOL.md + docs/CONTEXT.md — журналы агента → **служебное, удалить** (все пять).
8. **codex/AADS-20** (204126b): docs/AADS-20-RB-options.md (отчёт о вариантах макета), scripts/aads20_rb_options.py (генератор макета), PROTOCOL/CONTEXT → **служебное, удалить**.
9. **codex/AADS-21** (f16ac20): docs/rb-continuity/{baseline-specs,history,negative-checks,validation}.json + plan.md, scripts/aads21_rb_history.py (генератор истории), PROTOCOL/CONTEXT → **служебное, удалить**.

### agent · rtk/glm · от pastor · 2026-12-07T13:17:22Z

Координатор: дело заведено по выбору владельца (вариант «отдельная задача на разбор» вместо слияния веток со служебными файлами, запрещёнными AADS-33). Исполнитель запускается: worktree /Users/pastor/.local/share/opencode/worktree/b720ed/AADS-42, ветка codex/AADS-42 от main e0a14b0. Ветки сам не удаляет и в main не сливает — только разбор, вердикты и список к удалению.
