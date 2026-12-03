plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Firebase Analytics only when app/google-services.json is present (it is kept out of the public
 * repo). Without it the app builds and logs nothing.
 */
val hasFirebaseConfig = file("google-services.json").exists()
if (hasFirebaseConfig) apply(plugin = "com.google.gms.google-services")

/**
 * Version from git (tag a release with `git tag v0.6.0`):
 * - versionCode = number of commits, so every build installs over the previous one;
 * - versionName = "0.5.0" on a clean tagged commit, otherwise "0.5.0+3 (3078bce)" (3 commits after
 *   v0.5.0), with "-dirty" for uncommitted changes, or "0.0.0+N (hash)" before the first tag;
 * - without git: versionCode 1, versionName "0.0.0".
 */
fun git(vararg args: String): String? = try {
    providers.exec {
        commandLine("git", *args)
        workingDir = rootDir
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim().ifEmpty { null }
} catch (e: Exception) {
    null
}

data class GitVersion(val code: Int, val name: String, val commit: String)

fun gitVersion(): GitVersion {
    val count = git("rev-list", "--count", "HEAD")?.toIntOrNull() ?: return GitVersion(1, "0.0.0", "unknown")
    val tagged = git("describe", "--tags", "--match", "v[0-9]*", "--long", "--dirty", "--abbrev=7")
        ?.let { Regex("""^v(.+)-(\d+)-g([0-9a-f]+)(-dirty)?$""").matchEntire(it) }
    return if (tagged != null) {
        val (ver, ahead, hash, dirty) = tagged.destructured
        val base = ver + (if (ahead != "0") "+$ahead" else "") + dirty
        GitVersion(count, if (ahead == "0" && dirty.isEmpty()) base else "$base ($hash)", hash)
    } else {
        val described = git("describe", "--always", "--dirty", "--abbrev=7") ?: "unknown"
        val hash = described.removeSuffix("-dirty")
        val dirty = if (described.endsWith("-dirty")) "-dirty" else ""
        GitVersion(count, "0.0.0+$count$dirty ($hash)", hash)
    }
}

val appVersion = gitVersion()

/**
 * Upload key for Google Play, read from ~/.gradle/gradle.properties (never from the repo):
 *   TRIPMETER_UPLOAD_STORE_FILE=C:/Users/<you>/.android-keys/tripmeter-upload.jks
 *   TRIPMETER_UPLOAD_STORE_PASSWORD=...
 *   TRIPMETER_UPLOAD_KEY_ALIAS=upload
 *   TRIPMETER_UPLOAD_KEY_PASSWORD=...
 * Without them the release build is unsigned (it still builds).
 */
fun prop(name: String): String? = providers.gradleProperty(name).orNull?.takeIf { it.isNotBlank() }
val uploadStoreFile = prop("TRIPMETER_UPLOAD_STORE_FILE")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "io.github.jlieuw.tripmeter.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.jlieuw.tripmeter"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersion.code
        versionName = appVersion.name
        buildConfigField("String", "GIT_COMMIT", "\"${appVersion.commit}\"")
        buildConfigField("boolean", "ANALYTICS_CONFIGURED", hasFirebaseConfig.toString())
    }

    signingConfigs {
        if (uploadStoreFile != null) {
            create("upload") {
                storeFile = uploadStoreFile
                storePassword = prop("TRIPMETER_UPLOAD_STORE_PASSWORD")
                keyAlias = prop("TRIPMETER_UPLOAD_KEY_ALIAS") ?: "upload"
                keyPassword = prop("TRIPMETER_UPLOAD_KEY_PASSWORD") ?: prop("TRIPMETER_UPLOAD_STORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // R8 shrinking and obfuscation (Google Play requires it). Safe without extra keep rules:
            // JSON uses explicit compile-time serializers (kotlinx.serialization ships its own R8
            // rules) and nothing looks up classes by name. The mapping file goes into the bundle.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("upload")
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
        buildConfig = true
    }

    testOptions {
        unitTests.all { it.useJUnitPlatform() }
    }
}

dependencies {
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(project(":engine"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.play.services.location)
    implementation(libs.androidx.datastore.preferences)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
