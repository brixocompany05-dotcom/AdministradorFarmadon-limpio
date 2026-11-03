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
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

// Caché local de builds: reutiliza resultados de tareas que no cambiaron.
// La segunda compilación es mucho más rápida.
buildCache {
    local {
        directory = File(rootDir, ".gradle/build-cache")
    }
}

rootProject.name = "AdministradorFarmadon"
include(":app")
