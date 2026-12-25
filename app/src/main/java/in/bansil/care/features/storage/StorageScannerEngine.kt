package `in`.bansil.care.features.storage

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class StorageVolumeType(val label: String) {
    INTERNAL("Internal Storage"),
    SD_CARD("External SD Card"),
    USB_OTG("USB Storage")
}

data class DetectedStorageVolume(
    val type: StorageVolumeType,
    val description: String,
    val mediaStoreVolumeName: String?,
    val isAvailable: Boolean
)

enum class StorageFilterTier(val label: String, val minBytes: Long) {
    ALL("All Files", 0L),
    MB_10("> 10 MB", 10L * 1024 * 1024),
    MB_50("> 50 MB", 50L * 1024 * 1024),
    MB_100("> 100 MB", 100L * 1024 * 1024),
    MB_250("> 250 MB", 250L * 1024 * 1024),
    MB_500("> 500 MB", 500L * 1024 * 1024),
    GB_1("> 1 GB", 1024L * 1024 * 1024)
}

enum class StorageSortOption(val label: String) {
    SIZE_DESC("Size (Largest)"),
    NAME_ASC("Name (A–Z)"),
    TYPE_ASC("File Type"),
    DATE_DESC("Last Modified")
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
    val contentUri: Uri?,
    val displayName: String,
    val relativeLocation: String,
    val sizeBytes: Long,
    val lastModifiedSeconds: Long,
    val mimeType: String,
    val category: FileCategory
) {
    fun formattedModifiedDate(): String {
        if (lastModifiedSeconds <= 0L) return "Date unavailable"
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)
        return sdf.format(Date(lastModifiedSeconds * 1000L))
    }
}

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

    fun detectStorageVolumes(): List<DetectedStorageVolume> {
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
        val volumes = sm.storageVolumes

        val internal = volumes.firstOrNull { !it.isRemovable }
        val removableVolumes = volumes.filter { it.isRemovable && it.state == android.os.Environment.MEDIA_MOUNTED }

        val sdVol = removableVolumes.firstOrNull { vol ->
            val desc = vol.getDescription(context).lowercase()
            !desc.contains("usb")
        }
        val usbVol = removableVolumes.firstOrNull { vol ->
            val desc = vol.getDescription(context).lowercase()
            desc.contains("usb")
        } ?: removableVolumes.drop(1).firstOrNull()

        return listOf(
            DetectedStorageVolume(
                type = StorageVolumeType.INTERNAL,
                description = internal?.getDescription(context) ?: "Internal Shared Storage",
                mediaStoreVolumeName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.VOLUME_EXTERNAL_PRIMARY else "external",
                isAvailable = true
            ),
            DetectedStorageVolume(
                type = StorageVolumeType.SD_CARD,
                description = sdVol?.getDescription(context) ?: "Not inserted / Unavailable",
                mediaStoreVolumeName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) sdVol?.mediaStoreVolumeName else null,
                isAvailable = sdVol != null
            ),
            DetectedStorageVolume(
                type = StorageVolumeType.USB_OTG,
                description = usbVol?.getDescription(context) ?: "Not connected / Unavailable",
                mediaStoreVolumeName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) usbVol?.mediaStoreVolumeName else null,
                isAvailable = usbVol != null
            )
        )
    }

    fun scanVolume(volume: DetectedStorageVolume): Flow<ScanProgressEvent> = flow {
        if (!volume.isAvailable) {
            emit(ScanProgressEvent.Completed(0, emptyList()))
            return@flow
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !volume.mediaStoreVolumeName.isNullOrBlank()) {
            MediaStore.Files.getContentUri(volume.mediaStoreVolumeName)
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

        val results = mutableListOf<ScannedFileItem>()
        var scannedCount = 0
        var matchedBytes = 0L
        val ninetyDaysAgoSec = (System.currentTimeMillis() / 1000L) - (90L * 86400L)

        context.contentResolver.query(
            collection,
            projection,
            "${MediaStore.Files.FileColumns.SIZE} > 0",
            null,
            "${MediaStore.Files.FileColumns.SIZE} DESC"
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
                val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "${volume.type.label}/" else volume.type.label
                val uri = ContentUris.withAppendedId(collection, id)

                val category = classifyFile(name, mime, relPath, modSec, ninetyDaysAgoSec)
                results.add(
                    ScannedFileItem(
                        id = id,
                        contentUri = uri,
                        displayName = name,
                        relativeLocation = "$relPath • URI: $uri",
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

        val withDuplicates = flagReliableDuplicates(results)
        emit(ScanProgressEvent.Completed(scannedCount, withDuplicates))
    }

    /**
     * Copies a file into a user-selected SAF directory and verifies exact byte size match.
     * Returns the created destination DocumentFile URI on verified success, or null on failure.
     */
    fun copyFileToSafDirectory(item: ScannedFileItem, targetTreeUri: Uri): Uri? {
        val sourceUri = item.contentUri ?: return null
        val targetDir = DocumentFile.fromTreeUri(context, targetTreeUri) ?: return null
        val destDoc = targetDir.createFile(item.mimeType, item.displayName) ?: return null

        var copiedBytes = 0L
        val success = runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                context.contentResolver.openOutputStream(destDoc.uri)?.use { output ->
                    val buffer = ByteArray(65536)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copiedBytes += read
                    }
                    output.flush()
                }
            }
            copiedBytes > 0L && copiedBytes == item.sizeBytes
        }.getOrDefault(false)

        return if (success) {
            destDoc.uri
        } else {
            runCatching { destDoc.delete() }
            null
        }
    }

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
        fun filterAndSortItems(
            items: List<ScannedFileItem>,
            tier: StorageFilterTier,
            categoryFilter: FileCategory?,
            sortOption: StorageSortOption
        ): List<ScannedFileItem> {
            val filtered = items.filter { item ->
                item.sizeBytes >= tier.minBytes && (categoryFilter == null || item.category == categoryFilter)
            }
            return when (sortOption) {
                StorageSortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
                StorageSortOption.NAME_ASC -> filtered.sortedBy { it.displayName.lowercase() }
                StorageSortOption.TYPE_ASC -> filtered.sortedBy { it.mimeType.lowercase() }
                StorageSortOption.DATE_DESC -> filtered.sortedByDescending { it.lastModifiedSeconds }
            }
        }

        fun filterItems(
            items: List<ScannedFileItem>,
            tier: StorageFilterTier,
            categoryFilter: FileCategory?
        ): List<ScannedFileItem> = filterAndSortItems(items, tier, categoryFilter, StorageSortOption.SIZE_DESC)
    }
}
