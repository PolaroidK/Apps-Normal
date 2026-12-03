package de.solvex.bellacucina.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.solvex.bellacucina.R
import de.solvex.bellacucina.ui.theme.*

@Composable
fun NavigationIconBtn(
    icon: Any,
    label: String,
    isSelected: Boolean = false,
    specialTint: Color? = null,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(
            interactionSource = interactionSource,
            indication = null
        ) { onClick() }
    ) {
        Surface(
            shape = CircleShape,
            color = if (isSelected) BrandAccent.copy(alpha = 0.7f) else BrandAccent.copy(alpha = 0.3f),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                when (icon) {
                    is String -> Text(icon, fontSize = 20.sp)
                    is Int -> Icon(
                        painter = painterResource(id = icon),
                        contentDescription = label,
                        tint = specialTint ?: Color.Unspecified,
                        modifier = Modifier.size(25.dp)
                    )
                    is androidx.compose.ui.graphics.vector.ImageVector -> Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = specialTint ?: BrandInk,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = BrandInk
        )
    }
}

@Composable
fun Kopfbereich(
    titel: String
) {
    Image(
        painter = painterResource(id = R.drawable.rezeptauswahl_header),
        contentDescription = titel,
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .padding(top = 16.dp, bottom = 12.dp),
        contentScale = ContentScale.Fit
    )
}

@Composable
fun AuswahlKarte(
    icon: Any,
    text: String,
    onClick: () -> Unit,
    zweiZeilen: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(28.dp),
                spotColor = Color.Black.copy(alpha = 0.25f),
                ambientColor = Color.Black.copy(alpha = 0.2f)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() },
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = BrandSurface.copy(alpha = 0.98f)),
        border = BorderStroke(1.dp, BrandAccent.copy(alpha = 0.2f))
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(52.dp),
                    shape = CircleShape,
                    color = BrandAccent.copy(alpha = 0.3f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when (icon) {
                            is String -> Text(text = icon, fontSize = 24.sp)
                            is Int -> Icon(
                                painter = painterResource(id = icon),
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(28.dp)
                            )
                            is androidx.compose.ui.graphics.vector.ImageVector -> Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = BrandPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = text,
                    fontSize = 18.sp,
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    color = BrandInk,
                    modifier = Modifier.weight(1f),
                    maxLines = if (zweiZeilen) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = BrandPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun AppHintergrund(
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandCanvas)
    ) {
        Image(
            painter = painterResource(id = R.drawable.leaf_top_left),
            contentDescription = null,
            modifier = Modifier
                .size(280.dp)
                .align(Alignment.TopStart)
                .offset(x = (-50).dp, y = (-20).dp)
                .graphicsLayer(alpha = 0.5f)
        )

        Image(
            painter = painterResource(id = R.drawable.leaf_bottom_right),
            contentDescription = null,
            modifier = Modifier
                .size(320.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 60.dp, y = 40.dp)
                .graphicsLayer(alpha = 0.45f)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            content()
        }
    }
}

/**
 * Symbol mit Wert, wie in der Infozeile der Rezeptkarte.
 *
 * `icon` nimmt einen `ImageVector` aus dem Material-Satz oder eine Drawable-Res der
 * eigenen Symbole.
 *
 * `iconBeschreibung` ist nötig, wo das Symbol Bedeutung trägt, die im Text fehlt:
 * bei der Mengenangabe steht neben dem Symbol nur "12", und ob das Portionen,
 * Stücke oder Gläser sind, sagt allein die Form. Ohne Beschreibung liest eine
 * Vorlesehilfe nur die Zahl.
 */
@Composable
fun RecipeDetailItem(icon: Any, text: String, iconBeschreibung: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        when (icon) {
            is androidx.compose.ui.graphics.vector.ImageVector -> {
                Icon(
                    imageVector = icon,
                    contentDescription = iconBeschreibung,
                    tint = BrandPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            is Int -> {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = iconBeschreibung,
                    tint = BrandPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = BrandInk
        )
    }
}

@Composable
fun DifficultyMeter(
    schwierigkeit: String,
    modifier: Modifier = Modifier
) {
    val level = when {
        schwierigkeit.contains("schwer", ignoreCase = true) ||
            schwierigkeit.contains("anspruchsvoll", ignoreCase = true) -> 3
        schwierigkeit.contains("mittel", ignoreCase = true) -> 2
        else -> 1
    }

    val label = when (level) {
        3 -> "Schwer"
        2 -> "Mittel"
        else -> "Leicht"
    }

    val filledColors = listOf(
        Color(0xFF7EA96B), // sanftes Gruen
        Color(0xFFD5A94F), // warmes Ocker
        Color(0xFFC96A55)  // Terracotta
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .height(14.dp)
                .width(72.dp)
                .clip(RoundedCornerShape(50))
                .border(
                    width = 1.dp,
                    color = BrandAccent.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(50)
                )
        ) {
            repeat(3) { index ->
                val isFilled = index + 1 <= level

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(
                            if (isFilled) filledColors[index]
                            else BrandSurface.copy(alpha = 0.35f)
                        )
                )

                if (index < 2) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(BrandAccent.copy(alpha = 0.25f))
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = label,
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = BrandInk,
            maxLines = 1,
            softWrap = false
        )
    }
}
