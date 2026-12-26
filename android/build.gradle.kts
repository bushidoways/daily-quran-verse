plugins {
    id("com.android.application") version "9.5.3"
}

android {
    namespace = "id.my.ananglesmana.daily"
    compileSdk = 37

    defaultConfig {
        applicationId = "id.my.ananglesmana.daily"
        minSdk = 31
        targetSdk = 37
        versionCode = 9
        versionName = "0.8.0"
    }

    // Satu kerapatan xxhdpi cukup untuk glass_rim, sistem yang menskalakan
    lint { disable += "IconMissingDensityFolder" }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
