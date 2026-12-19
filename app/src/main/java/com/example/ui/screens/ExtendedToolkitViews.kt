package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ToolkitTool
import com.example.ui.PdfUiState
import com.example.ui.PosterUiState
import com.example.ui.PvcUiState
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOnContainer
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseOnContainer
import com.example.utils.ImageProcessor
import com.example.utils.PosterTheme
import kotlin.math.roundToInt

@Composable
fun PdfToolkitView(
    state: PdfUiState,
    onBackHome: () -> Unit,
    onMergePdfs: (List<Uri>) -> Unit,
    onSplitPdf: (Uri, Int, Int) -> Unit,
    onCompressPdf: (Uri, Int) -> Unit,
    onRotateReorderPdf: (Uri, Int, Boolean) -> Unit,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit
) {
    BackHandler(onBack = onBackHome)

    var targetKb by remember { mutableIntStateOf(200) }
    var fromPage by remember { mutableStateOf("1") }
    var toPage by remember { mutableStateOf("1") }
    var rotation by remember { mutableIntStateOf(90) }
    var reverseOrder by remember { mutableStateOf(false) }

    val multiPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.size >= 2) onMergePdfs(uris)
    }

    var pendingAction by remember { mutableStateOf("compress") }
    val singlePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            when (pendingAction) {
                "split" -> onSplitPdf(uri, fromPage.toIntOrNull() ?: 1, toPage.toIntOrNull() ?: 1)
                "compress" -> onCompressPdf(uri, targetKb)
                "rotate" -> onRotateReorderPdf(uri, rotation, reverseOrder)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "PDF Toolkit (100% Local)",
                subtitle = "Merge, split, compress & rotate PDFs privately on device"
            )
        }

        // Merge PDFs Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.MergeType, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Merge Multiple PDFs", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Combine marksheets, Aadhaar, and income certs into a single PDF.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { multiPdfLauncher.launch(arrayOf("application/pdf")) },
                        enabled = !state.isProcessing,
                        modifier = Modifier.fillMaxWidth().testTag("pdf_merge_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Select 2+ PDFs to Merge")
                    }
                }
            }
        }

        // Compress PDF to Target KB
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Compress, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Compress PDF to Target KB", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Target Limit", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "$targetKb KB",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = targetKb.toFloat(),
                        onValueChange = { targetKb = it.roundToInt() },
                        valueRange = 80f..1000f
                    )
                    Button(
                        onClick = {
                            pendingAction = "compress"
                            singlePdfLauncher.launch(arrayOf("application/pdf"))
                        },
                        enabled = !state.isProcessing,
                        modifier = Modifier.fillMaxWidth().testTag("pdf_compress_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Pick PDF & Compress to ≤${targetKb}KB")
                    }
                }
            }
        }

        // Split PDF Page Range
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CallSplit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Split / Extract Pages", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = fromPage,
                            onValueChange = { fromPage = it.filter(Char::isDigit) },
                            modifier = Modifier.weight(1f),
                            label = { Text("From Page") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = toPage,
                            onValueChange = { toPage = it.filter(Char::isDigit) },
                            modifier = Modifier.weight(1f),
                            label = { Text("To Page") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            pendingAction = "split"
                            singlePdfLauncher.launch(arrayOf("application/pdf"))
                        },
                        enabled = !state.isProcessing,
                        modifier = Modifier.fillMaxWidth().testTag("pdf_split_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Pick PDF & Extract Pages")
                    }
                }
            }
        }

        // Rotate / Reorder PDF
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Rotate & Reverse Page Order", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(90, 180, 270, 0).forEach { deg ->
                            FilterChip(
                                selected = rotation == deg,
                                onClick = { rotation = deg },
                                label = { Text("${deg}°") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reverse Page Order", style = MaterialTheme.typography.labelLarge)
                        Switch(checked = reverseOrder, onCheckedChange = { reverseOrder = it })
                    }
                    OutlinedButton(
                        onClick = {
                            pendingAction = "rotate"
                            singlePdfLauncher.launch(arrayOf("application/pdf"))
                        },
                        enabled = !state.isProcessing,
                        modifier = Modifier.fillMaxWidth().testTag("pdf_rotate_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Pick PDF & Apply Rotation / Order")
                    }
                }
            }
        }

        if (state.isProcessing) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(state.statusMessage ?: "Processing locally…", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        state.errorMessage?.let { err ->
            item {
                Surface(shape = RoundedCornerShape(12.dp), color = RoseContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(err, modifier = Modifier.padding(12.dp), color = RoseOnContainer, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        state.lastResult?.let { pdf ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = EmeraldContainer.copy(alpha = 0.7f)),
                    border = BorderStroke(1.dp, EmeraldOnContainer.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ready: ${pdf.fileName}", style = MaterialTheme.typography.titleMedium, color = EmeraldOnContainer)
                        Text(
                            "${pdf.pageCount} pages • ${ImageProcessor.formatKb(pdf.bytes.size.toLong())}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = EmeraldOnContainer
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onSavePdf, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save PDF")
                            }
                            OutlinedButton(onClick = onSharePdf, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
fun PvcCardLayoutView(
    state: PvcUiState,
    onBackHome: () -> Unit,
    onPickSide: (Boolean, Uri) -> Unit,
    onUpdateOptions: (String?, Int?, Boolean?) -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit
) {
    BackHandler(onBack = onBackHome)
    var pickFront by remember { mutableStateOf(true) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickSide(pickFront, uri)
    }
    val previewBmp = remember(state.previewResult) { state.previewResult?.previewBitmap?.asImageBitmap() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "PVC / ID Card Print Layout",
                subtitle = "Exact CR80 (85.6×54mm) Front + Back on A4 300 DPI"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Aadhaar Card", "Voter ID", "PAN Card", "e-Shram Card").forEach { label ->
                    FilterChip(
                        selected = state.cardTypeLabel == label,
                        onClick = { onUpdateOptions(label, null, null) },
                        label = { Text(label) }
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        pickFront = true
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).testTag("pvc_front_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.frontImage == null) "Upload Front" else "Change Front")
                }
                OutlinedButton(
                    onClick = {
                        pickFront = false
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).testTag("pvc_back_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (state.backImage == null) "Upload Back" else "Change Back")
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Sets per A4 Sheet", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1, 2, 3, 4).forEach { count ->
                                FilterChip(
                                    selected = state.copies == count,
                                    onClick = { onUpdateOptions(null, count, null) },
                                    label = { Text("$count") }
                                )
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Add Scissor Cut Marks", style = MaterialTheme.typography.labelLarge)
                        Switch(
                            checked = state.addCutMarks,
                            onCheckedChange = { onUpdateOptions(null, null, it) }
                        )
                    }
                }
            }
        }

        if (previewBmp != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("A4 Print Preview", style = MaterialTheme.typography.titleMedium)
                            StatusPill("2480×3508 px", EmeraldContainer, EmeraldOnContainer)
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(0.76f).aspectRatio(2480f / 3508f),
                            shadowElevation = 4.dp,
                            color = Color.White,
                            border = BorderStroke(1.dp, Color.LightGray)
                        ) {
                            Image(
                                bitmap = previewBmp,
                                contentDescription = "A4 PVC layout preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onDownload,
                    enabled = (state.frontImage != null || state.backImage != null) && !state.isProcessing,
                    modifier = Modifier.weight(1.3f).height(50.dp).testTag("pvc_download_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download A4 JPG")
                }
                OutlinedButton(
                    onClick = onShare,
                    enabled = (state.frontImage != null || state.backImage != null) && !state.isProcessing,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
fun PosterGeneratorView(
    state: PosterUiState,
    shopName: String,
    onBackHome: () -> Unit,
    onUpdateFields: (String?, String?, String?, String?, PosterTheme?, Boolean?) -> Unit,
    onPickLogo: (Uri) -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit
) {
    BackHandler(onBack = onBackHome)
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickLogo(uri)
    }
    val previewBmp = remember(state.previewResult) { state.previewResult?.previewBitmap?.asImageBitmap() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "WhatsApp Status & Shop Poster",
                subtitle = "Auto-filled with \"$shopName\" branding from your profile"
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.headline,
                        onValueChange = { onUpdateFields(it, null, null, null, null, null) },
                        modifier = Modifier.fillMaxWidth().testTag("poster_headline_input"),
                        label = { Text("Headline (Exam / Offer)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = state.subheadline,
                        onValueChange = { onUpdateFields(null, it, null, null, null, null) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Subtitle / Services") },
                        singleLine = true
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = state.lastDateLine,
                            onValueChange = { onUpdateFields(null, null, null, it, null, null) },
                            modifier = Modifier.weight(1f),
                            label = { Text("Last Date") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = state.feeLine,
                            onValueChange = { onUpdateFields(null, null, it, null, null, null) },
                            modifier = Modifier.weight(1f),
                            label = { Text("Fee Info") },
                            singleLine = true
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PosterTheme.entries.forEach { t ->
                            FilterChip(
                                selected = state.theme == t,
                                onClick = { onUpdateFields(null, null, null, null, t, null) },
                                label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = state.statusFormat,
                                onClick = { onUpdateFields(null, null, null, null, null, true) },
                                label = { Text("Status 9:16") }
                            )
                            FilterChip(
                                selected = !state.statusFormat,
                                onClick = { onUpdateFields(null, null, null, null, null, false) },
                                label = { Text("Square 1:1") }
                            )
                        }
                        OutlinedButton(
                            onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Logo", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        if (previewBmp != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth(if (state.statusFormat) 0.62f else 0.9f)
                                .aspectRatio(if (state.statusFormat) 9f / 16f else 1f),
                            shape = RoundedCornerShape(12.dp),
                            shadowElevation = 4.dp
                        ) {
                            Image(
                                bitmap = previewBmp,
                                contentDescription = "Generated shop poster preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onDownload,
                    enabled = state.previewResult != null && !state.isProcessing,
                    modifier = Modifier.weight(1.3f).height(50.dp).testTag("poster_download_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Poster JPG")
                }
                OutlinedButton(
                    onClick = onShare,
                    enabled = state.previewResult != null && !state.isProcessing,
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }
}

@Composable
fun ToolkitSelectorStrip(
    activeTool: ToolkitTool,
    onSelectTool: (ToolkitTool) -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ToolkitTool.entries.forEach { tool ->
                val selected = tool == activeTool
                FilterChip(
                    selected = selected,
                    onClick = { onSelectTool(tool) },
                    modifier = Modifier.testTag("toolkit_chip_${tool.name.lowercase()}"),
                    label = {
                        Text(
                            tool.shortLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }
    }
}
