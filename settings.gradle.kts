pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        // The no-gms-check plugin marker lives in GitHub Packages, not on the plugin portal.
        // GITHUB_ACTOR / GITHUB_TOKEN must be exported (or set as CI secrets).
        maven {
            name = "NijatvaPluginPackages"
            url = uri("https://maven.pkg.github.com/nijatva/no-gms-check")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: ""
                password = System.getenv("GITHUB_TOKEN") ?: ""
            }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // com.nijatva:signature — the Appearance and Developer screens every app carries.
        maven {
            name = "NijatvaCorePackages"
            url = uri("https://maven.pkg.github.com/nijatva/nijatva-core")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: ""
                password = System.getenv("GITHUB_TOKEN") ?: ""
            }
        }
    }
}

rootProject.name = "Nijatva"
include(":app")
