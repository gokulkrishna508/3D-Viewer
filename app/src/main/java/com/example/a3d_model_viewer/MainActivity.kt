package com.example.a3d_model_viewer

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.a3d_model_viewer.ui.theme.AppDarkBg
import com.example.a3d_model_viewer.ui.theme.ChipBg
import com.example.a3d_model_viewer.ui.theme.ChipSelectedBg
import com.example.a3d_model_viewer.ui.theme.SearchBarBg
import com.example.a3d_model_viewer.ui.theme._3D_Model_ViewerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.google.android.filament.utils.Utils.init()
        
        enableEdgeToEdge()
        setContent {
            _3D_Model_ViewerTheme {
                AppScreen()
            }
        }
    }
}

@Composable
fun AppScreen(viewModel: MainViewModel = viewModel()) {
    val modelInstances by viewModel.modelInstances.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val filteredAvailableModels by viewModel.filteredAvailableModels.collectAsState()
    val canvasScale by viewModel.canvasScale.collectAsState()
    val isScrollLocked by viewModel.isScrollLocked.collectAsState()

    val categories = listOf("All", "Free", "Premium", "Architecture", "Vehicles", "Local")
    val context = LocalContext.current
    val density = LocalDensity.current.density

    // Activity Result Launcher to pick .glb models locally from device
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: android.net.Uri? ->
        if (uri == null) {
            Toast.makeText(context, "No model file was selected.", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }

        var fileName = ""
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1 && cursor.moveToFirst()) {
                    fileName = cursor.getString(nameIndex)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (fileName.isEmpty()) {
            fileName = uri.path?.substringAfterLast('/') ?: ""
        }

        if (!fileName.endsWith(".glb", ignoreCase = true)) {
            Toast.makeText(context, "Only supported file format is .glb", Toast.LENGTH_LONG).show()
        } else {
            // Request persistable read permission so the file can be loaded again across app launches
            try {
                val takeFlags: Int = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, takeFlags)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            val displayName = fileName.removeSuffix(".glb").removeSuffix(".GLB")
            viewModel.addCustomLocalModel(uri.toString(), displayName, density)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = AppDarkBg
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppDarkBg)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CubeIcon()
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "3D Model View",
                        color = Color(0xFFC5CAE9),
                        style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                }

                // Add Model
                Button(
                    onClick = { filePickerLauncher.launch("*/*") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFC5CAE9),
                        contentColor = Color(0xFF1E2A4A)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "+",
                            color = Color(0xFF1E2A4A),
                            fontSize = 20.sp,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "Add",
                                color = Color(0xFF1E2A4A),
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                lineHeight = 12.sp
                            )
                            Text(
                                text = "Model",
                                color = Color(0xFF1E2A4A),
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                lineHeight = 12.sp
                            )
                        }
                    }
                }
            }

            // Search
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppDarkBg)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                TextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(28.dp)),
                    placeholder = { Text("Search 3D assets...", color = Color.Gray) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = SearchBarBg,
                        unfocusedContainerColor = SearchBarBg,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    categories.forEach { category ->
                        CategoryChip(
                            text = category,
                            isSelected = selectedCategory == category,
                            onClick = { viewModel.setSelectedCategory(category) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    if (filteredAvailableModels.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching 3D assets found",
                                color = Color.Gray,
                                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        filteredAvailableModels.forEach { availableModel ->
                            Box(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .width(135.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ChipBg)
                                    .clickable {
                                        viewModel.addModel(availableModel.assetName, density)
                                    }
                                    .padding(12.dp)
                            ) {
                                Column {
                                    Text(
                                        text = availableModel.displayName,
                                        color = Color.White,
                                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = availableModel.categories.joinToString(", "),
                                        color = Color.Gray,
                                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "+ Tap to Add",
                                        color = Color(0xFF2196F3),
                                        style = androidx.compose.material3.MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Scrollable viewport
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(rememberScrollState(), enabled = !isScrollLocked)
                        .verticalScroll(rememberScrollState(), enabled = !isScrollLocked)
                ) {
                    Box(
                        modifier = Modifier
                            .size(3000.dp, 3000.dp)
                            .graphicsLayer(
                                scaleX = canvasScale,
                                scaleY = canvasScale,
                                transformOrigin = TransformOrigin(0f, 0f) // Anchored at top-left
                            )
                    ) {
                        modelInstances.forEach { model ->
                            androidx.compose.runtime.key(model.id) {
                                ModelContainer(
                                    model = model,
                                    onModelChange = { updatedModel ->
                                        viewModel.updateModel(updatedModel)
                                    },
                                    onClose = {
                                        viewModel.removeModel(model.id)
                                    }
                                )
                            }
                        }
                    }
                }

                //Lock Switch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                        .background(Color(0xFF1E1E1E))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Scroll Lock State Indicator",
                        tint = if (isScrollLocked) Color(0xFFE91E63) else Color.Gray,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = !isScrollLocked,
                        onCheckedChange = { isScrollEnabled ->
                            viewModel.setScrollLocked(!isScrollEnabled)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF2196F3),
                            uncheckedThumbColor = Color.LightGray,
                            uncheckedTrackColor = Color.Gray
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .padding(end = 8.dp)
            .clip(RoundedCornerShape(50))
            .background(if (isSelected) ChipSelectedBg else ChipBg)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun CubeIcon(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        
        val p0 = androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.1f)  // Top center
        val p1 = androidx.compose.ui.geometry.Offset(w * 0.9f, h * 0.3f)  // Top right
        val p2 = androidx.compose.ui.geometry.Offset(w * 0.9f, h * 0.7f)  // Bottom right
        val p3 = androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.9f)  // Bottom center
        val p4 = androidx.compose.ui.geometry.Offset(w * 0.1f, h * 0.7f)  // Bottom left
        val p5 = androidx.compose.ui.geometry.Offset(w * 0.1f, h * 0.3f)  // Top left
        val pCenter = androidx.compose.ui.geometry.Offset(w * 0.5f, h * 0.5f) // Center vertex
        
        val color = Color(0xFFC5CAE9)
        val strokeWidth = 2.dp.toPx()
        
        drawLine(color, p0, p1, strokeWidth)
        drawLine(color, p1, p2, strokeWidth)
        drawLine(color, p2, p3, strokeWidth)
        drawLine(color, p3, p4, strokeWidth)
        drawLine(color, p4, p5, strokeWidth)
        drawLine(color, p5, p0, strokeWidth)
        
        drawLine(color, pCenter, p0, strokeWidth)
        drawLine(color, pCenter, p2, strokeWidth)
        drawLine(color, pCenter, p4, strokeWidth)
    }
}