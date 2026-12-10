package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.model.PlantCatalog
import com.example.data.model.PotEntity
import com.example.data.model.PotLifecycleStage
import com.example.data.model.TreatmentEntity
import com.example.ui.theme.ForestPrimary
import com.example.ui.theme.StatusDueRed
import com.example.ui.theme.StatusHealthyGreen
import com.example.ui.theme.StatusWarningYellow
import com.example.viewmodel.AiDiagnosticUiState
import com.example.viewmodel.FloorPlanUiState
import kotlinx.coroutines.launch

private enum class AiHealthTab(val label: String) {
    SCAN("Leaf Scan"),
    REPORTS("Reports")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiHealthAndReportsScreen(
    floorPlanState: FloorPlanUiState,
    aiState: AiDiagnosticUiState,
    onAnalyzeLeaf: (Bitmap, String?) -> Unit,
    onResetAi: () -> Unit,
    onApplyRecommendedTreatment: (PotEntity, TreatmentEntity, Long, String, String) -> Unit,
    onExportPdf: suspend () -> Uri,
    onExportCsv: suspend () -> Uri,
    onShowMessage: (String) -> Unit,
    hasUpdateAvailable: Boolean = false,
    onOpenAppUpdates: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTabIndex by remember { mutableIntStateOf(0) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraOpen by remember { mutableStateOf(false) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedSpeciesName by remember { mutableStateOf<String?>(null) }
    var speciesMenuExpanded by remember { mutableStateOf(false) }
    var showApplyToPotDialog by remember { mutableStateOf<TreatmentEntity?>(null) }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) cameraOpen = true
        else onShowMessage("Camera permission denied. You can still pick a leaf photo from gallery.")
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val src = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    @Suppress("DEPRECATION")
                    android.provider.MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                capturedBitmap = bmp
                cameraOpen = false
                onAnalyzeLeaf(bmp, selectedSpeciesName)
            }.onFailure {
                onShowMessage("Could not load selected image: ${it.localizedMessage}")
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize().testTag("ai_health_reports_screen")
    ) {
        // Minimal Header
        item {
            Column {
                Text("AI Plant Health", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Scan a leaf or export care logs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Clean 2-Segment Switcher
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(4.dp)
                ) {
                    AiHealthTab.entries.forEachIndexed { idx, tab ->
                        val selected = activeTabIndex == idx
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { activeTabIndex = idx }
                                .testTag("ai_tab_${tab.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (AiHealthTab.entries[activeTabIndex] == AiHealthTab.SCAN) {
            // Focused Leaf Scanner Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        // Optional plant dropdown
                        ExposedDropdownMenuBox(
                            expanded = speciesMenuExpanded,
                            onExpandedChange = { speciesMenuExpanded = !speciesMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedSpeciesName ?: "Auto-Detect Plant",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Plant (Optional)") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = speciesMenuExpanded) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = speciesMenuExpanded,
                                onDismissRequest = { speciesMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Auto-Detect Plant") },
                                    onClick = {
                                        selectedSpeciesName = null
                                        speciesMenuExpanded = false
                                    }
                                )
                                PlantCatalog.species.forEach { sp ->
                                    DropdownMenuItem(
                                        text = { Text(sp.commonName) },
                                        onClick = {
                                            selectedSpeciesName = sp.commonName
                                            speciesMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        if (cameraOpen && hasCameraPermission) {
                            CameraXLeafScannerView(
                                onPhotoCaptured = { bmp ->
                                    capturedBitmap = bmp
                                    cameraOpen = false
                                    onAnalyzeLeaf(bmp, selectedSpeciesName)
                                },
                                onError = { msg -> onShowMessage(msg) },
                                onCancel = { cameraOpen = false }
                            )
                        } else {
                            val bmp = capturedBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Scanned leaf photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            } else if (aiState is AiDiagnosticUiState.Idle) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(20.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.MedicalServices,
                                            contentDescription = null,
                                            tint = ForestPrimary,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Text(
                                            text = "Snap or pick a close-up leaf photo",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Detects spots, yellowing, curling, or pests.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = {
                                        if (hasCameraPermission) {
                                            cameraOpen = true
                                        } else {
                                            cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("open_camera_scanner_btn")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Scan Leaf")
                                }

                                FilledTonalButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("pick_leaf_photo_btn")
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Pick Photo")
                                }
                            }
                        }
                    }
                }
            }

            // Concise Diagnostic Result Card
            when (aiState) {
                is AiDiagnosticUiState.Idle -> Unit
                is AiDiagnosticUiState.Analyzing -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxWidth().padding(20.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                                Spacer(Modifier.width(12.dp))
                                Text("Analyzing leaf health...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                is AiDiagnosticUiState.Error -> {
                    item {
                        Surface(
                            color = StatusDueRed.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Could not analyze leaf", style = MaterialTheme.typography.titleMedium, color = StatusDueRed)
                                Text(aiState.message, style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(onClick = {
                                    val bmp = capturedBitmap
                                    if (bmp != null) onAnalyzeLeaf(bmp, selectedSpeciesName) else onResetAi()
                                }) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
                is AiDiagnosticUiState.Success -> {
                    item {
                        val d = aiState.diagnosis
                        val sevColor = when (d.severity) {
                            "Healthy" -> StatusHealthyGreen
                            "Mild" -> StatusWarningYellow
                            "Moderate" -> Color(0xFFD97220)
                            else -> StatusDueRed
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = sevColor.copy(alpha = 0.10f)),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("leaf_diagnosis_result_card")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                if (d.isSamplePreview) {
                                    Surface(
                                        color = StatusWarningYellow.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Info,
                                                contentDescription = null,
                                                tint = StatusWarningYellow,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "AI leaf diagnostics require Firebase. Showing a sample preview.",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                if (d.detectedPlantName.isNotBlank()) {
                                    Surface(
                                        color = ForestPrimary.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "Detected Plant: ${d.detectedPlantName}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = ForestPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = d.conditionName,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Surface(color = sevColor, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = "${d.severity} • ${d.confidencePercent}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                // Problem Detail Section (always visible immediately)
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = "Problem Detail",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = sevColor
                                        )
                                        if (d.likelyCause.isNotBlank()) {
                                            Text(
                                                text = d.likelyCause,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                        if (d.symptomsObserved.isNotEmpty()) {
                                            Text(
                                                text = "Visible Symptoms",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            d.symptomsObserved.forEach { sym ->
                                                Text("• $sym", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }

                                // How to Fix Section (always visible immediately)
                                val matchedTreatment = floorPlanState.treatments.firstOrNull { it.id == d.matchedTreatmentId }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Text(
                                            text = "How to Fix",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = ForestPrimary
                                        )
                                        Text(
                                            text = "Recommended Treatment: ${d.recommendedTreatmentName}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = ForestPrimary
                                        )
                                        if (d.actionSteps.isNotEmpty()) {
                                            d.actionSteps.forEachIndexed { idx, step ->
                                                Text(
                                                    text = "${idx + 1}. $step",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                        if (d.preventiveTip.isNotBlank()) {
                                            Text(
                                                text = "Prevention: ${d.preventiveTip}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (matchedTreatment != null) {
                                            Button(
                                                onClick = { showApplyToPotDialog = matchedTreatment },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                            ) {
                                                Text("Apply to a Pot")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Reports Tab: Clean Summary + PDF / CSV Exports
            item {
                val plantedCount = floorPlanState.allPots.count { it.stage == PotLifecycleStage.PLANTED }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ReportStatCard("${floorPlanState.allPots.size}", "Total Pots", Modifier.weight(1f))
                    ReportStatCard("$plantedCount", "Planted", Modifier.weight(1f))
                    ReportStatCard("${floorPlanState.logs.size}", "Logs", Modifier.weight(1f))
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth().testTag("export_reports_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Export Garden Data", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Share printable summary or spreadsheet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    runCatching { onExportPdf() }
                                        .onSuccess { uri ->
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/pdf"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                putExtra(Intent.EXTRA_SUBJECT, "RayFlora Report (PDF)")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share or Save PDF Report"))
                                            onShowMessage("PDF Garden Report generated!")
                                        }
                                        .onFailure {
                                            onShowMessage("PDF export failed: ${it.localizedMessage}")
                                        }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("export_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Export PDF Report")
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    runCatching { onExportCsv() }
                                        .onSuccess { uri ->
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/csv"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                putExtra(Intent.EXTRA_SUBJECT, "RayFlora Logs (CSV)")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share or Save CSV Logs"))
                                            onShowMessage("CSV Logs exported!")
                                        }
                                        .onFailure {
                                            onShowMessage("CSV export failed: ${it.localizedMessage}")
                                        }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).testTag("export_csv_btn")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Export CSV Logs")
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth().testTag("app_about_updates_card")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("RayFlora App & GitHub Updates", style = MaterialTheme.typography.titleMedium)
                                val autoStateLabel = if (floorPlanState.preferences.autoUpdateEnabled) {
                                    if (floorPlanState.preferences.autoDownloadUpdates) "Auto-push & APK download ON"
                                    else "Auto-push alerts ON"
                                } else {
                                    "Manual check"
                                }
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • $autoStateLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = onOpenAppUpdates,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("settings_check_updates_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (hasUpdateAvailable) "New Update Ready — View & Download" else "Check for Updates")
                        }
                    }
                }
            }
        }
    }

    val treatmentToApply = showApplyToPotDialog
    if (treatmentToApply != null) {
        val plantedPots = floorPlanState.allPots.filter { it.stage == PotLifecycleStage.PLANTED }
        AlertDialog(
            onDismissRequest = { showApplyToPotDialog = null },
            title = { Text("Apply ${treatmentToApply.name}") },
            text = {
                if (plantedPots.isEmpty()) {
                    Text("No planted pots available on the floor plan.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Select the pot you scanned:", style = MaterialTheme.typography.bodyMedium)
                        plantedPots.forEach { pot ->
                            FilledTonalButton(
                                onClick = {
                                    onApplyRecommendedTreatment(
                                        pot,
                                        treatmentToApply,
                                        System.currentTimeMillis(),
                                        treatmentToApply.dosageGuide,
                                        "Applied from AI Plant Health Diagnostic"
                                    )
                                    showApplyToPotDialog = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${pot.label} (${pot.roomName})")
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showApplyToPotDialog = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ReportStatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 8.dp)
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = ForestPrimary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CameraXLeafScannerView(
    onPhotoCaptured: (Bitmap) -> Unit,
    onError: (String) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember { ImageCapture.Builder().build() }
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        cameraProviderFuture.addListener({
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            }.onFailure {
                onError("Camera unavailable on this device: ${it.localizedMessage}")
            }
        }, executor)

        onDispose {
            runCatching { cameraProviderFuture.get().unbindAll() }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black)
        ) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text("Cancel")
            }
            Button(
                onClick = {
                    val executor = ContextCompat.getMainExecutor(context)
                    imageCapture.takePicture(
                        executor,
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val buffer = image.planes[0].buffer
                                val bytes = ByteArray(buffer.remaining())
                                buffer.get(bytes)
                                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                image.close()
                                if (bmp != null) onPhotoCaptured(bmp)
                                else onError("Failed to decode captured frame.")
                            }

                            override fun onError(exception: ImageCaptureException) {
                                onError("Capture failed: ${exception.localizedMessage}")
                            }
                        }
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Capture & Analyze")
            }
        }
    }
}
