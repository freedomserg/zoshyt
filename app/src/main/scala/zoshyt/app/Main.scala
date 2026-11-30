package zoshyt.app

import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger

import cats.effect.{IO, IOApp}
import cats.syntax.all.*

// Єдина точка входу і єдине місце, де cats-effect запускає IO (ADR-0021/0022).
// Скелет: /health + статика miniapp. Далі тут зберуться конфіг (ciris) → Flyway під
// migrate-роллю → пул під app-роллю → /api/* → polling → scheduled fibers.
object Main extends IOApp.Simple:
  private val logger: Logger[IO] = Slf4jLogger.getLogger[IO]

  override def run: IO[Unit] =
    for
      // UTC незалежно від лаунчера (IntelliJ Run, sbt, Docker): macOS віддає застарілу
      // назву зони Europe/Kiev, яку Postgres 17 відхиляє на конекті. ДО першого конекту.
      _      <- IO(java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC")))
      static <- MiniappStatic.routes(MiniappStatic.DefaultDist)
      _      <- static.fold(logger.info(s"${MiniappStatic.DefaultDist} not found: static disabled (dev: page served by Vite)"))(_ => logger.info(s"serving Mini App from ${MiniappStatic.DefaultDist}"))
      routes = static.fold(Health.routes)(Health.routes <+> _)
      // IO.never[Unit], не IO.never: wart Nothing забороняє виведений Nothing.
      _ <- HttpServer.resource(routes).use(_ => logger.info("zoshyt up; GET /health on :8080") *> IO.never[Unit])
    yield ()
