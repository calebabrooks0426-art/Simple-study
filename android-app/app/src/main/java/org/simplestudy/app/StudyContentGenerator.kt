package org.simplestudy.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/** Lightweight, offline, sentence-based generator. Not an AI tutor or verified glossary. */
object StudyContentGenerator {
    private data class SourceSentence(val text: String, val page: String)

    fun createStudySet(
        sourceFile: File,
        rawContent: String,
        destinationFolder: File,
        curriculumProfile: JSONObject = JSONObject()
    ): File {
        val sentences = extractSentences(rawContent)
        require(sentences.size >= 2) {
            "There is not enough readable text to create a study set. Try extracting a larger page range."
        }

        val root = JSONObject()
            .put("formatVersion", 1)
            .put("sourceFile", sourceFile.name)
            .put("createdAt", System.currentTimeMillis())
            .put("curriculumProfile", curriculumProfile)

        val subjectName = curriculumProfile.optString("subject", "General")
        val learningLevel = curriculumProfile.optString("effectiveLearningLevel", "").ifBlank { "your current level" }
        val gradeBand = curriculumProfile.optString("gradeBand", "unspecified")
        val flashcardPrompt = when (gradeBand) {
            "elementary" -> "Explain this key $subjectName idea in your own words:"
            "middle" -> "Describe this $subjectName idea and explain why it matters:"
            "high", "adult_or_other" -> "Analyze the significance of this $subjectName point using the source:"
            else -> "What does the source say about this $subjectName point?"
        }
        val questionPrompt = when (gradeBand) {
            "elementary" -> "Which statement matches what the source says about $subjectName?"
            "middle" -> "Which statement best explains a key $subjectName idea from the source?"
            "high", "adult_or_other" -> "Which interpretation is most strongly supported by the $subjectName source?"
            else -> "Which statement is supported by the $subjectName source material?"
        }

        val flashcards = JSONArray()
        sentences.take(30).forEach { item ->
            flashcards.put(JSONObject()
                .put("front", flashcardPrompt + "\n\n" + item.text.take(180))
                .put("back", item.text)
                .put("page", item.page)
                .put("learningLevel", learningLevel)
                .put("gradeBand", gradeBand))
        }

        val questions = JSONArray()
        val questionPool = sentences.take(40)
        questionPool.forEachIndexed { index, item ->
            val choices = mutableListOf(item.text)
            questionPool.filterIndexed { otherIndex, _ -> otherIndex != index }
                .take(3).forEach { choices.add(it.text) }
            if (choices.size >= 2) {
                val shuffled = choices.shuffled()
                val correctIndex = shuffled.indexOf(item.text)
                questions.put(JSONObject()
                    .put("question", questionPrompt)
                    .put("choices", JSONArray(shuffled))
                    .put("answerIndex", correctIndex)
                    .put("explanation", "At the saved learning level (" + learningLevel + "), review the source evidence: " + item.text)
                    .put("page", item.page)
                    .put("learningLevel", learningLevel)
                    .put("gradeBand", gradeBand))
            }
        }

        val notes = JSONArray()
        sentences.take(40).forEach { item ->
            notes.put(JSONObject().put("text", item.text).put("page", item.page))
        }

        val glossary = JSONArray()
        findTermCandidates(sentences).forEach { pair ->
            glossary.put(JSONObject()
                .put("term", pair.first)
                .put("explanation", "Context in this material: " + pair.second)
                .put("page", sentences.firstOrNull { it.text.contains(pair.first, true) }?.page ?: ""))
        }

        root.put("flashcards", flashcards)
            .put("questions", questions)
            .put("notes", notes)
            .put("glossary", glossary)

        destinationFolder.mkdirs()
        val base = sourceFile.nameWithoutExtension.replace(Regex("[^A-Za-z0-9._-]"), "_")
        var output = File(destinationFolder, base + "_study_set.json")
        var suffix = 2
        while (output.exists()) {
            output = File(destinationFolder, base + "_study_set_" + suffix + ".json")
            suffix++
        }
        output.writeText(root.toString(2), Charsets.UTF_8)
        return output
    }

    private fun extractSentences(content: String): List<SourceSentence> {
        val pagePattern = Regex("========== ORIGINAL PDF PAGE (\\d+) ==========")
        val matches = pagePattern.findAll(content).toList()
        val chunks = if (matches.isNotEmpty()) {
            matches.mapIndexed { index, match ->
                val start = match.range.last + 1
                val end = matches.getOrNull(index + 1)?.range?.first ?: content.length
                match.groupValues[1] to content.substring(start, end)
            }
        } else {
            listOf("Not specified" to content.substringAfter("========== EXTRACTED CONTENT ==========", content))
        }

        val result = mutableListOf<SourceSentence>()
        val seen = mutableSetOf<String>()
        chunks.forEach { (page, chunk) ->
            chunk.replace(Regex("\\s+"), " ")
                .split(Regex("(?<=[.!?])\\s+|\\s*[•▪]\\s*"))
                .map { it.trim().trim('-', '•', '▪', ' ') }
                .filter { it.length in 28..500 && it.count { char -> char.isLetter() } >= 18 }
                .forEach { sentence ->
                    val key = sentence.lowercase(Locale.ROOT)
                    if (seen.add(key)) result.add(SourceSentence(sentence, page))
                }
        }
        return result
    }

    private fun findTermCandidates(sentences: List<SourceSentence>): List<Pair<String, String>> {
        val stopWords = setOf(
            "about", "after", "again", "also", "because", "before", "being", "between",
            "could", "during", "every", "first", "from", "have", "into", "other",
            "should", "their", "there", "these", "those", "through", "under", "using",
            "which", "while", "where", "when", "what", "with", "would", "your"
        )
        val counts = linkedMapOf<String, Int>()
        sentences.forEach { item ->
            Regex("\\b[A-Za-z][A-Za-z-]{7,}\\b").findAll(item.text).forEach { match ->
                val word = match.value
                if (word.lowercase(Locale.ROOT) !in stopWords) {
                    counts[word] = (counts[word] ?: 0) + 1
                }
            }
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(12)
            .mapNotNull { entry ->
                val context = sentences.firstOrNull { it.text.contains(entry.key, true) }?.text
                if (context == null) null else entry.key to context
            }
    }
}
