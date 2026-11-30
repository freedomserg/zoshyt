# ADR-0022 — Розкладка: модульний моноліт sbt, один процес, Flyway on boot

Статус: accepted (2026-11-30). Supersedes ADR-0010 у частині бекенду
(miniapp-частина ADR-0010 і ADR-0012 — у силі). Уточнює ADR-0004:
бот — файбер у процесі app, не окремий процес. Механіка append-only
на Flyway — ADR-0023.

## Контекст
ADR-0010 описував Python-розкладку: один пакет, межі через
import-linter, два процеси (api, bot) і one-shot сервіс migrate. Зі
стеком ADR-0021 межі може тримати компілятор, а розкладку — взяти з
lozar (його ADR-0003, 0006). Відмінність від lozar: у zoshyt ДВА
вхідні канали — бот (long polling, ADR-0004) і публічний HTTP API для
Mini App, який мусить автентифікувати кожен запит.

## Рішення
sbt-модулі; межі = `dependsOn`, порушення графа — помилка компіляції:

    core      спільні типи без ефектів (SchoolId, TeacherId, LessonRef,
              Money у копійках + валюта); трейт Notifier[F]. Малий.
    journal   події, агрегати, команди/запити, EventStore (doobie);
              володіє schools/teachers/school_members/events і
              db/migration/journal. Не бачить http4s-server, telegram,
              initData.
    telegram  лише транспорт Bot API (клієнт, polling-stream, типи,
              sendMessage, web_app-кнопка). Копія з lozar + доповнення.
    api       http4s-маршрути /api/*, DTO + circe; пакет zoshyt.api.auth.
              Повертає HttpRoutes[F], сервер не запускає. Notifier[F]
              отримує параметром.
    app       Main (єдиний unsafeRun), конфіг (ciris), wiring, Flyway,
              ember-сервер (api + статика miniapp + /health), polling,
              scheduled fibers, Notifier над telegram, AdminAlerts.
              Пакет zoshyt.app.bot — хендлери команд, тексти, діалоги.

    core ← journal, telegram, api, app;  journal ← api, app;
    telegram ← app;  api ← app.
    journal ↛ telegram, api;  telegram ↛ journal, api;  api ↛ telegram, app.

Не компілятором (рев'ю + CLAUDE.md): app.bot не викликає маршрути й
внутрішнє api — спільне лише через journal; use-case на два канали
(напр. скасування заняття → батькам) живе в journal + Notifier[F].
Notifier — лише ПІСЛЯ commit транзакції команди, не всередині
ConnectionIO: інакше rollback після вже надісланого повідомлення, а
HTTP-виклик Telegram — під row lock рядка schools (ADR-0015).
Помилка надсилання не відкочує подію: лог + AdminAlerts;
at-most-once для MVP прийнятно. Тригер outbox — втрачене
повідомлення, на яке поскаржились.

Автентифікація — пакет zoshyt.api.auth, не модуль (споживач один):
`Authorization: tma <initData>`; secret = HMAC_SHA256("WebAppData",
bot_token), hash = HMAC_SHA256(secret, data_check_string) через
javax.crypto, порівняння constant-time; auth_date не старший за 24 год
і не з майбутнього понад 60 с; initDataUnsafe не довіряти.
DevAuth (AUTH_MODE=dev, X-Dev-User-Id) — у prod процес падає на
старті. Назовні — TeacherId (пошук у journal); авторизація доступу
(ADR-0020) — у journal. Перевірка — чиста функція;
тести — вектор, підписаний незалежно (openssl/python) фіктивним
токеном, + scalacheck; справжній токен у тести не потрапляє.

Один процес: ember-сервер, polling і планувальник — файбери одного
IOApp. Flyway на старті app під `DB_MIGRATE_USER`, Hikari-пул — під
`DB_USER` (у lozar одна роль на обидва — тут дві, ADR-0023);
locations по модулях, перелічує лише app; імена
`V<yyyyMMdd>_<n>__<slug>.sql`, змерджені не правити (lozar ADR-0006).
Env: DB_URL (jdbc, без креденшлів), DB_USER, DB_MIGRATE_USER, DB_PASS.
Образ: miniapp/dist через `Universal / mappings`; порт 8080; prod-
compose — postgres, app, caddy (без migrate, api, bot).

## Альтернативи (відкинуті)
- Бот і api — обидва пакетами в app: api ↛ бот трималося б лише
  рев'ю, маршрути не тестувались би без wiring app.
- Бот і api — обидва модулями: бот лягає з lozar один до одного як
  пакет app; модуль без другого споживача — церемонія.
- auth — окремий модуль: межу «initData знає лише auth» він не
  посилює. Тригер — другий споживач (напр. magic link для PWA).
- Два процеси + сервіс migrate: два JVM на CX23 (~2× пам'яті) і гонка
  міграцій без вигоди; migrate-on-boot безпечний при одному інстансі.

## Наслідки
- Фатальна помилка polling (напр. 401) рестартує й API — docker
  піднімає за секунди; для 1–5 викладачів прийнятно. Тригер повернути
  два процеси — реальна потреба ізоляції (той самий образ, два
  `command:`).
- Healthchecks: один app-heartbeat (HC_APP_URL) замість api/bot;
  reminders-heartbeat (HC_REMINDERS_URL) лишається.
- ADR-0004: «Для Claude Code» про окремий процес бота не діє;
  заборона webhook-роутів — у силі.
- Deploy: `up -d --remove-orphans`; vite proxy → :8080; `sbt dk`
  потребує зібраного miniapp/dist.

## Для Claude Code
Не додавати бічних `dependsOn` «тимчасово»: спільні типи → core,
спільна логіка → journal або use-case в app. Notifier — після commit,
ніколи всередині транзакції. core — без cats-effect, doobie, http4s.
Нова таблиця — міграція в модулі-власнику. Критерії
скелета: `CI=true sbt --server "fx; sc; testFull"` зелений; навмисний
імпорт telegram/app з api і telegram з journal валить компіляцію;
`sbt dk` збирає образ, `docker run` віддає /health і index.html.
