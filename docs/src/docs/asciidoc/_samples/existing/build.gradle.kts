import com.github.rahulsom.waena.WaenaExtension

// tag::root-setup[]
plugins {
  id("com.github.rahulsom.waena.root") version "<VERSION>"
  id("com.github.rahulsom.waena.published") version "<VERSION>" apply false
}

allprojects {
  group = "com.example"
}
// end::root-setup[]

// tag::contacts[]
contacts {
  validateEmails = true
  addPerson("maintainer@example.com") {
    moniker("Example Maintainer")
    roles("owner")
    github("https://github.com/example")
  }
}
// end::contacts[]

// tag::license[]
waena {
  license.set(WaenaExtension.License.Apache2)
}
// end::license[]
