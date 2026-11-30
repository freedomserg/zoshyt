import sbt.*

object Dependencies:

  val ScalaVersion = "3.9.0"

  object V:
    val catsCore          = "2.13.0"
    val catsEffect        = "3.7.1"
    val catsEffectTesting = "1.8.0"
    val circe             = "0.14.16"
    val ciris             = "3.15.0"
    val doobie            = "1.0.0-RC12"
    val flyway            = "13.4.0"
    val http4s            = "0.23.36"
    val log4cats          = "2.8.0"
    val logback           = "1.6.3"
    val scalacheck        = "1.20.0"
    val scalatest         = "3.2.20"
    val testcontainers    = "0.44.1"
  object Deps:
    val catsCore          = "org.typelevel"  %% "cats-core"                       % V.catsCore
    val catsEffect        = "org.typelevel"  %% "cats-effect"                     % V.catsEffect
    val catsEffectTesting = "org.typelevel"  %% "cats-effect-testing-scalatest"   % V.catsEffectTesting % Test
    val catsEffectTestkit = "org.typelevel"  %% "cats-effect-testkit"             % V.catsEffect        % Test
    val circeCore         = "io.circe"       %% "circe-core"                      % V.circe
    val circeGeneric      = "io.circe"       %% "circe-generic"                   % V.circe
    val circeParser       = "io.circe"       %% "circe-parser"                    % V.circe
    val ciris             = "is.cir"         %% "ciris"                           % V.ciris
    val doobieCore        = "org.tpolecat"   %% "doobie-core"                     % V.doobie
    val doobieHikari      = "org.tpolecat"   %% "doobie-hikari"                   % V.doobie
    val doobiePostgres    = "org.tpolecat"   %% "doobie-postgres"                 % V.doobie
    val doobiePgCirce     = "org.tpolecat"   %% "doobie-postgres-circe"           % V.doobie
    val flywayCore        = "org.flywaydb"    % "flyway-core"                     % V.flyway
    val flywayPostgres    = "org.flywaydb"    % "flyway-database-postgresql"      % V.flyway
    val http4sCirce       = "org.http4s"     %% "http4s-circe"                    % V.http4s
    val http4sDsl         = "org.http4s"     %% "http4s-dsl"                      % V.http4s
    val http4sEmberClient = "org.http4s"     %% "http4s-ember-client"             % V.http4s
    val http4sEmberServer = "org.http4s"     %% "http4s-ember-server"             % V.http4s
    val log4cats          = "org.typelevel"  %% "log4cats-slf4j"                  % V.log4cats
    val logback           = "ch.qos.logback"  % "logback-classic"                 % V.logback
    val scalacheck        = "org.scalacheck" %% "scalacheck"                      % V.scalacheck        % Test
    val scalatest         = "org.scalatest"  %% "scalatest"                       % V.scalatest         % Test
    val testcontainersPg  = "com.dimafeng"   %% "testcontainers-scala-postgresql" % V.testcontainers    % Test
    val testcontainersSt  = "com.dimafeng"   %% "testcontainers-scala-scalatest"  % V.testcontainers    % Test

    // набори для модулів
    val testing: Seq[ModuleID] = Seq(scalatest, scalacheck)
    val circe: Seq[ModuleID]   = Seq(circeCore, circeGeneric, circeParser)
    val doobie: Seq[ModuleID]  = Seq(doobieCore, doobiePostgres, doobieHikari)
    val flyway: Seq[ModuleID]  = Seq(flywayCore, flywayPostgres)
    val logging: Seq[ModuleID] = Seq(log4cats, logback)
