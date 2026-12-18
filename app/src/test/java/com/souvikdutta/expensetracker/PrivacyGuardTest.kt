package com.souvikdutta.expensetracker

import com.souvikdutta.expensetracker.ui.legal.LegalDoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The privacy policy makes promises. These checks fail the build if the code stops keeping them, so the policy
 * and the app cannot drift apart. Tests run with the `app` module as the working directory.
 */
class PrivacyGuardTest {

    private val manifest = File("src/main/AndroidManifest.xml").readText()
    private val buildFile = File("build.gradle.kts").readText()
    private val catalog = File("../gradle/libs.versions.toml").readText()

    @Test fun `the only permission is internet`() {
        val permissions = Regex("uses-permission\\s+android:name=\"([^\"]+)\"").findAll(manifest).map { it.groupValues[1] }.toList()
        assertEquals(listOf("android.permission.INTERNET"), permissions)
    }

    @Test fun `cloud backup is off and cleartext traffic is refused`() {
        assertTrue(manifest.contains("android:allowBackup=\"false\""))
        assertTrue(manifest.contains("android:usesCleartextTraffic=\"false\""))
        val rules = File("src/main/res/xml/data_extraction_rules.xml").readText()
        assertTrue(rules.contains("<cloud-backup>") && rules.contains("<device-transfer>"))
        assertTrue(rules.contains("domain=\"database\""))
    }

    @Test fun `no ads, analytics, crash reporting or tracking libraries`() {
        val banned = listOf("firebase", "crashlytics", "analytics", "play-services-ads", "admob", "facebook", "appsflyer", "adjust", "mixpanel", "amplitude", "sentry", "segment", "branch.io", "clevertap", "moengage")
        val deps = (buildFile + catalog).lowercase()
        banned.forEach { assertFalse("Found $it: update the privacy policy and the Data safety form first", deps.contains(it)) }
    }

    @Test fun `the policy and terms shipped in the app match the hosted copies`() {
        listOf("PRIVACY_POLICY.md", "TERMS.md").forEach { name ->
            assertEquals("$name differs between docs/legal and assets/legal", File("../docs/legal/$name").readText(), File("src/main/assets/legal/$name").readText())
        }
    }

    @Test fun `every legal document listed in the app exists`() {
        LegalDoc.entries.forEach { assertTrue(it.asset, File("src/main/assets/${it.asset}").isFile) }
    }

    @Test fun `invoice downloads go to allowlisted https hosts only`() {
        val sources = File("src/main/java/com/souvikdutta/expensetracker/data/invoice/InvoiceSources.kt").readText()
        assertTrue(sources.contains("allowedHostPatterns"))
        assertTrue(sources.contains("NotHttps"))
    }
}
