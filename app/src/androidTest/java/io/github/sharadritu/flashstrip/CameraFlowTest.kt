package io.github.sharadritu.flashstrip

import android.Manifest
import android.provider.MediaStore
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CameraFlowTest {
    @get:Rule(order = 0) val permission = GrantPermissionRule.grant(Manifest.permission.CAMERA)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForEnabled(tag: String, timeout: Long = 45000) {
        compose.waitUntil(timeout) {
            runCatching {
                    compose.onNodeWithTag(tag).assertIsEnabled()
                    true
                }
                .getOrDefault(false)
        }
    }

    private fun savedCount(): Int =
        compose.activity.contentResolver
            .query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                "${MediaStore.Images.Media.DISPLAY_NAME} LIKE ?",
                arrayOf("Flashstrip_%"),
                null,
            )!!
            .use { it.count }

    private fun completeBooth() {
        // Countdown coroutines use Compose's test clock; CameraX callbacks use real time.
        Pose.entries.forEach { pose ->
            compose.waitUntil(10000) {
                compose
                    .onAllNodesWithText("Photo ${pose.number} of 4")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose.mainClock.advanceTimeBy(3000)
        }
        waitForEnabled("save-photo")
    }

    @Test
    fun captureCompareSaveCancelBoothRetakeAndSaveCollage() {
        val before = savedCount()
        waitForEnabled("shutter")
        compose.onNodeWithTag("browse-looks").performClick()
        compose.onNodeWithTag("catalog-Disposable").performClick()
        compose.onNodeWithTag("shutter").performClick()
        waitForEnabled("save-photo")
        compose.onNodeWithText("Your photo").assertIsDisplayed()
        compose.onNodeWithTag("compare-photo").performClick()
        compose.onNodeWithContentDescription("Original colors").assertExists()
        compose.onNodeWithTag("compare-photo").performClick()
        waitForEnabled("save-photo")
        compose.onNodeWithTag("save-photo").performClick()
        compose.waitUntil(30000) { savedCount() == before + 1 }
        waitForEnabled("save-photo")
        compose.onNodeWithContentDescription("Back to camera").performClick()
        waitForEnabled("shutter")
        compose.onNodeWithTag("mode-Booth").performClick()
        compose.onNodeWithTag("mode-Booth").assertIsSelected()
        waitForEnabled("shutter")
        compose.onNodeWithTag("shutter").performClick()
        compose.waitUntil(5000) {
            compose.onAllNodesWithTag("countdown").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("cancel-capture").performClick()
        compose.mainClock.advanceTimeBy(3500)
        waitForEnabled("shutter")
        compose.onNodeWithText("Your photo booth").assertDoesNotExist()
        compose.onNodeWithTag("shutter").performClick()
        completeBooth()
        compose.onNodeWithText("Your photo booth").assertIsDisplayed()
        compose.onNodeWithTag("edit-Frame").performClick()
        compose.onNodeWithTag("retake-2").performScrollTo().performClick()
        waitForEnabled("shutter")
        compose.onNodeWithTag("shutter").performClick()
        waitForEnabled("save-photo")
        compose.onNodeWithTag("edit-Frame").performClick()
        compose.onNodeWithTag("family-Grid").performScrollTo().performClick()
        compose.onNodeWithTag("edit-panel").performScrollToNode(hasTestTag("border-Pink"))
        compose.onNodeWithTag("border-Pink").performClick()
        compose.onNodeWithTag("edit-Stickers").performClick()
        compose.onNodeWithTag("add-stickers").performClick()
        compose.onNodeWithTag("sticker-pack-Love").performScrollTo().performClick()
        waitForEnabled("sticker-Heart")
        compose.onNodeWithTag("sticker-Heart").performClick()
        compose.onNodeWithTag("edit-Finish").performClick()
        compose.onNodeWithTag("caption").performScrollTo().performTextInput("Saturday together")
        compose.onNodeWithTag("caption").performImeAction()
        waitForEnabled("save-photo")
        compose.onNodeWithTag("save-photo").performClick()
        compose.waitUntil(30000) { savedCount() == before + 2 }
        waitForEnabled("save-photo")
    }

    @Test
    fun cameraIsLargeResetClearsEditsAndRemovedControlsAreAbsent() {
        waitForEnabled("shutter")
        val screen = compose.onNodeWithTag("camera-screen").fetchSemanticsNode().boundsInRoot
        val viewfinder = compose.onNodeWithTag("viewfinder").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(
            "Camera should fill at least 78% of the screen",
            viewfinder.height / screen.height >= .78f,
        )
        compose.onNodeWithTag("mode-Burst").assertDoesNotExist()
        compose.onNodeWithTag("mode-Double").assertDoesNotExist()
        compose.onNodeWithText("Date").assertDoesNotExist()
        compose.onNodeWithTag("browse-looks").performClick()
        compose.onNodeWithTag("catalog-OldPhone").performScrollTo().performClick()
        compose.waitUntil(30000) {
            compose
                .onAllNodesWithContentDescription("Live Old phone preview")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithTag("reset-camera").performClick()
        compose.onNodeWithTag("mode-Photo").assertIsSelected()
        compose.waitUntil(30000) {
            compose
                .onAllNodesWithContentDescription("Live Original preview")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        compose.onNodeWithTag("shutter").performClick()
        waitForEnabled("save-photo")
        compose.onNodeWithTag("edit-Frame").performClick()
        compose.onNodeWithTag("frame-Instant").performScrollTo().performClick()
        compose.onNodeWithTag("edit-Finish").performClick()
        compose.onNodeWithTag("caption").performScrollTo().performTextInput("A caption to reset")
        compose.onNodeWithTag("caption").performImeAction()
        compose.onNodeWithTag("reset-edits").performClick()
        waitForEnabled("save-photo")
        compose.onNodeWithTag("edit-Frame").performClick()
        compose.onNodeWithTag("frame-None").assertIsSelected()
        compose.onNodeWithTag("edit-Finish").performClick()
        compose.onNodeWithTag("caption").assertDoesNotExist()
        compose.onNodeWithText("Date stamp").assertDoesNotExist()
        compose.onNodeWithTag("edit-Looks").performClick()
        compose.onNodeWithContentDescription("Filter strength").performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.SetProgress,
        ) {
            it(0f)
        }
        compose.onNodeWithText("0%").assertExists()
        compose.onNodeWithTag("browse-looks").performClick()
        compose.onNodeWithTag("catalog-Digicam").performClick()
        compose.onNodeWithText("100%").assertExists()
    }
}
