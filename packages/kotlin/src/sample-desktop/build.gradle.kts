import org.gradle.language.jvm.tasks.ProcessResources
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The demo app of the Compose Multiplatform desktop control. It is not published.
plugins {
    alias(libs.plugins.jetbrains.kotlin.jvm)
    alias(libs.plugins.jetbrains.kotlin.compose)
    alias(libs.plugins.jetbrains.compose)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":compose-desktop"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(libs.kotlinx.coroutines.core)
}

// The demo score of the website is bundled as a resource, read as an asset of the app.
tasks.withType<ProcessResources>().configureEach {
    from("../../../../website/static/files") {
        include("pachelbel-canon-ensemble.gp")
        into("samples")
    }
}

compose.desktop {
    application {
        mainClass = "net.alphatab.sample.desktop.MainKt"
    }
}
