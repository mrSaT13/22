package com.example.data.database

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "servers")
data class NavidromeServer(
    @PrimaryKey val id: Int = 1, // Single active server instance
    val url: String,
    val username: String,
    val token: String,
    val salt: String,
    val isDemo: Boolean = false,
    val lastSyncTime: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_songs")
data class CachedSong(
    @PrimaryKey val id: String, // Server-side unique ID
    val title: String,
    val artist: String,
    val album: String,
    val duration: Int, // Duration in seconds
    val coverArtUrl: String?,
    val playUrl: String,
    val genre: String?,
    val year: Int?,
    val isLocalMock: Boolean = false
)

@Entity(tableName = "favorites")
data class FavoriteSong(
    @PrimaryKey val songId: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "smart_mixes")
data class SmartMix(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val prompt: String,
    val explanation: String,
    val songIdsJson: String, // Array of Song IDs serialized as a JSON array or comma list
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_taste_metrics")
data class UserTasteMetric(
    @PrimaryKey val songId: String,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val likeStatus: Int = 0, // 0 = neutral, 1 = liked, -1 = disliked
    val lastPlayed: Long = System.currentTimeMillis()
)

@Dao
interface MusicDao {
    @Query("SELECT * FROM servers WHERE id = 1 LIMIT 1")
    suspend fun getServer(): NavidromeServer?

    @Query("SELECT * FROM servers WHERE id = 1 LIMIT 1")
    fun getServerFlow(): Flow<NavidromeServer?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveServer(server: NavidromeServer)

    @Query("DELETE FROM servers")
    suspend fun deleteServer()

    @Query("SELECT * FROM cached_songs ORDER BY title ASC")
    fun getAllSongsFlow(): Flow<List<CachedSong>>

    @Query("SELECT * FROM cached_songs ORDER BY title ASC")
    suspend fun getAllSongs(): List<CachedSong>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSongs(songs: List<CachedSong>)

    @Query("DELETE FROM cached_songs")
    suspend fun clearSongs()

    @Query("SELECT * FROM favorites ORDER BY timestamp DESC")
    fun getFavoritesFlow(): Flow<List<FavoriteSong>>

    @Query("SELECT * FROM favorites")
    suspend fun getFavorites(): List<FavoriteSong>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteSong)

    @Query("DELETE FROM favorites WHERE songId = :songId")
    suspend fun removeFavorite(songId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE songId = :songId LIMIT 1)")
    suspend fun isFavorite(songId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE songId = :songId LIMIT 1)")
    fun isFavoriteFlow(songId: String): Flow<Boolean>

    @Query("SELECT * FROM smart_mixes ORDER BY timestamp DESC")
    fun getSmartMixesFlow(): Flow<List<SmartMix>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSmartMix(mix: SmartMix)

    @Query("DELETE FROM smart_mixes WHERE id = :id")
    suspend fun deleteSmartMix(id: Int)

    @Query("SELECT * FROM user_taste_metrics")
    suspend fun getAllTasteMetrics(): List<UserTasteMetric>

    @Query("SELECT * FROM user_taste_metrics WHERE songId = :songId LIMIT 1")
    suspend fun getTasteMetric(songId: String): UserTasteMetric?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasteMetric(metric: UserTasteMetric)
}

@Database(
    entities = [
        NavidromeServer::class,
        CachedSong::class,
        FavoriteSong::class,
        SmartMix::class,
        UserTasteMetric::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "navidrome_player_db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
