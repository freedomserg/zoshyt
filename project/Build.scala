import com.typesafe.sbt.packager.docker.DockerPlugin.autoImport.Docker
import sbt.Keys.*
import sbt.*

object Build:

  lazy val languageAll: String =
    Seq(
      "dynamics",
      "implicitConversions",
      "noAutoTupling",
      "strictEquality",
    ).mkString("-language:", ",", "")

  lazy val disableDocs: Seq[Setting[?]] = Seq(
    Compile / doc / sources                := Seq.empty,
    Compile / packageDoc / publishArtifact := false,
  )

  lazy val disablePublishing: Seq[Setting[?]] = Seq(
    publish / skip        := true,
    publish               := {},
    publishLocal          := {},
    Docker / publish      := {},
    Docker / publishLocal := {},
  )
