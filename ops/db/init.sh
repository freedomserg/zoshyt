#!/bin/bash
# Ролі БД (ADR-0015, ADR-0023). Образ postgres виконує цей скрипт ОДИН раз — при першому
# старті ПОРОЖНЬОГО volume. Локально після змін: docker compose down -v.
# Той самий скрипт монтують dev-compose, prod-compose і testcontainers у тестах БД
# (ролі існують ДО Flyway; без них тести йшли б під суперюзером і нічого не доводили б).
#   zoshyt_migrate  — owner бази; під ним ходить лише Flyway на старті app (DB_MIGRATE_USER)
#   zoshyt_app      — пул застосунку (DB_USER); UPDATE/DELETE на events знімає міграція init
#   zoshyt_readonly — SELECT-only; для людини (ssh-тунель + DBeaver, ADR-0014)
# Паролі — з env (один пароль на всіх; compose мапить DB_PASS у POSTGRES_PASSWORD),
# у SQL не хардкодяться.
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-SQL
	CREATE ROLE zoshyt_migrate  LOGIN PASSWORD '$POSTGRES_PASSWORD';
	CREATE ROLE zoshyt_app      LOGIN PASSWORD '$POSTGRES_PASSWORD';
	CREATE ROLE zoshyt_readonly LOGIN PASSWORD '$POSTGRES_PASSWORD';
	ALTER DATABASE "$POSTGRES_DB" OWNER TO zoshyt_migrate;
SQL

# Майбутні таблиці/sequence, створені міграціями під zoshyt_migrate, отримують права
# автоматично, без GRANT у кожній міграції (і flyway_schema_history теж — тому міграція
# init відкликає в app DML на неї). USAGE на sequences — інакше INSERT у таблицю з
# bigserial під app впаде. readonly: SELECT на майбутні таблиці + на вже наявні (на
# свіжому volume їх ще нема; рядок потрібен, якщо скрипт колись проганяють руками).
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-SQL
	ALTER DEFAULT PRIVILEGES FOR ROLE zoshyt_migrate
		GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO zoshyt_app;
	ALTER DEFAULT PRIVILEGES FOR ROLE zoshyt_migrate
		GRANT USAGE, SELECT ON SEQUENCES TO zoshyt_app;
	ALTER DEFAULT PRIVILEGES FOR ROLE zoshyt_migrate
		GRANT SELECT ON TABLES TO zoshyt_readonly;
	GRANT SELECT ON ALL TABLES IN SCHEMA public TO zoshyt_readonly;
SQL
