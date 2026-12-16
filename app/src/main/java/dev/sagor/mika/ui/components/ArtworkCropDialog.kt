package dev.sagor.mika.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sagor.mika.media.ArtworkManager
import dev.sagor.mika.model.Song
import dev.sagor.mika.ui.icons.MikaIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Loads a software bitmap suitable for interactive square cropping from either a user-picked
 * [Uri] or the track's existing artwork.
 */
suspend fun loadBitmapForCrop(
    context: Context,
    song: Song,
    pickedUri: Uri?
): Bitmap? = withContext(Dispatchers.IO) {
    if (pickedUri != null) {
        val decoded = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(pickedUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return@runCatching null
            var sampleSize = 1
            while (srcW / sampleSize > 2048 || srcH / sampleSize > 2048) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(pickedUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }.getOrNull()
        if (decoded != null && !decoded.isRecycled && decoded.width > 0 && decoded.height > 0) {
            return@withContext decoded
        }
    }
    ArtworkManager.loadOriginalArtworkBitmap(context, song, maxSafeDimension = 1024)
}

/**
 * Interactive square artwork crop dialog supporting pinch-to-zoom and panning, exporting
 * a cropped JPEG (up to 1024x1024) into [Context.getCacheDir].
 */
@Composable
fun ArtworkCropDialog(
    bitmap: Bitmap,
    onConfirm: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    var zoom by remember(bitmap) { mutableFloatStateOf(1f) }
    var offsetX by remember(bitmap) { mutableFloatStateOf(0f) }
    var offsetY by remember(bitmap) { mutableFloatStateOf(0f) }
    var viewportPx by remember { mutableFloatStateOf(1f) }
    var isSaving by remember { mutableStateOf(false) }

    fun clampOffsets(targetZoom: Float, rawX: Float, rawY: Float, sidePx: Float): Pair<Float, Float> {
        val bmpW = bitmap.width.coerceAtLeast(1).toFloat()
        val bmpH = bitmap.height.coerceAtLeast(1).toFloat()
        val baseScale = maxOf(sidePx / bmpW, sidePx / bmpH)
        val totalScale = baseScale * targetZoom
        val maxX = ((bmpW * totalScale - sidePx) / 2f).coerceAtLeast(0f)
        val maxY = ((bmpH * totalScale - sidePx) / 2f).coerceAtLeast(0f)
        return rawX.coerceIn(-maxX, maxX) to rawY.coerceIn(-maxY, maxY)
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
                .testTag("artwork_crop_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = MikaIcons.Crop,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Crop Artwork",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(
                        enabled = !isSaving && (zoom != 1f || offsetX != 0f || offsetY != 0f),
                        onClick = {
                            zoom = 1f
                            offsetX = 0f
                            offsetY = 0f
                        },
                        modifier = Modifier.testTag("artwork_crop_reset")
                    ) {
                        Text("Reset", fontWeight = FontWeight.Bold)
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    val sidePx = with(LocalDensity.current) { minOf(maxWidth, maxHeight).toPx() }
                        .coerceAtLeast(1f)
                    viewportPx = sidePx

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .pointerInput(bitmap, sidePx) {
                                detectTransformGestures { _, pan, gestureZoom, _ ->
                                    val newZoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                                    val (clampedX, clampedY) = clampOffsets(
                                        targetZoom = newZoom,
                                        rawX = offsetX + pan.x,
                                        rawY = offsetY + pan.y,
                                        sidePx = sidePx
                                    )
                                    zoom = newZoom
                                    offsetX = clampedX
                                    offsetY = clampedY
                                }
                            }
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Artwork crop preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = offsetX
                                    translationY = offsetY
                                }
                        )

                        // Subtle rule-of-thirds overlay and frame border
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val gridColor = Color.White.copy(alpha = 0.42f)
                            val strokeW = 1.dp.toPx()
                            val thirdW = size.width / 3f
                            val thirdH = size.height / 3f
                            for (i in 1..2) {
                                drawLine(
                                    color = gridColor,
                                    start = Offset(thirdW * i, 0f),
                                    end = Offset(thirdW * i, size.height),
                                    strokeWidth = strokeW
                                )
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, thirdH * i),
                                    end = Offset(size.width, thirdH * i),
                                    strokeWidth = strokeW
                                )
                            }
                            val cornerLen = 20.dp.toPx()
                            val cornerStroke = 2.5.dp.toPx()
                            val cornerColor = Color.White.copy(alpha = 0.9f)
                            // Top-left
                            drawLine(cornerColor, Offset(0f, cornerStroke / 2f), Offset(cornerLen, cornerStroke / 2f), cornerStroke)
                            drawLine(cornerColor, Offset(cornerStroke / 2f, 0f), Offset(cornerStroke / 2f, cornerLen), cornerStroke)
                            // Top-right
                            drawLine(cornerColor, Offset(size.width - cornerLen, cornerStroke / 2f), Offset(size.width, cornerStroke / 2f), cornerStroke)
                            drawLine(cornerColor, Offset(size.width - cornerStroke / 2f, 0f), Offset(size.width - cornerStroke / 2f, cornerLen), cornerStroke)
                            // Bottom-left
                            drawLine(cornerColor, Offset(0f, size.height - cornerStroke / 2f), Offset(cornerLen, size.height - cornerStroke / 2f), cornerStroke)
                            drawLine(cornerColor, Offset(cornerStroke / 2f, size.height - cornerLen), Offset(cornerStroke / 2f, size.height), cornerStroke)
                            // Bottom-right
                            drawLine(cornerColor, Offset(size.width - cornerLen, size.height - cornerStroke / 2f), Offset(size.width, size.height - cornerStroke / 2f), cornerStroke)
                            drawLine(cornerColor, Offset(size.width - cornerStroke / 2f, size.height - cornerLen), Offset(size.width - cornerStroke / 2f, size.height), cornerStroke)
                        }
                    }
                }

                Text(
                    text = "Pinch to zoom and drag to adjust the square cover.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        enabled = !isSaving,
                        onClick = onDismiss,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("artwork_crop_cancel")
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        enabled = !isSaving,
                        onClick = {
                            isSaving = true
                            val capturedZoom = zoom
                            val capturedX = offsetX
                            val capturedY = offsetY
                            val capturedSide = viewportPx
                            scope.launch {
                                val outUri = withContext(Dispatchers.IO) {
                                    cropAndSaveToCache(
                                        context = context,
                                        bitmap = bitmap,
                                        zoom = capturedZoom,
                                        offsetX = capturedX,
                                        offsetY = capturedY,
                                        viewportSidePx = capturedSide
                                    )
                                }
                                isSaving = false
                                if (outUri != null) {
                                    onConfirm(outUri)
                                } else {
                                    onDismiss()
                                }
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("artwork_crop_apply")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        } else {
                            Icon(MikaIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Apply", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun cropAndSaveToCache(
    context: Context,
    bitmap: Bitmap,
    zoom: Float,
    offsetX: Float,
    offsetY: Float,
    viewportSidePx: Float
): Uri? = runCatching {
    if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return@runCatching null
    val bmpW = bitmap.width
    val bmpH = bitmap.height
    val side = viewportSidePx.coerceAtLeast(1f)
    val baseScale = maxOf(side / bmpW.toFloat(), side / bmpH.toFloat())
    val totalScale = (baseScale * zoom.coerceIn(1f, 5f)).coerceAtLeast(0.0001f)

    val srcSize = (side / totalScale).roundToInt().coerceIn(1, minOf(bmpW, bmpH))
    val rawLeft = ((-(side / 2f + offsetX) / totalScale) + bmpW / 2f).roundToInt()
    val rawTop = ((-(side / 2f + offsetY) / totalScale) + bmpH / 2f).roundToInt()
    val left = rawLeft.coerceIn(0, (bmpW - srcSize).coerceAtLeast(0))
    val top = rawTop.coerceIn(0, (bmpH - srcSize).coerceAtLeast(0))

    val cropped = Bitmap.createBitmap(bitmap, left, top, srcSize, srcSize)
    val output = if (srcSize > 1024) {
        val scaled = Bitmap.createScaledBitmap(cropped, 1024, 1024, true)
        if (scaled !== cropped && !cropped.isRecycled) cropped.recycle()
        scaled
    } else {
        cropped
    }
    try {
        val outFile = File(dev.sagor.mika.cache.CacheStorage.tempDir(context), "cropped_art_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { stream ->
            output.compress(Bitmap.CompressFormat.JPEG, 92, stream)
            stream.flush()
        }
        if (outFile.isFile && outFile.length() > 0L) Uri.fromFile(outFile) else null
    } finally {
        if (output !== bitmap && !output.isRecycled) output.recycle()
    }
}.getOrNull()
