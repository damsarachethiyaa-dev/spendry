package dev.chethiya.spendry.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import dev.chethiya.spendry.logic.Every
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,
    val color: Int,
    val income: Boolean = false,
    val position: Int = 0,
    /** Hidden categories cannot be chosen any more, but old entries keep them. */
    val hidden: Boolean = false,
    /** The monthly limit in hundredths. */
    val budget: Long? = null,
)

@Entity(
    tableName = "entries",
    foreignKeys = [ForeignKey(entity = Category::class, parentColumns = ["id"], childColumns = ["category"])],
    indices = [Index("date"), Index("category"), Index(value = ["repeat", "date"], unique = true)],
)
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val category: Long,
    val date: LocalDate,
    val note: String = "",
    val income: Boolean = false,
    /** The repeating entry that wrote this one. Together with the date it is unique, so none is written twice. */
    val repeat: Long? = null,
)

@Entity(tableName = "repeats", foreignKeys = [ForeignKey(entity = Category::class, parentColumns = ["id"], childColumns = ["category"])], indices = [Index("category")])
data class Repeat(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val category: Long,
    val note: String,
    val income: Boolean,
    val every: Every,
    val first: LocalDate,
    /** How many times it has been written so far. */
    val count: Int = 0,
)

@Entity(tableName = "settings")
data class Setting(@PrimaryKey val name: String, val value: String)

class Converters {
    @TypeConverter fun toDate(day: Long): LocalDate = LocalDate.ofEpochDay(day)
    @TypeConverter fun ofDate(date: LocalDate): Long = date.toEpochDay()
}

@Dao
interface SpendryDao {
    @Query("select * from entries where date between :from and :to order by date desc, id desc")
    fun entries(from: LocalDate, to: LocalDate): Flow<List<Entry>>

    @Query(
        """select e.* from entries e join categories c on c.id = e.category
           where e.note like '%' || :text || '%' escape '\' or c.name like '%' || :text || '%' escape '\' order by e.date desc, e.id desc limit 300""",
    )
    fun search(text: String): Flow<List<Entry>>

    @Query("select * from categories order by position, id") fun categories(): Flow<List<Category>>
    @Query("select * from repeats order by id") fun repeats(): Flow<List<Repeat>>
    @Query("select * from settings") fun settings(): Flow<List<Setting>>

    @Query("select * from entries order by date, id") suspend fun allEntries(): List<Entry>
    @Query("select * from categories order by position, id") suspend fun allCategories(): List<Category>
    @Query("select * from repeats order by id") suspend fun allRepeats(): List<Repeat>
    @Query("select * from settings") suspend fun allSettings(): List<Setting>
    @Query("select count(*) from entries where category = :category") suspend fun countEntries(category: Long): Int
    @Query("select count(*) from repeats where category = :category") suspend fun countRepeats(category: Long): Int

    @Insert suspend fun add(entry: Entry): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addNew(entries: List<Entry>)
    @Update suspend fun change(entry: Entry)
    @Query("delete from entries where id = :id") suspend fun removeEntry(id: Long)
    @Insert suspend fun add(category: Category): Long
    @Update suspend fun change(category: Category)
    @Query("delete from categories where id = :id") suspend fun removeCategory(id: Long)
    @Insert suspend fun add(repeat: Repeat): Long
    @Query("update repeats set count = :count where id = :id") suspend fun setCount(id: Long, count: Int)
    @Query("delete from repeats where id = :id") suspend fun removeRepeat(id: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun set(setting: Setting)
    @Query("delete from settings where name = :name") suspend fun unset(name: String)

    @Insert suspend fun addCategories(all: List<Category>)
    @Insert suspend fun addEntries(all: List<Entry>)
    @Insert suspend fun addRepeats(all: List<Repeat>)
    @Insert suspend fun addSettings(all: List<Setting>)
    @Query("delete from entries") suspend fun clearEntries()
    @Query("delete from repeats") suspend fun clearRepeats()
    @Query("delete from categories") suspend fun clearCategories()
    @Query("delete from settings") suspend fun clearSettings()
}

@Database(entities = [Category::class, Entry::class, Repeat::class, Setting::class], version = 1)
@TypeConverters(Converters::class)
abstract class SpendryDatabase : RoomDatabase() {
    abstract fun dao(): SpendryDao
}
