ThisBuild / wartremoverCrossVersion := CrossVersion.binary

ThisBuild / wartremoverWarnings ++= ContribWart.All ++ Warts.allBut(
  Wart.Any,
  Wart.Overloading,
  Wart.ImplicitParameter,
  Wart.Equals, // вимкнено, бо strictEquality вже покриває
)
