package zoshyt.core

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

// Димовий тест тестового стеку core (scalatest + голий scalacheck; Prop.* — через Test/-Yimports).
final class CoreSmokeSpec extends AnyWordSpec with Matchers:
  "core test stack" should:
    "run a property check" in:
      val commutative = forAll((a: Int, b: Int) => a + b == b + a)
      Test.check(Test.Parameters.default, commutative).passed shouldBe true
