plugins {
    base
    id("com.diffplug.spotless") version "8.10.3"
}

apply(from = "gradle/java-format.gradle")

allprojects {
    group = "org.jmonkeyengine.jaimeodyssey"
    version = "1.0.0"
    tasks.withType<org.gradle.api.tasks.bundling.AbstractArchiveTask>().configureEach {
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
    }
}
