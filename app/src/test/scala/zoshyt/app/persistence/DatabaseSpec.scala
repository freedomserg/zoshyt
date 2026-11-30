package zoshyt.app.persistence

import zoshyt.app.DbConfig
import zoshyt.journal.PostgresTestContainer

import java.sql.SQLException

import scala.concurrent.duration.*

import ciris.Secret
import doobie.implicits.*

import org.scalatest.freespec.FixtureAsyncFreeSpec
import org.scalatest.matchers.should.Matchers

import cats.effect.testing.scalatest.{AsyncIOSpec, CatsResourceIO}
import cats.effect.{IO, Resource}

// Wiring app над БД як на проді: init.sh → Database.migrate під migrate-роллю → пул під
// app-роллю (ADR-0023). Доводить, що пул НЕ під migrate: delete з events йому заборонено.
final class DatabaseSpec extends FixtureAsyncFreeSpec with AsyncIOSpec with CatsResourceIO[DbConfig] with Matchers:
  override protected val ResourceTimeout: Duration = 2.minutes

  override val resource: Resource[IO, DbConfig] =
    PostgresTestContainer.resource.map(pg => DbConfig(pg.jdbcUrl, "zoshyt_app", "zoshyt_migrate", Secret(PostgresTestContainer.Password)))

  "migrate-on-boot applies V1 once, the second boot applies nothing" in: cfg =>
    Database.migrate(cfg).flatMap(first => Database.migrate(cfg).map(first + 100 * _)).asserting(_ shouldBe 1)

  "pool connects as the app role" in: cfg =>
    Database
      .migrate(cfg)
      .flatMap(_ => Database.transactor(cfg).use(xa => Database.ping(xa) *> sql"select current_user".query[String].unique.transact(xa)))
      .asserting(_ shouldBe "zoshyt_app")

  "pool cannot delete from events (permission denied, not migrate)" in: cfg =>
    Database
      .migrate(cfg)
      .flatMap(_ => Database.transactor(cfg).use(xa => sql"delete from events".update.run.transact(xa)))
      .attempt
      .map:
        case Left(e: SQLException) => Option(e.getSQLState).getOrElse("")
        case Left(e)               => s"unexpected: $e"
        case Right(rows)           => s"no error, $rows row(s)"
      .asserting(_ shouldBe "42501")
