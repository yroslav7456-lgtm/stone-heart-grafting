import java.security.MessageDigest

plugins { java }

group = "ua.stoneheart"
version = "2.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT")
    testImplementation("io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("org.mockito:mockito-core:5.15.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(21)) }
sourceSets.main { resources.setSrcDirs(listOf("src/main/lang/en")) }
tasks.withType<JavaCompile>().configureEach { options.encoding = "UTF-8" }
tasks.test { useJUnitPlatform() }
tasks.processResources {
    filteringCharset = "UTF-8"
    inputs.property("version", project.version)
    filesMatching("plugin.yml") { expand("version" to project.version) }
}

val englishJar = tasks.named<Jar>("jar") {
    archiveBaseName.set("ForeignWound")
    archiveClassifier.set("en")
}
val ukrainianResources = tasks.register<Copy>("processUkrainianResources") {
    from("src/main/lang/uk")
    into(layout.buildDirectory.dir("resources/uk"))
    filteringCharset = "UTF-8"
    inputs.property("version", project.version)
    filesMatching("plugin.yml") { expand("version" to project.version) }
}
val ukrainianJar = tasks.register<Jar>("ukrainianJar") {
    dependsOn(tasks.classes, ukrainianResources)
    archiveBaseName.set("ForeignWound")
    archiveVersion.set(project.version.toString())
    archiveClassifier.set("uk")
    from(sourceSets.main.get().output) {
        exclude("plugin.yml", "config.yml", "messages.properties")
    }
    from(ukrainianResources.map { it.destinationDir })
}
tasks.withType<Jar>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
val checksums = tasks.register("checksums") {
    dependsOn(englishJar, ukrainianJar)
    val jars = listOf(englishJar.flatMap { it.archiveFile }, ukrainianJar.flatMap { it.archiveFile })
    inputs.files(jars)
    val output = layout.buildDirectory.file("checksums/SHA256SUMS.txt")
    val archiveOutput = layout.buildDirectory.file("checksums/SHA256SUMS.archive.txt")
    outputs.files(output, archiveOutput)
    doLast {
        val lines = jars.map { provider ->
            val file = provider.get().asFile
            val hash = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
                .joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
            "$hash  ${file.name}"
        }
        output.get().asFile.apply { parentFile.mkdirs(); writeText(lines.joinToString("\n") + "\n") }
        val archiveLines = lines.mapIndexed { index, line ->
            line.replace("  ForeignWound-", "  ${if (index == 0) "English" else "Ukrainian"}/ForeignWound-")
        }
        archiveOutput.get().asFile.writeText(archiveLines.joinToString("\n") + "\n")
    }
}
val submissionZip = tasks.register<Zip>("submissionZip") {
    dependsOn(englishJar, ukrainianJar, checksums)
    archiveFileName.set("ForeignWound-${project.version}-submission.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
    from(englishJar.flatMap { it.archiveFile }) { into("English") }
    from(ukrainianJar.flatMap { it.archiveFile }) { into("Ukrainian") }
    from("docs/INSTALL.en.md") { into("English"); rename { "README.md" } }
    from("docs/INSTALL.uk.md") { into("Ukrainian"); rename { "README.md" } }
    from("docs/SUBMISSION.en.md", "docs/SUBMISSION.uk.md")
    from(layout.buildDirectory.file("checksums/SHA256SUMS.archive.txt")) { rename { "SHA256SUMS.txt" } }
}
tasks.assemble { dependsOn(ukrainianJar) }
tasks.build { dependsOn(submissionZip) }
