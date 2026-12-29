plugins {
    java
    id("org.jmonkeyengine.webimage")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}
tasks.withType<JavaCompile>().configureEach { options.release.set(11) }

val jmeVersion: String = providers.gradleProperty("jmeVersion").get()
dependencies {
    implementation(project(":app"))
    implementation("org.jmonkeyengine:jme3-webgl2:$jmeVersion")
}

jmeWebImage {
    mainClass.set("org.jmonkeyengine.jaimeodyssey.web.WebLauncher")
    title.set(providers.gradleProperty("gameTitle").orElse(providers.gradleProperty("jmeGameTitle")))
    debug.set(providers.gradleProperty("webDebug").map { it.toBooleanStrict() }.orElse(false))
    logo.set(rootProject.file(providers.gradleProperty("gameLogo").getOrElse("icon.png")))
    assets.from(rootProject.file("game-assets/src/main/assets"))
}
