// Overrides the R8 bundled with AGP; must be on the classpath ahead of AGP (see the `r8` catalog entry).
buildscript {
    repositories {
        google()
    }
    dependencies {
        classpath(libs.r8)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}