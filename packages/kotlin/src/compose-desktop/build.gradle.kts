import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.KotlinJvm
import com.vanniktech.maven.publish.SourcesJar
import org.gradle.api.tasks.bundling.Jar
import org.gradle.language.jvm.tasks.ProcessResources
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// The alphaTab control for Compose Multiplatform on the desktop (Windows, Linux, macOS).
plugins {
    alias(libs.plugins.jetbrains.kotlin.jvm)
    alias(libs.plugins.jetbrains.kotlin.compose)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.mavenPublish)
}

val javaVersion = JavaVersion.VERSION_17

java {
    sourceCompatibility = javaVersion
    targetCompatibility = javaVersion
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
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

evaluationDependsOn(":core")
val core = project(":core")

// The control attaches to internal members of the core, like the Android control does.
tasks.withType<KotlinCompile>().configureEach {
    friendPaths.from(core.tasks.named("jar"))
    // the friend path of the core as an explicit compiler argument as well
    compilerOptions.freeCompilerArgs.add(
        core.tasks.named<Jar>("jar").flatMap { jar -> jar.archiveFile.map { "-Xfriend-paths=${it.asFile.absolutePath}" } }
    )
}

// The platform-neutral Compose sources of the Android control (scroller, colors, view state, saver) are
// shared, not copied: they are copied into the build folder, which holds nothing else.
val sharedMainSources = tasks.register<Copy>("copySharedComposeSources") {
    from("../compose/src/main/java/alphaTab/compose") {
        include("AlphaTabScroller.kt", "AlphaTabColors.kt", "AlphaTabViewState.kt", "AlphaTabSaver.kt")
    }
    into(layout.buildDirectory.dir("generated/sharedCompose/main/alphaTab/compose"))
}

val sharedTestSources = tasks.register<Copy>("copySharedComposeTests") {
    from("../compose/src/test/java/alphaTab/compose") {
        include("AlphaTabScrollerTest.kt", "AlphaTabColorsTest.kt")
    }
    into(layout.buildDirectory.dir("generated/sharedCompose/test/alphaTab/compose"))
}

sourceSets {
    main {
        kotlin.srcDir(sharedMainSources.map { it.destinationDir })
    }
    test {
        kotlin.srcDir(sharedTestSources.map { it.destinationDir })
    }
}

tasks.withType<KotlinCompile>().configureEach {
    dependsOn(sharedMainSources, sharedTestSources)
}

// Bravura (the music font) and the default SoundFont are read from the classpath, like the Android assets.
tasks.withType<ProcessResources>().configureEach {
    from("../../../alphatab/font/bravura") {
        include("Bravura.otf", "Bravura-OFL.txt", "Bravura-FONTLOG.txt")
        into("alphaTab")
    }
    from("../../../alphatab/font/generaluser") {
        include("default.sf3", "default-LICENSE.txt", "default-README.md")
        into("alphaTab")
    }
}

dependencies {
    api(core)

    api(compose.foundation)
    api(compose.ui)
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.core)

    // the native alphaSkia libraries of the desktop platforms; the one of the running OS is loaded
    implementation(libs.alphaskia.windows)
    implementation(libs.alphaskia.linux)
    implementation(libs.alphaskia.macos)

    testImplementation(libs.junit)
}

mavenPublishing {
    coordinates(group.toString(), "alphaTab-compose-desktop", version.toString())
    configure(KotlinJvm(javadocJar = JavadocJar.Empty(), sourcesJar = SourcesJar.Sources()))
    pom {
        name = "alphaTab-compose-desktop"
    }
}

tasks.register("printFriendPaths") {
    doLast {
        tasks.named<KotlinCompile>("compileKotlin").get().let { t ->
            println("FRIEND files=" + t.friendPaths.files.joinToString { it.absolutePath })
            println("FRIEND args=" + t.compilerOptions.freeCompilerArgs.get().joinToString())
        }
    }
}
