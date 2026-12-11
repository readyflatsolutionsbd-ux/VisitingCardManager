package com.example.visitingcardmanager

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cards")
data class VisitingCard(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val company: String = "",
    val designation: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",
    val tag: String = "",
    val imagePath: String,
    val backImagePath: String = "",
    val rawText: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface CardDao {
    @Query("SELECT * FROM cards ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VisitingCard>>

    @Query("""SELECT * FROM cards WHERE name LIKE '%' || :q || '%' OR company LIKE '%' || :q || '%'
        OR phone LIKE '%' || :q || '%' OR whatsapp LIKE '%' || :q || '%'
        OR email LIKE '%' || :q || '%' OR designation LIKE '%' || :q || '%'
        ORDER BY createdAt DESC""")
    fun search(q: String): Flow<List<VisitingCard>>

    @Insert suspend fun insert(card: VisitingCard): Long
    @Update suspend fun update(card: VisitingCard)
    @Delete suspend fun delete(card: VisitingCard)

    @Query("SELECT COUNT(*) FROM cards")
    suspend fun count(): Int

    @Query("""SELECT * FROM cards WHERE (:phone != '' AND (phone = :phone OR whatsapp = :phone))
        OR (:email != '' AND email = :email) LIMIT 1""")
    suspend fun findDuplicate(phone: String, email: String): VisitingCard?
}

@Database(entities = [VisitingCard::class], version = 3, exportSchema = false)
abstract class CardDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao

    companion object {
        @Volatile private var INSTANCE: CardDatabase? = null
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN backImagePath TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cards ADD COLUMN tag TEXT NOT NULL DEFAULT ''")
            }
        }

        fun get(context: Context): CardDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext,
                CardDatabase::class.java, "visiting_cards.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build().also { INSTANCE = it }
        }
    }
}
