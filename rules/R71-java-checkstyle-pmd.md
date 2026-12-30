---
okf_version: 0.2
format: 2
type: Rule
number: R71
kind: agent
group: recommended
state: active
title: "Java: единая основа Checkstyle и PMD"
author: agent
model: gpt-6
source: person
source_ref: "Поручение владельца SIER в чате, 2026-11-07"
common: true
version: 1
global: true
generated:
  by: agent/gpt-6
  at: 2026-11-07T15:50:43Z
published: 2026-11-07T15:50:43Z
created: 2026-11-07T15:44:51Z
updated: 2026-11-07T15:50:43Z
anal:
  project: 0
  id: 4927
  version: 1
checksum: sha256:050f3933cf05daff400e55b25801373125297ff0adde8bd16eb46a12dbe81fa8
---

Во всех Java-проектах используйте эталонные Checkstyle и PMD из каталога `docs/java-quality/config` репозитория [Pastor/SIER](https://github.com/Pastor/SIER) как основу. Порядок подключения описан в `docs/java-quality/README.md` того же репозитория.

- Скопируйте `checkstyle.xml` и `pmd-ruleset.xml` в конфигурацию проекта и зафиксируйте ревизию источника. Подключите Checkstyle на фазе `validate`, PMD на `verify`, с проверкой основного и тестового кода во всех Java-модулях.
- Используйте `pmd-architecture-ruleset.xml` для отдельной проверки основного кода после адаптации правил к пакетам проекта. `pmd-sdk-boundaries.properties` показывает формат адресных исключений, привязанных к классу и правилу. Переносите только применимые исключения с обоснованием.
- Сверьте версии анализаторов и JDK, проверьте срабатывания на контрольных примерах, запустите `mvn clean verify` во всех применимых профилях и закрепите проверки в CI.
