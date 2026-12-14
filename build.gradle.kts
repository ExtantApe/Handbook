plugins {
    java
}

group = "com.extantape"
version = "0.1.0"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

// Built against the oldest supported Paper, so nothing newer than 26.1 sneaks in.
val paperApi = "io.papermc.paper:paper-api:26.1.2.build.74-stable"

dependencies {
    compileOnly(paperApi)

    testImplementation(paperApi)
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
    // Shows Paper API deprecations as they arrive, so they can be dealt with before removal.
    options.compilerArgs.addAll(listOf("-Xlint:deprecation", "-Xlint:removal"))
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("paper-plugin.yml") { expand(props) }
}

tasks.test {
    useJUnitPlatform()
}

// The same sources give the same jar bytes, so a published checksum can be checked by rebuilding.
tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks.jar {
    archiveBaseName.set("Handbook")
    from("LICENSE")
    from("NOTICE")
}

// Test only: a tiny plugin the bot tests use to make a permission check throw. Never part of the Handbook jar.
val testHelper: SourceSet = sourceSets.create("testHelper") {
    java.srcDir("test/helper/java")
    resources.srcDir("test/helper/resources")
}
dependencies { "testHelperCompileOnly"(paperApi) }
val testHelperJar = tasks.register<Jar>("testHelperJar") {
    from(testHelper.output)
    archiveFileName.set("HandbookTestHelper.jar")
    destinationDirectory.set(layout.buildDirectory.dir("test-helper"))
}
tasks.assemble { dependsOn(testHelperJar) }
