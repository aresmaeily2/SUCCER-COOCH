import java.util.Base64
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// ---------------------------------------------------------------------------
// Audit fix (P0): release builds are signed ONLY with the dedicated release
// keystore provided through the environment (GitHub Secrets) or -P flags, or
// an untracked signing.properties file. The debug key is NEVER used for a
// release build any more. Without signing inputs the release APK is simply
// unsigned and the build log warns about it.
// See docs/release-signing.md.
// ---------------------------------------------------------------------------
val releaseKeystorePath: String? = (
    project.findProperty("releaseKeystore") as String?
        ?: System.getenv("RELEASE_KEYSTORE_PATH")
    )
val releaseKeystoreBase64: String? = System.getenv("RELEASE_KEYSTORE_BASE64")

// P0-6 CI fix (run #13/#14 evidence, evidence/p0-6/11-ci-fix-iterations.txt):
// an explicit -PunsignedRelease request must WIN over any ambient signing
// inputs (GitHub Secrets env, signing.properties). Until this flag was honored,
// the workflow's documented fallback - "broken signing secret -> green run with
// an UNSIGNED apk and a loud error" - was impossible: gradle ignored the flag
// and crashed in :app:packageRelease on the invalid secret, turning an
// owner-side data problem into a red CI run. With the flag absent, signing
// behaves exactly as before (valid secrets -> signed apk; no secrets -> unsigned).
val unsignedReleaseRequested = project.hasProperty("unsignedRelease")

val signingPropsFile = rootProject.file("signing.properties")
val signingProps = Properties().apply {
    if (signingPropsFile.exists()) {
        signingPropsFile.inputStream().use { stream -> load(stream) }
    }
}

val releaseStorePassword: String? = (
    project.findProperty("releaseStorePassword") as String?
        ?: System.getenv("RELEASE_STORE_PASSWORD")
        ?: signingProps.getProperty("storePassword")
    )
val releaseKeyAlias: String? = (
    project.findProperty("releaseKeyAlias") as String?
        ?: System.getenv("RELEASE_KEY_ALIAS")
        ?: signingProps.getProperty("keyAlias")
    )
val releaseKeyPassword: String? = (
    project.findProperty("releaseKeyPassword") as String?
        ?: System.getenv("RELEASE_KEY_PASSWORD")
        ?: signingProps.getProperty("keyPassword")
    )
val releaseSigningConfigured =
    !unsignedReleaseRequested &&
        (releaseKeystorePath != null || releaseKeystoreBase64 != null) &&
        releaseStorePassword != null && releaseKeyAlias != null && releaseKeyPassword != null

android {
    namespace = "com.footballiq.kids"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.footballiq.kids"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = when {
                    releaseKeystoreBase64 != null ->
                        File.createTempFile("release", ".keystore").apply {
                            writeBytes(Base64.getDecoder().decode(releaseKeystoreBase64))
                            deleteOnExit()
                        }
                    else -> File(releaseKeystorePath!!)
                }
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            }
            // Audit fix (P0): no debug fallback. Without signing inputs the
            // release APK stays unsigned and must not be distributed.
        }
        // Engineering audit (this round): the three required variants are
        // explicit. "internal" is the QA build — release-grade code paths
        // (initWith release) but signed with the DEBUG key, a distinct
        // applicationId (installs next to production) and a version suffix.
        // It is for internal devices only and must never reach any store.
        create("internal") {
            initWith(getByName("release"))
            isDebuggable = true
            applicationIdSuffix = ".internal"
            versionNameSuffix = "-internal"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                // Opt-in switch for the acceptance/Owner-video suites (see
                // acceptance/OwnerVideoBase.kt): they render thousands of PNG
                // frames via Robolectric native graphics and are far too slow
                // for every CI run, so the default run skips them (JUnit
                // assumption). Enable with: ./gradlew testDebugUnitTest -PownerVideos=true
                test.systemProperty(
                    "owner.videos.enabled",
                    providers.gradleProperty("ownerVideos").orElse("false").get(),
                )
                // Optional mirror for Robolectric's android-all runtime jars.
                // Robolectric fetches these from Maven Central with its own
                // resolver; on networks where Central rate-limits (HTTP 429)
                // pass e.g. -ProbolectricRepo=https://maven.aliyun.com/repository/public
                // (any Maven-layout mirror of Central works). Unset in CI.
                val robolectricRepo: String =
                    providers.gradleProperty("robolectricRepo").orElse("").get()
                if (robolectricRepo.isNotEmpty()) {
                    test.systemProperty("robolectric.dependency.repo.url", robolectricRepo)
                    test.systemProperty("robolectric.dependency.repo.id", "robolectric-mirror")
                }
                test.testLogging {
                    events("failed", "skipped")
                }
            }
        }
    }
    lint {
        // Android Lint runs as the explicit `lintDebug` CI step (workflow).
        // lintVital duplicates it for release builds and exceeds the memory
        // budget of constrained build machines, so it is disabled here only.
        checkReleaseBuilds = false
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    sourceSets {
        // Room schema history is exported to app/schemas and consumed by the migration tests.
        getByName("test").assets.srcDir("$projectDir/schemas")
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.sqlite.framework)
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation(libs.androidx.espresso.core)
    testImplementation(libs.androidx.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
