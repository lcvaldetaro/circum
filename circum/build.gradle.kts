plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.maven.publish)
    alias(libs.plugins.nmcp)
}

android {
    namespace = "club.gepetto.circum"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }
    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
        }
    }
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }

    // === iOS Targets ===
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(compose.runtime)
                implementation(libs.androidx.lifecycle.viewmodel)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.koin.core)
                implementation(libs.koin.compose)
            }
        }
        
        val androidMain by getting {
            dependencies {
                implementation(libs.androidx.appcompat)
                compileOnly(libs.androidx.activity.compose)
            }
        }
    }
}

// Put the license files into every published sources jar (META-INF/LICENSE, META-INF/NOTICE),
// so license scanners find them. Main jars stay unchanged, so apps that use the library
// get no new META-INF files to merge.
// Use org.gradle.jvm.tasks.Jar: the plain `Jar` name here is the subclass
// org.gradle.api.tasks.bundling.Jar, which the Kotlin and Android sources-jar tasks are not.
tasks.withType<org.gradle.jvm.tasks.Jar>().configureEach {
    if (name == "sourcesJar" || name.endsWith("SourcesJar")) {
        from(rootProject.file("LICENSE")) { into("META-INF") }
        from(rootProject.file("NOTICE")) { into("META-INF") }
    }
}

nmcp {
    publishAllPublicationsToCentralPortal {
        username.set(project.findProperty("nmcp.username") as? String ?: "")
        password.set(project.findProperty("nmcp.password") as? String ?: "")
    }
}
