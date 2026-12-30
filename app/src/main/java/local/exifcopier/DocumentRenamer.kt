package local.exifcopier

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import java.util.Locale

sealed class RenameResult {
    data class Done(val displayName: String) : RenameResult()
    /** MediaStore item the system must let the app modify before it can be renamed. */
    data class NeedsSystemConsent(val mediaUri: Uri, val desiredName: String) : RenameResult()
    data class Failed(val reason: String) : RenameResult()
}

object DocumentRenamer {
    private const val MEDIA_DOCUMENTS_AUTHORITY = "com.android.providers.media.documents"

    /**
     * Renames [uri] after the source name. Every attempt is verified against the provider's real
     * answer; a provider that cannot rename is reported instead of being treated as success.
     * If the target name is already taken the next numbered candidate is tried automatically.
     */
    fun rename(context: Context, uri: Uri, sourceName: String, currentName: String, taken: MutableSet<String>): RenameResult {
        val resolver = context.contentResolver
        var lastReason: String? = null
        repeat(60) {
            val candidate = TargetNaming.next(sourceName, currentName, taken)
            if (candidate == currentName) return RenameResult.Done(currentName)
            try {
                val renamed = DocumentsContract.renameDocument(resolver, uri, candidate)
                if (renamed != null) return RenameResult.Done(ExifRepository.displayName(resolver, renamed))
                lastReason = "文件提供方不支持改名"
            } catch (e: Exception) {
                val message = e.message.orEmpty()
                if (message.contains("exist", true) || message.contains("already", true)) {
                    lastReason = message
                    return@repeat
                }
                lastReason = message.ifBlank { e.javaClass.simpleName }
            }
            // Gallery-backed documents need the system's write consent (Android 11+) instead.
            val mediaUri = mediaStoreUri(uri)
            if (mediaUri != null) {
                if (Build.VERSION.SDK_INT >= 30) return RenameResult.NeedsSystemConsent(mediaUri, candidate)
                return try {
                    val updated = resolver.update(mediaUri,
                        ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, candidate) }, null, null)
                    if (updated > 0) RenameResult.Done(candidate) else RenameResult.Failed(lastReason ?: "无法改名")
                } catch (e: Exception) {
                    RenameResult.Failed(e.message ?: "无法改名")
                }
            }
            return RenameResult.Failed(
                "此照片所在位置不支持改名，请在系统选择器中从「内部存储」文件夹选择照片" +
                    (lastReason?.let { "（$it）" } ?: "")
            )
        }
        return RenameResult.Failed("重名过多，无法生成可用文件名")
    }

    /** Names already present next to [uri]; empty when the provider does not expose the folder. */
    fun siblingNames(resolver: ContentResolver, uri: Uri): Set<String> {
        return try {
            // Document ids of file-system providers look like "primary:DCIM/Camera/IMG.jpg";
            // the part before the last slash is the parent folder. Other schemes are skipped.
            val parentId = derivedParentId(uri) ?: return emptySet()
            val childrenUri = try {
                DocumentsContract.buildChildDocumentsUriUsingTree(uri, parentId)
            } catch (e: Exception) {
                DocumentsContract.buildChildDocumentsUri(uri.authority ?: return emptySet(), parentId)
            }
            val names = HashSet<String>()
            resolver.query(childrenUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
                val column = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (column >= 0 && cursor.moveToNext()) {
                    cursor.getString(column)?.let { names.add(it.lowercase(Locale.ROOT)) }
                }
            }
            names
        } catch (_: Exception) {
            emptySet()
        }
    }

    /** Applies a new display name to a MediaStore item after the user granted write access. */
    fun applyMediaRename(resolver: ContentResolver, mediaUri: Uri, desiredName: String): Boolean {
        val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, desiredName) }
        return resolver.update(mediaUri, values, null, null) > 0
    }

    private fun derivedParentId(uri: Uri): String? {
        val id = try { DocumentsContract.getDocumentId(uri) } catch (e: Exception) { return null }
        if (!id.contains('/')) return null
        return id.substringBeforeLast('/', "")
    }

    private fun mediaStoreUri(uri: Uri): Uri? {
        return try {
            when {
                uri.authority == "media" -> uri
                uri.authority == MEDIA_DOCUMENTS_AUTHORITY -> {
                    val documentId = DocumentsContract.getDocumentId(uri)
                    val kind = documentId.substringBefore(':', "")
                    val id = documentId.substringAfter(':', "").toLongOrNull() ?: return null
                    val base = when (kind) {
                        "image" -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                        "video" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        "audio" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                        else -> MediaStore.Files.getContentUri("external")
                    }
                    ContentUris.withAppendedId(base, id)
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }
}
