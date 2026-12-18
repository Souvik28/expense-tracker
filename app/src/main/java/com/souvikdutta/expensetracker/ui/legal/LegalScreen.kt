package com.souvikdutta.expensetracker.ui.legal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import com.souvikdutta.expensetracker.ui.TestTags
import com.souvikdutta.expensetracker.ui.components.AppCard
import com.souvikdutta.expensetracker.ui.components.bouncyClickable

/** A document shipped in `assets/legal`. The privacy policy and terms are the same files as in `docs/legal`. */
enum class LegalDoc(val title: String, val subtitle: String, val asset: String) {
    PRIVACY("Privacy policy", "What the app stores, and that it never leaves your phone", "legal/PRIVACY_POLICY.md"),
    TERMS("Terms of use", "Not financial advice, check what you save", "legal/TERMS.md"),
    LICENSE_APACHE("Apache License 2.0", "AndroidX, Jetpack Compose, Kotlin, Hilt, Room, PdfBox-Android", "legal/LICENSE-Apache-2.0.txt"),
    NOTICE_PDFBOX("PdfBox-Android notice", "Required notice for the invoice reader", "legal/NOTICE-PdfBox-Android.txt"),
    FONT_INTER("Inter font licence", "SIL Open Font License 1.1", "legal/OFL-Inter.txt"),
}

/** Privacy policy, terms and open-source licences, all readable without internet (Play requires the policy in the app). */
@Composable
fun LegalScreen(onBack: () -> Unit) {
    var open by rememberSaveable { mutableStateOf<LegalDoc?>(null) }
    val doc = open
    if (doc != null) {
        BackHandler { open = null }
        LegalDocument(doc, onBack = { open = null })
        return
    }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text("Privacy and legal", style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Your data stays on this phone", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "No account, no server, no ads and no analytics. The app goes online only to download an invoice from a link you share.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(LegalDoc.entries) { d ->
                AppCard(modifier = Modifier.fillMaxWidth().bouncyClickable { open = d }.testTag(TestTags.legalDoc(d.name))) {
                    Text(d.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(d.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Text(
                    "Store names belong to their owners. This app is not linked to or endorsed by any store.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LegalDocument(doc: LegalDoc, onBack: () -> Unit) {
    val context = LocalContext.current
    val text = remember(doc) {
        runCatching { context.assets.open(doc.asset).bufferedReader().use { it.readText() } }
            .getOrElse { "This document could not be opened." }
            .replace("**", "")
    }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Text(doc.title, style = MaterialTheme.typography.titleLarge)
        }
        SelectionContainer {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp).testTag(TestTags.LEGAL_TEXT),
            )
        }
    }
}
