plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val kaspressoVersion = "1.5.5"
val allureVersion = "2.4.0"

android {
    namespace = "com.qa.taskexpense"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.qa.taskexpense"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        // Свой раннер = AllureAndroidJUnitRunner (наследник AndroidJUnitRunner) + доступ к хранилищу.
        // Без Android Test Orchestrator: все тесты идут в одном instrumentation-процессе (быстрее и без
        // перезапусков процесса, на которых зависают медленные эмуляторы в CI).
        testInstrumentationRunner = "com.qa.taskexpense.framework.QaTestRunner"
    }

    buildTypes {
        debug { isMinifyEnabled = false }
        release { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    testOptions {
        animationsDisabled = true
    }

    packaging {
        resources.excludes += setOf(
            "META-INF/LICENSE*", "META-INF/AL2.0", "META-INF/LGPL2.1",
            "META-INF/NOTICE*", "META-INF/DEPENDENCIES", "META-INF/*.kotlin_module",
            "META-INF/INDEX.LIST", "META-INF/io.netty.versions.properties"
        )
    }
}

dependencies {
    // ---- Тестируемое приложение ----
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    // Gradle фиксирует версии androidTest по версиям приложения. appcompat приносит drawerlayout 1.0.0,
    // где нет `drawerLayoutStyle`, нужного стилям Material, которые Kaspresso/Kakao тянут в тестовый APK.
    implementation("androidx.drawerlayout:drawerlayout:1.1.1")

    // ---- Тестовый фреймворк ----
    androidTestImplementation("com.kaspersky.android-components:kaspresso:$kaspressoVersion")

    androidTestImplementation("androidx.test:runner:1.5.2")
    androidTestImplementation("androidx.test:rules:1.5.0")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.2.0")

    // ---- Allure ----
    androidTestImplementation("io.qameta.allure:allure-kotlin-model:$allureVersion")
    androidTestImplementation("io.qameta.allure:allure-kotlin-commons:$allureVersion")
    androidTestImplementation("io.qameta.allure:allure-kotlin-junit4:$allureVersion")
    androidTestImplementation("io.qameta.allure:allure-kotlin-android:$allureVersion")

    // ---- Эмуляция сетевых ошибок ----
    androidTestImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")

}
