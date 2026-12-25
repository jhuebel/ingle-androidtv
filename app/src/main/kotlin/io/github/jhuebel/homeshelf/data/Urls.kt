package io.github.jhuebel.homeshelf.data

object Urls {
    /** Tidy a typed server address. Returns "" for blank input. */
    fun normalize(input: String, defaultScheme: String): String {
        var url = input.trim()
        if (url.isEmpty()) return ""
        url = when {
            url.startsWith("http://", ignoreCase = true) -> "http://" + url.substring(7)
            url.startsWith("https://", ignoreCase = true) -> "https://" + url.substring(8)
            else -> "$defaultScheme://$url"
        }
        url = url.trimEnd('/')
        return if (url.endsWith(":")) "" else url
    }

    /** True when a dotted version such as "2.38.0" is the minimum or newer. */
    fun versionAtLeast(version: String, minimum: String): Boolean {
        val have = version.split(".")
        val want = minimum.split(".")
        for (i in want.indices) {
            val h = have.getOrNull(i)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
            val w = want[i].toIntOrNull() ?: 0
            if (h != w) return h > w
        }
        return true
    }
}
