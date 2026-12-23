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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private val StudyBlue = Color(0xFF2563EB)
private val DeepBlue = Color(0xFF1E3A8A)
private val PageBg = Color(0xFFF4F7FB)
private data class Subject(val name: String, val icon: String, val description: String, val key: String)
private val subjects = listOf(
    Subject("Driver's Permit", "🚗", "Road signs, rules, and safe driving", "Driving"),
    Subject("Mathematics", "➗", "Build skills one problem at a time", "Math"),
    Subject("Science", "🔬", "Explore how the world works", "Science"),
    Subject("English", "📚", "Reading, writing, and vocabulary", "English")
)
private data class StudyFile(val file: File, val subject: String)
private data class RenderedPage(val bitmap: Bitmap?, val error: String? = null)

class MainActivity : ComponentActivity() {
    private val libraryFolder: File get() = File(filesDir, "study_materials").apply { mkdirs() }
    private val preferences by lazy { getSharedPreferences("simple_study_library", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var selectedSubject by remember { mutableStateOf<Subject?>(null) }
            var openedPdf by remember { mutableStateOf<File?>(null) }
            var message by remember { mutableStateOf<String?>(null) }
            val materials = remember { mutableStateListOf<StudyFile>() }

            fun refreshLibrary() {
                materials.clear()
                val files = libraryFolder.listFiles()?.filter { it.isFile } ?: emptyList()
                files.sortedBy { it.name.lowercase(Locale.getDefault()) }.forEach { file ->
                    val guessed = if (file.name.contains("driver", true) || file.name.contains("handbook", true) || file.name.contains("permit", true)) "Driving" else "Library"
                    val assigned = preferences.getString(file.name, guessed) ?: guessed
                    materials.add(StudyFile(file, assigned))
                }
            }
            LaunchedEffect(Unit) { refreshLibrary() }

            val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
                uris.forEach { uri ->
                    runCatching {
                        val originalName = queryDisplayName(uri) ?: "study_material_${System.currentTimeMillis()}"
                        val safeName = originalName.replace(Regex("[^A-Za-z0-9._ -]"), "_")
                        var destination = File(libraryFolder, safeName)
                        if (destination.exists()) {
                            val base = destination.nameWithoutExtension
                            val ext = destination.extension.takeIf { it.isNotBlank() }?.let { ".$it" } ?: ""
                            destination = File(libraryFolder, "${base}_${System.currentTimeMillis()}$ext")
                        }
                        contentResolver.openInputStream(uri)?.use { input ->
                            destination.outputStream().use { output -> input.copyTo(output) }
                        }
                        preferences.edit().putString(destination.name, selectedSubject?.key ?: "Library").apply()
                    }.onFailure { message = "One of the files could not be imported: ${it.message}" }
                }
                refreshLibrary()
            }

            MaterialTheme(colorScheme = lightColorScheme(
                primary = StudyBlue, onPrimary = Color.White, secondary = DeepBlue,
                background = PageBg, surface = Color.White, onSurface = Color(0xFF1F2937)
            )) {
                Surface(Modifier.fillMaxSize(), color = PageBg) {
                    when {
                        openedPdf != null -> PdfReaderScreen(openedPdf!!, onBack = { openedPdf = null })
                        selectedSubject != null -> {
                            val subject = selectedSubject!!
                            SubjectScreen(
                                subject, materials.filter { it.subject == subject.key }, message,
                                onBack = { selectedSubject = null; message = null },
                                onImport = { importLauncher.launch(arrayOf("*/*")) },
                                onOpen = { item ->
                                    if (item.file.extension.equals("pdf", true)) openedPdf = item.file
                                    else message = "The in-app reader currently supports PDFs. More file types are coming."
                                },
                                onRemove = { item ->
                                    // Keep the original in the master library; only change its subject assignment.
                                    preferences.edit().putString(item.file.name, "Library").apply()
                                    refreshLibrary()
                                }
                            )
                        }
                        else -> HomeScreen(materials.size, subjects, { selectedSubject = it }) {
                            selectedSubject = Subject("My Study Materials", "📂", "All your imported learning resources", "Library")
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
}

@Composable
private fun HomeScreen(filesCount: Int, subjects: List<Subject>, onSubject: (Subject) -> Unit, onLibrary: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(StudyBlue).padding(start = 22.dp, end = 22.dp, top = 34.dp, bottom = 28.dp)) {
                Text("Simple Study", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text("Learn • Practice • Test • Improve", color = Color.White.copy(alpha = .92f), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(22.dp))
                Text("Your learning journey starts here.", color = Color.White, style = MaterialTheme.typography.bodyLarge)
            }
        }
        item {
            Column(Modifier.padding(horizontal = 18.dp)) {
                Text("Welcome back!", style = MaterialTheme.typography.headlineSmall, color = DeepBlue, fontWeight = FontWeight.Bold)
                Text("Choose a subject and keep building your knowledge.", color = Color(0xFF596273))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("My Subjects", style = MaterialTheme.typography.titleLarge, color = DeepBlue, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("4 subjects", color = Color(0xFF64748B), style = MaterialTheme.typography.bodySmall)
            }
        }
        items(subjects) { subject ->
            Card(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clickable { onSubject(subject) }, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(54.dp).background(Color(0xFFE8EFFF), RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                        Text(subject.icon, style = MaterialTheme.typography.headlineMedium)
                    }
                    Spacer(Modifier.width(15.dp))
                    Column(Modifier.weight(1f)) {
                        Text(subject.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DeepBlue)
                        Text(subject.description, style = MaterialTheme.typography.bodySmall, color = Color(0xFF64748B))
                    }
                    Text("›", color = StudyBlue, style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 18.dp).clickable { onLibrary() }, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFE8EFFF))) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📂", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("My Study Materials", color = DeepBlue, fontWeight = FontWeight.Bold)
                        Text("$filesCount imported file(s) in your library", color = Color(0xFF475569), style = MaterialTheme.typography.bodySmall)
                    }
                    Text("›", color = StudyBlue, style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
                Text("Learn at your own pace.", color = DeepBlue, fontWeight = FontWeight.Bold)
                Text("Bring your materials together, then turn what you study into practice.", color = Color(0xFF64748B), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Text("Study tools are being built step by step.", color = Color(0xFF64748B), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun SubjectScreen(subject: Subject, files: List<StudyFile>, message: String?, onBack: () -> Unit, onImport: () -> Unit, onOpen: (StudyFile) -> Unit, onRemove: (StudyFile) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().background(StudyBlue).padding(18.dp)) {
            Text("‹  All Subjects", color = Color.White, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.height(16.dp))
            Text("${subject.icon}  ${subject.name}", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(subject.description, color = Color.White.copy(alpha = .9f))
        }
        Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Study Materials", style = MaterialTheme.typography.titleLarge, color = DeepBlue, fontWeight = FontWeight.Bold)
            Text("Keep your resources together for this subject.", color = Color(0xFF64748B))
            Button(onClick = onImport, modifier = Modifier.fillMaxWidth()) { Text("＋  Add materials to this subject") }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (files.isEmpty()) {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Your subject library is ready.", fontWeight = FontWeight.Bold, color = DeepBlue)
                        Text("Add a PDF, notes, or another study resource to get started.", color = Color(0xFF64748B))
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    items(files, key = { it.file.name }) { item ->
                        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Column(Modifier.padding(14.dp)) {
                                Text(item.file.name, color = DeepBlue, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpen(item) })
                                Text(if (item.file.extension.equals("pdf", true)) "PDF • Tap the title to open and read" else "Tap to open • Additional reader support coming", style = MaterialTheme.typography.bodySmall, color = Color(0xFF64748B))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    if (subject.key != "Library") {
                                        TextButton(onClick = { onRemove(item) }) { Text("Move to My Study Materials") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfReaderScreen(file: File, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var extractingText by remember(file) { mutableStateOf(false) }
    var extractedText by remember(file) { mutableStateOf<String?>(null) }
    var extractionError by remember(file) { mutableStateOf<String?>(null) }
    val pageCount by produceState<Int?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                descriptor.use { PdfRenderer(it).use { renderer -> renderer.pageCount } }
            }.getOrNull()
        }
    }
    var currentPage by remember(file) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(StudyBlue).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹ Library", color = Color.White, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.width(14.dp))
            Text(file.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            TextButton(
                enabled = !extractingText,
                onClick = {
                    scope.launch {
                        extractingText = true
                        extractionError = null
                        extractedText = null
                        try {
                            val text = withContext(Dispatchers.IO) {
                                PdfTextExtractor.extract(context, file)
                            }
                            if (text.isBlank()) {
                                extractionError = "No selectable text was found. This may be a scanned PDF or an image-only document. OCR support is coming next."
                            } else {
                                extractedText = text
                            }
                        } catch (error: Exception) {
                            extractionError = error.message ?: "Text extraction could not be completed."
                        } finally {
                            extractingText = false
                        }
                    }
                }
            ) {
                Text(if (extractingText) "Extracting…" else "Extract text", color = Color.White)
            }
        }
        when {
            pageCount == null -> Text("Opening PDF…", modifier = Modifier.padding(16.dp))
            pageCount == 0 -> Text("This PDF could not be opened. It may be damaged or password-protected.", modifier = Modifier.padding(16.dp))
            else -> {
                Text("Page ${currentPage + 1} of $pageCount • Pinch to zoom", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = DeepBlue)
                // Give the page the full space between the page label and navigation bar.
                // PdfPage fits the complete PDF page inside these screen bounds.
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PdfPage(file, currentPage, Modifier.fillMaxSize())
                }
                Row(
                    Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(onClick = { currentPage = (currentPage - 1).coerceAtLeast(0) }, enabled = currentPage > 0) {
                        Text("← Previous")
                    }
                    Text("${currentPage + 1} / $pageCount", color = DeepBlue, fontWeight = FontWeight.SemiBold)
                    Button(onClick = { currentPage = (currentPage + 1).coerceAtMost(pageCount!! - 1) }, enabled = currentPage < pageCount!! - 1) {
                        Text("Next →")
                    }
                }
            }
        }
    }

    extractedText?.let { text ->
        AlertDialog(
            onDismissRequest = { extractedText = null },
            title = { Text("Extracted Study Text") },
            text = {
                SelectionContainer {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())
                    ) {
                        Text(text)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { extractedText = null }) { Text("Done") }
            }
        )
    }

    extractionError?.let { error ->
        AlertDialog(
            onDismissRequest = { extractionError = null },
            title = { Text("Text extraction") },
            text = { Text(error) },
            confirmButton = {
                TextButton(onClick = { extractionError = null }) { Text("OK") }
            }
        )
    }
}

@Composable
private fun PdfPage(file: File, pageIndex: Int, modifier: Modifier = Modifier) {
    val rendered by produceState<RenderedPage?>(initialValue = null, file, pageIndex) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                descriptor.use { parcel ->
                    PdfRenderer(parcel).use { renderer ->
                        renderer.openPage(pageIndex).use { page ->
                            val width = 1400
                            val height = (width.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            RenderedPage(bitmap)
                        }
                    }
                }
            }.getOrElse { RenderedPage(null, it.message ?: "Unable to render page.") }
        }
    }
    var scale by remember(file, pageIndex) { mutableStateOf(1f) }
    var offset by remember(file, pageIndex) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val transformState = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 4f)
        offset += pan
    }

    Card(
        modifier = modifier.padding(horizontal = 8.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        // Use the actual available reader area, not an arbitrary fixed height.
        // ContentScale.Fit preserves the complete PDF page and its aspect ratio.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when {
                rendered == null -> Text("Loading page ${pageIndex + 1}…", Modifier.padding(16.dp))
                rendered?.bitmap != null -> Image(
                    bitmap = rendered!!.bitmap!!.asImageBitmap(),
                    contentDescription = "PDF page ${pageIndex + 1}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                        .transformable(state = transformState)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
                else -> Text(rendered?.error ?: "Unable to display page.", Modifier.padding(16.dp))
            }
        }
    }
}
