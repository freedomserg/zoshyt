package zoshyt.app

import com.comcast.ip4s.{ipv4, port}

import org.http4s.HttpRoutes
import org.http4s.ember.server.EmberServerBuilder
import org.http4s.implicits.*
import org.http4s.server.Server

import cats.effect.{IO, Resource}

// Єдиний HTTP-сервер процесу (ADR-0022): /health, далі /api/* (модуль api) і статика miniapp.
// 8080 у внутрішній мережі compose; назовні — лише Caddy (ADR-0014).
object HttpServer:
  def resource(routes: HttpRoutes[IO]): Resource[IO, Server] =
    EmberServerBuilder
      .default[IO]
      .withHost(ipv4"0.0.0.0")
      .withPort(port"8080")
      .withHttpApp(routes.orNotFound)
      .build
