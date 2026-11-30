package zoshyt.app

import org.typelevel.log4cats.Logger
import org.typelevel.log4cats.slf4j.Slf4jLogger

import cats.effect.{IO, IOApp}

// Єдина точка входу і єдине місце, де cats-effect запускає IO (ADR-0021/0022).
// Скелет: лише /health. Далі тут зберуться конфіг (ciris) → Flyway під migrate-роллю →
// пул під app-роллю → ember-сервер (api + статика + /health) → polling → scheduled fibers.
object Main extends IOApp.Simple:
  private val logger: Logger[IO] = Slf4jLogger.getLogger[IO]

  override def run: IO[Unit] =
    for
      // UTC незалежно від лаунчера (IntelliJ Run, sbt, Docker): macOS віддає застарілу
      // назву зони Europe/Kiev, яку Postgres 17 відхиляє на конекті. ДО першого конекту.
      _ <- IO(java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC")))
      // IO.never[Unit], не IO.never: wart Nothing забороняє виведений Nothing.
      _ <- Health.server.use(_ => logger.info("zoshyt up; GET /health on :8080") *> IO.never[Unit])
    yield ()
