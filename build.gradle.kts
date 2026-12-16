// The root project only groups the modules; the application is in backend/.
plugins {
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.spotless) apply false
    alias(libs.plugins.errorprone) apply false
}
