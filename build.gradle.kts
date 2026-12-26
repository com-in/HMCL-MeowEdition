plugins {
    id("java")
    id("application")
    alias(libs.plugins.shadow)
}

group = "org.glavo"
version = "3.18.0-meow"

val osName = System.getProperty("os.name").lowercase()
val osArch = System.getProperty("os.arch").lowercase()
val fxClassifier = when {
    osName.contains("win") -> "win"
    osName.contains("mac") && (osArch.contains("aarch64") || osArch.contains("arm64")) -> "mac-aarch64"
    osName.contains("mac") -> "mac"
    osArch.contains("aarch64") || osArch.contains("arm64") -> "linux-aarch64"
    else -> "linux"
}
val fxVersion = libs.versions.javafx.get()

repositories {
    maven("https://maven.aliyun.com/repository/public")
    mavenCentral()
}

dependencies {
    implementation(libs.kala.ansi)
    implementation(libs.kala.template)
    implementation(libs.poi.ooxml)
    implementation(libs.jline)
    implementation(libs.log4j.core)
    implementation(libs.gson)
    implementation(libs.flatlaf)
    implementation(libs.monet.fx)

    implementation("org.openjfx:javafx-base:$fxVersion:$fxClassifier")
    implementation("org.openjfx:javafx-graphics:$fxVersion:$fxClassifier")
    implementation("org.openjfx:javafx-controls:$fxVersion:$fxClassifier")

    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass.set("org.glavo.meow.Main")
}

tasks.compileJava {
    options.release.set(21)
    options.encoding = "UTF-8"
}

tasks.compileTestJava {
    options.release.set(21)
    options.encoding = "UTF-8"
}

tasks.jar {
    from(listOf("LICENSE", "NOTICE"))
    manifest.attributes(
        "Main-Class" to "org.glavo.meow.Main",
        "Implementation-Title" to "Hello Minecraft! Launcher (Meow Edition)",
        "Implementation-Version" to project.version.toString(),
        "License" to "GPL-3.0-or-later WITH AdditionRef-HMCL",
    )
}

tasks.shadowJar {
    from(listOf("LICENSE", "NOTICE"))
    mergeServiceFiles()
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
}

tasks.test {
    useJUnitPlatform()
}

val runHmcl by tasks.registering(JavaExec::class) {
    group = "meow"
    description = "Run HMCL 3.18 (Meow Edition) directly from hmcl/main.docx"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("org.glavo.meow.Main")
    args(file("hmcl/main.docx").absolutePath)
}

val meow by tasks.registering {
    val headerFile = file("src/main/header/header.sh")
    val jarFile = file("hmcl-meow.jar")
    val shFile = file("hmcl-meow.sh")

    dependsOn(tasks.shadowJar)
    inputs.file(headerFile)
    inputs.file(tasks.shadowJar.map { it.archiveFile })
    outputs.files(jarFile, shFile)

    doLast {
        tasks.shadowJar.get().archiveFile.get().asFile.copyTo(jarFile, true)

        shFile.outputStream().use {
            it.write(headerFile.readBytes())
            it.write(tasks.shadowJar.get().archiveFile.get().asFile.readBytes())
        }
        shFile.setExecutable(true)
    }
}
