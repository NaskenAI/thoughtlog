import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "ai.nasken.thoughtlog"

    // Task doc says compileSdk 36. Current Compose and androidx.hilt 1.4.0 need compileSdk 37,
    // so compileSdk is 37 and targetSdk stays 36 as the task doc asks (questions-android.md #12).
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "ai.nasken.thoughtlog"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Debug and release can live side by side on one phone (task doc A2).
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Studio template default (R8). Signing is a milestone E topic.
            optimization {
                enable = true
                packageScope = setOf(
                    "androidx.**",
                    "kotlin.**",
                    "kotlinx.**",
                )
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        // Device tests that Gradle starts run with the phone's animations off.
        animationsDisabled = true
    }

    lint {
        // DoD: accessibility lint findings are errors. The list is in lint.xml.
        lintConfig = file("lint.xml")
        abortOnError = true
        warningsAsErrors = false
        checkDependencies = false
    }
}

// Room writes the database's schema into app/schemas, one JSON file for each version. The
// files are in git: a new version shows there in review, and the test of its migration
// reads them.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.core)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}

// Design tokens: design/tokens.json (owner: Dimple) becomes DesignTokens.kt at build time.
// The theme reads only that generated file, so no colour, size or shape is typed by hand.

/**
 * Writes DesignTokens.kt from design/tokens.json. The file is plain data under the token names.
 * The build stops with a message that names the token when the file holds something this task
 * does not understand.
 */
abstract class GenerateDesignTokens : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val tokensFile: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val root = group(JsonSlurper().parseText(tokensFile.get().asFile.readText()), "the file")
        val target = outputDir.get().asFile.resolve("ai/nasken/thoughtlog/ui/theme/DesignTokens.kt")
        target.parentFile.mkdirs()
        target.writeText(render(root))
    }

    private fun render(root: Map<String, Any?>): String {
        val color = group(root["color"], "color")
        val light = group(color["light"], "color.light")
        val dark = group(color["dark"], "color.dark")
        if (light.keys.toList() != dark.keys.toList()) {
            fail("color.light and color.dark need the same roles in the same order")
        }
        val pairs = root["contrastPairs"] as? List<*> ?: fail("contrastPairs must be a list")
        val out = StringBuilder()

        fun line(text: String = "") {
            out.append(text).append('\n')
        }
        line("// Generated by the generateDesignTokens task from design/tokens.json.")
        line("// Do not edit: change design/tokens.json and build again.")
        line("package ai.nasken.thoughtlog.ui.theme")
        line()
        line("internal object DesignTokens {")
        line("    /** One property for each colour role, as 0xAARRGGBB. */")
        line("    data class Colors(")
        light.keys.forEach { line("        val ${name(it)}: Long,") }
        line("    ) {")
        line("        /** Role name to value, for code that works by name. */")
        line("        val byName: Map<String, Long> = mapOf(")
        light.keys.forEach { line("            \"$it\" to $it,") }
        line("        )")
        line("    }")
        listOf("light" to light, "dark" to dark).forEach { (theme, roles) ->
            line()
            line("    val $theme = Colors(")
            roles.forEach { (role, value) ->
                line("        $role = ${colour(value, "color.$theme.$role")},")
            }
            line("    )")
        }
        line()
        line("    /** The names of the two bundled typefaces. */")
        line("    object Font {")
        group(root["font"], "font").forEach { (key, value) ->
            line("        const val ${name(key)} = ${text(value, "font.$key")}")
        }
        line("    }")
        line()
        line("    /** Size and line height in sp; weight as in CSS (400 regular, 500 medium). */")
        line("    data class TextToken(val size: Int, val lineHeight: Int, val weight: Int)")
        line()
        line("    object Type {")
        group(root["type"], "type").forEach { (key, value) ->
            val style = group(value, "type.$key")
            val size = whole(style["size"], "type.$key.size")
            val lineHeight = whole(style["lineHeight"], "type.$key.lineHeight")
            val weight = whole(style["weight"], "type.$key.weight")
            val token = "TextToken(size = $size, lineHeight = $lineHeight, weight = $weight)"
            line("        val ${name(key)} = $token")
        }
        line("    }")
        listOf("space" to "Distances in dp.", "size" to "Sizes in dp.").forEach { (key, doc) ->
            line()
            line("    /** $doc */")
            line("    object ${key.replaceFirstChar { it.uppercase() }} {")
            group(root[key], key).forEach { (token, value) ->
                line("        const val ${name(token)} = ${whole(value, "$key.$token")}")
            }
            line("    }")
        }
        line()
        line("    /** Corner radius in dp; null means fully rounded (\"full\" in the file). */")
        line("    object Shape {")
        group(root["shape"], "shape").forEach { (key, value) ->
            val radius = if (value == "full") "null" else whole(value, "shape.$key").toString()
            line("        val ${name(key)}: Int? = $radius")
        }
        line("    }")
        line()
        line("    /** Foreground role, background role, and kind: text, icon or border. */")
        line("    data class ContrastPair(")
        line("        val foreground: String,")
        line("        val background: String,")
        line("        val kind: String,")
        line("    )")
        line()
        line("    val contrastPairs = listOf(")
        pairs.forEachIndexed { index, pair ->
            val parts = pair as? List<*> ?: fail("contrastPairs[$index] must be a list")
            if (parts.size != 3) fail("contrastPairs[$index] must have three entries")
            val arguments = parts.joinToString { text(it, "contrastPairs[$index]") }
            line("        ContrastPair($arguments),")
        }
        line("    )")
        line("}")
        return out.toString()
    }

    private fun group(value: Any?, name: String): Map<String, Any?> {
        val map = value as? Map<*, *> ?: fail("$name must be a group")
        return map.entries.associate { it.key.toString() to it.value }
    }

    private fun name(key: String): String {
        if (!Regex("[a-z][A-Za-z0-9]*").matches(key)) fail("\"$key\" is not a usable name")
        return key
    }

    private fun whole(value: Any?, name: String): Int =
        value as? Int ?: fail("$name must be a whole number")

    private fun colour(value: Any?, name: String): String {
        val hex = value as? String ?: fail("$name must be text like #1F6F78")
        if (!Regex("#[0-9A-Fa-f]{6}").matches(hex)) fail("$name must look like #1F6F78")
        return "0xFF" + hex.substring(1).uppercase()
    }

    private fun text(value: Any?, name: String): String {
        val content = value as? String ?: fail("$name must be text")
        if (!Regex("[A-Za-z0-9 _.-]*").matches(content)) fail("$name has a character not allowed")
        return "\"$content\""
    }

    private fun fail(message: String): Nothing =
        throw GradleException("design/tokens.json: $message")
}

androidComponents {
    onVariants { variant ->
        val variantName = variant.name.replaceFirstChar { it.uppercase() }
        val task = tasks.register<GenerateDesignTokens>("generate${variantName}DesignTokens") {
            tokensFile.set(layout.projectDirectory.file("../../design/tokens.json"))
        }
        // AGP sets outputDir and compiles what the task writes there with the app's own code.
        val kotlinSources = checkNotNull(variant.sources.kotlin) {
            "No Kotlin sources for ${variant.name}: built-in Kotlin must be on."
        }
        kotlinSources.addGeneratedSourceDirectory(task, GenerateDesignTokens::outputDir)
    }
}
