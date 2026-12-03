package de.solvex.bellacucina.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.bellacucina.R
import de.solvex.bellacucina.data.Rezept
import de.solvex.bellacucina.ui.components.AuswahlKarte
import de.solvex.bellacucina.ui.components.Kopfbereich
import de.solvex.bellacucina.ui.theme.*

@Composable
fun StartScreen(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    gefilterteRezepte: List<Rezept>,
    onRezeptClick: (Rezept) -> Unit,
    onAlleSuchergebnisseAnzeigen: () -> Unit,
    onKategorieStart: () -> Unit,
    onRezepteEntdecken: () -> Unit,
    onZufallsRezept: () -> Unit,
    onRezeptHinzufuegen: () -> Unit
) {
    // Immer scrollbar. Vorher wurde nur im Querformat und bei Suchergebnissen
    // gescrollt - mit der vierten Auswahlkarte ("Rezept hinzufügen") reicht die Höhe
    // im Hochformat aber nicht mehr, und die Karte verschwand hinter der unteren
    // Leiste. Ob der Inhalt passt, hängt von Gerät, Schriftgröße und Anzeigezoom ab;
    // das lässt sich nicht zuverlässig vorhersagen.
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 26.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Kopfbereich(titel = "Rezeptauswahl")
        
        Spacer(modifier = Modifier.height(16.dp))

        // Suchfunktion
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().height(64.dp), // Etwas flacher
            placeholder = { 
                Text(
                    "Rezept suchen...",
                    fontFamily = Poppins,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp
                ) 
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = BrandInk,
                    modifier = Modifier.size(24.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, null)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = BrandSurface.copy(alpha = 0.95f),
                unfocusedContainerColor = BrandSurface.copy(alpha = 0.95f),
                focusedTextColor = BrandInk,
                unfocusedTextColor = BrandInk,
                cursorColor = BrandPrimary,
                focusedBorderColor = BrandPrimary.copy(alpha = 0.5f),
                unfocusedBorderColor = Color.Transparent,
                focusedPlaceholderColor = BrandInk.copy(alpha = 0.5f),
                unfocusedPlaceholderColor = BrandInk.copy(alpha = 0.5f)
            ),
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = Poppins,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                color = BrandInk
            )
        )
        
        // Suchergebnisse
        if (searchQuery.isNotEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, RoundedCornerShape(20.dp)),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = BrandSurface.copy(alpha = 0.95f)),
                border = BorderStroke(1.dp, BrandAccent.copy(alpha = 0.5f))
            ) {
                if (gefilterteRezepte.isEmpty()) {
                    Text(
                        "Keine Rezepte gefunden",
                        modifier = Modifier.padding(12.dp),
                        color = Color.Gray,
                        fontSize = 14.sp
                    )
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        gefilterteRezepte.take(3).forEach { rezept ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onRezeptClick(rezept)
                                        onSearchQueryChange("")
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Restaurant,
                                    contentDescription = null,
                                    tint = BrandPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = rezept.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = BrandInk
                                )
                            }
                            HorizontalDivider(color = BrandAccent.copy(alpha = 0.5f), thickness = 0.5.dp)
                        }
                        
                        if (gefilterteRezepte.size > 3) {
                            Text(
                                text = "${gefilterteRezepte.size - 3} weitere Rezepte anzeigen...",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAlleSuchergebnisseAnzeigen() }
                                    .padding(10.dp),
                                textAlign = TextAlign.Center,
                                fontSize = 12.sp,
                                color = BrandPrimary,
                                fontStyle = FontStyle.Italic
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(15.dp))
        }

        Spacer(modifier = Modifier.height(24.dp))

        AuswahlKarte(
            icon = R.drawable.ic_bc_chef_hat,
            text = "Kategorie wählen",
            onClick = onKategorieStart
        )
        Spacer(modifier = Modifier.height(16.dp))
        
        AuswahlKarte(
            icon = R.drawable.ic_bc_recipe_card,
            text = "Rezepte entdecken",
            onClick = onRezepteEntdecken
        )
        Spacer(modifier = Modifier.height(16.dp))
        
        AuswahlKarte(
            icon = Icons.Default.Casino,
            text = "Zufälliges Rezept",
            onClick = onZufallsRezept
        )
        Spacer(modifier = Modifier.height(16.dp))

        AuswahlKarte(
            icon = Icons.Rounded.Add,
            text = "Rezept hinzufügen",
            onClick = onRezeptHinzufuegen
        )

        // Platz für die schwebende Navigationsleiste: sie liegt über dem Inhalt und
        // ist mit Abstand rund 110 dp hoch. Ohne diesen Freiraum endet die letzte
        // Karte darunter.
        Spacer(modifier = Modifier.height(120.dp))
    }
}
