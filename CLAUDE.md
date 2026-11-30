# Zoshyt

Облік для репетиторів і міні-шкіл: Telegram Mini App + бот. Scala 3 / Cats Effect /
http4s (ember) / doobie / Flyway / Postgres 17; miniapp — React + Vite + TS (pnpm).
Один процес, модульний моноліт (ADR-0021/0022). Коментарі й user-facing тексти —
українською; ідентифікатори й commit messages — англійською.
`school` у коді й БД = «заклад» в UI (тип — `schools.kind`, ADR-0017); таблицю й
`school_id` не перейменовувати.

## Перевірка змін
- `sbt "sc; t"` — стиль + тести; `sbt f` — автофікс (scalafix + scalafmt); після
  масових правок — `sbt fx`. Перед пропозицією коміту —
  `CI=true sbt --server "fx; sc; testFull"` (fatal warnings + суворий scalafix, усі
  тести). `--server` обов'язковий: фоновий сервер sbt 2 бере env лише на старті.
- miniapp: `pnpm -C miniapp lint`, `format:check`, `build` (job `miniapp` у CI).
- Локально: `docker compose up -d postgres` (:5433; після змін `ops/db/init.sh` —
  `docker compose down -v`); `set -a && source .env && set +a && sbt --server app/run`
  (:8080); `pnpm -C miniapp dev` (Vite проксіює /api, /health → :8080). БД-тести —
  testcontainers з тим самим init.sh, compose не потрібен (Docker — потрібен).
- `sbt dk` — образ локально; спершу `pnpm -C miniapp build` (без dist падає навмисно).
- Реліз-тег: `git tag vX.Y.Z && git push --tags` на коміті з main, ПІСЛЯ зеленого
  Release (ADR-0013; ранній тег гучно падає — запобіжник, Re-run після Release).
  Відкат на VPS — `IMAGE_TAG=<X.Y.Z або sha12> docker compose -f docker-compose.prod.yml up -d`.
- `docker-compose.prod.yml`, `Caddyfile`, `ops/db/init.sh`, `backup/*.sh` на VPS
  перезаписує кожен деплой — правити лише в репо; руками там живуть `.env`,
  `backup/age.key`, cron і rclone-конфіг.
- git-операції (commit/push) виконує користувач: запропонуй меседж (англійською) і
  список команд, сам не виконуй.

## Межі (компілятор: dependsOn у build.sbt)
- core ← journal, telegram, api, app; journal ← api, app; telegram ← app; api ← app.
  journal ↛ telegram/api; telegram ↛ journal/api; api ↛ telegram/app. Бічних
  `dependsOn` не додавати: спільні типи → core, спільна логіка → journal або app.
- `core` — без cats-effect/doobie/http4s. `unsafeRun*` лише в `zoshyt.app.Main`.
- `telegram` — лише транспорт Bot API; хендлери бота — пакет `zoshyt.app.bot`.
- Рев'ю, не компілятор: app.bot не викликає маршрути й внутрішнє api — спільне лише
  через journal. Про initData знає лише `zoshyt.api.auth` (і `miniapp/src/api/auth.ts`);
  назовні — TeacherId. Батькам — лише через `Notifier[F]` (core), і лише ПІСЛЯ commit
  транзакції команди, не всередині ConnectionIO.
- Тенант — `school_id` у КОЖНОМУ запиті journal; доступ (ADR-0020) перевіряє journal.
- Планувальник — scheduled fibers в app, не модуль і не Quartz.

## Дані
- `events` — append-only: НІКОЛИ UPDATE/DELETE (і в тестах, і в data-міграціях).
  Помилка = компенсуюча подія. Тримає БД: REVOKE для zoshyt_app + тригер
  `events_append_only` (ADR-0023); DISABLE/ENABLE TRIGGER — лише парою в одній
  backfill-міграції з коментарем «чому».
- Команда journal = seq (`UPDATE schools … RETURNING last_seq` першою дією) + подія +
  проєкції в ОДНІЙ транзакції (один ConnectionIO в одному transact). Порядок журналу —
  `seq`, ніколи `events.id`.
- Проєкції — похідні від events, перебудовувані; нова read-модель — лише з екраном,
  який її читає. `event_version` — колонка envelope; payload — circe, еволюція —
  нова версія + апкаст при читанні.
- Міграції — лише Flyway: `<module>/src/main/resources/db/migration/<module>/
  V<yyyyMMdd>_<n>__<slug>.sql`; змерджені не правити; нова таблиця — у модулі-власнику.
  Flyway ходить під zoshyt_migrate на старті app, пул — під zoshyt_app.
- Ролі й гранти — лише через ADR (ADR-0015/0023); нова таблиця GRANT не потребує
  (default privileges з init.sh). Паролів у міграціях нема.
- Час: у БД timestamptz UTC; показ — за `schools.tz` (Europe/Kyiv). Розклад — wall clock
  (weekday + time, ADR-0018), НЕ timestamptz; wall→UTC — `java.time.ZoneId` у момент
  обчислення конкретної дати.
- PII — лише ім'я дитини + контакт батька; нове PII-поле — тільки через ADR; без
  вільного тексту про дітей (ADR-0019). payload подій не логувати в prod; фікстури —
  вигадані дані.
- Суми — integer у копійках; валюта — поле події ('UAH').

## Обмеження продукту
- 5 екранів: групи/учні, розклад, відмітка присутності, оплати (ручна фіксація, БЕЗ
  еквайрингу), боржники + нагадування. Ролі — лише owner/teacher.
- Нова фіча — лише після запиту реального користувача. Експорт CSV з events власнику —
  вимога рівня MVP (ADR-0007/0011).

## Підводні камені
- `-Yexplicit-nulls`: Java-API (Flyway, JDBC, Hikari) розгортати в тонкому адаптері
  (`app.persistence`), не тягнути в домен. `strictEquality`: для бібліотечних типів
  (`http4s.Status`, `Method`) — `given CanEqual`, для своїх — `derives CanEqual`.
- wartremover суворий і в тестах: без виведеного `Nothing` (`IO.never[Unit]`,
  `IO.raiseError[A]`, `Left[E, A]`), без кортежів у публічних типах (case class), без
  default-аргументів, без автоматичного `toString` enum-ів. `-Wnonunit-statement` —
  одна перевірка на тест або згорнуте порівняння.
- Fatal warnings лише в CI; локально warning ≠ помилка, але CI впаде.
- sbt 2: кілька команд — одним аргументом через `;`; `test` інкрементальний — повний
  прогін `testFull`. Задача, що читає файли поза входами (miniapp/dist), — `Def.uncached`.
  Обходи в `scalafix.sbt` — прибрати, коли виправлять upstream; `SLF4J: Failed to load
  class …StaticLoggerBinder` — шум sbt 2, не лагодити.
- initData живе ~24 год — не кешувати назавжди; 401 від api = «перевідкрий Mini App»,
  не цикл ретраїв. `AUTH_MODE=dev` з `APP_ENV=prod` → процес падає на старті.
- iOS webview: не покладатися на 100vh; safe-area; BackButton. callback_data ≤ 64 байти.
- getUpdates — один процес на токен (окремі dev-боти; zoshyt-py без токена).
- prod-compose: `ports:` лише в caddy (80/443) і postgres на `127.0.0.1:5432`
  (ADR-0014): Docker відкриває порти повз ufw. 8080 app — лише внутрішня мережа.
- `JAVA_OPTS` — лише в `.env` на VPS: локально sbt теж її читає.
- Необроблені помилки файберів і хендлерів → лог + повідомлення в ADMIN_CHAT_ID.

## Рішення
Архітектурні рішення — `docs/adr/` (індекс @docs/adr/README.md). Перед реалізацією
задачі прочитати ADR, на які вона посилається. Реалізація суперечить ADR —
зупинитися і повернути питання в обговорення, не обходити в коді. ADR не
редагуються заднім числом: новий ADR із `Supersedes`.
