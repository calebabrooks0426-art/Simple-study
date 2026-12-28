package org.simplestudy.app

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
fun PersonalizationScreen(
    subjectNames: List<String>,
    preferences: SharedPreferences,
    onBack: () -> Unit
) {
    val colors = SimpleStudyColors
    val context = LocalContext.current
    var country by remember { mutableStateOf(preferences.getString("learning_country", "") ?: "") }
    var stateProvince by remember { mutableStateOf(preferences.getString("learning_state_province", "") ?: "") }
    var city by remember { mutableStateOf(preferences.getString("learning_city", "") ?: "") }
    var county by remember { mutableStateOf(preferences.getString("learning_county", "") ?: "") }
    var district by remember { mutableStateOf(preferences.getString("learning_district", "") ?: "") }
    var school by remember { mutableStateOf(preferences.getString("learning_school", "") ?: "") }
    var grade by remember { mutableStateOf(preferences.getString("learning_grade", "") ?: "") }
    var curriculum by remember { mutableStateOf(preferences.getString("learning_curriculum", "") ?: "") }
    var automatic by remember { mutableStateOf(preferences.getBoolean("learning_auto_alignment", true)) }
    var driverEdClass by remember { mutableStateOf(preferences.getBoolean("learning_driver_ed_class", false)) }
    val normalizedGrade = grade.trim().lowercase()
    val isElementary = normalizedGrade.contains("elementary") || normalizedGrade.contains("kindergarten") ||
        normalizedGrade == "k" || normalizedGrade.matches(Regex("(grade\\s*)?[1-5]")) ||
        normalizedGrade.matches(Regex("[1-5](st|nd|rd|th)\\s+grade"))
    var showTutorial by remember { mutableStateOf(false) }
    var showCountrySuggestions by remember { mutableStateOf(false) }
    var showRegionSuggestions by remember { mutableStateOf(false) }
    var citySuggestionExpanded by remember { mutableStateOf(false) }
    val cityMatch = LocationSuggestions.forCity(stateProvince, city)
    val countryOptions = remember {
        (Locale.getISOCountries().map { Locale("", it).getDisplayCountry(Locale.ENGLISH) } + "Kosovo")
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }
    val allSubdivisions = remember(context) { LocationCatalog.load(context) }
    val regionOptions = remember(country, allSubdivisions) {
        LocationCatalog.forCountry(allSubdivisions, country).map { it.displayName }
    }

    fun saveGlobal() {
        preferences.edit()
            .putString("learning_country", country)
            .putString("learning_state_province", stateProvince)
            .putString("learning_city", city)
            .putString("learning_county", county)
            .putBoolean("learning_driver_ed_class", driverEdClass)
            .putString("learning_district", district)
            .putString("learning_school", school)
            .putString("learning_grade", grade)
            .putString("learning_curriculum", curriculum)
            .putBoolean("learning_auto_alignment", automatic)
            .apply()
    }

    Column(Modifier.fillMaxSize().background(colors.Page)) {
        Column(Modifier.fillMaxWidth().background(colors.Navy).padding(18.dp)) {
            Text("‹  Back to Simple Study", color = colors.Surface, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.height(10.dp))
            Text("Personalize Your Learning", color = colors.Surface, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Optional settings. You can change them whenever you want.", color = colors.Surface.copy(alpha = .92f))
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Learning location and curriculum", style = MaterialTheme.typography.titleLarge, color = colors.Navy, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showTutorial = true }) { Text("How it works") }
                }
                Text("Add as much or as little as you want. City, county, district, and school are optional; you can type a name manually when a verified suggestion is unavailable.", color = colors.MutedText)
            }
            item {
                Column {
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it; showCountrySuggestions = true; saveGlobal() },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Country (search or type)") },
                        singleLine = true
                    )
                    val countryQuery = country.trim()
                    val countryAliases = mapOf(
                        "america" to "United States",
                        "united states of america" to "United States",
                        "usa" to "United States",
                        "u.s.a." to "United States",
                        "us" to "United States",
                        "u.s." to "United States",
                        "uk" to "United Kingdom",
                        "great britain" to "United Kingdom",
                        "britain" to "United Kingdom",
                        "uae" to "United Arab Emirates",
                        "south korea" to "South Korea",
                        "north korea" to "North Korea"
                    )
                    val aliasMatch = countryAliases.entries.firstOrNull { it.key.equals(countryQuery, ignoreCase = true) }?.value
                    val matchingCountries = if (countryQuery.isNotBlank()) {
                        (listOfNotNull(aliasMatch) + countryOptions.filter { it.startsWith(countryQuery, ignoreCase = true) } +
                            countryOptions.filter { it.contains(countryQuery, ignoreCase = true) })
                            .distinct().take(8)
                    } else if (showCountrySuggestions) countryOptions else emptyList()
                    TextButton(onClick = { showCountrySuggestions = !showCountrySuggestions }) {
                        Text(if (showCountrySuggestions) "Hide country list" else "Browse countries")
                    }
                    if (showCountrySuggestions && matchingCountries.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.Surface),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(Modifier.padding(vertical = 4.dp).verticalScroll(rememberScrollState())) {
                                matchingCountries.forEach { option ->
                                    TextButton(
                                        onClick = {
                                            if (!country.equals(option, true)) {
                                                stateProvince = ""
                                                city = ""
                                                county = ""
                                                district = ""
                                                school = ""
                                            }
                                            country = option
                                            showCountrySuggestions = false
                                            saveGlobal()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(option, modifier = Modifier.fillMaxWidth(), color = colors.Text)
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        "Type freely; suggestions narrow as you enter letters. Selecting a different country clears old region and school-location values so they are not carried into the new country.",
                        color = colors.MutedText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column {
                    OutlinedTextField(
                        value = stateProvince,
                        onValueChange = { stateProvince = it; showRegionSuggestions = true; saveGlobal() },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("State / Province / Region (search or type)") },
                        singleLine = true
                    )
                    val matchingRegions = if (stateProvince.trim().length >= 1) {
                        (regionOptions.filter { it.startsWith(stateProvince.trim(), ignoreCase = true) } +
                            regionOptions.filter { it.contains(stateProvince.trim(), ignoreCase = true) }).distinct().take(8)
                    } else if (showRegionSuggestions) regionOptions else emptyList()
                    TextButton(onClick = { showRegionSuggestions = !showRegionSuggestions }) {
                        Text(if (showRegionSuggestions) "Hide region list" else "Browse regions")
                    }
                    if (showRegionSuggestions && matchingRegions.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.Surface),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(Modifier.padding(vertical = 4.dp).verticalScroll(rememberScrollState())) {
                                matchingRegions.forEach { option ->
                                    TextButton(
                                        onClick = {
                                            stateProvince = option
                                            showRegionSuggestions = false
                                            saveGlobal()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(option, modifier = Modifier.fillMaxWidth(), color = colors.Text)
                                    }
                                }
                            }
                        }
                    }
                    if (regionOptions.isEmpty()) {
                        Text(
                            "No offline region suggestions are bundled for this country yet. You can still enter any state, province, territory, or region manually.",
                            color = colors.MutedText,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        Text(
                            "Offline suggestions use an ISO 3166-2 reference catalog. They are suggestions, not official validation, and may not include every local administrative unit. You can always type a location manually.",
                            color = colors.MutedText,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box {
                    OutlinedTextField(
                        city,
                        { city = it; citySuggestionExpanded = true; saveGlobal() },
                        Modifier.fillMaxWidth(),
                        label = { Text("City or town (optional)") },
                        singleLine = true
                    )
                    DropdownMenu(
                        expanded = citySuggestionExpanded && cityMatch != null,
                        onDismissRequest = { citySuggestionExpanded = false }
                    ) {
                        cityMatch?.let { match ->
                            DropdownMenuItem(
                                text = { Text("${match.city} → ${match.county} → ${match.district}") },
                                onClick = {
                                    city = match.city
                                    if (county.isBlank()) county = match.county
                                    if (district.isBlank()) district = match.district
                                    citySuggestionExpanded = false
                                    saveGlobal()
                                }
                            )
                        }
                    }
                }
                cityMatch?.let { match ->
                    Text(
                        "Verified suggestion available: ${match.county} • ${match.district}. Choose the suggestion to fill blank fields; you can still edit them.",
                        color = colors.MutedText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(county, { county = it; saveGlobal() }, Modifier.fillMaxWidth(), label = { Text("County / equivalent area (optional)") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(district, { district = it; saveGlobal() }, Modifier.fillMaxWidth(), label = { Text("School district / education authority (optional)") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(school, { school = it; saveGlobal() }, Modifier.fillMaxWidth(), label = { Text("School / institution (optional)") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(grade, { grade = it; saveGlobal() }, Modifier.fillMaxWidth(), label = { Text("General grade / learning level") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(curriculum, { curriculum = it; saveGlobal() }, Modifier.fillMaxWidth(), label = { Text("Curriculum or program (optional)") }, singleLine = true)
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = colors.Surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text("Curriculum-based learning", color = colors.Navy, fontWeight = FontWeight.Bold)
                        Text("When a verified standards dataset is available, Simple Study should prefer district-specific standards, then clearly fall back to verified state/provincial standards or your uploaded school curriculum materials. This build does not yet include verified district curriculum maps for most locations, so it will disclose that limitation rather than invent requirements.", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        Text("Automatic curriculum alignment", color = colors.Navy, fontWeight = FontWeight.Bold)
                        Text("When enabled, location and learning level are used as defaults where verified information supports them. You can still customize individual subjects below.", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (automatic) "Automatic settings enabled" else "Manual subject settings", color = colors.Text)
                            Switch(checked = automatic, onCheckedChange = { automatic = it; saveGlobal() })
                        }
                        TextButton(onClick = {
                            automatic = true
                            subjectNames.forEach { preferences.edit().remove("learning_subject_grade_$it").apply() }
                            saveGlobal()
                        }) { Text("Restore automatic settings") }
                    }
                }
            }
            item {
                Text("Subject-level learning targets", style = MaterialTheme.typography.titleLarge, color = colors.Navy, fontWeight = FontWeight.Bold)
                Text("Set a different grade or level for each subject. Changing one subject does not change the others.", color = colors.MutedText)
            }
            items(subjectNames.filterNot { it == "Driver's Permit" }) { subject ->
                var subjectGrade by remember(subject) {
                    mutableStateOf(preferences.getString("learning_subject_grade_$subject", "") ?: "")
                }
                Card(colors = CardDefaults.cardColors(containerColor = colors.Surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(subject, color = colors.Navy, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = subjectGrade,
                            onValueChange = {
                                subjectGrade = it
                                preferences.edit().putString("learning_subject_grade_$subject", it).apply()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Grade / level for $subject") },
                            placeholder = { Text("Use general level: $grade") },
                            singleLine = true
                        )
                        Text("Leave blank to use your general learning level.", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                if (!isElementary) {
                    Card(colors = CardDefaults.cardColors(containerColor = colors.Surface), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text("Driver's Ed Class", color = colors.Navy, fontWeight = FontWeight.Bold)
                            Text("This is separate from your regular academic grade and does not change the Driver's Permit subject folder.", color = colors.MutedText, style = MaterialTheme.typography.bodySmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("I am currently taking Driver's Ed", modifier = Modifier.weight(1f), color = colors.Text)
                                Checkbox(checked = driverEdClass, onCheckedChange = { driverEdClass = it; saveGlobal() })
                            }
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = colors.LightBlue), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Your choices stay editable", color = colors.Navy, fontWeight = FontWeight.Bold)
                        Text("You can skip personalization, leave fields blank, or return here later. Changing these settings does not delete your study materials or learning progress.", color = colors.MutedText)
                        Button(onClick = onBack, Modifier.fillMaxWidth().padding(top = 10.dp)) { Text("Save and return") }
                        TextButton(onClick = onBack, Modifier.fillMaxWidth()) { Text("Skip for now") }
                    }
                }
            }
        }
    }

    if (showTutorial) {
        AlertDialog(
            onDismissRequest = { showTutorial = false },
            title = { Text("Personalize Your Learning") },
            text = { Text("1. Choose your country and region, then add a city, county, district, or school if you want. Search suggestions appear only where the app has a supported reference; you can always type details manually.\n\n2. Set a general grade or learning level.\n\n3. Keep automatic curriculum alignment on to use verified standards where available. The app must clearly disclose when district-level standards are unavailable and fall back to a verified broader standard or your uploaded school curriculum materials.\n\n4. Set a different level beside each academic subject without changing the others.\n\n5. Driver's Ed Class is a separate optional checkbox for eligible learners; it is not an academic grade and does not rename the Driver's Permit folder.\n\n6. Clear a subject level to use the general level again, or choose Restore automatic settings.\n\nThese settings are optional and can be changed later without deleting your materials or progress.") },
            confirmButton = { TextButton(onClick = { showTutorial = false }) { Text("Got it") } }
        )
    }
}
