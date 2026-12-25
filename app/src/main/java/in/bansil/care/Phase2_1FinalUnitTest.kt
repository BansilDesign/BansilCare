package `in`.bansil.care

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Wifi
import `in`.bansil.care.core.design.animation.WidgetAnimationFrameHelper
import `in`.bansil.care.features.checkup.CheckCategory
import `in`.bansil.care.features.checkup.CheckStatus
import `in`.bansil.care.features.checkup.DiagnosticCheckItem
import `in`.bansil.care.features.checkup.PhoneCheckupEngine
import `in`.bansil.care.features.storage.FileCategory
import `in`.bansil.care.features.storage.ScannedFileItem
import `in`.bansil.care.features.storage.StorageFilterTier
import `in`.bansil.care.features.storage.StorageScannerEngine
import `in`.bansil.care.features.storage.StorageSortOption
import org.junit.Assert.assertEquals
import org.junit.Test

class Phase2_1FinalUnitTest {

    @Test
    fun phoneCheckupScoreIsCalculatedStrictlyFromActualStatuses() {
        val sampleChecks = listOf(
            DiagnosticCheckItem("1", "Wi-Fi", CheckCategory.AUTOMATIC, Icons.Outlined.Wifi, CheckStatus.NORMAL, "", ""),
            DiagnosticCheckItem("2", "Battery", CheckCategory.AUTOMATIC, Icons.Outlined.Wifi, CheckStatus.ISSUE_DETECTED, "", ""),
            DiagnosticCheckItem("3", "NFC", CheckCategory.AUTOMATIC, Icons.Outlined.Wifi, CheckStatus.NOT_SUPPORTED, "", ""),
            DiagnosticCheckItem("4", "Speaker", CheckCategory.INTERACTIVE, Icons.Outlined.Wifi, CheckStatus.NOT_TESTED, "", "")
        )
        val summary = PhoneCheckupEngine.calculateSummary(sampleChecks)
        assertEquals(4, summary.totalCount)
        assertEquals(1, summary.normalCount)
        assertEquals(1, summary.issueCount)
        assertEquals(1, summary.unsupportedCount)
        assertEquals(1, summary.notTestedCount)
        assertEquals(3, summary.completedCount)
    }

    @Test
    fun storageSortOrdersByNameAndSizeAccurately() {
        val items = listOf(
            ScannedFileItem(1L, null, "zebra.mp4", "Movies/", 50_000_000L, 100L, "video/mp4", FileCategory.LARGE_FILE),
            ScannedFileItem(2L, null, "alpha.apk", "Download/", 90_000_000L, 200L, "application/vnd.android.package-archive", FileCategory.APK_INSTALLER)
        )
        val byName = StorageScannerEngine.filterAndSortItems(items, StorageFilterTier.ALL, null, StorageSortOption.NAME_ASC)
        assertEquals("alpha.apk", byName.first().displayName)

        val bySize = StorageScannerEngine.filterAndSortItems(items, StorageFilterTier.ALL, null, StorageSortOption.SIZE_DESC)
        assertEquals("alpha.apk", bySize.first().displayName)
    }

    @Test
    fun widgetAnimationFrameHelperMapsProgressToValidDiscreteFrame() {
        assertEquals(0, WidgetAnimationFrameHelper.toDiscreteFrameIndex(0.0f, totalFrames = 8))
        assertEquals(4, WidgetAnimationFrameHelper.toDiscreteFrameIndex(0.5f, totalFrames = 8))
        assertEquals(7, WidgetAnimationFrameHelper.toDiscreteFrameIndex(1.0f, totalFrames = 8))
    }
}
