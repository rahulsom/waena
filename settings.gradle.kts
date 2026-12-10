plugins {
    id("com.gradle.develocity") version "4.6.2"
}

develocity {
    buildScan {
        termsOfUseUrl.set("https://gradle.com/terms-of-service")
        termsOfUseAgree.set("yes")
    }
}

rootProject.name = "waena"
includeBuild("gradle/plugins")
include("docs")
include("waena-plugin")
