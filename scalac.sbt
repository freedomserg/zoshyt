ThisBuild / scalacOptions ++= Seq(
  s"-Wconf:src=${target.value}/.*:s",
  "-Wconf:src=src_managed/.*:s",
  "-Wsafe-init",
  "-Wunused:all",
  "-Wvalue-discard",
  "-Wnonunit-statement",
  "-Xkind-projector",
  "-Yexplicit-nulls",
  "-Yretain-trees",
  "-preview",
  Build.languageAll,
) ++ Scalac.Keys.warnings.value ++
  Seq("-Xmax-inlines", "64") ++
  Seq("-encoding", "UTF-8") ++
  Seq("-rewrite", "-indent") ++
  Seq("-source:3.9-migration", "-explain") ++
  Seq("-deprecation", "-feature")

// fatal warnings тільки в CI; локально — просто попередження
Scalac.Keys.warnings := {
  val fatalWarningsEnabled =
    sys.env.get("CI_FATAL_WARNINGS") match
      case Some(value) if value.equalsIgnoreCase("false") || value == "0" => false
      case Some(value) if value.equalsIgnoreCase("true") || value == "1"  => true
      case _ => insideCI.value

  if insideCI.value && fatalWarningsEnabled then
    Seq(
      "-Wconf:any:error", // scalac warnings
      "-Werror",          // wartremover warts
    )
  else Seq()
}
