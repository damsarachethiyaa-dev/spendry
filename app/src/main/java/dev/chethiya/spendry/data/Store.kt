package dev.chethiya.spendry.data

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.chethiya.spendry.logic.Backup
import dev.chethiya.spendry.logic.Every
import java.time.LocalDate

/** Everything that changes the data goes through here. */
class Store(private val database: SpendryDatabase) {
    val dao = database.dao()

    /** Writes the repeating entries that have become due since the last look, also after weeks without opening the app. */
    suspend fun catchUp(today: LocalDate) = database.withTransaction {
        for (repeat in dao.allRepeats()) {
            val due = repeat.every.due(repeat.first, repeat.count, today)
            if (due.isEmpty()) continue
            dao.addNew(due.map { Entry(amount = repeat.amount, category = repeat.category, date = it, note = repeat.note, income = repeat.income, repeat = repeat.id) })
            dao.setCount(repeat.id, repeat.count + due.size)
        }
    }

    suspend fun addRepeating(entry: Entry, every: Every, today: LocalDate) = database.withTransaction {
        dao.add(Repeat(amount = entry.amount, category = entry.category, note = entry.note, income = entry.income, every = every, first = entry.date))
        catchUp(today)
    }

    /** A category with entries is only hidden, so the past stays as it was. */
    suspend fun remove(category: Category) = database.withTransaction {
        if (dao.countEntries(category.id) + dao.countRepeats(category.id) == 0) dao.removeCategory(category.id) else dao.change(category.copy(hidden = true, budget = null))
    }

    suspend fun backup() = database.withTransaction { Backup(dao.allCategories(), dao.allEntries(), dao.allRepeats(), dao.allSettings()) }

    /** Replaces everything, or nothing when the file does not fit together. */
    suspend fun restore(backup: Backup) = database.withTransaction {
        dao.clearEntries(); dao.clearRepeats(); dao.clearCategories(); dao.clearSettings()
        dao.addCategories(backup.categories); dao.addEntries(backup.entries); dao.addRepeats(backup.repeats); dao.addSettings(backup.settings)
    }

    companion object {
        fun open(context: Context): Store = Store(build(Room.databaseBuilder(context, SpendryDatabase::class.java, "spendry.db")))
        fun inMemory(context: Context): Store = Store(build(Room.inMemoryDatabaseBuilder(context, SpendryDatabase::class.java)))

        private fun build(builder: RoomDatabase.Builder<SpendryDatabase>) = builder.addCallback(object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) = START.forEachIndexed { i, (name, icon, color, income) ->
                db.execSQL("insert into categories (name, icon, color, income, position, hidden) values (?, ?, ?, ?, ?, 0)", arrayOf<Any>(name, icon, COLORS[color], if (income) 1 else 0, i))
            }
        }).build()

        val COLORS = listOf(0xFFFF8A5B, 0xFFFFC24B, 0xFF8ED16F, 0xFF46C8A8, 0xFF57B6F2, 0xFF8C9BFF, 0xFFC68BF5, 0xFFF77FB5, 0xFFF26D6D, 0xFFB9B2A8).map { it.toInt() }

        private data class First(val name: String, val icon: String, val color: Int, val income: Boolean = false)
        private val START = listOf(
            First("Groceries", "basket", 2), First("Eating out", "food", 0), First("Transport", "bus", 4), First("Home", "home", 1),
            First("Bills", "bolt", 5), First("Health", "health", 8), First("Shopping", "bag", 7), First("Fun", "film", 6),
            First("Education", "school", 3), First("Other", "other", 9),
            First("Salary", "work", 2, true), First("Gifts", "gift", 7, true), First("Other income", "cash", 9, true),
        )
    }
}
