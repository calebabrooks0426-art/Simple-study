package org.simplestudy.app

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.Locale

data class StudyFile(val file: File)

class MainActivity : ComponentActivity() {
    private val libraryFolder: File
        get() = File(filesDir, "study_materials").apply { mkdirs() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val materials = remember { mutableStateListOf<StudyFile>() }

            fun refreshLibrary() {
                materials.clear()
                val savedFiles = libraryFolder.listFiles()
                    ?.filter { it.isFile }
                    ?.sortedBy { it.name.lowercase(Locale.getDefault()) }
                    ?: emptyList()
                materials.addAll(savedFiles.map { StudyFile(it) })
            }

            LaunchedEffect(Unit) {
                refreshLibrary()
            }

            val importLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments()
            ) { uris: List<Uri> ->
                uris.forEach { uri ->
                    runCatching {
                        val originalName = queryDisplayName(uri)
                            ?: "study_material_${System.currentTimeMillis()}"
                        val safeName = originalName.replace(
                            Regex("[^A-Za-z0-9._ -]"),
                            "_"
                        )
                        var destination = File(libraryFolder, safeName)

                        if (destination.exists()) {
                            val base = destination.nameWithoutExtension
                            val extension = destination.extension
                                .takeIf { it.isNotBlank() }
                                ?.let { ".$it" } ?: ""
                            destination = File(
                                libraryFolder,
                                "${base}_${System.currentTimeMillis()}$extension"
                            )
                        }

                        contentResolver.openInputStream(uri)?.use { input ->
                            destination.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                    }
                }
                refreshLibrary()
            }

            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Simple Study",
                            style = MaterialTheme.typography.headlineLarge
                        )
                        Text(
                            text = "Your personal study space",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Bring your learning materials together in one place. Your imported files are copied into this app's private storage."
                        )

                        Button(
                            onClick = { importLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("＋  Import study materials")
                        }

                        Text(
                            text = "My Study Materials (${materials.size})",
                            style = MaterialTheme.typography.titleLarge
                        )

                        if (materials.isEmpty()) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Your library is empty for now. Tap Import study materials to add your first file.",
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(
                                    items = materials,
                                    key = { it.file.name }
                                ) { item ->
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = item.file.name,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = formatSize(item.file.length()),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        item.file.delete()
                                                        refreshLibrary()
                                                    }
                                                ) {
                                                    Text("Remove from library")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "First foundation build • More study tools are coming next",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        val cursor = contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )
        return cursor?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }

    private fun formatSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 ->
                String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
            else ->
                String.format(
                    Locale.getDefault(),
                    "%.1f MB",
                    bytes / (1024.0 * 1024.0)
                )
        }
    }
}
