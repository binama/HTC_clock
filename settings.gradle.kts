pluginManagement {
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
// Prototype only: the lock screen experiment lives in its own module and its
// own applicationId so it can be deleted with `git branch -D` and one line
// here, leaving the widget and the Theme Pack untouched.
include(":lockscreen")