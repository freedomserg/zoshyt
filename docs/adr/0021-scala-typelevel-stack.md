# ADR-0021 — Бекенд-стек: Scala 3 + Typelevel (як у lozar)

Статус: accepted (2026-11-30). Supersedes ADR-0002.

## Контекст
ADR-0002 обирав стек під [К], яка вчила Python і мала писати бекенд.
2026-11-25 це змінилось: [К] переходить у власний проєкт (cheres),
бекенд zoshyt пише [С] разом із Claude Code. Робоча мова [С] — Scala
(Typelevel); сусідній соло-проєкт lozar уже на цьому стеку, з тим самим
CI/CD, бекапами й hardening (правило паритету, 2026-09-20).
Момент найдешевший: прод без даних, продуктового коду нема (лише
скаффолд і схема V1), інфраструктура стек-агностична.

## Рішення
- Scala 3, sbt 2; JDK 21 (Temurin). Версії — як у lozar
  `project/Dependencies.scala`, звірені `sbt u` на день старту.
- Cats Effect 3 + fs2; http4s (ember server/client, dsl, circe);
  circe; doobie (hikari, postgres, postgres-circe); Flyway
  (+ flyway-database-postgresql); ciris; log4cats + logback.
- Тести: scalatest + scalacheck + cats-effect-testing;
  testcontainers-scala-postgresql (замість compose-PG і zoshyt_test).
- Якість: -Yexplicit-nulls, strictEquality, -Wunused:all,
  -Wnonunit-statement; wartremover + wiringbits warts; scalafix
  (typelevel + scapegoat); scalafmt. Fatal warnings — лише в CI.
- Образ: sbt-native-packager, eclipse-temurin:21-jre, non-root.
- Postgres 17, патч-версія запінена (`postgres:17.x`) однаково в
  dev/prod-compose, testcontainers і restore-drill; оновлення —
  свідомою правкою в репо (ADR-0002 пінив лише major).
- Контракт api ↔ miniapp — circe-кодеки на бекенді, TS-типи в
  miniapp/src/api/ руками; синхрон тримає golden-тест JSON і рев'ю.
- miniapp (React + Vite + TS, pnpm, oxlint — ADR-0012) — без змін.

## Альтернативи (відкинуті)
- Лишити Python: [С] писав би слабшою мовою; два стеки на одну
  людину для двох соло-проєктів.
- Kotlin (Ktor/Exposed): третій стек без виграшу проти Scala.
- ZIO / Pekko: паралельна екосистема (lozar ADR-0001).
- Tapir / OpenAPI-генерація клієнта: один фронт — ручні TS-типи
  дешевші (lozar ADR-0002). Тригер — друга клієнтська кодова база.
- Scala.js для Mini App: бандли [CD] — React, Telegram SDK — JS,
  miniapp уже проходить CI.
- Спільна бібліотека з lozar (telegram, AdminAlerts, PollingLoop):
  поки копія з адаптацією; тригер — третій споживач або розбіжність,
  що почала боліти.

## Наслідки
- Python-версія заморожена тегом `python-final` (референс для cheres);
  образи `:<sha12>` Python-ери лишаються в GHCR.
- Паритет із lozar — на рівні коду: виправлення в одному проєкті
  переносяться в інший без перекладу між мовами.
- Python-інструменти (uv, ruff, mypy, import-linter, pre-commit,
  Makefile) з репо зникають; словник команд — sbt-аліаси + pnpm.
- Відкат прод на Python після cutover — лише зі стиранням volume
  (alembic не стартує на Flyway-схемі).
- Python-формулювання в чинних ADR (заднім числом не правляться)
  читати так: aiogram → модуль telegram + пакет app.bot (ADR-0004);
  окремий процес `python -m zoshyt.bot` — нема, один процес (ADR-0022);
  APScheduler-джоба → scheduled fiber в app (ADR-0011); `zoneinfo` →
  `java.time.ZoneId` (ADR-0018); alembic, TRUNCATE zoshyt_test →
  Flyway, testcontainers (ADR-0015 → ADR-0023).

## Для Claude Code
Нові залежності — лише через ADR. Версії не брати з пам'яті — з lozar
і `sbt u`. Не додавати ZIO-, Pekko-, Tapir- бібліотек і обгорток
Telegram Bot API. `unsafeRun*` — лише в `zoshyt.app.Main`.
