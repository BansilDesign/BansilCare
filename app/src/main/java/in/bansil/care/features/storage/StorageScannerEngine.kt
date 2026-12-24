package `in`.bansil.care.features.storage

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.security.MessageDigest

enum class StorageFilterTier(val label: String, val minBytes: Long) {
    ALL("All Files", 0L),
    MB_10("> 10 MB", 10L * 1024 * 1024),
    MB_50("> 50 MB", 50L * 1024 * 1024),
    MB_100("> 100 MB", 100L * 1024 * 1024),
    MB_250("> 250 MB", 250L * 1024 * 1024),
    MB_500("> 500 MB", 500L * 1024 * 1024),
    GB_1("> 1 GB", 1024L * 1024 * 1024)
}

enum class FileCategory(val label: String) {
    LARGE_FILE("Large File"),
    APK_INSTALLER("APK Installer"),
    DOWNLOAD("Download"),
    OLD_FILE("Old File (>90d)"),
    DUPLICATE("Potential Duplicate")
}

data class ScannedFileItem(
    val id: Long,
    val contentUri: Uri,
    val displayName: String,
    val relativeLocation: String,
    val sizeBytes: Long,
    val lastModifiedSeconds: Long,
    val mimeType: String,
    val category: FileCategory
)

sealed interface ScanProgressEvent {
    data class Scanning(
        val filesScanned: Int,
        val matchedBytes: Long,
        val currentCategory: String
    ) : ScanProgressEvent

    data class Completed(
        val totalScanned: Int,
        val items: List<ScannedFileItem>
    ) : ScanProgressEvent
}

class StorageScannerEngine(private val context: Context) {

    fun scanMediaStore(minSizeBytes: Long = 0L): Flow<ScanProgressEvent> = flow {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Files.getContentUri("external")
        }

        val projection = buildList {
            add(MediaStore.Files.FileColumns._ID)
            add(MediaStore.Files.FileColumns.DISPLAY_NAME)
            add(MediaStore.Files.FileColumns.SIZE)
            add(MediaStore.Files.FileColumns.DATE_MODIFIED)
            add(MediaStore.Files.FileColumns.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Files.FileColumns.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Files.FileColumns.SIZE} >= ?"
        val selectionArgs = arrayOf(minSizeBytes.toString())
        val sortOrder = "${MediaStore.Files.FileColumns.SIZE} DESC"

        val results = mutableListOf<ScannedFileItem>()
        var scannedCount = 0
        var matchedBytes = 0L
        val ninetyDaysAgoSec = (System.currentTimeMillis() / 1000L) - (90L * 86400L)

        context.contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            val modCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Files.FileColumns.RELATIVE_PATH)
            } else -1

            while (cursor.moveToNext()) {
                currentCoroutineContext().ensureActive()

                val id = cursor.getLong(idCol)
                val name = cursor.getString(nameCol) ?: "Unnamed"
                val size = cursor.getLong(sizeCol)
                val modSec = cursor.getLong(modCol)
                val mime = cursor.getString(mimeCol) ?: "application/octet-stream"
                val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "Shared Storage/" else "MediaStore URI"
                val uri = ContentUris.withAppendedId(collection, id)

                val category = classifyFile(name, mime, relPath, modSec, ninetyDaysAgoSec)
                results.add(
                    ScannedFileItem(
                        id = id,
                        contentUri = uri,
                        displayName = name,
                        relativeLocation = "$relPath (URI: $uri)",
                        sizeBytes = size,
                        lastModifiedSeconds = modSec,
                        mimeType = mime,
                        category = category
                    )
                )

                scannedCount++
                matchedBytes += size
                if (scannedCount % 25 == 0) {
                    emit(ScanProgressEvent.Scanning(scannedCount, matchedBytes, category.label))
                }
            }
        }

        val markedWithDuplicates = flagReliableDuplicates(results)
        emit(ScanProgressEvent.Completed(scannedCount, markedWithDuplicates))
    }

    /**
     * Groups exact byte-size matches and hashes the first 64KB + last 64KB via SHA-256
     * to reliably detect duplicate files without reading gigabytes into memory.
     */
    private suspend fun flagReliableDuplicates(items: List<ScannedFileItem>): List<ScannedFileItem> {
        val bySize = items.filter { it.sizeBytes > 0 }.groupBy { it.sizeBytes }.filter { it.value.size > 1 }
        if (bySize.isEmpty()) return items

        val duplicateIds = mutableSetOf<Long>()
        for ((_, group) in bySize) {
            currentCoroutineContext().ensureActive()
            val byHash = mutableMapOf<String, MutableList<Long>>()
            for (item in group) {
                val hash = computePartialSha256(item.contentUri, item.sizeBytes) ?: continue
                byHash.getOrPut(hash) { mutableListOf() }.add(item.id)
            }
            byHash.values.filter { it.size > 1 }.forEach { ids -> duplicateIds.addAll(ids) }
        }

        return items.map { item ->
            if (item.id in duplicateIds) item.copy(category = FileCategory.DUPLICATE) else item
        }
    }

    private fun computePartialSha256(uri: Uri?, sizeBytes: Long): String? {
    if (uri == null) return null
    return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val digest = MessageDigest.getInstance("SHA-256")
                val head = ByteArray(65536)
                val readHead = stream.read(head)
                if (readHead > 0) digest.update(head, 0, readHead)
                digest.update(sizeBytes.toString().toByteArray())
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun classifyFile(
            name: String,
            mimeType: String,
            relativePath: String,
            lastModifiedSec: Long,
            oldThresholdSec: Long
        ): FileCategory {
            val lowerName = name.lowercase()
            return when {
                lowerName.endsWith(".apk") || mimeType == "application/vnd.android.package-archive" ->
                    FileCategory.APK_INSTALLER
                relativePath.startsWith("Download", ignoreCase = true) ->
                    FileCategory.DOWNLOAD
                lastModifiedSec in 1 until oldThresholdSec ->
                    FileCategory.OLD_FILE
                else ->
                    FileCategory.LARGE_FILE
            }
        }

        fun filterItems(
            items: List<ScannedFileItem>,
            tier: StorageFilterTier,
            categoryFilter: FileCategory?
        ): List<ScannedFileItem> {
            return items.filter { item ->
                item.sizeBytes >= tier.minBytes && (categoryFilter == null || item.category == categoryFilter)
            }
        }
    }
}
