import org.jetbrains.intellij.tasks.RunIdeTask

plugins {
  id("java")
  // id("org.jetbrains.kotlin.jvm") version "1.7.0"
  id("org.jetbrains.intellij") version "1.17.2"
}

group = "org.rri.ideals.server"
version = System.getenv("IDEALS_VERSION") ?: "1.0-SNAPSHOT"

repositories {
  mavenCentral()
}

dependencies {
  implementation("org.eclipse.lsp4j:org.eclipse.lsp4j:0.17.0")
  implementation("io.github.furstenheim:copy_down:1.1")
}

// For first-contact bring-up, exclude features that require updated IDE APIs
sourceSets {
  named("main") {
    java {
      exclude(
        "org/rri/ideals/server/codeactions/**",
        "org/rri/ideals/server/completions/**",
        "org/rri/ideals/server/diagnostics/**",
        "org/rri/ideals/server/symbol/**",
        "org/rri/ideals/server/formatting/**",
        "org/rri/ideals/server/signature/**",
        "org/rri/ideals/server/rename/**",
        // keep only definition + usages; exclude other reference variants for now
        "org/rri/ideals/server/references/FindTypeDefinitionCommand.java",
        "org/rri/ideals/server/references/FindImplementationCommand.java"
      )
    }
  }
}

// Configure Gradle IntelliJ Plugin - read more: https://github.com/JetBrains/gradle-intellij-plugin
val ideaVersion = (findProperty("ideaVersion") as String?)
  ?: System.getenv("IDEA_VERSION")
  ?: "2025.2"

intellij {
  version.set(ideaVersion)
  // Prefer Community for headless server (avoids license requirement)
  val ideaType = (findProperty("ideaType") as String?) ?: System.getenv("IDEA_EDITION") ?: "IC"
  type.set(ideaType)
  pluginsRepositories {
    marketplace()
  }
  // Plugins by platform version
  val basePlugins = mutableListOf("java")
  if (ideaVersion.startsWith("2023.1")) {
    // Provide PythonCore for 231 to satisfy references in FormattingCommandBase
    basePlugins += "PythonCore:231.8109.144"
  }
  plugins.set(basePlugins)
}

tasks.register<RunIdeTask>("plainIdea") {
  maxHeapSize = "4G"
  jvmArgs = listOf(
    "--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED",
    "--add-exports=java.desktop/sun.awt.windows=ALL-UNNAMED",
    "--add-exports=java.desktop/sun.awt.X11=ALL-UNNAMED",
  )
}

tasks {
  test {
    dependencies {
      testImplementation("org.junit.jupiter:junit-jupiter:5.8.2")
      testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.8.2")
    }

    jvmArgs = listOf(
      "--add-opens=java.base/java.lang=ALL-UNNAMED",
      "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
      "--add-opens=java.base/java.io=ALL-UNNAMED",
      "--add-opens=java.desktop/java.awt=ALL-UNNAMED",
      "--add-opens=java.desktop/java.awt.event=ALL-UNNAMED",
      "--add-opens=java.desktop/sun.awt=ALL-UNNAMED",
      "--add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED",
      "--add-opens=java.desktop/sun.awt.windows=ALL-UNNAMED",
      "--add-opens=java.desktop/sun.font=ALL-UNNAMED",
      "--add-opens=java.desktop/javax.swing=ALL-UNNAMED",
      "--add-opens=java.desktop/javax.swing.plaf.basic=ALL-UNNAMED",
      "--add-exports=java.base/sun.nio.ch=ALL-UNNAMED",
      "--add-exports=java.desktop/sun.awt=ALL-UNNAMED",
      "--add-exports=java.desktop/sun.awt.X11=ALL-UNNAMED",
      "--add-exports=java.desktop/sun.awt.windows=ALL-UNNAMED",
      "--add-exports=java.desktop/sun.java2d=ALL-UNNAMED",
      "--add-exports=java.desktop/sun.font=ALL-UNNAMED",
      "--add-exports=jdk.unsupported/sun.misc=ALL-UNNAMED",
      "--add-exports=java.base/jdk.internal.vm=ALL-UNNAMED",
      "-Djdk.module.illegalAccess.silent=true"
    )

    useJUnitPlatform {
      includeEngines("junit-jupiter", "junit-vintage")
    }
  }

  getByName<RunIdeTask>("runIde") {
    maxHeapSize = "4G"
    args = listOf("lsp-server", "tcp", "8989")
    systemProperty("java.awt.headless", true)
  }

  // Set the JVM compatibility versions
  withType<JavaCompile> {
    sourceCompatibility = "17"
    targetCompatibility = "17"
  }

  // Ensure toolchain uses JDK 17 bytecode while Gradle can run on JDK 21
  withType<JavaCompile>().configureEach {
    options.release.set(17)
  }

  patchPluginXml {
    version.set(System.getenv("IDEALS_VERSION"))
    val sinceUntil = when {
      ideaVersion.startsWith("2025.2") -> "252" to "252.*"
      ideaVersion.startsWith("2025.1") -> "251" to "251.*"
      ideaVersion.startsWith("2024.3") -> "243" to "243.*"
      ideaVersion.startsWith("2023.1") -> "231" to "231.*"
      else -> "243" to "243.*"
    }
    sinceBuild.set(sinceUntil.first)
    untilBuild.set(sinceUntil.second)
  }

  signPlugin {
    certificateChain.set(System.getenv("CERTIFICATE_CHAIN"))
    privateKey.set(System.getenv("PRIVATE_KEY"))
    password.set(System.getenv("PRIVATE_KEY_PASSWORD"))
  }

  publishPlugin {
    token.set(System.getenv("PUBLISH_TOKEN"))
  }

  // 251 build fails building searchable options; disable to get a zip
  buildSearchableOptions {
    enabled = false
  }
}
