import com.github.rahulsom.waena.WaenaExtension

plugins {
  `java-library`
  id("com.github.rahulsom.waena.root") version "<VERSION>"
  id("com.github.rahulsom.waena.published") version "<VERSION>" apply false
}

group = "com.example"

waena {
  publishModes.set(setOf(WaenaExtension.PublishMode.Central, WaenaExtension.PublishMode.GitHub))
}

// Include this line if the root project itself publishes artifacts.
apply(plugin = "com.github.rahulsom.waena.published")
