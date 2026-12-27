enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "url-toolbox"

include(":app")
include(":core:barcode")
include(":core:data")
include(":core:database")
include(":core:datastore")
include(":core:designsystem")
include(":core:model")
include(":core:network")
include(":core:payload")
include(":core:qr")
include(":core:screenshots")
include(":core:testing")
include(":core:ui")
include(":core:url")
include(":feature:check")
include(":feature:generator")
include(":feature:library")
include(":feature:scanner")
include(":feature:settings")
include(":feature:shortener")
