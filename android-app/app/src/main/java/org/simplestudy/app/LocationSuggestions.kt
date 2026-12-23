package org.simplestudy.app

/**
 * Small, explicitly sourced offline location crosswalk.
 * Only entries supported by official public sources are included; unknown
 * places remain editable and are never guessed.
 */
object LocationSuggestions {
    data class Match(val city: String, val county: String, val district: String, val sourceUrl: String)

    private val northCarolinaMatches = listOf(
        Match(
            city = "Jacksonville",
            county = "Onslow County",
            district = "Onslow County Schools",
            sourceUrl = "https://www.onslowcountync.gov/2474/Visitors | https://www.dpi.nc.gov/districts-schools/classroom-resources/exceptional-children/integrated-monitoring"
        ),
        Match(
            city = "Swansboro",
            county = "Onslow County",
            district = "Onslow County Schools",
            sourceUrl = "https://www.onslowcountync.gov/2474/Visitors | https://www.dpi.nc.gov/districts-schools/classroom-resources/exceptional-children/integrated-monitoring"
        ),
        Match(
            city = "New Bern",
            county = "Craven County",
            district = "Craven County Schools",
            sourceUrl = "https://www.newbernnc.gov/document_center/Development%20Services/Retail%20Market%20Analysis%20-%202023.pdf | https://www.dpi.nc.gov/districts-schools/classroom-resources/exceptional-children/integrated-monitoring"
        )
    )

    fun forCity(stateProvince: String, city: String): Match? {
        if (!stateProvince.equals("North Carolina", true) && !stateProvince.equals("NC", true)) return null
        return northCarolinaMatches.firstOrNull { it.city.equals(city.trim(), true) }
    }
}
