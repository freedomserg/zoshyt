import sbt.*

object Scalac:
  object Keys:
    val warnings = settingKey[Seq[String]]("Configures warnings.")
