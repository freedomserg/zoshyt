package zoshyt.app

import fs2.io.file.{Files, Path}

import org.http4s.implicits.*
import org.http4s.{HttpApp, Method, Request, Status, Uri}
import org.scalatest.freespec.AsyncFreeSpec
import org.scalatest.matchers.should.Matchers

import cats.effect.testing.scalatest.AsyncIOSpec
import cats.effect.{IO, Resource}
import cats.syntax.all.*

// Маршрути процесу без мережі: /health і статика miniapp на тимчасовій теці замість miniapp/dist.
final class HttpRoutesSpec extends AsyncFreeSpec with AsyncIOSpec with Matchers:
  import HttpRoutesSpec.Reply

  // strictEquality: shouldBe порівнює бібліотечний тип http4s.
  private given CanEqual[Status, Status] = CanEqual.derived

  private val IndexHtml = "<!doctype html><title>zoshyt</title>"
  private val AppJs     = "console.log(1)"

  private def write(path: Path, text: String): IO[Unit] =
    // не fs2 writeUtf8: він дає Stream[IO, Nothing], а wart Nothing це забороняє
    IO.blocking(java.nio.file.Files.writeString(path.toNioPath, text)).void

  private val distWithFiles: Resource[IO, Path] =
    Files[IO]
      .tempDirectory
      .evalTap(dir => Files[IO].createDirectory(dir / "assets") *> write(dir / "index.html", IndexHtml) *> write(dir / "assets" / "app.js", AppJs))

  private def app(dist: Path): IO[HttpApp[IO]] =
    MiniappStatic.routes(dist).map(static => static.fold(Health.routes(IO.unit))(Health.routes(IO.unit) <+> _).orNotFound)

  private def call(http: HttpApp[IO], method: Method, uri: Uri): IO[Reply] =
    http.run(Request[IO](method, uri)).flatMap(r => r.as[String].map(Reply(r.status, _)))

  private def get(dist: Resource[IO, Path], uri: Uri): IO[Reply] =
    dist.use(dir => app(dir).flatMap(call(_, Method.GET, uri)))

  "GET /health returns JSON status" in:
    get(distWithFiles, uri"/health").asserting(_ shouldBe Reply(Status.Ok, """{"status":"ok"}"""))

  "GET /health returns 503 JSON when the DB ping fails" in:
    call(Health.routes(IO.raiseError[Unit](RuntimeException("db down"))).orNotFound, Method.GET, uri"/health")
      .asserting(_ shouldBe Reply(Status.ServiceUnavailable, """{"status":"db unavailable"}"""))

  "existing file from dist is served" in:
    get(distWithFiles, uri"/assets/app.js").asserting(_ shouldBe Reply(Status.Ok, AppJs))

  "root gets index.html" in:
    get(distWithFiles, uri"/").asserting(_ shouldBe Reply(Status.Ok, IndexHtml))

  "deep link gets index.html (SPA fallback for BrowserRouter)" in:
    get(distWithFiles, uri"/groups/42").asserting(_ shouldBe Reply(Status.Ok, IndexHtml))

  "unknown /api route stays 404, not HTML" in:
    get(distWithFiles, uri"/api/unknown").asserting(_.status shouldBe Status.NotFound)

  "non-GET is not served by fallback" in:
    distWithFiles.use(dir => app(dir).flatMap(call(_, Method.POST, uri"/groups/42"))).asserting(_.status shouldBe Status.NotFound)

  "missing dist disables static" in:
    get(Files[IO].tempDirectory.map(_ / "absent"), uri"/").asserting(_.status shouldBe Status.NotFound)

  "missing dist keeps /health" in:
    get(Files[IO].tempDirectory.map(_ / "absent"), uri"/health").asserting(_.status shouldBe Status.Ok)

object HttpRoutesSpec:
  final case class Reply(status: Status, body: String) derives CanEqual
