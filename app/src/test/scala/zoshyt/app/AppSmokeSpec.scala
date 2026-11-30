package zoshyt.app

import org.scalatest.freespec.AsyncFreeSpec
import org.scalatest.matchers.should.Matchers

import cats.effect.IO
import cats.effect.testing.scalatest.AsyncIOSpec

// Смоук тест cats-effect-testing (AsyncIOSpec) у app.
final class AppSmokeSpec extends AsyncFreeSpec with AsyncIOSpec with Matchers:
  "IO smoke" - {
    "pure value is returned" in:
      IO.pure(42).asserting(_ shouldBe 42)
  }
