pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // A large test-only file; if it was fetched into ~/.m2 by hand (Maven Central sometimes rate-limits it), use that copy.
        if (File(System.getProperty("user.home"), ".m2/repository/org/robolectric/nativeruntime-dist-compat").exists()) {
            exclusiveContent {
                forRepository { mavenLocal() }
                filter { includeModule("org.robolectric", "nativeruntime-dist-compat") }
            }
        }
        google()
        mavenCentral()
    }
}
rootProject.name = "FitTrack"
include(":app")
