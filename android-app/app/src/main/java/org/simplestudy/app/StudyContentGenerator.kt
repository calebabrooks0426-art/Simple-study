package org.simplestudy.app

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Free, offline, source-grounded starter generator.
 *
 * It avoids invented facts and unrelated multiple-choice distractors. Every
 * extracted sentence is retained in notes, and glossary entries are created
 * only when the supplied text contains a recognizable definition pattern.
 */
object StudyContentGenerator {
    private data class SourceSentence(val text: String, val page: String)
    private data class SourceDefinition(val term: String, val definition: String, val page: String)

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

        val definitions = findDefinitions(sentences)
        val root = JSONObject()
            .put("formatVersion", 2)
            .put("sourceFile", sourceFile.name)
            .put("createdAt", System.currentTimeMillis())
            .put("curriculumProfile", curriculumProfile)

        val subjectName = curriculumProfile.optString("subject", "General")
        val learningLevel = curriculumProfile.optString("effectiveLearningLevel", "").ifBlank { "your current level" }
        val gradeBand = curriculumProfile.optString("gradeBand", "unspecified")

        val flashcards = JSONArray()
        definitions.forEach { definition ->
            flashcards.put(JSONObject()
                .put("front", "What does \"${definition.term}\" mean in this material?")
                .put("back", definition.definition)
                .put("page", definition.page)
                .put("learningLevel", learningLevel)
                .put("gradeBand", gradeBand)
                .put("cardType", "source_definition"))
        }
        sentences.forEach { item ->
            val definition = definitions.firstOrNull {
                it.page == item.page && item.text.contains(it.term, ignoreCase = true)
            }
            if (definition == null) {
                flashcards.put(JSONObject()
                    .put("front", recallPrompt(subjectName, gradeBand) + "\n\n" + item.text)
                    .put("back", item.text)
                    .put("page", item.page)
                    .put("learningLevel", learningLevel)
                    .put("gradeBand", gradeBand)
                    .put("cardType", "source_recall"))
            }
        }

        // Exact-source support checks replace fabricated, unrelated distractors.
        val questions = JSONArray()
        sentences.forEachIndexed { index, item ->
            val prompt = when (index % 3) {
                0 -> "Does the material support this statement?"
                1 -> "According to the source, is this statement accurate?"
                else -> "Can this statement be verified in the supplied material?"
            }
            questions.put(JSONObject()
                .put("question", prompt + "\n\n" + item.text)
                .put("choices", JSONArray(listOf("Yes — supported by the source", "No — not supported by the source")))
                .put("answerIndex", 0)
                .put("explanation", "This statement is reproduced from the extracted source text. Review the cited location to check its full context.")
                .put("page", item.page)
                .put("learningLevel", learningLevel)
                .put("gradeBand", gradeBand)
                .put("questionType", "source_support_check"))
        }

        val notes = JSONArray()
        sentences.forEach { item ->
            notes.put(JSONObject().put("text", item.text).put("page", item.page))
        }

        val glossary = JSONArray()
        definitions.forEach { definition ->
            glossary.put(JSONObject()
                .put("term", definition.term)
                .put("explanation", definition.definition)
                .put("page", definition.page)
                .put("definitionType", "defined_in_source"))
        }

        val sourcePages = sentences.map { it.page }.filter { it != "Not specified" }.distinct()
        val coverage = JSONObject()
            .put("extractedSentenceCount", sentences.size)
            .put("notesSentenceCount", notes.length())
            .put("flashcardCount", flashcards.length())
            .put("sourceCheckQuestionCount", questions.length())
            .put("sourceDefinitionCount", glossary.length())
            .put("pagesRepresented", JSONArray(sourcePages))
            .put("allExtractedSentencesIncludedInNotes", notes.length() == sentences.size)
            .put("limitations", JSONArray().put(
                "Coverage describes readable text supplied to the generator. It cannot detect text missing during extraction or interpret images, diagrams, and tables."
            ).put(
                "Quiz items verify statements copied from the source; they are not a substitute for a standards-aligned practice exam."
            ).put(
                if (glossary.length() == 0) "No clear in-source definitions were detected; no glossary terms were invented."
                else "Glossary entries are included only when a definition pattern was detected in the supplied text."
            ))

        root.put("flashcards", flashcards)
            .put("questions", questions)
            .put("notes", notes)
            .put("glossary", glossary)
            .put("coverage", coverage)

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

    private fun recallPrompt(subject: String, gradeBand: String): String = when (gradeBand) {
        "elementary" -> "Explain this $subject idea in your own words:"
        "middle" -> "Describe this $subject point and why it matters:"
        "high", "adult_or_other" -> "Explain the significance of this $subject statement:"
        else -> "What should you remember about this source point?"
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
            chunk.replace(Regex("[\\t\\r]+"), " ")
                .split(Regex("(?<=[.!?])\\s+|\\s*[•▪]\\s*|\\n+"))
                .map { it.trim().trim('-', '•', '▪', ' ') }
                .filter { it.length >= 20 && it.count { char -> char.isLetter() } >= 12 }
                .forEach { sentence ->
                    val key = sentence.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
                    if (seen.add(key)) result.add(SourceSentence(sentence, page))
                }
        }
        return result
    }

    private fun findDefinitions(sentences: List<SourceSentence>): List<SourceDefinition> {
        val patterns = listOf(
            Regex("^(.{2,70}?)\\s+(?:is defined as|means|refers to)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.{2,70}?)\\s+(?:is|are)\\s+(?:the|a|an)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.{2,60}?)\\s*:\\s*(.{12,})$")
        )
        val seen = mutableSetOf<String>()
        return sentences.mapNotNull { source ->
            val match = patterns.firstNotNullOfOrNull { it.find(source.text) } ?: return@mapNotNull null
            val term = match.groupValues[1].trim().trim(',', ';', ':', '.', ' ')
                .removePrefix("A ").removePrefix("An ").removePrefix("The ")
            val definition = match.groupValues[2].trim().trimEnd('.', ';')
            if (term.length !in 2..70 || definition.length < 12) return@mapNotNull null
            val key = term.lowercase(Locale.ROOT)
            if (!seen.add(key)) return@mapNotNull null
            SourceDefinition(term, definition, source.page)
        }
    }
}
