# Моніторинг — healthchecks.io (крок 9 плану)

Мінімум, як у lozar: dead-man's switch на кожну річ, що має відбуватися
регулярно, алерти в Telegram. Без Prometheus/Grafana/Sentry; логи —
`docker logs` / `journalctl`. Зовнішнього HTTP-монітора нема:
app-heartbeat з коду покриває «app живий» (крок 5), а падіння VPS
виявляє відсутність будь-яких пінгів.

Проєкт `zoshyt` у тому самому акаунті healthchecks, що й lozar; Telegram-
інтеграція проєкту → особистий чат [С] (той самий, що `ADMIN_CHAT_ID`).

## Чеки

| Чек | Schedule | Grace | Хто пінгує | Стан |
|---|---|---|---|---|
| `zoshyt-backup` | Cron `30 2 * * *`, tz UTC | 6 h | `/opt/zoshyt/backup/backup.sh` (URL у `/etc/cron.d/zoshyt-backup`) | активний з 2026-09-23 |
| `zoshyt-app-heartbeat` | Period 5 min | 10 min | app (scheduled fiber), кожні 5 хв → `HC_APP_URL`, лише якщо останній poll свіжий і БД відповідає | створити до кроку 5 |
| `zoshyt-reminders` | Period 1 day | 3 h | джоба reminders в app о 09:00 Europe/Kyiv → `HC_REMINDERS_URL` | New до кроку 5 |

Новий чек до першого пінгу має статус New і не алертить — тому чеки
заводяться заздалегідь і мовчки чекають коду. Один процес app (ADR-0022) —
одна лампочка: колишні `zoshyt-api-heartbeat` і `zoshyt-bot-heartbeat`
(Python-ера, жодного пінгу) видалити, створити `zoshyt-app-heartbeat`.

## Куди йдуть Ping URL

- `zoshyt-backup` — рядок `HC_BACKUP_URL=` у `/etc/cron.d/zoshyt-backup`
  (cron передає його в оточення `backup.sh`; порожньо = пінг пропускається).
- Два інші — у `/opt/zoshyt/.env` (`HC_APP_URL`, `HC_REMINDERS_URL`,
  поля вже є в `AppConfig`), заповнюються на кроці 5 разом з кодом,
  що пінгує. Пінг — GET на URL (http4s-клієнт) після
  успішного виконання; збій джоби = відсутність пінгу, не окремий
  сигнал.

Ping URL — секрет низької вартості (дозволяє лише пінгувати цей чек,
тобто маскувати збій). У чат/репо не вставляти; засвічений —
Regenerate у healthchecks і оновити місце, де він лежить.

## Перевірка алертів вживу (раз, після створення інтеграції)

```bash
curl -fsS '<Ping URL>/fail'   # → Telegram: «zoshyt-backup is DOWN»
curl -fsS '<Ping URL>'        # → «zoshyt-backup is UP»
```

Для чеків із коду (крок 5) ВИХІД плану: зупинити app на 15 хв →
алерт; запустити → resolved.

## Заповнити URL у cron (без секретів у чаті)

```bash
ssh zoshyt-prod
sudo sed -i 's|^HC_BACKUP_URL=.*$|HC_BACKUP_URL=<Ping URL>|' /etc/cron.d/zoshyt-backup
sudo grep -c "hc-ping.com" /etc/cron.d/zoshyt-backup   # 1
HC_BACKUP_URL='<Ping URL>' /opt/zoshyt/backup/backup.sh  # перший пінг — чек Up одразу
```

## Що дивитися, коли прийшов алерт

| Алерт | Перше, що зробити |
|---|---|
| `zoshyt-backup` DOWN | `ssh zoshyt-prod 'journalctl -t zoshyt-backup --no-pager \| tail -20'`; `rclone lsf b2:zoshyt-backups/pg`; `df -h /` |
| `zoshyt-app-heartbeat` DOWN | `curl -sS https://app.zoshyt.in.ua/health` (503 = БД); `docker compose -f /opt/zoshyt/docker-compose.prod.yml ps`; `… logs app --tail 100`; getUpdates conflict у логах = другий процес на тому самому токені (зокрема zoshyt-py з невичищеним .env) |
| `zoshyt-reminders` DOWN | `… logs app` за 09:00 Europe/Kyiv; чи живий app взагалі |
| усі три DOWN одночасно | VPS або мережа: Hetzner Console, `ssh zoshyt-prod uptime` |
