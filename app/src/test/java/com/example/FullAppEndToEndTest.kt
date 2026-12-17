package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-420dpi")
class FullAppEndToEndTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("saved_accounts_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        java.io.File(context.filesDir, "saved_accounts_store.json").delete()
    }

    @Test
    fun `full ui navigation drawer multi-account layout and calculator flow works`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("saved_accounts_prefs", Context.MODE_PRIVATE)
        val seeded = JSONArray().apply {
            put(JSONObject().apply {
                put("uid", "uid_1")
                put("email", "first@gmail.com")
                put("displayName", "First Account")
                put("photoUrl", "")
                put("lastUsedAt", 1000L)
            })
            put(JSONObject().apply {
                put("uid", "uid_2")
                put("email", "second@gmail.com")
                put("displayName", "Second Account")
                put("photoUrl", "")
                put("lastUsedAt", 2000L)
            })
        }
        prefs.edit().putString("accounts_json", seeded.toString()).commit()
        java.io.File(context.filesDir, "saved_accounts_store.json").writeText(seeded.toString())

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeTestRule.waitUntil(timeoutMillis = 10_000) {
                composeTestRule.onAllNodesWithTag("add_transaction_fab").fetchSemanticsNodes().isNotEmpty()
            }

            // 1. Open Tracker Add dialog -> Mini Calculator -> compute 250 + 150 = 400 -> Apply
            composeTestRule.onNodeWithTag("add_transaction_fab").assertIsDisplayed().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("tracker_amount_input").assertIsDisplayed().performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("amount_calculator_button").assertIsDisplayed().performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("calc_btn_2").performClick()
            composeTestRule.onNodeWithTag("calc_btn_5").performClick()
            composeTestRule.onNodeWithTag("calc_btn_0").performClick()
            composeTestRule.onNodeWithTag("calc_btn_plus").performClick()
            composeTestRule.onNodeWithTag("calc_btn_1").performClick()
            composeTestRule.onNodeWithTag("calc_btn_5").performClick()
            composeTestRule.onNodeWithTag("calc_btn_0").performClick()
            composeTestRule.onNodeWithTag("calc_btn_equals").performClick()
            composeTestRule.onNodeWithTag("calc_apply_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("400", substring = true).assertIsDisplayed()

            composeTestRule.onNodeWithText("Cancel").performClick()
            composeTestRule.waitForIdle()

            // 2. Navigate all 5 bottom navigation tabs
            composeTestRule.onNodeWithText("Notebook").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("add_note_fab").assertIsDisplayed()

            composeTestRule.onNodeWithText("Account").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("add_person_fab").assertIsDisplayed()

            composeTestRule.onNodeWithText("Bazar").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("add_bazar_item_fab").assertIsDisplayed()

            composeTestRule.onNodeWithText("Budget").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("add_expense_fab").assertIsDisplayed()

            composeTestRule.onNodeWithText("Tracker").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("add_transaction_fab").assertIsDisplayed()

            // 3. Open Drawer and verify multi-account list, grouped Cloud & Local side-by-side buttons, and App Info
            composeTestRule.onNodeWithContentDescription("Menu Options").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                composeTestRule.onAllNodesWithTag("saved_account_row_uid_1").fetchSemanticsNodes().isNotEmpty()
            }
            // Allow AnimatedVisibility(slideInHorizontally) in Dialog to settle cleanly
            composeTestRule.mainClock.advanceTimeBy(500)
            composeTestRule.waitForIdle()

            val uid1Bounds = composeTestRule.onNodeWithTag("saved_account_row_uid_1").performScrollTo().getUnclippedBoundsInRoot()
            assertTrue("saved_account_row_uid_1 should have positive bounds: $uid1Bounds", uid1Bounds.right > uid1Bounds.left && uid1Bounds.bottom > uid1Bounds.top)
            val uid2Bounds = composeTestRule.onNodeWithTag("saved_account_row_uid_2").performScrollTo().getUnclippedBoundsInRoot()
            assertTrue("saved_account_row_uid_2 should have positive bounds: $uid2Bounds", uid2Bounds.right > uid2Bounds.left && uid2Bounds.bottom > uid2Bounds.top)
            composeTestRule.onNodeWithTag("drawer_add_switch_account_button").performScrollTo()

            composeTestRule.onNodeWithTag("drawer_cloud_group_card", useUnmergedTree = true).performScrollTo()
            val cloudBackupBounds = composeTestRule.onNodeWithTag("drawer_cloud_backup_button").performScrollTo().getUnclippedBoundsInRoot()
            val cloudRestoreBounds = composeTestRule.onNodeWithTag("drawer_cloud_restore_button").performScrollTo().getUnclippedBoundsInRoot()
            assertTrue(
                "Cloud Backup button should be left of Cloud Restore button ($cloudBackupBounds vs $cloudRestoreBounds)",
                cloudBackupBounds.left < cloudRestoreBounds.left
            )
            assertTrue(
                "Cloud Backup and Restore should share the same horizontal row ($cloudBackupBounds vs $cloudRestoreBounds)",
                cloudBackupBounds.top < cloudRestoreBounds.bottom && cloudRestoreBounds.top < cloudBackupBounds.bottom
            )

            composeTestRule.onNodeWithTag("drawer_local_storage_group_card", useUnmergedTree = true).performScrollTo()
            val localBackupBounds = composeTestRule.onNodeWithTag("drawer_local_backup_button").performScrollTo().getUnclippedBoundsInRoot()
            val localRestoreBounds = composeTestRule.onNodeWithTag("drawer_local_restore_button").performScrollTo().getUnclippedBoundsInRoot()
            assertTrue(
                "Local Backup button should be left of Local Restore button ($localBackupBounds vs $localRestoreBounds)",
                localBackupBounds.left < localRestoreBounds.left
            )
            assertTrue(
                "Local Backup and Restore should share the same horizontal row ($localBackupBounds vs $localRestoreBounds)",
                localBackupBounds.top < localRestoreBounds.bottom && localRestoreBounds.top < localBackupBounds.bottom
            )

            composeTestRule.onNodeWithTag("drawer_tools_group_card", useUnmergedTree = true).performScrollTo()
            composeTestRule.onNodeWithText("Firebase & App Info").performScrollTo().performClick()
            composeTestRule.mainClock.advanceTimeBy(500)
            composeTestRule.waitForIdle()
            val pkgNode = composeTestRule.onNodeWithText("com.aistudio.meneger2.hridoy").performScrollTo().getUnclippedBoundsInRoot()
            assertTrue("Package name should render cleanly: $pkgNode", pkgNode.bottom > pkgNode.top)
            val projNode = composeTestRule.onNodeWithText("master-63").performScrollTo().getUnclippedBoundsInRoot()
            assertTrue("Firebase project id should render cleanly: $projNode", projNode.bottom > projNode.top)
            composeTestRule.onNodeWithTag("app_info_sha1_row").performScrollTo()
            composeTestRule.onNodeWithTag("app_info_sha256_row").performScrollTo()
            assertTrue(composeTestRule.onAllNodesWithTag("app_info_version_row").fetchSemanticsNodes().isEmpty())
            assertTrue(composeTestRule.onAllNodesWithTag("app_info_build_row").fetchSemanticsNodes().isEmpty())
            assertTrue(composeTestRule.onAllNodesWithTag("app_info_profile_row").fetchSemanticsNodes().isEmpty())
            assertTrue(composeTestRule.onAllNodesWithTag("app_info_web_client_row").fetchSemanticsNodes().isEmpty())
            composeTestRule.onNodeWithText("Meneger2.0 • Personal finance Meneger").assertExists()
            composeTestRule.onNodeWithText("Hridoy Hasan Yeasin").assertExists()
        }

        // 4. Re-open MainActivity fresh and verify both saved accounts still persist in the drawer
        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.waitUntil(timeoutMillis = 10_000) {
                composeTestRule.onAllNodesWithTag("add_transaction_fab").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithContentDescription("Menu Options").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                composeTestRule.onAllNodesWithTag("saved_account_row_uid_1").fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.mainClock.advanceTimeBy(500)
            composeTestRule.waitForIdle()
            val reopenedUid1 = composeTestRule.onNodeWithTag("saved_account_row_uid_1").performScrollTo().getUnclippedBoundsInRoot()
            val reopenedUid2 = composeTestRule.onNodeWithTag("saved_account_row_uid_2").performScrollTo().getUnclippedBoundsInRoot()
            assertTrue(reopenedUid1.right > reopenedUid1.left && reopenedUid1.bottom > reopenedUid1.top)
            assertTrue(reopenedUid2.right > reopenedUid2.left && reopenedUid2.bottom > reopenedUid2.top)
        }
    }
}
