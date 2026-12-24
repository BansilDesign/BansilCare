package `in`.bansil.care

import android.net.Uri
import `in`.bansil.care.features.storage.FileCategory
import `in`.bansil.care.features.storage.ScannedFileItem
import `in`.bansil.care.features.storage.StorageFilterTier
import `in`.bansil.care.features.storage.StorageScannerEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageFilterUnitTest {

    @Test
    fun fileSizeFilterAccuratelyFiltersThresholdTiers() {
        val dummyUri = Uri.EMPTY
        val sample = listOf(
            ScannedFileItem(1L, dummyUri, "small.txt", "Download/", 5L * 1024 * 1024, 1000L, "text/plain", FileCategory.DOWNLOAD),
            ScannedFileItem(2L, dummyUri, "app.apk", "Download/", 60L * 1024 * 1024, 1000L, "application/vnd.android.package-archive", FileCategory.APK_INSTALLER),
            ScannedFileItem(3L, dummyUri, "movie.mp4", "Movies/", 1_200L * 1024 * 1024, 1000L, "video/mp4", FileCategory.LARGE_FILE)
        )

        assertEquals(3, StorageScannerEngine.filterItems(sample, StorageFilterTier.ALL, null).size)
        assertEquals(2, StorageScannerEngine.filterItems(sample, StorageFilterTier.MB_50, null).size)
        assertEquals(1, StorageScannerEngine.filterItems(sample, StorageFilterTier.GB_1, null).size)
        assertEquals(1, StorageScannerEngine.filterItems(sample, StorageFilterTier.ALL, FileCategory.APK_INSTALLER).size)
    }
}