// Top-level build file where you can add configuration options common to all sub-projects/modules.
buildscript {
    dependencies {
        constraints {
            // Versions are declared inline here because Gradle Kotlin DSL does not expose the
            // version catalog (`libs`) inside `buildscript {}`; app-module versions live in gradle/libs.versions.toml.
            // Patch known vulnerabilities in transitive buildscript dependencies pulled by AGP
            classpath("org.bouncycastle:bcprov-jdk18on:1.87") {
                because("Fix CVE-2026-8763, CVE-2026-12860, and CVE-2026-13506 in transitive Bouncy Castle")
            }
            classpath("org.bouncycastle:bcpkix-jdk18on:1.87") {
                because("Fix CVE-2026-5588 in transitive Bouncy Castle PKIX")
            }
            classpath("org.bouncycastle:bcutil-jdk18on:1.87") {
                because("Keep Bouncy Castle modules aligned with bcprov/bcpkix 1.87")
            }
            classpath("com.google.guava:guava:33.8.0-jre") {
                because("Fix CVE-2026-102554 in transitive Guava")
            }
            classpath("org.bitbucket.b_c:jose4j:0.9.7") {
                because("Fix CVE-2024-29371 in transitive jose4j pulled by bundletool")
            }
            classpath("org.jdom:jdom2:2.0.6.1") {
                because("Fix CVE-2021-33813 (XXE) in transitive jdom2 pulled by jetifier-processor")
            }
            classpath("org.apache.commons:commons-lang3:3.22.0") {
                because("Fix CVE-2025-48924 in transitive commons-lang3 pulled by commons-compress")
            }
            classpath("org.apache.httpcomponents:httpmime:4.5.14") {
                because("Align httpmime with patched httpclient 4.5.14 (CVE-2020-13956)")
            }
            classpath("org.apache.httpcomponents:httpclient:4.5.14") {
                because("Fix CVE-2020-13956 in transitive Apache HttpClient")
            }
            // CodeQL 2.27.7 supports Kotlin up to 2.4.2x (github/codeql#23167); re-enable 2.5+ once supported.
            classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21") {
                because("Fix CVE-2026-53914 in transitive Kotlin Gradle plugin pulled by AGP")
            }
        }
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.ksp) apply false
}
