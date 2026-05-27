package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

// --- Room Entities ---

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Int = 1,
    val creatorName: String,
    val securityEnabled: Boolean = true,
    val autoLockTrigger: Int = 3,
    val isSystemLocked: Boolean = false
)

@Entity(tableName = "locked_apps")
data class LockedAppConfig(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isApkFile: Boolean,
    val apiKey: String,
    val expiryHours: Float,
    val createdAt: Long = System.currentTimeMillis(),
    val isActivated: Boolean = true
)

@Entity(tableName = "security_logs")
data class SecurityLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val targetApp: String,
    val ipAddress: String,
    val deviceDetails: String,
    val location: String,
    val isSuccessful: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

// --- Daos ---

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun getSettingsFlow(): Flow<AppSettings?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettings(): AppSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettings(settings: AppSettings)

    @Query("UPDATE app_settings SET isSystemLocked = :locked WHERE id = 1")
    suspend fun updateSystemLockState(locked: Boolean)
}

@Dao
interface LockedAppsDao {
    @Query("SELECT * FROM locked_apps ORDER BY createdAt DESC")
    fun getAllLockedAppsFlow(): Flow<List<LockedAppConfig>>

    @Query("SELECT * FROM locked_apps WHERE packageName = :packageName")
    suspend fun getLockedAppByPackage(packageName: String): LockedAppConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLockedApp(app: LockedAppConfig)

    @Query("DELETE FROM locked_apps WHERE packageName = :packageName")
    suspend fun deleteLockedApp(packageName: String)
}

@Dao
interface SecurityLogsDao {
    @Query("SELECT * FROM security_logs ORDER BY timestamp DESC")
    fun getAllLogsFlow(): Flow<List<SecurityLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: SecurityLog)

    @Query("DELETE FROM security_logs")
    suspend fun clearLogs()
}

// --- AppDatabase ---

@Database(entities = [AppSettings::class, LockedAppConfig::class, SecurityLog::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun lockedAppsDao(): LockedAppsDao
    abstract fun securityLogsDao(): SecurityLogsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kayrypt_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
