plugins { id("com.android.application") }

android {
    namespace = "com.example.crashanalyzer"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.example.crashanalyzer"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1-capture-test"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies { implementation(project(":core")) }
