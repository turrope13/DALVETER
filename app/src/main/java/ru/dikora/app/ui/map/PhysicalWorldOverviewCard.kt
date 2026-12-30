package ru.dikora.app.ui.map

import android.content.Context
import android.content.res.AssetManager
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ru.dikora.app.ui.theme.DalveterEditorialCard
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS

private const val WORLD_ASSET = "map/world-overview/general-world-110m-v1.mbtiles"

/** Android may expose an app-private cache through a system-owned ancestor alias.
 * Resolve that trusted Context boundary without accepting a substituted cache leaf.
 */
private fun trustedWorldCacheDirectory(dataDir: File, cacheDir: File): File {
    require(dataDir.isAbsolute && cacheDir.isAbsolute)
    require(cacheDir.name == "cache" && cacheDir.parentFile == dataDir)
    require(dataDir.toPath() == dataDir.toPath().normalize() && cacheDir.toPath() == cacheDir.toPath().normalize())
    require(Files.isDirectory(dataDir.toPath(), NOFOLLOW_LINKS) && !Files.isSymbolicLink(dataDir.toPath()))
    require(Files.isDirectory(cacheDir.toPath(), NOFOLLOW_LINKS) && !Files.isSymbolicLink(cacheDir.toPath()))
    val canonicalData = dataDir.canonicalFile
    val canonicalCache = cacheDir.canonicalFile
    require(canonicalCache == File(canonicalData, "cache"))
    require(Files.isDirectory(canonicalCache.toPath(), NOFOLLOW_LINKS) && !Files.isSymbolicLink(canonicalCache.toPath()))
    return canonicalCache
}

/** Fixed single image, not a map provider; no input coordinates, network, or raw database handles. */
private suspend fun loadPhysicalWorldImage(context: Context): ImageBitmap = withContext(Dispatchers.IO) {
    var stage = "trusted-cache"
    var alias: Boolean? = null
    try {
        val rawCache = context.cacheDir
        alias = rawCache.absoluteFile != rawCache.canonicalFile
        val cache = trustedWorldCacheDirectory(context.dataDir, rawCache)
        Log.i("DVWorldOverview", "cacheAlias=$alias")
        stage = "pinned-session"
        val bytes = PinnedOverviewStore(
            cache,
            { context.assets.open(WORLD_ASSET, AssetManager.ACCESS_STREAMING) },
            PinnedOverviewEdition.PHYSICAL_110M_CANDIDATE,
        ).withSession { session ->
            // The entire world, at its coarsest overview level. No detail or navigation support.
            session.readTile(OnlineTileCoordinates(0, 0, 0))
        }
        // No publication (nor decoding) until the scoped database has closed and its
        // owned files have been verified and cleaned. Cancellation is not a failure state.
        currentCoroutineContext().ensureActive()
        stage = "decode"
        val image = decodeRasterTile(bytes).asImageBitmap()
        Log.i("DVWorldOverview", "loaded cacheAlias=$alias")
        image
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        // Fixed diagnostic fields only. Never log the exception message or a filesystem path.
        Log.w("DVWorldOverview", "failed stage=$stage cacheAlias=$alias class=${error.javaClass.simpleName}")
        throw error
    }
}

/** Optional physical world illustration, independent from the existing starter and map engine. */
@Composable
internal fun PhysicalWorldOverviewCard() {
    var expanded by remember { mutableStateOf(false) }
    DalveterEditorialCard(elevated = true) {
        if (!expanded) {
            TextButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .testTag("v113-world-preview-open"),
            ) {
                Text("Обзор мира", fontWeight = FontWeight.Bold)
            }
        } else {
            PhysicalWorldOverviewContent(onClose = { expanded = false })
        }
    }
}

@Composable
private fun PhysicalWorldOverviewContent(onClose: () -> Unit) {
    val context = LocalContext.current.applicationContext
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }

    LaunchedEffect(context, attempt) {
        image = null
        failed = false
        try {
            val result = loadPhysicalWorldImage(context)
            currentCoroutineContext().ensureActive()
            image = result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            currentCoroutineContext().ensureActive()
            failed = true
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Обзор мира · не для навигации",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "Только суша и крупные озёра. Без названий, дорог, троп, маршрутов и границ.",
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            "Natural Earth · общественное достояние · обзор 1:110 млн",
            style = MaterialTheme.typography.labelMedium,
        )
        image?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = "Общий физический обзор мира",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                    .testTag("v113-world-preview-image"),
            )
        } ?: if (failed) {
            Text(
                "Обзор мира недоступен. Обычная карта остаётся доступной.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("v113-world-preview-error"),
            )
            TextButton(
                onClick = { failed = false; attempt++ },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .testTag("v113-world-preview-retry"),
            ) { Text("Повторить") }
        } else {
            Text("Открываем обзор…", style = MaterialTheme.typography.bodyMedium)
        }
        TextButton(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .testTag("v113-world-preview-close"),
        ) { Text("Закрыть обзор") }
    }
}
