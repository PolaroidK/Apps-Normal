package de.solvex.bellacucina.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.bellacucina.data.kategorieAnzeigename
import de.solvex.bellacucina.ui.components.AuswahlKarte
import de.solvex.bellacucina.ui.components.kategorieSymbol
import de.solvex.bellacucina.ui.theme.BrandInk

@Composable
fun KategorieScreen(
    kategorien: List<String>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onKategorieGewählt: (String) -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
    ) {

        Spacer(
            modifier =
                Modifier.height(24.dp)
        )

        Text(
            text =
                "Welche Kategorie\ngefällt dir heute?",

            fontSize = 28.sp,

            lineHeight = 34.sp,

            textAlign = TextAlign.Center,

            fontWeight =
                FontWeight.Bold,

            color =
                BrandInk,

            modifier =
                Modifier.fillMaxWidth().padding(horizontal = 26.dp)
        )

        Spacer(
            modifier =
                Modifier.height(30.dp)
        )

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 26.dp, vertical = 24.dp)
        ) {

            items(kategorien) { kategorie ->

                val icon = kategorieSymbol(kategorie)
                val displayKategorie = kategorieAnzeigename(kategorie)

                AuswahlKarte(

                    icon = icon,

                    text = displayKategorie,

                    onClick = {

                        onKategorieGewählt(
                            kategorie
                        )
                    },

                    zweiZeilen = true
                )

                Spacer(
                    modifier =
                        Modifier.height(22.dp)
                )
            }
        }
    }
}
