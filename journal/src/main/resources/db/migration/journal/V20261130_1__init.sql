-- Схема V1 модуля journal: schools, teachers, school_members, events.
-- Порт alembic-ревізії 20260919_1_init (тег python-final) 1:1 — типи, порядок колонок,
-- імена обмежень; перевірено diff-ом pg_dump --schema-only. Нове відносно порту
-- (ADR-0023): тригер append-only на events і REVOKE на flyway_schema_history.
-- Виконується під zoshyt_migrate (owner); права app/readonly дають default privileges
-- з ops/db/init.sh. ADR-0016/0017 (DROP one_owner_per_school, kind) — окремими міграціями.

create table schools (
  id          uuid not null,
  name        text not null,
  tz          text not null default 'Europe/Kyiv',
  -- Лічильник журналу: seq видає journal через UPDATE ... RETURNING last_seq (ADR-0015).
  last_seq    integer not null default 0,
  created_at  timestamptz not null default now(),
  constraint schools_pkey primary key (id)
);

create table teachers (
  id            uuid not null,
  tg_user_id    bigint,
  display_name  text not null,
  created_at    timestamptz not null default now(),
  last_seen_at  timestamptz,
  constraint teachers_pkey primary key (id),
  constraint teachers_tg_user_id_key unique (tg_user_id)
);

create table school_members (
  school_id   uuid not null,
  teacher_id  uuid not null,
  role        text not null,
  constraint school_members_pkey primary key (school_id, teacher_id),
  constraint school_members_role_check check (role in ('owner', 'teacher')),
  constraint school_members_school_id_fkey foreign key (school_id) references schools (id),
  constraint school_members_teacher_id_fkey foreign key (teacher_id) references teachers (id)
);

-- Рівно один owner на школу — частковий унікальний індекс (знімає ADR-0016 окремо).
create unique index one_owner_per_school on school_members (school_id) where role = 'owner';

create table events (
  id                bigserial not null,
  school_id         uuid not null,
  seq               integer not null,
  event_type        text not null,
  event_version     integer not null,
  payload           jsonb not null,
  -- nullable — системні події без актора
  actor_teacher_id  uuid,
  occurred_at       timestamptz not null,
  recorded_at       timestamptz not null default now(),
  constraint events_pkey primary key (id),
  -- FK без ON DELETE (NO ACTION): школи й викладачів не видаляємо, а спроба
  -- видалення не має тихо ламати журнал (ADR-0015).
  constraint events_school_id_fkey foreign key (school_id) references schools (id),
  constraint events_actor_teacher_id_fkey foreign key (actor_teacher_id) references teachers (id),
  -- Канонічний порядок журналу; єдиний додатковий індекс V1.
  constraint events_school_id_seq_key unique (school_id, seq)
);

-- Append-only гарантує БД, не код (ADR-0003, ADR-0015). Default privileges уже видали
-- zoshyt_app повний DML — тому саме REVOKE. TRUNCATE app не має взагалі.
revoke update, delete on events from zoshyt_app;

-- Друга лінія (ADR-0023): ловить і migrate/суперюзера в data-міграціях. pg_restore (COPY)
-- не зачіпає; TRUNCATE рядковий тригер не ловить — свідомо. Обхід для backfill —
-- DISABLE/ENABLE TRIGGER парою в одній міграції з коментарем «чому».
create function events_append_only() returns trigger language plpgsql as $$
begin raise exception 'events is append-only'; end $$;

create trigger events_append_only
  before update or delete on events
  for each row execute function events_append_only();

-- flyway_schema_history створив Flyway під zoshyt_migrate до цієї міграції, тож default
-- privileges видали app DML і на неї; застосунок не повинен переписувати історію міграцій.
revoke insert, update, delete on flyway_schema_history from zoshyt_app;
