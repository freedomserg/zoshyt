ThisBuild / semanticdbEnabled := true

ThisBuild / scalafixDependencies += "io.github.dedis" %% "scapegoat-scalafix" % "1.1.4"
ThisBuild / scalafixDependencies += "org.typelevel"   %% "typelevel-scalafix" % "0.5.0"

// локально lint = warning, у CI = error
ThisBuild / scalafixConfig := {
  if insideCI.value then Option(file(".scalafix-ci.conf")) else None
}

// sbt 2: sbt-scalafix читає сирі scalacOptions з ${CSR_CACHE}/… і не бачить wartremover
// (scalacenter/scalafix#2524) — віддаємо розкриті шляхи
Seq(Compile, Test).flatMap { c =>
  Seq(c / compile / scalacOptions := Def.uncached((c / resolvedScalacOptions).value))
}

// sbt 2: Test-SemanticDB не відновлюються з дискового кешу — кладемо їх у test-classes
Test / semanticdbIncludeInJar := true
