package io.github.yashvanth1114.vaultnotes.data

import java.net.URLEncoder

/**
 * The web page a note's names open. What the owner types is turned into an address for every name:
 * - a site known here (Wikipedia, YouTube…): its own way to look up a name; Wikipedia goes straight to the page;
 * - an address with {name} (or %s) in it: the name is put there. {name-} = "virat-kohli", {Name_} = "Virat_Kohli";
 * - the address of one name's page: {name…} is put in its place ([learn]);
 * - any other site: a web search inside that site.
 * Pure functions (unit-tested).
 */
object WebSites {

    /** [direct]: names open as pages of the site itself, not as a web search in it. */
    data class Page(val address: String, val direct: Boolean)

    private val slot = Regex("""\{([Nn])ame([-_+]?)\}""")

    private val known: List<Pair<Regex, String>> = listOf(
        """(?:[a-z-]+\.)?(?:m\.)?(?:wikipedia|wiktionary|wikiquote|wikivoyage)\.org""" to "/w/index.php?title=Special:Search&go=Go&search={name}",
        """(?:www\.|m\.)?youtube\.com""" to "/results?search_query={name}",
        """music\.youtube\.com""" to "/search?q={name}",
        """(?:www\.)?google\.[a-z.]+""" to "/search?q={name}",
        """(?:www\.)?bing\.com""" to "/search?q={name}",
        """(?:www\.)?duckduckgo\.com""" to "/?q={name}",
        """search\.brave\.com""" to "/search?q={name}",
        """(?:www\.|m\.)?imdb\.com""" to "/find/?q={name}",
        """(?:www\.)?github\.com""" to "/search?q={name}",
        """(?:www\.)?reddit\.com""" to "/search/?q={name}",
        """(?:www\.)?amazon\.[a-z.]+""" to "/s?k={name}",
        """(?:www\.)?flipkart\.com""" to "/search?q={name}",
        """[a-z0-9-]+\.fandom\.com""" to "/wiki/Special:Search?query={name}",
    ).map { (host, path) -> Regex(host) to path }

    /** [text] as a web address ("example.com/x" → "https://example.com/x"), or null when it is none. */
    fun address(text: String): String? {
        val t = text.trim()
        if (t.isEmpty() || t.any(Char::isWhitespace)) return null
        val bare = t.replace("%s", "x").replace(slot, "x")
        val l = Links.find(bare).singleOrNull() ?: return null
        if (l.isEmail || l.start != 0 || l.text.trimEnd('/') != bare.trimEnd('/', '.', ',')) return null
        return if (t.startsWith("http://", true) || t.startsWith("https://", true)) t else "https://$t"
    }

    private fun split(address: String): Triple<String, String, String> {
        val scheme = address.substringBefore("://") + "://"
        val rest = address.substringAfter("://")
        val end = rest.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) rest.length else it }
        return Triple(scheme, rest.substring(0, end), rest.substring(end))
    }

    /** The site's name to show: "en.wikipedia.org". */
    fun host(site: String): String = address(site)?.let { split(it).second.removePrefix("www.") } ?: site

    /**
     * What to keep for the [typed] address: an address of one of [names]' own page becomes a pattern for all of them
     * ("site.com/players/virat-kohli" → "site.com/players/{name-}"). Null = not a web address.
     */
    fun learn(typed: String, names: List<String>): String? {
        val a = address(typed)?.replace("%s", "{name}") ?: return null
        if (slot.containsMatchIn(a)) return a
        val (scheme, host, path) = split(a)
        if (known.any { it.first.matches(host.lowercase()) } || path.length < 3) return a
        for (name in names.map { WebNames.words(it) }.distinct().sortedByDescending { it.length }) {
            if (name.length < 3) continue
            val parts = name.split(' ')
            for (join in listOf("-", "_", "+", "%20")) {
                if (parts.size == 1 && join != "-") break
                val written = parts.joinToString(join) { if (join == "%20") encode(it) else it }
                val at = path.indexOf(written, ignoreCase = true)
                if (at < 0) continue
                val before = path.getOrNull(at - 1)
                val after = path.getOrNull(at + written.length)
                if (before?.isLetterOrDigit() == true || after?.isLetterOrDigit() == true) continue
                val rest = path.removeRange(at, at + written.length)
                // "virat-kohli-253802": the number belongs to that one page, so the others can't be made up.
                if (Regex("""\d{3,}""").containsMatchIn(rest)) return a
                val lower = path.substring(at, at + written.length).let { it == it.lowercase() } && written != written.lowercase()
                val n = if (lower) "n" else "N"
                return scheme + host + path.replaceRange(at, at + written.length, "{${n}ame${if (join == "%20") "" else join}}".let { if (it == "{Name}") "{name}" else it })
            }
        }
        return a
    }

    /** The page of [name] on [site] (as kept by [learn]), or null when [site] is no web address. */
    fun page(site: String, name: String): Page? {
        val a = address(site)?.replace("%s", "{name}") ?: return null
        val words = WebNames.words(name)
        if (slot.containsMatchIn(a)) return Page(fill(a, words), true)
        val (scheme, host, _) = split(a)
        val h = host.lowercase()
        val rule = known.firstOrNull { it.first.matches(h) }
            ?: return Page("https://duckduckgo.com/?q=" + encode("site:${h.removePrefix("www.")} $words"), false)
        // "wikipedia.org" is the page for choosing a language.
        val real = if (h in setOf("wikipedia.org", "www.wikipedia.org")) "en.wikipedia.org" else host
        return Page(scheme + real + fill(rule.second, words), true)
    }

    private fun fill(pattern: String, words: String) = slot.replace(pattern) { m ->
        val join = m.groupValues[2]
        // {name} keeps the capitals; only the joined forms tell {name-} and {Name-} apart.
        val w = if (join.isNotEmpty() && m.groupValues[1] == "n") words.lowercase() else words
        if (join.isEmpty()) encode(w) else w.split(' ').joinToString(join) { encode(it) }
    }

    private fun encode(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    /**
     * Where a word with its own web link leads: [target] is an address, or a name to look up on the note's [site].
     * Null when it is a name and the note has no site.
     */
    fun open(target: String, site: String?): Page? = address(target)?.let { Page(it, true) } ?: site?.let { page(it, target) }
}
