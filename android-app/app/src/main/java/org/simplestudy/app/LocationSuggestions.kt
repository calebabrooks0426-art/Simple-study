package org.simplestudy.app

/**
 * Small, explicitly sourced offline location crosswalk.
 * Only entries supported by official public sources are included; unknown
 * places remain editable and are never guessed.
 */
object LocationSuggestions {
    data class Match(val city: String, val county: String, val district: String, val sourceNote: String)

    private val northCarolinaMatches = listOf(
        Match(
            city = "Jacksonville",
            county = "Onslow County",
            district = "Onslow County Schools",
            sourceNote = "City/county relationship: Onslow County official visitor and history pages. District name: NC DPI public-school district records."
        ),
        Match(
            city = "Swansboro",
            county = "Onslow County",
            district = "Onslow County Schools",
            sourceNote = "City/county relationship: Onslow County official visitor page. District name: NC DPI public-school district records."
        ),
        Match(
            city = "New Bern",
            county = "Craven County",
            district = "Craven County Schools",
            sourceNote = "City/county relationship: City of New Bern official planning and fire-rescue documents. District name: NC DPI public-school district records."
        )
    )

    fun forCity(stateProvince: String, city: String): Match? {
        if (!stateProvince.equals("North Carolina", true) && !stateProvince.equals("NC", true)) return null
        return northCarolinaMatches.firstOrNull { it.city.equals(city.trim(), true) }
    }
}
