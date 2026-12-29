plugins {
    application
    id("io.github.javapackager") version "2.0.0"
}
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}
tasks.withType<JavaCompile>().configureEach { options.release.set(11) }
application {
    mainClass.set("org.jmonkeyengine.jaimeodyssey.desktop.DesktopLauncher")
    applicationDefaultJvmArgs = buildList {
        add("-XX:+UseCompactObjectHeaders")
        if (System.getProperty("os.name").lowercase().contains("mac")) add("-XstartOnFirstThread")
    }
}
val jmeVersion: String = providers.gradleProperty("jmeVersion").get()
dependencies {
    implementation(project(":app"))
    implementation("org.jmonkeyengine:jme3-desktop:$jmeVersion")
    implementation("org.jmonkeyengine:jme3-lwjgl3:$jmeVersion")
}
apply(from = rootProject.file("gradle/libs/desktop-assets.gradle"))
apply(from = rootProject.file("gradle/libs/verified-download.gradle"))
tasks.register<io.github.javapackager.gradle.PackageTask>("releaseDesktop")
apply(from = rootProject.file("gradle/libs/desktop-release.gradle"))
apply(from = rootProject.file("gradle/libs/windows-proton.gradle"))
