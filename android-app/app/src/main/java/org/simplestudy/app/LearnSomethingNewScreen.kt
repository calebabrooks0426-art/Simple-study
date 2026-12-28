package org.simplestudy.app

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class StarterLesson(
    val subject: String,
    val topic: String,
    val title: String,
    val explanation: String,
    val example: String,
    val question: String,
    val choices: List<String>,
    val answer: Int,
    val why: String
)

private val starterLessons = listOf(
    StarterLesson("Mathematics", "Fractions", "Understanding fractions",
        "A fraction describes equal parts of a whole. The numerator (top number) tells how many parts are being counted. The denominator (bottom number) tells how many equal parts make the whole.",
        "If a pizza is split into 8 equal slices and you eat 3, you ate 3/8 of the pizza.",
        "In 3/8, what does the 8 represent?",
        listOf("The parts being counted", "The total number of equal parts", "The number of pizzas"), 1,
        "The denominator, 8, tells us that the whole is divided into eight equal parts."),
    StarterLesson("Science", "Scientific method", "Asking and testing questions",
        "Scientific investigations begin with a question. A testable hypothesis is a possible explanation that can be checked with evidence. A fair test changes one factor at a time while keeping other important conditions consistent.",
        "To test whether sunlight affects plant growth, keep plant type, soil, and water the same while changing the amount of light.",
        "In this plant investigation, which factor is being changed?",
        listOf("The plant type", "The amount of sunlight", "The soil for every plant"), 1,
        "The amount of sunlight is the independent variable—the factor deliberately changed."),
    StarterLesson("English", "Main idea", "Finding the main idea",
        "The main idea is the central point a passage communicates. Supporting details explain, prove, or illustrate that point. A useful strategy is to ask: what do several details have in common?",
        "If a paragraph describes trees giving shade, cleaning the air, and providing homes for animals, its main idea may be that trees benefit the environment.",
        "What do supporting details mainly do?",
        listOf("Explain or support the central point", "Always introduce a new topic", "Replace the main idea"), 0,
        "Supporting details give information that helps explain or prove the main idea.")
)

@Composable
fun LearnSomethingNewScreen(
    preferences: SharedPreferences,
    onBack: () -> Unit
) {
    val colors = SimpleStudyColors
    var selectedSubject by remember { mutableStateOf("Mathematics") }
    var selectedLevel by remember { mutableStateOf(preferences.getString("learning_grade", "General") ?: "General") }
    var selectedLesson by remember { mutableStateOf<StarterLesson?>(null) }
    var chosenAnswer by remember { mutableStateOf<Int?>(null) }
    val lessonOptions = starterLessons.filter { it.subject == selectedSubject }
    val completedKey = selectedLesson?.let { "learn_new_completed:${it.subject}:${it.topic}" }
    val completed = completedKey?.let { preferences.getBoolean(it, false) } ?: false

    Column(Modifier.fillMaxSize().background(colors.Page)) {
        Column(Modifier.fillMaxWidth().background(colors.Navy).padding(18.dp)) {
            Text("‹  Back", color = colors.Surface, modifier = Modifier.clickable { if (selectedLesson != null) { selectedLesson = null; chosenAnswer = null } else onBack() })
            Spacer(Modifier.height(8.dp))
            Text("Learn Something New", color = colors.Surface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Start learning even when you don't have a file to upload.", color = colors.Surface.copy(alpha = .9f))
        }
        if (selectedLesson == null) {
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Choose a subject", color = colors.Navy, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Mathematics", "Science", "English").forEach { subject ->
                            FilterChip(selected = selectedSubject == subject, onClick = { selectedSubject = subject }, label = { Text(subject) })
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = selectedLevel,
                        onValueChange = { selectedLevel = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Learning level (optional)") },
                        supportingText = { Text("You can type a grade, college level, adult learning, or another level.") },
                        singleLine = true
                    )
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = colors.LightGold)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Your saved learning profile", fontWeight = FontWeight.Bold, color = colors.Navy)
                            val country = preferences.getString("learning_country", "").orEmpty()
                            val region = preferences.getString("learning_state_province", "").orEmpty()
                            val curriculum = preferences.getString("learning_curriculum", "").orEmpty()
                            Text(listOf(country, region, curriculum).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "No curriculum profile saved yet." }, color = colors.MutedText)
                            Text("This first offline lesson pack is general practice, not a verified match to a district, school, or state standard. Simple Study will identify standards alignment only when an authoritative standards source is actually available.", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item {
                    Text("Available starter lessons", color = colors.Navy, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                items(lessonOptions.size) { index ->
                    val lesson = lessonOptions[index]
                    val isDone = preferences.getBoolean("learn_new_completed:${lesson.subject}:${lesson.topic}", false)
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { selectedLesson = lesson; chosenAnswer = null },
                        colors = CardDefaults.cardColors(containerColor = colors.Surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(lesson.title, color = colors.Navy, fontWeight = FontWeight.Bold)
                                Text(lesson.topic, color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(if (isDone) "✓ Completed" else "Start ›", color = colors.Blue)
                        }
                    }
                }
                item {
                    Text("More curriculum-based lesson packs will be added as their official source material is verified and bundled for offline use.", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            val lesson = selectedLesson!!
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(lesson.title, color = colors.Navy, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Subject: ${lesson.subject} • Level: ${selectedLevel.ifBlank { "General" }}", color = colors.MutedText)
                    if (completed) Text("✓ Previously completed", color = colors.Blue, fontWeight = FontWeight.SemiBold)
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = colors.Surface)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Learn", color = colors.Blue, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(lesson.explanation, color = colors.Navy)
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = colors.LightBlue)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Example", color = colors.Navy, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(lesson.example, color = colors.Navy)
                        }
                    }
                }
                item {
                    Text("Quick check", color = colors.Navy, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(lesson.question, color = colors.Navy)
                }
                items(lesson.choices.size) { index ->
                    OutlinedButton(
                        onClick = { chosenAnswer = index },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (chosenAnswer == index) colors.LightBlue else colors.Surface
                        )
                    ) { Text(lesson.choices[index], color = colors.Navy) }
                }
                if (chosenAnswer != null) {
                    val correct = chosenAnswer == lesson.answer
                    Card(colors = CardDefaults.cardColors(containerColor = if (correct) colors.LightBlue else colors.LightGold)) {
                        Column(Modifier.padding(14.dp)) {
                            Text(if (correct) "That's right!" else "Not quite—try again.", color = colors.Navy, fontWeight = FontWeight.Bold)
                            if (correct) {
                                Text(lesson.why, color = colors.Navy)
                                LaunchedEffect(lesson.topic) {
                                    preferences.edit().putBoolean("learn_new_completed:${lesson.subject}:${lesson.topic}", true).apply()
                                }
                            }
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = { selectedLesson = null; chosenAnswer = null }, modifier = Modifier.fillMaxWidth()) { Text("Back to lessons") }
                }
            }
        }
    }
}
