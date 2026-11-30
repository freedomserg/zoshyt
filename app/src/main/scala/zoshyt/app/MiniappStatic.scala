package zoshyt.app

import fs2.io.file.{Files, Path}

import org.http4s.server.staticcontent.{FileService, fileService}
import org.http4s.{HttpRoutes, Method, Request, StaticFile}

import cats.data.OptionT
import cats.effect.IO
import cats.syntax.all.*

// Статика Mini App (збірка `pnpm -C miniapp build`) з того самого сервера, що й /api.
// Шлях — відносно робочої теки: локально корінь репо (у dev теки зазвичай нема —
// сторінку віддає Vite), в образі WORKDIR /opt/docker, куди build.sbt кладе miniapp/dist.
object MiniappStatic:
  val DefaultDist: Path = Path("miniapp/dist")

  private given CanEqual[Method, Method] = CanEqual.derived

  // Нема теки → None (маршрутів статики нема). Є → файли + SPA-fallback.
  def routes(dist: Path): IO[Option[HttpRoutes[IO]]] =
    Files[IO].isDirectory(dist).map(exists => Option.when(exists)(files(dist) <+> spaFallback(dist)))

  private def files(dist: Path): HttpRoutes[IO] =
    fileService[IO](FileService.Config[IO](systemPath = dist.toString))

  // BrowserRouter (react-router): глибоке посилання без файлу → index.html.
  // /api/* сюди не потрапляє — невідомий маршрут API лишається 404, а не HTML.
  private def spaFallback(dist: Path): HttpRoutes[IO] =
    HttpRoutes[IO]: req =>
      if isApi(req) || req.method != Method.GET then OptionT.none
      else StaticFile.fromPath(dist / "index.html", Option(req))

  private def isApi(req: Request[IO]): Boolean =
    req.pathInfo.segments.headOption.exists(_.decoded() == "api")
