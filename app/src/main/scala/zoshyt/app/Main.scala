package zoshyt.app

import zoshyt.app.persistence.Database

import org.http4s.HttpRoutes
import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger

import cats.effect.{IO, IOApp, Resource}
import cats.syntax.all.*

// Єдина точка входу і єдине місце, де cats-effect запускає IO (ADR-0021/0022).
// Конфіг → Flyway під migrate-роллю (migrate-on-boot, один інстанс) → пул під app-роллю →
// HTTP-сервер (/health + статика miniapp). Далі тут: /api/* (модуль api), polling бота,
// scheduled fibers (крок 5). Помилка будь-якого кроку старту завершує процес — docker
// перезапускає.
object Main extends IOApp.Simple:
  private val logger: Logger[IO] = Slf4jLogger.getLogger[IO]

  override def run: IO[Unit] =
    for
      // UTC незалежно від лаунчера (IntelliJ Run, sbt, Docker): macOS віддає застарілу
      // назву зони Europe/Kiev, яку Postgres 17 відхиляє на конекті. ДО першого конекту.
      _       <- IO(java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC")))
      cfg     <- AppConfig.config.load[IO]
      applied <- Database.migrate(cfg.db)
      _       <- logger.info(s"Flyway: applied $applied migration(s)")
      // IO.never[Unit], не IO.never: wart Nothing забороняє виведений Nothing.
      _ <- services(cfg).use(_ => IO.never[Unit])
    yield ()

  private def services(cfg: AppConfig): Resource[IO, Unit] =
    for
      xa     <- Database.transactor(cfg.db)
      _      <- Resource.eval(Database.ping(xa) *> logger.info("DB connection: ok"))
      static <- Resource.eval(staticRoutes)
      _      <- HttpServer.resource(Health.routes(Database.ping(xa)) <+> static)
      _      <- Resource.eval(logger.info(s"zoshyt up (env=${cfg.env.value}, auth=${cfg.authMode.value}); GET /health on :8080"))
    yield ()

  // Нема miniapp/dist (dev: сторінку віддає Vite) → без статики, лише рядок у лог.
  private def staticRoutes: IO[HttpRoutes[IO]] =
    MiniappStatic
      .routes(MiniappStatic.DefaultDist)
      .flatTap(found =>
        found.fold(logger.info(s"${MiniappStatic.DefaultDist} not found: static disabled (dev: page served by Vite)"))(_ => logger.info(s"serving Mini App from ${MiniappStatic.DefaultDist}"))
      )
      .map(_.getOrElse(HttpRoutes.empty[IO]))
