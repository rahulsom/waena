plugins {
  base
  alias(libs.plugins.asciidoctor)
}

repositories {
  mavenCentral()
}

val favicon = files(rootProject.layout.projectDirectory.file("images/waena.svg"))

asciidoc {
  publications.named("main") {
    sourceSet {
      sources {
        include("index.adoc")
      }
      secondarySources {
        include("_sections/**", "_samples/**")
      }
      missingIncludesAreFatal()
      externalSource {
        from(favicon)
        resources {
          include("waena.svg")
        }
      }
    }
    output("asciidoctorj", "html")
  }
}

tasks.assemble {
  dependsOn("asciidoctorAll")
}
