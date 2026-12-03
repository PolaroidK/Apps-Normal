package de.solvex.plansync.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign

/** Display-only abbreviations. The saved label and the editor always retain the full text. */
internal fun shiftLabelVariants(label: String): List<String> {
    // Kontr: BABS, Handbuch Führungsunterstützung; Verw.: BVerwG Zitierrichtlinie.
    // Bereitsch.: BZKJ, Praxisbeispiele Jobsharing. Compound forms are UI conventions.
    val endings = listOf("kontrolle" to "kontr.", "verwaltung" to "verw.", "bereitschaft" to "bereitsch.")
    var shortened = label
    endings.forEach { (word, short) ->
        shortened = Regex("${word}(?=$|[\\s-])", RegexOption.IGNORE_CASE).replace(shortened) { match ->
            if (match.value.first().isUpperCase()) short.replaceFirstChar { it.uppercase() } else short
        }
    }
    val compact = Regex("Objekt(?=kontr\\.)", RegexOption.IGNORE_CASE).replace(shortened, "Obj.")
    return listOf(label, shortened, compact).distinct()
}

@Composable
fun ShiftLabel(label: String, style: TextStyle, color: Color, textAlign: TextAlign = TextAlign.Start) {
    val measurer = rememberTextMeasurer()
    val variants = remember(label) { shiftLabelVariants(label) }
    val lineHeight = with(LocalDensity.current) { measurer.measure(label, style=style, softWrap=false, maxLines=1).size.height.toDp() }
    BoxWithConstraints(Modifier.fillMaxWidth().height(lineHeight)) {
        val width = with(LocalDensity.current) { maxWidth.roundToPx() }
        val shown = variants.firstOrNull { candidate ->
            measurer.measure(candidate, style=style, softWrap=false, maxLines=1).size.width <= width
        } ?: variants.last()
        Text(shown, style=style, color=color, textAlign=textAlign, maxLines=1, overflow=TextOverflow.Ellipsis,
            modifier=Modifier.fillMaxWidth().semantics { if(shown != label) contentDescription=label })
    }
}
