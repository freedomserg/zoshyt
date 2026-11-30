package zoshyt.app.persistence

import zoshyt.app.DbConfig

import doobie.hikari.HikariTransactor
import doobie.implicits.*
import doobie.util.ExecutionContexts

import org.flywaydb.core.Flyway

import cats.effect.{IO, Resource}

// Єдине місце, де app торкається JDBC/Flyway (тонкий адаптер під -Yexplicit-nulls:
// Java-API назовні цього об'єкта не видно). На відміну від lozar — ДВІ ролі (ADR-0023):
// Flyway під migrateUser (owner схеми), пул застосунку під user (без DDL, без UPDATE/DELETE
// на events, без запису в flyway_schema_history).
object Database:

  // Міграціями володіють модулі; app лише перелічує locations (lozar ADR-0006).
  // db/migration/app — разом із першою таблицею app (processed_updates, крок 5).
  private val migrationLocations: List[String] =
    List(
      "classpath:db/migration/journal"
    )

  /** Migrate-on-boot під migrate-роллю; повертає кількість застосованих міграцій. */
  def migrate(cfg: DbConfig): IO[Int] =
    IO.blocking:
      Flyway
        .configure()
        .dataSource(cfg.url, cfg.migrateUser, cfg.pass.value)
        .locations(migrationLocations*)
        .load()
        .migrate()
        .migrationsExecuted

  /** Пул застосунку під app-роллю. */
  def transactor(cfg: DbConfig): Resource[IO, HikariTransactor[IO]] =
    for
      connectEc <- ExecutionContexts.fixedThreadPool[IO](4)
      xa        <- HikariTransactor.newHikariTransactor[IO](
        driverClassName = "org.postgresql.Driver",
        url             = cfg.url,
        user            = cfg.user,
        pass            = cfg.pass.value,
        connectEC       = connectEc,
      )
    yield xa

  /** Перевірка з'єднання для /health і старту. */
  def ping(xa: HikariTransactor[IO]): IO[Unit] =
    sql"select 1".query[Int].unique.transact(xa).void
