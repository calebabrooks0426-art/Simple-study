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

private val StudyBlue = SimpleStudyColors.Blue
private val DeepBlue = SimpleStudyColors.Navy
private val PageBg = SimpleStudyColors.Page
private data class Subject(val name: String, val icon: String, val description: String, val key: String, val isBuiltIn: Boolean = true)
private val subjects = listOf(
    Subject("Driver's Permit", "🚗", "Road signs, rules, and safe driving", "Driving"),
    Subject("Mathematics", "➗", "Build skills one problem at a time", "Math"),
    Subject("Science", "🔬", "Explore how the world works", "Science"),
    Subject("English", "📚", "Reading, writing, and vocabulary", "English")
)
private data class StudyFile(val file: File, val subjects: Set<String>)
private data class RenderedPage(val bitmap: Bitmap?, val error: String? = null)

class MainActivity : ComponentActivity() {
    private val libraryFolder: File get() = File(filesDir, "study_materials").apply { mkdirs() }
    private val trashFolder: File get() = File(filesDir, "study_materials_trash").apply { mkdirs() }
    private val preferences by lazy { getSharedPreferences("simple_study_library", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var selectedSubject by remember { mutableStateOf<Subject?>(null) }
            var openedMaterial by remember { mutableStateOf<File?>(null) }
            var openedMaterialSubject by remember { mutableStateOf("General") }
            var openedStudySet by remember { mutableStateOf<File?>(null) }
            var showPersonalization by remember { mutableStateOf(false) }
            var showLearnSomethingNew by remember { mutableStateOf(false) }
            var showTrash by remember { mutableStateOf(false) }
            var message by remember { mutableStateOf<String?>(null) }
            val materials = remember { mutableStateListOf<StudyFile>() }
            val subjectList = remember {
                mutableStateListOf<Subject>().apply {
                    addAll(subjects)
                    runCatching {
                        val saved = org.json.JSONArray(preferences.getString("custom_subjects", "[]") ?: "[]")
                        for (index in 0 until saved.length()) {
                            val item = saved.optJSONObject(index) ?: continue
                            val name = item.optString("name").trim()
                            val key = item.optString("key").trim()
                            if (name.isNotBlank() && key.isNotBlank() && none { it.key == key }) {
                                add(Subject(name, item.optString("icon", "📘"), item.optString("description", "Your custom learning space"), key, false))
                            }
                        }
                    }
                }
            }

            fun saveCustomSubjects() {
                val saved = org.json.JSONArray()
                subjectList.filterNot { it.isBuiltIn }.forEach { subject ->
                    saved.put(org.json.JSONObject()
                        .put("name", subject.name)
                        .put("icon", subject.icon)
                        .put("description", subject.description)
                        .put("key", subject.key))
                }
                preferences.edit().putString("custom_subjects", saved.toString()).apply()
            }

            fun refreshLibrary() {
                materials.clear()
                val files = libraryFolder.listFiles()?.filter { it.isFile } ?: emptyList()
                files.sortedBy { it.name.lowercase(Locale.getDefault()) }.forEach { file ->
                    val guessed = if (file.name.contains("driver", true) || file.name.contains("handbook", true) || file.name.contains("permit", true)) "Driving" else "Library"
                    val assignments = preferences.getStringSet("assignments:${file.name}", null)
                        ?: preferences.getString(file.name, guessed)?.let { legacy ->
                            if (legacy == "Library") emptySet() else setOf(legacy)
                        }
                        ?: if (guessed == "Library") emptySet() else setOf(guessed)
                    materials.add(StudyFile(file, assignments.toSet()))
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
                        val initialAssignments = selectedSubject?.key?.takeIf { it != "Library" }?.let { setOf(it) } ?: emptySet()
                        preferences.edit()
                            .putStringSet("assignments:${destination.name}", initialAssignments)
                            .remove(destination.name)
                            .apply()
                    }.onFailure { message = "One of the files could not be imported: ${it.message}" }
                }
                refreshLibrary()
            }

            SimpleStudyTheme {
                Surface(Modifier.fillMaxSize(), color = SimpleStudyColors.Page) {
                    when {
                        showTrash -> {
                            RecentlyRemovedScreen(
                                files = trashFolder.listFiles()?.filter { it.isFile }?.sortedBy { it.name.lowercase(Locale.getDefault()) } ?: emptyList(),
                                onBack = { showTrash = false },
                                onRestore = { trashed ->
                                    val originalName = trashed.name
                                    var destination = File(libraryFolder, originalName)
                                    val hadNameConflict = destination.exists()
                                    if (hadNameConflict) {
                                        val base = trashed.nameWithoutExtension
                                        val ext = trashed.extension.takeIf { it.isNotBlank() }?.let { ".${it}" } ?: ""
                                        destination = File(libraryFolder, "${base}_restored_${System.currentTimeMillis()}${ext}")
                                    }
                                    if (trashed.renameTo(destination)) {
                                        if (hadNameConflict) {
                                            val assignments = preferences.getStringSet("assignments:${originalName}", emptySet())?.toSet() ?: emptySet()
                                            preferences.edit().putStringSet("assignments:${destination.name}", assignments).remove("assignments:${originalName}").apply()
                                        }
                                        message = "Restored to My Study Materials. Its subject assignments were preserved."
                                        showTrash = false
                                    } else message = "Could not restore this material. It remains in Recently Removed."
                                },
                                onPermanentDelete = { trashed ->
                                    if (trashed.delete()) {
                                        preferences.edit().remove("assignments:${trashed.name}").remove(trashed.name).apply()
                                        message = "The removed copy was permanently deleted from Simple Study. Original files in Android Files are not affected."
                                    } else message = "Could not permanently delete this item."
                                }
                            )
                        }
                        showPersonalization -> {
                            PersonalizationScreen(
                                subjectNames = subjectList.map { it.name },
                                preferences = preferences,
                                onBack = { showPersonalization = false }
                            )
                        }
                        showLearnSomethingNew -> {
                            LearnSomethingNewScreen(
                                preferences = preferences,
                                onBack = { showLearnSomethingNew = false }
                            )
                        }
                        openedStudySet != null -> {
                            StudySetScreen(
                                file = openedStudySet!!,
                                onBack = { openedStudySet = null }
                            )
                        }
                        openedMaterial != null -> {
                            val material = openedMaterial!!
                            if (material.extension.equals("pdf", true)) {
                                PdfReaderScreen(
                                    material,
                                    onBack = { openedMaterial = null },
                                    onSaveExtracted = { pageRange, extracted ->
                                        runCatching {
                                            saveExtractedMaterial(material, pageRange, extracted)
                                            refreshLibrary()
                                            null
                                        }.getOrElse { "Could not save this extracted material: ${it.message}" }
                                    }
                                )
                            } else {
                                TextMaterialScreen(
                                    material,
                                    onBack = { openedMaterial = null },
                                    onCreateStudySet = { sourceText ->
                                        runCatching {
                                            openedStudySet = StudyContentGenerator.createStudySet(
                                                material,
                                                sourceText,
                                                File(filesDir, "study_sets"),
                                                CurriculumProfile.fromPreferences(preferences, openedMaterialSubject)
                                            )
                                        }.onFailure {
                                            message = "Could not create the study set: ${it.message}"
                                            openedMaterial = null
                                        }
                                    }
                                )
                            }
                        }
                        selectedSubject != null -> {
                            val subject = selectedSubject!!
                            SubjectScreen(
                                subject,
                                if (subject.key == "Library") materials.toList() else materials.filter { subject.key in it.subjects },
                                subjectList.toList(),
                                message,
                                onBack = { selectedSubject = null; message = null },
                                onImport = { importLauncher.launch(arrayOf("*/*")) },
                                onOpen = { item ->
                                    openedMaterialSubject = if (subject.key == "Library") "General" else subject.name
                                    when {
                                        item.file.extension.equals("pdf", true) || item.file.extension.equals("txt", true) ->
                                            openedMaterial = item.file
                                        else -> message = "The in-app reader currently supports PDFs and saved text materials."
                                    }
                                },
                                onAssign = { item, target ->
                                    // A master-library material can belong to several subjects without duplicate files.
                                    val updated = item.subjects + target.key
                                    preferences.edit()
                                        .putStringSet("assignments:${item.file.name}", updated)
                                        .remove(item.file.name)
                                        .apply()
                                    refreshLibrary()
                                },
                                onRemove = { item ->
                                    // Remove only this subject assignment; preserve the master-library original and other assignments.
                                    val updated = item.subjects - subject.key
                                    preferences.edit()
                                        .putStringSet("assignments:${item.file.name}", updated)
                                        .remove(item.file.name)
                                        .apply()
                                    refreshLibrary()
                                },
                                onMasterRemove = { item ->
                                    val destination = File(trashFolder, item.file.name)
                                    if (!destination.exists() && item.file.renameTo(destination)) {
                                        message = "Moved to Recently Removed. You can restore it later."
                                        refreshLibrary()
                                    } else message = "Could not move this material to Recently Removed."
                                },
                                onTrash = { showTrash = true }
                            )
                        }
                        else -> HomeScreen(
                            filesCount = materials.size,
                            subjects = subjectList.toList(),
                            onSubject = { selectedSubject = it },
                            onAddSubject = { name, description ->
                                val normalized = name.trim()
                                if (normalized.isNotBlank() && subjectList.none { it.name.equals(normalized, true) }) {
                                    val created = Subject(normalized, "📘", description.trim().ifBlank { "Your custom learning space" }, "custom_${System.currentTimeMillis()}", false)
                                    subjectList.add(created)
                                    saveCustomSubjects()
                                    message = "${created.name} was added."
                                } else {
                                    message = if (normalized.isBlank()) "Enter a subject name first." else "A subject with that name already exists."
                                }
                            },
                            onDeleteSubject = { target ->
                                if (!target.isBuiltIn) {
                                    libraryFolder.listFiles()?.filter { it.isFile }?.forEach { file ->
                                        val current = preferences.getStringSet("assignments:${file.name}", null)?.toSet()
                                            ?: preferences.getString(file.name, null)?.let { legacy -> if (legacy == "Library") emptySet() else setOf(legacy) }
                                            ?: emptySet()
                                        if (target.key in current) {
                                            preferences.edit()
                                                .putStringSet("assignments:${file.name}", current - target.key)
                                                .remove(file.name)
                                                .apply()
                                        }
                                    }
                                    subjectList.removeAll { it.key == target.key && !it.isBuiltIn }
                                    saveCustomSubjects()
                                    selectedSubject = null
                                    refreshLibrary()
                                    message = "${target.name} was deleted. Your master materials, original files, generated study sets, and other progress were kept."
                                }
                            },
                            onPersonalize = { showPersonalization = true },
                            onLibrary = {
                                selectedSubject = Subject("My Study Materials", "📂", "All your imported learning resources", "Library")
                            },
                            onImport = { importLauncher.launch(arrayOf("*/*")) },
                            onLearnSomethingNew = { showLearnSomethingNew = true }
                        )
                    }
                }
            }
        }
    }

    private fun saveExtractedMaterial(source: File, pageRange: String, extractedText: String): File {
        val rangeNumbers = Regex("\\d+").findAll(pageRange).map { it.value }.toList()
        val rangeSuffix = if (rangeNumbers.size >= 2) "pages_${rangeNumbers[0]}_${rangeNumbers[1]}" else "extracted_text"
        val baseName = "${source.nameWithoutExtension}_${rangeSuffix}"
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        var destination = File(libraryFolder, "$baseName.txt")
        var suffix = 2
        while (destination.exists()) {
            destination = File(libraryFolder, "${baseName}_$suffix.txt")
            suffix++
        }
        val savedContent = buildString {
            appendLine("SIMPLE STUDY — EXTRACTED STUDY MATERIAL")
            appendLine("Source PDF: ${source.name}")
            appendLine("Original PDF pages: $pageRange")
            appendLine("The original PDF is preserved separately in My Study Materials.")
            appendLine()
            appendLine("========== EXTRACTED CONTENT ==========")
            appendLine(extractedText)
        }
        destination.writeText(savedContent, Charsets.UTF_8)
        preferences.edit().putStringSet("assignments:${destination.name}", emptySet()).remove(destination.name).apply()
        return destination
    }

    private fun queryDisplayName(uri: Uri): String? {
        val cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        return cursor?.use { if (it.moveToFirst()) it.getString(0) else null }
    }
}

@Composable
private fun HomeScreen(
    filesCount: Int,
    subjects: List<Subject>,
    onSubject: (Subject) -> Unit,
    onAddSubject: (String, String) -> Unit,
    onDeleteSubject: (Subject) -> Unit,
    onPersonalize: () -> Unit,
    onLibrary: () -> Unit,
    onImport: () -> Unit,
    onLearnSomethingNew: () -> Unit
) {
    val colors = SimpleStudyColors
    var showAddSubject by remember { mutableStateOf(false) }
    var newSubjectName by remember { mutableStateOf("") }
    var newSubjectDescription by remember { mutableStateOf("") }
    var pendingDeleteSubject by remember { mutableStateOf<Subject?>(null) }
    var finalDeleteSubject by remember { mutableStateOf<Subject?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().background(colors.Navy)
                    .padding(horizontal = 22.dp, vertical = 24.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(48.dp)
                            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text("🦉", style = MaterialTheme.typography.headlineMedium) }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("SIMPLE STUDY", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelLarge)
                        Text("Your learning space", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text("Learn at your own pace.", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Bring your materials together. Build understanding one step at a time.",
                    color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(18.dp))
                Surface(
                    color = Color.White, contentColor = colors.Navy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onImport() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("＋", color = colors.Blue, style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.width(10.dp))
                        Text("Add study materials", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text("›", color = colors.Blue, style = MaterialTheme.typography.headlineSmall)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = colors.LightGold, contentColor = colors.Navy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { onLearnSomethingNew() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("✨", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Learn Something New", fontWeight = FontWeight.SemiBold)
                            Text("Start a lesson without uploading a file.", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("›", color = colors.Blue, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 18.dp)) {
                Text("Welcome back!", color = colors.Navy, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text("What would you like to work on today?", color = colors.MutedText, style = MaterialTheme.typography.bodyLarge)
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = colors.LightBlue),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(52.dp).background(Color.White, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text("📚", style = MaterialTheme.typography.headlineMedium) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("My Study Materials", color = colors.Navy, fontWeight = FontWeight.Bold)
                        Text("$filesCount saved item(s) in your library", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = onLibrary) { Text("Open") }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Explore your subjects", color = colors.Navy, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.weight(1f))
                Text("${subjects.size} subjects", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            OutlinedButton(
                onClick = { showAddSubject = true },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text("＋  Create a subject") }
        }
        items(subjects, key = { it.key }) { subject ->
            var menuExpanded by remember(subject.key) { mutableStateOf(false) }
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).clickable { onSubject(subject) },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = colors.Surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(52.dp).background(colors.LightBlue, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text(subject.icon, style = MaterialTheme.typography.headlineMedium) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(subject.name, color = colors.Navy, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        Text(subject.description, color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!subject.isBuiltIn) {
                        Box {
                            TextButton(onClick = { menuExpanded = true }) { Text("Manage") }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("Delete subject") },
                                    onClick = { menuExpanded = false; pendingDeleteSubject = subject }
                                )
                            }
                        }
                    } else {
                        Text("›", color = colors.Blue, style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).clickable { onPersonalize() },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = colors.LightGold),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🎯", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Personalize your learning", color = colors.Navy, fontWeight = FontWeight.Bold)
                        Text(
                            "Adjust your learning level, location, and subjects.",
                            color = colors.MutedText, style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text("›", color = colors.Blue, style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
        item {
            Text(
                "Small steps add up. Keep learning at a pace that works for you.",
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                color = colors.MutedText, style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (showAddSubject) {
        AlertDialog(
            onDismissRequest = { showAddSubject = false },
            title = { Text("Create a subject") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newSubjectName,
                        onValueChange = { newSubjectName = it },
                        label = { Text("Subject name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newSubjectDescription,
                        onValueChange = { newSubjectDescription = it },
                        label = { Text("Description (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 3
                    )
                    Text("Your new subject is private to this app on this device.", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onAddSubject(newSubjectName, newSubjectDescription)
                    newSubjectName = ""
                    newSubjectDescription = ""
                    showAddSubject = false
                }) { Text("Create subject") }
            },
            dismissButton = { TextButton(onClick = { showAddSubject = false }) { Text("Cancel") } }
        )
    }

    pendingDeleteSubject?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSubject = null },
            title = { Text("Are you sure you want to delete this subject?") },
            text = { Text("You are choosing to delete \"${target.name}\". This cannot be undone. Your master materials, original files, generated study sets, and other learning progress will be kept. Only this subject and its assignments will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    finalDeleteSubject = target
                    pendingDeleteSubject = null
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteSubject = null }) { Text("Cancel") } }
        )
    }

    finalDeleteSubject?.let { target ->
        AlertDialog(
            onDismissRequest = { finalDeleteSubject = null },
            title = { Text("Confirm subject deletion") },
            text = { Text("Please confirm one more time: delete \"${target.name}\" and remove only its subject assignments?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteSubject(target)
                    finalDeleteSubject = null
                }) { Text("Confirm Delete") }
            },
            dismissButton = { TextButton(onClick = { finalDeleteSubject = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SubjectScreen(
    subject: Subject,
    files: List<StudyFile>,
    allSubjects: List<Subject>,
    message: String?,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onOpen: (StudyFile) -> Unit,
    onAssign: (StudyFile, Subject) -> Unit,
    onRemove: (StudyFile) -> Unit,
    onMasterRemove: (StudyFile) -> Unit,
    onTrash: () -> Unit
) {
    val colors = SimpleStudyColors
    Column(
        Modifier.fillMaxSize().background(colors.Page)
    ) {
        Column(
            Modifier.fillMaxWidth().background(colors.Navy)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Text(
                "‹  All Subjects",
                color = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.clickable { onBack() }
            )
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(54.dp).background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(17.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(subject.icon, style = MaterialTheme.typography.headlineMedium)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(subject.name, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(3.dp))
                    Text(subject.description, color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Study Materials", style = MaterialTheme.typography.titleLarge, color = colors.Navy)
            Text("Keep your resources together for this subject.", color = colors.MutedText)
            Button(
                onClick = onImport,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text("＋  Add materials to this subject") }
            if (subject.key == "Library") {
                OutlinedButton(
                    onClick = onTrash,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("Recently Removed / Trash") }
            }
            message?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            if (files.isEmpty()) {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.Surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Your subject library is ready.", fontWeight = FontWeight.Bold, color = colors.Navy)
                        Text("Add a PDF, notes, or another study resource to get started.", color = colors.MutedText)
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(files, key = { it.file.name }) { item ->
                        Card(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.Surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.size(42.dp).background(colors.LightBlue, RoundedCornerShape(13.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("📄", style = MaterialTheme.typography.titleLarge)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            item.file.name,
                                            color = colors.Navy,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.clickable { onOpen(item) }
                                        )
                                        Text(
                                            if (item.file.extension.equals("pdf", true)) "PDF • Tap the title to open and read"
                                            else "Tap to open • Additional reader support coming",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.MutedText
                                        )
                                    }
                                }
                                val assignedSubjectNames = allSubjects.filter { it.key in item.subjects }.map { it.name }
                                Text(
                                    if (subject.key == "Library") {
                                        if (assignedSubjectNames.isEmpty()) "Master library • Not assigned to a subject yet"
                                        else "Master library • Assigned to: ${assignedSubjectNames.joinToString()}"
                                    } else "Assigned to this subject • Original remains in My Study Materials",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.MutedText
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    var expanded by remember(item.file.name, subject.key) { mutableStateOf(false) }
                                    if (subject.key == "Library") {
                                        var confirmMasterRemoval by remember(item.file.name) { mutableStateOf(false) }
                                        Box {
                                            TextButton(onClick = { expanded = true }) { Text("Assign to subject") }
                                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                                allSubjects.filter { it.key !in item.subjects }.forEach { target ->
                                                    DropdownMenuItem(
                                                        text = { Text(target.name) },
                                                        onClick = { expanded = false; onAssign(item, target) }
                                                    )
                                                }
                                            }
                                        }
                                        TextButton(onClick = { confirmMasterRemoval = true }) { Text("Remove from My Study Materials") }
                                        if (confirmMasterRemoval) {
                                            AlertDialog(
                                                onDismissRequest = { confirmMasterRemoval = false },
                                                title = { Text("Move material to Recently Removed?") },
                                                text = { Text("This removes the material from the master library and all subject lists, but keeps it in Simple Study's Recently Removed area so you can restore it. Its subject assignments are retained. The original file in Android Files is not deleted, and generated study sets are left untouched.") },
                                                confirmButton = { TextButton(onClick = { confirmMasterRemoval = false; onMasterRemove(item) }) { Text("Move to Recently Removed") } },
                                                dismissButton = { TextButton(onClick = { confirmMasterRemoval = false }) { Text("Cancel") } }
                                            )
                                        }
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box {
                                                TextButton(onClick = { expanded = true }) { Text("Also assign to…") }
                                                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                                    allSubjects.filter { it.key != subject.key && it.key !in item.subjects }.forEach { target ->
                                                        DropdownMenuItem(
                                                            text = { Text(target.name) },
                                                            onClick = { expanded = false; onAssign(item, target) }
                                                        )
                                                    }
                                                }
                                            }
                                            TextButton(onClick = { onRemove(item) }) { Text("Remove from this subject") }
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
}

@Composable
private fun RecentlyRemovedScreen(
    files: List<File>,
    onBack: () -> Unit,
    onRestore: (File) -> Unit,
    onPermanentDelete: (File) -> Unit
) {
    val colors = SimpleStudyColors
    var pendingDelete by remember { mutableStateOf<File?>(null) }
    Column(Modifier.fillMaxSize().background(colors.Page)) {
        Column(
            Modifier.fillMaxWidth().background(colors.Navy)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Text("‹  My Study Materials", color = Color.White, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.height(14.dp))
            Text("Recently Removed", color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(5.dp))
            Text(
                "Your materials wait here until you restore them or choose to permanently delete them.",
                color = Color.White.copy(alpha = .86f),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        if (files.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp)
                    .background(colors.Surface, RoundedCornerShape(20.dp)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("🗂️", style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(10.dp))
                Text("Your Recently Removed area is empty", color = colors.Text, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("Materials you remove from your library will appear here.", color = colors.MutedText)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(files, key = { it.name }) { file ->
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.Surface)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("📄", style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(file.name, color = colors.Text, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Stored inside Simple Study",
                                        color = colors.MutedText,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Your original file in Android Files is not affected.",
                                color = colors.MutedText,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { onRestore(file) }) { Text("Restore", color = colors.Blue) }
                                TextButton(onClick = { pendingDelete = file }) {
                                    Text("Permanently delete", color = colors.Error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    pendingDelete?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Permanently delete this material?") },
            text = { Text("This permanently deletes the copy stored in Simple Study and cannot be undone. It does not delete the original file in Android Files. Any generated study sets remain untouched.") },
            confirmButton = {
                TextButton(onClick = { pendingDelete = null; onPermanentDelete(file) }) {
                    Text("Permanently delete", color = colors.Error)
                }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PdfReaderScreen(file: File, onBack: () -> Unit, onSaveExtracted: (String, String) -> String?) {
    val colors = SimpleStudyColors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var extractingText by remember(file) { mutableStateOf(false) }
    var showExtractionOptions by remember(file) { mutableStateOf(false) }
    var extractionStartPage by remember(file) { mutableStateOf("1") }
    var extractionEndPage by remember(file) { mutableStateOf("10") }
    var extractedText by remember(file) { mutableStateOf<String?>(null) }
    var extractedPageRange by remember(file) { mutableStateOf("") }
    var extractionError by remember(file) { mutableStateOf<String?>(null) }
    var extractionNotice by remember(file) { mutableStateOf<String?>(null) }
    var saveConfirmation by remember(file) { mutableStateOf<String?>(null) }
    val pageCount by produceState<Int?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                descriptor.use { PdfRenderer(it).use { renderer -> renderer.pageCount } }
            }.getOrNull()
        }
    }
    var currentPage by remember(file) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(colors.Page)) {
        Row(Modifier.fillMaxWidth().background(colors.Navy).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹ Library", color = Color.White, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.width(14.dp))
            Text(file.name, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            TextButton(
                enabled = !extractingText && (pageCount ?: 0) > 0,
                onClick = {
                    extractionStartPage = "1"
                    extractionEndPage = (pageCount ?: 1).coerceAtMost(10).toString()
                    showExtractionOptions = true
                }
            ) {
                Text(if (extractingText) "Extracting…" else "Extract text", color = Color.White)
            }
        }
        when {
            pageCount == null -> Text("Opening PDF…", modifier = Modifier.padding(16.dp))
            pageCount == 0 -> Text("This PDF could not be opened. It may be damaged or password-protected.", modifier = Modifier.padding(16.dp))
            else -> {
                Text("Page ${currentPage + 1} of $pageCount • Pinch to zoom", modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = colors.Text)
                // Give the page the full space between the page label and navigation bar.
                // PdfPage fits the complete PDF page inside these screen bounds.
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PdfPage(file, currentPage, Modifier.fillMaxSize())
                }
                Row(
                    Modifier.fillMaxWidth().background(colors.Surface).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(onClick = { currentPage = (currentPage - 1).coerceAtLeast(0) }, enabled = currentPage > 0) {
                        Text("← Previous")
                    }
                    Text("${currentPage + 1} / $pageCount", color = colors.Text, fontWeight = FontWeight.SemiBold)
                    Button(onClick = { currentPage = (currentPage + 1).coerceAtMost(pageCount!! - 1) }, enabled = currentPage < pageCount!! - 1) {
                        Text("Next →")
                    }
                }
            }
        }
    }

    if (showExtractionOptions) {
        AlertDialog(
            onDismissRequest = { showExtractionOptions = false },
            title = { Text("Choose pages to extract") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("This PDF has ${pageCount ?: "an unknown number of"} pages. Choose a page range to preview. Page numbers in the preview will match the original PDF.")
                    OutlinedTextField(
                        value = extractionStartPage,
                        onValueChange = { value -> extractionStartPage = value.filter { it.isDigit() }.take(6) },
                        label = { Text("Starting page") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = extractionEndPage,
                        onValueChange = { value -> extractionEndPage = value.filter { it.isDigit() }.take(6) },
                        label = { Text("Ending page") },
                        singleLine = true
                    )
                    Text("Tip: Start with a small range so you can check the extracted content before working with a whole chapter.", style = MaterialTheme.typography.bodySmall, color = colors.MutedText)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val start = extractionStartPage.toIntOrNull()
                    val end = extractionEndPage.toIntOrNull()
                    val total = pageCount ?: 0
                    if (start == null || end == null || start < 1 || end < start || end > total) {
                        extractionError = "Enter a valid page range from 1 to $total. The ending page must not come before the starting page."
                        showExtractionOptions = false
                    } else {
                        showExtractionOptions = false
                        scope.launch {
                            extractingText = true
                            extractionError = null
                            extractionNotice = null
                            extractedText = null
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    PdfTextExtractor.extractPageRangeWithReport(context, file, start, end)
                                }
                                if (result.pagesWithoutText.isNotEmpty()) {
                                    extractionNotice = "No selectable text was detected on PDF pages: ${result.pagesWithoutText.joinToString(", ")}. These pages may be scanned images or contain no text. They were not included in the extracted study content; OCR support is planned."
                                }
                                if (result.text.isBlank()) {
                                    extractionError = extractionNotice
                                        ?: "No selectable text was found on pages $start–$end. These pages may be scanned images or contain no text. OCR support is planned."
                                } else {
                                    extractedPageRange = "Pages $start–$end"
                                    extractedText = result.text
                                }
                            } catch (error: Exception) {
                                extractionError = error.message ?: "Text extraction could not be completed."
                            } finally {
                                extractingText = false
                            }
                        }
                    }
                }) { Text("Preview extraction") }
            },
            dismissButton = {
                TextButton(onClick = { showExtractionOptions = false }) { Text("Cancel") }
            }
        )
    }

    extractedText?.let { text ->
        AlertDialog(
            onDismissRequest = { extractedText = null },
            title = { Text("Extraction Preview • $extractedPageRange") },
            text = {
                SelectionContainer {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState())
                    ) {
                        extractionNotice?.let { notice ->
                            Text(
                                notice,
                                color = colors.Error,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        Text(text)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val saveError = onSaveExtracted(extractedPageRange, text)
                    if (saveError == null) {
                        saveConfirmation = "Saved to My Study Materials. The original PDF remains untouched."
                        extractedText = null
                    } else {
                        extractionError = saveError
                    }
                }) { Text("Save to My Study Materials") }
            },
            dismissButton = {
                TextButton(onClick = { extractedText = null }) { Text("Done") }
            }
        )
    }

    saveConfirmation?.let { confirmation ->
        AlertDialog(
            onDismissRequest = { saveConfirmation = null },
            title = { Text("Material saved") },
            text = { Text(confirmation) },
            confirmButton = {
                TextButton(onClick = { saveConfirmation = null }) { Text("OK") }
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
private fun TextMaterialScreen(file: File, onBack: () -> Unit, onCreateStudySet: (String) -> Unit) {
    val colors = SimpleStudyColors
    val content by produceState<String?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching { file.readText(Charsets.UTF_8) }
                .getOrElse { "This saved text material could not be opened: ${it.message}" }
        }
    }
    Column(Modifier.fillMaxSize().background(colors.Page)) {
        Column(
            Modifier.fillMaxWidth().background(colors.Navy)
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text("‹  My Study Materials", color = Color.White, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.height(12.dp))
            Text("Reading material", color = Color.White.copy(alpha = .78f), style = MaterialTheme.typography.labelLarge)
            Text(
                file.name,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2
            )
        }
        if (content == null) {
            Text("Opening saved material…", modifier = Modifier.padding(20.dp), color = colors.MutedText)
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.Surface)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Ready to study?", color = colors.Text, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(5.dp))
                        Text(
                            "Create a starter study set from this material. Review generated content for accuracy.",
                            color = colors.MutedText,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { onCreateStudySet(content.orEmpty()) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("✨  Create Study Set")
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("YOUR MATERIAL", color = colors.MutedText, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Card(
                    Modifier.weight(1f).fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = colors.Surface)
                ) {
                    SelectionContainer {
                        Text(
                            content.orEmpty(),
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
                            color = colors.Text,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudySetScreen(file: File, onBack: () -> Unit) {
    val colors = SimpleStudyColors
    val content by produceState<org.json.JSONObject?>(initialValue = null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching { org.json.JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull()
        }
    }
    var section by remember(file) { mutableStateOf("Flashcards") }
    Column(Modifier.fillMaxSize().background(colors.Page)) {
        Column(Modifier.fillMaxWidth().background(colors.Navy).padding(16.dp)) {
            Text("‹ Back to material", color = Color.White, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.height(8.dp))
            Text("Your Study Set", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(content?.optString("sourceFile").orEmpty(), color = Color.White.copy(alpha = .84f))
            content?.optJSONObject("curriculumProfile")?.let { profile ->
                Text(
                    profile.optString("alignmentLimitation"),
                    color = Color.White.copy(alpha = .88f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3
                )
            }
            content?.optJSONObject("coverage")?.let { coverage ->
                val representedPages = coverage.optJSONArray("pagesRepresented")?.length() ?: 0
                Text(
                    "Coverage: ${coverage.optInt("extractedSentenceCount")} readable source statements • " +
                        "$representedPages pages represented. Notes include all readable statements supplied to the generator.",
                    color = Color.White.copy(alpha = .92f),
                    style = MaterialTheme.typography.bodySmall
                )
                val limitations = coverage.optJSONArray("limitations")
                if (limitations != null && limitations.length() > 0) {
                    Text(
                        limitations.optString(0),
                        color = Color.White.copy(alpha = .78f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3
                    )
                }
            }
        }
        if (content == null) {
            Text("Opening study set…", modifier = Modifier.padding(16.dp))
        } else {
            Row(Modifier.fillMaxWidth().background(colors.Surface).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf("Flashcards", "Quiz", "Notes", "Glossary").forEach { tab ->
                    TextButton(onClick = { section = tab }) {
                        Text(tab, color = if (section == tab) colors.Blue else colors.MutedText, fontWeight = if (section == tab) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            val root = content!!
            when (section) {
                "Flashcards" -> {
                    val cards = root.optJSONArray("flashcards") ?: org.json.JSONArray()
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item { Text("${cards.length()} flashcards • Tap a card to reveal its answer.", color = colors.MutedText) }
                        items(cards.length()) { index ->
                            val card = cards.optJSONObject(index) ?: org.json.JSONObject()
                            var revealed by remember(file, index) { mutableStateOf(false) }
                            Card(Modifier.fillMaxWidth().clickable { revealed = !revealed }, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = colors.Surface)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(if (revealed) "ANSWER" else "QUESTION", color = colors.Blue, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    Text(if (revealed) card.optString("back") else card.optString("front"), color = colors.Text)
                                    Spacer(Modifier.height(8.dp))
                                    Text("Source page ${card.optString("page")} • Tap to ${if (revealed) "show question" else "reveal answer"}", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                "Quiz" -> {
                    val questions = root.optJSONArray("questions") ?: org.json.JSONArray()
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item { Text(if (root.optInt("formatVersion") >= 2) "${questions.length()} source-check questions. These verify whether statements appear in the supplied material; they are not a standards-aligned practice exam." else "${questions.length()} source-based questions. Choose an answer, then check it.", color = colors.MutedText) }
                        items(questions.length()) { index ->
                            val question = questions.optJSONObject(index) ?: org.json.JSONObject()
                            val choices = question.optJSONArray("choices") ?: org.json.JSONArray()
                            val answer = question.optInt("answerIndex", -1)
                            var selected by remember(file, index) { mutableIntStateOf(-1) }
                            var checked by remember(file, index) { mutableStateOf(false) }
                            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = colors.Surface)) {
                                Column(Modifier.padding(14.dp)) {
                                    Text("Question ${index + 1}", color = colors.Blue, fontWeight = FontWeight.Bold)
                                    Text(question.optString("question"), color = colors.Text, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(8.dp))
                                    for (choiceIndex in 0 until choices.length()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { selected = choiceIndex; checked = false }) {
                                            RadioButton(selected == choiceIndex, onClick = { selected = choiceIndex; checked = false })
                                            Text(choices.optString(choiceIndex), modifier = Modifier.weight(1f), color = colors.Text)
                                        }
                                    }
                                    Button(onClick = { checked = true }, enabled = selected >= 0) { Text("Check answer") }
                                    if (checked) {
                                        Text(if (selected == answer) "Correct!" else "Not quite. Review the source answer below.", color = if (selected == answer) Color(0xFF15803D) else MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                        Text(question.optString("explanation"), color = colors.Text)
                                        Text("Source page ${question.optString("page")}", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
                "Notes" -> {
                    val notes = root.optJSONArray("notes") ?: org.json.JSONArray()
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(notes.length()) { index ->
                            val note = notes.optJSONObject(index) ?: org.json.JSONObject()
                            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(note.optString("text"), color = colors.Text)
                                    Text("Source page ${note.optString("page")}", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                else -> {
                    val terms = root.optJSONArray("glossary") ?: org.json.JSONArray()
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { Text("These are context clues from your material, not verified dictionary definitions.", color = colors.MutedText) }
                        items(terms.length()) { index ->
                            val term = terms.optJSONObject(index) ?: org.json.JSONObject()
                            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(term.optString("term"), color = colors.Blue, fontWeight = FontWeight.Bold)
                                    Text(term.optString("explanation"), color = colors.Text)
                                    Text("Source page ${term.optString("page")}", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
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
