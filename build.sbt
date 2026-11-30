import Dependencies.Deps
import Sbt.Cctt

// Межі модульного моноліту = dependsOn (ADR-0022). Порушення графа — помилка компіляції:
//   core ← journal, telegram, api, app;  journal ← api, app;  telegram ← app;  api ← app.
//   journal ↛ telegram, api;  telegram ↛ journal, api;  api ↛ telegram, app.
// Тести БД монтують той самий ops/db/init.sh, що compose і VPS (ролі ДО Flyway, ADR-0023).
// Абсолютний шлях: форк тестів стартує з теки модуля, відносний був би крихким.
lazy val testInitDb: Def.Setting[?] =
  Test / javaOptions += s"-Dzoshyt.initDb=${((ThisBuild / baseDirectory).value / "ops" / "db" / "init.sh").getAbsolutePath}"

lazy val root: Project = (project in file("."))
  .settings(name := "zoshyt")
  .settings(Build.disablePublishing)
  .aggregate(`app`, `api`, `core`, `journal`, `telegram`)

// спільні типи без ефектів: SchoolId, TeacherId, LessonRef, Money; трейт Notifier[F].
// БЕЗ cats-effect/doobie/http4s. Тримати малим.
lazy val `core` = project
  .settings(libraryDependencies ++= Seq(Deps.catsCore) ++ Deps.circe ++ Deps.testing)

// ядро домену: події, агрегати, команди/запити, EventStore (doobie).
// Володіє schools / teachers / school_members / events і міграціями db/migration/journal.
// Не бачить http4s-server, telegram, initData.
lazy val `journal` = project
  .dependsOn(`core` % Cctt)
  .settings(
    libraryDependencies ++= Seq(Deps.catsEffect, Deps.doobiePgCirce) ++ Deps.doobie ++ Deps.testing ++ Deps.flyway.map(_ % Test) ++
      Seq(Deps.catsEffectTesting, Deps.testcontainersPg, Deps.testcontainersSt),
    // Свіжа JVM, щоб Ryuk прибирав контейнери; UTC, бо форк не читає .jvmopts.
    Test / fork := true,
    Test / javaOptions += "-Duser.timezone=UTC",
    testInitDb,
  )

// ТІЛЬКИ транспорт Bot API: клієнт, polling-stream апдейтів, типи, sendMessage, web_app-кнопка.
// Нічого не знає про заклади й журнал. Хендлери — в app.bot.
lazy val `telegram` = project
  .dependsOn(`core` % Cctt)
  .settings(libraryDependencies ++= Seq(Deps.catsEffect, Deps.http4sEmberClient, Deps.http4sCirce) ++ Deps.circe ++ Deps.testing ++ Seq(Deps.catsEffectTesting))

// HTTP API Mini App: маршрути /api/*, DTO + circe; пакет zoshyt.api.auth (initData).
// Повертає HttpRoutes[F], сервер не запускає; Notifier[F] отримує параметром.
lazy val `api` = project
  .dependsOn(`core` % Cctt, `journal` % Cctt)
  .settings(libraryDependencies ++= Seq(Deps.catsEffect, Deps.http4sDsl, Deps.http4sCirce) ++ Deps.circe ++ Deps.testing ++ Seq(Deps.catsEffectTesting))

// Main, конфіг (ciris), wiring, Flyway, ember-сервер (api + статика miniapp + /health),
// polling, scheduled fibers, хендлери бота (zoshyt.app.bot). Єдине місце, де модулі
// зустрічаються. Єдине місце з unsafeRun.
lazy val `app` = project
  .dependsOn(`core` % Cctt, `journal` % Cctt, `telegram` % Cctt, `api` % Cctt)
  .enablePlugins(JavaAppPackaging, DockerPlugin)
  .settings(
    libraryDependencies ++= Seq(
      Deps.catsEffect,
      Deps.ciris,
      Deps.http4sEmberServer,
      Deps.http4sDsl,
      Deps.http4sCirce
    ) ++ Deps.circe ++ Deps.doobie ++ Deps.flyway ++ Deps.logging ++ Deps.testing ++ Seq(
      Deps.catsEffectTesting,
      Deps.catsEffectTestkit,
      Deps.testcontainersPg,
    ),
    Compile / mainClass := Some("zoshyt.app.Main"),
    // Збірка Mini App → miniapp/dist в образі (WORKDIR /opt/docker; шлях читає MiniappStatic).
    // Один образ = один тег = один відкат. Без dist образ не збирається: інакше прод
    // тихо віддав би 404 замість Mini App. uncached: вміст теки не є входом задачі для кешу sbt 2.
    Universal / mappings ++= Def.uncached {
      val dist = (ThisBuild / baseDirectory).value / "miniapp" / "dist"
      if !(dist / "index.html").isFile then sys.error(s"$dist/index.html not found: run `pnpm -C miniapp build` first")
      val converter = fileConverter.value
      Path.allSubpaths(dist).toSeq.map((file, rel) => converter.toVirtualFile(file.toPath) -> s"miniapp/dist/$rel")
    },
    // Свіжа JVM на прогін: Ryuk прибирає testcontainers лише після виходу JVM, а сервер sbt живе довго.
    Test / fork := true,
    // Форк не успадковує .jvmopts: без UTC macOS дає Europe/Kiev, яку Postgres 17 відхиляє.
    Test / javaOptions += "-Duser.timezone=UTC",
    testInitDb,
  )
