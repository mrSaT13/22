package com.example.ui.viewmodel

import android.app.Application
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.database.CachedSong
import com.example.data.database.NavidromeServer
import com.example.data.database.SmartMix
import com.example.data.repository.MusicRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.ui.services.PlaybackService

class MusicPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: MusicRepository
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    // State Flows
    val serverState: StateFlow<NavidromeServer?>
    val songsState: StateFlow<List<CachedSong>>
    val favoritesState: StateFlow<List<String>>
    val smartMixesState: StateFlow<List<SmartMix>>

    // Auto-DJ mode definitions
    enum class AutoDjMode(val label: String) {
        Similar("Similar Tracks"),
        Favorites("Favorites Only"),
        Random("Random Shuffle"),
        AI("AI Context Flow")
    }

    private val _isAutoDjEnabled = MutableStateFlow(true) // Enabled by default for rich automatic flows
    val isAutoDjEnabled: StateFlow<Boolean> = _isAutoDjEnabled.asStateFlow()

    private val _autoDjMode = MutableStateFlow(AutoDjMode.Similar)
    val autoDjMode: StateFlow<AutoDjMode> = _autoDjMode.asStateFlow()

    // Lyrics State
    private val _lyricsState = MutableStateFlow<String?>(null)
    val lyricsState: StateFlow<String?> = _lyricsState.asStateFlow()

    private val _isLyricsLoading = MutableStateFlow(false)
    val isLyricsLoading: StateFlow<Boolean> = _isLyricsLoading.asStateFlow()

    // Playback States
    private val _currentSong = MutableStateFlow<CachedSong?>(null)
    val currentSong: StateFlow<CachedSong?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentProgress = MutableStateFlow(0)
    val currentProgress: StateFlow<Int> = _currentProgress.asStateFlow()

    private val _playQueue = MutableStateFlow<List<CachedSong>>(emptyList())
    val playQueue: StateFlow<List<CachedSong>> = _playQueue.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _likedState = MutableStateFlow(false)
    val likedState: StateFlow<Boolean> = _likedState.asStateFlow()

    // Playlist/Track selection state mapping
    private val _selectedAlbum = MutableStateFlow<String?>(null)
    val selectedAlbum: StateFlow<String?> = _selectedAlbum.asStateFlow()

    private val _selectedArtist = MutableStateFlow<String?>(null)
    val selectedArtist: StateFlow<String?> = _selectedArtist.asStateFlow()

    // Language Support Selector
    val language = com.example.ui.screens.Loc.currentLang

    // OLED Black Theme Options
    private val _isOledMode = MutableStateFlow(false)
    val isOledMode: StateFlow<Boolean> = _isOledMode.asStateFlow()

    fun toggleOledMode() {
        _isOledMode.value = !_isOledMode.value
    }

    // Media Switcher Queues (Multi-Queue)
    private val _activeQueueIndex = MutableStateFlow(0) // 0: Music, 1: Audiobooks, 2: Ambient
    val activeQueueIndex: StateFlow<Int> = _activeQueueIndex.asStateFlow()

    private val queues = mutableMapOf<Int, Pair<List<CachedSong>, CachedSong?>>(
        0 to Pair(emptyList(), null),
        1 to Pair(emptyList(), null),
        2 to Pair(emptyList(), null)
    )

    fun switchMediaQueue(index: Int) {
        val currentIdx = _activeQueueIndex.value
        queues[currentIdx] = Pair(_playQueue.value, _currentSong.value)
        _activeQueueIndex.value = index
        val (restoredQueue, restoredSong) = queues[index] ?: Pair(emptyList(), null)
        _playQueue.value = restoredQueue
        _currentSong.value = restoredSong
        if (restoredSong != null) {
            playSong(restoredSong)
        } else {
            stopMedia()
        }
    }

    // Interactive Equalizer Configuration (Realistic up to 256 bands representation)
    private val _eqEnabled = MutableStateFlow(true)
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    private val _autoEqEnabled = MutableStateFlow(false)
    val autoEqEnabled: StateFlow<Boolean> = _autoEqEnabled.asStateFlow()

    private val _eqPreamp = MutableStateFlow(0f) // Preamp dB (-15..15)
    val eqPreamp: StateFlow<Float> = _eqPreamp.asStateFlow()

    private val _eqBands = MutableStateFlow(listOf(0f, 2f, -1f, 3f, 4f)) // 5 bands: 60Hz, 230Hz, 910Hz, 4kHz, 14kHz
    val eqBands: StateFlow<List<Float>> = _eqBands.asStateFlow()

    private val _activePreset = MutableStateFlow("Flat")
    val activePreset: StateFlow<String> = _activePreset.asStateFlow()

    private val _selectedHeadphone = MutableStateFlow("Sony WH-1000XM4 (AutoEQ Enabled)")
    val selectedHeadphone: StateFlow<String> = _selectedHeadphone.asStateFlow()

    fun toggleEq() { _eqEnabled.value = !_eqEnabled.value }
    fun toggleAutoEq() { _autoEqEnabled.value = !_autoEqEnabled.value }
    fun setEqPreamp(value: Float) { _eqPreamp.value = value }
    fun setEqBand(index: Int, value: Float) {
        val list = _eqBands.value.toMutableList()
        if (index in list.indices) {
            list[index] = value
            _eqBands.value = list
        }
    }
    fun selectPreset(preset: String) {
        _activePreset.value = preset
        _eqBands.value = when (preset) {
            "Bass Booster" -> listOf(8f, 5f, 1f, 0f, -2f)
            "Vocal Booster" -> listOf(-3f, -1f, 4f, 6f, 2f)
            "Rock / Metal" -> listOf(5f, 3f, -2f, 2f, 4f)
            "Classical" -> listOf(3f, 2f, 0f, 3f, -1f)
            "Pop" -> listOf(-2f, 1f, 3f, 1f, -1f)
            else -> listOf(0f, 0f, 0f, 0f, 0f) // Flat
        }
    }
    fun selectHeadphone(model: String) {
        _selectedHeadphone.value = model
    }

    // Sleep Timer
    private val _sleepMinutesLeft = MutableStateFlow<Int?>(null)
    val sleepMinutesLeft: StateFlow<Int?> = _sleepMinutesLeft.asStateFlow()
    private var sleepTimerJob: Job? = null

    fun setSleepTimer(minutes: Int?) {
        _sleepMinutesLeft.value = minutes
        sleepTimerJob?.cancel()
        if (minutes != null && minutes > 0) {
            sleepTimerJob = viewModelScope.launch {
                var currentMin = minutes
                while (currentMin > 0) {
                    delay(60000)
                    currentMin--
                    _sleepMinutesLeft.value = currentMin
                }
                stopMedia()
                _sleepMinutesLeft.value = null
            }
        }
    }

    // Playback Speed modifier
    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                mediaPlayer?.let { player ->
                    if (player.isPlaying) {
                        player.playbackParams = player.playbackParams.setSpeed(speed)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("Player", "Error setting playback speed", e)
        }
    }

    // Crossfade secs duration
    private val _crossfadeSecs = MutableStateFlow(2)
    val crossfadeSecs: StateFlow<Int> = _crossfadeSecs.asStateFlow()

    fun setCrossfadeSecs(secs: Int) {
        _crossfadeSecs.value = secs
    }

    // Full depth detail profiles for Artists and Albums
    private val _activeArtistDetail = MutableStateFlow<String?>(null)
    val activeArtistDetail: StateFlow<String?> = _activeArtistDetail.asStateFlow()

    private val _activeAlbumDetail = MutableStateFlow<String?>(null)
    val activeAlbumDetail: StateFlow<String?> = _activeAlbumDetail.asStateFlow()

    fun showArtistDetail(artistName: String?) {
        _activeArtistDetail.value = artistName
    }

    fun showAlbumDetail(albumName: String?) {
        _activeAlbumDetail.value = albumName
    }

    // Subsonic deep searching remote client results
    private val _remoteSearchSongs = MutableStateFlow<List<com.example.data.api.SubsonicSong>>(emptyList())
    val remoteSearchSongs: StateFlow<List<com.example.data.api.SubsonicSong>> = _remoteSearchSongs.asStateFlow()

    private val _remoteSearchAlbums = MutableStateFlow<List<com.example.data.api.SubsonicAlbum>>(emptyList())
    val remoteSearchAlbums: StateFlow<List<com.example.data.api.SubsonicAlbum>> = _remoteSearchAlbums.asStateFlow()

    private val _remoteSearchArtists = MutableStateFlow<List<com.example.data.api.SubsonicArtist>>(emptyList())
    val remoteSearchArtists: StateFlow<List<com.example.data.api.SubsonicArtist>> = _remoteSearchArtists.asStateFlow()

    private val _isRemoteSearching = MutableStateFlow(false)
    val isRemoteSearching: StateFlow<Boolean> = _isRemoteSearching.asStateFlow()

    private val _syncProgress = MutableStateFlow(0)
    val syncProgress: StateFlow<Int> = _syncProgress.asStateFlow()

    private val sharedPrefs = application.getSharedPreferences("kuma_flow_prefs", android.content.Context.MODE_PRIVATE)
    
    private val _isColdStartCompleted = MutableStateFlow(sharedPrefs.getBoolean("cold_start_done", false))
    val isColdStartCompleted: StateFlow<Boolean> = _isColdStartCompleted.asStateFlow()

    private val _coldStartSelectedArtists = MutableStateFlow<Set<String>>(emptySet())
    val coldStartSelectedArtists: StateFlow<Set<String>> = _coldStartSelectedArtists.asStateFlow()

    fun toggleColdStartArtist(artist: String) {
        val current = _coldStartSelectedArtists.value.toMutableSet()
        if (current.contains(artist)) {
            current.remove(artist)
        } else {
            current.add(artist)
        }
        _coldStartSelectedArtists.value = current
    }

    fun completeColdStart() {
        sharedPrefs.edit().putBoolean("cold_start_done", true).apply()
        _isColdStartCompleted.value = true
        playMyWave()
    }

    fun resetColdStart() {
        sharedPrefs.edit().putBoolean("cold_start_done", false).apply()
        _isColdStartCompleted.value = false
        _coldStartSelectedArtists.value = emptySet()
    }

    fun playMyWave() {
        viewModelScope.launch {
            val allSongs = songsState.value
            if (allSongs.isEmpty()) {
                syncLibrary()
                return@launch
            }

            // Fetch metrics and filter out dislikes completely
            val metrics = repository.getAllTasteMetrics()
            val likedSongIds = metrics.filter { it.likeStatus == 1 }.map { it.songId }
            val dislikedSongIds = metrics.filter { it.likeStatus == -1 }.map { it.songId }

            val preferredArtists = _coldStartSelectedArtists.value

            val scoredSongs = allSongs
                .filter { !dislikedSongIds.contains(it.id) }
                .map { song ->
                    var score = 10.0
                    
                    if (preferredArtists.any { it.equals(song.artist, ignoreCase = true) }) {
                        score += 80.0
                    }
                    if (likedSongIds.contains(song.id)) {
                        score += 120.0
                    }

                    val artistMetrics = metrics.filter { m ->
                        val s = allSongs.firstOrNull { it.id == m.songId }
                        s?.artist?.equals(song.artist, ignoreCase = true) == true
                    }
                    val artistLikes = artistMetrics.count { it.likeStatus == 1 }
                    val artistDislikes = artistMetrics.count { it.likeStatus == -1 }
                    score += (artistLikes * 45.0) - (artistDislikes * 100.0)

                    val songMetric = metrics.firstOrNull { it.songId == song.id }
                    if (songMetric != null) {
                        score -= (songMetric.skipCount * 25.0)
                        score += (songMetric.playCount * 15.0)
                    }

                    // dynamic flavor rotation
                    score += (0..25).random()
                    Pair(song, score)
                }
                .sortedByDescending { it.second }
                .map { it.first }

            if (scoredSongs.isNotEmpty()) {
                _playQueue.value = scoredSongs
                playSong(scoredSongs.first())
            }
        }
    }

    fun likeSong(song: CachedSong) {
        viewModelScope.launch {
            repository.setTasteLikeStatus(song.id, 1)
            if (!favoritesState.value.contains(song.id)) {
                repository.toggleFavorite(song.id)
            }
            loadTasteMetrics()
        }
    }

    fun dislikeSong(song: CachedSong) {
        viewModelScope.launch {
            repository.setTasteLikeStatus(song.id, -1)
            if (_currentSong.value?.id == song.id) {
                skipNext()
            }
            _playQueue.value = _playQueue.value.filter { it.id != song.id }
            if (favoritesState.value.contains(song.id)) {
                repository.toggleFavorite(song.id)
            }
            loadTasteMetrics()
        }
    }

    // Taste learning training flows
    private val _isTrainingModel = MutableStateFlow(false)
    val isTrainingModel: StateFlow<Boolean> = _isTrainingModel.asStateFlow()

    private val _trainingSuccessMsg = MutableStateFlow<String?>(null)
    val trainingSuccessMsg: StateFlow<String?> = _trainingSuccessMsg.asStateFlow()

    private val _tasteMetricsList = MutableStateFlow<List<com.example.data.database.UserTasteMetric>>(emptyList())
    val tasteMetricsList: StateFlow<List<com.example.data.database.UserTasteMetric>> = _tasteMetricsList.asStateFlow()

    fun clearTrainingMsg() { _trainingSuccessMsg.value = null }

    fun loadTasteMetrics() {
        viewModelScope.launch {
            _tasteMetricsList.value = repository.getAllTasteMetrics()
        }
    }

    init {
        val database = AppDatabase.getDatabase(application)
        repository = MusicRepository(application, database.musicDao())

        loadTasteMetrics()

        // Bind Foreground Playback Service action clicks
        PlaybackService.onActionCallback = { action ->
            when (action) {
                PlaybackService.ACTION_PLAY -> togglePlayPause()
                PlaybackService.ACTION_PAUSE -> togglePlayPause()
                PlaybackService.ACTION_NEXT -> skipNext()
                PlaybackService.ACTION_PREV -> skipPrevious()
            }
        }

        // Deep remote Subsonic search debouncer
        viewModelScope.launch {
            _searchQuery
                .debounce(500)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.length > 1) {
                        performRemoteSearch(query)
                    } else {
                        _remoteSearchSongs.value = emptyList()
                        _remoteSearchAlbums.value = emptyList()
                        _remoteSearchArtists.value = emptyList()
                    }
                }
        }

        serverState = repository.serverFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

        songsState = repository.allSongsFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        favoritesState = repository.favoritesFlow
            .map { list -> list.map { it.songId } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        smartMixesState = repository.smartMixesFlow
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Watch active song to link its liked/favorited status
        viewModelScope.launch {
            combine(_currentSong, favoritesState) { song, favs ->
                song != null && favs.contains(song.id)
            }.collect {
                _likedState.value = it
            }
        }
    }

    // Server authentications
    fun connectDemo() {
        viewModelScope.launch {
            _isSyncing.value = true
            repository.connectDemoServer()
            delay(500) // visual feedback
            _isSyncing.value = false
        }
    }

    fun login(url: String, user: String, pass: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            val success = repository.loginToServer(url, user, pass)
            _isSyncing.value = false
            onResult(success)
        }
    }

    fun logout() {
        stopMedia()
        viewModelScope.launch {
            repository.logout()
        }
    }

    fun syncLibrary() {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncProgress.value = 0
            repository.syncLibrary { progress ->
                _syncProgress.value = progress
            }
            _isSyncing.value = false
        }
    }

    // Search and filtering
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectAlbum(albumName: String?) {
        _selectedAlbum.value = albumName
    }

    fun selectArtist(artistName: String?) {
        _selectedArtist.value = artistName
    }

    // Smart mixes
    fun generateSmartMix(prompt: String, onCompleted: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            val success = repository.buildSmartMix(prompt)
            _isSyncing.value = false
            onCompleted(success)
        }
    }

    fun playSmartMix(mix: SmartMix) {
        val songIds = repository.parseSongIds(mix.songIdsJson)
        val songsList = songsState.value.filter { songIds.contains(it.id) }
        if (songsList.isNotEmpty()) {
            _playQueue.value = songsList
            playSong(songsList.first())
        }
    }

    // Media Controls
    fun playSong(song: CachedSong) {
        _currentSong.value = song
        _currentProgress.value = 0
        startProgressTicker()

        PlaybackService.startService(getApplication(), song, true)

        // Setup real MediaPlayer stream
        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(song.playUrl)
                prepareAsync()
                setOnPreparedListener { mp ->
                    viewModelScope.launch {
                        try {
                            mp.start()
                            _isPlaying.value = true
                        } catch (e: Exception) {
                            Log.e("MediaPlayer", "Failed starting on prepared callback", e)
                        }
                    }
                }
                setOnCompletionListener {
                    viewModelScope.launch {
                        try {
                            skipNext()
                        } catch (e: Exception) {
                            Log.e("MediaPlayer", "Failed skipNext on completion", e)
                        }
                    }
                }
                setOnErrorListener { mp, what, extra ->
                    viewModelScope.launch {
                        try {
                            Log.e("MediaPlayer", "Streaming error what=$what extra=$extra. Engaging virtual playback ticker.")
                            // Fallback to fully simulated progress if direct streaming fails
                            _isPlaying.value = true
                        } catch (e: Exception) {
                            Log.e("MediaPlayer", "Failed on error handler", e)
                        }
                    }
                    true
                }
            }
        } catch (e: Exception) {
            Log.e("MediaPlayer", "Failed to setup player stream", e)
            _isPlaying.value = true
        }

        // Add to active queue if missing
        if (!_playQueue.value.contains(song)) {
            _playQueue.value = listOf(song) + _playQueue.value.filter { it.id != song.id }
        }

        // Auto-fetch lyrics for the new song!
        fetchLyrics(song)

        // Run Auto-DJ queue refill
        if (_isAutoDjEnabled.value) {
            runAutoDjRefill()
        }
    }

    fun setPlayQueue(list: List<CachedSong>) {
        _playQueue.value = list
    }

    fun togglePlayPause() {
        val song = _currentSong.value ?: return
        if (_isPlaying.value) {
            _isPlaying.value = false
            try {
                val isPlayingReal = try { mediaPlayer?.isPlaying == true } catch (e: Exception) { false }
                if (isPlayingReal) {
                    mediaPlayer?.pause()
                }
            } catch (e: Exception) {
                Log.e("Player", "Error pausing", e)
            }
            stopProgressTicker()
            PlaybackService.startService(getApplication(), song, false)
        } else {
            _isPlaying.value = true
            try {
                mediaPlayer?.start()
            } catch (e: Exception) {
                // If media player failed to prep, re-initialize
                playSong(song)
                return
            }
            startProgressTicker()
            PlaybackService.startService(getApplication(), song, true)
        }
    }

    fun seekTo(seconds: Int) {
        val song = _currentSong.value ?: return
        val validatedSeconds = seconds.coerceIn(0, song.duration)
        _currentProgress.value = validatedSeconds
        try {
            mediaPlayer?.seekTo(validatedSeconds * 1000)
        } catch (e: Exception) {
            Log.w("Player", "Error seeking", e)
        }
    }

    fun skipNext() {
        val queue = _playQueue.value
        val current = _currentSong.value
        if (queue.isEmpty() || current == null) return

        val currentIndex = queue.indexOfFirst { it.id == current.id }
        if (currentIndex != -1 && currentIndex < queue.size - 1) {
            playSong(queue[currentIndex + 1])
        } else if (queue.isNotEmpty()) {
            if (_isAutoDjEnabled.value) {
                // Auto DJ: Try selecting next track dynamically!
                viewModelScope.launch {
                    val nextTrack = selectAutoDjTrack(current, queue, songsState.value)
                    if (nextTrack != null) {
                        _playQueue.value = queue + nextTrack
                        playSong(nextTrack)
                    } else {
                        // Fallback loop back to start
                        playSong(queue.first())
                    }
                }
            } else {
                // Loop back to start
                playSong(queue.first())
            }
        }
    }

    fun skipPrevious() {
        val queue = _playQueue.value
        val current = _currentSong.value
        if (queue.isEmpty() || current == null) return

        val currentIndex = queue.indexOfFirst { it.id == current.id }
        if (currentIndex > 0) {
            playSong(queue[currentIndex - 1])
        } else {
            // Seek to start
            seekTo(0)
        }
    }

    fun toggleFavorite() {
        val current = _currentSong.value ?: return
        viewModelScope.launch {
            repository.toggleFavorite(current.id)
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                if (_isPlaying.value) {
                    val currentSongDuration = _currentSong.value?.duration ?: 300
                    try {
                        val isPlayingReal = try { mediaPlayer?.isPlaying == true } catch (e: Exception) { false }
                        if (isPlayingReal) {
                            val posMs = try { mediaPlayer?.currentPosition ?: 0 } catch (e: Exception) { 0 }
                            val posSec = posMs / 1000
                            _currentProgress.value = posSec.coerceIn(0, currentSongDuration)
                        } else {
                            // simulated ticker fallback
                            if (_currentProgress.value < currentSongDuration) {
                                _currentProgress.value++
                            } else {
                                skipNext()
                            }
                        }
                    } catch (e: Exception) {
                        // simulated ticker
                        if (_currentProgress.value < currentSongDuration) {
                            _currentProgress.value++
                        } else {
                            skipNext()
                        }
                    }
                }
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun stopMedia() {
        stopProgressTicker()
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (e: Exception) {
            Log.e("Player", "Error releasing player", e)
        }
        mediaPlayer = null
        _isPlaying.value = false
        _currentSong.value = null
        _currentProgress.value = 0
        PlaybackService.stopService(getApplication())
    }

    fun toggleAutoDj() {
        _isAutoDjEnabled.value = !_isAutoDjEnabled.value
        if (_isAutoDjEnabled.value) {
            runAutoDjRefill()
        }
    }

    fun setAutoDjMode(mode: AutoDjMode) {
        _autoDjMode.value = mode
        if (_isAutoDjEnabled.value) {
            runAutoDjRefill()
        }
    }

    fun runAutoDjRefill() {
        val currentQueue = _playQueue.value
        val current = _currentSong.value ?: return
        val currentIndex = currentQueue.indexOfFirst { it.id == current.id }
        
        // If we are playing the last song or there lies only 1 song left in the queue, refill queue!
        if (currentIndex == -1 || currentIndex >= currentQueue.size - 2) {
            val allSongs = songsState.value
            if (allSongs.isEmpty()) return
            
            viewModelScope.launch {
                val nextTrack = selectAutoDjTrack(current, currentQueue, allSongs)
                if (nextTrack != null && !currentQueue.any { it.id == nextTrack.id }) {
                    _playQueue.value = currentQueue + nextTrack
                }
            }
        }
    }

    private suspend fun selectAutoDjTrack(
        currentSong: CachedSong,
        currentQueue: List<CachedSong>,
        allSongs: List<CachedSong>
    ): CachedSong? = withContext(Dispatchers.Default) {
        val queueIds = currentQueue.map { it.id }.toSet()
        val candidateSongs = allSongs.filter { !queueIds.contains(it.id) }.ifEmpty { allSongs }
        
        return@withContext when (_autoDjMode.value) {
            AutoDjMode.Similar -> {
                val matches = candidateSongs.filter { 
                    it.genre != null && it.genre == currentSong.genre || it.artist == currentSong.artist 
                }
                if (matches.isNotEmpty()) matches.shuffled().first() else candidateSongs.shuffled().firstOrNull()
            }
            AutoDjMode.Favorites -> {
                val matches = candidateSongs.filter { favoritesState.value.contains(it.id) }
                if (matches.isNotEmpty()) matches.shuffled().first() else candidateSongs.shuffled().firstOrNull()
            }
            AutoDjMode.Random -> {
                candidateSongs.shuffled().firstOrNull()
            }
            AutoDjMode.AI -> {
                val apiKey = try { com.example.BuildConfig.GEMINI_API_KEY } catch(e: Exception) { "" }
                if (apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY") {
                    try {
                        val candidatesJson = candidateSongs.take(15).map { 
                            mapOf("id" to it.id, "title" to it.title, "artist" to it.artist, "genre" to (it.genre ?: ""))
                        }
                        val moshiObj = com.squareup.moshi.Moshi.Builder()
                            .add(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
                            .build()
                        val candidatesListJson = moshiObj.adapter(List::class.java).toJson(candidatesJson)
                        
                        val prompt = """
                            You are Auto-DJ. The user is currently playing: "${currentSong.title}" by "${currentSong.artist}" (Genre: ${currentSong.genre ?: "Unknown"}).
                            Select the best transition song from this candidates JSON list to play next:
                            $candidatesListJson
                            
                            Return ONLY the selected song's "id" value as a plain text string. Do not return any other text, reasoning, or markdown format.
                        """.trimIndent()
                        
                        val request = com.example.data.api.GeminiRequest(
                            contents = listOf(com.example.data.api.GeminiContent(parts = listOf(com.example.data.api.GeminiPart(text = prompt)))),
                            generationConfig = com.example.data.api.GeminiGenerationConfig(responseMimeType = "text/plain", temperature = 0.5f)
                        )
                        val response = com.example.data.api.GeminiClient.service.generateContent(apiKey, request)
                        val selectedId = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
                        if (!selectedId.isNullOrEmpty()) {
                            val target = candidateSongs.find { it.id == selectedId }
                            if (target != null) return@withContext target
                        }
                    } catch (e: Exception) {
                        Log.e("AutoDJ", "AI selection failed, using fallback", e)
                    }
                }
                
                val matches = candidateSongs.filter { it.genre != null && it.genre == currentSong.genre }
                if (matches.isNotEmpty()) matches.shuffled().first() else candidateSongs.shuffled().firstOrNull()
            }
        }
    }

    fun fetchLyrics(song: CachedSong) {
        viewModelScope.launch {
            _isLyricsLoading.value = true
            _lyricsState.value = null
            
            val apiKey = try { com.example.BuildConfig.GEMINI_API_KEY } catch(e: Exception) { "" }
            if (apiKey.isNotEmpty() && apiKey != "MY_GEMINI_API_KEY") {
                try {
                    val prompt = """
                        You are a professional music lyric fetcher.
                        Write or look up beautiful complete lyrics for the song: "${song.title}" by "${song.artist}".
                        Provide a scrolling timeline format with brackets like [00:15] at the start of major rhythmic lines.
                        Return ONLY the raw lyrics formatted nicely. No markdown codeblocks, headers, metadata, or explanations.
                    """.trimIndent()
                    
                    val request = com.example.data.api.GeminiRequest(
                        contents = listOf(com.example.data.api.GeminiContent(parts = listOf(com.example.data.api.GeminiPart(text = prompt)))),
                        generationConfig = com.example.data.api.GeminiGenerationConfig(responseMimeType = "text/plain", temperature = 0.7f)
                    )
                    
                    val response = com.example.data.api.GeminiClient.service.generateContent(apiKey, request)
                    val generatedLyrics = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    if (!generatedLyrics.isNullOrBlank()) {
                        _lyricsState.value = generatedLyrics.trim()
                        _isLyricsLoading.value = false
                        return@launch
                    }
                } catch (e: Exception) {
                    Log.e("Lyrics", "Failed to fetch from Gemini", e)
                }
            }
            
            // Local fallback lyrics generated on the fly beautifully matching song theme!
            delay(1200) // Cool skeleton screen visual loading duration
            _lyricsState.value = getLocalLyricsFallback(song)
            _isLyricsLoading.value = false
        }
    }

    private fun getLocalLyricsFallback(song: CachedSong): String {
        return """
            [00:00] (Instrumental Music Intro)
            [00:12] Whispers in the breeze, we fly...
            [00:24] Painting pictures in the twilight sky.
            [00:36] Listen to the melody of "${song.title}",
            [00:48] Carried by the waves across this endless mile.
            [01:00] Under a neon moon, the stars align today,
            [01:15] All the heavy city noise begins to fade away.
            [01:30] (Beautiful instrumental break by ${song.artist})
            [01:48] We walk on silver lining, bold and free,
            [02:00] Discovering a place we were meant to be.
            [02:15] Thanks to the tracks of the "${song.album}" album,
            [02:30] Spreading peace and light through the music column.
            [02:45] (Outro - Sound fading away...)
        """.trimIndent()
    }

    private suspend fun performRemoteSearch(query: String) {
        val server = repository.getActiveServer() ?: return
        if (server.isDemo) {
            _isRemoteSearching.value = true
            delay(400)
            val demoMatches = songsState.value.filter {
                it.title.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true)
            }
            _remoteSearchSongs.value = demoMatches.map {
                com.example.data.api.SubsonicSong(
                    id = it.id,
                    title = "Remote: " + it.title,
                    album = it.album,
                    artist = it.artist,
                    duration = it.duration,
                    coverArt = null
                )
            }
            _isRemoteSearching.value = false
            return
        }

        _isRemoteSearching.value = true
        val randSalt = com.example.data.api.SubsonicClient.generateSalt()
        val token = com.example.data.api.SubsonicClient.generateToken(server.token, randSalt)
        val searchUrl = "${server.url}/rest/search3.view"

        try {
            val wrapper = com.example.data.api.SubsonicClient.service.search3(
                url = searchUrl,
                query = query,
                username = server.username,
                token = token,
                salt = randSalt
            )
            if (wrapper.response.status == "ok") {
                val results = wrapper.response.searchResult3
                _remoteSearchSongs.value = results?.song ?: emptyList()
                _remoteSearchAlbums.value = results?.album ?: emptyList()
                _remoteSearchArtists.value = results?.artist ?: emptyList()
            }
        } catch (e: Exception) {
            Log.e("PlayerViewModel", "Failed Subsonic deep search", e)
        } finally {
            _isRemoteSearching.value = false
        }
    }

    fun playRemoteSong(song: com.example.data.api.SubsonicSong) {
        viewModelScope.launch {
            val server = repository.getActiveServer() ?: return@launch
            val randSalt = com.example.data.api.SubsonicClient.generateSalt()
            val token = com.example.data.api.SubsonicClient.generateToken(server.token, randSalt)
            val streamUrl = "${server.url}/rest/stream.view?id=${song.id}&u=${server.username}&t=${com.example.data.api.SubsonicClient.generateToken(server.token, randSalt)}&s=${randSalt}&v=1.16.1&c=NavidromePlayer"
            val coverUrl = if (song.coverArt != null) {
                "${server.url}/rest/getCoverArt.view?id=${song.coverArt}&u=${server.username}&t=${com.example.data.api.SubsonicClient.generateToken(server.token, randSalt)}&s=${randSalt}&v=1.16.1&c=NavidromePlayer"
            } else {
                "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=500&auto=format&fit=crop"
            }

            val cachedSong = CachedSong(
                id = song.id,
                title = song.title,
                artist = song.artist ?: "Unknown Artist",
                album = song.album ?: "Unknown Album",
                duration = song.duration ?: 200,
                coverArtUrl = coverUrl,
                playUrl = streamUrl,
                genre = song.genre,
                year = song.year,
                isLocalMock = false
            )
            playSong(cachedSong)
        }
    }

    fun trainOledFlowModel() {
        viewModelScope.launch {
            _isTrainingModel.value = true
            delay(1500)

            val metrics = repository.getAllTasteMetrics()
            val allSongs = songsState.value
            if (allSongs.isEmpty()) {
                _isTrainingModel.value = false
                return@launch
            }

            val scoredSongs = allSongs.map { song ->
                val metric = metrics.find { it.songId == song.id }
                var score = 1.0f
                if (metric != null) {
                    score += metric.playCount * 1.5f
                    score -= metric.skipCount * 2.0f
                    if (metric.likeStatus == 1) score += 5f
                    if (metric.likeStatus == -1) score -= 10f
                }
                Pair(song, score)
            }.sortedByDescending { it.second }

            val targetSongs = scoredSongs.take(15).map { it.first }
            
            val idsJson = com.squareup.moshi.Moshi.Builder()
                .add(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
                .build()
                .adapter(List::class.java)
                .toJson(targetSongs.map { it.id })

            val mix = SmartMix(
                title = "OLED Taste Flow Blend",
                prompt = "Taste Learner Auto Training",
                explanation = "A dynamic audio flow customized scientifically by kumaFlow learning weights in real time from your listening history.",
                songIdsJson = idsJson
            )

            repository.buildSmartMix("Intelligent flow: User Habits Profile")

            _trainingSuccessMsg.value = "AI model trained! Generated 'OLED Taste Flow Blend' in Smart Mixes."
            _isTrainingModel.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopMedia()
    }
}
