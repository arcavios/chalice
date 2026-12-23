package com.arcavios.chalice.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private const val PRIVACY_POLICY_URL = "https://arcavios.github.io/chalice/privacy"

/** The wording Wizards of the Coast's Fan Content Policy asks for. */
private const val FAN_CONTENT_NOTICE =
    "Chalice is unofficial Fan Content permitted under the Fan Content Policy. Not approved/endorsed by Wizards. " +
        "Portions of the materials used are property of Wizards of the Coast. ©Wizards of the Coast LLC."

/** The credit that the icon's license asks for. */
private const val COIN_ICON_CREDIT =
    "Coin flip icon by Caro Asercion, from game-icons.net, with its background removed. " +
        "Licensed under CC BY 3.0 (creativecommons.org/licenses/by/3.0)."

/** The app's version, legal notice, credits and privacy policy, opened from the settings. */
@Composable
fun AboutDialog(version: String, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current

    TitledDialog("About", onDismiss) {
        Text("Chalice $version", fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Text(FAN_CONTENT_NOTICE, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        Text(COIN_ICON_CREDIT, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        Chip("Privacy Policy", Modifier.fillMaxWidth()) {
            // Fails on a device without a browser, where there is nothing to open.
            runCatching { uriHandler.openUri(PRIVACY_POLICY_URL) }.getOrDefault(Unit)
        }
    }
}
