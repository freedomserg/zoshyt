import com.typesafe.sbt.packager.Keys.packageName
import com.typesafe.sbt.packager.archetypes.JavaAppPackaging
import com.typesafe.sbt.packager.docker.DockerPlugin.autoImport.*
import com.typesafe.sbt.packager.docker.{DockerPermissionStrategy, DockerPlugin}
import sbt.Keys.{baseDirectory, fileConverter, mappings, version}
import sbt.*

// Застосовується лише до модулів з JavaAppPackaging + DockerPlugin — тобто до `app`.
// 8080 — ember-сервер (API Mini App, статика miniapp, /health); Caddy ходить на app:8080
// у внутрішній мережі compose. Published ports — лише в caddy (ADR-0014). ≠ lozar, де порожньо.
object AutoPluginDockerSettings extends AutoPlugin:
  final override def trigger  = allRequirements
  final override def requires = JavaAppPackaging && DockerPlugin

  final override def projectSettings =
    Seq(
      dockerBaseImage          := "eclipse-temurin:21-jre",
      dockerRepository         := Some("ghcr.io/freedomserg"),
      dockerUpdateLatest       := true,
      dockerGroupLayers        := PartialFunction.empty,
      dockerPermissionStrategy := DockerPermissionStrategy.CopyChown,
      dockerExposedPorts       := Seq(8080),
      Docker / packageName     := "zoshyt",
      // тег образу = коміт; у CI GITHUB_SHA задано, локально — version.sbt
      Docker / version := sys.env.get("GITHUB_SHA").map(_.take(12)).getOrElse(version.value),
      Docker / mappings += {
        val dockerignore = baseDirectory.value / "../.dockerignore"
        fileConverter.value.toVirtualFile(dockerignore.toPath) -> ".dockerignore"
      },
    )
