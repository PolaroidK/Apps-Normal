package de.solvex.bellacucina.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import de.solvex.bellacucina.R
import de.solvex.bellacucina.ui.navigation.Bildschirm
import de.solvex.bellacucina.ui.theme.BrandSurface

@Composable
fun BottomNavigationBar(
    aktuellerBildschirm: Bildschirm,
    onNavigate: (Bildschirm) -> Unit,
    onHomeClick: () -> Unit
) {
    if (aktuellerBildschirm != Bildschirm.KOCHMODUS && aktuellerBildschirm != Bildschirm.SPLASH) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(32.dp),
                        spotColor = Color.Black.copy(alpha = 0.2f)
                    ),
                shape = RoundedCornerShape(32.dp),
                colors = CardDefaults.cardColors(containerColor = BrandSurface.copy(alpha = 0.98f))
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavigationIconBtn(
                        icon = Icons.Outlined.Home, 
                        label = "Home",
                        isSelected = aktuellerBildschirm == Bildschirm.START
                    ) {
                        onHomeClick()
                    }

                    NavigationIconBtn(
                        icon = R.drawable.ic_bc_terracotta_heart,
                        label = "Favoriten",
                        isSelected = aktuellerBildschirm == Bildschirm.FAVORITEN
                    ) { 
                        onNavigate(Bildschirm.FAVORITEN) 
                    }

                    NavigationIconBtn(
                        icon = Icons.Outlined.Info, 
                        label = "Info",
                        isSelected = aktuellerBildschirm == Bildschirm.IMPRESSUM
                    ) { 
                        onNavigate(Bildschirm.IMPRESSUM) 
                    }
                }
            }
        }
    }
}
