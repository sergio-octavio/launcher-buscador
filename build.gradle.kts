// Root build file: declares plugin versions once; the :app module applies them.
// Android Gradle Plugin 8.13 needs Gradle 8.13+ (the wrapper pins 8.14.3).
plugins {
    id("com.android.application") version "8.13.0" apply false
    id("org.jetbrains.kotlin.android") version "2.2.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.20" apply false
}
