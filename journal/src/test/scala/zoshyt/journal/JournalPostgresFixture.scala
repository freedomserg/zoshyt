package zoshyt.journal

import scala.concurrent.duration.*

import com.dimafeng.testcontainers.PostgreSQLContainer
import doobie.Transactor

import org.flywaydb.core.Flyway
import org.scalatest.FixtureAsyncTestSuite
import org.testcontainers.utility.{DockerImageName, MountableFile}

import cats.effect.testing.scalatest.CatsResourceIO
import cats.effect.{IO, Resource}

// БД під трьома ролями (ADR-0015/0023): Flyway — під migrate, перевірки — під кожною роллю.
final case class JournalDb(migrate: Transactor[IO], app: Transactor[IO], readonly: Transactor[IO], applied: Int)

// Postgres (патч як у compose) на клас тестів з ops/db/init.sh у docker-entrypoint-initdb.d:
// ролі й default privileges існують ДО Flyway — інакше тести йшли б під суперюзером і
// REVOKE/тригер нічого не доводили б. Лише міграції journal — модуль не бачить решти.
trait JournalPostgresFixture extends CatsResourceIO[JournalDb]:
  this: FixtureAsyncTestSuite =>

  // Перший запуск тягне образ — дефолтних 10 с замало.
  override protected val ResourceTimeout: Duration = 2.minutes

  override val resource: Resource[IO, JournalDb] =
    Resource
      .make(JournalPostgresFixture.start)(pg => IO.blocking(pg.stop()))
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
  val Image: String            = "postgres:17.12" // той самий патч, що в docker-compose*.yml
  private val Password: String = "zoshyt"         // init.sh дає всім ролям POSTGRES_PASSWORD
  private val InitDbProp       = "zoshyt.initDb"  // задає build.sbt (Test / javaOptions)

  private def start: IO[PostgreSQLContainer] =
    IO.fromOption(sys.props.get(InitDbProp))(IllegalStateException(s"-D$InitDbProp is not set (see build.sbt)"))
      .flatMap: initDb =>
        IO.blocking:
          val pg = PostgreSQLContainer.Def(DockerImageName.parse(Image), databaseName = "zoshyt", username = "postgres", password = Password).createContainer()
          // 0755: entrypoint виконує скрипт як у compose (не source-ить його у своєму shell)
          val _ = pg.container.withCopyFileToContainer(MountableFile.forHostPath(initDb, 493), "/docker-entrypoint-initdb.d/init.sh")
          pg.start()
          pg

  private def migrate(pg: PostgreSQLContainer): Int =
    Flyway
      .configure()
      .dataSource(pg.jdbcUrl, "zoshyt_migrate", Password)
      .locations("classpath:db/migration/journal")
      .load()
      .migrate()
      .migrationsExecuted

  private def transactor(pg: PostgreSQLContainer, role: String): Transactor[IO] =
    Transactor.fromDriverManager[IO]("org.postgresql.Driver", pg.jdbcUrl, role, Password, None)
