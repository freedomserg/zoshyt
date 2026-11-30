package zoshyt.journal

import scala.concurrent.duration.*

import com.dimafeng.testcontainers.PostgreSQLContainer
import doobie.Transactor

import org.flywaydb.core.Flyway
import org.scalatest.FixtureAsyncTestSuite

import cats.effect.testing.scalatest.CatsResourceIO
import cats.effect.{IO, Resource}

// БД під трьома ролями (ADR-0015/0023): Flyway — під migrate, перевірки — під кожною роллю.
final case class JournalDb(migrate: Transactor[IO], app: Transactor[IO], readonly: Transactor[IO], applied: Int)

// Свіжий Postgres з init.sh на клас тестів; лише міграції journal — модуль не бачить решти.
trait JournalPostgresFixture extends CatsResourceIO[JournalDb]:
  this: FixtureAsyncTestSuite =>

  // Перший запуск тягне образ — дефолтних 10 с замало.
  override protected val ResourceTimeout: Duration = 2.minutes

  override val resource: Resource[IO, JournalDb] =
    PostgresTestContainer
      .resource
      .evalMap: pg =>
        IO.blocking(JournalPostgresFixture.migrate(pg))
          .map(applied =>
            JournalDb(
              JournalPostgresFixture.transactor(pg, "zoshyt_migrate"),
              JournalPostgresFixture.transactor(pg, "zoshyt_app"),
              JournalPostgresFixture.transactor(pg, "zoshyt_readonly"),
              applied,
            )
          )

object JournalPostgresFixture:
  private def migrate(pg: PostgreSQLContainer): Int =
    Flyway
      .configure()
      .dataSource(pg.jdbcUrl, "zoshyt_migrate", PostgresTestContainer.Password)
      .locations("classpath:db/migration/journal")
      .load()
      .migrate()
      .migrationsExecuted

  private def transactor(pg: PostgreSQLContainer, role: String): Transactor[IO] =
    Transactor.fromDriverManager[IO]("org.postgresql.Driver", pg.jdbcUrl, role, PostgresTestContainer.Password, None)
