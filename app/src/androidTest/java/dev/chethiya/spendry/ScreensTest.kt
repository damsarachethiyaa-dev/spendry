package dev.chethiya.spendry

import android.graphics.Bitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.chethiya.spendry.data.Entry
import dev.chethiya.spendry.data.Setting
import dev.chethiya.spendry.data.Store
import dev.chethiya.spendry.logic.Every
import dev.chethiya.spendry.ui.SpendryApp
import dev.chethiya.spendry.ui.SpendryTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.util.Locale

/** Taps through the real screens, with a database in memory and a calendar that always says 18 March 2027. */
@RunWith(AndroidJUnit4::class)
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today = LocalDate.parse("2027-03-18")
    private val store = Store.inMemory(context)

    @Before fun open() {
        Locale.setDefault(Locale.US)
        runBlocking { store.dao.set(Setting("currency", "LKR")) }
    }

    private fun start() {
        rule.runOnUiThread { rule.activity.window.setDecorFitsSystemWindows(false) }
        val model = Model(store) { today }
        rule.setContent { SpendryTheme { SpendryApp(model) } }
        waitFor("March")
    }
    private fun waitFor(text: String) = rule.waitUntil(5000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun waitGone(text: String) = rule.waitUntil(5000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }
    private fun text(text: String): SemanticsNodeInteraction = rule.onAllNodesWithText(text).onFirst()
    private fun button(name: String) = rule.onNodeWithContentDescription(name)
    private fun type(keys: String) = keys.forEach { if (it == '.') button("Decimal point").performClick() else text("$it").performClick() }
    private fun find(text: String) = rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(text, substring = true))
    /** The words must be white. Text that is there but black on black once passed every other test. */
    private fun readable(name: String) {
        val pixels = text(name).captureToImage().toPixelMap()
        val bright = (0 until pixels.width).sumOf { x -> (0 until pixels.height).count { y -> pixels[x, y].luminance() > 0.7f } }
        assertTrue("$name cannot be read", bright > pixels.width * pixels.height / 25)
    }
    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(450)
        val picture = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(context.getExternalFilesDir(null), "$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun addChangeRemoveAndBringBack() {
        start()
        text("Nothing yet in March").assertIsDisplayed()
        button("Add entry").performClick()
        waitFor("Type an amount")
        text("Type an amount").assertIsNotEnabled()
        type("1250.5")
        text("Choose a category").assertIsNotEnabled()
        text("Groceries").performClick()
        rule.onNodeWithContentDescription("Note").performTextInput("Rice and dal")
        text("Add").performClick()
        waitFor("Rice and dal")
        waitFor("LKR\u00A01,250.50")
        text("Rice and dal").performClick()
        waitFor("Save")
        // The number pad is there again, because the keyboard from the note has closed by itself.
        rule.waitUntil(3000) { rule.onAllNodesWithContentDescription("Delete digit").fetchSemanticsNodes().isNotEmpty() }
        button("Delete digit").performClick(); button("Delete digit").performClick()
        text("Save").performClick()
        waitFor("LKR\u00A01,250")
        waitGone("LKR\u00A01,250.50")
        text("Rice and dal").performClick()
        waitFor("Save")
        button("Remove entry").performClick()
        waitFor("Undo")
        waitFor("Nothing yet in March")
        text("Undo").performClick()
        waitFor("Rice and dal")
    }

    @Test fun incomeRepeatsAndBudget() {
        start()
        button("Add entry").performClick()
        waitFor("Income")
        text("Income").performClick()
        type("5000")
        text("Salary").performClick()
        button("Repeat: never").performClick()
        text("Every month").performClick()
        text("Add").performClick()
        waitFor("+LKR\u00A05,000")
        text("Budgets").performClick()
        text("Set a budget for the month").performClick()
        rule.onNodeWithText("Each month, in LKR").performTextInput("14000")
        text("Save").performClick()
        waitFor("LKR\u00A014,000 left")
        text("Month").performClick()
        // 14 days are left in March, today included.
        waitFor("spent. LKR\u00A014,000 left, that is LKR\u00A01,000 a day")
        button("Settings").performClick()
        waitFor("Every month, next Sun 18 Apr")
        text("Salary").performClick()
        text("Stop").performClick()
        waitGone("Every month, next Sun 18 Apr")
    }

    @Test fun ownCategory() {
        start()
        button("Settings").performClick()
        waitFor("Categories")
        text("Categories").performClick()
        waitFor("Add expense category")
        find("Add expense category"); text("Add expense category").performClick()
        waitFor("New category")
        rule.onNodeWithText("Name").performTextInput("groceries")
        waitFor("There is already a category with this name.")
        rule.onNodeWithText("groceries").performTextInput(" for the cat")
        waitGone("There is already a category with this name.")
        button("pet").performScrollTo().performClick()
        shot("category")
        text("Save category").performScrollTo().performClick()
        waitFor("Expenses")
        find("groceries for the cat")
        button("Back").performClick(); waitFor("Currency"); button("Back").performClick(); waitFor("March")
        button("Add entry").performClick()
        waitFor("Expense")
        find("groceries for the cat")
    }

    @Test fun allPagesWithAFullLife() {
        runBlocking { fill() }
        start()
        shot("home")
        readable("March")
        // Like a real finger: the screen has time to answer between two moves.
        val bars = rule.onNodeWithContentDescription("Spending by day", substring = true)
        fun day(day: Int) = bars.fetchSemanticsNode().size.let { androidx.compose.ui.geometry.Offset(it.width * (day - 0.5f) / 31, it.height / 2f) }
        bars.performTouchInput { down(day(1)) }
        for (n in 2..16) { bars.performTouchInput { moveTo(day(n), 30) }; rule.waitForIdle() }
        waitFor("spent on Tuesday 16 March")
        bars.performTouchInput { moveTo(day(12), 30) }; waitFor("spent on Friday 12 March")
        bars.performTouchInput { moveTo(day(16), 30) }; bars.performTouchInput { up() }
        waitFor("spent on Tuesday 16 March")
        shot("home-day")
        text("Insights").performClick(); waitFor("Where it went"); shot("insights")
        find("Left over"); rule.onAllNodesWithText("Left over").assertCountEquals(1)
        text("Budgets").performClick(); waitFor("By category"); shot("budgets")
        text("Month").performClick(); waitFor("March")
        button("Month before").performClick(); waitFor("February")
        button("Search").performClick(); waitFor("Note or category")
        rule.onNodeWithText("Note or category").performTextInput("coffee")
        rule.waitUntil(3000) { rule.onAllNodesWithText("spent,", substring = true).fetchSemanticsNodes().isNotEmpty() }
        shot("search")
        button("Back").performClick(); waitFor("February"); button("Next month").performClick(); waitFor("March")
        button("Settings").performClick(); waitFor("Your data"); shot("settings")
        text("Currency").performClick(); waitFor("Search"); rule.onAllNodesWithText("Search").onFirst().performTextInput("yen"); waitFor("JPY"); text("JPY").performClick()
        waitFor("JPY, Japanese Yen")
        button("Back").performClick(); waitFor("March")
        button("Add entry").performClick(); waitFor("Expense")
        rule.onNodeWithContentDescription("Decimal point").assertDoesNotExist()
        type("1840"); text("Eating out").performClick(); shot("add")
    }

    /** Six invented months. */
    private suspend fun fill() {
        val ids = store.dao.allCategories().associate { it.name to it.id }
        var seed = 11L
        fun next(most: Int): Int { seed = (seed * 48271) % 2147483647; return (seed % most).toInt() }
        val daily = listOf(Triple("Groceries", 1200 to 5200, listOf("", "", "Market", "Rice and lentils")), Triple("Eating out", 450 to 2400, listOf("Coffee", "Lunch", "", "Pizza with friends")), Triple("Transport", 120 to 900, listOf("", "Bus", "Taxi home")), Triple("Fun", 800 to 2500, listOf("Cinema", "")), Triple("Shopping", 1500 to 6500, listOf("Shoes", "", "Birthday present")))
        for (back in 0L..165) {
            val date = today.minusDays(back)
            repeat(next(4)) {
                val (name, range, notes) = daily[listOf(0, 0, 1, 1, 1, 2, 2, 2, 3, 4)[next(10)]]
                store.dao.add(Entry(amount = (range.first + next(range.second - range.first)) / 10 * 1000L, category = ids[name]!!, date = date, note = notes[next(notes.size)]))
            }
        }
        for ((name, amount, first) in listOf(Triple("Home", 45_000L, "2026-10-01"), Triple("Bills", 6_450L, "2026-10-05"), Triple("Salary", 165_000L, "2026-10-01")))
            store.addRepeating(Entry(amount = amount * 100, category = ids[name]!!, date = LocalDate.parse(first), note = if (name == "Home") "Rent" else if (name == "Bills") "Electricity" else "", income = name == "Salary"), Every.MONTH, today)
        store.dao.set(Setting("budget", "14000000"))
        for ((name, budget) in listOf("Groceries" to 45_000L, "Eating out" to 12_000L, "Transport" to 8_000L)) store.dao.change(store.dao.allCategories().first { it.name == name }.copy(budget = budget * 100))
    }
}
