package de.solvex.plansync.data

/** Shared geometry for the crop preview and the saved 8:3 logo. Offsets are frame fractions. */
data class LogoCrop(val left: Float, val top: Float, val width: Float, val height: Float)

fun logoCrop(width: Int, height: Int, frameWidth: Float, frameHeight: Float,
    zoom: Float, offsetX: Float, offsetY: Float): LogoCrop {
    require(width > 0 && height > 0 && frameWidth > 0 && frameHeight > 0)
    val scale = minOf(frameWidth / width, frameHeight / height) * zoom.coerceIn(1f, 6f)
    val w = width * scale
    val h = height * scale
    val limitX = maxOf(0f, (w - frameWidth) / 2f)
    val limitY = maxOf(0f, (h - frameHeight) / 2f)
    return LogoCrop((frameWidth - w) / 2f + (offsetX * frameWidth).coerceIn(-limitX, limitX),
        (frameHeight - h) / 2f + (offsetY * frameHeight).coerceIn(-limitY, limitY), w, h)
}
