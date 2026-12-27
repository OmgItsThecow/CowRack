import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.compose")
}

val appVersionName: String = (findProperty("appVersionName") as? String)?.takeIf { it.isNotBlank() } ?: "2.0.0"

// Share the platform-neutral Android sources (model, DSP, factory data, theme, rack UI) without moving them.
val appJava = rootProject.file("app/src/main/java/com/cowrack")
val sharedSrc = layout.buildDirectory.dir("shared-src")
val syncShared by tasks.registering(Sync::class) {
    into(sharedSrc.map { it.dir("com/cowrack") })
    from(appJava) {
        include("model/**", "dsp/**", "data/**", "ui/theme/**")
        include(
            "ui/components/EuroControls.kt",
            "ui/components/ModuleFaceplates.kt",
            "ui/components/OverviewGlyphs.kt",
            "ui/components/RackCanvasView.kt"
        )
        exclude("dsp/ModularAudioEngine.kt", "data/PatchRepository.kt")
    }
}

kotlin {
    sourceSets["main"].kotlin.srcDir(sharedSrc)
}
tasks.named("compileKotlin") { dependsOn(syncShared) }

tasks.register<Copy>("vstLibs") {
    dependsOn("jar")
    into(layout.buildDirectory.dir("vst-libs"))
    from(tasks.named("jar"))
    from(configurations.runtimeClasspath)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    testImplementation(kotlin("test"))
}

compose.desktop {
    application {
        mainClass = "com.cowrack.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb)
            packageName = "CowRack"
            packageVersion = appVersionName.substringBefore('-').let {
                val p = it.split('.')
                "${p.getOrNull(0)?.toIntOrNull()?.coerceAtLeast(1) ?: 2}.${p.getOrNull(1) ?: "0"}.${p.getOrNull(2) ?: "0"}"
            }
            description = "CowRack Modular Synth"
            vendor = "OmgItsThecow"
            windows {
                menuGroup = "CowRack"
                shortcut = true
                perUserInstall = true
            }
        }
    }
}
