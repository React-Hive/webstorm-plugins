import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("java")
    id("org.jetbrains.intellij.platform") version "2.19.0"
}

group = "com.reacthive.honeystyle"
version = providers.gradleProperty("pluginVersion").getOrElse("0.1.0")

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        // Compile against the locally installed IDE so no IDE distribution is downloaded.
        local(
            providers.gradleProperty("platformLocalPath")
                .orElse(providers.environmentVariable("WEBSTORM_HOME"))
                .orElse("/Applications/WebStorm.app/Contents")
        )
        // JS/TS PSI (JSReferenceExpression, JSStringTemplateExpression, ...).
        bundledPlugin("JavaScript")
        // Headless IDE for integration tests that go through the platform's own entry points.
        testFramework(TestFrameworkType.Platform)
        // styled-components support injects CSS into the templates, as it does in the editor; without
        // it the tests would only ever see the host TypeScript file.
        bundledPlugins("com.intellij.css", "org.intellij.plugins.postcss", "com.deadlock.scsyntax")
    }

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.opentest4j:opentest4j:1.3.0")
}

intellijPlatform {
    // No .form files, so the Java instrumenter is not needed.
    instrumentCode = false

    pluginConfiguration {
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild").getOrElse("252")

            val until = providers.gradleProperty("pluginUntilBuild").getOrElse("")
            if (until.isNotBlank()) untilBuild = until else untilBuild.unset()
        }
    }
}

// The IntelliJ Platform ships Java 25 bytecode, so the plugin must target it too.
java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-processing"))
}

// The unit tests cover the palette/color logic only, so they run as plain JUnit
// without booting the IDE test fixture.
tasks.test {
    useJUnit()
}
