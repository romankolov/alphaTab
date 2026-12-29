import org.gradle.language.jvm.tasks.ProcessResources
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The demo app of the Compose Multiplatform desktop control. It is not published.
plugins {
    alias(libs.plugins.jetbrains.kotlin.jvm)
    alias(libs.plugins.jetbrains.kotlin.compose)
    alias(libs.plugins.jetbrains.compose)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":compose-desktop"))

    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(libs.kotlinx.coroutines.core)
}

compose.desktop {
    application {
        mainClass = "net.alphatab.sample.desktop.MainKt"
    }
}

// The demo score of the website is bundled as a resource, as the Android demo bundles it as an asset.
tasks.named<ProcessResources>("processResources") {
    from(rootProject.layout.projectDirectory.file("../../../website/static/files/pachelbel-canon-ensemble.gp"))
}
