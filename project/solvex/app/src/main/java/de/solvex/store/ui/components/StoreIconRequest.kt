package de.solvex.store.ui.components

import android.content.Context
import coil.request.ImageRequest
import coil.size.Precision
import de.solvex.store.R

/** Uploads use new URLs. Bound reuse of unchanged URLs; keep no-store/must-revalidate intact. */
internal fun storeIconRequest(context: Context, iconUrl: String, sizePx: Int): ImageRequest =
    ImageRequest.Builder(context)
        .data(iconUrl.ifBlank { R.drawable.solvex_launcher_padded })
        .size(sizePx)
        .addHeader("Cache-Control", "max-stale=86400")
        .crossfade(false)
        .precision(Precision.EXACT)
        .build()
