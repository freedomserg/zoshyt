package zoshyt.journal

import com.dimafeng.testcontainers.PostgreSQLContainer

import org.testcontainers.utility.{DockerImageName, MountableFile}

import cats.effect.{IO, Resource}

// Postgres (патч як у compose) з ops/db/init.sh у docker-entrypoint-initdb.d: ролі й default
// privileges існують ДО Flyway — інакше тести йшли б під суперюзером і REVOKE/тригер нічого
// не доводили б (ADR-0023). Спільний для journal і app (app бачить тестові класи journal, Cctt).
object PostgresTestContainer:
  val Image: String      = "postgres:17.12" // той самий патч, що в docker-compose*.yml
  val Password: String   = "zoshyt"         // init.sh дає всім ролям POSTGRES_PASSWORD
  private val InitDbProp = "zoshyt.initDb"  // задає build.sbt (testInitDb)

  val resource: Resource[IO, PostgreSQLContainer] =
    Resource.make(start)(pg => IO.blocking(pg.stop()))

  private def start: IO[PostgreSQLContainer] =
    IO.fromOption(sys.props.get(InitDbProp))(IllegalStateException(s"-D$InitDbProp is not set (see build.sbt)"))
      .flatMap: initDb =>
        IO.blocking:
          val pg = PostgreSQLContainer.Def(DockerImageName.parse(Image), databaseName = "zoshyt", username = "postgres", password = Password).createContainer()
          // 0755: entrypoint виконує скрипт як у compose (не source-ить його у своєму shell)
          val _ = pg.container.withCopyFileToContainer(MountableFile.forHostPath(initDb, 493), "/docker-entrypoint-initdb.d/init.sh")
          pg.start()
          pg
