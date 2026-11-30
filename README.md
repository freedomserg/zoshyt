# Zoshyt

Простий і надійний облік для репетиторів, гуртків і міні-шкіл: групи, відвідування, оплати, нагадування батькам. Telegram Mini App + бот. Scala 3 / Cats Effect / http4s / doobie / Postgres; Mini App — React + Vite + TS.

- Потрібно: JDK 21, sbt 2.0.11, Docker + Compose (Docker — і для тестів: testcontainers), Node 22 + pnpm (corepack), cloudflared.
- `cp .env.example .env` і заповнити (свій dev-бот: один процес getUpdates на токен); `docker compose up -d postgres` — локальна БД (:5433).
- `set -a && source .env && set +a && sbt --server app/run` — застосунок на :8080 (`--server`: інакше фоновий сервер sbt не бачить змінних з .env); `pnpm -C miniapp dev` — Mini App на :5173 (проксі /api, /health → :8080).
- Mini App у браузері без Telegram — `AUTH_MODE=dev` (заголовок `X-Dev-User-Id`); у справжньому Telegram — `cloudflared tunnel run zoshyt-dev-s` (https://dev-s.zoshyt.in.ua → :5173) і кнопка dev-бота.
- `sbt "sc; t"` — стиль + тести (`t` інкрементальний; усі тести — `testFull`); `sbt f` — автофікс стилю; перед комітом — `CI=true sbt --server "fx; sc; testFull"` (як у CI) і `pnpm -C miniapp lint && pnpm -C miniapp format:check`.
- `pnpm -C miniapp build && sbt dk` — Docker-образ локально; на VPS деплоїть Release; вручну — `IMAGE_TAG=<sha12 або X.Y.Z> docker compose -f docker-compose.prod.yml up -d`.
- Рішення й межі модулів: `CLAUDE.md`, `docs/adr/`; експлуатація: `ops/` (VPS, бекапи, моніторинг). Python-версія (онбординг, uv/ruff/mypy) — тег `python-final`.
