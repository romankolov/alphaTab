import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinJvm
import com.vanniktech.maven.publish.SourcesJar
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.gradle.jvm.tasks.Jar
import org.gradle.language.jvm.tasks.ProcessResources

// The Compose Multiplatform control of alphaTab for desktop (Windows, Linux, macOS), the desktop
// counterpart of the Jetpack Compose control in :compose.
plugins {
    alias(libs.plugins.jetbrains.kotlin.jvm)
    alias(libs.plugins.jetbrains.kotlin.compose)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.mavenPublish)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        moduleName.set("alphaTab-compose-desktop")
        freeCompilerArgs.addAll(
            listOf(
                "-Xno-call-assertions",
                "-Xno-receiver-assertions",
                "-Xno-param-assertions"
            )
        )
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

evaluationDependsOn(":core")
val core = project(":core")

// The control attaches to internal members of the core, like the Android controls do.
tasks.withType<KotlinCompile>().configureEach {
    friendPaths.from(core.tasks.named("jar"))
}

// The explicit friend path of the core jar: the desktop control reads internal members of the core.
kotlin {
    compilerOptions {
        freeCompilerArgs.add(
            core.tasks.named<Jar>("jar").map { "-Xfriend-paths=${it.archiveFile.get().asFile.absolutePath}" }
        )
    }
}

// The fonts ship with the control, under the same names as the assets of the Android controls:
// Bravura for the music notation, the default SoundFont of the synthesizer.
val fonts = project.projectDir.resolve("../../../alphatab/font")
tasks.named<ProcessResources>("processResources") {
    from(fonts.resolve("bravura")) {
        include("Bravura.otf", "Bravura-OFL.txt", "Bravura-FONTLOG.txt")
        into("alphaTab")
    }
    from(fonts.resolve("generaluser")) {
        include("default.sf3", "default-LICENSE.txt", "default-README.md")
        into("alphaTab")
    }
}

dependencies {
    api(core)
    constraints {
        api("${core.group}:alphaTab-core") {
            version {
                strictly(core.version.toString())
            }
        }
    }

    // The control draws with the Skia engine of Compose; the alphaSkia natives of the target OS
    // render the score. Each artifact holds the natives of one OS only.
    implementation(libs.alphaskia.windows)
    implementation(libs.alphaskia.linux)
    implementation(libs.alphaskia.macos)

    api(compose.runtime)
    api(compose.foundation)
    api(compose.ui)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

mavenPublishing {
    coordinates(group.toString(), "alphaTab-compose-desktop", version.toString())
    configure(KotlinJvm(javadocJar = JavadocJar.Empty(), sourcesJar = SourcesJar.Sources()))
    pom {
        name = "alphaTab-compose-desktop"
        description = "The Compose Multiplatform control of alphaTab for desktop: a score view with playback cursors, " +
            "seek by tap and playback range selection, rendered with Skia and played through javax.sound."
    }
}
