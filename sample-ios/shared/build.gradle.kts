plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
}

// Sample-only glue between the iOS app and the SKaiNET engine. It is not published: it exists so
// the Xcode project has a framework to link without adding one to the library modules.
kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64(),
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "VectoraSample"
            isStatic = true
        }
    }

    sourceSets {
        iosMain.dependencies {
            implementation(project(":vectora-core"))
            implementation(project(":vectora-engine-skainet"))
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }
    }
}
