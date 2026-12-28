package org.simplestudy.app

import android.content.Context
import java.util.Locale

/**
 * Offline ISO 3166-2 subdivision suggestions.
 *
 * The bundled catalog is a convenience for selecting principal subdivisions.
 * It is not an official validation source and manual entry remains available.
 */
object LocationCatalog {
    data class Subdivision(
        val countryCode: String,
        val code: String,
        val name: String,
        val englishName: String,
        val type: String,
        val parentCode: String
    ) {
        val displayName: String
            get() = englishName.ifBlank { name }
    }

    @Volatile
    private var cachedSubdivisions: List<Subdivision>? = null

    fun load(context: Context): List<Subdivision> {
        cachedSubdivisions?.let { return it }
        return synchronized(this) {
            cachedSubdivisions ?: context.assets.open("iso3166_subdivisions.csv").bufferedReader().use { reader ->
                val parsed = reader.lineSequence()
                    .drop(1)
                    .mapNotNull(::parseSubdivision)
                    .toList()
                cachedSubdivisions = parsed
                parsed
            }
        }
    }

    fun forCountry(all: List<Subdivision>, countryName: String): List<Subdivision> {
        val code = countryCodeFor(countryName) ?: return emptyList()
        val matching = all.filter { it.countryCode.equals(code, ignoreCase = true) }
        // Keep every subdivision in the selected country. Some ISO entries
        // are nested (for example, territories or dependent administrative
        // areas); filtering to parentCode == blank silently hid valid choices.
        return matching
            .distinctBy { it.code }
            .sortedBy { it.displayName.lowercase(Locale.ROOT) }
    }

    private fun countryCodeFor(countryName: String): String? {
        val normalized = countryName.trim()
        val aliases = mapOf(
            "US" to "US",
            "USA" to "US",
            "U.S." to "US",
            "U.S.A." to "US",
            "America" to "US",
            "United States" to "US",
            "United States of America" to "US",
            "UK" to "GB",
            "UAE" to "AE",
            "South Korea" to "KR",
            "North Korea" to "KP",
            "Russia" to "RU",
            "Vietnam" to "VN"
        )
        aliases[normalized.uppercase(Locale.ROOT)]?.let { return it }
        aliases.entries.firstOrNull { it.key.equals(normalized, ignoreCase = true) }?.let { return it.value }
        return Locale.getISOCountries().firstOrNull { code ->
            Locale("", code).getDisplayCountry(Locale.ENGLISH).equals(normalized, ignoreCase = true)
        }
    }

    private fun parseSubdivision(line: String): Subdivision? {
        val fields = parseCsvLine(line)
        if (fields.size < 6) return null
        val country = fields[0].trim()
        val code = fields[1].trim()
        val name = fields[2].trim()
        if (country.isBlank() || code.isBlank() || name.isBlank()) return null
        return Subdivision(
            countryCode = country,
            code = code,
            name = name,
            englishName = fields[3].trim(),
            type = fields[4].trim(),
            parentCode = fields[5].trim()
        )
    }

    private fun parseCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val value = StringBuilder()
        var quoted = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && quoted && index + 1 < line.length && line[index + 1] == '"' -> {
                    value.append('"')
                    index++
                }
                char == '"' -> quoted = !quoted
                char == ',' && !quoted -> {
                    fields.add(value.toString())
                    value.setLength(0)
                }
                else -> value.append(char)
            }
            index++
        }
        fields.add(value.toString())
        return fields
    }
}
