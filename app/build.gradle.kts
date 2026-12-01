plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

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

android {
    namespace = "io.github.jlieuw.tripmeter.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.jlieuw.tripmeter"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersion.code
        versionName = appVersion.name
        buildConfigField("String", "GIT_COMMIT", "\"${appVersion.commit}\"")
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
