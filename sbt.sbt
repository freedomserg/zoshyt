import Sbt.*

Global / onChangedBuildSource := ReloadOnSourceChanges

Global / excludeLintKeys ++= Set(
  autoStartServer,
  turbo,
  evictionWarningOptions,
  // sbt 2: native-packager задає ключі Debian/Rpm/Universal, які ми не використовуємо;
  // lintUnused виключає за назвою ключа, без скоупу
  daemonStdoutLogFile,
  executableScriptName,
  name,
  rpmScriptsDirectory,
  sourceDirectory,
)

Test / parallelExecution := false
Test / testOptions += Tests.Argument(TestFrameworks.ScalaTest, "-oSD")
Test / turbo := true

ThisBuild / autoStartServer        := !insideCI.value
ThisBuild / includePluginResolvers := true
ThisBuild / turbo                  := true

ThisBuild / watchBeforeCommand           := Watch.clearScreen
ThisBuild / watchTriggeredMessage        := Watch.clearScreenOnTrigger
ThisBuild / watchForceTriggerOnAnyChange := true

ThisBuild / shellPrompt       := { state => s"${prompt(projectName(state))}> " }
ThisBuild / watchStartMessage := {
  case (iteration, ProjectRef(build, projectName), commands) =>
    Some {
      s"""|~${commands.map(styled).mkString(";")}
          |Monitoring source files for ${prompt(projectName)}...""".stripMargin
    }
}
