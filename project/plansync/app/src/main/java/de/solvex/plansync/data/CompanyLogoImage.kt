package de.solvex.plansync.data

import android.content.ContentResolver
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.sqrt

/** Small PNG stored with the private profile; no public download link. */
object CompanyLogoImage {
    const val PREFIX = "data:image/png;base64,"
    fun readForCrop(resolver: ContentResolver, uri: Uri): Bitmap {
        val bytes = resolver.openInputStream(uri)?.use { it.readBytesLimited(10 * 1024 * 1024) }
            ?: error("Bild konnte nicht geöffnet werden.")
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = minOf(1.0, 1024.0 / maxOf(info.size.width, info.size.height))
            decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
        }
    }

    fun crop(source: Bitmap, zoom: Float = 1f, offsetX: Float = 0f, offsetY: Float = 0f): String {
        val placement = logoCrop(source.width, source.height, 256f, 96f, zoom, offsetX, offsetY)
        val result = createBitmap(256, 96, Bitmap.Config.ARGB_8888)
        val transparentSource = removeConnectedBackground(source)
        Canvas(result).apply {
            drawColor(android.graphics.Color.TRANSPARENT)
            drawBitmap(transparentSource, null, RectF(placement.left, placement.top,
                placement.left + placement.width, placement.top + placement.height), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        if (transparentSource !== source) transparentSource.recycle()
        val output = ByteArrayOutputStream()
        result.compress(Bitmap.CompressFormat.PNG, 100, output)
        result.recycle()
        val data = PREFIX + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        require(data.length <= 240000) { "Das Logo ist zu detailreich. Bitte ein einfacheres Bild verwenden." }
        return data
    }
    fun read(resolver: ContentResolver, uri: Uri): String {
        val bytes = resolver.openInputStream(uri)?.use { it.readBytesLimited(10 * 1024 * 1024) } ?: error("Bild konnte nicht geöffnet werden.")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Bitte ein gültiges Bild auswählen." }
        val options = BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 256) }
        val bitmap = BitmapFactory.decodeByteArray(bytes,0,bytes.size,options) ?: error("Bild konnte nicht gelesen werden.")
        val scale = minOf(1.0, 256.0 / maxOf(bitmap.width,bitmap.height))
        val small = bitmap.scale( (bitmap.width*scale).toInt().coerceAtLeast(1), (bitmap.height*scale).toInt().coerceAtLeast(1), true)
        val output = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.PNG,100,it) }
        if (small !== bitmap) bitmap.recycle()
        small.recycle()
        val result = PREFIX + Base64.encodeToString(output.toByteArray(),Base64.NO_WRAP)
        require(result.length <= 240000) { "Das Logo ist zu detailreich. Bitte ein einfacheres Bild verwenden." }
        return result
    }
    fun decode(data: String): Bitmap? = runCatching {
        if (!data.startsWith(PREFIX) || data.length > 240000) return null
        val bytes = Base64.decode(data.removePrefix(PREFIX),Base64.DEFAULT)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
        if (bounds.outWidth !in 1..256 || bounds.outHeight !in 1..256) return null
        BitmapFactory.decodeByteArray(bytes,0,bytes.size)?.let { decoded ->
            removeConnectedBackground(decoded).also { if (it !== decoded) decoded.recycle() }
        }
    }.getOrNull()

    /**
     * Removes only a sufficiently uniform background connected to the image edge.
     * Enclosed light areas, such as counters inside letters, therefore stay intact.
     */
    internal fun removeConnectedBackground(source: Bitmap): Bitmap {
        val width = source.width
        val height = source.height
        if (width < 2 || height < 2) return source
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        val border = IntArray(width * 2 + (height - 2) * 2)
        var borderSize = 0
        fun addBorder(index: Int) { border[borderSize++] = index }
        for (x in 0 until width) { addBorder(x); addBorder((height - 1) * width + x) }
        for (y in 1 until height - 1) { addBorder(y * width); addBorder(y * width + width - 1) }

        val opaqueBorder = border.take(borderSize).filter { android.graphics.Color.alpha(pixels[it]) >= 220 }
        if (opaqueBorder.size < borderSize * 0.9f) return source // Existing transparency wins.
        val buckets = HashMap<Int, Int>()
        opaqueBorder.forEach { index ->
            val color = pixels[index]
            val key = (android.graphics.Color.red(color) shr 4 shl 8) or
                (android.graphics.Color.green(color) shr 4 shl 4) or
                (android.graphics.Color.blue(color) shr 4)
            buckets[key] = (buckets[key] ?: 0) + 1
        }
        val dominant = buckets.maxByOrNull { it.value }?.key ?: return source
        val roughRed = ((dominant shr 8) and 0xf) * 16 + 8
        val roughGreen = ((dominant shr 4) and 0xf) * 16 + 8
        val roughBlue = (dominant and 0xf) * 16 + 8
        fun distance(color: Int, red: Int, green: Int, blue: Int): Float {
            val dr = android.graphics.Color.red(color) - red
            val dg = android.graphics.Color.green(color) - green
            val db = android.graphics.Color.blue(color) - blue
            return sqrt((dr * dr + dg * dg + db * db).toFloat())
        }
        val sample = opaqueBorder.filter { distance(pixels[it], roughRed, roughGreen, roughBlue) <= 32f }
        if (sample.size < opaqueBorder.size * 0.55f) return source
        val red = sample.sumOf { android.graphics.Color.red(pixels[it]).toLong() }.div(sample.size).toInt()
        val green = sample.sumOf { android.graphics.Color.green(pixels[it]).toLong() }.div(sample.size).toInt()
        val blue = sample.sumOf { android.graphics.Color.blue(pixels[it]).toLong() }.div(sample.size).toInt()
        val foregroundPixels = pixels.count {
            android.graphics.Color.alpha(it) >= 32 && distance(it, red, green, blue) > 68f
        }
        if (foregroundPixels < maxOf(16, pixels.size / 200)) return source

        val visited = BooleanArray(pixels.size)
        val queue = IntArray(pixels.size)
        var head = 0
        var tail = 0
        fun enqueue(index: Int) {
            if (!visited[index] && distance(pixels[index], red, green, blue) <= 68f) {
                visited[index] = true
                queue[tail++] = index
            }
        }
        border.take(borderSize).forEach(::enqueue)
        while (head < tail) {
            val index = queue[head++]
            val x = index % width
            val y = index / width
            val color = pixels[index]
            val alphaFactor = ((distance(color, red, green, blue) - 10f) / 58f).coerceIn(0f, 1f)
            val alpha = (android.graphics.Color.alpha(color) * alphaFactor).toInt()
            pixels[index] = android.graphics.Color.argb(alpha, android.graphics.Color.red(color),
                android.graphics.Color.green(color), android.graphics.Color.blue(color))
            if (x > 0) enqueue(index - 1)
            if (x + 1 < width) enqueue(index + 1)
            if (y > 0) enqueue(index - width)
            if (y + 1 < height) enqueue(index + width)
        }
        if (tail == 0) return source
        return createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            it.setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }
    private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
        val output=ByteArrayOutputStream(); val buffer=ByteArray(8192)
        while (true) { val count=read(buffer); if(count<0) break; require(output.size()+count<=limit) { "Bitte ein Bild bis 10 MB auswählen." }; output.write(buffer,0,count) }
        return output.toByteArray()
    }
}
