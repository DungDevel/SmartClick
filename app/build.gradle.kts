import java.util.Properties

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.protobuf)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.google.services) apply false
}

// Firebase config is optional for local/CI builds. The debug/release auth bindings
// select guest repositories when this file is absent.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val supportEmailFromLocalProperties = localProperties.getProperty("supportEmail").orEmpty()
val supportEmail = providers.gradleProperty("supportEmail")
    .orElse(supportEmailFromLocalProperties)
    .get()

android {
    namespace = "com.example.smartclick"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.pscd.smartclick"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resValue("string", "support_email_address", supportEmail)
    }

    lint {
        error += "MissingTranslation"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        jvmToolchain(17)
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug {
            val testAppId = "ca-app-pub-3940256099942544~3347511713"
            val testBannerId = "ca-app-pub-3940256099942544/9214589741"
            val testInterstitialId = "ca-app-pub-3940256099942544/1033173712"
            val testAppOpenId = "ca-app-pub-3940256099942544/9257395921"
            val testNativeId = "ca-app-pub-3940256099942544/2247696110"
            val useRealAds = localProperties.getProperty("DEBUG_USE_REAL_ADS")?.toBoolean() ?: false
            val fakeScreenshot = localProperties.getProperty("DEBUG_FAKE_SCREENSHOT")?.toBoolean() ?: false
            fun debugAdId(key: String, testId: String): String =
                if (useRealAds) localProperties.getProperty(key)?.takeIf { it.isNotBlank() } ?: testId else testId

            buildConfigField("String", "ADMOB_BANNER_ID", "\"${debugAdId("ADMOB_BANNER_ID", testBannerId)}\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${debugAdId("ADMOB_INTERSTITIAL_ID", testInterstitialId)}\"")
            buildConfigField("String", "ADMOB_APP_OPEN_ID", "\"${debugAdId("ADMOB_APP_OPEN_ID", testAppOpenId)}\"")
            buildConfigField("String", "ADMOB_NATIVE_APPS_ID", "\"${debugAdId("ADMOB_NATIVE_APPS_ID", testNativeId)}\"")
            buildConfigField("String", "ADMOB_NATIVE_CAST_ID", "\"${debugAdId("ADMOB_NATIVE_CAST_ID", testNativeId)}\"")
            buildConfigField("boolean", "DEBUG_FAKE_SCREENSHOT", fakeScreenshot.toString())
            manifestPlaceholders["ADMOB_APP_ID"] = debugAdId("ADMOB_APP_ID", testAppId)
        }
        release {
            isMinifyEnabled = false
            val admobAppId = localProperties.getProperty("ADMOB_APP_ID") ?: providers.gradleProperty("ADMOB_APP_ID").orNull
            val bannerId = localProperties.getProperty("ADMOB_BANNER_ID") ?: providers.gradleProperty("ADMOB_BANNER_ID").orNull
            val interstitialId = localProperties.getProperty("ADMOB_INTERSTITIAL_ID") ?: providers.gradleProperty("ADMOB_INTERSTITIAL_ID").orNull
            val appOpenId = localProperties.getProperty("ADMOB_APP_OPEN_ID") ?: providers.gradleProperty("ADMOB_APP_OPEN_ID").orNull
            val nativeAppsId = localProperties.getProperty("ADMOB_NATIVE_APPS_ID") ?: providers.gradleProperty("ADMOB_NATIVE_APPS_ID").orNull
            val nativeCastId = localProperties.getProperty("ADMOB_NATIVE_CAST_ID") ?: providers.gradleProperty("ADMOB_NATIVE_CAST_ID").orNull

            val testAppId = "ca-app-pub-3940256099942544~3347511713"
            val testBannerId = "ca-app-pub-3940256099942544/9214589741"
            val testInterstitialId = "ca-app-pub-3940256099942544/1033173712"
            val testAppOpenId = "ca-app-pub-3940256099942544/9257395921"
            val testNativeId = "ca-app-pub-3940256099942544/2247696110"

            val missing = mutableListOf<String>()
            if (admobAppId.isNullOrBlank() || admobAppId == testAppId) missing.add("ADMOB_APP_ID")
            if (bannerId.isNullOrBlank() || bannerId == testBannerId) missing.add("ADMOB_BANNER_ID")
            if (interstitialId.isNullOrBlank() || interstitialId == testInterstitialId) missing.add("ADMOB_INTERSTITIAL_ID")
            if (appOpenId.isNullOrBlank() || appOpenId == testAppOpenId) missing.add("ADMOB_APP_OPEN_ID")
            if (nativeAppsId.isNullOrBlank() || nativeAppsId == testNativeId) missing.add("ADMOB_NATIVE_APPS_ID")
            if (nativeCastId.isNullOrBlank() || nativeCastId == testNativeId) missing.add("ADMOB_NATIVE_CAST_ID")

            val isBuildingRelease = gradle.startParameter.taskNames.any { it.lowercase().contains("release") }
            if (isBuildingRelease && missing.isNotEmpty()) {
                throw GradleException("Release build failed: Missing or test AdMob IDs for release: ${missing.joinToString(", ")}. Please configure them in local.properties.")
            }

            buildConfigField("String", "ADMOB_BANNER_ID", "\"${bannerId ?: testBannerId}\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${interstitialId ?: testInterstitialId}\"")
            buildConfigField("String", "ADMOB_APP_OPEN_ID", "\"${appOpenId ?: testAppOpenId}\"")
            buildConfigField("String", "ADMOB_NATIVE_APPS_ID", "\"${nativeAppsId ?: testNativeId}\"")
            buildConfigField("String", "ADMOB_NATIVE_CAST_ID", "\"${nativeCastId ?: testNativeId}\"")
            manifestPlaceholders["ADMOB_APP_ID"] = admobAppId ?: testAppId
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}



// E1: cổng chặn chuỗi tiếng Anh hardcode trong UI Compose.
// Quét các Text("...") / label = "..." / contentDescription = "..." còn để literal.
tasks.register("checkHardcodedStrings") {
    group = "verification"
    description = "Fails the build if hardcoded UI string literals remain in Compose screens (E1)."

    val uiDir = file("src/main/java/com/example/smartclick/app")
    doLast {
        // Bắt: Text("Chữ có chữ cái"), contentDescription = "..."
        val patterns = listOf(
            Regex("""Text\(\s*"[^"]*[A-Za-z]{2,}[^"]*""""),
            Regex("""contentDescription\s*=\s*"[^"]*[A-Za-z]{2,}[^"]*""""),
            Regex("""Toast\.makeText\([^,]+,\s*"[^"]*[A-Za-z]{2,}[^"]*""""),
            Regex("""title\s*=\s*"[^"]*[A-Za-z]{2,}[^"]*""""),
            Regex("""placeholder\s*=\s*\{\s*Text\(\s*"[^"]*[A-Za-z]{2,}[^"]*""""),
            Regex("""label\s*=\s*\{\s*Text\(\s*"[^"]*[A-Za-z]{2,}[^"]*""""),
            // Display data passed through Pair or UI-specific data classes/functions.
            Regex("""Pair\(\s*"[^"]*[A-Za-z]{2,}[^"]*"\s*,\s*"[^"]*[A-Za-z]{2,}[^"]*""""),
            Regex("""LanguageItem\(\s*"[^"]*"\s*,\s*(?:null|R\.string\.\w+)\s*,\s*"[^"]*[A-Za-z]{2,}[^"]*""""),
            Regex("""(?:FeatureItem|PadTextButton)\(\s*"[^"]*[A-Za-z]{2,}[^"]*""""),
            // Catch direct human-readable literals in simple collection declarations.
            Regex("""\b(?:listOf|mapOf)\s*\([^\n)]*"[^"]*[A-Za-z]{2,}[^"]*"""")
        )
        // Cho phép: emoji/ký tự đơn, và các chuỗi kỹ thuật đã whitelisted
        val allow = Regex("""Text\(\s*"[^A-Za-z]*"""")
        // These contexts carry identifiers/diagnostics rather than UI copy; keep this narrow.
        val nonUiContexts = Regex("""(?:android\.util\.Log|\bLog\.\w+\(|NavRoutes\.|navigate\(|composable\(|https?://|mailto:|xmlns|(?:\d{1,3}\.){3}\d{1,3})""")
        val controlKeyTokens = listOf("\"EXIT\"", "\"DEL\"")
        val offenders = mutableListOf<String>()

        uiDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { f ->
                // Voice phrase lists are recognition data, not interface text.
                if (f.invariantSeparatorsPath.contains("/domain/voice/")) return@forEach
                f.readLines().forEachIndexed { idx, line ->
                    if (line.trimStart().startsWith("//")) return@forEachIndexed
                    if (nonUiContexts.containsMatchIn(line)) return@forEachIndexed
                    if (line.contains("listOf(") && controlKeyTokens.any(line::contains)) return@forEachIndexed
                    if (allow.containsMatchIn(line)) return@forEachIndexed
                    if (patterns.any { it.containsMatchIn(line) }) {
                        offenders += "${f.relativeTo(projectDir)}:${idx + 1}: ${line.trim()}"
                    }
                }
            }

        if (offenders.isNotEmpty()) {
            throw GradleException(
                "E1: Found ${offenders.size} hardcoded UI string(s). Move them to strings.xml:\n" +
                    offenders.joinToString("\n")
            )
        }
        println("E1 OK: no hardcoded UI strings found.")
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.okhttp3)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.play.billing)
    implementation(libs.androidx.security.crypto)
    implementation(libs.protobuf.lite)
    implementation(libs.play.services.ads)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.json)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}


protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:3.25.3"
    }
    generateProtoTasks {
        all().forEach { task ->
            task.builtins {
                create("java") {
                    option("lite")
                }
            }
        }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:tv-api"))
    implementation(project(":tv:core"))
    implementation(project(":tv:samsung"))
    implementation(project(":tv:androidtv"))
    implementation(project(":tv:lg"))
    implementation(project(":tv:roku"))
    implementation(project(":tv:sony"))
    implementation(project(":tv:vizio"))
    implementation(project(":tv:firetv"))
    implementation(project(":tv:dial"))
    implementation(project(":tv:cast"))
    implementation(project(":tv:vidaa"))
}
