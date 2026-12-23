package org.simplestudy.app

import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Builds an explicit, honest record of the learner's saved curriculum context.
 * A selected district name is never treated as proof that district standards
 * have been verified or loaded into the app.
 */
object CurriculumProfile {
    fun fromPreferences(preferences: SharedPreferences, subjectName: String): JSONObject {
        val country = preferences.getString("learning_country", "").orEmpty().trim()
        val region = preferences.getString("learning_state_province", "").orEmpty().trim()
        val city = preferences.getString("learning_city", "").orEmpty().trim()
        val county = preferences.getString("learning_county", "").orEmpty().trim()
        val district = preferences.getString("learning_district", "").orEmpty().trim()
        val school = preferences.getString("learning_school", "").orEmpty().trim()
        val generalGrade = preferences.getString("learning_grade", "").orEmpty().trim()
        val subjectGrade = if (subjectName == "Driver's Permit") "" else
            preferences.getString("learning_subject_grade_$subjectName", "").orEmpty().trim()
        val driverEdClass = preferences.getBoolean("learning_driver_ed_class", false)
        val grade = subjectGrade.ifBlank { generalGrade }
        val curriculum = preferences.getString("learning_curriculum", "").orEmpty().trim()
        val automatic = preferences.getBoolean("learning_auto_alignment", true)
        val verifiedLocationMatch = LocationSuggestions.forCity(region, city)?.takeIf {
            it.county.equals(county, true) && it.district.equals(district, true)
        }

        val isUnitedStates = country.equals("United States", true) ||
            country.equals("United States of America", true) || country.equals("USA", true) || country.equals("US", true)
        val isNorthCarolina = isUnitedStates &&
            (region.equals("North Carolina", true) || region.equals("NC", true))
        val sourceName: String
        val sourceUrl: String
        val alignmentStatus: String
        val limitation: String

        when {
            !automatic -> {
                sourceName = ""
                sourceUrl = ""
                alignmentStatus = "AUTOMATIC_ALIGNMENT_DISABLED"
                limitation = "Automatic curriculum alignment is turned off. Generated activities still use the supplied study material and saved subject/general learning level; no district curriculum alignment is claimed."
            }
            isNorthCarolina -> {
                sourceName = "North Carolina Standard Course of Study"
                sourceUrl = "https://www.dpi.nc.gov/districts-schools/classroom-resources/office-teaching-and-learning/standard-course-study"
                alignmentStatus = if (district.isNotBlank()) "STATE_FALLBACK_DISTRICT_NOT_VERIFIED" else "STATE_REFERENCE"
                limitation = "North Carolina's official statewide Standard Course of Study is identified as the reference source, but its full standards text is not bundled in this app build. Generated questions remain grounded in your supplied material and saved learning level. District- and school-specific curriculum maps have not been independently verified or bundled; your selected district is retained as context, not represented as verified district alignment."
            }
            curriculum.isNotBlank() -> {
                sourceName = "User-entered curriculum/program"
                sourceUrl = ""
                alignmentStatus = "USER_CURRICULUM_LABEL_NEEDS_SOURCE_MATERIAL"
                limitation = "The curriculum name was entered by the user. Detailed standards are not verified from that label alone; upload or import the school's curriculum guide to use its actual content."
            }
            else -> {
                sourceName = ""
                sourceUrl = ""
                alignmentStatus = "NO_VERIFIED_STANDARDS_DATASET"
                limitation = "No verified standards dataset is available in this build for the selected jurisdiction. Study content is grounded in the supplied source material and saved learner level; no local curriculum alignment is claimed."
            }
        }

        val gradeBand = when {
            grade.contains("elementary", true) || grade.contains("kindergarten", true) ||
                grade.trim().matches(Regex("(grade\\s*)?[1-5]|[1-5](st|nd|rd|th)\\s+grade", RegexOption.IGNORE_CASE)) -> "elementary"
            grade.contains("middle", true) || grade.trim().matches(Regex("(grade\\s*)?[6-8]", RegexOption.IGNORE_CASE)) -> "middle"
            grade.contains("high", true) || grade.contains("9") || grade.contains("10") ||
                grade.contains("11") || grade.contains("12") -> "high"
            grade.contains("adult", true) || grade.contains("other", true) || grade.contains("college", true) -> "adult_or_other"
            else -> "unspecified"
        }

        return JSONObject()
            .put("subject", subjectName)
            .put("country", country)
            .put("stateProvinceRegion", region)
            .put("city", city)
            .put("county", county)
            .put("schoolDistrict", district)
            .put("school", school)
            .put("locationCrosswalkVerified", verifiedLocationMatch != null)
            .put("locationCrosswalkSourceUrl", verifiedLocationMatch?.sourceUrl.orEmpty())
            .put("generalGrade", generalGrade)
            .put("subjectGrade", subjectGrade)
            .put("effectiveLearningLevel", grade)
            .put("gradeBand", gradeBand)
            .put("curriculumLabel", curriculum)
            .put("driverEdClassCurrentlyTaking", driverEdClass)
            .put("automaticAlignmentEnabled", automatic)
            .put("standardsSource", sourceName)
            .put("standardsSourceUrl", sourceUrl)
            .put("alignmentStatus", alignmentStatus)
            .put("alignmentLimitation", limitation)
            .put("districtVerified", false)
            .put("generatedFrom", "user_supplied_study_material")
    }
}
