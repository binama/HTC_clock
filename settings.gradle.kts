pluginManagement {
    resolutionStrategy.eachPlugin {
        if (requested.id.id == "com.android.library" && requested.version != null) {
            useModule("com.android.tools.build:gradle:${requested.version}")
        }
    }

    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "HTCSenseBlackGold"
include(":app")
include(":theme")
