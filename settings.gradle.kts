rootProject.name = "Vectora"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

include(":vectora-core")
include(":vectora-engine")
include(":vectora-engine-skainet")
include(":vectora-search")
include(":vectora-caching")
include(":vectora-query")
include(":sample-android")
include(":sample-ios-shared")
project(":sample-ios-shared").projectDir = file("sample-ios/shared")
include(":doc")
