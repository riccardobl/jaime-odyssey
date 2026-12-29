plugins {
    `java-library`
    id("org.jmonkeyengine.nativeimage")
}
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}
tasks.withType<JavaCompile>().configureEach {
    options.release.set(11)
    options.encoding = "UTF-8"
}
val jmeVersion: String = providers.gradleProperty("jmeVersion").get()
val lemurVersion: String = providers.gradleProperty("lemurVersion").get()

dependencies {
    api("org.jmonkeyengine:jme3-core:$jmeVersion")
    implementation("org.jmonkeyengine:jme3-networking:$jmeVersion")
    implementation("org.jmonkeyengine:jme3-plugins:$jmeVersion")
    implementation("org.jmonkeyengine:jme3-plugins-json:$jmeVersion")
    implementation("org.jmonkeyengine:jme3-effects:$jmeVersion")
    implementation("org.jmonkeyengine:jme3-jbullet:$jmeVersion")
    runtimeOnly("org.jmonkeyengine:jme3-jogg:$jmeVersion")
    implementation("com.simsilica:lemur:$lemurVersion")
    runtimeOnly("org.slf4j:slf4j-simple:2.0.17")

    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test { useJUnitPlatform() }

val server: SourceSet = sourceSets.create("server") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}
dependencies {
    add(server.implementationConfigurationName, "org.jmonkeyengine:jme3-networking:$jmeVersion")
}

tasks.register<JavaExec>("ghostServer") {
    group = "application"
    description = "Run the multiplayer ghost relay"
    classpath = server.runtimeClasspath
    mainClass.set("org.jmonkeyengine.jaimeodyssey.race.GhostServer")
}

tasks.register<Sync>("installGhostServer") {
    dependsOn(server.classesTaskName)
    into(layout.buildDirectory.dir("ghost-server"))
    from(server.output)
    from(sourceSets.main.get().output) { include("**/GhostFrame.class") }
    from(configurations[server.runtimeClasspathConfigurationName]) { into("lib") }
}
