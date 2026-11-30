package zoshyt.app

import com.comcast.ip4s.{ipv4, port}

import org.http4s.dsl.io.*
import org.http4s.ember.server.EmberServerBuilder
import org.http4s.implicits.*
import org.http4s.server.Server
import org.http4s.{HttpRoutes, Method, Uri}

import cats.effect.{IO, Resource}

// GET /health → 200 "ok". Скелет: БД ще нема; `select 1` з таймаутом 5 с — разом зі схемою V1.
// Той самий сервер згодом віддає /api/* (модуль api) і статику miniapp/dist.
object Health:

  // strictEquality: матчинг роутів порівнює бібліотечні типи http4s.
  private given CanEqual[Method, Method]     = CanEqual.derived
  private given CanEqual[Uri.Path, Uri.Path] = CanEqual.derived

  private val routes: HttpRoutes[IO] =
    HttpRoutes.of[IO]:
      case GET -> Root / "health" => Ok("ok")

  def server: Resource[IO, Server] =
    EmberServerBuilder
      .default[IO]
      .withHost(ipv4"0.0.0.0")
      .withPort(port"8080")
      .withHttpApp(routes.orNotFound)
      .build
