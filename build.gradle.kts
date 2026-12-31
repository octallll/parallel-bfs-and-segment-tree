plugins {
    kotlin("jvm") version "2.4.20"
}

group = "ru.sveshnikov"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(kotlin("test"))
}

kotlin {
    jvmToolchain(24)
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "1g"
}

tasks.register<JavaExec>("benchBfs") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "bfs.Application"
    maxHeapSize = "3g"
}

tasks.register<JavaExec>("benchSegmentTree") {
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "segmenttree.Application"
    maxHeapSize = "3g"
}