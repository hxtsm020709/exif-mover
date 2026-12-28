package local.exifcopier

import java.util.Locale

object TargetNaming {
    /** Copies only the source base name and keeps each target's own extension. */
    fun next(sourceName: String, targetName: String, used: MutableSet<String>): String {
        val base = sourceName.substringBeforeLast('.', sourceName).ifBlank { "照片" }
        val extension = if ('.' in targetName) "." + targetName.substringAfterLast('.') else ""
        var number = 0
        while (true) {
            val suffix = if (number == 0) "" else "($number)"
            val candidate = base + suffix + extension
            if (used.add(candidate.lowercase(Locale.ROOT))) return candidate
            number++
        }
    }
}
