package de.solvex.plansync.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.solvex.plansync.R
import de.solvex.plansync.data.CompanyLogoImage

val LocalCompanyLogos = staticCompositionLocalOf<Map<String, String>> { emptyMap() }

fun bundledCompanyLogo(company: String): Int? = when (company) {
    "DB Sicherheit" -> R.drawable.logo_db
    "B&O Service" -> R.drawable.logo_bo
    else -> null
}

/** No image means no node, size, fallback symbol or reserved logo space. */
@Composable
fun CompanyLogo(
    company: String,
    modifier: Modifier = Modifier,
    width: Dp = 92.dp,
    height: Dp = 34.5.dp,
    logoData: String = LocalCompanyLogos.current[company].orEmpty(),
    showBundled: Boolean = false,
) {
    val bitmap = remember(logoData) { CompanyLogoImage.decode(logoData)?.asImageBitmap() }
    val resource = if (showBundled) bundledCompanyLogo(company) else null
    val imageModifier = modifier.width(width).height(height).clip(RoundedCornerShape(6.dp))
    if (bitmap != null) Image(bitmap, contentDescription = "Arbeitgeberlogo", modifier = imageModifier, contentScale = ContentScale.Fit)
    else if (resource != null) Image(painterResource(resource), contentDescription = "Logo $company", modifier = imageModifier, contentScale = ContentScale.Fit)
}

@Composable
fun CurrentCompanyLogo(modifier: Modifier = Modifier, width: Dp = 88.dp, height: Dp = 33.dp) {
    val entry = LocalCompanyLogos.current.entries.firstOrNull { it.value.isNotBlank() } ?: return
    CompanyLogo(entry.key, modifier, width, height, entry.value)
}
