package de.solvex.plansync.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import de.solvex.plansync.wearapp.R
import de.solvex.plansync.data.PAIRING_CODE_LENGTH

@Composable
internal fun SettingsScreen(
    themeName: String,
    status: String,
    isSignedIn: Boolean,
    pairingError: String?,
    onRedeem: (String) -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onUnlink: () -> Unit
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(onClick = onBack) {
                Text("Zurück", style = MaterialTheme.typography.labelMedium)
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            contentPadding = contentPadding,
            state = listState,
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = wearLogoForTheme(themeName)),
                        contentDescription = "PlanSync",
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = status,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            // Solange die Uhr nicht angemeldet ist, steht die Kopplung obenan:
            // Ohne sie bleibt jede andere Schaltfläche hier wirkungslos.
            if (!isSignedIn) {
                item { PairingCard(error = pairingError, onRedeem = onRedeem, spec = transformationSpec) }
            }
            item {
                Button(
                    onClick = onRefresh,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                ) { Text("Aktualisieren", style = MaterialTheme.typography.labelMedium) }
            }
            if (isSignedIn) {
                item {
                    Button(
                        onClick = onUnlink,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    ) { Text("Uhr entkoppeln", style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
    }
}

@Composable
private fun TransformingLazyColumnItemScope.PairingCard(
    error: String?,
    onRedeem: (String) -> Unit,
    spec: TransformationSpec
) {
    var code by remember { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    // Nach einem abgelehnten Code beginnt die Eingabe von vorn, sonst müsste
    // jede Ziffer einzeln gelöscht werden.
    LaunchedEffect(error) {
        if (error != null) code = ""
    }
    Card(
        onClick = { keyboardController?.show() },
        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec),
        transformation = SurfaceTransformation(spec),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Text(
            "Uhr koppeln",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold
        )
        Text(
            "PIN aus App oder Web",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        BasicTextField(
            value = code,
            onValueChange = { input ->
                val filtered = input.filter { it.isDigit() }.take(PAIRING_CODE_LENGTH)
                code = filtered
                if (filtered.length == PAIRING_CODE_LENGTH) {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    onRedeem(filtered)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            textStyle = TextStyle(textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, fontSize = 1.sp, color = Color.Transparent),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done
            ),
            decorationBox = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    repeat(PAIRING_CODE_LENGTH) { index ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = code.getOrNull(index)?.toString() ?: "",
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        )
        if (error != null) {
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

private fun wearLogoForTheme(themeName: String): Int = when (themeName) {
    "cyan" -> R.drawable.plansync_logo_puderblau
    "orange" -> R.drawable.plansync_logo_pfirsich
    "slate" -> R.drawable.plansync_logo_nebelblau
    "onyx" -> R.drawable.plansync_logo_neutral
    "darkGreen" -> R.drawable.plansync_logo_salbei
    "anthracite" -> R.drawable.plansync_logo_mauve
    "taupe" -> R.drawable.plansync_logo_warm_taupe
    else -> R.drawable.plansync_logo_pfirsich
}
