package zoshyt.app

import ciris.{ConfigDecoder, ConfigError, ConfigKey, ConfigValue, Effect, Secret, env}

import cats.syntax.all.*

// Конфіг читається ЛИШЕ тут і лише з env (ciris); доменні модулі про env не знають.
// Перелік змінних — план, крок 1 (вирівняно з lozar; не плодити). Дефолти — під
// локальний dev (docker-compose postgres на :5433); prod задає все через .env на VPS.
// value — як у env і в логах (wart ToString забороняє автоматичний toString enum-а).
enum AppEnv(val value: String) derives CanEqual:
  case Dev  extends AppEnv("dev")
  case Prod extends AppEnv("prod")

enum AuthMode(val value: String) derives CanEqual:
  case Telegram extends AuthMode("telegram")
  case Dev      extends AuthMode("dev")

// Дві ролі (ADR-0023): Flyway — під migrateUser, пул застосунку — під user. Пароль один.
final case class DbConfig(
  url: String,
  user: String,
  migrateUser: String,
  pass: Secret[String],
)

final case class TelegramConfig(
  token: Secret[String],
  webappUrl: String,
  adminChatId: Option[Long],
)

final case class HealthchecksConfig(
  appUrl: Option[Secret[String]],
  remindersUrl: Option[Secret[String]],
)

final case class AppConfig(
  env: AppEnv,
  authMode: AuthMode,
  db: DbConfig,
  telegram: TelegramConfig,
  healthchecks: HealthchecksConfig,
)

object AppConfig:
  val config: ConfigValue[Effect, AppConfig] =
    (
      env("APP_ENV").as[AppEnv].default(AppEnv.Dev),
      env("AUTH_MODE").as[AuthMode].default(AuthMode.Telegram),
      env("DB_URL").default("jdbc:postgresql://localhost:5433/zoshyt"),
      env("DB_USER").default("zoshyt_app"),
      env("DB_MIGRATE_USER").default("zoshyt_migrate"),
      env("DB_PASS").secret.default(Secret("zoshyt")),
      requiredEnv("TELEGRAM_BOT_TOKEN").secret,
      requiredEnv("WEBAPP_URL"),
      optionalEnv[Long]("ADMIN_CHAT_ID"),
      optionalEnv[String]("HC_APP_URL").map(_.map(Secret(_))),
      optionalEnv[String]("HC_REMINDERS_URL").map(_.map(Secret(_))),
    ).parTupled
      .flatMap:
        (
          appEnv,
          authMode,
          dbUrl,
          dbUser,
          dbMigrateUser,
          dbPass,
          tgToken,
          webappUrl,
          adminChatId,
          hcApp,
          hcReminders
        ) =>
          checkAuthMode(appEnv, authMode).fold(
            error => ConfigValue.failed(ConfigError(error)),
            mode =>
              ConfigValue.default(
                AppConfig(
                  appEnv,
                  mode,
                  DbConfig(dbUrl, dbUser, dbMigrateUser, dbPass),
                  TelegramConfig(tgToken, webappUrl, adminChatId),
                  HealthchecksConfig(hcApp, hcReminders),
                )
              ),
          )

  // CLAUDE.md: AUTH_MODE=dev у prod → процес МУСИТЬ впасти на старті (DevAuth довіряє
  // заголовку X-Dev-User-Id — у проді це вхід без автентифікації).
  def checkAuthMode(appEnv: AppEnv, authMode: AuthMode): Either[String, AuthMode] =
    if appEnv == AppEnv.Prod && authMode == AuthMode.Dev then Left[String, AuthMode]("AUTH_MODE=dev is forbidden when APP_ENV=prod")
    else Right[String, AuthMode](authMode)

  private given ConfigDecoder[String, AppEnv] =
    ConfigDecoder[String].mapOption("APP_ENV (dev|prod)")(s => AppEnv.values.find(_.value.equalsIgnoreCase(s.trim)))

  private given ConfigDecoder[String, AuthMode] =
    ConfigDecoder[String].mapOption("AUTH_MODE (telegram|dev)")(s => AuthMode.values.find(_.value.equalsIgnoreCase(s.trim)))

  // Порожнє значення (`ADMIN_CHAT_ID=` у .env) — як відсутнє: docker env_file
  // і `source .env` дають порожній рядок, а не відсутню змінну.
  private def optionalEnv[A](name: String)(using ConfigDecoder[String, A]): ConfigValue[Effect, Option[A]] =
    env(name)
      .option
      .flatMap:
        case Some(value) if value.trim.nonEmpty => ConfigValue.loaded(ConfigKey.env(name), value.trim).as[A].option
        case _ => ConfigValue.default(None)

  // Порожнє значення — як відсутнє: старт падає з «Missing environment variable», а не з 404 від Telegram.
  private def requiredEnv(name: String): ConfigValue[Effect, String] =
    env(name).flatMap: value =>
      if value.trim.nonEmpty then ConfigValue.loaded(ConfigKey.env(name), value.trim)
      else ConfigValue.missing(ConfigKey.env(name))
