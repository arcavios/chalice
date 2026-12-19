package io.github.aviouslyy.lifetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val PRIVACY_POLICY_URL = "https://arcavios.github.io/reservoir/privacy"

/** The wording Wizards of the Coast's Fan Content Policy asks for. */
private const val FAN_CONTENT_NOTICE =
    "Reservoir is unofficial Fan Content permitted under the Fan Content Policy. Not approved/endorsed by Wizards. " +
        "Portions of the materials used are property of Wizards of the Coast. ©Wizards of the Coast LLC."

/** The app's version, legal notice and privacy policy, opened from the settings. */
@Composable
fun AboutDialog(version: String, onDismiss: () -> Unit) {
    val landscape = isLandscape()
    val uriHandler = LocalUriHandler.current

    BrandDialog(onDismiss = onDismiss) {
        BrandSurface {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(if (landscape) 20.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(if (landscape) 16.dp else 20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        Text("ABOUT", color = TextSecondary, style = LabelStyle)
                    }
                    RoundIconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close about", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                HorizontalDivider(color = Hairline)

                Text("Reservoir $version", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(FAN_CONTENT_NOTICE, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Chip("Privacy Policy", Modifier.fillMaxWidth()) {
                    // Fails on a device without a browser, where there is nothing to open.
                    runCatching { uriHandler.openUri(PRIVACY_POLICY_URL) }.getOrDefault(Unit)
                }
            }
        }
    }
}
