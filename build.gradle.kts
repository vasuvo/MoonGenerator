plugins {
    java
    // Adds `./gradlew runServer`: downloads Paper and boots a local test server with this plugin installed.
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

group = "io.vasuvo"
version = "2.0.0"

// The generator only has to run on ATDisc (Paper 26.3), so it compiles against that API directly.
val paperApiVersion = "26.3.build.231-stable"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperApiVersion")

    // The terrain core is plain Java (plus Bukkit's noise classes), so tests run without a server.
    testImplementation("io.papermc.paper:paper-api:$paperApiVersion")
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        options.release.set(25) // 26.x API jars are Java 25 class files
        options.compilerArgs.addAll(listOf("-Xlint:all,-processing,-serial,-classfile", "-parameters"))
    }

    processResources {
        // Injects the Gradle version into plugin.yml so there is a single source of truth.
        val props = mapOf("version" to project.version)
        inputs.properties(props)
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") { expand(props) }
    }

    jar {
        archiveBaseName.set("MoonGenerator")
        from("LICENSE")
    }

    test {
        useJUnitPlatform()
    }

    runServer {
        minecraftVersion("26.3")
    }
}

// `./gradlew preview` renders PNG previews of the terrain (top-down map and vertical slices) into
// build/preview/, without a server. Optional args: -Pseed=<long> -Psize=<blocks>.
tasks.register<JavaExec>("preview") {
    description = "Renders terrain preview images into build/preview/."
    group = "verification"
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("io.vasuvo.moongenerator.preview.TerrainPreview")
    args(
        layout.buildDirectory.dir("preview").get().asFile.absolutePath,
        (findProperty("seed") ?: "1234").toString(),
        (findProperty("size") ?: "512").toString(),
    )
}
