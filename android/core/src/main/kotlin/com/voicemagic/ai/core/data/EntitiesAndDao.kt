package com.voicemagic.ai.core.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val filePath: String,
    val effectId: String,
    val durationMs: Long,
    val sampleRate: Int = 48000,
    val isAiGenerated: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "voice_profiles")
data class VoiceProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val samplePath: String?,
    val pitchBias: Float = 0f,
    val formantBias: Float = 0f,
    val warmthDb: Float = 0f,
    val consentAccepted: Boolean = true,
    val isCloudSynced: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_presets")
data class CustomPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val pitchSemitones: Float,
    val formantShift: Float,
    val echoMix: Float,
    val reverbMix: Float,
    val ringModHz: Float,
    val eqLowDb: Float,
    val eqMidDb: Float,
    val eqHighDb: Float,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorite_effects")
data class FavoriteEffectEntity(
    @PrimaryKey val effectId: String
)

@Entity(tableName = "credit_history")
data class CreditTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actionTitle: String,
    val deltaCredits: Int,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<RecordingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RecordingEntity): Long

    @Delete
    suspend fun delete(item: RecordingEntity)

    @Query("DELETE FROM recordings")
    suspend fun deleteAll()
}

@Dao
interface VoiceProfileDao {
    @Query("SELECT * FROM voice_profiles ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<VoiceProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: VoiceProfileEntity): Long

    @Delete
    suspend fun delete(profile: VoiceProfileEntity)

    @Query("DELETE FROM voice_profiles")
    suspend fun deleteAll()
}

@Dao
interface CustomPresetDao {
    @Query("SELECT * FROM custom_presets ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<CustomPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(preset: CustomPresetEntity): Long

    @Delete
    suspend fun delete(preset: CustomPresetEntity)
}

@Dao
interface FavoriteEffectDao {
    @Query("SELECT effectId FROM favorite_effects")
    fun observeIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(entity: FavoriteEffectEntity)

    @Query("DELETE FROM favorite_effects WHERE effectId = :effectId")
    suspend fun remove(effectId: String)
}

@Dao
interface CreditHistoryDao {
    @Query("SELECT * FROM credit_history ORDER BY createdAtMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<CreditTransactionEntity>>

    @Insert
    suspend fun insert(tx: CreditTransactionEntity)

    @Query("DELETE FROM credit_history")
    suspend fun deleteAll()
}

@Database(
    entities = [
        RecordingEntity::class,
        VoiceProfileEntity::class,
        CustomPresetEntity::class,
        FavoriteEffectEntity::class,
        CreditTransactionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao
    abstract fun voiceProfileDao(): VoiceProfileDao
    abstract fun customPresetDao(): CustomPresetDao
    abstract fun favoriteEffectDao(): FavoriteEffectDao
    abstract fun creditHistoryDao(): CreditHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "voice_magic_ai.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
