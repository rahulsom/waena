package com.github.rahulsom.waena

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.snakeyaml.engine.v2.api.Load
import org.snakeyaml.engine.v2.api.LoadSettings
import java.io.File
import java.util.jar.JarFile

class WaenaDocsSamplesTest {
  private val samples = File(System.getProperty("waena.docs.samples"))

  @Test
  fun `tutorial produces a library in Waena's local repository`(@TempDir project: File) {
    setup(project)
    val results = gradleCommands(project, sample("quickstart/publish-local.sh")).map { runGradle(project, it) }

    assertThat(results.first().task(":wrapper")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
    assertThat(results.last().task(":publishNebulaPublicationToLocalRepository")?.outcome)
      .isEqualTo(TaskOutcome.SUCCESS)

    val publishedFiles = bash(project, sample("quickstart/list-artifacts.sh")).lines()
      .filter(String::isNotBlank)
      .map { project.resolve(it) }
    val pom = publishedFiles.single { it.extension == "pom" }
    val version = pom.parentFile.name
    val commit = bash(project, "git rev-parse --short=7 HEAD").trim()
    assertThat(version).contains("-dev.").endsWith(commit)
    val artifact = "waena-demo-$version"
    assertThat(publishedFiles.map(File::getName)).containsExactlyInAnyOrder(
      "$artifact.jar",
      "$artifact-sources.jar",
      "$artifact-javadoc.jar",
      "$artifact.pom",
    )
    JarFile(publishedFiles.single { it.name == "$artifact.jar" }).use {
      assertThat(it.getJarEntry("com/example/Greeting.class")).isNotNull()
    }
    assertThat(pom.readText()).contains(
      "<groupId>com.example</groupId>",
      "<artifactId>waena-demo</artifactId>",
      "<version>$version</version>",
      "The Apache License, Version 2.0",
    )
  }

  @Test
  fun `existing multi-project build configures contacts license and snapshots`(@TempDir project: File) {
    setup(project, "existing/build.gradle.kts")
    copyGradleSample(project, "existing/library/build.gradle.kts", "library/build.gradle.kts")
    project.resolve("settings.gradle.kts").appendText("\ninclude(\"library\")\n")
    bash(project, "git add library settings.gradle.kts && git commit --amend --no-edit")

    val snapshot = gradleCommands(project, sample("release/publish-snapshot.sh")).single()
    assertThat(runGradle(project, snapshot + "--dry-run").output).contains(
      ":library:publishNebulaPublicationToLocalRepository SKIPPED",
      ":library:publishNebulaPublicationToSonatypeRepository SKIPPED",
    )

    runGradle(project, listOf("-PwaenaConfigureRemotePublishing=false", ":library:generatePomFileForNebulaPublication"))
    assertThat(project.resolve("library/build/publications/nebula/pom-default.xml").readText()).contains(
      "<groupId>com.example</groupId>",
      "The Apache License, Version 2.0",
      "maintainer@example.com",
    )
  }

  @Test
  fun `release guides configure GitHub Packages and control JReleaser`(@TempDir project: File) {
    setup(project, "github-packages/build.gradle.kts")

    val enable = gradleCommands(project, sample("release/jreleaser-on.sh")).single()
    assertThat(runGradle(project, enable + listOf("tasks", "--all")).output).contains("jreleaserDeploy")

    val tag = gradleCommands(project, sample("release/publish-tag.sh")).single()
    val workflow = Load(LoadSettings.builder().build()).loadFromString(sample("release/github-actions.yml")) as Map<*, *>
    val step = (workflow["steps"] as List<*>).single() as Map<*, *>
    assertThat((workflow["permissions"] as Map<*, *>)["packages"]).isEqualTo("write")
    assertThat((step["env"] as Map<*, *>)["GITHUB_TOKEN"]).isEqualTo("\${{ secrets.GITHUB_TOKEN }}")
    val actions = gradleCommands(project, step["run"] as String).single()
    assertThat(actions).containsExactlyElementsOf(tag - "--stacktrace")

    listOf(tag, actions).forEach { command ->
      assertThat(runGradle(project, command + "--dry-run").output).contains(
        ":publishNebulaPublicationToGithubPackagesRepository SKIPPED",
        ":jreleaserDeploy SKIPPED",
      )
    }

    val disable = gradleCommands(project, sample("release/jreleaser-off.sh")).single()
    assertThat(runGradle(project, disable + "--dry-run").output)
      .contains(":final SKIPPED", ":publishNebulaPublicationToGithubPackagesRepository SKIPPED")
      .doesNotContain(":jreleaserDeploy")
  }

  private fun setup(project: File, buildScript: String = "quickstart/build.gradle.kts") {
    copyGradleSample(project, "quickstart/settings.gradle.kts", "settings.gradle.kts")
    copyGradleSample(project, buildScript, "build.gradle.kts")
    samples.resolve("quickstart/src").copyRecursively(project.resolve("src"))
    bash(project, sample("quickstart/initialize-git.sh"))
    bash(
      project,
      """
      git branch -M main
      git config --local user.name "Waena Documentation"
      git config --local user.email docs@example.com
      """.trimIndent(),
    )
    project.resolve(".git/info/exclude").appendText("\n.gradle/\nbuild/\ngradle/\ngradlew*\n")
  }

  private fun copyGradleSample(project: File, source: String, target: String) {
    val script = project.resolve(target)
    script.parentFile.mkdirs()
    // TestKit supplies the checked-out plugins in place of a Plugin Portal version.
    script.writeText(sample(source).replace(" version \"<VERSION>\"", ""))
  }

  private fun sample(path: String) = samples.resolve(path).readText()

  private fun runGradle(project: File, args: List<String>) = GradleRunner.create()
    .withProjectDir(project)
    .withTestKitDir(project.resolve(".gradle/test-kit"))
    .withPluginClasspath()
    .withArguments(args)
    .build()

  private fun gradleCommands(project: File, script: String): List<List<String>> {
    // Let Bash parse the sample while routing Gradle invocations through TestKit.
    val output = bash(
      project,
      """
      function gradle { printf '%s\0' "$@" ''; }
      function ./gradlew { gradle "$@"; }
      """.trimIndent() + "\n" + script,
    )
    return output.split("\u0000\u0000").filter(String::isNotBlank).map { it.split('\u0000') }
  }

  private fun bash(project: File, script: String): String {
    val process = ProcessBuilder("bash", "-ec", script)
      .directory(project)
      .redirectError(ProcessBuilder.Redirect.INHERIT)
      .apply {
        environment().putAll(
          mapOf(
            "GIT_AUTHOR_NAME" to "Waena Documentation",
            "GIT_AUTHOR_EMAIL" to "docs@example.com",
            "GIT_COMMITTER_NAME" to "Waena Documentation",
            "GIT_COMMITTER_EMAIL" to "docs@example.com",
            "GIT_CONFIG_NOSYSTEM" to "1",
            "GIT_CONFIG_GLOBAL" to File(project, "gitconfig").absolutePath,
          )
        )
      }
      .start()
    val output = process.inputStream.bufferedReader().use { it.readText() }
    assertThat(process.waitFor()).describedAs(script).isZero()
    return output
  }
}
