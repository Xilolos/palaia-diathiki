package gr.bibles.oldtestament.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object BannerBitmapCache {
    private val cache = LruCache<String, ImageBitmap>(18)

    fun get(assetName: String): ImageBitmap? = synchronized(cache) { cache.get(assetName) }

    fun put(assetName: String, bmp: ImageBitmap) = synchronized(cache) { cache.put(assetName, bmp) }
}

@Composable
fun OrthodoxBannerImage(
    assetName: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(
        initialValue = BannerBitmapCache.get(assetName),
        key1 = assetName
    ) {
        val cached = BannerBitmapCache.get(assetName)
        if (cached != null) {
            value = cached
            return@produceState
        }
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("banners/$assetName").use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
        if (decoded != null) {
            BannerBitmapCache.put(assetName, decoded)
            value = decoded
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(horizontalBias = 0f, verticalBias = -0.32f),
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF3E2A20),
                        Color(0xFF6B4729),
                        Color(0xFF4A3122)
                    )
                )
            )
        )
    }
}
