package dev.chethiya.spendry

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.chethiya.spendry.data.Category
import dev.chethiya.spendry.data.Entry
import dev.chethiya.spendry.data.Setting
import dev.chethiya.spendry.data.Store
import dev.chethiya.spendry.logic.Every
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class StoreTest {
    private val store = Store.inMemory(InstrumentationRegistry.getInstrumentation().targetContext)
    private fun day(text: String) = LocalDate.parse(text)

    @Test fun repeatingEntriesAreWrittenOnceAlsoAfterMonthsAndAtTheSameMoment() = runBlocking {
        val home = store.dao.allCategories().first { it.name == "Home" }.id
        store.addRepeating(Entry(amount = 90_000, category = home, date = day("2027-01-31")), Every.MONTH, day("2027-01-31"))
        assertEquals(1, store.dao.allEntries().size)
        List(8) { async { store.catchUp(day("2027-05-01")) } }.awaitAll()
        assertEquals(listOf("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30").map(::day), store.dao.allEntries().map { it.date })
        store.dao.removeEntry(store.dao.allEntries()[1].id)
        store.catchUp(day("2027-05-02"))
        assertEquals("a removed one does not come back", 3, store.dao.allEntries().size)
        store.dao.removeRepeat(store.dao.allRepeats().single().id)
        store.catchUp(day("2028-01-01"))
        assertEquals(3, store.dao.allEntries().size)
    }

    @Test fun aRepeatingEntryInTheFutureWaitsForItsDay() = runBlocking {
        val home = store.dao.allCategories().first().id
        store.addRepeating(Entry(amount = 100, category = home, date = day("2027-02-10")), Every.WEEK, day("2027-02-01"))
        assertEquals(0, store.dao.allEntries().size)
        store.catchUp(day("2027-02-10"))
        assertEquals(1, store.dao.allEntries().size)
    }

    @Test fun aUsedCategoryIsHiddenAndAnUnusedOneIsGone() = runBlocking {
        val (used, unused) = store.dao.allCategories()
        store.dao.add(Entry(amount = 100, category = used.id, date = day("2027-01-01")))
        store.remove(used); store.remove(unused)
        val left = store.dao.allCategories()
        assertTrue(left.first { it.id == used.id }.hidden)
        assertFalse(left.any { it.id == unused.id })
        assertEquals(1, store.dao.allEntries().size)
    }

    @Test fun aBackupMovesEverythingAndABrokenOneChangesNothing() = runBlocking {
        val first = store.dao.allCategories().first()
        store.addRepeating(Entry(amount = 100, category = first.id, date = day("2027-01-01"), note = "Tea"), Every.WEEK, day("2027-01-10"))
        store.dao.set(Setting("budget", "5000"))
        val backup = store.backup()
        val other = Store.inMemory(InstrumentationRegistry.getInstrumentation().targetContext)
        other.dao.add(Entry(amount = 7, category = first.id, date = day("2026-01-01")))
        val twice = backup.copy(entries = backup.entries + backup.entries.first().copy(note = "same number again"))
        assertThrows(android.database.sqlite.SQLiteConstraintException::class.java) { runBlocking { other.restore(twice) } }
        assertEquals("nothing changed", 7L, other.dao.allEntries().single().amount)
        other.restore(backup)
        assertEquals(backup, other.backup())
        other.catchUp(day("2027-01-15"))
        assertEquals("the repeating entry goes on", 3, other.dao.allEntries().size)
    }

    @Test fun searchTakesSignsLiterally() = runBlocking {
        val id = store.dao.add(Category(name = "50% off", icon = "bag", color = 0))
        store.dao.add(Entry(amount = 1, category = id, date = day("2027-01-01"), note = "a_b"))
        val model = Model(store) { day("2027-01-01") }
        assertEquals(1, model.search("50%").first().size)
        assertEquals(1, model.search("A_B").first().size)
        assertEquals(0, model.search("a%b").first().size)
        assertEquals(0, model.search("  ").first().size)
    }
}
