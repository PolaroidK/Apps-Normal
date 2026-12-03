package de.solvex.bellacucina.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.bellacucina.R
import de.solvex.bellacucina.ui.theme.BrandPrimary
import de.solvex.bellacucina.ui.theme.Poppins

/** Kurzer lokaler Ladevorgang; Netzwerk und Bilder blockieren den Start nicht. */
@Composable
fun SplashScreen() {
    val statusText = "Gespeicherte Rezepte werden geladen…"

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.rezeptauswahl_header),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth(0.8f).wrapContentHeight(),
                contentScale = ContentScale.FillWidth
            )

            Spacer(modifier = Modifier.height(60.dp))

            CircularProgressIndicator(
                color = BrandPrimary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(40.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = statusText,
                fontFamily = Poppins,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                color = BrandPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}
