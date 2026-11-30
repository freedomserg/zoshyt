package zoshyt.app

import io.circe.Json

import org.http4s.circe.*
import org.http4s.dsl.io.*
import org.http4s.{HttpRoutes, Method, Uri}

import cats.effect.IO

// GET /health → 200 {"status":"ok"} (JSON — так його читає miniapp, screens/Home.tsx).
// Скелет: БД ще нема; `select 1` з таймаутом 5 с і 503 — разом зі схемою V1.
object Health:

  // strictEquality: матчинг роутів порівнює бібліотечні типи http4s.
  private given CanEqual[Method, Method]     = CanEqual.derived
  private given CanEqual[Uri.Path, Uri.Path] = CanEqual.derived

  val routes: HttpRoutes[IO] =
    HttpRoutes.of[IO]:
      case GET -> Root / "health" => Ok(Json.obj("status" -> Json.fromString("ok")))
