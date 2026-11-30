package zoshyt.app

import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec

// Запобіжник CLAUDE.md: AUTH_MODE=dev у prod → процес падає на старті (config.load → ConfigError).
final class AppConfigSpec extends AnyWordSpec with Matchers:
  "checkAuthMode" should:
    "reject dev auth in prod" in:
      AppConfig.checkAuthMode(AppEnv.Prod, AuthMode.Dev) shouldBe Left[String, AuthMode]("AUTH_MODE=dev is forbidden when APP_ENV=prod")

    "allow telegram auth in prod" in:
      AppConfig.checkAuthMode(AppEnv.Prod, AuthMode.Telegram) shouldBe Right[String, AuthMode](AuthMode.Telegram)

    "allow dev auth in dev" in:
      AppConfig.checkAuthMode(AppEnv.Dev, AuthMode.Dev) shouldBe Right[String, AuthMode](AuthMode.Dev)
