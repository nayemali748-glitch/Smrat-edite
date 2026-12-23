package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "custom_fonts")
data class CustomFontEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val familyName: String,
    val styleLabel: String,
    val categoryName: String,
    val supportsBengali: Boolean,
    val supportsDevanagari: Boolean,
    val isMonospace: Boolean,
    val filePath: String,
    val fileSizeBytes: Long,
    val addedAtMs: Long
)

@Entity(tableName = "saved_projects")
data class SavedProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val sourceTypeName: String,
    val primaryTierCode: String,
    val regionCount: Int,
    val modifiedCount: Int,
    val distinctFontCount: Int,
    val testCaseIndex: Int?,
    val sourceUriString: String?,
    val lastEditedMs: Long
)

@Dao
interface CustomFontDao {
    @Query("SELECT * FROM custom_fonts ORDER BY addedAtMs DESC")
    fun observeAll(): Flow<List<CustomFontEntity>>

    @Query("SELECT * FROM custom_fonts ORDER BY addedAtMs DESC")
    suspend fun getAll(): List<CustomFontEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CustomFontEntity)

    @Query("DELETE FROM custom_fonts WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SavedProjectDao {
    @Query("SELECT * FROM saved_projects ORDER BY lastEditedMs DESC LIMIT 20")
    fun observeRecent(): Flow<List<SavedProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedProjectEntity)

    @Query("DELETE FROM saved_projects WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [CustomFontEntity::class, SavedProjectEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SmartEditDatabase : RoomDatabase() {
    abstract fun customFontDao(): CustomFontDao
    abstract fun savedProjectDao(): SavedProjectDao

    companion object {
        @Volatile
        private var INSTANCE: SmartEditDatabase? = null

        fun getInstance(context: Context): SmartEditDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmartEditDatabase::class.java,
                    "smart_edit_local.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
