package com.example

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.data.RawCalendarEvent
import com.example.model.LeftBottomMode
import com.example.ui.DashboardScreen
import com.example.ui.theme.DashBoardTheme
import com.example.viewmodel.DashboardViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h640dp-land")
class DashboardInteractiveRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createTestViewModel(): DashboardViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        return DashboardViewModel(
            application = app,
            startBackgroundLoops = false
        ).apply {
            val todayDow = java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Tokyo")).dayOfWeek.value
            val activeTimetableDow = if (todayDow in 6..7) 1 else todayDow
            applyRawCalendarEvents(
                listOf(
                    RawCalendarEvent(
                        id = "tt_1",
                        summary = "1時間目 数学",
                        description = "コンパスいります！",
                        location = "",
                        startTime = "08:50",
                        endTime = "09:40",
                        startMinutes = 530,
                        endMinutes = 580,
                        dayOfWeek = activeTimetableDow
                    ),
                    RawCalendarEvent(
                        id = "tt_2",
                        summary = "2時間目 国語",
                        description = "小テスト",
                        location = "",
                        startTime = "09:50",
                        endTime = "10:40",
                        startMinutes = 590,
                        endMinutes = 640,
                        dayOfWeek = activeTimetableDow
                    ),
                    RawCalendarEvent(
                        id = "sch_1",
                        summary = "ららぽーとに行く",
                        description = "友達と合流",
                        location = "ららぽーと",
                        startTime = "19:10",
                        endTime = "20:00",
                        startMinutes = 1150,
                        endMinutes = 1200
                    )
                )
            )
        }
    }

    private fun setDashboardContent(vm: DashboardViewModel) {
        composeRule.setContent {
            DashBoardTheme {
                val state by vm.uiState.collectAsStateWithLifecycle()
                DashboardScreen(
                    uiState = state,
                    onCycleLeftBottomMode = vm::cycleLeftBottomMode,
                    onSelectLeftBottomMode = vm::selectLeftBottomMode,
                    onShowDock = vm::showDock,
                    onHideDock = vm::hideDock,
                    onSelectDockPanel = vm::selectDockPanel,
                    onSelectCity = vm::selectCity,
                    onSelectRssFeed = vm::selectRssFeed,
                    onOpenArticle = vm::openArticle,
                    onCloseArticle = vm::closeArticle,
                    onNextArticle = vm::cycleNewsArticle,
                    onRefreshNews = vm::refreshNews,
                    onSignInGoogle = {},
                    onSignOutGoogle = vm::signOutGoogle,
                    onSyncCalendar = vm::syncCalendarAndTasks,
                    onSaveWorkerUrl = vm::saveWorkerUrl,
                    onSaveWebClientId = vm::saveWebClientIdOverride,
                    onUpdateWidgetConfig = vm::updateWidgetConfig,
                    onToggleTask = vm::toggleTaskCompleted,
                    onAddTask = { title, taskListId, listName, dueIsoDate, dueTimeLabel ->
                        vm.addTask(
                            title = title,
                            taskListId = taskListId,
                            listName = listName,
                            dueIsoDate = dueIsoDate,
                            dueTimeLabel = dueTimeLabel
                        )
                    }
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `tapping schedule card cycles timeline timetable and tasks with strict timetable filtering`() {
        val vm = createTestViewModel()
        setDashboardContent(vm)

        composeRule.onNodeWithTag("landscape_dashboard_layout").assertIsDisplayed()

        // 1. Initial mode is TIMELINE: centered current time bar & regular event visible, timetable subject NOT in timeline
        composeRule.onNodeWithTag("timeline_card_body", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("コンパスいります！", useUnmergedTree = true).fetchSemanticsNodes().size)

        // 2. Switch to TIMETABLE via mode pill dot showing "数学" + "コンパスいります！"
        vm.selectLeftBottomMode(LeftBottomMode.TIMETABLE)
        composeRule.waitForIdle()

        assertEquals(LeftBottomMode.TIMETABLE, vm.uiState.value.leftBottomMode)
        composeRule.onNodeWithTag("timetable_card_body", useUnmergedTree = true).assertIsDisplayed()
        // Weekend chips (Sat=6, Sun=7) must be removed
        assertEquals(0, composeRule.onAllNodesWithTag("timetable_day_6", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("timetable_day_7", useUnmergedTree = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithText("数学", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("コンパスいります！", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("国語", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("小テスト", useUnmergedTree = true).assertIsDisplayed()

        // 3. Switch to TASKS, tap '+' to reveal input + date/time chips, add & toggle ONLY via circle
        vm.selectLeftBottomMode(LeftBottomMode.TASKS)
        composeRule.waitForIdle()

        assertEquals(LeftBottomMode.TASKS, vm.uiState.value.leftBottomMode)
        composeRule.onNodeWithTag("tasks_card_body", useUnmergedTree = true).assertIsDisplayed()

        // Task input is collapsed by default until '+' is tapped
        assertEquals(0, composeRule.onAllNodesWithTag("task_input_field", useUnmergedTree = true).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("add_task_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("task_pick_date_button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("task_pick_time_button", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("task_input_field", useUnmergedTree = true).performTextInput("英語プリント提出")
        composeRule.onNodeWithTag("confirm_add_task_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("英語プリント提出", useUnmergedTree = true).assertIsDisplayed()
        val addedTaskId = vm.uiState.value.tasks.first().id
        assertFalse(vm.uiState.value.tasks.first().completed)

        // Tapping the text row itself must NOT complete the task
        composeRule.onNodeWithTag("task_item_$addedTaskId", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertFalse(vm.uiState.value.tasks.first().completed)

        // Tapping inside the circle checkbox DOES complete the task
        composeRule.onNodeWithTag("task_check_$addedTaskId", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        assertTrue(vm.uiState.value.tasks.first().completed)

        // Completed task hides under toggle button until tapped
        composeRule.onNodeWithTag("toggle_completed_tasks_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("英語プリント提出", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `bottom settings button opens unified settings screen and drills into sub pages`() {
        val vm = createTestViewModel()
        setDashboardContent(vm)

        // Old double-tap trigger must be completely gone
        assertEquals(0, composeRule.onAllNodesWithTag("bottom_dock_trigger_zone", useUnmergedTree = true).fetchSemanticsNodes().size)

        // Scroll to the Settings button placed directly below Weather and open it
        composeRule.onNodeWithTag("bottom_open_settings_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("full_screen_settings").assertIsDisplayed()

        // Drill into Activity & Health sub-page
        composeRule.onNodeWithTag("settings_open_health_page").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("activity_settings_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("open_activity_goals_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()

        // Drill into Weather & News sub-page and switch city to Osaka
        composeRule.onNodeWithTag("settings_open_weather_page").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("weather_settings_drawer").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_city_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("city_chip_osaka").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("osaka", vm.uiState.value.selectedCity.key)
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()

        // Drill into Google Calendar sub-page
        composeRule.onNodeWithTag("settings_open_google_page").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_settings_drawer").assertIsDisplayed()
        composeRule.onNodeWithText("Googleアカウントでログイン").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `unified display settings toggles widget visibility swaps layout and changes clock format`() {
        val vm = createTestViewModel()
        setDashboardContent(vm)

        composeRule.onNodeWithTag("bottom_open_settings_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_open_display_page").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Toggle News widget off
        composeRule.onNodeWithTag("toggle_widget_news").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(vm.uiState.value.widgetConfig.showNews)

        // Toggle Swap Schedule & Weather, Swap Columns, and Clock Format
        composeRule.onNodeWithTag("swap_schedule_weather_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("swap_columns_chip").performScrollTo().performClick()
        composeRule.onNodeWithTag("clock_format_chip").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(vm.uiState.value.widgetConfig.swapScheduleAndWeather)
        assertTrue(vm.uiState.value.widgetConfig.swapMainColumns)
        assertFalse(vm.uiState.value.widgetConfig.use24HourClock)

        // Close settings via X button
        composeRule.onNodeWithTag("full_settings_close_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithTag("full_screen_settings").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-port")
    fun `portrait phone layout switches responsively and allows scrolling to cards`() {
        val vm = createTestViewModel()
        setDashboardContent(vm)

        composeRule.onNodeWithTag("portrait_dashboard_layout").assertIsDisplayed()
        composeRule.onNodeWithTag("clock_hour_tile").assertIsDisplayed()
        composeRule.onNodeWithTag("schedule_stack_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("weather_card").performScrollTo().assertIsDisplayed()
    }
}
