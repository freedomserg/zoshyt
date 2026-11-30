# ADR — індекс

Architecture Decision Records: короткі документи «чому саме так і що
відкинуто». Формат: NNNN-kebab.md, ≤1 сторінка, секції Статус /
Контекст / Рішення / Альтернативи / Наслідки / «Для Claude Code».

## Протокол
1. Рішення обговорюється і закривається в чаті ([С] + Claude).
2. Чат видає текст ADR → коміт у docs/adr/.
3. Задача в Claude Code: «реалізуй X за ADR-NNNN».
4. Реалізація суперечить ADR → питання повертається в чат, не
   обходиться в коді.
5. Зміна рішення → НОВИЙ ADR зі полем Supersedes; старі ADR не
   редагуються заднім числом.

## Індекс
| № | Назва | Суть |
|---|---|---|
| [0001](0001-mini-app-first.md) | Mini App first | Ф1 — лише Telegram Mini App; PWA відкладено, але дешево досяжно (auth-адаптер, teacher_id, dev-режим) |
| [0002](0002-fastapi-sqlalchemy-stack.md) | Бекенд-стек | FastAPI + SQLAlchemy 2 async (asyncpg) + Alembic; Postgres 17; async усюди — **замінено [0021](0021-scala-typelevel-stack.md)** |
| [0003](0003-journal-first.md) | Journal-first | append-only події, компенсація, подія+проєкція в одній транзакції |
| [0004](0004-long-polling.md) | Long polling | без webhook попри наявний 443 — процес бота уточнено [0022](0022-sbt-modular-monolith.md) |
| [0005](0005-single-vps-compose.md) | Один VPS + compose | без k8s і managed free tier; Caddy для TLS |
| [0006](0006-backups.md) | Бекапи | pg_dump → age (client-side) → B2; tested restore; не R2 |
| [0007](0007-data-portability.md) | Data portability | повний експорт власнику — вимога рівня MVP |
| [0008](0008-no-payments.md) | Без еквайрингу | оплати — ручна фіксація подіями |
| [0009](0009-pii-minimization.md) | Мінімізація PII | лише ім'я дитини + контакт батька |
| [0010](0010-repo-layout.md) | Розкладка репо | monorepo, один пакет, два процеси; граф імпортів; інструменти — **бекенд-частину замінено [0022](0022-sbt-modular-monolith.md)** |
| [0011](0011-export-channel.md) | Канал експорту | пул (кнопка CSV) обов'язково; пуш у TG; email — за тригером |
| [0012](0012-oxlint-instead-of-eslint.md) | Лінтер miniapp | oxlint замість eslint — уточнення ADR-0010, роль та сама |
| [0013](0013-manual-release-tags.md) | Реліз-теги | git-тег vX.Y.Z = псевдонім уже збудованого образу `:<sha12>`, не пересборка |
| [0014](0014-postgres-loopback-admin-access.md) | Адмін-доступ до БД | виняток з ADR-0005: postgres на 127.0.0.1:5432 VPS, вхід лише ssh-тунелем |
| [0015](0015-append-only-mechanics.md) | Механіка append-only | три ролі БД (migrate / app / readonly), REVOKE на events, seq видає journal, межі винятків — уточнено [0023](0023-append-only-on-flyway.md) |
| [0016](0016-multiple-owners.md) | Кілька керівників | керівників ≥ 1, рівноправні; інваріант — у journal; роль ≠ викладання (окремий зв'язок «викладачі групи»); DROP `one_owner_per_school` |
| [0017](0017-venue-type-and-onboarding.md) | Заклад: тип і онбординг | «заклад» в UI = `school` у коді; `kind` text+CHECK (+`kind_custom`); `/start` створює заклад-заготовку, `kind IS NULL` = онбординг не завершено |
| [0018](0018-schedule-model.md) | Модель розкладу | правило = один день тижня + час + `valid_from/valid_to`; разові заняття; `LessonRef`; винятки подіями; сітка рахується при читанні |
| [0019](0019-no-free-text-about-children.md) | Без вільного тексту про дітей | доповнення ADR-0009: жодних нотаток/коментарів про учнів, заняття, відмітки в MVP; нотатки — лише новим ADR про стирання |
| [0020](0020-teacher-access.md) | Доступ викладачів і запрошення | доступ = «викладачі групи» (+ `all_groups`); перевірка в journal, недоступне → 404; права не кешуються; запрошення — одноразовий токен, у БД лише хеш, 7 днів |
| [0021](0021-scala-typelevel-stack.md) | Бекенд-стек (Scala) | Scala 3 + Typelevel (CE3, http4s, doobie, Flyway, ciris) як у lozar; testcontainers; пін патча postgres:17.x; Supersedes 0002 |
| [0022](0022-sbt-modular-monolith.md) | Модульний моноліт sbt | core/journal/telegram/api/app, межі = dependsOn; бот — app.bot, auth — zoshyt.api.auth; один процес; Flyway on boot під migrate; Notifier після commit; Supersedes 0010 (бекенд), уточнює 0004 |
| [0023](0023-append-only-on-flyway.md) | Append-only на Flyway | дві ролі (Flyway — migrate, пул — app); тригер на events додатково до REVOKE; REVOKE на flyway_schema_history; тести з init.sh у testcontainers; уточнює 0015 |
