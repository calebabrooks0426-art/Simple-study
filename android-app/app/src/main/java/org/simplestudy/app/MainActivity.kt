package org.simplestudy.app

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.TransformableState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class StudyFile(val file: File)
private data class RenderedPage(val bitmap: Bitmap?, val error: String? = null)

class MainActivity : ComponentActivity() {
    private val libraryFolder: File
        get() = File(filesDir, "study_materials").apply { mkdirs() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val materials = remember { mutableStateListOf<StudyFile>() }
            var openedPdf by remember { mutableStateOf<File?>(null) }
            var message by remember { mutableStateOf<String?>(null) }

            fun refreshLibrary() {
                materials.clear()
                val savedFiles = libraryFolder.listFiles()
                    ?.filter { it.isFile }
                    ?.sortedBy { it.name.lowercase(Locale.getDefault()) }
                    ?: emptyList()
                materials.addAll(savedFiles.map { StudyFile(it) })
            }

            LaunchedEffect(Unit) { refreshLibrary() }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments()
            ) { uris: List<Uri> ->
                uris.forEach { uri ->
                    runCatching {
                        val originalName = queryDisplayName(uri)
                            ?: "study_material_${System.currentTimeMillis()}"
                        val safeName = originalName.replace(Regex("[^A-Za-z0-9._ -]"), "_")
                        var destination = File(libraryFolder, safeName)
                        if (destination.exists()) {
                            val base = destination.nameWithoutExtension
                            val extension = destination.extension.takeIf { it.isNotBlank() }?.let { ".$it" } ?: ""
                            destination = File(libraryFolder, "${base}_${System.currentTimeMillis()}$extension")
                        }
                        contentResolver.openInputStream(uri)?.use { input ->
                            destination.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                }
                refreshLibrary()
            }

            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val currentPdf = openedPdf
                    if (currentPdf != null) {
                        PdfReaderScreen(file = currentPdf, onBack = { openedPdf = null })
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Simple Study", style = MaterialTheme.typography.headlineLarge)
                            Text("Your personal study space", style = MaterialTheme.typography.titleMedium)
                            Text("Bring your learning materials together in one place. Imported files are copied into this app's private storage.")

                            Button(onClick = { importLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                                Text("＋  Import study materials")
                            }

                            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            Text("My Study Materials (${materials.size})", style = MaterialTheme.typography.titleLarge)

                            if (materials.isEmpty()) {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Text("Your library is empty for now. Tap Import study materials to add your first file.", modifier = Modifier.padding(16.dp))
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(items = materials, key = { it.file.name }) { item ->
                                        Card(modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = item.file.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    modifier = Modifier.fillMaxWidth().clickable {
                                                        if (item.file.extension.equals("pdf", ignoreCase = true)) {
                                                            openedPdf = item.file
                                                            message = null
                                                        } else {
                                                            message = "The in-app reader currently supports PDF files. More file types are coming."
                                                        }
                                                    }
                                                )
                                                Text(
                                                    text = if (item.file.extension.equals("pdf", true)) "Tap the filename to read this PDF" else "Tap filename • Reader support coming",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                                Text(formatSize(item.file.length()), style = MaterialTheme.typography.bodySmall)
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                                    OutlinedButton(onClick = {
                                                        item.file.delete()
                                                        refreshLibrary()
                                                    }) { Text("Remove from library") }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("PDF reading foundation • Study tools are coming next", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        val cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        return cursor?.use { if (it.moveToFirst()) it.getString(0) else null }
    }

    private fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}

@Composable
private fun PdfReaderScreen(file: File, onBack: () -> Unit) {
    val pageCount by produceState<Int?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                descriptor.use { PdfRenderer(it).use { renderer -> renderer.pageCount } }
            }.getOrNull()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(onClick = onBack) { Text("← Library") }
            Text(file.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }

        when {
            pageCount == null -> Text("Opening PDF…", modifier = Modifier.padding(16.dp))
            pageCount == 0 -> Text("This PDF could not be opened. The file may be damaged or password-protected.", modifier = Modifier.padding(16.dp))
            else -> {
                Text("$pageCount pages • Pinch to zoom", modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(count = pageCount!!) { index ->
                        PdfPage(file = file, pageIndex = index)
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPage(file: File, pageIndex: Int) {
    val rendered by produceState<RenderedPage?>(initialValue = null, file, pageIndex) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                descriptor.use { parcel ->
                    PdfRenderer(parcel).use { renderer ->
                        renderer.openPage(pageIndex).use { page ->
                            val targetWidth = 1200
                            val targetHeight = (targetWidth.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            RenderedPage(bitmap)
                        }
                    }
                }
            }.getOrElse { RenderedPage(null, it.message ?: "Unable to render this page.") }
        }
    }
    var scale by remember(file, pageIndex) { mutableStateOf(1f) }
    var offset by remember(file, pageIndex) { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 4f)
        offset += panChange
    }

    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        when {
            rendered == null -> Text("Loading page ${pageIndex + 1}…", modifier = Modifier.padding(16.dp))
            rendered?.bitmap != null -> Image(
                bitmap = rendered!!.bitmap!!.asImageBitmap(),
                contentDescription = "PDF page ${pageIndex + 1}",
                modifier = Modifier.fillMaxWidth()
                    .transformable(state = transformState)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
            else -> Text(rendered?.error ?: "Unable to display this page.", modifier = Modifier.padding(16.dp))
        }
    }
}
