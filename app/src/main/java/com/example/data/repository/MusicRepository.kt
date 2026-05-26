package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.api.*
import com.example.data.database.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext

class MusicRepository(
    private val context: Context,
    private val dao: MusicDao
) {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val listStringAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )

    val serverFlow: Flow<NavidromeServer?> = dao.getServerFlow()
    val allSongsFlow: Flow<List<CachedSong>> = dao.getAllSongsFlow()
    val favoritesFlow: Flow<List<FavoriteSong>> = dao.getFavoritesFlow()
    val smartMixesFlow: Flow<List<SmartMix>> = dao.getSmartMixesFlow()

    suspend fun getActiveServer(): NavidromeServer? = dao.getServer()

    // Fully-packed gorgeous royalty-free demo tracks for offline/demo/out-of-the-box enjoyment
    private val demoSongs = listOf(
        CachedSong(
            id = "demo_1",
            title = "Acoustic Horizon",
            artist = "SoundHelix Project",
            album = "Unplugged Journeys",
            duration = 372,
            coverArtUrl = "https://images.unsplash.com/photo-1501386761578-eac5c94b800a?w=500&auto=format&fit=crop",
            playUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
            genre = "Acoustic",
            year = 2021,
            isLocalMock = true
        ),
        CachedSong(
            id = "demo_2",
            title = "Midnight Synthwave",
            artist = "Retro Future",
            album = "Cosmic Slate",
            duration = 423,
            coverArtUrl = "https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?w=500&auto=format&fit=crop",
            playUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
            genre = "Synthwave",
            year = 2023,
            isLocalMock = true
        ),
        CachedSong(
            id = "demo_3",
            title = "Deep Chill Electro",
            artist = "Binary Soundscape",
            album = "Silicon Valley Beats",
            duration = 302,
            coverArtUrl = "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=500&auto=format&fit=crop",
            playUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
            genre = "Electronic",
            year = 2022,
            isLocalMock = true
        ),
        CachedSong(
            id = "demo_4",
            title = "Lo-Fi Study Session",
            artist = "ChillHop Duo",
            album = "Caffeine & Code",
            duration = 344,
            coverArtUrl = "https://images.unsplash.com/photo-1518609878373-06d740f60d8b?w=500&auto=format&fit=crop",
            playUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3",
            genre = "Lo-Fi",
            year = 2024,
            isLocalMock = true
        ),
        CachedSong(
            id = "demo_5",
            title = "Smooth Cosmic Jazz",
            artist = "The Lunar Quintet",
            album = "Retro Orbit",
            duration = 295,
            coverArtUrl = "https://images.unsplash.com/photo-1511192336575-5a79af67a629?w=500&auto=format&fit=crop",
            playUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-12.mp3",
            genre = "Jazz",
            year = 2020,
            isLocalMock = true
        )
    )

    suspend fun connectDemoServer(): Boolean = withContext(Dispatchers.IO) {
        val server = NavidromeServer(
            url = "https://demo.navidrome.org",
            username = "demo",
            token = "demo",
            salt = "demo",
            isDemo = true
        )
        dao.saveServer(server)
        dao.clearSongs()
        dao.insertSongs(demoSongs)
        return@withContext true
    }

    suspend fun loginToServer(url: String, username: String, pass: String): Boolean = withContext(Dispatchers.IO) {
        // Clean URL trailing slash
        val baseUrl = if (url.endsWith("/")) url.substring(0, url.length - 1) else url
        val salt = SubsonicClient.generateSalt()
        val token = SubsonicClient.generateToken(pass, salt)

        // Build connection ping url
        val pingUrl = "$baseUrl/rest/ping.view"

        return@withContext try {
            val wrapper = SubsonicClient.service.ping(
                url = pingUrl,
                username = username,
                token = token,
                salt = salt
            )

            if (wrapper.response.status == "ok") {
                val server = NavidromeServer(
                    url = baseUrl,
                    username = username,
                    token = pass, // Store original pass or reuse token generation on demand
                    salt = salt,
                    isDemo = false
                )
                dao.saveServer(server)
                // Trigger an initial library sync
                syncLibrary()
                true
            } else {
                Log.e("MusicRepository", "Subsonic status error: ${wrapper.response.error?.message}")
                false
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Failed login to $baseUrl", e)
            false
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        dao.clearSongs()
        dao.deleteServer()
    }

    suspend fun syncLibrary(onProgress: (Int) -> Unit = {}): Boolean = withContext(Dispatchers.IO) {
        val server = dao.getServer() ?: return@withContext false
        if (server.isDemo) {
            dao.insertSongs(demoSongs)
            onProgress(100)
            return@withContext true
        }

        // Subsonic actual fetch in 8 sequential batches to retrieve up to 4,000 diverse songs
        val randSalt = SubsonicClient.generateSalt()
        val token = SubsonicClient.generateToken(server.token, randSalt)
        val randomUrl = "${server.url}/rest/getRandomSongs.view"
        
        val allSyncedSongs = mutableListOf<CachedSong>()
        val totalBatches = 8

        try {
            for (batch in 1..totalBatches) {
                onProgress((batch - 1) * 100 / totalBatches)
                
                val wrapper = SubsonicClient.service.getRandomSongs(
                    url = randomUrl,
                    username = server.username,
                    token = token,
                    salt = randSalt,
                    size = 500
                )

                if (wrapper.response.status == "ok") {
                    val songs = wrapper.response.randomSongs?.song ?: emptyList()
                    val mappedCached = songs.map { song ->
                        val streamUrl = "${server.url}/rest/stream.view?id=${song.id}&u=${server.username}&t=${SubsonicClient.generateToken(server.token, randSalt)}&s=${randSalt}&v=1.16.1&c=NavidromePlayer"
                        val coverUrl = if (song.coverArt != null) {
                            "${server.url}/rest/getCoverArt.view?id=${song.coverArt}&u=${server.username}&t=${SubsonicClient.generateToken(server.token, randSalt)}&s=${randSalt}&v=1.16.1&c=NavidromePlayer"
                        } else {
                            "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=500&auto=format&fit=crop"
                        }

                        CachedSong(
                            id = song.id,
                            title = song.title,
                            artist = song.artist ?: "Unknown Artist",
                            album = song.album ?: "Unknown Album",
                            duration = song.duration ?: 240,
                            coverArtUrl = coverUrl,
                            playUrl = streamUrl,
                            genre = song.genre,
                            year = song.year,
                            isLocalMock = false
                        )
                    }
                    allSyncedSongs.addAll(mappedCached)
                }
                kotlinx.coroutines.delay(100) // Small rate-limit respect gap
            }

            val distinctSongs = allSyncedSongs.distinctBy { it.id }
            if (distinctSongs.isNotEmpty()) {
                dao.clearSongs()
                dao.insertSongs(distinctSongs)
                dao.saveServer(server.copy(lastSyncTime = System.currentTimeMillis()))
                onProgress(100)
                true
            } else {
                onProgress(100)
                false
            }
        } catch (e: Exception) {
            Log.e("MusicRepository", "Failed library sync", e)
            onProgress(100)
            false
        }
    }

    suspend fun toggleFavorite(songId: String) = withContext(Dispatchers.IO) {
        if (dao.isFavorite(songId)) {
            dao.removeFavorite(songId)
        } else {
            dao.addFavorite(FavoriteSong(songId))
        }
    }

    suspend fun isFavorite(songId: String): Boolean = withContext(Dispatchers.IO) {
        dao.isFavorite(songId)
    }

    fun isFavoriteFlow(songId: String): Flow<Boolean> = dao.isFavoriteFlow(songId)

    /**
     * Intelligent Smart Mix Playlist creation.
     * Uses Gemini API for smart music parsing, falling back smoothly to local heuristics.
     */
    suspend fun buildSmartMix(prompt: String): Boolean = withContext(Dispatchers.IO) {
        val currentSongs = dao.getAllSongs()
        if (currentSongs.isEmpty()) return@withContext false

        // Format available songs into lightweight JSON elements for Gemini context
        val contextSongList = currentSongs.map {
            mapOf(
                "id" to it.id,
                "title" to it.title,
                "artist" to it.artist,
                "genre" to (it.genre ?: ""),
                "year" to (it.year?.toString() ?: "")
            )
        }
        val serverSongsJson = try {
            moshi.adapter(List::class.java).toJson(contextSongList)
        } catch (e: Exception) {
            "[]"
        }

        // 1. Attempt Gemini smart retrieval
        val geminiResult = GeminiClient.generateSmartMix(prompt, serverSongsJson)

        val finalMix = if (geminiResult != null) {
            SmartMix(
                title = geminiResult.title,
                prompt = prompt,
                explanation = geminiResult.explanation,
                songIdsJson = listStringAdapter.toJson(geminiResult.songIds)
            )
        } else {
            // Heuristic Fallback Strategy!
            Log.i("MusicRepository", "Executing local intelligent theme-matching heuristic fallback...")
            val keywords = prompt.lowercase().split(" ", ",", ";").filter { it.length > 2 }
            
            // Search matching tracks by text overlap
            val matchedTracks = currentSongs.filter { song ->
                keywords.any { keyword ->
                    song.title.lowercase().contains(keyword) || 
                    song.artist.lowercase().contains(keyword) || 
                    (song.genre?.lowercase()?.contains(keyword) ?: false) || 
                    song.album.lowercase().contains(keyword)
                }
            }.take(10)

            val selections = if (matchedTracks.isNotEmpty()) {
                matchedTracks
            } else {
                // Return a beautiful diverse pseudo-random mix if no keywords match!
                currentSongs.shuffled().take(8)
            }

            val idsList = selections.map { it.id }
            val matchExplanation = if (matchedTracks.isNotEmpty()) {
                "Intelligently curated by matching themes of '${keywords.joinToString(", ")}' directly with your local library categories."
            } else {
                "Constructed an eclectic diverse sound profile to complement your request details '${prompt}'."
            }

            SmartMix(
                title = if (prompt.length > 18) prompt.take(15) + "..." else prompt.capitalize(),
                prompt = prompt,
                explanation = matchExplanation,
                songIdsJson = listStringAdapter.toJson(idsList)
            )
        }

        dao.saveSmartMix(finalMix)
        true
    }

    suspend fun recordPlay(songId: String) {
        val metric = dao.getTasteMetric(songId) ?: UserTasteMetric(songId)
        dao.insertTasteMetric(metric.copy(playCount = metric.playCount + 1, lastPlayed = System.currentTimeMillis()))
    }

    suspend fun recordSkip(songId: String) {
        val metric = dao.getTasteMetric(songId) ?: UserTasteMetric(songId)
        dao.insertTasteMetric(metric.copy(skipCount = metric.skipCount + 1))
    }

    suspend fun getAllTasteMetrics(): List<UserTasteMetric> {
        return dao.getAllTasteMetrics()
    }

    suspend fun setTasteLikeStatus(songId: String, status: Int) = withContext(Dispatchers.IO) {
        val metric = dao.getTasteMetric(songId) ?: UserTasteMetric(songId)
        dao.insertTasteMetric(metric.copy(likeStatus = status))
    }

    fun parseSongIds(json: String): List<String> {
        return try {
            listStringAdapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
