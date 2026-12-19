import com.adarshr.gradle.testlogger.theme.ThemeType
import com.github.rahulsom.waena.CreateVersionFileTask
import org.gradle.plugin.compatibility.compatibility

plugins {
  `kotlin-dsl`
  alias(libs.plugins.gradlePublish)
  alias(libs.plugins.testLogger)
  id("com.github.rahulsom.waena.version-file")
}

java {
  withSourcesJar()
}

repositories {
  mavenCentral()
  gradlePluginPortal()
}

dependencies {
  implementation(libs.nebulaRelease)
  implementation(libs.nebulaPublish)
  implementation(libs.nebulaContacts)
  implementation(libs.gradleInfo)
  implementation(libs.taskTree)
  implementation(libs.jreleaser)
  implementation(libs.nebulaInfo)

  testImplementation(libs.bundles.junit)
  testImplementation(libs.assertJ)
  testImplementation(libs.jgit)
  testImplementation(libs.mockitoCore)
  testImplementation(libs.mockitoKotlin)
  testImplementation(libs.snakeyamlEngine)
}

gradlePlugin {
  val waenaRoot by plugins.creating {
    id = "com.github.rahulsom.waena.root"
    implementationClass = "com.github.rahulsom.waena.WaenaRootPlugin"
    displayName = "Waena Plugin for Root Modules"
    description = "Configures the root project to publish to Maven Central."
    tags.set(mutableSetOf("publishing", "mavencentral"))
    compatibility {
      features {
        // Creating jreleaserDeploy reads Nebula dependency reports, which reject Configuration Cache access.
        configurationCache = false
      }
    }
  }
  val waenaPublished by plugins.creating {
    id = "com.github.rahulsom.waena.published"
    implementationClass = "com.github.rahulsom.waena.WaenaPublishedPlugin"
    displayName = "Waena Plugin for Published Modules"
    description = "Marks a module as one to be published to Maven Central."
    tags.set(mutableSetOf("publishing", "mavencentral"))
    compatibility {
      features {
        // Publishing requires the Waena root plugin, whose remote publishing setup fails with Configuration Cache.
        configurationCache = false
      }
    }
  }
  website.set("https://github.com/rahulsom/waena")
  vcsUrl.set("https://github.com/rahulsom/waena.git")
}

val createVersionFileOutputDir = tasks.named<CreateVersionFileTask>("createVersionFile").flatMap { it.outputDir }

sourceSets {
  main {
    resources {
      srcDir(createVersionFileOutputDir)
    }
  }
}

project.tasks.named("processResources").configure {
  dependsOn("createVersionFile")
}

project.tasks.named("sourcesJar").configure {
  dependsOn("createVersionFile")
}

listOf("final", "candidate").forEach { taskName ->
  rootProject.tasks.named(taskName).configure {
    dependsOn(tasks.named("publishPlugins"))
  }
}

tasks.named("publishPlugins").configure {
  mustRunAfter("check")
}

tasks.withType<Test> {
  useJUnitPlatform()
  maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1)
}

val docsSamples = layout.projectDirectory.dir("../docs/src/docs/asciidoc/_samples")
tasks.test {
  inputs.dir(docsSamples).withPathSensitivity(PathSensitivity.RELATIVE)
  systemProperty("waena.docs.samples", docsSamples.asFile.absolutePath)
}

testlogger {
  theme = if (System.getProperty("idea.active") == "true") ThemeType.PLAIN_PARALLEL else ThemeType.MOCHA_PARALLEL
  slowThreshold = 5000

  showPassed = true
  showSkipped = false
  showFailed = true
}
