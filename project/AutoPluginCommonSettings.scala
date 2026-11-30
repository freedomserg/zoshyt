import sbt.Keys.*
import sbt.*

object AutoPluginCommonSettings extends AutoPlugin:

  override val trigger: PluginTrigger = allRequirements

  final override def projectSettings: Seq[Def.Setting[?]] =
    Seq(
      startYear    := Some(2026),
      scalaVersion := Dependencies.ScalaVersion,
      organization := "zoshyt", // groupId = root-пакет
    ) ++ commonSettings ++ autoImportSettings

  lazy val commonSettings =
    lazy val commonScalacOptions = Seq(
      Compile / console / scalacOptions := (Compile / console / scalacOptions).value,
      Test / console / scalacOptions    := (Compile / console / scalacOptions).value,
    )

    lazy val otherCommonSettings = Seq(
      update / evictionWarningOptions := EvictionWarningOptions.empty
    )

    Seq(commonScalacOptions, otherCommonSettings, Build.disableDocs).reduceLeft(_ ++ _)

  // глобальні auto-imports замість дефолтного Predef-набору
  lazy val autoImportSettings = Seq(
    scalacOptions +=
      Seq(
        "java.lang",
        "scala",
        "scala.Predef",
        "scala.annotation",
        "scala.util.chaining",
      ).mkString(start = "-Yimports:", sep = ",", end = ""),
    Test / scalacOptions +=
      Seq(
        "org.scalacheck",
        "org.scalacheck.Prop",
      ).mkString(start = "-Yimports:", sep = ",", end = ""),
  )
