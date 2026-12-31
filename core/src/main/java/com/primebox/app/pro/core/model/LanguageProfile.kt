package com.primebox.app.pro.core.model

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import java.util.Locale

/**
 * The languages the user wants content in. Separate from the UI locale.
 * Empty [selected] means "no language filter" (every source allowed).
 */
@Serializable
data class LanguageProfile(
    val selected: List<String> = emptyList(),
    val allowMulti: Boolean = true,
    val fallback: Boolean = true
) {
    /** Cache-key part: the profile that was active when a stream list was fetched. */
    val hash: String
        get() = selected.sorted().joinToString(",") + "|m=$allowMulti|f=$fallback"
}

/** Shared, observable holder for the active language profile (core has no DataStore). */
object LanguageProfileStore {
    private val _profile = MutableStateFlow(LanguageProfile())
    val profile: StateFlow<LanguageProfile> = _profile

    fun set(profile: LanguageProfile) {
        _profile.value = profile
    }

    fun current(): LanguageProfile = _profile.value
}

/** Language code helpers: normalising, display names, keyword auto-tagging, matching. */
object LanguageTags {

    const val MULTI = "multi"

    private val ALIASES: Map<String, String> = mapOf(
        "hi" to "hi", "hin" to "hi", "hindi" to "hi",
        "bn" to "bn", "ben" to "bn", "bengali" to "bn", "bangla" to "bn",
        "ta" to "ta", "tam" to "ta", "tamil" to "ta",
        "te" to "te", "tel" to "te", "telugu" to "te",
        "ml" to "ml", "mal" to "ml", "malayalam" to "ml",
        "kn" to "kn", "kan" to "kn", "kannada" to "kn",
        "mr" to "mr", "mar" to "mr", "marathi" to "mr",
        "pa" to "pa", "pun" to "pa", "punjabi" to "pa",
        "en" to "en", "eng" to "en", "english" to "en",
        "ur" to "ur", "urd" to "ur", "urdu" to "ur",
        "gu" to "gu", "gujarati" to "gu",
        "or" to "or", "odia" to "or", "oriya" to "or",
        "as" to "as", "assamese" to "as",
        "multi" to "multi", "dual" to "multi", "dual-audio" to "multi", "dual audio" to "multi",
        "unknown" to "unknown"
    )

    private val DISPLAY: Map<String, String> = mapOf(
        "hi" to "Hindi", "bn" to "Bengali", "ta" to "Tamil", "te" to "Telugu",
        "ml" to "Malayalam", "kn" to "Kannada", "mr" to "Marathi", "pa" to "Punjabi",
        "en" to "English", "ur" to "Urdu", "gu" to "Gujarati", "or" to "Odia",
        "as" to "Assamese", "multi" to "Multi", "unknown" to "Unknown"
    )

    /** The languages offered in the pickers, in a stable order. */
    val SELECTABLE: List<String> = listOf("hi", "bn", "ta", "te", "ml", "kn", "mr", "pa", "en", "ur")

    fun normalize(raw: String?): String? {
        val clean = raw?.trim()?.lowercase(Locale.US).orEmpty()
        if (clean.isEmpty()) return null
        return ALIASES[clean] ?: clean.take(2).takeIf { it.length == 2 && it.all { c -> c in 'a'..'z' } }
    }

    fun normalizeAll(list: List<String>?): List<String> =
        list.orEmpty().mapNotNull { normalize(it) }.filter { it != "unknown" }.distinct()

    fun displayName(code: String?): String {
        val c = normalize(code) ?: return "Unknown"
        return DISPLAY[c] ?: c.uppercase(Locale.US)
    }

    /** Keyword auto-tag from the scraper id / name / description; falls back to multi. */
    fun autoTag(id: String, name: String, description: String): List<String> {
        val hay = "$id $name $description".lowercase(Locale.US)
        val found = LinkedHashSet<String>()
        if (hay.contains("bollywood") || hay.contains("hindi") || hay.contains("hdhub") ||
            hay.contains("filmyzilla") || hay.contains("desiserial") || hay.contains("moviesmod") ||
            hay.contains("hdmovie") || hay.contains("filmyfly") || hay.contains("uhdmovies") ||
            hay.contains("desi")) found.add("hi")
        if (hay.contains("tamil") || hay.contains("einthusan") || hay.contains("isaimini") ||
            hay.contains("tamilyogi")) found.add("ta")
        if (hay.contains("telugu") || hay.contains("aha")) found.add("te")
        if (hay.contains("malayalam")) found.add("ml")
        if (hay.contains("kannada")) found.add("kn")
        if (hay.contains("bengali") || hay.contains("bangla")) found.add("bn")
        if (hay.contains("punjabi")) found.add("pa")
        if (hay.contains("marathi")) found.add("mr")
        if (hay.contains("english")) found.add("en")
        if (hay.contains("anime")) found.add("ja")
        if (found.isEmpty()) found.add(MULTI)
        return found.toList()
    }

    /** Languages of a scraper, auto-tagged when the manifest had none. */
    fun languagesOf(id: String, name: String, description: String, declared: List<String>?): List<String> {
        val norm = normalizeAll(declared)
        return norm.ifEmpty { autoTag(id, name, description) }
    }

    fun isMultiOrUnknown(languages: List<String>): Boolean {
        if (languages.isEmpty()) return true
        return languages.any { it == MULTI || it == "unknown" }
    }

    /** Does this scraper match the active profile? */
    fun matchesScraper(languages: List<String>, profile: LanguageProfile): Boolean {
        if (profile.selected.isEmpty()) return true
        if (isMultiOrUnknown(languages) && profile.allowMulti) return true
        return languages.any { lang -> profile.selected.any { it.equals(lang, ignoreCase = true) } }
    }
}
