pluginManagement {
    plugins {
        val engineVersion: String = providers.gradleProperty("jmeVersion").get()
        id("org.jmonkeyengine.nativeimage") version engineVersion
        id("org.jmonkeyengine.webimage") version engineVersion
    }
    repositories {
        mavenCentral()
        gradlePluginPortal()
        google()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        google()
    }
}
rootProject.name = "jaime-odyssey"

apply(from = "gradle/preview-checkout.gradle")
apply(from = "gradle/lemur-pr.gradle")
apply(from = "gradle/jme-pr.gradle")

include(":platform-web")
include(":app")
include(":platform-desktop")
include(":platform-android")
include(":platform-ios")

val playAssets: Boolean = findProject(":platform-android") != null &&
    providers.gradleProperty("jmePlayAssets").map { it.toBooleanStrict() }.getOrElse(false)
if (findProject(":platform-desktop") != null || playAssets) {
    include(":game-assets")
    if (playAssets) project(":game-assets").buildFileName = "play.gradle.kts"
}
