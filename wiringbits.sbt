// https://github.com/wiringbits/wiringbits-scala-newbie-warts
lazy val wiringbitsWarts: List[String] = List(
  "cats-effect-warts"
)

ThisBuild / libraryDependencies ++= wiringbitsWarts.map { customWart =>
  "net.wiringbits" %% customWart % "0.4.3"
}

ThisBuild / wartremoverClasspaths ++= {
  given xsbti.FileConverter = fileConverter.value
  (Compile / dependencyClasspath)
    .value
    .files
    .find(item => wiringbitsWarts.exists(item.getFileName.toString.contains))
    .map(_.toUri.toString)
    .toList
}

ThisBuild / wartremoverWarnings += Wart.custom("net.wiringbits.warts.Unsafe")
