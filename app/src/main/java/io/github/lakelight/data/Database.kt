package io.github.lakelight.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val world: String,
    val weeklyTarget: Int,
    val createdAt: Long = System.currentTimeMillis(),
    /** What you promise yourself for each milestone. Empty when there is none. */
    @ColumnInfo(defaultValue = "") val reward: String = "",
    /** Empty to play the world's own sound; see Ambience.forGoal. */
    @ColumnInfo(defaultValue = "") val sound: String = "",
    /** What the milestones are leading to. Empty when not set. */
    @ColumnInfo(defaultValue = "") val future: String = "",
    /** Target epoch day for it, or 0 for none. */
    @ColumnInfo(defaultValue = "0") val futureDay: Long = 0
)

@Entity(
    foreignKeys = [ForeignKey(Goal::class, ["id"], ["goalId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("goalId")]
)
data class Milestone(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val title: String,
    /** When it was reached, kept for the progress charts. Null while still ahead. */
    val doneAt: Long? = null,
    val audioFile: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    foreignKeys = [ForeignKey(Goal::class, ["id"], ["goalId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("goalId")]
)
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val text: String,
    val isHint: Boolean,
    val audioFile: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    primaryKeys = ["goalId", "epochDay"],
    foreignKeys = [ForeignKey(Goal::class, ["id"], ["goalId"], onDelete = ForeignKey.CASCADE)]
)
data class PracticeDay(val goalId: Long, val epochDay: Long)

/** Remembers earlier weekly targets, so changing one does not rewrite past streaks. */
@Entity(
    primaryKeys = ["goalId", "fromMonday"],
    foreignKeys = [ForeignKey(Goal::class, ["id"], ["goalId"], onDelete = ForeignKey.CASCADE)]
)
data class TargetChange(val goalId: Long, val fromMonday: Long, val days: Int)

/** Something done towards a goal on one day: "Speaking, 20 minutes". */
@Entity(
    foreignKeys = [ForeignKey(Goal::class, ["id"], ["goalId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("goalId")]
)
data class LogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val epochDay: Long,
    /** Groups entries in the stats, like a spending category. */
    val activity: String,
    /** Zero when nothing was measured. */
    val amount: Int,
    val unit: String,
    val note: String = "",
    val audioFile: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface LakeDao {
    @Query("SELECT * FROM LogEntry ORDER BY epochDay, createdAt, id") fun logs(): Flow<List<LogEntry>>
    @Insert suspend fun add(entry: LogEntry)
    @Update suspend fun update(entry: LogEntry)
    @Delete suspend fun delete(entry: LogEntry)

    @Query("SELECT * FROM TargetChange") fun targetChanges(): Flow<List<TargetChange>>
    @Query("SELECT weeklyTarget FROM Goal WHERE id = :goalId") suspend fun targetOf(goalId: Long): Int?
    /** Records the target in force before the first change; later calls leave it alone. */
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addIfNew(change: TargetChange)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(change: TargetChange)

    @Query("SELECT * FROM Goal ORDER BY createdAt") fun goals(): Flow<List<Goal>>
    @Query("SELECT * FROM Milestone ORDER BY createdAt, id") fun milestones(): Flow<List<Milestone>>
    @Query("SELECT * FROM Note ORDER BY createdAt, id") fun notes(): Flow<List<Note>>
    @Query("SELECT * FROM PracticeDay") fun practiceDays(): Flow<List<PracticeDay>>

    @Insert suspend fun add(goal: Goal): Long
    @Update suspend fun update(goal: Goal)
    @Delete suspend fun delete(goal: Goal)

    @Insert suspend fun add(milestone: Milestone)
    @Update suspend fun update(milestone: Milestone)
    @Delete suspend fun delete(milestone: Milestone)

    @Insert suspend fun add(note: Note)
    @Update suspend fun update(note: Note)
    @Delete suspend fun delete(note: Note)

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun add(day: PracticeDay)
    @Delete suspend fun delete(day: PracticeDay)
}

@Database(
    entities = [Goal::class, Milestone::class, Note::class, PracticeDay::class, TargetChange::class, LogEntry::class],
    version = 6,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6)
    ]
)
abstract class LakeDatabase : RoomDatabase() {
    abstract fun dao(): LakeDao

    companion object {
        @Volatile private var instance: LakeDatabase? = null

        fun get(context: Context): LakeDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, LakeDatabase::class.java, "lakelight.db")
                .build().also { instance = it }
        }
    }
}
