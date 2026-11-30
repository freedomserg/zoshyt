# ADR-0023 — Механіка append-only на Flyway: дві ролі, тригер, історія міграцій

Статус: accepted (2026-11-30). Уточнює ADR-0015 (і частково переглядає
його відкинуту альтернативу «тригер»).

## Контекст
ADR-0015 описав механіку append-only під alembic, one-shot сервіс
migrate і тести з TRUNCATE бази zoshyt_test. ADR-0021/0022 міняють
інструменти: Flyway на старті app, testcontainers. lozar на тому самому
стеку має одну роль на Flyway і пул і рядковий тригер на events.
Принцип (ADR-0003) і ролі ADR-0015 не змінюються — лише як їх тримати.

## Рішення
- Без змін (ADR-0015): ролі zoshyt_migrate / zoshyt_app /
  zoshyt_readonly, default privileges, REVOKE UPDATE, DELETE ON events
  FROM zoshyt_app, seq через `UPDATE schools … RETURNING`, FK без
  каскадів.
- Flyway — під zoshyt_migrate (DB_MIGRATE_USER), пул — під zoshyt_app
  (DB_USER). На відміну від lozar — дві ролі.
- Тригер `events_append_only()` BEFORE UPDATE OR DELETE FOR EACH ROW →
  raise exception — ДОДАТКОВО до REVOKE, не замість (ADR-0015 відкидав
  саме заміну). REVOKE ловить app-роль, тригер — і migrate/суперюзера
  в data-міграціях. pg_restore (COPY = insert) не зачіпає.
- TRUNCATE рядковий тригер не ловить — свідомо: zoshyt_app привілею
  TRUNCATE не має; для migrate/суперюзера TRUNCATE events — навмисне
  знищення, не випадкова корекція в data-міграції; паритет із lozar.
- Обхід для структурної міграції з backfill (нова колонка, яку треба
  заповнити): `ALTER TABLE events DISABLE TRIGGER events_append_only`
  … `ENABLE TRIGGER` в ОДНОМУ файлі міграції з коментарем «чому».
  Payload і семантику подій не переписувати (ADR-0015).
- REVOKE INSERT, UPDATE, DELETE ON flyway_schema_history FROM
  zoshyt_app: default privileges видали б app DML на історію міграцій.
- Тести: testcontainers з тим самим `ops/db/init.sh` у
  `/docker-entrypoint-initdb.d` (ролі існують ДО Flyway), Flyway під
  migrate, перевірки під app/readonly/migrate. Без init.sh тести йдуть
  під суперюзером і REVOKE/тригер нічого не доводять.
- Виняток «TRUNCATE zoshyt_test» знято: свіжа БД на прогін; базу
  zoshyt_test і її привілеї з init.sh прибрати.

## Альтернативи (відкинуті)
- Лише REVOKE (як ADR-0015): data-міграція під migrate-роллю могла б
  тихо переписати події.
- Лише тригер: app-роль мала б UPDATE/DELETE на рівні прав — дві лінії
  дешевші за одну.
- Одна роль на Flyway і пул (lozar): застосунок мав би DDL і міг би
  переписати історію міграцій.
- BEFORE TRUNCATE FOR EACH STATEMENT — один рядок; повернутися, якщо
  стався реальний TRUNCATE events поза наміром.

## Наслідки
- «Межі винятків» ADR-0015 читати з цим ADR.
- Тест схеми: update/delete по events під zoshyt_migrate → exception
  тригера «events is append-only».

## Для Claude Code
Тригер у міграції не вимикати без backfill-потреби; DISABLE/ENABLE —
лише парою в одному файлі. Тести БД — лише з init.sh у контейнері.
Нові ролі/гранти — лише через ADR.
