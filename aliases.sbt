import Sbt.*

addCommandAlias("l", "projects")
addCommandAlias("cd", "project")
addCommandAlias("r", "project root")
addCommandAlias("c", "compile")
addCommandAlias("x", "clean")
addCommandAlias("cx", "clean;compile")
addCommandAlias("cc", "Test / compile")
addCommandAlias("ccx", "Test / clean;Test / compile")
addCommandAlias("t", "test")
addCommandAlias("styleCheck", "scalafixAll --check; scalafmtSbtCheck; scalafmtCheckAll")
addCommandAlias("styleFix", "scalafixAll; scalafmtSbt; scalafmtAll")
addCommandAlias("up2date", "reload plugins; dependencyUpdates; reload return; dependencyUpdates")

addCommandAlias("sc", "styleCheck")
addCommandAlias("f", "styleFix")
addCommandAlias("fx", "clean; styleFix")
addCommandAlias("u", "up2date")
addCommandAlias("b", "dependencyTree html --browse")
addCommandAlias("dk", "app/Docker/publishLocal")

onLoadMessage +=
  s"""|
      |╭─────────────────────────────────╮
      |│     List of defined ${styled("aliases")}     │
      |├─────────────┬───────────────────┤
      |│ ${styled("l")}           │ projects          │
      |│ ${styled("cd")}          │ project           │
      |│ ${styled("r")}           │ cd root           │
      |│ ${styled("c")}           │ compile           │
      |│ ${styled("x")}           │ clean             │
      |│ ${styled("cx")}          │ clean + compile   │
      |│ ${styled("cc")}          │ compile test      │
      |│ ${styled("ccx")}         │ clean+compile test│
      |│ ${styled("t")}           │ run test          │
      |│ ${styled("sc")}          │ fmt & fix check   │
      |│ ${styled("f")}           │ fix + fmt         │
      |│ ${styled("fx")}          │ clean + fix + fmt │
      |│ ${styled("u")}           │ dependencyUpdates │
      |│ ${styled("b")}           │ dependency tree   │
      |│ ${styled("dk")}          │ docker image      │
      |╰─────────────┴───────────────────╯""".stripMargin
