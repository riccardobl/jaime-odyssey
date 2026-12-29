plugins {
    `java-library`
    id("org.jmonkeyengine.nativeimage")
    id("org.ngengine.libjglios") version "0.11"
}
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}
tasks.withType<JavaCompile>().configureEach { options.release.set(11) }
iOS {
    mainClass.set("org.jmonkeyengine.jaimeodyssey.ios.IosLauncher")
    bundleId.set("org.jmonkeyengine.jaimeodyssey")
    appName.set("Jaime Odyssey")
    appIcon.set(rootProject.file("icon.png"))
    assets.from(rootProject.file("game-assets/src/main/assets"))
}
val useLegacyIos: Boolean = providers.gradleProperty("jmeIosLegacy").map { it.toBooleanStrict() }.getOrElse(false)
val jmeVersion: String = providers.gradleProperty("jmeVersion").get()
dependencies {
    implementation(project(":app"))
    if (useLegacyIos) {
        implementation("org.jmonkeyengine:jme3-ios:$jmeVersion") {
            exclude(group = "org.ngengine", module = "libjglios-core-ios")
            exclude(group = "org.ngengine", module = "libjglios-gles-ios")
            exclude(group = "org.ngengine", module = "libjglios-sdl3-ios")
            exclude(group = "org.ngengine", module = "libjglios-openal-ios")
            exclude(group = "org.ngengine", module = "libjglios-angle-ios")
        }
        implementation("org.ngengine:libjglios-legacy-core-ios:0.11")
        implementation("org.ngengine:libjglios-legacy-gles-ios:0.11")
        implementation("org.ngengine:libjglios-sdl3-ios:0.11")
        implementation("org.ngengine:libjglios-openal-ios:0.11")
    } else {
        implementation("org.jmonkeyengine:jme3-ios:$jmeVersion")
    }
}
