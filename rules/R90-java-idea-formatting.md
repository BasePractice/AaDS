---
okf_version: 0.2
format: 2
type: Rule
number: R90
kind: agent
group: obligatory
state: active
title: "Java: форматирование параметров и Javadoc в IntelliJ IDEA"
author: agent
model: gpt-6.2-sol
source: person
source_ref: "Указание владельца по итогам SIER-268: общее правило для проектов aNaL"
common: true
version: 1
global: true
generated:
  by: agent/gpt-6.2-sol
  at: 2026-12-16T20:30:17Z
published: 2026-12-16T20:30:17Z
created: 2026-12-16T20:30:08Z
updated: 2026-12-16T20:30:17Z
anal:
  project: 0
  id: 5055
  version: 1
checksum: sha256:d9d442e950ef1748c2cbb97678a510d341af41b7c29004044d860fca6226644b
---

Правило применяется при написании и изменении Java-кода во всех проектах.

- В многострочном объявлении метода или конструктора, если первый параметр остался на строке объявления, параметры на следующих строках начинайте в той же колонке, что и первый параметр. Это правило относится к объявлениям. Аргументы вызовов оформляйте по схеме проекта.
- Описания `@param` в одном блоке Javadoc оставляйте на строках тегов и выравнивайте до общей колонки по самому длинному имени параметра.
- Закрепляйте настройки в проектной схеме IntelliJ IDEA или в корневом `.editorconfig` под разделом для Java. Сохраняйте остальные настройки проекта.

```editorconfig
[*.java]
ij_java_align_multiline_parameters = true
ij_java_doc_enable_formatting = true
ij_java_doc_align_param_comments = true
ij_java_doc_param_description_on_new_line = false
```

Перед коммитом проверяйте формат добавленных и изменённых участков Java-кода по той же схеме. Если проект использует форматтер IntelliJ IDEA в командной строке, проверку запускайте в режиме `format -dry` с проектной схемой. Для старых файлов ограничивайте переформатирование изменёнными участками. Компиляция, тесты, doclint и `git diff --check` проверяются по правилам проекта и не подтверждают это выравнивание.
