package com.arcavios.chalice.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val PRIVACY_POLICY_URL = "https://arcavios.github.io/chalice/privacy"

/** The wording Wizards of the Coast's Fan Content Policy asks for. */
private const val FAN_CONTENT_NOTICE =
    "Chalice is unofficial Fan Content permitted under the Fan Content Policy. Not approved/endorsed by Wizards. " +
        "Portions of the materials used are property of Wizards of the Coast. ©Wizards of the Coast LLC."

/** The credit that the icon's license asks for. */
private const val WHEEL_ICON_CREDIT =
    "Wheel of fortune icons created by smashingstocks - Flaticon (flaticon.com/free-icons/wheel-of-fortune)."

/** The app's version, credits and privacy policy, opened from the settings. */
@Composable
fun AboutDialog(version: String, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    var showCredits by remember { mutableStateOf(false) }
    if (showCredits) {
        CreditsDialog(onDismiss = { showCredits = false })
    }

    TitledDialog("About", onDismiss) {
        Text("Chalice $version", fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Credits", Modifier.weight(1f)) { showCredits = true }
            Chip("Privacy Policy", Modifier.weight(1f)) {
                // Fails on a device without a browser, where there is nothing to open.
                runCatching { uriHandler.openUri(PRIVACY_POLICY_URL) }.getOrDefault(Unit)
            }
        }
    }
}

/** The legal notice and the credits for others' work, opened from [AboutDialog]. */
@Composable
private fun CreditsDialog(onDismiss: () -> Unit) {
    TitledDialog("Credits", onDismiss) {
        Text(FAN_CONTENT_NOTICE, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        Text(WHEEL_ICON_CREDIT, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
    }
}
