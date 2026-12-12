package dev.bolokit

/**
 * Reads one string field (such as "text" or "partial") from the small JSON
 * objects that Vosk returns. It avoids pulling in a JSON library, so the
 * engine code also runs on a plain JVM for tests.
 */
internal object VoskJson {

    fun field(json: String, name: String): String {
        val key = "\"" + name + "\""
        var i = json.indexOf(key)
        if (i < 0) return ""
        i += key.length
        // Skip spaces and the colon.
        while (i < json.length && (json[i].isWhitespace() || json[i] == ':')) i++
        if (i >= json.length || json[i] != '"') return ""
        i++
        val out = StringBuilder()
        while (i < json.length) {
            val c = json[i]
            when {
                c == '"' -> return out.toString().trim()
                c == '\\' && i + 1 < json.length -> {
                    val n = json[i + 1]
                    when (n) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> out.append('\r')
                        'b' -> out.append('\b')
                        'f' -> out.append('\u000C')
                        'u' -> {
                            if (i + 5 < json.length) {
                                val hex = json.substring(i + 2, i + 6)
                                hex.toIntOrNull(16)?.let { out.append(it.toChar()) }
                                i += 4
                            }
                        }
                        else -> out.append(n) // \" \\ \/
                    }
                    i += 2
                    continue
                }
                else -> out.append(c)
            }
            i++
        }
        return out.toString().trim()
    }
}
