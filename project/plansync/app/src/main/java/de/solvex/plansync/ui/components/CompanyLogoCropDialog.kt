package de.solvex.plansync.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import de.solvex.plansync.data.CompanyLogoImage
import de.solvex.plansync.data.logoCrop
import kotlin.math.roundToInt

/** Keeps the selected source across rotation while the editor is open. */
class CompanyLogoCropState : ViewModel() {
    var source by mutableStateOf<Bitmap?>(null)
}

@Composable
fun CompanyLogoCropDialog(source: Bitmap, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var x by rememberSaveable { mutableFloatStateOf(0f) }
    var y by rememberSaveable { mutableFloatStateOf(0f) }
    var size by remember { mutableStateOf(IntSize(1, 1)) }
    var error by remember { mutableStateOf<String?>(null) }
    val image = remember(source) { source.asImageBitmap() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Logo-Ausschnitt") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Verschiebe das Bild und vergrößere den gewünschten Ausschnitt. Ein einfarbiger Hintergrund wird beim Speichern automatisch transparent.")
                Canvas(Modifier.fillMaxWidth().aspectRatio(8f / 3f).clipToBounds()
                    .background(Color.White).testTag("logo-crop-preview").onSizeChanged { size = it }
                    .pointerInput(source) {
                        detectTransformGestures { _, pan, scale, _ ->
                            zoom = (zoom * scale).coerceIn(1f, 6f)
                            val current = logoCrop(source.width, source.height, size.width.toFloat(), size.height.toFloat(), zoom, x, y)
                            x = (current.left - (size.width - current.width) / 2f + pan.x) / size.width
                            y = (current.top - (size.height - current.height) / 2f + pan.y) / size.height
                        }
                    }) {
                    val crop = logoCrop(source.width, source.height, this.size.width, this.size.height, zoom, x, y)
                    drawImage(image, dstOffset = IntOffset(crop.left.roundToInt(), crop.top.roundToInt()),
                        dstSize = IntSize(crop.width.roundToInt().coerceAtLeast(1), crop.height.roundToInt().coerceAtLeast(1)),
                        filterQuality = FilterQuality.High)
                }
                Text("Vergrößerung: ${"%.1f".format(zoom)}×", style = MaterialTheme.typography.labelMedium)
                Slider(value = zoom, onValueChange = { zoom = it }, valueRange = 1f..6f,
                    modifier = Modifier.testTag("logo-crop-zoom"))
                TextButton(onClick = { zoom = 1f; x = 0f; y = 0f }) { Text("Ganzes Bild anzeigen") }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = {
            runCatching { CompanyLogoImage.crop(source, zoom, x, y) }
                .onSuccess(onConfirm).onFailure { error = it.message ?: "Ausschnitt konnte nicht übernommen werden." }
        }) { Text("Ausschnitt übernehmen") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
