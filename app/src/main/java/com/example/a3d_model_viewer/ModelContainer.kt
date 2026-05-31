package com.example.a3d_model_viewer

import android.annotation.SuppressLint
import android.view.Choreographer
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Skybox
import com.google.android.filament.utils.ModelViewer
import kotlinx.coroutines.delay
import java.nio.ByteBuffer
import kotlin.math.roundToInt

data class ModelInstance(
    val id: Int,
    val assetName: String,
    var x: Float,
    var y: Float,
    var width: Float,
    var height: Float,
    var isInteractMode: Boolean = false
)

@SuppressLint("ClickableViewAccessibility")
@Composable
fun ModelContainer(
    model: ModelInstance,
    onModelChange: (ModelInstance) -> Unit,
    onClose: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var modelViewer: ModelViewer? by remember { mutableStateOf(null) }
    val currentModel by rememberUpdatedState(model)
    val currentOnModelChange by rememberUpdatedState(onModelChange)

    Box(
        modifier = Modifier
            .offset { IntOffset(model.x.roundToInt(), model.y.roundToInt()) }
            .size(model.width.dp, model.height.dp)
            .border(
                width = if (model.isInteractMode) 3.dp else 1.dp,
                color = if (model.isInteractMode) Color(0xFFE91E63) else Color.Gray,
                shape = RoundedCornerShape(12.dp)
            )
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF5E5E5E))
    ) {
        // Native Filament 3D Viewer
        AndroidView(
            factory = { context ->
                SurfaceView(context).apply {
                    val viewer = ModelViewer(this)
                    modelViewer = viewer
                    val choreographer = Choreographer.getInstance()
                    val frameCallback = object : Choreographer.FrameCallback {
                        override fun doFrame(frameTimeNanos: Long) {
                            choreographer.postFrameCallback(this)
                            viewer.render(frameTimeNanos)
                        }
                    }
                    choreographer.postFrameCallback(frameCallback)

                    val engine = viewer.engine
                    val lightEntity = EntityManager.get().create()
                    LightManager.Builder(LightManager.Type.DIRECTIONAL)
                        .color(1f, 1f, 1f)
                        .intensity(110_000f)
                        .direction(0f, -1f, 0f)
                        .build(engine, lightEntity)
                    viewer.scene.addEntity(lightEntity)

                    val indirectLight = IndirectLight.Builder()
                        .intensity(30_000f)
                        .build(engine)
                    viewer.scene.indirectLight = indirectLight

                    viewer.scene.skybox = Skybox.Builder()
                        .color(0.369f, 0.369f, 0.369f, 1.0f)
                        .build(engine)
                }
            },
            update = { surfaceView ->
                //Touch toggled listener depending on mode
                if (model.isInteractMode) {
                    surfaceView.setOnTouchListener { view, event ->
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                        modelViewer?.onTouchEvent(event)
                        true
                    }
                } else {
                    surfaceView.setOnTouchListener(null)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (!model.isInteractMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, pan, zoom, rotation ->
                            val newWidth = (currentModel.width * zoom).coerceIn(140f, 1200f)
                            val newHeight = (currentModel.height * zoom).coerceIn(140f, 1200f)
                            val newX = currentModel.x + pan.x
                            val newY = currentModel.y + pan.y
                            currentOnModelChange(
                                currentModel.copy(
                                    x = newX,
                                    y = newY,
                                    width = newWidth,
                                    height = newHeight
                                )
                            )
                        }
                    }
                    .background(Color.Transparent)
            )
        }

        LaunchedEffect(modelViewer, model.assetName) {
            val viewer = modelViewer ?: return@LaunchedEffect
            isLoading = true
            try {
                val buffer = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val isLocalUri =
                        model.assetName.startsWith("content://") || model.assetName.startsWith("file://")

                    var size = 0
                    if (isLocalUri) {
                        val uri = model.assetName.toUri()
                        try {
                            context.contentResolver.query(
                                uri,
                                arrayOf(android.provider.OpenableColumns.SIZE),
                                null,
                                null,
                                null
                            )?.use { cursor ->
                                val sizeIndex =
                                    cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                                if (sizeIndex != -1 && cursor.moveToFirst()) {
                                    size = cursor.getLong(sizeIndex).toInt()
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    val inputStream = if (isLocalUri) {
                        context.contentResolver.openInputStream(model.assetName.toUri())
                    } else {
                        context.assets.open("models/${model.assetName}")
                    } ?: throw java.io.FileNotFoundException("Could not open model stream")

                    inputStream.use { stream ->
                        if (size <= 0) {
                            size = stream.available()
                        }

                        val byteBuffer = ByteBuffer.allocateDirect(size)

                        java.nio.channels.Channels.newChannel(stream).use { channel ->
                            var totalRead = 0
                            while (totalRead < size) {
                                val read = channel.read(byteBuffer)
                                if (read == -1) break
                                totalRead += read
                            }
                        }

                        byteBuffer.rewind()
                        byteBuffer
                    }
                }

                delay(100)
                viewer.loadModelGlb(buffer)
                viewer.transformToUnitCube()
                delay(800)

            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoading = false
            }
        }

        // Loading Indicator Overlay
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.7f))
            ) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // Action Buttons (Interact and Close)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(8.dp)
        ) {
            Button(
                onClick = {
                    onModelChange(model.copy(isInteractMode = !model.isInteractMode))
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (model.isInteractMode) Color(0xFFE91E63) else Color(
                        0xFF2196F3
                    )
                )
            ) {
                Text(if (model.isInteractMode) "Exit Interact" else "Interact")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF607D8B))
            ) {
                Text("Close")
            }
        }
    }
}
