plugins { java }
group = "de.exadious"
version = "1.0.0-alpha.28"
repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") {
        content { includeGroup("io.papermc.paper"); includeGroup("com.mojang"); includeGroup("net.md-5") }
    }
}
dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.278-stable")
    testImplementation("io.papermc.paper:paper-api:26.3.build.278-stable")
    testImplementation("org.mockbukkit.mockbukkit:mockbukkit-v26.3:4.134.1")
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8"; options.compilerArgs.add("-Xlint:all") }
tasks.test { useJUnitPlatform() }
tasks.processResources { inputs.property("version",project.version); filesMatching("plugin.yml") { expand("version" to project.version) } }
tasks.jar {
    archiveBaseName.set("EXA-ChestFlow")
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

val qa = sourceSets.create("qa")
dependencies { add(qa.compileOnlyConfigurationName, "io.papermc.paper:paper-api:26.3.build.278-stable") }
tasks.register<Jar>("qaJar") {
    archiveBaseName.set("EXA-ChestFlow-QA")
    archiveVersion.set("")
    from(qa.output)
}
