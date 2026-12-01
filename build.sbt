ThisBuild / organization := "com.fortemate"
ThisBuild / version      := "0.1.0-SNAPSHOT"
ThisBuild / scalaVersion := "3.10.1"

ThisBuild / description := "Minimal Dice Chess webhook bot in Scala: no engine, no dependencies beyond the shared webhook runtime — picks a random legal turn from the server's own enumeration. Compiled to a GraalVM native image for Azure Functions."

val DiceChessBotRuntimeVersion = "3.0.0"
val MunitVersion               = "1.3.6"

lazy val root = (project in file("."))
  .enablePlugins(NativeImagePlugin)
  .settings(
    name                := "dicechess-bot-scala",
    Compile / mainClass := Some("dicechess.bot.Main"),
    libraryDependencies ++= Seq(
      // The only dependency: HMAC signing, the handshake, TurnContext, and the JDK HttpServer
      // wrapper. Plain `%`, not `%%` — a Java artifact, not cross-built per Scala version.
      "com.fortemate"  % "dicechess-bot-runtime" % DiceChessBotRuntimeVersion,
      "org.scalameta" %% "munit"                 % MunitVersion % Test
    ),
    // native-image comes from the environment (CI: graalvm/setup-graalvm; locally: a GraalVM
    // on PATH). No reflection configs needed; --no-fallback makes any regression a build error
    // instead of a silently-degraded image that needs a JVM at runtime.
    nativeImageInstalled := true,
    nativeImageOptions ++= List("--no-fallback", "--install-exit-handlers"),
    nativeImageOutput := target.value / "native-image" / "dicechess-bot"
  )
