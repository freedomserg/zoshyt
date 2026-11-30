package zoshyt.app

import scala.concurrent.duration.*

import io.circe.Json

import org.http4s.circe.*
import org.http4s.dsl.io.*
import org.http4s.{HttpRoutes, Method, Uri}

import cats.effect.IO

// GET /health → 200 {"status":"ok"}, коли БД відповідає; 503 {"status":"db unavailable"}, коли ні.
// JSON — так його читає miniapp (screens/Home.tsx). Таймаут 5 с: без нього відповідь
// «БД лежить» чекала б повний connectionTimeout Hikari (~30 с).
object Health:
  val PingTimeout: FiniteDuration = 5.seconds

  // strictEquality: матчинг роутів порівнює бібліотечні типи http4s.
  private given CanEqual[Method, Method]     = CanEqual.derived
  private given CanEqual[Uri.Path, Uri.Path] = CanEqual.derived

  private def status(value: String): Json = Json.obj("status" -> Json.fromString(value))

  def routes(ping: IO[Unit]): HttpRoutes[IO] =
    HttpRoutes.of[IO]:
      case GET -> Root / "health" =>
        ping
          .timeout(PingTimeout)
          .attempt
          .flatMap:
            case Right(_) => Ok(status("ok"))
            case Left(_)  => ServiceUnavailable(status("db unavailable"))
