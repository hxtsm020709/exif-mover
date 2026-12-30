package local.exifcopier

import java.util.Locale

object TargetNaming {
    /**
     * Returns the next free file name derived from the source name while keeping the target's
     * own extension. [taken] holds lower-case names that are already occupied (existing files in
     * the folder, names assigned earlier in this batch, or names rejected by the provider). The
     * accepted candidate is added to [taken] so the following call yields the next number.
     */
    fun next(sourceName: String, targetName: String, taken: MutableSet<String>): String {
        val base = sourceName.substringBeforeLast('.', sourceName).ifBlank { "照片" }
        val extension = if ('.' in targetName) "." + targetName.substringAfterLast('.') else ""
        var number = 0
        while (true) {
            val suffix = if (number == 0) "" else "($number)"
            val candidate = base + suffix + extension
            if (taken.add(candidate.lowercase(Locale.ROOT))) return candidate
            number++
        }
    }
}
