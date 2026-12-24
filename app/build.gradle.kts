import java.util.Properties
import org.gradle.kotlin.dsl.implementation

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("kotlin-kapt")

    alias(libs.plugins.kotlin.plugin.serialization)
    // Lists every library in the build, with its license, for Settings → Open-source licenses (#99)
    alias(libs.plugins.aboutlibraries)
}

// Release signing for Google Play (see docs/release.md). The upload key and its passwords never
// enter the repo: they come from a git-ignored keystore.properties at the repo root, or from
// TREASUREDWORD_* environment variables (for CI). With neither, release builds come out unsigned
// and debug builds are unaffected, so CI and fresh clones keep working.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val releaseSigning: Map<String, String>? = run {
    val keys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    val values = if (keystorePropertiesFile.exists()) {
        val props = Properties().apply { keystorePropertiesFile.inputStream().use { load(it) } }
        keys.associateWith { props.getProperty(it)?.trim().orEmpty() }
    } else {
        // storeFile -> TREASUREDWORD_STORE_FILE, keyAlias -> TREASUREDWORD_KEY_ALIAS, ...
        keys.associateWith { key ->
            val env = "TREASUREDWORD_" + key.replace(Regex("([A-Z])"), "_$1").uppercase()
            providers.environmentVariable(env).orNull?.trim().orEmpty()
        }
    }
    when {
        values.values.all { it.isEmpty() } -> null
        // Half-filled settings are a mistake, not "no signing": fail instead of silently
        // building an unsigned bundle.
        values.values.any { it.isEmpty() } -> error(
            "Release signing is missing " + values.filterValues { it.isEmpty() }.keys.joinToString() +
                " (in keystore.properties or TREASUREDWORD_* variables). See docs/release.md."
        )
        else -> values
    }
}

/** The API key [name] from local.properties, else the environment (CI), else empty. */
fun apiKey(name: String): String {
    val localFile = rootProject.file("local.properties")
    val fromLocal = if (localFile.exists()) {
        Properties().apply { localFile.inputStream().use { load(it) } }.getProperty(name)
    } else null
    val key = fromLocal ?: System.getenv(name) ?: ""
    // Keys are plain tokens; anything that could break out of the generated Java string is refused.
    require(key.all { it.isLetterOrDigit() || it == '-' || it == '_' }) { "$name has unexpected characters" }
    return key
}

android {
    namespace = "com.application.bibleapp"
    compileSdk = 36

    defaultConfig {
        // TreasuredWord's permanent Google Play ID, reserved in the Play Console. The code keeps the
        // old com.application.bibleapp namespace; only the installed app's ID changed.
        applicationId = "com.treasuredword.app"
        minSdk = 24
        // Google Play only accepts new apps and updates that target API 36 or higher (#66).
        targetSdk = 36
        // Every bundle uploaded to Play needs a higher versionCode (docs/release.md).
        // 1.5: asks to update when a newer version is on Google Play (#202).
        // 1.6: landscape keyboard and rotation fixes (#234).
        // 1.7: color themes, daily verse widget, verse images, Android 7–11 crash fix (#264).
        // 1.8: daily verse never repeats, Library undo, Bible Helper fixes; first production release.
        // 1.9: Memorize, chapter audio, licensed versions, search by meaning, new icon (#390).
        // 1.10: Study notes and commentaries, the ESV, more audio, Memorize daily verse (#441).
        versionCode = 11
        versionName = "1.10"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // The YouVersion Platform App Key for the licensed versions (#366, docs/bible-licensing.md).
        // A secret: read from the git-ignored local.properties, or from the CI secret of the same
        // name. Without it the build still works; the YouVersion versions just aren't offered.
        buildConfigField("String", "YOUVERSION_APP_KEY", "\"${apiKey("YOUVERSION_APP_KEY")}\"")
        // The ESV (#377) has no key here: Crossway's key lives only on our server, which the app
        // asks for ESV chapters (EsvBibleSource), since a key in the APK is a published key.
    }

    signingConfigs {
        if (releaseSigning != null) {
            create("release") {
                // A relative path is taken from the repo root; keep the key itself outside the repo.
                storeFile = rootProject.file(releaseSigning.getValue("storeFile"))
                storePassword = releaseSigning.getValue("storePassword")
                keyAlias = releaseSigning.getValue("keyAlias")
                keyPassword = releaseSigning.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // en-XA (accented, longer text) and ar-XB (mirrored, right-to-left) show up in the
            // device's language list, to catch hard-coded strings and labels that don't fit.
            isPseudoLocalesEnabled = true
            // The Bible Helper (#120). On in both build types since #131; the flag stays so it can
            // be turned off in an app update. To switch it off without one, see server/DEPLOY.md.
            buildConfigField("boolean", "AI_HELPER_ENABLED", "true")
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            // On since #131, as an app update after the first production release, once the
            // evaluation met its release bar (docs/ai_helper_eval.md).
            buildConfigField("boolean", "AI_HELPER_ENABLED", "true")
            // R8 shrinks and obfuscates the code; the mapping file goes inside the App Bundle, so
            // Play Console de-obfuscates crash reports by itself. Keep rules: proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        // BuildConfig.AI_HELPER_ENABLED (#127)
        buildConfig = true
    }
    androidResources {
        // Lists the languages the app has resources for (plus res/resources.properties' default)
        // in a generated locales_config.xml, so Android 13+ offers them in the system's
        // per-app language settings.
        generateLocaleConfig = true
    }
    bundle {
        // Play otherwise installs only the device's languages from an App Bundle, so a language
        // picked in the app's own settings could be missing. The strings are tiny.
        language {
            enableSplit = false
        }
    }
    testOptions {
        unitTests.all {
            // CI's log is often all there is (its report upload can fail), so a failing test
            // prints its whole cause there, e.g. what a coroutine left over from an earlier test
            // threw (#280).
            it.testLogging {
                events("failed")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
}

// Settings → Open-source licenses (#99). The plugin lists every library in the release build;
// app/aboutlibraries/libraries/ adds what Gradle can't see, like OpenCC's character table.
aboutLibraries {
    configPath = "app/aboutlibraries"
    // Only SPDX license texts are fetched at build time, not each library's GitHub page, so CI
    // doesn't hit GitHub's API rate limit.
    fetchRemoteLicense = false
    fetchRemoteFunding = false
}

dependencies {

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("io.ktor:ktor-serialization-kotlinx-json:2.3.8")

    // Ktor
    implementation("io.ktor:ktor-client-core:2.3.8")
    // OkHttp, not CIO: CIO's TLS handshake doesn't implement the hostname-aware
    // X509ExtendedTrustManager API that Android requires once the network security config
    // has any <domain-config> block (ours does, for the debug-only cleartext exception) -
    // without this, HTTPS to any other host (bible.helloao.org, etc.) throws
    // "Domain specific configurations require that hostname aware checkServerTrusted(...)
    // is used". OkHttp delegates through Android's trust manager correctly.
    implementation("io.ktor:ktor-client-okhttp:2.3.8")
    implementation("io.ktor:ktor-client-content-negotiation:2.3.8")
    implementation("io.ktor:ktor-serialization-kotlinx-json:2.3.8")
    // Automatically attaches "Authorization: Bearer <token>" to backend requests and
    // transparently retries with a refreshed token on a 401 - see HttpClientProvider.
    implementation("io.ktor:ktor-client-auth:2.3.8")

    // Encrypted on-disk storage for the access/refresh tokens - see data/local/TokenStore.kt
    implementation("androidx.security:security-crypto:1.1.0")


    // Icons
    implementation("androidx.compose.material:material-icons-extended:1.7.8") // Replace 1.x.x with the latest version

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.9.4")

    // Background scheduling for the daily verse fetch + notification
    implementation(libs.androidx.work.runtime.ktx)

    // Home screen widget with the daily verse (#245)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    // Chrome Custom Tabs for outside web pages (GotQuestions.org) - see utils/ExternalLinks.kt
    implementation(libs.androidx.browser)

    // Google Play in-app updates: asks to update when a newer version is on Play (#202)
    implementation(libs.play.app.update.ktx)

    // Google Play's in-app rating card at a good moment (#426) - see utils/InAppReview.kt
    implementation(libs.play.review.ktx)

    // Settings → Open-source licenses (#99); the list itself is generated by the plugin above
    implementation(libs.aboutlibraries.compose.m3)

    // The Google account's picture on the You tab (#335): loads and caches it (utils/ProfilePicture.kt).
    // OkHttp is already in the app for Ktor, so the network part adds little.
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // Listening to a chapter (#367): audio/ChapterAudioService.kt plays it, the reader controls it
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)

    // Room
    val room_version = "2.7.1"
    implementation("androidx.room:room-ktx:$room_version")
    implementation("androidx.room:room-runtime:2.7.1")
    kapt("androidx.room:room-compiler:$room_version")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    // "Continue with Google" through Credential Manager (#112)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    // Per-app language below Android 13 (AppCompatDelegate.setApplicationLocales) - see utils/AppLanguage.kt
    implementation("androidx.appcompat:appcompat:1.7.0")
    // Turns photos upright on Android 7-8 for verse image backgrounds (#257); the framework
    // ExifInterface has bugs there. Apache 2.0, free.
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    // Compose foundation 1.9.0 in every build type (#579). The BOM above says 1.7.2, but debug
    // builds get 1.9.0 through ui-tooling, so the app was written and tested on 1.9.0 while
    // release builds shipped 1.7.2 (and stopped compiling once code used a 1.8+ parameter).
    // Animation follows foundation to 1.9.0; Compose UI is already 1.9.0 in both.
    implementation("androidx.compose.foundation:foundation:1.9.0")
    testImplementation(libs.junit)
    // runTest/virtual time for VerseSearchTest - matches the kotlinx-coroutines version the app already resolves
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    // MockEngine for BackendBearerTest (#86) - same version as the app's other Ktor client artifacts
    testImplementation("io.ktor:ktor-client-mock:2.3.8")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}