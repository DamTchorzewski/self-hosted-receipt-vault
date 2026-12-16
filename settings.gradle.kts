plugins {
    // Downloads the JDK of the toolchain when the machine does not have it.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "ownledger"

include("backend")

dependencyResolutionManagement {
    repositories { mavenCentral() }
}
