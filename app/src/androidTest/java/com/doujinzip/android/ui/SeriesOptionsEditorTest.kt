package com.doujinzip.android.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.*
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.doujinzip.android.R
import com.doujinzip.android.model.*
import com.doujinzip.android.ui.theme.DoujinZipTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class SeriesOptionsEditorTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val books = listOf("A", "B", "C").map { LibraryBook(it, it, locationUri = "", locationName = "", folderUri = "", pages = emptyList(), modifiedAt = 1) }
    private val assignments = mapOf("A" to CustomSeriesAssignment("Target", 0), "B" to CustomSeriesAssignment("Target", 1), "C" to CustomSeriesAssignment("Other", 0))
    @Test fun largeTitleStartsBelowStatusBarOnIndependentSeriesRoute() {
        compose.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        compose.setContent { DoujinZipTheme(fontSizeSp = 28f) { SeriesOptionsEditor("Target", books, assignments, PaddingValues(0.dp),
            onSave = { _, _, _ -> true }, onDone = {}, onCancel = {}, displayTitle = "Edited title") } }
        var top = 0
        compose.activityRule.scenario.onActivity {
            top = androidx.core.view.ViewCompat.getRootWindowInsets(it.window.decorView)!!.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars()).top
        }
        val title = compose.onNodeWithText("Edited title").fetchSemanticsNode().boundsInRoot
        assertTrue("Series title must clear the status bar", title.top >= top)
        val save = compose.onNodeWithText(InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.ui_save)).fetchSemanticsNode().boundsInRoot
        assertEquals("Title and actions share a centered toolbar row", save.center.y, title.center.y, 2f)
        compose.onNodeWithText("Target").assertDoesNotExist()
    }
    @Test fun addAndExcludeStayInDraftUntilSaveAndKeepFiles() {
        val strings = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var saved: List<String>? = null
        var done = false
        compose.setContent { DoujinZipTheme { SeriesOptionsEditor("Target", books, assignments, PaddingValues(0.dp),
            onSave = { baseline, order, _ -> assertEquals(assignments, baseline); saved = order; true }, onDone = { done = true }, onCancel = {}) } }
        compose.onAllNodes(isToggleable())[0].performClick()
        compose.onNodeWithText(strings.getString(R.string.ui_exclude_episodes)).performClick()
        assertNull(saved)
        compose.onNodeWithText(strings.getString(R.string.ui_add_episodes)).performClick()
        compose.onNodeWithText(strings.getString(R.string.ui_save)).assertDoesNotExist()
        compose.onNodeWithText(strings.getString(R.string.ui_cancel)).assertDoesNotExist()
        compose.onNodeWithText(strings.getString(R.string.ui_add_episodes)).assertExists()
        compose.onNodeWithText(strings.getString(R.string.ui_exclude_episodes)).assertDoesNotExist()
        compose.onNodeWithText(strings.getString(R.string.ui_add_episodes) + " ·", substring = true).assertIsNotEnabled()
        compose.onNodeWithText(strings.getString(R.string.ui_return)).assertExists()
        compose.onNodeWithText(strings.getString(R.string.ui_sort)).assertExists()
        compose.onNodeWithText("C").performClick()
        compose.onNodeWithText(strings.getString(R.string.ui_add_episodes) + " ·", substring = true).performClick()
        assertNull(saved)
        compose.onNodeWithText(strings.getString(R.string.ui_save)).performClick()
        assertEquals(listOf("B", "C"), saved)
        assertTrue(done)
        assertEquals(3, books.size)
    }
    @Test fun titleCanBeEditedInsideOptionsAndIsSavedWithTheOrder() {
        val strings = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var savedTitle: String? = null
        compose.setContent { DoujinZipTheme { SeriesOptionsEditor("Target", books, assignments, PaddingValues(0.dp),
            onSave = { _, order, title -> assertEquals(listOf("A", "B"), order); savedTitle = title; true },
            onDone = {}, onCancel = {}) } }
        compose.onNodeWithText("Target").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Renamed target")
        compose.onNodeWithText(strings.getString(R.string.ui_save)).performClick()
        assertEquals("Renamed target", savedTitle)
    }

    @Test fun dragReordersOnlyDraftUntilSave() {
        val strings = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var saves = 0
        compose.setContent { DoujinZipTheme { SeriesOptionsEditor("Target", books, assignments, PaddingValues(0.dp),
            onSave = { _, order, _ -> assertEquals(listOf("B", "A"), order); saves++; true }, onDone = {}, onCancel = {}) } }
        val delta = compose.onNodeWithText("A").fetchSemanticsNode().boundsInRoot.center.y - compose.onNodeWithText("B").fetchSemanticsNode().boundsInRoot.center.y
        compose.onNodeWithText("B").performTouchInput { down(center); advanceEventTime(700); moveBy(Offset(0f, delta * 1.2f)); up() }
        assertEquals(0, saves)
        compose.onNodeWithText(strings.getString(R.string.ui_save)).performClick()
        assertEquals(1, saves)
    }
    @Test fun cancellingAnExcludedEpisodeNeverCallsSave() {
        val strings = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var saves = 0
        var cancelled = false
        compose.setContent { DoujinZipTheme { SeriesOptionsEditor("Target", books, assignments, PaddingValues(0.dp),
            onSave = { _, _, _ -> saves++; true }, onDone = {}, onCancel = { cancelled = true }) } }
        compose.onAllNodes(isToggleable())[0].performClick()
        compose.onNodeWithText(strings.getString(R.string.ui_exclude_episodes)).performClick()
        compose.onNodeWithText(strings.getString(R.string.ui_cancel)).performClick()
        assertEquals(0, saves); assertTrue(cancelled)
        assertEquals(2, assignments.count { it.value.name == "Target" })
    }

    @Test fun selectAllCanClearOrExcludeEveryCurrentEpisode() {
        val strings = InstrumentationRegistry.getInstrumentation().targetContext.resources
        var saved: List<String>? = null
        compose.setContent { DoujinZipTheme { SeriesOptionsEditor("Target", books, assignments, PaddingValues(0.dp),
            onSave = { _, order, _ -> saved = order; true }, onDone = {}, onCancel = {}) } }
        val selectAll = compose.onNodeWithText(strings.getString(R.string.ui_select_all))
        val exclude = compose.onNodeWithText(strings.getString(R.string.ui_exclude_episodes))
        selectAll.performClick()
        exclude.assertIsEnabled()
        compose.onNodeWithText(strings.getString(R.string.ui_deselect_all)).performClick()
        exclude.assertDoesNotExist()
        selectAll.performClick()
        exclude.performClick()
        assertNull(saved)
        compose.onNodeWithText(strings.getString(R.string.ui_save)).performClick()
        assertEquals(emptyList<String>(), saved)
    }

    @Test fun episodeSearchUsesGalleryFacetsAndPreservesHiddenSelections() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val strings = context.resources
        val candidates = books + listOf(
            books[0].copy(id = "D", title = "Find me", metadata = LibraryMetadata(artists = listOf("Alice"), tags = listOf("full color"))),
            books[0].copy(id = "E", title = "Other candidate", metadata = LibraryMetadata(artists = listOf("Bob"))))
        var saved: List<String>? = null
        compose.setContent {
            val themed = remember { android.view.ContextThemeWrapper(context, R.style.Theme_DoujinZip) }
            CompositionLocalProvider(androidx.compose.ui.platform.LocalContext provides themed) {
                DoujinZipTheme(fontSizeSp = 24f) { SeriesOptionsEditor("Target", candidates, assignments, PaddingValues(24.dp, 0.dp),
                    onSave = { _, order, _ -> saved = order; true }, onDone = {}, onCancel = {}) }
            }
        }
        compose.onNodeWithText(strings.getString(R.string.ui_add_episodes)).performClick()
        compose.onNodeWithText("C").performClick()
        compose.onNode(hasSetTextAction()).performClick().performTextInput("artist:Alice, tag:full_color")
        compose.onNodeWithTag("search-editor").assertDoesNotExist()
        compose.onNodeWithTag("search-history-list").assertDoesNotExist()
        compose.onNodeWithText("Other candidate").assertDoesNotExist()
        compose.onNodeWithText("C").assertDoesNotExist()
        compose.onNode(hasSetTextAction()).performImeAction()
        val selectAll = compose.onNodeWithText(strings.getString(R.string.ui_select_all))
        val add = compose.onNodeWithText(strings.getString(R.string.ui_add_episodes) + " ·", substring = true)
        selectAll.performClick()
        compose.onNodeWithText(strings.getString(R.string.ui_deselect_all)).performClick()
        add.assertTextContains(strings.getString(R.string.ui_selected, 1), substring = true)
        selectAll.performClick()
        add.assertTextContains(strings.getString(R.string.ui_selected, 2), substring = true)
        compose.onNodeWithText(strings.getString(R.string.ui_add_episodes) + " ·", substring = true).performClick()
        compose.onNodeWithText(strings.getString(R.string.ui_save)).performClick()
        assertEquals(listOf("A", "B", "C", "D"), saved)
    }
}
